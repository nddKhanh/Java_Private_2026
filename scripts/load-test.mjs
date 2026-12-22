// Plays the game with many simulated players: one shared match, or a tutorial or bot match for each of them.
// Reports how the server coped.
// node scripts/load-test.mjs --url http://127.0.0.1:8080 --players 50 --seconds 60 [--units 20] [--speed 4] [--slow 1] [--no-deflate] [--scene match|tutorial|bot]
// Point it at a server with an in-memory database: it registers accounts and leaves a match behind.
import { randomBytes } from 'node:crypto';
import fs from 'node:fs';
import net from 'node:net';
import tls from 'node:tls';
import { monitorEventLoopDelay } from 'node:perf_hooks';
import { parseArgs } from 'node:util';
import zlib from 'node:zlib';

const { values: options } = parseArgs({
  options: {
    url: { type: 'string', default: 'http://127.0.0.1:8080' },
    players: { type: 'string', default: '50' },
    seconds: { type: 'string', default: '60' },
    // match: everyone in one lobby match; tutorial, bot: one match of their own for each player.
    scene: { type: 'string', default: 'match' },
    map: { type: 'string', default: 'hang-hai-canh' },
    // Extra units each team starts with, to look like the middle of a match.
    units: { type: 'string', default: '0' },
    speed: { type: 'string', default: '4' },
    // Seconds between two runs of one player.
    every: { type: 'string', default: '8' },
    // Players who stop reading halfway, like a phone that lost its signal.
    slow: { type: 'string', default: '0' },
    // Ask for whole states instead of what changed.
    full: { type: 'boolean', default: false },
    'no-deflate': { type: 'boolean', default: false },
  },
});
const base = new URL(options.url);
const playerCount = Number(options.players);
const seconds = Number(options.seconds);
const slowCount = Number(options.slow);
const shared = options.scene === 'match';
if (!['match', 'tutorial', 'bot'].includes(options.scene)) throw new Error('--scene là match, tutorial hoặc bot');
const now = () => performance.now();
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const pick = (list) => list[Math.floor(Math.random() * list.length)];

function percentile(list, share) {
  if (!list.length) return NaN;
  const sorted = [...list].sort((a, b) => a - b);
  return sorted[Math.min(sorted.length - 1, Math.floor(sorted.length * share))];
}
const summary = (list, unit = 'ms') => (list.length
  ? `giữa ${percentile(list, 0.5).toFixed(0)}, p95 ${percentile(list, 0.95).toFixed(0)}, lớn nhất ${percentile(list, 1).toFixed(0)} ${unit} (${list.length} mẫu)`
  : 'không có mẫu');

