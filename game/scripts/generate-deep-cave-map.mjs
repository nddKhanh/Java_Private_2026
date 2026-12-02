// Generates the cave map scripts: ten teams whose bases lie scattered in a cave, about the same distance apart. The cave comes from smoothed noise; winding tunnels join the bases, side chambers hold large
// mines guarded by bosses, a few lakes break up the floor, and rock plugs (breakable rocks) close shortcut tunnels.
// The script checks its own map: every base reaches every other one with a 2×2 siege engine before any rock is
// broken, and the walk to the nearest base is about the same everywhere. A seed that fails is skipped for the next.
// Usage: node scripts/generate-deep-cave-map.mjs [preset] [seed]  → writes game-web/src/maps/<preset>.json
//   hang-sau        200×200, two factions of five teams (the default)
//   hang-tu-do      100×100, every team on its own
//   hang-dong-minh  100×100, five alliances of two teams whose bases sit side by side
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

/**
 * spacing: distance the bases are pushed toward; nearest: shortest and longest walk from a base to its nearest enemy
 * base, and how much they may differ; mineDistance: walking distance from a base to its own wood and meat;
 * hubs: large mines with their count, distance from bases and from each other, chamber radius and amounts;
 * alliances: teams per faction (1 for every team on its own, 0 for two halves).
 */
const PRESETS = {
  'hang-sau': {
    size: 200, spacing: 58, baseRadius: 8, edge: 14, nearest: [45, 90, 1.4], mineDistance: [11, 15],
    hubs: { count: 4, fromBase: 30, apart: 45, radius: 6, ore: 600, food: 1500 },
    lakes: { count: 5, fromBase: 18, fromHub: 12, radius: [2.5, 5] }, shortcuts: 5, alliances: 0, seed: 2026,
  },
  'hang-tu-do': {
    size: 100, spacing: 29, baseRadius: 5, edge: 8, nearest: [22, 50, 1.6], mineDistance: [7, 10],
    hubs: { count: 2, fromBase: 16, apart: 30, radius: 4, ore: 400, food: 1000 },
    lakes: { count: 3, fromBase: 10, fromHub: 8, radius: [1.5, 3] }, shortcuts: 4, alliances: 1, seed: 100,
  },
  'hang-dong-minh': {
    size: 100, spacing: 29, baseRadius: 5, edge: 8, nearest: [22, 55, 1.7], mineDistance: [7, 10],
    hubs: { count: 2, fromBase: 16, apart: 30, radius: 4, ore: 400, food: 1000 },
    lakes: { count: 3, fromBase: 10, fromHub: 8, radius: [1.5, 3] }, shortcuts: 4, alliances: 2, seed: 200,
  },
};
const NAME = process.argv[2] ?? 'hang-sau';
const PRESET = PRESETS[NAME];
if (!PRESET) throw new Error(`Unknown preset ${NAME}; use one of ${Object.keys(PRESETS).join(', ')}`);
const SIZE = PRESET.size;
const TEAMS = 10;
const SPACING = PRESET.spacing;
const BASE_RADIUS = PRESET.baseRadius;
/** Share of rock in the starting noise; more rock leaves separate caves that only the tunnels join. */
const ROCK_SHARE = Number(process.env.ROCK_SHARE ?? 0.52);
const EDGE = PRESET.edge;
const [NEAREST_MIN, NEAREST_MAX, NEAREST_RATIO] = PRESET.nearest;
const MINE_DISTANCE = PRESET.mineDistance;
/** Faction of each team in order; null leaves the server's default of two halves. */
const FACTIONS = PRESET.alliances === 0 ? null
  : Array.from({ length: TEAMS }, (_, index) => `FACTION_${Math.floor(index / PRESET.alliances) + 1}`);

