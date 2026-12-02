// Fills the cave maps after their generators ran: replaces their mines with many zigzag mines of 80 per cell, puts 30
// cells of mixed ones around each boss, hides single mines behind rocks and adds rivers. Passages stay open on foot and for
// a 2×2 siege engine. Run the generators first: running this twice on a map adds its rivers and pockets twice.
// Usage: node scripts/enrich-cave-maps.mjs  → rewrites game-web/src/maps/*.json
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { addBigRiver, addRivers, Cave, edgeCell, MineLayer, mulberry32, scriptJson, total } from './lib/cave.mjs';

const MAPS = {
  'hang-hai-canh': { seed: 11, rivers: 0, hidden: 12, perMine: 40, mirror: true },
  'hang-tu-do': { seed: 12, big: 2, rivers: 5, hidden: 16, perMine: 38 },
  'hang-dong-minh': { seed: 13, big: 2, rivers: 5, hidden: 16, perMine: 38 },
  'hang-sau': { seed: 14, big: 3, rivers: 12, hidden: 30, perMine: 60 },
};
const START = [
  { type: 'MEAT', count: 4 }, { type: 'WOOD', count: 4 }, { type: 'MEAT', count: 2 }, { type: 'WOOD', count: 2 },
  { type: 'SULFUR', count: 1 }, { type: 'MEAT', count: 1 }, { type: 'WOOD', count: 1 },
];

for (const [name, options] of Object.entries(MAPS)) {
  const file = fileURLToPath(new URL(`../game-web/src/maps/${name}.json`, import.meta.url));
  const script = JSON.parse(readFileSync(file, 'utf8'));
  const random = mulberry32(options.seed);
  const cave = new Cave(script.terrain.map((row) => [...row]));
  const bases = script.headquarters.map(({ x, y }) => [x, y]);
  const images = options.mirror
    ? (cells) => [cells, cells.map(([x, y]) => [cave.size - 1 - x, y])]
    : (cells) => [cells];
  const take = (x, y) => cave.taken.add(cave.key(x, y));
  bases.forEach(([x, y]) => take(x, y));
  (script.rocks ?? []).forEach(({ x, y }) => take(x, y));
  script.bosses.forEach(({ x, y }) => [[0, 0], [1, 0], [0, 1], [1, 1]].forEach(([dx, dy]) => take(x + dx, y + dy)));
  const farFromBoss = (x, y) => script.bosses.every((boss) => Math.max(Math.abs(boss.x - x), Math.abs(boss.y - y)) > 5);
  let wide = 0;
  for (let river = 0, attempt = 0; river < (options.big ?? 0) && attempt < 60; attempt += 1) {
    const angle = random() * Math.PI * 2;
    const cells = addBigRiver(cave, bases, random, edgeCell(cave.size, angle), edgeCell(cave.size, angle + Math.PI * (0.75 + random() * 0.5)),
      { fords: Math.round(cave.size / 30), radius: 2, keep: farFromBoss });
    if (cells > cave.size * 1.5) { river += 1; wide += cells; }
  }
  const wet = wide + addRivers(cave, bases, random, options.rivers, images, farFromBoss);
  const mines = new MineLayer(cave, bases, random);
  const missed = mines.besideBosses(script.bosses);
  mines.images = images;
  // A mirrored map serves the left bases; their mirror images serve the right ones.
  mines.nearBases(START, 7, 18, options.mirror ? bases.filter(([x]) => x < cave.size / 2) : bases);
  mines.scatter(options.perMine);
  const rocks = mines.hide(options.hidden);
  writeFileSync(file, scriptJson({
    ...script, accountsPerTeam: 5, resources: mines.resources, rocks: [...(script.rocks ?? []), ...rocks],
    terrain: cave.grid.map((row) => row.join('')),
  }));
  console.log(name, 'big', wide, 'river', wet, 'mines', mines.resources.length, 'hidden', rocks.length, 'bosses short of mines', missed.length, total(mines.resources));
}
