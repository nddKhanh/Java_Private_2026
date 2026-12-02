import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import { diffEntities, headquartersFell, MOVE_MS, headingOf, projectileOrigin, projectileTarget, snapshotEntities } from '../src/boardDiff.ts';

const unit = (id, x, y, hp = 3, extra = {}) => ({
  id, displayName: id, teamId: 'BLUE', type: 'WORKER', position: { x, y }, hp, facing: 'RIGHT', width: 1, height: 1, maxHp: 3, ...extra,
});
const state = (parts = {}) => ({
  matchId: 'm', setupId: 's', rulesVersion: '1', status: 'RUNNING', winnerTeamId: null, revision: 1, eventSequence: 1,
  simulationTick: 1, mapWidth: 12, mapHeight: 12, teams: [], units: [], retiredUnitIds: [], headquarters: [],
  resourceNodes: [], buildings: [], projectiles: [], processedCommandIds: [], ...parts,
});
const byId = (changes) => Object.fromEntries(changes.map((change) => [change.id, change]));

test('the slide lasts one simulation tick', () => {
  assert.equal(MOVE_MS, 250);
});

test('a state that did not change produces only quiet updates', () => {
  const snapshot = snapshotEntities(state({ units: [unit('a', 1, 1)] }));
  assert.deepEqual(diffEntities(snapshot, snapshot), [
    { type: 'update', id: 'a', group: 'unit', moved: false, damaged: false },
  ]);
});

test('new, moved, hit and gone entities are told apart by id', () => {
  const before = snapshotEntities(state({
    units: [unit('walker', 1, 1), unit('target', 4, 4), unit('victim', 6, 6, 1)],
    resourceNodes: [{ id: 'wood-1', type: 'WOOD', position: { x: 2, y: 2 }, amount: 3 }],
    projectiles: [{ id: 'shot', teamId: 'RED', sourceUnitId: 'r', targetId: 'target', position: { x: 4, y: 2 }, damage: 1 }],
  }));
  const after = snapshotEntities(state({
    units: [unit('walker', 2, 1), unit('target', 4, 4, 2), unit('victim', 6, 6, 0), unit('fresh', 0, 1)],
    resourceNodes: [],
    projectiles: [],
  }));
  const changes = byId(diffEntities(before, after));
  assert.deepEqual(changes.walker, { type: 'update', id: 'walker', group: 'unit', moved: true, damaged: false });
  assert.deepEqual(changes.target, { type: 'update', id: 'target', group: 'unit', moved: false, damaged: true });
  assert.deepEqual(changes.fresh, { type: 'create', id: 'fresh', group: 'unit' });
  // A unit at 0 HP leaves the board with the break effect; a spent shot or empty resource just goes.
  assert.deepEqual(changes.victim, { type: 'remove', id: 'victim', group: 'unit', destroyed: true });
  assert.deepEqual(changes.shot, { type: 'remove', id: 'shot', group: 'projectile', destroyed: false });
  assert.deepEqual(changes['wood-1'], { type: 'remove', id: 'wood-1', group: 'resource', destroyed: false });
});

test('a projectile keeps its id while it flies, so it moves instead of being recreated', () => {
  const shot = (x) => ({ id: 'shot', teamId: 'RED', sourceUnitId: 'r', targetId: 't', position: { x, y: 3 }, damage: 1 });
  const changes = diffEntities(snapshotEntities(state({ projectiles: [shot(3)] })), snapshotEntities(state({ projectiles: [shot(4)] })));
  assert.deepEqual(changes, [{ type: 'update', id: 'shot', group: 'projectile', moved: true, damaged: false }]);
});

test('destroyed buildings leave the board; a fallen headquarters stays as a ruin', () => {
  const hq = (hp) => ({ id: 'hq-1', teamId: 'BLUE', position: { x: 0, y: 0 }, hp, maxHp: 3 });
  const wall = (hp) => ({ id: 'wall', teamId: 'BLUE', type: 'WALL', position: { x: 1, y: 0 }, hp, maxHp: 5 });
  const before = snapshotEntities(state({ headquarters: [hq(1)], buildings: [wall(1)] }));
  const after = snapshotEntities(state({ headquarters: [hq(0)], buildings: [wall(0)] }));
  const changes = byId(diffEntities(before, after));
  assert.deepEqual(changes.wall, { type: 'remove', id: 'wall', group: 'building', destroyed: true });
  assert.equal(changes['hq-1'].type, 'update');
  assert.equal(changes['hq-1'].damaged, true);
  assert.equal(headquartersFell(before.get('hq-1'), after.get('hq-1')), true);
  assert.equal(headquartersFell(after.get('hq-1'), after.get('hq-1')), false);
});

test('a new shot starts from the unit or tower that fired it', () => {
  const projectile = (sourceUnitId) => ({ id: 'p', teamId: 'BLUE', sourceUnitId, targetId: 't', position: { x: 5, y: 5 }, damage: 1 });
  assert.deepEqual(projectileOrigin(state({ units: [unit('archer', 3, 5)], projectiles: [projectile('archer')] }), 'p'), { x: 3, y: 5 });
  assert.deepEqual(projectileOrigin(state({ units: [unit('siege', 2, 2, 3, { width: 2, height: 2 })], projectiles: [projectile('siege')] }), 'p'), { x: 2.5, y: 2.5 });
  const tower = { id: 'tower-1', teamId: 'BLUE', type: 'TOWER', position: { x: 7, y: 1 }, hp: 5, maxHp: 5 };
  assert.deepEqual(projectileOrigin(state({ buildings: [tower], projectiles: [projectile('tower-1')] }), 'p'), { x: 7, y: 1 });
  assert.equal(projectileOrigin(state({ projectiles: [projectile('gone')] }), 'p'), null);
});

test('the board keeps objects by id and skips piled-up animations when the tab returns', async () => {
  const source = await readFile(new URL('../src/BattleScene.ts', import.meta.url), 'utf8');
  assert.doesNotMatch(source, /children\.removeAll/);
  assert.match(source, /private readonly views = new Map<string, EntityView>\(\)/);
  assert.match(source, /diffEntities\(this\.shown, next\)/);
  assert.match(source, /if \(!document\.hidden\) this\.skipToLatest\(\);/);
  assert.match(source, /this\.tweens\.killAll\(\);/);
  assert.match(source, /this\.sync\(state, !document\.hidden\)/);
});

test('a shot flies to the center of the entity it was fired at and points at it', () => {
  const shot = { id: 'p', teamId: 'BLUE', sourceUnitId: 'archer', targetId: 'boss', position: { x: 1, y: 0 }, targetPosition: { x: 4, y: 2 }, damage: 1 };
  const boss = unit('boss', 4, 2, 3, { width: 2, height: 2 });

  assert.deepEqual(projectileTarget(state({ units: [boss], projectiles: [shot] }), 'p'), { x: 4.5, y: 2.5 });
  assert.deepEqual(projectileTarget(state({ projectiles: [shot] }), 'p'), { x: 4, y: 2 });
  assert.equal(headingOf({ x: 0, y: 0 }, { x: 4, y: 2 }), (Math.atan2(2, 4) * 180) / Math.PI);
  assert.equal(headingOf({ x: 3, y: 3 }, { x: 0, y: 3 }), 180);
});