function generate(seed) {
  const random = mulberry32(seed);
  const grid = Array.from({ length: SIZE }, () => Array(SIZE).fill('#'));
  const inside = (x, y) => x >= 0 && y >= 0 && x < SIZE && y < SIZE;
  const at = (x, y) => (inside(x, y) ? grid[y][x] : '#');

  // 1. Noise smoothed into caves; a two-cell rock rim keeps the map closed.
  for (let y = 2; y < SIZE - 2; y += 1) for (let x = 2; x < SIZE - 2; x += 1) grid[y][x] = random() < ROCK_SHARE ? '#' : '.';
  for (let pass = 0; pass < 5; pass += 1) {
    const next = grid.map((row) => [...row]);
    for (let y = 2; y < SIZE - 2; y += 1) {
      for (let x = 2; x < SIZE - 2; x += 1) {
        let rock = 0;
        for (let dy = -1; dy <= 1; dy += 1) for (let dx = -1; dx <= 1; dx += 1) if ((dx || dy) && at(x + dx, y + dy) === '#') rock += 1;
        if (rock >= 5) next[y][x] = '#';
        else if (rock <= 3) next[y][x] = '.';
      }
    }
    grid.splice(0, SIZE, ...next);
  }

  // 2. Ten bases scattered at random, then pushed apart until they sit about SPACING cells from their neighbors.
  const bases = Array.from({ length: TEAMS }, () => ({ x: EDGE + random() * (SIZE - 2 * EDGE), y: EDGE + random() * (SIZE - 2 * EDGE) }));
  for (let round = 0; round < 400; round += 1) {
    for (const base of bases) {
      let fx = 0;
      let fy = 0;
      for (const other of bases) {
        if (other === base) continue;
        const dx = base.x - other.x;
        const dy = base.y - other.y;
        const distance = Math.hypot(dx, dy) || 0.01;
        if (distance < SPACING) {
          fx += (dx / distance) * (SPACING - distance) * 0.1;
          fy += (dy / distance) * (SPACING - distance) * 0.1;
        }
      }
      base.x = clamp(base.x + fx, EDGE, SIZE - 1 - EDGE);
      base.y = clamp(base.y + fy, EDGE, SIZE - 1 - EDGE);
    }
  }
  bases.forEach((base) => { base.x = Math.round(base.x); base.y = Math.round(base.y); });
  // Allies take bases next to each other: the closest free pair goes to the next alliance, and so on.
  if (PRESET.alliances === 2) {
    const left = [...bases];
    const paired = [];
    while (left.length) {
      let best = null;
      for (let a = 0; a < left.length; a += 1) {
        for (let b = a + 1; b < left.length; b += 1) {
          const d = Math.hypot(left[a].x - left[b].x, left[a].y - left[b].y);
          if (!best || d < best.d) best = { a, b, d };
        }
      }
      paired.push(left[best.a], left[best.b]);
      left.splice(best.b, 1);
      left.splice(best.a, 1);
    }
    bases.splice(0, TEAMS, ...paired);
  }
  const factionOf = (index) => (FACTIONS ? FACTIONS[index] : index < TEAMS / 2 ? 'FACTION_1' : 'FACTION_2');

  const disk = (cx, cy, radius, cell, only) => {
    for (let y = Math.floor(cy - radius); y <= Math.ceil(cy + radius); y += 1) {
      for (let x = Math.floor(cx - radius); x <= Math.ceil(cx + radius); x += 1) {
        if (x < 2 || y < 2 || x >= SIZE - 2 || y >= SIZE - 2) continue;
        if ((x - cx) ** 2 + (y - cy) ** 2 > radius * radius) continue;
        if (only && !only(grid[y][x])) continue;
        grid[y][x] = cell;
      }
    }
  };
  /** A winding tunnel three cells wide, wide enough for a siege engine; returns the cells along its middle. */
  const tunnel = (from, to) => {
    const path = [];
    let x = from.x;
    let y = from.y;
    let wander = 0;
    for (let step = 0; step < SIZE * 4 && Math.hypot(to.x - x, to.y - y) > 1.5; step += 1) {
      wander = clamp(wander + (random() - 0.5) * 0.5, -1.1, 1.1);
      const heading = Math.atan2(to.y - y, to.x - x) + wander;
      x = clamp(x + Math.cos(heading), 3, SIZE - 4);
      y = clamp(y + Math.sin(heading), 3, SIZE - 4);
      disk(x, y, 1.6, '.');
      path.push({ x: Math.round(x), y: Math.round(y) });
    }
    return path;
  };

  // 3. Base chambers and the tunnels between them: a spanning tree plus each base's second nearest neighbor.
  for (const base of bases) disk(base.x, base.y, BASE_RADIUS, '.');
  const edges = new Set();
  const key = (a, b) => (a < b ? `${a}-${b}` : `${b}-${a}`);
  const linked = new Set([0]);
  while (linked.size < TEAMS) {
    let best = null;
    for (const a of linked) {
      for (let b = 0; b < TEAMS; b += 1) {
        if (linked.has(b)) continue;
        const distance = Math.hypot(bases[a].x - bases[b].x, bases[a].y - bases[b].y);
        if (!best || distance < best.distance) best = { a, b, distance };
      }
    }
    linked.add(best.b);
    edges.add(key(best.a, best.b));
  }
  // Allies share a tunnel of their own.
  if (PRESET.alliances === 2) for (let index = 0; index < TEAMS; index += 2) edges.add(key(index, index + 1));
  bases.forEach((base, index) => {
    const second = bases.map((other, j) => ({ j, d: Math.hypot(base.x - other.x, base.y - other.y) }))
      .filter((item) => item.j !== index).sort((p, q) => p.d - q.d)[1];
    edges.add(key(index, second.j));
  });
  for (const edge of edges) {
    const [a, b] = edge.split('-').map(Number);
    tunnel(bases[a], bases[b]);
  }

  // 4. Large mines in side chambers far from every base, each guarded by a boss and joined to its two nearest bases.
  const hubs = [];
  const margin = Math.round(SIZE / 10);
  for (let attempt = 0; attempt < 4000 && hubs.length < PRESET.hubs.count; attempt += 1) {
    const point = { x: Math.round(margin + random() * (SIZE - 2 * margin)), y: Math.round(margin + random() * (SIZE - 2 * margin)) };
    if (bases.some((base) => Math.hypot(base.x - point.x, base.y - point.y) < PRESET.hubs.fromBase)) continue;
    if (hubs.some((hub) => Math.hypot(hub.x - point.x, hub.y - point.y) < PRESET.hubs.apart)) continue;
    hubs.push(point);
  }
  for (const hub of hubs) {
    disk(hub.x, hub.y, PRESET.hubs.radius, '.');
    bases.map((base) => ({ base, d: Math.hypot(base.x - hub.x, base.y - hub.y) }))
      .sort((p, q) => p.d - q.d).slice(0, 2).forEach(({ base }) => tunnel(hub, base));
  }

  // Floor that no base can reach is filled in, so the cave has no sealed pockets.
  const reach = flood(grid, bases[0], (cell) => cell !== '#');
  for (let y = 0; y < SIZE; y += 1) for (let x = 0; x < SIZE; x += 1) if (!reach[y * SIZE + x]) grid[y][x] = '#';

  // 5. Objects: headquarters, each base's wood and meat at the same walking distance, the large mines and bosses.
  const occupied = new Set();
  const take = (x, y) => occupied.add(`${x},${y}`);
  const free = (x, y) => at(x, y) === '.' && !occupied.has(`${x},${y}`);
  const headquarters = bases.map((base, index) => ({ team: index + 1, x: base.x, y: base.y }));
  // The server's starter pack puts wood, meat and sulfur two cells from every headquarters, toward the map center.
  for (const hq of headquarters) {
    take(hq.x, hq.y);
    const sx = hq.x >= SIZE / 2 ? -1 : 1;
    const sy = hq.y >= SIZE / 2 ? -1 : 1;
    for (const [dx, dy] of [[2, 2], [0, 2], [2, 0]]) take(hq.x + dx * sx, hq.y + dy * sy);
  }
  const resources = [];
  const bosses = [];
  for (const hub of hubs) {
    bosses.push({ x: hub.x, y: hub.y });
    for (const [dx, dy] of [[0, 0], [1, 0], [0, 1], [1, 1]]) take(hub.x + dx, hub.y + dy);
    const { ore, food } = PRESET.hubs;
    for (const [dx, dy, type, amount] of [[-2, 0, 'SULFUR', ore], [3, 1, 'SULFUR', ore], [0, -2, 'WOOD', food],
      [1, 3, 'MEAT', food]]) {
      resources.push({ x: hub.x + dx, y: hub.y + dy, amount, type });
      take(hub.x + dx, hub.y + dy);
    }
  }
  for (const hq of headquarters) {
    const distance = walk(grid, hq, 1, () => false);
    // Ore stops every unit but workers, so each mine gets a nook dug around it and the tunnel stays clear.
    const spots = [];
    for (let y = 4; y < SIZE - 4; y += 1) {
      for (let x = 4; x < SIZE - 4; x += 1) {
        const d = distance[y * SIZE + x];
        if (d >= MINE_DISTANCE[0] && d <= MINE_DISTANCE[1] && free(x, y)) spots.push({ x, y });
      }
    }
    if (spots.length < 2) return { failed: 'no room for the wood and meat of a base' };
    const wood = spots[Math.floor(random() * spots.length)];
    const meat = spots.filter((spot) => Math.hypot(spot.x - wood.x, spot.y - wood.y) >= 5)
      .sort((p, q) => Math.hypot(q.x - wood.x, q.y - wood.y) - Math.hypot(p.x - wood.x, p.y - wood.y))[0];
    if (!meat) return { failed: 'no room for the meat of a base' };
    for (const spot of [wood, meat]) disk(spot.x, spot.y, 2.9, '.', (cell) => cell === '#');
    resources.push({ x: wood.x, y: wood.y, amount: 800, type: 'WOOD' }, { x: meat.x, y: meat.y, amount: 800, type: 'MEAT' });
    take(wood.x, wood.y);
    take(meat.x, meat.y);
  }

  const siegeBlocked = (x, y) => occupied.has(`${x},${y}`);
  const connected = () => headquarters.every((hq) => {
    const distance = walk(grid, hq, 2, siegeBlocked);
    return headquarters.every((other) => nearBase(distance, other) < Infinity);
  });

  // 6. Lakes on open floor away from the bases; a lake that cuts a base off is taken back.
  for (let lake = 0, attempt = 0; lake < PRESET.lakes.count && attempt < 200; attempt += 1) {
    const point = { x: Math.round(10 + random() * (SIZE - 20)), y: Math.round(10 + random() * (SIZE - 20)) };
    if (at(point.x, point.y) !== '.' || bases.some((base) => Math.hypot(base.x - point.x, base.y - point.y) < PRESET.lakes.fromBase)) continue;
    if (hubs.some((hub) => Math.hypot(hub.x - point.x, hub.y - point.y) < PRESET.lakes.fromHub)) continue;
    const before = grid.map((row) => [...row]);
    const radius = PRESET.lakes.radius[0] + random() * (PRESET.lakes.radius[1] - PRESET.lakes.radius[0]);
    disk(point.x, point.y, radius, '~', (cell) => cell === '.');
    for (const [x, y] of [...occupied].map((cell) => cell.split(',').map(Number))) if (grid[y]?.[x] === '~') grid[y][x] = '.';
    if (connected()) lake += 1;
    else grid.splice(0, SIZE, ...before);
  }

  // 7. Shortcut tunnels between bases with no tunnel of their own, each closed by a plug of breakable rock at
  // its narrowest point. The bases stay connected without them, so breaking rock only saves a detour.
  const rocks = [];
  const pairs = [];
  for (let a = 0; a < TEAMS; a += 1) {
    for (let b = a + 1; b < TEAMS; b += 1) {
      if (!edges.has(key(a, b))) pairs.push({ a, b, d: Math.hypot(bases[a].x - bases[b].x, bases[a].y - bases[b].y) });
    }
  }
  pairs.sort((p, q) => p.d - q.d);
  for (const { a, b } of pairs.slice(0, PRESET.shortcuts)) {
    const path = tunnel(bases[a], bases[b]);
    const middle = path.slice(Math.floor(path.length * 0.35), Math.ceil(path.length * 0.65))
      .filter((cell) => bases.every((base) => Math.hypot(base.x - cell.x, base.y - cell.y) > BASE_RADIUS + 4));
    if (middle.length === 0) continue;
    const openAround = (cell) => {
      let open = 0;
      for (let dy = -3; dy <= 3; dy += 1) for (let dx = -3; dx <= 3; dx += 1) if (at(cell.x + dx, cell.y + dy) === '.') open += 1;
      return open;
    };
    const neck = middle.reduce((best, cell) => (openAround(cell) < openAround(best) ? cell : best));
    for (let dy = -2; dy <= 2; dy += 1) {
      for (let dx = -2; dx <= 2; dx += 1) {
        const x = neck.x + dx;
        const y = neck.y + dy;
        if (dx * dx + dy * dy > 5 || !free(x, y)) continue;
        rocks.push({ x, y });
        take(x, y);
      }
    }
  }
  if (!connected()) return { failed: 'a base cannot reach another one' };

  // 8. Every base reaches every other one, and its nearest neighbor (an enemy, where allies sit side by side) is
  // about as far as anybody's.
  const nearest = headquarters.map((hq, index) => {
    const distance = walk(grid, hq, 2, siegeBlocked);
    return Math.min(...headquarters.filter((other, j) => j !== index && (PRESET.alliances !== 2 || factionOf(j) !== factionOf(index)))
      .map((other) => nearBase(distance, other)));
  });
  const low = Math.min(...nearest);
  const high = Math.max(...nearest);
  if (low < NEAREST_MIN || high > NEAREST_MAX || high / low > NEAREST_RATIO) {
    return { failed: `nearest bases ${low}–${high} steps apart` };
  }

  return {
    stats: { seed, nearest, rocks: rocks.length, lakes: grid.flat().filter((cell) => cell === '~').length, bosses: bosses.length },
    script: {
      map: `${SIZE}x${SIZE}`,
      teams: TEAMS,
      accountsPerTeam: 3,
      ...(FACTIONS ? { factions: FACTIONS } : {}),
      shuffleHeadquarters: true,
      headquarters,
      resources,
      bosses,
      rocks,
      terrain: grid.map((row) => row.join('')),
    },
  };
}

