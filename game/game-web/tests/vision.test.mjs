import assert from 'node:assert/strict';
import test from 'node:test';
import { applyVision, FogMemory, isLit, litCells } from '../src/vision.ts';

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
