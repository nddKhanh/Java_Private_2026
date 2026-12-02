// Generates the 50×50 caves of matches against bots with three to five teams. Bases lie on a ring around the middle,
// where the bosses live; every base gets the same mines nearby and about the same walk to its nearest enemy.
// Usage: node scripts/generate-bot-team-maps.mjs  → writes game-server/src/main/resources/bot/teams-3-1.json …
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { addBigRiver, addRivers, Cave, edgeCell, MineLayer, mulberry32, scriptJson, total } from './lib/cave.mjs';

const SIZE = 50;
const MAPS = 2;
const START = [
  { type: 'MEAT', count: 4 }, { type: 'WOOD', count: 4 }, { type: 'MEAT', count: 2 }, { type: 'WOOD', count: 2 },
  { type: 'SULFUR', count: 1 }, { type: 'MEAT', count: 1 }, { type: 'WOOD', count: 1 },
];
const SQUARE = [[0, 0], [1, 0], [0, 1], [1, 1]];
const gap = (ax, ay, bx, by) => Math.max(Math.abs(ax - bx), Math.abs(ay - by));

function generate(teams, seed) {
  const random = mulberry32(seed);
  const cave = new Cave(Array.from({ length: SIZE }, () => Array(SIZE).fill('#')));
  const set = (x, y, cell) => { if (x >= 1 && y >= 1 && x < SIZE - 1 && y < SIZE - 1) cave.grid[y][x] = cell; };
  const disc = (x, y, radius) => {
    const reach = Math.ceil(radius);
    for (let dy = -reach; dy <= reach; dy += 1) {
      for (let dx = -reach; dx <= reach; dx += 1) if (dx * dx + dy * dy <= radius * radius + 0.5) set(x + dx, y + dy, '.');
    }
  };
  for (let y = 1; y < SIZE - 1; y += 1) for (let x = 1; x < SIZE - 1; x += 1) set(x, y, random() < 0.47 ? '#' : '.');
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
  const start = random() * Math.PI * 2;
  const bases = Array.from({ length: teams }, (_, index) => {
    const angle = start + (index * Math.PI * 2) / teams;
    return [Math.round(24.5 + Math.cos(angle) * 18), Math.round(24.5 + Math.sin(angle) * 18)];
  });
  const turn = random() * Math.PI;
  const halls = [0, Math.PI].map((side) => [
    Math.round(24 + Math.cos(turn + side) * 6), Math.round(24 + Math.sin(turn + side) * 6),
  ]);
  halls.forEach(([x, y]) => disc(x, y, 5));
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
  bases.forEach((base, index) => {
    disc(base[0], base[1], 5);
    tunnel(base, bases[(index + 1) % teams]);
    tunnel(base, halls[index % 2]);
  });
  tunnel(halls[0], halls[1]);
  const reach = cave.walk([bases[0]]);
  for (let y = 0; y < SIZE; y += 1) {
    for (let x = 0; x < SIZE; x += 1) if (cave.grid[y][x] === '.' && reach[cave.key(x, y)] < 0) cave.grid[y][x] = '#';
  }
  bases.forEach(([x, y]) => cave.taken.add(cave.key(x, y)));
  const bosses = halls.map(([x, y]) => ({ x, y }));
  if (bosses.some(({ x, y }) => SQUARE.some(([dx, dy]) => cave.at(x + dx, y + dy) !== '.'))) return null;
  if (bosses.some(({ x, y }) => bases.some(([bx, by]) => gap(x, y, bx, by) < 9))) return null;
  bosses.forEach(({ x, y }) => SQUARE.forEach(([dx, dy]) => cave.taken.add(cave.key(x + dx, y + dy))));
  if (!cave.connected(bases)) return null;
  const floor = cave.openCount();
  if (floor < 1150 || floor > 1700) return null;

  // A great river crosses the whole map between the bases.
  const clear = (x, y) => bosses.every((boss) => gap(boss.x, boss.y, x, y) > 4);
  const bank = start + Math.PI / teams;
  const big = addBigRiver(cave, bases, random, edgeCell(SIZE, bank), edgeCell(SIZE, bank + Math.PI + (teams % 2 ? Math.PI / teams : 0)),
    { fords: 3, keep: clear });
  if (big < 90) return null;

  // Every base walks about as far to its nearest enemy, and to the bosses in the middle.
  const fair = (distances, ratio) => Math.max(...distances) <= Math.min(...distances) * ratio;
  const nearest = [];
  const middle = [];
  for (const [bx, by] of bases) {
    const steps = cave.walk(cave.around(bx, by, 1));
    const to = (x, y) => Math.min(...cave.around(x, y, 2).filter(([cx, cy]) => cave.inside(cx, cy))
      .map(([cx, cy]) => steps[cave.key(cx, cy)]).filter((value) => value >= 0));
    nearest.push(Math.min(...bases.filter(([x, y]) => x !== bx || y !== by).map(([x, y]) => to(x, y))));
    middle.push(Math.min(...bosses.map(({ x, y }) => to(x, y))));
  }
  if (!fair(nearest, 1.35) || !fair(middle, 1.7) || Math.min(...nearest) < 14) return null;

  const wet = big + addRivers(cave, bases, random, 2, undefined, clear);
  const mines = new MineLayer(cave, bases, random);
  if (mines.besideBosses(bosses).length) return null;
  const before = mines.resources.length;
  mines.nearBases(START, 6, 14);
  if (mines.resources.length - before < START.length * teams) return null;
  mines.scatter(22);
  const rocks = mines.hide(teams * 3, 6);
  if (rocks.length < teams * 2 || !cave.connected(bases)) return null;
  return {
    script: {
      map: `${SIZE}x${SIZE}`,
      teams,
      accountsPerTeam: 5,
      factions: bases.map((_, index) => `FACTION_${index + 1}`),
      shuffleHeadquarters: true,
      headquarters: bases.map(([x, y], index) => ({ team: index + 1, x, y })),
      bosses,
      rocks,
      resources: mines.resources,
      terrain: cave.grid.map((row) => row.join('')),
    },
    note: `floor ${floor} nearest ${nearest} bosses ${middle} river ${wet} mines ${mines.resources.length} ${JSON.stringify(total(mines.resources))}`,
  };
}

const out = fileURLToPath(new URL('../game-server/src/main/resources/bot/', import.meta.url));
mkdirSync(out, { recursive: true });
for (const teams of [3, 4, 5]) {
  let made = 0;
  for (let seed = 1; made < MAPS && seed < 6000; seed += 1) {
    const result = generate(teams, seed * 10 + teams);
    if (!result) continue;
    made += 1;
    writeFileSync(`${out}teams-${teams}-${made}.json`, scriptJson(result.script));
    console.log(`teams-${teams}-${made}`, 'seed', seed, result.note);
  }
  if (made < MAPS) throw new Error(`Only ${made} maps for ${teams} teams fit`);
}
