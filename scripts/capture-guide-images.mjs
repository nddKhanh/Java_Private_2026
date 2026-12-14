// Captures the guide and README images into docs/images/ and rewrites the model table in docs/GUIDE.md from game-rules.yml.
// Needs the server on :8080 (an in-memory database keeps test lobbies out of saved data), `npm run dev` on :5173
// and Desktop (.\scripts\start-desktop.ps1), which runs the tutorial's second step for the run console image.
// Usage: node scripts/capture-guide-images.mjs
import { spawn } from 'node:child_process';
import { cpSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const GAME = fileURLToPath(new URL('..', import.meta.url));
const IMAGES = join(GAME, 'docs', 'images');
const GUIDE = join(GAME, 'docs', 'GUIDE.md');
const RULES = join(GAME, 'game-server', 'src', 'main', 'resources', 'game-rules.yml');
const API = 'http://127.0.0.1:8080';
const WEB = 'http://127.0.0.1:5173/';
const EDGE = 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';
const PORT = 9224;
const PASSWORD = 'secret123';
const SMALL_MAP = JSON.stringify({
  map: '12x12', teams: 2, accountsPerTeam: 2,
  resources: [{ x: 5, y: 5, amount: 20, type: 'WOOD' }, { x: 6, y: 6, amount: 20, type: 'MEAT' }],
});
const LARGE_MAP = JSON.stringify({ map: '50x50', teams: 10, accountsPerTeam: 1 });
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
setTimeout(() => { console.error('watchdog: gave up after 180 s'); process.exit(2); }, 180_000).unref();

mkdirSync(join(IMAGES, 'models'), { recursive: true });

async function api(path, body, token, method = 'POST') {
  const headers = { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) };
  const res = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const data = await res.json().catch(() => null);
  return { ok: res.ok, data };
}
async function login(username) {
  await api('/api/accounts', { username, password: PASSWORD });
  const session = await api('/api/sessions', { username, password: PASSWORD });
  if (!session.ok) throw new Error(`cannot log in ${username}; is the server running?`);
  return session.data.token;
}

const owner = await login('guide_owner');
const guest = await login('guide_guest');
const watcher = await login('guide_watcher');
const small = (await api('/api/lobbies', { mapScript: SMALL_MAP }, owner)).data.matchCode;
await api('/api/lobbies/join', { matchCode: small }, guest);
await api(`/api/lobbies/${small}/seat`, { teamId: 'TEAM_2' }, guest);
await api('/api/lobbies/join', { matchCode: small }, watcher);

