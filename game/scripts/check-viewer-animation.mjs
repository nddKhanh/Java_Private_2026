// Watches match-default in Edge headless while WinningScenario plays, capturing frames, errors and frame rate.
// Build first: mvnw -pl game-server,game-demo-bots -am install -DskipTests
import { spawn } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const OUT = process.argv[2];
const GAME = process.argv[3];
mkdirSync(join(OUT, 'frames'), { recursive: true });
const API = 'http://127.0.0.1:8080';
const WEB = 'http://127.0.0.1:5173/';
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const MAX_FRAMES = 60;
// Frames are taken from this revision on, zoomed into the board's top-right corner where the demo fights.
const START_REVISION = 45;
const FOCUS = { fx: 0.93, fy: 0.1, wheelSteps: 6 };
const DEMO_MS = 90_000;
setTimeout(() => { console.log('watchdog: gave up after 150 s'); process.exit(2); }, 150_000).unref();

async function api(path, body) {
  const res = await fetch(API + path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
  return res.ok ? res.json() : null;
}
await api('/api/accounts', { username: 'wave3viewer', password: 'secret123' });
const token = (await api('/api/sessions', { username: 'wave3viewer', password: 'secret123' })).token;
// A signed-in viewer must belong to a team of the match, or the socket handshake is refused.
await fetch(API + '/api/lobby/membership', {
  method: 'PUT', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ teamId: 'BLUE' }),
});

const edge = spawn('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', [
  '--headless=new', '--remote-debugging-port=9223', `--user-data-dir=${join(OUT, 'profile')}`,
  '--window-size=1400,1100', '--hide-scrollbars', 'about:blank',
], { stdio: 'ignore' });
for (let i = 0; i < 50; i++) {
  try { await (await fetch('http://127.0.0.1:9223/json/version')).json(); break; } catch { await sleep(200); }
}
const target = await (await fetch(`http://127.0.0.1:9223/json/new?${encodeURIComponent(WEB)}`, { method: 'PUT' })).json();
const cdp = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((r) => cdp.addEventListener('open', r));
let id = 0;
const pending = new Map();
const errors = [];
cdp.onmessage = (m) => {
  const msg = JSON.parse(m.data);
  if (msg.id && pending.has(msg.id)) { pending.get(msg.id)(msg); pending.delete(msg.id); }
  if (msg.method === 'Runtime.exceptionThrown') errors.push(msg.params.exceptionDetails.exception?.description ?? msg.params.exceptionDetails.text);
  if (msg.method === 'Runtime.consoleAPICalled' && (msg.params.type === 'error' || msg.params.type === 'warning')) {
    errors.push(`${msg.params.type}: ${msg.params.args.map((a) => a.value ?? a.description).join(' ')}`);
  }
};
const call = (method, params = {}) => new Promise((r) => { const n = ++id; pending.set(n, r); cdp.send(JSON.stringify({ id: n, method, params })); });
const evaluate = async (expression) => {
  const res = await call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
  if (res.result?.exceptionDetails) throw new Error(JSON.stringify(res.result.exceptionDetails));
  return res.result?.result?.value;
};
let boardRect = null;
const shot = async (name) => {
  const res = await call('Page.captureScreenshot', { format: 'png', ...(boardRect ? { clip: { ...boardRect, scale: 1 } } : {}) });
  writeFileSync(join(OUT, name), Buffer.from(res.result.data, 'base64'));
};

await call('Runtime.enable');
await call('Emulation.setDeviceMetricsOverride', { width: 1400, height: 1100, deviceScaleFactor: 1, mobile: false });
await sleep(1500);
await evaluate(`localStorage.setItem('acw-session', ${JSON.stringify(token)}); location.reload(); true`);
await sleep(2500);
await evaluate(`(async () => {
  const select = document.querySelector('#match-select');
  for (let i = 0; i < 20 && ![...select.options].some((o) => o.value === 'match-default'); i++) await new Promise((r) => setTimeout(r, 200));
  select.value = 'match-default';
  document.querySelector('#watch-match').click();
})()`);
await sleep(3000);
boardRect = await evaluate(`(() => { const r = document.querySelector('#game canvas').getBoundingClientRect(); return { x: r.x, y: r.y, width: r.width, height: r.height }; })()`);
const mapInfo = await evaluate(`document.querySelector('#revision').textContent`);
console.log('revision at open', mapInfo, 'board', JSON.stringify(boardRect));
await shot('before.png');

