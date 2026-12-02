import assert from 'node:assert/strict';
import test from 'node:test';
import { readFileSync } from 'node:fs';
import { applyVision, blockers, clearLine, FogMemory, isLit, lightFrom, litCells, litFromRuns } from '../src/vision.ts';

const VISION = { buildings: 10, units: { WORKER: 7, MELEE: 4, RANGED: 4, SIEGE: 8 } };
const TEAMS = [
  { id: 'BLUE', displayName: 'Blue', color: '#00f', factionId: 'NORTH' },
  { id: 'GREEN', displayName: 'Green', color: '#0f0', factionId: 'NORTH' },
  { id: 'RED', displayName: 'Red', color: '#f00', factionId: 'SOUTH' },
];
const unit = (id, teamId, type, x, y, size = 1) => ({
  id, displayName: id, teamId, type, position: { x, y }, hp: 10, facing: 'DOWN', width: size, height: size, maxHp: 10,
});
const tower = (id, teamId, x, y) => ({ id, teamId, type: 'TOWER', position: { x, y }, hp: 10, maxHp: 10 });
const state = (parts = {}) => ({
  matchId: 'm', setupId: 's', rulesVersion: 'r', status: 'RUNNING', winnerTeamId: null, revision: 1, eventSequence: 1,
  simulationTick: 1, mapWidth: 50, mapHeight: 50, teams: TEAMS, units: [], retiredUnitIds: [], headquarters: [],
  resourceNodes: [], buildings: [], projectiles: [], processedCommandIds: [], ...parts,
});

test('light is a circle around the whole footprint', () => {
  const worker = litCells(state({ units: [unit('w', 'BLUE', 'WORKER', 20, 20)] }), new Set(['BLUE']), VISION);
  assert.equal(isLit(worker, 50, 27, 20), true);
  assert.equal(isLit(worker, 50, 25, 24), true);
  assert.equal(isLit(worker, 50, 25, 25), false);
  const siege = litCells(state({ units: [unit('s', 'BLUE', 'SIEGE', 20, 20, 2)] }), new Set(['BLUE']), VISION);
  assert.equal(isLit(siege, 50, 29, 20), true);
  assert.equal(isLit(siege, 50, 30, 20), false);
});

test('a team sees what its whole faction lights and nothing of the enemy beyond it', () => {
  const { state: seen } = applyVision(state({
    units: [
      unit('blue-melee', 'BLUE', 'MELEE', 2, 2),
      unit('green-worker', 'GREEN', 'WORKER', 30, 30),
      unit('red-near-ally', 'RED', 'MELEE', 35, 30),
      unit('red-far', 'RED', 'MELEE', 2, 30),
    ],
    resourceNodes: [
      { id: 'near', type: 'WOOD', position: { x: 3, y: 2 }, amount: 50 },
      { id: 'far', type: 'WOOD', position: { x: 48, y: 2 }, amount: 50 },
    ],
  }), 'BLUE', VISION);
  assert.deepEqual(seen.units.map((item) => item.id), ['blue-melee', 'green-worker', 'red-near-ally']);
  assert.deepEqual(seen.resourceNodes.map((node) => node.amount), [50, undefined]);
});

test('an enemy building stays remembered in the dark and is forgotten once its cell is lit and empty', () => {
  const memory = new FogMemory();
  const scout = (x, buildings) => {
    const view = applyVision(state({ units: [unit('w', 'BLUE', 'WORKER', x, 10)], buildings }), 'BLUE', VISION);
    return memory.merge(view.state, view.lit, 'BLUE');
  };
  assert.deepEqual(scout(10, [tower('t', 'RED', 15, 10)]).state.buildings.map((item) => item.id), ['t']);
  const away = scout(40, [tower('t', 'RED', 15, 10)]);
  assert.deepEqual(away.state.buildings.map((item) => item.id), ['t']);
  assert.equal(away.fog.remembered.has('t'), true);
  assert.deepEqual(scout(10, []).state.buildings, []);
});

const LIGHT_CASES = JSON.parse(readFileSync(new URL('./fixtures/light-cases.json', import.meta.url), 'utf8')).cases;

for (const lightCase of LIGHT_CASES) {
  test(`light case: ${lightCase.name}`, () => {
    const height = lightCase.map.length;
    const width = lightCase.map[0].length;
    const blocked = new Uint8Array(width * height);
    lightCase.map.forEach((row, y) => [...row].forEach((cell, x) => { if (cell === '#') blocked[y * width + x] = 1; }));
    const lit = new Uint8Array(width * height);
    lightCase.sources.forEach((s) => lightFrom(lit, blocked, width, s.x, s.y, s.w, s.h, s.radius));
    const rows = Array.from({ length: height }, (_, y) => Array.from({ length: width }, (_, x) => (lit[y * width + x] ? 'o' : '.')).join(''));
    assert.deepEqual(rows, lightCase.lit);
  });
}

test('a line is clear from one end exactly when it is clear from the other', () => {
  let seed = 7;
  const random = () => { seed = (seed * 1103515245 + 12345) % 2147483648; return seed / 2147483648; };
  const width = 16;
  const blocked = new Uint8Array(width * width).map(() => (random() < 0.25 ? 1 : 0));
  for (let ay = 0; ay < width; ay += 1) {
    for (let ax = 0; ax < width; ax += 1) {
      for (let by = 0; by < width; by += 1) {
        for (let bx = 0; bx < width; bx += 1) {
          assert.equal(clearLine(blocked, width, ax, ay, bx, by), clearLine(blocked, width, bx, by, ax, ay), `${ax},${ay} ${bx},${by}`);
        }
      }
    }
  }
});

test('walls, every standing building and headquarters block light; bridges, mines and units do not', () => {
  const blocked = blockers(state({
    mapWidth: 6, mapHeight: 1, terrain: ['#.....'],
    units: [unit('u', 'BLUE', 'MELEE', 1, 0)],
    buildings: [
      { ...tower('t', 'RED', 2, 0), constructing: true },
      { id: 'b', teamId: 'BLUE', type: 'BRIDGE', position: { x: 3, y: 0 }, hp: 5, maxHp: 5 },
      { id: 'm', teamId: 'RED', type: 'MINE', position: { x: 4, y: 0 }, hp: 5, maxHp: 5 },
    ],
    headquarters: [{ id: 'hq', teamId: 'BLUE', position: { x: 5, y: 0 }, hp: 10, maxHp: 10 }],
  }));
  assert.deepEqual([...blocked], [1, 0, 1, 0, 0, 1]);
});

test('the server runs of lit cells turn back into one flag per cell', () => {
  assert.deepEqual([...litFromRuns([1, 2, 3, 1], 7, 1)], [0, 1, 1, 0, 0, 0, 1]);
  assert.deepEqual([...litFromRuns([0, 2], 2, 1)], [1, 1]);
});
