import assert from 'node:assert/strict';
import test from 'node:test';
import { withTerrain } from '../src/terrain.ts';

const state = (terrain) => ({ matchId: 'm', mapWidth: 2, mapHeight: 1, units: [], ...(terrain === undefined ? {} : { terrain }) });

test('a state sent without terrain keeps the last terrain', () => {
  assert.deepEqual(withTerrain(state(undefined), ['.#']).terrain, ['.#']);
});

test('a state that brings terrain uses it, and an empty list still means all ground', () => {
  assert.deepEqual(withTerrain(state(['#.']), ['.#']).terrain, ['#.']);
  assert.deepEqual(withTerrain(state([]), ['.#']).terrain, []);
  assert.equal(withTerrain(state(undefined), undefined).terrain, undefined);
});