/** Cells reachable from `start` stepping on cells the test accepts. */
function flood(grid, start, accepts) {
  const seen = new Uint8Array(SIZE * SIZE);
  const queue = [start.y * SIZE + start.x];
  seen[queue[0]] = 1;
  while (queue.length) {
    const index = queue.pop();
    const x = index % SIZE;
    const y = (index - x) / SIZE;
    for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const nx = x + dx;
      const ny = y + dy;
      if (nx < 0 || ny < 0 || nx >= SIZE || ny >= SIZE || seen[ny * SIZE + nx] || !accepts(grid[ny][nx])) continue;
      seen[ny * SIZE + nx] = 1;
      queue.push(ny * SIZE + nx);
    }
  }
  return seen;
}

/**
 * Steps a size×size unit needs to bring its top-left corner to each cell, starting beside the headquarters and
 * walking only on ground the blocked test lets through; Infinity where it cannot go.
 */
function walk(grid, hq, size, blocked) {
  const distance = new Float64Array(SIZE * SIZE).fill(Infinity);
  const fits = (x, y) => {
    for (let dy = 0; dy < size; dy += 1) {
      for (let dx = 0; dx < size; dx += 1) {
        const cx = x + dx;
        const cy = y + dy;
        if (cx < 0 || cy < 0 || cx >= SIZE || cy >= SIZE || grid[cy][cx] !== '.' || blocked(cx, cy)) return false;
      }
    }
    return true;
  };
  const queue = [];
  for (let y = hq.y - 3; y <= hq.y + 3; y += 1) {
    for (let x = hq.x - 3; x <= hq.x + 3; x += 1) {
      if (fits(x, y) && !(x <= hq.x && hq.x < x + size && y <= hq.y && hq.y < y + size)) {
        distance[y * SIZE + x] = 0;
        queue.push(y * SIZE + x);
      }
    }
  }
  for (let head = 0; head < queue.length; head += 1) {
    const index = queue[head];
    const x = index % SIZE;
    const y = (index - x) / SIZE;
    for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const nx = x + dx;
      const ny = y + dy;
      if (nx < 0 || ny < 0 || nx >= SIZE || ny >= SIZE || distance[ny * SIZE + nx] !== Infinity || !fits(nx, ny)) continue;
      distance[ny * SIZE + nx] = distance[index] + 1;
      queue.push(ny * SIZE + nx);
    }
  }
  return distance;
}

/** Fewest steps to stand within three cells of another headquarters. */
function nearBase(distance, hq) {
  let best = Infinity;
  for (let y = hq.y - 3; y <= hq.y + 3; y += 1) {
    for (let x = hq.x - 3; x <= hq.x + 3; x += 1) {
      if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) best = Math.min(best, distance[y * SIZE + x]);
    }
  }
  return best;
}

function clamp(value, low, high) {
  return Math.min(high, Math.max(low, value));
}

/** Small seeded random generator, so a seed always gives the same map. */
function mulberry32(seed) {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = state;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const first = Number(process.argv[3] ?? PRESET.seed);
let result = null;
for (let seed = first; seed < first + 200 && !result; seed += 1) {
  const attempt = generate(seed);
  if (attempt.failed) console.log('seed', seed, 'failed:', attempt.failed);
  else result = attempt;
}
if (!result) throw new Error('No seed passed the checks');
const out = fileURLToPath(new URL('../game-web/src/maps/', import.meta.url));
mkdirSync(out, { recursive: true });
writeFileSync(`${out}${NAME}.json`, `${JSON.stringify(result.script)}\n`);
console.log('written', `${out}${NAME}.json`, JSON.stringify(result.stats));