const profile = mkdtempSync(join(tmpdir(), 'acw-guide-'));
const edge = spawn(EDGE, ['--headless=new', `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`, '--hide-scrollbars', 'about:blank'], { stdio: 'ignore' });
for (let i = 0; i < 50; i++) {
  try { await (await fetch(`http://127.0.0.1:${PORT}/json/version`)).json(); break; } catch { await sleep(200); }
}
const target = await (await fetch(`http://127.0.0.1:${PORT}/json/new?${encodeURIComponent(WEB)}`, { method: 'PUT' })).json();
const cdp = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve) => cdp.addEventListener('open', resolve));
let nextId = 0;
const pending = new Map();
const errors = [];
cdp.onmessage = (event) => {
  const message = JSON.parse(event.data);
  if (message.id && pending.has(message.id)) { pending.get(message.id)(message); pending.delete(message.id); }
  if (message.method === 'Runtime.exceptionThrown') errors.push(message.params.exceptionDetails.exception?.description ?? message.params.exceptionDetails.text);
};
const call = (method, params = {}) => new Promise((resolve) => {
  const id = ++nextId;
  pending.set(id, resolve);
  cdp.send(JSON.stringify({ id, method, params }));
});
const evaluate = async (expression) => {
  const res = await call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
  if (res.result?.exceptionDetails) throw new Error(JSON.stringify(res.result.exceptionDetails));
  return res.result?.result?.value;
};
const waitFor = async (expression, ms = 15_000) => {
  for (const end = Date.now() + ms; Date.now() < end; await sleep(150)) if (await evaluate(expression)) return;
  throw new Error(`timed out waiting for ${expression}`);
};
const open = async (url) => {
  await call('Page.navigate', { url });
  await waitFor('document.readyState === "complete"');
};
/** Saves the area of one element with a margin for the marks, or the whole viewport without a selector. */
const shot = async (file, selector) => {
  const clip = selector ? await evaluate(`(() => { const r = document.querySelector(${JSON.stringify(selector)}).getBoundingClientRect();
    return { x: Math.max(0, r.x + scrollX - 20), y: Math.max(0, r.y + scrollY - 20), width: r.width + 40, height: r.height + 40, scale: 1 }; })()`) : undefined;
  const res = await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true, ...(clip ? { clip } : {}) });
  writeFileSync(join(IMAGES, file), Buffer.from(res.result.data, 'base64'));
  console.log('saved', file);
};
/** Draws a red numbered box around each element, matching the numbered notes under the image in the guide. */
const mark = (items) => evaluate(`(() => {
  document.querySelectorAll('.guide-mark').forEach((node) => node.remove());
  for (const [selector, number] of ${JSON.stringify(items)}) {
    const element = document.querySelector(selector);
    if (!element) throw new Error('missing ' + selector);
    const r = element.getBoundingClientRect();
    const box = document.createElement('div');
    box.className = 'guide-mark';
    box.style.cssText = 'position:absolute;z-index:9999;pointer-events:none;border:3px solid #ef4444;border-radius:12px;'
      + 'left:' + (r.left + scrollX - 5) + 'px;top:' + (r.top + scrollY - 5) + 'px;width:' + (r.width + 4) + 'px;height:' + (r.height + 4) + 'px';
    const badge = document.createElement('span');
    badge.textContent = number;
    badge.style.cssText = 'position:absolute;left:-14px;top:-14px;width:28px;height:28px;border-radius:50%;background:#ef4444;'
      + 'border:2px solid #fff;color:#fff;font:800 15px/24px sans-serif;text-align:center';
    box.append(badge);
    document.body.append(box);
  }
  return true;
})()`);

