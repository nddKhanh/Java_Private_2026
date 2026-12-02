// Generates the 50×50 caves of the match against the bot. Both halves are the same turned by half a circle, so the
// player and the bot have the same mines, rivers and distances.
// Usage: node scripts/generate-bot-maps.mjs  → writes game-server/src/main/resources/bot/map-1.json …
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { addBigRiver, addRivers, Cave, MineLayer, mulberry32, scriptJson, total } from './lib/cave.mjs';

const SIZE = 50;
const MAPS = 3;
const START = [
  { type: 'MEAT', count: 4 }, { type: 'WOOD', count: 4 }, { type: 'MEAT', count: 2 }, { type: 'WOOD', count: 2 },
  { type: 'SULFUR', count: 1 }, { type: 'MEAT', count: 1 }, { type: 'WOOD', count: 1 },
];
const SQUARE = [[0, 0], [1, 0], [0, 1], [1, 1]];
const turn = ([x, y]) => [SIZE - 1 - x, SIZE - 1 - y];
const images = (cells) => [cells, cells.map(turn)];

function generate(seed) {
  const random = mulberry32(seed);
  const cave = new Cave(Array.from({ length: SIZE }, () => Array(SIZE).fill('#')));
  const set = (x, y, cell) => {
    if (x < 1 || y < 1 || x >= SIZE - 1 || y >= SIZE - 1) return;
    const [tx, ty] = turn([x, y]);
    cave.grid[y][x] = cell;
    cave.grid[ty][tx] = cell;
  };
  const disc = (x, y, radius) => {
    const reach = Math.ceil(radius);
    for (let dy = -reach; dy <= reach; dy += 1) {
      for (let dx = -reach; dx <= reach; dx += 1) if (dx * dx + dy * dy <= radius * radius + 0.5) set(x + dx, y + dy, '.');
    }
  };
  for (let y = 1; y < SIZE / 2; y += 1) for (let x = 1; x < SIZE - 1; x += 1) set(x, y, random() < 0.47 ? '#' : '.');
  for (let pass = 0; pass < 4; pass += 1) {
    const next = cave.grid.map((row) => [...row]);
    for (let y = 1; y < SIZE - 1; y += 1) {
      for (let x = 1; x < SIZE - 1; x += 1) {
        const rock = cave.around(x, y, 1).filter(([cx, cy]) => cave.at(cx, cy) === '#').length;
        next[y][x] = rock >= 5 ? '#' : rock <= 3 ? '.' : cave.grid[y][x];
      }
    }
    cave.grid = next;
  }
  const near = (value) => value + Math.floor(random() * 5) - 2;
  const base = [7 + Math.floor(random() * 3), 8 + Math.floor(random() * 4)];
  const far = turn(base);
  disc(base[0], base[1], 5.5);
  const halls = [[25, 24], [38, 10], [11, 30], [24, 8]].map(([x, y]) => [near(x), near(y)]);
  halls.forEach(([x, y], index) => disc(x, y, index === 1 || index === 2 ? 5.5 : 5));
  const tunnel = ([x1, y1], [x2, y2]) => {
    let x = x1;
    let y = y1;
    while (x !== x2 || y !== y2) {
      const along = random() < Math.abs(x2 - x) / (Math.abs(x2 - x) + Math.abs(y2 - y));
      if (random() < 0.2) {
        const shift = random() < 0.5 ? 1 : -1;
        if (along) y = Math.max(3, Math.min(SIZE - 4, y + shift));
        else x = Math.max(3, Math.min(SIZE - 4, x + shift));
      } else if (along) x += Math.sign(x2 - x);
      else y += Math.sign(y2 - y);
      disc(x, y, 1.6);
    }
  };
  tunnel(base, halls[0]);
  tunnel(base, halls[3]);
  tunnel(halls[3], halls[1]);
  tunnel(base, halls[2]);
  tunnel(halls[1], far);
  // Floor that no base reaches becomes rock again.
  const reach = cave.walk([base]);
  if (reach[cave.key(far[0], far[1])] < 0) return null;
  for (let y = 0; y < SIZE; y += 1) {
    for (let x = 0; x < SIZE; x += 1) if (cave.grid[y][x] === '.' && reach[cave.key(x, y)] < 0) cave.grid[y][x] = '#';
  }
  const bases = [base, far];
  bases.forEach(([x, y]) => cave.taken.add(cave.key(x, y)));
  if (!cave.connected(bases)) return null;
  const floor = cave.openCount();
  if (floor < 950 || floor > 1500) return null;

  const bosses = [halls[1], halls[2]].flatMap(([x, y]) => {
    const [tx, ty] = turn([x + 1, y + 1]);
    return [{ x, y }, { x: tx, y: ty }];
  });
  const gap = (ax, ay, bx, by) => Math.max(Math.abs(ax - bx), Math.abs(ay - by));
  if (bosses.some((a, i) => bosses.some((b, j) => i !== j && gap(a.x, a.y, b.x, b.y) < 10))) return null;
  if (bosses.some(({ x, y }) => SQUARE.some(([dx, dy]) => cave.at(x + dx, y + dy) !== '.'))) return null;
  if (bosses.some(({ x, y }) => bases.some(([bx, by]) => Math.abs(bx - x) + Math.abs(by - y) < 18))) return null;
  bosses.forEach(({ x, y }) => SQUARE.forEach(([dx, dy]) => cave.taken.add(cave.key(x + dx, y + dy))));
  const away = cave.walk([[base[0] + 1, base[1]]])[cave.key(far[0] - 1, far[1])];
  if (away < 45) return null;

  const clear = (x, y) => bosses.every((boss) => gap(boss.x, boss.y, x, y) > 4);
  // The great river runs from corner to corner between the two bases.
  const big = addBigRiver(cave, bases, random, [25, 24], [SIZE - 3 - Math.floor(random() * 8), 1], { images, fords: 1, keep: clear });
  if (big < 110) return null;
  const wet = big + addRivers(cave, bases, random, 1, images, clear);
  const mines = new MineLayer(cave, bases, random, images);
  if (mines.besideBosses([bosses[0], bosses[2]]).length) return null;
  mines.nearBases(START, 6, 16, [base]);
  mines.scatter(24);
  const rocks = mines.hide(12, 6);
  if (rocks.length < 8 || !cave.connected(bases)) return null;
  return {
    script: {
      map: `${SIZE}x${SIZE}`,
      teams: 2,
      accountsPerTeam: 1,
      headquarters: [{ team: 1, x: base[0], y: base[1] }, { team: 2, x: far[0], y: far[1] }],
      bosses,
      rocks,
      resources: mines.resources,
      terrain: cave.grid.map((row) => row.join('')),
    },
    note: `floor ${floor} walk ${away} river ${wet} mines ${mines.resources.length} hidden ${rocks.length} ${JSON.stringify(total(mines.resources))}`,
  };
}

const out = fileURLToPath(new URL('../game-server/src/main/resources/bot/', import.meta.url));
mkdirSync(out, { recursive: true });
let made = 0;
for (let seed = 1; made < MAPS && seed < 4000; seed += 1) {
  const result = generate(seed);
  if (!result) continue;
  made += 1;
  writeFileSync(`${out}map-${made}.json`, scriptJson(result.script));
  console.log(`map-${made}`, 'seed', seed, result.note);
}
if (made < MAPS) throw new Error(`Only ${made} maps fit`);
