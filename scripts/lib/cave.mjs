// Shared tools of the map scripts: random numbers, walking distances, zigzag mines, rivers and hidden mines.

export const CELL_AMOUNT = 80;

export function mulberry32(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function shuffle(list, random) {
  const copy = [...list];
  for (let i = copy.length - 1; i > 0; i -= 1) {
    const j = Math.floor(random() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

export const SIDES = [[0, -1], [1, 0], [0, 1], [-1, 0]];
const SQUARE = [[0, 0], [1, 0], [0, 1], [1, 1]];

/** A cave being filled: `grid` holds '.', '#' and '~'; `taken` holds cells with mines, headquarters and the like. */
export class Cave {
  constructor(grid) {
    this.grid = grid;
    this.size = grid.length;
    this.taken = new Set();
  }

  key(x, y) { return y * this.size + x; }

  inside(x, y) { return x >= 0 && y >= 0 && x < this.size && y < this.size; }

  at(x, y) { return this.inside(x, y) ? this.grid[y][x] : '#'; }

  open(x, y) { return this.at(x, y) === '.' && !this.taken.has(this.key(x, y)); }

  fits(x, y, body) {
    for (let dy = 0; dy < body; dy += 1) for (let dx = 0; dx < body; dx += 1) if (!this.open(x + dx, y + dy)) return false;
    return true;
  }

  /** Steps from the nearest start to every cell a body of that side reaches; -1 where it cannot go. */
  walk(starts, body = 1) {
    const steps = new Int32Array(this.size * this.size).fill(-1);
    let edge = [];
    for (const [x, y] of starts) {
      if (this.fits(x, y, body) && steps[this.key(x, y)] < 0) {
        steps[this.key(x, y)] = 0;
        edge.push([x, y]);
      }
    }
    while (edge.length) {
      const next = [];
      for (const [x, y] of edge) {
        for (const [dx, dy] of SIDES) {
          const nx = x + dx;
          const ny = y + dy;
          if (!this.inside(nx, ny) || steps[this.key(nx, ny)] >= 0 || !this.fits(nx, ny, body)) continue;
          steps[this.key(nx, ny)] = steps[this.key(x, y)] + 1;
          next.push([nx, ny]);
        }
      }
      edge = next;
    }
    return steps;
  }

  around(x, y, reach) {
    const cells = [];
    for (let dy = -reach; dy <= reach; dy += 1) for (let dx = -reach; dx <= reach; dx += 1) if (dx || dy) cells.push([x + dx, y + dy]);
    return cells;
  }

  /** Every base reaches every other one on foot and with a 2×2 siege engine; counts the cells reached on foot. */
  connected(bases) {
    for (const body of [2, 1]) {
      const steps = this.walk(this.around(bases[0][0], bases[0][1], 3), body);
      for (const [x, y] of bases) {
        if (!this.around(x, y, 3).some(([cx, cy]) => this.inside(cx, cy) && steps[this.key(cx, cy)] >= 0)) return false;
      }
      if (body === 1) this.reached = steps.reduce((sum, value) => sum + (value >= 0 ? 1 : 0), 0);
    }
    return true;
  }

  openCount() {
    let count = 0;
    for (let y = 0; y < this.size; y += 1) for (let x = 0; x < this.size; x += 1) if (this.open(x, y)) count += 1;
    return count;
  }

  /** A connected zigzag of `count` cells from (x, y) inside a box, with no 2×2 block in it; null when it does not fit. */
  zigzag(x, y, count, box, random, allowed) {
    const cells = [[x, y]];
    const has = (cx, cy) => cells.some(([ax, ay]) => ax === cx && ay === cy);
    const block = (cx, cy) => [[0, 0], [-1, 0], [0, -1], [-1, -1]].some(([ox, oy]) => SQUARE.every(([dx, dy]) => (
      (ox + dx === 0 && oy + dy === 0) || has(cx + ox + dx, cy + oy + dy))));
    let turn = Math.floor(random() * 2);
    while (cells.length < count) {
      const options = [];
      cells.forEach(([cx, cy], index) => SIDES.forEach(([dx, dy], side) => {
        const nx = cx + dx;
        const ny = cy + dy;
        if (has(nx, ny) || !allowed(nx, ny) || block(nx, ny)) return;
        const xs = [...cells.map((cell) => cell[0]), nx];
        const ys = [...cells.map((cell) => cell[1]), ny];
        if (Math.max(...xs) - Math.min(...xs) >= box || Math.max(...ys) - Math.min(...ys) >= box) return;
        // Growing from the newest cell and turning every step makes the zigzag.
        options.push({ cell: [nx, ny], score: random() + (index === cells.length - 1 ? 1.5 : 0) + (side % 2 === turn ? 1 : 0) });
      }));
      if (!options.length) return null;
      options.sort((a, b) => b.score - a.score);
      cells.push(options[0].cell);
      turn = 1 - turn;
    }
    return cells;
  }
}

/** Side of the box a mine of that many cells is drawn in. */
export function boxFor(count) {
  return count <= 2 ? 2 : count <= 4 ? 3 : count <= 6 ? 4 : count <= 9 ? 5 : count <= 12 ? 6 : 9;
}

/**
 * Adds mines one by one, with their mirror images, while the cave stays connected.
 * `images(cells)` returns the cell lists to place together: the mine and its mirror, or the mine alone.
 */
export class MineLayer {
  constructor(cave, bases, random, images = (cells) => [cells]) {
    this.cave = cave;
    this.bases = bases;
    this.random = random;
    this.images = images;
    this.resources = [];
    this.centers = [];
  }

  spaced(x, y, gap) {
    return this.centers.every(([cx, cy]) => Math.max(Math.abs(cx - x), Math.abs(cy - y)) >= gap);
  }

  add(x, y, count, type, gap = 3, allowed = () => true) {
    const { cave } = this;
    const free = (cx, cy) => cave.open(cx, cy) && allowed(cx, cy)
      && this.bases.every(([bx, by]) => Math.max(Math.abs(bx - cx), Math.abs(by - cy)) > 5);
    if (!free(x, y) || !this.spaced(x, y, gap)) return false;
    for (let attempt = 0; attempt < 6; attempt += 1) {
      const cells = cave.zigzag(x, y, count, boxFor(count), this.random, free);
      if (!cells) continue;
      const groups = this.images(cells);
      const flat = groups.flat();
      const keys = flat.map(([cx, cy]) => cave.key(cx, cy));
      if (new Set(keys).size !== keys.length || !flat.every(([cx, cy]) => free(cx, cy))) continue;
      const before = cave.openCount();
      cave.connected(this.bases);
      const cut = before - cave.reached;
      keys.forEach((key) => cave.taken.add(key));
      // The mine may not wall off any floor that could be reached before it.
      if (cave.connected(this.bases) && before - keys.length - cave.reached <= cut) {
        groups.forEach((group) => {
          this.resources.push({ type, cells: group.map(([cx, cy]) => ({ x: cx, y: cy })) });
          this.centers.push(group[Math.floor(group.length / 2)]);
        });
        return true;
      }
      keys.forEach((key) => cave.taken.delete(key));
    }
    return false;
  }

  /** Mines of mixed sizes all over the cave, one for about every `cellsPerMine` open cells. */
  scatter(cellsPerMine) {
    const { cave, random } = this;
    const spots = [];
    const steps = cave.walk(cave.around(this.bases[0][0], this.bases[0][1], 3));
    for (let y = 0; y < cave.size; y += 1) {
      for (let x = 0; x < cave.size; x += 1) if (cave.open(x, y) && steps[cave.key(x, y)] >= 0) spots.push([x, y]);
    }
    const wanted = Math.round(spots.length / cellsPerMine);
    // Mines lean on the cave walls where they can, which keeps the passages clear.
    const order = shuffle(spots, random)
      .map(([x, y]) => ({ x, y, score: SIDES.filter(([dx, dy]) => cave.at(x + dx, y + dy) === '#').length + random() * 2 }))
      .sort((a, b) => b.score - a.score);
    const types = ['WOOD', 'MEAT', 'WOOD', 'MEAT', 'SULFUR', 'MEAT', 'WOOD'];
    let placed = 0;
    let index = 0;
    for (const { x, y } of order) {
      if (placed >= wanted) break;
      const roll = random();
      const count = roll < 0.4 ? 1 : roll < 0.65 ? 2 : roll < 0.85 ? 4 : roll < 0.93 ? 6 : roll < 0.98 ? 9 : 12;
      const type = types[index % types.length];
      if (this.add(x, y, type === 'SULFUR' ? Math.min(count, 4) : count, type, 4)) {
        placed += this.images([[x, y]]).length;
        index += 1;
      }
    }
    return placed;
  }

  /** The same small mines at walking distance of each listed base, so no team starts poorer than another. */
  nearBases(list, from, to, served = this.bases) {
    const { cave } = this;
    for (const [bx, by] of served) {
      for (const { type, count } of list) {
        const steps = cave.walk(cave.around(bx, by, 2));
        const spots = [];
        for (let y = 0; y < cave.size; y += 1) {
          for (let x = 0; x < cave.size; x += 1) {
            const away = steps[cave.key(x, y)];
            if (away >= from && away <= to) spots.push([x, y]);
          }
        }
        shuffle(spots, this.random).some(([x, y]) => this.add(x, y, count, type, 3));
      }
    }
  }

  /**
   * 30 cells of mines in the cave of each boss: wood, meat and sulfur mixed, split into mines of random sizes.
   * Returns the bosses whose cave had room for less.
   */
  besideBosses(bosses, cells = 30) {
    const { cave, random } = this;
    return bosses.filter(({ x, y }) => {
      const sulfur = 5 + Math.floor(random() * 4);
      const meat = Math.round((cells - sulfur) / 2) + Math.floor(random() * 5) - 2;
      const left = { MEAT: meat, WOOD: cells - sulfur - meat, SULFUR: sulfur };
      const clear = (cx, cy) => cx < x - 1 || cx > x + 2 || cy < y - 1 || cy > y + 2;
      for (let round = 0; round < 60 && Object.values(left).some((count) => count > 0); round += 1) {
        const open = Object.keys(left).filter((type) => left[type] > 0);
        const type = open[Math.floor(random() * open.length)];
        // Later rounds settle for small mines, so the last cells still find room.
        const most = round < 20 ? 9 : round < 40 ? 3 : 1;
        const count = Math.min(left[type], 1 + Math.floor(random() * most));
        const spots = shuffle(cave.around(x, y, round < 30 ? 6 : 9), random);
        const steps = cave.walk(cave.around(x, y, 2));
        if (spots.some(([sx, sy]) => cave.inside(sx, sy) && steps[cave.key(sx, sy)] >= 0 && steps[cave.key(sx, sy)] <= 14
          && this.add(sx, sy, count, type, 2, clear))) left[type] -= count;
      }
      return Object.values(left).some((count) => count > 0);
    });
  }

  /** Single mines in pockets cut into the rock, each shut off by a breakable rock. Returns the rocks. */
  hide(wanted, apart = 8) {
    const { cave, random } = this;
    const solid = ([x, y]) => x > 0 && y > 0 && x < cave.size - 1 && y < cave.size - 1 && cave.at(x, y) === '#';
    const spots = [];
    for (let y = 2; y < cave.size - 2; y += 1) {
      for (let x = 2; x < cave.size - 2; x += 1) {
        for (const [dx, dy] of SIDES) {
          if (!cave.open(x - dx, y - dy)) continue;
          const mine = [x + dx, y + dy];
          const shell = [[x, y], mine, [x + dy, y + dx], [x - dy, y - dx], [mine[0] + dy, mine[1] + dx],
            [mine[0] - dy, mine[1] - dx], [mine[0] + dx, mine[1] + dy]];
          if (shell.every((cell) => cave.at(cell[0], cell[1]) === '#') && solid([x, y]) && solid(mine)) spots.push({ rock: [x, y], mine });
        }
      }
    }
    const rocks = [];
    const near = (a, b) => Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1])) < apart;
    let index = 0;
    for (const { rock, mine } of shuffle(spots, random)) {
      if (rocks.length >= wanted) break;
      const rockImages = this.images([rock]).flat();
      const mineImages = this.images([mine]).flat();
      if (rockImages.some((a, i) => rockImages.some((b, j) => j > i && near(a, b)))) continue;
      if (rockImages.some((a) => rocks.some((b) => near(a, [b.x, b.y])))) continue;
      const type = ['MEAT', 'WOOD', 'SULFUR'][index % 3];
      rockImages.forEach(([x, y], image) => {
        const [mx, my] = mineImages[image];
        cave.grid[y][x] = '.';
        cave.grid[my][mx] = '.';
        cave.taken.add(cave.key(x, y));
        cave.taken.add(cave.key(mx, my));
        rocks.push({ x, y });
        this.resources.push({ type, cells: [{ x: mx, y: my }] });
      });
      index += 1;
    }
    return rocks;
  }
}

/**
 * Lets rivers run through the open floor: each follows a winding walk between two far cells and leaves a ford of two
 * cells every few steps; a stretch that would cut the cave apart stays dry. Returns the number of river cells.
 */
export function addRivers(cave, bases, random, wanted, images = (cells) => [cells], keep = () => true) {
  const free = ([x, y]) => cave.open(x, y) && keep(x, y)
    && bases.every(([bx, by]) => Math.max(Math.abs(bx - x), Math.abs(by - y)) > 6);
  const floor = [];
  for (let y = 1; y < cave.size - 1; y += 1) for (let x = 1; x < cave.size - 1; x += 1) if (free([x, y])) floor.push([x, y]);
  let wet = 0;
  for (let river = 0, attempt = 0; river < wanted && attempt < wanted * 8; attempt += 1) {
    const start = floor[Math.floor(random() * floor.length)];
    const steps = cave.walk([start]);
    const ends = floor.filter(([x, y]) => steps[cave.key(x, y)] >= 18 && steps[cave.key(x, y)] <= 34);
    if (!ends.length) continue;
    let [x, y] = ends[Math.floor(random() * ends.length)];
    const path = [[x, y]];
    while (steps[cave.key(x, y)] > 0) {
      const here = steps[cave.key(x, y)];
      const down = SIDES.map(([dx, dy]) => [x + dx, y + dy])
        .filter(([nx, ny]) => cave.inside(nx, ny) && steps[cave.key(nx, ny)] === here - 1);
      [x, y] = down[Math.floor(random() * down.length)];
      path.push([x, y]);
    }
    let dug = 0;
    path.forEach(([px, py], i) => {
      if (i % 8 >= 6) return;
      const side = [px + (i % 3 === 0 ? 1 : 0), py + (i % 3 === 1 ? 1 : 0)];
      const stretch = images([[px, py], side]).flat().filter(free)
        .filter(([sx, sy], at, all) => all.findIndex(([ax, ay]) => ax === sx && ay === sy) === at);
      if (!stretch.length) return;
      const before = cave.openCount();
      cave.connected(bases);
      const cut = before - cave.reached;
      stretch.forEach(([sx, sy]) => { cave.grid[sy][sx] = '~'; });
      if (cave.connected(bases) && before - stretch.length - cave.reached <= cut) dug += stretch.length;
      else stretch.forEach(([sx, sy]) => { cave.grid[sy][sx] = '.'; });
    });
    wet += dug;
    if (dug >= 8) river += 1;
  }
  return wet;
}

/**
 * One wide river winding from a cell to another, through rock as well as floor. It may cut the cave in two; it then
 * gets fords, at least `fords` of them, until every base reaches every other one again on foot and with a 2×2 siege
 * engine. Floor only a bridge reaches may remain. Returns the number of river cells, 0 when it does not fit.
 */
export function addBigRiver(cave, bases, random, from, to, options = {}) {
  const { radius = 1.5, fords = 2, images = (cells) => [cells], keep = () => true } = options;
  const path = [];
  let [x, y] = from;
  for (let step = 0; step < cave.size * 6 && (x !== to[0] || y !== to[1]); step += 1) {
    path.push([x, y]);
    const along = random() < Math.abs(to[0] - x) / (Math.abs(to[0] - x) + Math.abs(to[1] - y));
    if (random() < 0.3) {
      const shift = random() < 0.5 ? 1 : -1;
      if (along) y = Math.max(1, Math.min(cave.size - 2, y + shift));
      else x = Math.max(1, Math.min(cave.size - 2, x + shift));
    } else if (along) x += Math.sign(to[0] - x);
    else y += Math.sign(to[1] - y);
  }
  const reach = Math.ceil(radius);
  const disc = ([cx, cy], size) => cave.around(cx, cy, reach + 1).concat([[cx, cy]])
    .filter(([ax, ay]) => (ax - cx) ** 2 + (ay - cy) ** 2 <= size * size + 0.5);
  const allowed = ([cx, cy]) => cx > 0 && cy > 0 && cx < cave.size - 1 && cy < cave.size - 1
    && !cave.taken.has(cave.key(cx, cy)) && keep(cx, cy)
    && bases.every(([bx, by]) => Math.max(Math.abs(bx - cx), Math.abs(by - cy)) > 7);
  const before = cave.grid.map((row) => [...row]);
  const wet = new Set();
  path.forEach((cell) => images(disc(cell, radius)).flat().filter(allowed).forEach(([cx, cy]) => {
    cave.grid[cy][cx] = '~';
    wet.add(cave.key(cx, cy));
  }));
  let opened = 0;
  for (const index of shuffle(path.map((_, at) => at), random)) {
    if (opened >= fords && cave.connected(bases)) break;
    // A ford is three cells wide and only where the river crosses old floor.
    const ford = images(disc(path[index], radius + 0.6)).flat()
      .filter(([cx, cy]) => wet.has(cave.key(cx, cy)));
    const dry = ford.filter(([cx, cy]) => before[cy][cx] === '.');
    if (dry.length < ford.length * 0.8 || dry.length < 6) continue;
    dry.forEach(([cx, cy]) => { cave.grid[cy][cx] = '.'; });
    opened += 1;
  }
  if (opened < 1 || !cave.connected(bases)) {
    cave.grid.splice(0, cave.grid.length, ...before);
    return 0;
  }
  return [...wet].filter((key) => cave.grid[Math.floor(key / cave.size)][key % cave.size] === '~').length;
}

/** A cell on the edge of the map at an angle seen from its middle. */
export function edgeCell(size, angle) {
  const middle = (size - 1) / 2;
  const scale = (middle - 1) / Math.max(Math.abs(Math.cos(angle)), Math.abs(Math.sin(angle)));
  return [Math.round(middle + Math.cos(angle) * scale), Math.round(middle + Math.sin(angle) * scale)];
}

export function total(resources) {
  const sum = { WOOD: 0, MEAT: 0, SULFUR: 0 };
  resources.forEach((item) => { sum[item.type] += item.cells.length * (item.type === 'SULFUR' ? 2 : 1) * CELL_AMOUNT; });
  return sum;
}

/** Indented JSON with every small object, and every mine with its cells, on one line. */
export function scriptJson(script) {
  return `${JSON.stringify(script, null, 2)
    .replace(/\{\n\s+([^{}[\]]*?)\n\s*\}/g, (_match, body) => `{ ${body.replace(/\n\s*/g, ' ')} }`)
    .replace(/"cells": \[\n([^\]]*?)\n\s*\]/g, (_match, body) => `"cells": [${body.trim().replace(/\n\s*/g, ' ')}]`)
    .replace(/\{\n\s+"type": ("\w+"),\n\s+("cells": \[[^\]]*\])\n\s*\}/g, '{ "type": $1, $2 }')}\n`;
}
