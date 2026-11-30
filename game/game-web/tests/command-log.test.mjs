import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import {
  addEntries, commandLabel, eventEntry, filterEntries, iconSvg, kindOf, LOG_ICONS, MAX_LOG_ENTRIES, rejectionEntry,
  selectableSubject,
} from '../src/commandLog.ts';

const event = (sequence, action, team = 'BLUE', unitId = 'blue-1', targetId = null) =>
  ({ sequence, revision: sequence, commandId: `c${sequence}`, action, actorTeamId: team, unitId, targetId });
const rejection = (commandId, extra = {}) => ({
  batchId: null, commandId, subjectId: 'blue-1', action: 'MOVE', error: 'CELL_OCCUPIED',
  errorMessage: 'Ô đích đã có quân.', droppedCount: 0, ...extra,
});

test('each command kind gets its own icon and color class; unknown actions fall back to "other"', () => {
  assert.equal(kindOf('MOVE'), 'move');
  assert.equal(kindOf('ATTACK'), 'attack');
  assert.equal(kindOf('HARVEST'), 'harvest');
  assert.equal(kindOf('BUILD'), 'build');
  assert.equal(kindOf('SPAWN'), 'spawn');
  assert.equal(kindOf('WAIT'), 'wait');
  assert.equal(kindOf('TELEPORT'), 'other');
  assert.equal(kindOf(null), 'other');
  for (const kind of Object.keys(LOG_ICONS)) assert.match(iconSvg(kind), /^<svg class="log-icon"[^>]*><path d="[^"]+"\/><\/svg>$/);
});

test('event lines use the same Vietnamese labels as the queue panel', () => {
  const line = eventEntry(event(12, 'ATTACK', 'RED', 'red-2', 'blue-1'));
  assert.equal(line.title, 'Tấn công');
  assert.equal(line.detail, 'red-2 → blue-1');
  assert.equal(line.tag, '#12');
  assert.equal(line.teamId, 'RED');
  assert.equal(commandLabel({ commandId: 'x', action: 'MOVE', direction: 'RIGHT', type: null, target: null }), 'Đi phải');
  assert.equal(commandLabel({ commandId: 'y', action: 'SPAWN', direction: 'UP', type: 'WORKER', target: 'blue-7' }), 'Tạo quân WORKER lên → blue-7');
});

test('refused commands are orange lines of the viewer team that say what was dropped', () => {
  const line = rejectionEntry(rejection('r1', { droppedCount: 2 }), 'BLUE');
  assert.equal(line.kind, 'rejected');
  assert.equal(line.teamId, 'BLUE');
  assert.equal(line.title, 'Đi bị từ chối');
  assert.equal(line.detail, 'blue-1 · Ô đích đã có quân. Đã bỏ 2 lệnh sau của bot này.');
  assert.equal(rejectionEntry(rejection('r2', { errorMessage: null, action: null }), 'BLUE').detail, 'blue-1 · CELL_OCCUPIED.');
});

test('newest lines go on top, repeats are skipped and the log keeps 50 lines', () => {
  let log = addEntries([], [eventEntry(event(1, 'MOVE')), eventEntry(event(2, 'WAIT'))]);
  assert.deepEqual(log.map((line) => line.key), ['e2', 'e1']);
  log = addEntries(log, [eventEntry(event(2, 'WAIT')), eventEntry(event(3, 'MOVE')), rejectionEntry(rejection('a'), 'BLUE')]);
  assert.deepEqual(log.map((line) => line.key), ['ra', 'e3', 'e2', 'e1']);
  for (let sequence = 4; sequence < 80; sequence++) log = addEntries(log, [eventEntry(event(sequence, 'MOVE'))]);
  assert.equal(log.length, MAX_LOG_ENTRIES);
  assert.equal(log[0].key, 'e79');
});

test('"my team" and "errors only" filters can be combined; a spectator always sees every team', () => {
  const log = addEntries([], [
    eventEntry(event(1, 'MOVE', 'BLUE')),
    eventEntry(event(2, 'MOVE', 'RED', 'red-1')),
    rejectionEntry(rejection('a'), 'BLUE'),
  ]);
  const keys = (filter, team) => filterEntries(log, filter, team).map((line) => line.key);
  assert.deepEqual(keys({ ownOnly: false, errorsOnly: false }, 'BLUE'), ['ra', 'e2', 'e1']);
  assert.deepEqual(keys({ ownOnly: true, errorsOnly: false }, 'BLUE'), ['ra', 'e1']);
  assert.deepEqual(keys({ ownOnly: false, errorsOnly: true }, 'BLUE'), ['ra']);
  assert.deepEqual(keys({ ownOnly: true, errorsOnly: true }, 'RED'), []);
  assert.deepEqual(keys({ ownOnly: true, errorsOnly: false }, null), ['ra', 'e2', 'e1']);
});

test('only lines of the viewer team select a bot on the board', () => {
  assert.equal(selectableSubject(eventEntry(event(1, 'MOVE', 'BLUE', 'blue-3')), 'BLUE'), 'blue-3');
  assert.equal(selectableSubject(eventEntry(event(2, 'MOVE', 'RED', 'red-3')), 'BLUE'), null);
  assert.equal(selectableSubject(eventEntry(event(3, 'MOVE', 'BLUE', 'blue-3')), null), null);
});

test('the log is drawn from the shared module and escapes every server string', async () => {
  const main = await readFile(new URL('../src/main.ts', import.meta.url), 'utf8');
  assert.doesNotMatch(main, /const ACTION_LABELS/);
  assert.match(main, /escapeHtml\(entry\.title\)/);
  assert.match(main, /escapeHtml\(entry\.detail\)/);
  assert.match(main, /escapeHtml\(team\.displayName\)/);
});
