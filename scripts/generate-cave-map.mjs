// Generates the "Hang hai cánh" map script: 80×80, two factions of five teams, each team in its own chamber.
// Chambers open onto a shared faction hall; three fords guarded by bosses cross the central river,
// with flank tunnels along the top and bottom. The right half mirrors the left.
// Usage: node scripts/generate-cave-map.mjs  → writes game-web/src/maps/hang-hai-canh.json
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const SIZE = 80;
const RIVER = [38, 39, 40, 41];
const FORDS = [12, 38, 64];
const CHAMBERS = [2, 18, 34, 50, 66];
const grid = Array.from({ length: SIZE }, () => Array(SIZE).fill('#'));

/** Carves a rectangle on the left half and its mirror on the right half. */
function carve(x1, y1, x2, y2, cell = '.') {
  for (let y = y1; y <= y2; y += 1) {
    for (let x = x1; x <= x2; x += 1) {
      grid[y][x] = cell;
      grid[y][SIZE - 1 - x] = cell;
    }
  }
}

// Team chambers along the outer edge, each linked to the hall by a short tunnel.
for (const top of CHAMBERS) {
  carve(1, top, 11, top + 11);
  carve(12, top + 5, 15, top + 7);
}
// Faction hall with rock pillars that break up the open floor.
carve(16, 6, 34, 73);
for (const [px, py] of [[20, 14], [28, 22], [20, 30], [28, 46], [20, 54], [28, 62], [24, 38]]) {
  for (let y = py; y < py + 3; y += 1) for (let x = px; x < px + 3; x += 1) {
    grid[y][x] = '#';
    grid[y][SIZE - 1 - x] = '#';
  }
}
// Openings from the hall to each ford, and two river banks where teams can bridge.
for (const ford of FORDS) carve(35, ford, 37, ford + 3);
for (const bank of [25, 51]) carve(35, bank, 37, bank + 3);
// Flank tunnels: from the hall up to the top edge and down to the bottom edge, across the river.
carve(30, 1, 31, 5);
carve(30, 1, 37, 2);
carve(30, 74, 31, 78);
carve(30, 77, 37, 78);
// The river runs the full height; fords and flank crossings are dry.
for (let y = 0; y < SIZE; y += 1) for (const x of RIVER) grid[y][x] = '~';
for (const ford of FORDS) for (let y = ford; y < ford + 4; y += 1) for (const x of RIVER) grid[y][x] = '.';
for (const y of [1, 2, 77, 78]) for (const x of RIVER) grid[y][x] = '.';
// Rock above and below the flank crossings keeps them narrow.
for (const y of [0, 79]) for (const x of RIVER) grid[y][x] = '#';

const mirrorX = (x) => SIZE - 1 - x;
const headquarters = CHAMBERS.flatMap((top, index) => [
  { team: index + 1, x: 3, y: top + 5 },
  { team: index + 6, x: mirrorX(3), y: top + 5 },
]);
const resources = [];
for (const ford of FORDS) {
  for (const [x, type] of [[36, 'WOOD'], [37, 'MEAT']]) {
    resources.push({ x, y: ford + 1, amount: 1000, type });
    resources.push({ x: mirrorX(x), y: ford + 2, amount: 1000, type });
  }
  // Ore blocks every unit but workers, so each ford mouth keeps two clear rows for a 2×2 siege engine.
  resources.push({ x: 35, y: ford, amount: 400, type: 'SULFUR' });
  resources.push({ x: mirrorX(35), y: ford + 3, amount: 400, type: 'SULFUR' });
}
for (const y of [10, 40, 69]) {
  resources.push({ x: 17, y, amount: 600, type: 'WOOD' });
  resources.push({ x: mirrorX(17), y, amount: 600, type: 'WOOD' });
}
const bosses = FORDS.map((ford) => ({ x: 39, y: ford + 1 }));

const script = {
  map: `${SIZE}x${SIZE}`,
  teams: 10,
  accountsPerTeam: 3,
  headquarters,
  resources,
  bosses,
  terrain: grid.map((row) => row.join('')),
};
const out = fileURLToPath(new URL('../game-web/src/maps/', import.meta.url));
mkdirSync(out, { recursive: true });
writeFileSync(`${out}hang-hai-canh.json`, `${JSON.stringify(script, null, 2)}\n`);
console.log('written', `${out}hang-hai-canh.json`);
