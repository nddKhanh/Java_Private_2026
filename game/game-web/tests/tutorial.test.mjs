import assert from 'node:assert/strict';
import test from 'node:test';
import { areaCamera, screenAt } from '../src/boardStatus.ts';
import { exampleHtml, inlineCode, messageHtml, newGuideKeys, sameArea, tutorialCardHtml } from '../src/tutorial.ts';

const frame = { originX: 40, originY: 40, cellSize: 20 };
const guide = new Map([['spawn-worker', 'bot.spawn(id, "worker", hướng);']]);

function step(overrides = {}) {
  return {
    step: 1, stepCount: 3, id: 'spawn-worker', title: 'Thợ đầu tiên', message: 'Tạo một thợ.',
    example: 'bot.select("hq");', hint: null, mode: 'code', waiting: true, finished: false,
    view: { x: 2, y: 17, w: 6, h: 6 }, arrow: null, highlight: ['hq'], guide: ['spawn-worker'], checks: [], ui: [],
    ...overrides,
  };
}

test('the camera centers the open area and zooms in on it', () => {
  const area = { x: 2, y: 17, w: 6, h: 6 };
  const camera = areaCamera(area, frame, 880, 10);
  const centerX = frame.originX + 5 * frame.cellSize;
  const centerY = frame.originY + 20 * frame.cellSize;

  assert.ok(camera.zoom > 1);
  assert.ok(Math.abs(screenAt(centerX, 880, camera.zoom, camera.scrollX) - 440) < 1e-6);
  assert.ok(Math.abs(screenAt(centerY, 880, camera.zoom, camera.scrollY) - 440) < 1e-6);
});

test('the camera keeps the open area below the part of the board the card covers', () => {
  const area = { x: 2, y: 17, w: 6, h: 6 };
  const camera = areaCamera(area, frame, 880, 10, 0.5);
  const top = screenAt(frame.originY + area.y * frame.cellSize, 880, camera.zoom, camera.scrollY);

  assert.ok(top >= 440 - 1e-6);
});

test('the camera never zooms past the limit', () => {
  assert.equal(areaCamera({ x: 0, y: 0, w: 1, h: 1 }, frame, 880, 3).zoom, 3);
});

test('areas compare by their cells', () => {
  assert.ok(sameArea({ x: 1, y: 2, w: 3, h: 4 }, { x: 1, y: 2, w: 3, h: 4 }));
  assert.ok(!sameArea({ x: 1, y: 2, w: 3, h: 4 }, { x: 1, y: 2, w: 3, h: 5 }));
  assert.ok(sameArea(null, undefined));
  assert.ok(!sameArea(null, { x: 0, y: 0, w: 1, h: 1 }));
});

test('a step waiting for code shows the example, the guide link and how to run it', () => {
  const html = tutorialCardHtml(step(), guide);

  assert.match(html, /Bước 1\/3/);
  assert.match(html, /bot\.select\(&quot;hq&quot;\);/);
  assert.match(html, /data-guide-key="spawn-worker"/);
  assert.match(html, /▶ Chạy/);
  assert.doesNotMatch(html, /data-tutorial="continue"/);
});

test('a reading step shows Continue, and a hint offers to retry the step', () => {
  const html = tutorialCardHtml(step({ mode: 'continue', hint: 'Chưa đủ gỗ.' }), guide);

  assert.match(html, /data-tutorial="continue"/);
  assert.match(html, /data-tutorial="retry"/);
  assert.match(html, /Chưa đủ gỗ\./);
});

test('a running step keeps its text and code without Continue, and the end offers to play again', () => {
  const running = tutorialCardHtml(step({ waiting: false, mode: 'continue' }), guide);

  assert.match(running, /Trận đang chạy/);
  assert.match(running, /bot\.select/);
  assert.doesNotMatch(running, /data-tutorial="continue"/);
  assert.match(tutorialCardHtml(step({ finished: true }), guide), /data-tutorial="restart"/);
});

test('Continue waits until Desktop is found running', () => {
  const setup = step({ mode: 'continue', checks: ['desktop'] });

  assert.match(tutorialCardHtml(setup, guide), /data-tutorial="continue" disabled/);
  assert.match(tutorialCardHtml(setup, guide, { desktop: false }), /Chưa thấy Desktop/);
  assert.match(tutorialCardHtml(setup, guide, { desktop: true }), /data-tutorial="continue">/);
});

test('numbered lines of a message become a list', () => {
  assert.equal(messageHtml('Làm ba việc:\n1. Bật Desktop.\n2. Mở Main.java.'),
    '<p>Làm ba việc:</p><ol><li>Bật Desktop.</li><li>Mở Main.java.</li></ol>');
});

test('a line that is only code becomes a copyable block under its list item', () => {
  const html = messageHtml('1. Bật Desktop:\n`.\\scripts\\start-desktop.ps1`\n2. Mở `Main.java`.');

  assert.match(html, /<li>Bật Desktop:<div class="tutorial-code"><div class="tutorial-code-bar">/);
  assert.match(html, /<pre class="tutorial-code-body"><code>\.\\scripts\\start-desktop\.ps1<\/code>/);
  assert.match(html, /data-copy="\.\\scripts\\start-desktop\.ps1"/);
  assert.match(html, /<li>Mở <code>Main\.java<\/code>\.<\/li>/);
});

test('file and folder names look different from code', () => {
  assert.equal(inlineCode('Mở {student-bot-template} rồi {Main.java}, gọi `bot.mine()`.'),
    'Mở <span class="tutorial-file folder">student-bot-template</span> rồi '
    + '<span class="tutorial-file ">Main.java</span>, gọi <code>bot.mine()</code>.');
});

test('marked example lines stand out and are the only ones copied', () => {
  const html = exampleHtml('public final class Main {\n+    bot.select("hq");\n+    bot.spawn("w1", "worker", 2);\n}');

  assert.match(html, /<span class="code-context">public final class Main \{<\/span>/);
  assert.match(html, /<span class="code-write">    bot\.select\(&quot;hq&quot;\);<\/span>/);
  assert.match(html, /data-copy="bot\.select\(&quot;hq&quot;\);\nbot\.spawn/);
  assert.match(html, /Chép các dòng tô sáng/);
});

test('marks in two places, imports and main, copy the whole file', () => {
  const html = exampleHtml('+import java.util.List;\npublic final class Main {\n+    bot.go("up");\n}');

  assert.match(html, /Chép cả tệp/);
  assert.match(html, /data-copy="import java\.util\.List;\npublic final class Main \{\n    bot\.go/);
});

test('an example without marks is copied whole', () => {
  const html = exampleHtml('bot.go(1);\nbot.mine();');

  assert.match(html, /data-copy="bot\.go\(1\);\nbot\.mine\(\);"/);
  assert.doesNotMatch(html, /code-write/);
});

test('only calls no earlier step showed get an introduction, each once', () => {
  assert.deepEqual(newGuideKeys(['select', 'spawn-worker', 'select'], new Set()), ['select', 'spawn-worker']);
  assert.deepEqual(newGuideKeys(['go', 'mine-wood'], new Set(['go'])), ['mine-wood']);
  assert.deepEqual(newGuideKeys(['hit'], new Set(['hit'])), []);
});

test('step text is escaped', () => {
  assert.match(tutorialCardHtml(step({ message: '<b>x</b>' }), guide), /&lt;b&gt;x&lt;\/b&gt;/);
});