try {
  await call('Runtime.enable');
  await call('Page.enable');
  await call('Emulation.setDeviceMetricsOverride', { width: 1400, height: 900, deviceScaleFactor: 1, mobile: false });

  // README steps on the signed-out home page.
  await open(WEB);
  await evaluate(`localStorage.removeItem('acw-session'); true`);
  await open(WEB);
  await waitFor(`!document.querySelector('#auth').classList.contains('hidden')`);
  await mark([['.hero-copy .start-tutorial', 1]]);
  await shot('readme-tutorial-button.png', '.hero-copy');
  await mark([['.hero-copy .download-game', 1]]);
  await shot('readme-download.png', '.hero-copy');
  await evaluate(`(() => { const form = document.querySelector('#register-form');
    form.username.value = 'nguoi_choi_moi'; form.password.value = 'matkhau123'; return true; })()`);
  await mark([['#register-form input[name=username]', 1], ['#register-form input[name=password]', 2], ['#register-form button', 3]]);
  await shot('readme-register.png', '#register-form');

  // Lobby screens as the match owner.
  await open(WEB);
  await evaluate(`localStorage.setItem('acw-session', ${JSON.stringify(owner)}); true`);
  await open(WEB);
  await waitFor(`!document.querySelector('#dashboard').classList.contains('hidden')`);
  await mark([['#show-create', 1], ['#show-find', 2], ['.demo-strip', 3]]);
  await shot('ui-dashboard.png', '#dashboard');

  await evaluate(`document.querySelector('#show-find').click(); true`);
  await evaluate(`(() => { const form = document.querySelector('#find-form'); form.matchCode.value = ${JSON.stringify(small)}; form.requestSubmit(); return true; })()`);
  await waitFor(`document.querySelector('.player-slot.open') !== null`);
  await mark([['.code-boxes .code-box', 1], ['.lobby-team', 2], ['.player-slot.open', 3], ['.spectator-box', 4], ['#start-game', 5]]);
  await shot('ui-waiting-room.png', '#waiting-room');

  await evaluate(`document.querySelectorAll('.guide-mark').forEach((node) => node.remove()); document.querySelector('#start-game').click(); true`);
  await waitFor(`document.querySelector('#revision').textContent !== '—'`);
  await sleep(2000);
  // The match info is closed by default and opens in the page corner, so the shot covers the page.
  await evaluate(`document.querySelector('#toggle-match').click(); true`);
  await sleep(300);
  await mark([['.board-card', 1], ['.zoom-controls', 2], ['#match-panel', 3], ['#resources', 4], ['#forces', 5], ['#run-code', 6], ['#run-panel', 7]]);
  await shot('ui-arena.png');

  // The tutorial at its third step, after Desktop ran the second step's example from a copy of the template.
  const project = mkdtempSync(join(tmpdir(), 'acw-guide-project-'));
  cpSync(join(GAME, 'student-bot-template'), project, { recursive: true, filter: (path) => !/[\\/]target([\\/]|$)/.test(path) });
  const tutorial = JSON.parse(readFileSync(join(GAME, 'game-server', 'src', 'main', 'resources', 'tutorial', 'tutorial.json'), 'utf8'));
  const example = tutorial.steps.find((step) => step.id === 'spawn-worker').example;
  writeFileSync(join(project, 'src', 'main', 'java', 'Main.java'), example.split('\n').map((line) => line.replace(/^\+/, '')).join('\n'));
  const dismissIntro = () => evaluate(`(() => { const ok = document.querySelector('.intro-caption.shown .intro-ok'); if (ok) ok.click(); return !document.querySelector('.intro-stage'); })()`);
  const settle = async () => { for (let i = 0; i < 40 && !(await dismissIntro()); i++) await sleep(300); };
  await call('Emulation.setDeviceMetricsOverride', { width: 1400, height: 900, deviceScaleFactor: 1, mobile: false });
  await open(WEB);
  await waitFor(`!document.querySelector('#dashboard').classList.contains('hidden')`);
  await evaluate(`document.querySelector('#dashboard .start-tutorial').click(); true`);
  await waitFor(`!!document.querySelector('#tutorial-card .tutorial-progress')`);
  await evaluate(`(() => { const folder = document.querySelector('#project-folder'); folder.value = ${JSON.stringify(project)};
    folder.dispatchEvent(new Event('input')); folder.dispatchEvent(new Event('change')); return true; })()`);
  await waitFor(`!!document.querySelector('#tutorial-card [data-tutorial=continue]:not([disabled])')`, 20_000);
  await evaluate(`document.querySelector('#tutorial-card [data-tutorial=continue]').click(); true`);
  await waitFor(`(document.querySelector('#tutorial-card .tutorial-progress')?.textContent ?? '').includes('Bước 2/')`);
  await settle();
  await evaluate(`document.querySelector('#run-code').click(); true`);
  await waitFor(`(document.querySelector('#tutorial-card .tutorial-progress')?.textContent ?? '').includes('Bước 3/')`, 60_000);
  await settle();
  await sleep(1500);
  await mark([['#tutorial-card', 1], ['#run-code', 2], ['.board-card', 3], ['#run-panel', 4], ['#forces', 5]]);
  await shot('ui-tutorial.png');
  rmSync(project, { recursive: true, force: true });

  // Sample boards drawn by the showcase page.
  await call('Emulation.setDeviceMetricsOverride', { width: 1000, height: 1000, deviceScaleFactor: 1, mobile: false });
  const board = async (match, mode, file) => {
    await open(`${WEB}showcase.html?view=board&match=${match}&mode=${mode}`);
    await waitFor('window.showcaseReady === true');
    await shot(file, '#board');
  };
  await board(small, 'zones', 'board-12-zones.png');
  await board(small, 'coords', 'board-12-coords.png');
  const large = (await api('/api/lobbies', { mapScript: LARGE_MAP }, owner)).data.matchCode;
  await api(`/api/lobbies/${large}/start`, undefined, owner);
  await board(large, 'zones', 'board-50-zones.png');

  await open(`${WEB}showcase.html?view=models`);
  await waitFor('window.showcaseReady === true');
  const kinds = await evaluate(`[...document.querySelectorAll('figure')].map((figure) => figure.id.slice('model-'.length))`);
  for (const kind of kinds) await shot(`models/${kind.toLowerCase()}.png`, `#model-${kind}`);

  await call('Emulation.setDeviceMetricsOverride', { width: 1300, height: 400, deviceScaleFactor: 1, mobile: false });
  await open(`${WEB}showcase.html?view=banner`);
  await waitFor('window.showcaseReady === true');
  await shot('banner.png', '#banner');

  writeModelTable();
  console.log('page errors', errors.length ? errors.join('\n') : 'none');
} finally {
  cdp.close();
  edge.kill();
  await sleep(500);
  rmSync(profile, { recursive: true, force: true });
}
process.exit(errors.length ? 1 : 0);