async function api(path, body, token) {
  const startedAt = now();
  const response = await fetch(new URL(path, base), {
    method: body === undefined ? 'GET' : 'POST',
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  if (!response.ok) throw new Error(`${path} ${response.status} ${text.slice(0, 200)}`);
  return { data: text ? JSON.parse(text) : null, ms: now() - startedAt };
}

/** A WebSocket that counts bytes on the wire and offers compression the way a browser does. */
class Socket {
  bytes = 0;
  closed = false;
  #buffer = Buffer.alloc(0);
  #parts = [];
  #compressed = false;
  #window = Buffer.alloc(0);

  constructor(query, onText, onClose = () => {}) {
    this.onText = onText;
    const secure = base.protocol === 'https:';
    const port = Number(base.port || (secure ? 443 : 80));
    this.ready = new Promise((resolve, reject) => {
      const connected = () => {
        this.raw.write([
          `GET /game?${new URLSearchParams(query)} HTTP/1.1`, `Host: ${base.host}`, 'Upgrade: websocket', 'Connection: Upgrade',
          `Sec-WebSocket-Key: ${randomBytes(16).toString('base64')}`, 'Sec-WebSocket-Version: 13', `Origin: ${base.origin}`,
          ...(options['no-deflate'] ? [] : ['Sec-WebSocket-Extensions: permessage-deflate; client_max_window_bits']), '', '',
        ].join('\r\n'));
      };
      this.raw = secure ? tls.connect({ host: base.hostname, port, servername: base.hostname }, connected) : net.connect(port, base.hostname, connected);
      this.raw.setNoDelay(true);
      this.raw.on('error', (error) => { this.error = error.message; reject(error); });
      this.raw.on('close', () => { this.closed = true; reject(new Error('closed')); onClose(); });
      let head = Buffer.alloc(0);
      const handshake = (chunk) => {
        head = Buffer.concat([head, chunk]);
        const end = head.indexOf('\r\n\r\n');
        if (end < 0) return;
        const text = head.subarray(0, end).toString();
        this.raw.off('data', handshake);
        if (!text.startsWith('HTTP/1.1 101')) {
          reject(new Error(text.split('\r\n')[0]));
          this.raw.destroy();
          return;
        }
        this.deflate = /permessage-deflate/i.test(text);
        this.raw.on('data', (data) => this.#receive(data));
        resolve();
        if (head.length > end + 4) this.#receive(head.subarray(end + 4));
      };
      this.raw.on('data', handshake);
    });
    this.ready.catch(() => {});
  }

  #receive(chunk) {
    this.bytes += chunk.length;
    this.#buffer = this.#buffer.length ? Buffer.concat([this.#buffer, chunk]) : chunk;
    for (;;) {
      const data = this.#buffer;
      if (data.length < 2) return;
      let length = data[1] & 127;
      let offset = 2;
      if (length === 126) {
        if (data.length < 4) return;
        length = data.readUInt16BE(2);
        offset = 4;
      } else if (length === 127) {
        if (data.length < 10) return;
        length = Number(data.readBigUInt64BE(2));
        offset = 10;
      }
      if (data.length < offset + length) return;
      const payload = data.subarray(offset, offset + length);
      this.#buffer = data.subarray(offset + length);
      const opcode = data[0] & 15;
      if (opcode === 8) { this.raw.end(); return; }
      if (opcode === 9) { this.#write(10, payload); continue; }
      if (opcode === 10) continue;
      if (opcode !== 0) this.#compressed = Boolean(data[0] & 64);
      this.#parts.push(payload);
      if (!(data[0] & 128)) continue;
      let message = Buffer.concat(this.#parts);
      this.#parts = [];
      if (this.#compressed) {
        message = zlib.inflateRawSync(Buffer.concat([message, Buffer.from([0, 0, 255, 255])]), {
          finishFlush: zlib.constants.Z_SYNC_FLUSH,
          ...(this.#window.length ? { dictionary: this.#window } : {}),
        });
        this.#window = Buffer.concat([this.#window, message]).subarray(-32768);
      }
      this.onText(message.toString(), message.length);
    }
  }

  #write(opcode, payload) {
    const mask = randomBytes(4);
    const head = payload.length < 126 ? Buffer.from([128 | opcode, 128 | payload.length])
      : Buffer.from([128 | opcode, 128 | 126, payload.length >> 8, payload.length & 255]);
    const body = Buffer.from(payload);
    for (let index = 0; index < body.length; index++) body[index] ^= mask[index & 3];
    this.raw.write(Buffer.concat([head, mask, body]));
  }

  send(message) { this.#write(1, Buffer.from(JSON.stringify({ schemaVersion: 10, ...message }))); }
  close() { this.raw.destroy(); }
}

/** The sample map, with extra units of mixed types on free ground around every headquarters. */
function mapScript(extra) {
  const script = JSON.parse(fs.readFileSync(new URL(`../game-web/src/maps/${options.map}.json`, import.meta.url), 'utf8'));
  if (!extra) return script;
  const taken = new Set();
  const take = (x, y, size = 1) => {
    for (let dy = 0; dy < size; dy++) for (let dx = 0; dx < size; dx++) taken.add(`${x + dx},${y + dy}`);
  };
  (script.resources ?? []).forEach((item) => (item.cells ?? [item]).forEach((cell) => take(cell.x, cell.y)));
  (script.bosses ?? []).forEach((cell) => take(cell.x, cell.y, 2));
  (script.rocks ?? []).forEach((cell) => take(cell.x, cell.y));
  script.headquarters.forEach((hq) => take(hq.x - 3, hq.y - 3, 8));
  script.units = [];
  for (const hq of script.headquarters) {
    const cells = [];
    for (let y = hq.y - 14; y <= hq.y + 14; y++) {
      for (let x = hq.x - 14; x <= hq.x + 14; x++) {
        if (script.terrain[y]?.[x] === '.' && !taken.has(`${x},${y}`)) cells.push({ x, y });
      }
    }
    cells.sort((a, b) => Math.hypot(a.x - hq.x, a.y - hq.y) - Math.hypot(b.x - hq.x, b.y - hq.y));
    cells.slice(0, extra).forEach((cell, index) => {
      take(cell.x, cell.y);
      script.units.push({ team: hq.team, ...cell, type: ['WORKER', 'MELEE', 'RANGED'][index % 3] });
    });
  }
  return script;
}

const DIRECTIONS = ['UP', 'DOWN', 'LEFT', 'RIGHT'];
const delay = monitorEventLoopDelay({ resolution: 10 });
const runResult = [];
const runVisible = [];
const runConnect = [];
const problems = new Map();
const problem = (text) => problems.set(text, (problems.get(text) ?? 0) + 1);
let rejected = 0;
/** The state Desktop last read; the page gets only what changed. */
let wholeState = '';
let sent = 0;

/** One press of Chạy: Desktop opens its own connection, reads the state, sends a batch and closes. */
async function run(player) {
  const { matchId } = player;
  const batchId = `${player.name}-${randomBytes(4).toString('hex')}`;
  const startedAt = now();
  let first;
  let answer;
  const state = new Promise((resolve) => { first = resolve; });
  const result = new Promise((resolve) => { answer = resolve; });
  const socket = new Socket({ matchId, token: player.token }, (text) => {
    if (text.startsWith('{"type":"COMMAND_RESULT"')) answer(JSON.parse(text));
    else first(text);
  }, () => { first(null); answer(null); });
  try {
    await socket.ready;
    const text = await Promise.race([state, sleep(15_000)]);
    if (!text) throw new Error('không nhận được trạng thái khi bấm Chạy');
    runConnect.push(now() - startedAt);
    wholeState = text;
    const message = JSON.parse(text);
    const match = message.state;
    player.team ??= message.viewerTeamId;
    const own = match.units.filter((unit) => unit.teamId === player.team).filter((_, index) => index % player.mates === player.slot);
    const commands = own.flatMap((unit) => {
      const walk = Array.from({ length: 4 }, () => ({ action: 'MOVE', unitId: unit.id, direction: pick(DIRECTIONS) }));
      return unit.type === 'WORKER' ? [{ action: 'AUTO_HARVEST', unitId: unit.id }, ...walk] : [...walk, { action: 'ATTACK', unitId: unit.id }];
    });
    const hq = match.headquarters.find((item) => item.teamId === player.team);
    if (player.slot === 0 && hq?.hp > 0) {
      commands.push({ action: 'SPAWN', sourceId: hq.id, unitId: `u${randomBytes(4).toString('hex')}`, displayName: 'Bot', unitType: 'WORKER', direction: pick(DIRECTIONS) });
    }
    if (!commands.length) return;
    sent += commands.length;
    const sentAt = now();
    player.waiting.set(batchId, sentAt);
    socket.send({ type: 'BATCH', matchId, commandId: batchId, commands: commands.map((command, index) => ({ commandId: `${batchId}:${index}`, ...command })) });
    const reply = await Promise.race([result, sleep(15_000)]);
    if (!reply) throw new Error('không nhận được trả lời cho lần Chạy');
    runResult.push(now() - sentAt);
    rejected += reply.rejections?.length ?? 0;
    if (reply.error) problem(`lần Chạy bị từ chối: ${reply.error}`);
  } catch (error) {
    problem(error.message);
  } finally {
    socket.close();
  }
}

const newPlayer = (name, token) => ({ name, token, waiting: new Map(), arrivals: new Map(), gaps: [], lastAt: 0, size: 0, messages: 0 });

/** Everyone in one lobby match, spread over its teams. */
async function joinMatch(id) {
  // Everyone registers and signs in at once, like the start of a class.
  const logins = [];
  const players = [];
  const joined = await Promise.allSettled(Array.from({ length: playerCount }, async (_, index) => {
    const name = `lt_${id}_${index}`;
    const account = await api('/api/accounts', { username: name, password: `pw-${name}` });
    const session = await api('/api/sessions', { username: name, password: `pw-${name}` });
    logins.push(account.ms + session.ms);
    const token = session.data.token ?? session.data.sessionToken;
    if (!token) throw new Error(`no token in ${Object.keys(session.data)}`);
    players.push(newPlayer(name, token));
  }));
  console.log(`Đăng ký + đăng nhập cùng lúc: ${players.length}/${playerCount} vào được; ${summary(logins)}`);
  const refusals = new Map();
  joined.filter((item) => item.status === 'rejected').forEach((item) => {
    const reason = item.reason.message.slice(0, 90);
    refusals.set(reason, (refusals.get(reason) ?? 0) + 1);
  });
  refusals.forEach((count, reason) => console.log(`  ✗ ${count} người: ${reason}`));
  if (!players.length) throw new Error('không ai vào được');

  const owner = players[0];
  const lobby = (await api('/api/lobbies', { mapScript: JSON.stringify(mapScript(Number(options.units))) }, owner.token)).data;
  const matchId = lobby.matchCode;
  const teams = lobby.teams.map((team) => team.id ?? team.teamId);
  const joins = [];
  await Promise.all(players.map(async (player, index) => {
    player.team = teams[index % teams.length];
    player.slot = Math.floor(index / teams.length);
    player.mates = Math.ceil((players.length - (index % teams.length)) / teams.length);
    if (player !== owner) joins.push((await api('/api/lobbies/join', { matchCode: matchId }, player.token)).ms);
    joins.push((await api(`/api/lobbies/${matchId}/seat`, { teamId: player.team }, player.token)).ms);
  }));
  console.log(`Vào phòng và ngồi vào đội: ${summary(joins)}`);
  await api(`/api/lobbies/${matchId}/start`, {}, owner.token);
  if (options.speed !== '4') await api(`/api/lobbies/${matchId}/speed`, { speed: Number(options.speed) }, owner.token);
  players.forEach((player) => { player.matchId = matchId; });
  return players;
}

/** A tutorial or a match against the computer for each player, all opened at once. */
async function openOwnMatches(id) {
  const opened = [];
  const players = await Promise.all(Array.from({ length: playerCount }, async (_, index) => {
    const path = options.scene === 'tutorial' ? '/api/tutorial' : '/api/bot-match';
    const { data, ms } = await api(path, { restart: true, ...(options.scene === 'bot' ? { difficulty: 'HARD' } : {}) });
    opened.push(ms);
    return { ...newPlayer(`lt_${id}_${index}`, data.token), matchId: data.matchId, slot: 0, mates: 1 };
  }));
  console.log(`Mở màn riêng cùng lúc: ${summary(opened)}`);
  return players;
}

/** Players whose own match the server still holds. */
async function countKept(players) {
  const kept = await Promise.all(players.map(async (player) => {
    const socket = new Socket({ matchId: player.matchId, token: player.token }, () => {});
    const ok = await socket.ready.then(() => true, () => false);
    socket.close();
    return ok;
  }));
  return kept.filter(Boolean).length;
}

async function main() {
  const id = randomBytes(3).toString('hex');
  console.log(`${playerCount} người, ${seconds} giây, ${shared ? `bản đồ ${options.map}, thêm ${options.units} quân mỗi đội, tốc độ ${options.speed}` : `mỗi người một màn ${options.scene}`}`);
  const players = await (shared ? joinMatch(id) : openOwnMatches(id));
  const owner = players[0];
  if (!shared) console.log(`Server còn giữ màn của ${await countKept(players)}/${players.length} người`);

  let drops = 0;
  let finished = false;
  let sample = '';
  let lastUpdate = '';
  for (const player of players) {
    player.socket = new Socket({ matchId: player.matchId, token: player.token, ...(options.full ? {} : { delta: '1' }) }, (text, size) => {
      const at = now();
      player.size += size;
      player.messages++;
      const revision = /"revision":(\d+)/.exec(text)?.[1];
      if (!player.arrivals.has(revision)) {
        if (player.lastAt) player.gaps.push(at - player.lastAt);
        player.lastAt = at;
        player.arrivals.set(revision, at);
      }
      player.last = text;
      if (player === owner) {
        lastUpdate = text;
        if (text.startsWith('{"type":"STATE_UPDATED"')) sample = text;
      }
      for (const [batchId, sentAt] of player.waiting) {
        if (text.includes(batchId)) {
          runVisible.push(at - sentAt);
          player.waiting.delete(batchId);
        }
      }
    }, () => { if (!finished) { drops++; problem(`rớt kết nối: ${player.socket.error ?? 'server đóng'}`); } });
  }
  const opened = await Promise.allSettled(players.map((player) => player.socket.ready));
  opened.filter((item) => item.status === 'rejected').forEach((item) => problem(`không mở được WebSocket: ${item.reason.message}`));
  if (options.scene === 'bot') {
    players.filter((player, at) => opened[at].status === 'fulfilled').forEach((player) => player.socket.send({ type: 'SET_PAUSED', matchId: player.matchId, commandId: `${player.name}-play`, paused: false }));
  }
  console.log(`Đang chơi, nén: ${players.some((player) => player.socket.deflate) ? 'có' : 'không'}`);

  // The first seconds hold the whole terrain and the rush of connections.
  await sleep(3000);
  const before = players.map((player) => ({ bytes: player.socket.bytes, size: player.size, messages: player.messages }));
  players.forEach((player) => { player.arrivals.clear(); player.gaps.length = 0; player.lastAt = 0; });
  delay.enable();
  const measuredAt = now();
  const endAt = measuredAt + seconds * 1000;
  const loops = players.map(async (player) => {
    await sleep(Math.random() * Number(options.every) * 1000);
    while (now() < endAt) {
      await run(player);
      await sleep(Number(options.every) * 1000 * (0.7 + Math.random() * 0.6));
    }
  });
  const slow = players.slice(players.length - slowCount);
  if (slowCount) {
    await sleep(seconds * 500);
    console.log(`Giây ${Math.round(seconds / 2)}: ${slowCount} người ngừng nhận dữ liệu`);
    slow.forEach((player) => player.socket.raw.pause());
  }
  await sleep(Math.max(0, endAt - now()));
  const elapsed = (now() - measuredAt) / 1000;
  const healthy = slowCount ? players.slice(0, -slowCount) : players;
  const index = new Map(players.map((player, at) => [player, at]));
  const rates = healthy.map((player) => (player.socket.bytes - before[index.get(player)].bytes) / elapsed / 1024);
  const messages = healthy.map((player) => player.messages - before[index.get(player)].messages);
  const plain = healthy.reduce((sum, player) => sum + player.size - before[index.get(player)].size, 0);
  const wire = healthy.reduce((sum, player) => sum + player.socket.bytes - before[index.get(player)].bytes, 0);
  const gaps = healthy.flatMap((player) => player.gaps);
  const arrivals = new Map();
  healthy.forEach((player) => player.arrivals.forEach((at, revision) => {
    if (!arrivals.has(revision)) arrivals.set(revision, []);
    arrivals.get(revision).push(at);
  }));
  const spreads = !shared ? [] : [...arrivals.values()].filter((list) => list.length >= healthy.length * 0.9).map((list) => Math.max(...list) - Math.min(...list));
  delay.disable();
  finished = true;
  await Promise.race([Promise.allSettled(loops), sleep(20_000)]);
  const kept = shared ? null : await countKept(players);
  players.forEach((player) => player.socket.close());

  if (!shared) console.log(`\nCuối buổi server còn giữ màn của ${kept}/${players.length} người`);
  if (!sample) {
    const alive = players.find((player) => player.last);
    if (!alive) throw new Error('không ai nhận được trạng thái');
    sample = alive.last;
  }
  const state = JSON.parse(wholeState || sample).state;
  console.log(`\nSau ${elapsed.toFixed(0)} giây: ${state.units.length} quân người đầu tiên thấy, ${sent} lệnh đã gửi, ${rejected} lệnh bị từ chối khi nhận, ${drops} lần rớt kết nối`);
  console.log(`Khoảng cách giữa hai lần bản đồ đổi: ${summary(gaps)}`);
  console.log(`Người cuối nhận chậm hơn người đầu:  ${summary(spreads)}`);
  console.log(`Bấm Chạy → nối và nhận trạng thái:   ${summary(runConnect)}`);
  console.log(`Gửi lệnh → server trả lời:           ${summary(runResult)}`);
  console.log(`Gửi lệnh → thấy trên trang mình:     ${summary(runVisible)}`);
  console.log(`Tải về mỗi người: giữa ${percentile(rates, 0.5).toFixed(0)}, nhiều nhất ${Math.max(...rates).toFixed(0)} KB/giây; ${(percentile(messages, 0.5) / elapsed).toFixed(1)} bản tin/giây`);
  console.log(`Server gửi ra:    ${(wire / elapsed * 8 / 1e6).toFixed(1)} Mbps trên dây, ${(plain / elapsed * 8 / 1e6).toFixed(1)} Mbps trước khi nén; mỗi bản tin ${(plain / messages.reduce((a, b) => a + b, 0) / 1024).toFixed(1)} KB trước khi nén`);
  console.log(`Máy giả lập trễ:  p99 ${(delay.percentile(99) / 1e6).toFixed(0)} ms (lớn thì số đo trên kém tin cậy)`);
  const parsed = JSON.parse(lastUpdate || sample);
  const parts = [...Object.entries(parsed).filter(([key]) => key !== 'state'), ...Object.entries({ ...parsed.state, ...parsed.state?.set, ...parsed.state?.lists, set: null, lists: null }).map(([key, value]) => [`state.${key}`, value])]
    .map(([key, value]) => [key, JSON.stringify(value ?? null).length]).sort((a, b) => b[1] - a[1]).slice(0, 7);
  console.log(`Phần nặng nhất của một bản tin: ${parts.map(([key, size]) => `${key} ${(size / 1024).toFixed(1)} KB`).join(', ')}`);
  problems.forEach((count, text) => console.log(`✗ ${count} lần: ${text}`));
  process.exit(0);
}

main().catch((error) => {
  console.error(`✗ ${error.message}`);
  process.exit(1);
});