// Frame-rate probe: counts animation frames and frames slower than 50 ms.
await evaluate(`window.__fps = { frames: 0, slow: 0, last: performance.now(), run: true };
  (function tick(now) { const f = window.__fps; if (!f.run) return; f.frames++; if (now - f.last > 50) f.slow++; f.last = now; requestAnimationFrame(tick); })(performance.now()); true`);

for (let i = 0; i < FOCUS.wheelSteps; i++) {
  await call('Input.dispatchMouseEvent', { type: 'mouseWheel', x: boardRect.x + boardRect.width * FOCUS.fx, y: boardRect.y + boardRect.height * FOCUS.fy, deltaX: 0, deltaY: -120 });
  await sleep(80);
}
await shot('zoomed.png');

// Start the demo bot; it walks, shoots units in its way and destroys the SWARM headquarters.
const demo = spawn(join(GAME, 'mvnw.cmd'), ['-q', '-f', join(GAME, 'game-demo-bots', 'pom.xml'), 'exec:java', '-Dexec.mainClass=com.antcolonywars.demo.WinningScenario'], { stdio: ['ignore', 'pipe', 'pipe'], shell: true });
let demoOut = '';
demo.stdout.on('data', (d) => { demoOut += d; });
demo.stderr.on('data', (d) => { demoOut += d; });
let demoDone = false;
demo.on('exit', () => { demoDone = true; });

const start = Date.now();
let frame = 0;
let shots = 0;
let lastRevision = '';
while (!demoDone && Date.now() - start < DEMO_MS) {
  const revision = await evaluate(`document.querySelector('#revision').textContent`);
  if (revision !== lastRevision && Number(revision) >= START_REVISION && shots < MAX_FRAMES) {
    // One frame as the revision lands and one mid-tick, to catch sliding units and flying shots.
    await shot(`frames/f${String(frame).padStart(4, '0')}-r${revision}-a.png`);
    await sleep(60);
    await shot(`frames/f${String(frame).padStart(4, '0')}-r${revision}-b.png`);
    shots += 2;
  }
  lastRevision = revision;
  frame++;
  await sleep(30);
}
if (!demoDone) demo.kill();
const fps = await evaluate(`(() => { const f = window.__fps; f.run = false; return { frames: f.frames, slow: f.slow }; })()`);
console.log('demo finished', demoDone, 'seconds', ((Date.now() - start) / 1000).toFixed(1), 'frames captured', shots, 'raf', JSON.stringify(fps));
console.log(demoOut.split('\n').filter((l) => /Match status|ERROR|Exception/.test(l)).join('\n'));
await sleep(1500);
await shot('after.png');
await evaluate(`document.querySelector('.panel.match-panel') ? true : false`);
const status = await evaluate(`({ status: document.querySelector('#match-status').textContent, winner: document.querySelector('#winner').textContent, revision: document.querySelector('#revision').textContent })`);
console.log('final', JSON.stringify(status));

// Zoom frame rate on the finished board: 30 wheel steps in and out at the board center.
await evaluate(`window.__fps = { frames: 0, slow: 0, last: performance.now(), run: true, t0: performance.now() };
  (function tick(now) { const f = window.__fps; if (!f.run) return; f.frames++; if (now - f.last > 50) f.slow++; f.last = now; requestAnimationFrame(tick); })(performance.now()); true`);
const cx = boardRect.x + boardRect.width / 2;
const cy = boardRect.y + boardRect.height / 2;
for (let i = 0; i < 30; i++) {
  await call('Input.dispatchMouseEvent', { type: 'mouseWheel', x: cx, y: cy, deltaX: 0, deltaY: i < 15 ? -120 : 120 });
  await sleep(50);
}
const zoomFps = await evaluate(`(() => { const f = window.__fps; f.run = false; const s = (performance.now() - f.t0) / 1000; return { fps: +(f.frames / s).toFixed(1), slow: f.slow, seconds: +s.toFixed(2) }; })()`);
console.log('zoom raf', JSON.stringify(zoomFps));
console.log('page errors', errors.length ? errors.slice(0, 10).join('\n') : 'none');

cdp.close();
edge.kill();
process.exit(0);