/** Reads the nested `key: value` maps of game-rules.yml; the file has no lists or multi-line values. */
function readRules() {
  const root = {};
  const stack = [{ indent: -1, node: root }];
  for (const raw of readFileSync(RULES, 'utf8').split(/\r?\n/)) {
    const text = raw.replace(/\s+#.*$/, '').replace(/^\s*#.*$/, '');
    if (!text.trim()) continue;
    const indent = text.length - text.trimStart().length;
    const [, key, value] = text.trim().match(/^([^:]+):\s*(.*)$/);
    while (stack.at(-1).indent >= indent) stack.pop();
    const parent = stack.at(-1).node;
    if (value === '') {
      parent[key] = {};
      stack.push({ indent, node: parent[key] });
    } else {
      parent[key] = Number.isNaN(Number(value)) ? value : Number(value);
    }
  }
  return root.game.profile.rules;
}

function writeModelTable() {
  const rules = readRules();
  const cost = (meat, wood, sulfur = 0) => [meat ? `${meat} thịt` : '', wood ? `${wood} gỗ` : '', sulfur ? `${sulfur} lưu huỳnh` : '']
    .filter(Boolean).join(', ') || '—';
  const unit = (kind, name, role) => {
    const stats = rules.units[kind];
    const size = stats.size > 1 ? ` Chiếm ${stats.size}×${stats.size} ô.` : '';
    const bonus = stats['building-bonus'] > 1 ? ` Gây ×${stats['building-bonus']} sát thương lên công trình.` : '';
    const time = `đi ${stats['move-ticks'] ?? 1}, đánh ${stats['attack-ticks'] ?? 1}, luyện ${stats['train-ticks'] ?? 1}`;
    return [kind, name, role + size + bonus, stats.hp, stats.damage, stats.range, cost(stats['meat-cost'], stats['wood-cost']), time];
  };
  const building = (kind, name, role, damage = '—', range = '—') =>
    [kind, name, role, rules.buildings[kind].hp, damage, range,
      cost(0, rules.buildings[kind]['wood-cost'], rules.buildings[kind]['sulfur-cost'] ?? 0),
      `xây ${rules.buildings[kind]['build-ticks'] ?? 1}`];
  const harvest = rules.economy['harvest-amount'];
  const harvestTicks = rules.economy['harvest-ticks'] ?? 1;
  const rows = [
    unit('WORKER', 'Thợ', 'Khai thác và xây công trình; HQ tạo ra.'),
    unit('MELEE', 'Kiếm sĩ', 'Đánh ô kề bên; BARRACKS tạo ra.'),
    unit('RANGED', 'Cung thủ', 'Bắn xa hơn quân cận chiến; BARRACKS tạo ra.'),
    unit('SIEGE', 'Xe nỏ', 'Sát thương cao, tốn cả thịt và gỗ, quay theo hướng đi; BARRACKS tạo ra.'),
    [...unit('BOSS', 'Trùm hang', `Trung lập, do map script đặt; đuổi đánh quân trong ${rules.boss['aggro-range']} ô, không đánh công trình, hết mục tiêu thì về chỗ canh.`).slice(0, 7),
      `mỗi ${rules.boss['ticks-per-action']} nhịp một hành động`],
    ['HQ', 'Nhà chính', 'Tạo WORKER; mất HQ là đội thua.', rules.headquarters.hp, '—', '—', '—', '—'],
    building('BARRACKS', 'Trại lính', 'Tạo MELEE, RANGED và SIEGE.'),
    building('TOWER', 'Tháp', `Tự bắn mục tiêu địch trong tầm, mỗi phát cách nhau ${rules.tower['cooldown-millis'] / 1000} giây.`, rules.tower.damage, rules.tower.range),
    building('WALL', 'Tường', 'Chặn đường đi và đạn của địch.'),
    building('BRIDGE', 'Cầu', 'Chỉ xây trên sông; quân đi qua được, đạn bay qua; chỉ thợ (đội nào cũng được) phá được, cầu sập thì quân trên cầu chết đuối.'),
    building('MINE', 'Địa lôi', `Phe địch không thấy; quân bất kỳ bước lên thì nổ, gây sát thương lên mọi thứ trong 3×3 ô.`, rules.buildings.MINE.damage, '3×3'),
    ['WOOD', 'Mỏ gỗ', `Mỗi lệnh khai thác lấy ${harvest} gỗ.`, '—', '—', '—', '—', `khai thác ${harvestTicks}`],
    ['MEAT', 'Mỏ thịt', `Mỗi lệnh khai thác lấy ${harvest} thịt.`, '—', '—', '—', '—', `khai thác ${harvestTicks}`],
    ['SULFUR', 'Mỏ lưu huỳnh', `Mỗi lệnh khai thác lấy ${harvest} lưu huỳnh; dùng để chế tạo địa lôi.`, '—', '—', '—', '—', `khai thác ${harvestTicks}`],
    ['PROJECTILE', 'Mũi tên', `Bay mỗi nhịp ${rules.projectile['cells-per-tick']} ô theo đường thẳng tới ô đích, xuyên qua đồng minh; sát thương theo quân bắn.`, '—', '—', '—', '—', '—'],
  ];
  const table = [
    '| Hình | Loại | Vai trò | HP | Sát thương | Tầm | Giá | Thời gian (nhịp) |',
    '|---|---|---|---|---|---|---|---|',
    ...rows.map(([kind, name, ...rest]) =>
      `| <img src="images/models/${kind.toLowerCase()}.png" width="48" alt="${kind}"> | ${name} (\`${kind}\`) | ${rest.join(' | ')} |`),
  ].join('\n');
  const guide = readFileSync(GUIDE, 'utf8');
  const start = '<!-- model-table:start -->';
  const end = '<!-- model-table:end -->';
  const from = guide.indexOf(start);
  const to = guide.indexOf(end);
  if (from < 0 || to < from) throw new Error('GUIDE.md has no model-table markers');
  const eol = guide.includes('\r\n') ? '\r\n' : '\n';
  writeFileSync(GUIDE, guide.slice(0, from + start.length) + eol + table.replaceAll('\n', eol) + eol + guide.slice(to));
  console.log('model table written');
}
