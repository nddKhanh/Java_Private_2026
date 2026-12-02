import type { Building, Headquarters, MatchState } from './types';

/**
 * Torchlight radius in cells: buildings for every building type not in buildingTypes, headquarters for every
 * headquarters (buildings when missing), and per unit type.
 */
export interface VisionRules {
  buildings: number;
  headquarters?: number | null;
  buildingTypes?: Record<string, number>;
  units: Record<string, number>;
}

/** Cells lit for one faction, one flag per cell row by row, plus the remembered enemy buildings drawn faded. */
export interface Fog {
  lit: Uint8Array;
  width: number;
  remembered: Set<string>;
}

/** Every team of the given team's faction, which share their light. */
export function factionTeams(state: MatchState, teamId: string): Set<string> {
  const faction = state.teams.find((team) => team.id === teamId)?.factionId ?? teamId;
  const teams = new Set(state.teams.filter((team) => (team.factionId ?? team.id) === faction).map((team) => team.id));
  teams.add(teamId);
  return teams;
}

/**
 * Cells light cannot pass through, one flag per cell row by row: blocked terrain and every standing building and
 * headquarters, whoever owns them and finished or not; bridges, mines, torches, units, rivers and resources let
 * light through.
 * Same rule as Sightlines.java on the server; both are checked against tests/fixtures/light-cases.json.
 */
export function blockers(state: MatchState): Uint8Array {
  const width = state.mapWidth;
  const height = state.mapHeight;
  const blocked = new Uint8Array(width * height);
  const terrain = state.terrain ?? [];
  if (terrain.length > 0) {
    for (let y = 0; y < height; y += 1) {
      for (let x = 0; x < width; x += 1) if (terrain[y][x] === '#') blocked[y * width + x] = 1;
    }
  }
  const mark = (x: number, y: number) => {
    if (x >= 0 && y >= 0 && x < width && y < height) blocked[y * width + x] = 1;
  };
  state.buildings.forEach((building) => {
    if (building.hp > 0 && building.type !== 'BRIDGE' && building.type !== 'MINE' && building.type !== 'TORCH') {
      mark(building.position.x, building.position.y);
    }
  });
  state.headquarters.forEach((hq) => {
    if (hq.hp > 0) mark(hq.position.x, hq.position.y);
  });
  return blocked;
}

/**
 * True when the straight line between the centers of two cells crosses no blocking cell between them. A line
 * through the exact corner of four cells is stopped only when both cells beside that corner block, so light never
 * slips through a diagonal gap; the same cells are crossed from either end, so A reaches B exactly when B reaches A.
 */
export function clearLine(blocked: Uint8Array, width: number, fromX: number, fromY: number, toX: number, toY: number): boolean {
  const height = blocked.length / width;
  const blocks = (x: number, y: number) => x < 0 || y < 0 || x >= width || y >= height || blocked[y * width + x] === 1;
  const dx = Math.abs(toX - fromX);
  const dy = Math.abs(toY - fromY);
  const stepX = Math.sign(toX - fromX);
  const stepY = Math.sign(toY - fromY);
  let x = fromX;
  let y = fromY;
  let ix = 0;
  let iy = 0;
  while (ix < dx || iy < dy) {
    // Compare where the line next crosses a column edge with where it next crosses a row edge.
    const colEdge = (1 + 2 * ix) * dy;
    const rowEdge = (1 + 2 * iy) * dx;
    if (colEdge === rowEdge) {
      if (blocks(x + stepX, y) && blocks(x, y + stepY)) return false;
      x += stepX;
      y += stepY;
      ix += 1;
      iy += 1;
    } else if (colEdge < rowEdge) {
      x += stepX;
      ix += 1;
    } else {
      y += stepY;
      iy += 1;
    }
    if ((x !== toX || y !== toY) && blocks(x, y)) return false;
  }
  return true;
}

/**
 * Lights every cell within radius of the footprint, measured as a circle from its nearest cell, that some footprint
 * cell has a clear line to. A blocking cell is lit itself when the line reaches it; only what lies behind stays dark.
 */
export function lightFrom(
  lit: Uint8Array, blocked: Uint8Array, width: number, x: number, y: number, w: number, h: number, radius: number,
): void {
  if (radius <= 0) return;
  const height = lit.length / width;
  const right = x + w - 1;
  const bottom = y + h - 1;
  for (let cy = Math.max(0, y - radius); cy <= Math.min(height - 1, bottom + radius); cy += 1) {
    const dy = Math.max(0, y - cy, cy - bottom);
    for (let cx = Math.max(0, x - radius); cx <= Math.min(width - 1, right + radius); cx += 1) {
      const dx = Math.max(0, x - cx, cx - right);
      if (lit[cy * width + cx] || dx * dx + dy * dy > radius * radius) continue;
      reach: for (let fy = y; fy <= bottom; fy += 1) {
        for (let fx = x; fx <= right; fx += 1) {
          if (clearLine(blocked, width, fx, fy, cx, cy)) {
            lit[cy * width + cx] = 1;
            break reach;
          }
        }
      }
    }
  }
}

/** Cells the given teams light past every blocker. */
export function litCells(state: MatchState, teams: Set<string>, vision: VisionRules): Uint8Array {
  const width = state.mapWidth;
  const lit = new Uint8Array(width * state.mapHeight);
  const blocked = blockers(state);
  const light = (x: number, y: number, w: number, h: number, radius: number) => lightFrom(lit, blocked, width, x, y, w, h, radius);
  state.units.forEach((unit) => {
    if (teams.has(unit.teamId)) light(unit.position.x, unit.position.y, unit.width, unit.height, vision.units[unit.type] ?? 0);
  });
  state.headquarters.forEach((hq) => {
    if (teams.has(hq.teamId) && hq.hp > 0) light(hq.position.x, hq.position.y, 1, 1, vision.headquarters ?? vision.buildings);
  });
  state.buildings.forEach((building) => {
    if (teams.has(building.teamId)) {
      light(building.position.x, building.position.y, 1, 1, vision.buildingTypes?.[building.type] ?? vision.buildings);
    }
  });
  return lit;
}

/** Lit cells from the server's runs: lengths of alternating dark and lit runs row by row, dark first. */
export function litFromRuns(runs: readonly number[], width: number, height: number): Uint8Array {
  const lit = new Uint8Array(width * height);
  let index = 0;
  runs.forEach((length, run) => {
    if (run % 2 === 1) lit.fill(1, index, Math.min(lit.length, index + length));
    index += length;
  });
  return lit;
}

/** True when any cell of the footprint is lit. */
export function isLit(lit: Uint8Array, width: number, x: number, y: number, w = 1, h = 1): boolean {
  for (let cy = y; cy < y + h; cy += 1) {
    for (let cx = x; cx < x + w; cx += 1) {
      if (cx >= 0 && cy >= 0 && cx < width && lit[cy * width + cx]) return true;
    }
  }
  return false;
}

/**
 * The state as one team sees it: other factions outside the light are dropped and resource amounts there hidden.
 * A player gets the lit cells from the server, which also knows the buildings the player has not seen.
 */
export function applyVision(
  state: MatchState, teamId: string, vision: VisionRules, known?: Uint8Array,
): { state: MatchState; lit: Uint8Array } {
  const teams = factionTeams(state, teamId);
  const lit = known ?? litCells(state, teams, vision);
  const width = state.mapWidth;
  const seen = (owner: string, x: number, y: number, w = 1, h = 1) => teams.has(owner) || isLit(lit, width, x, y, w, h);
  return {
    lit,
    state: {
      ...state,
      units: state.units.filter((unit) => seen(unit.teamId, unit.position.x, unit.position.y, unit.width, unit.height)),
      headquarters: state.headquarters.filter((hq) => seen(hq.teamId, hq.position.x, hq.position.y)),
      buildings: state.buildings.filter((building) => seen(building.teamId, building.position.x, building.position.y)),
      projectiles: state.projectiles.filter((projectile) => seen(projectile.teamId, projectile.position.x, projectile.position.y)),
      resourceNodes: state.resourceNodes.map((node) => (isLit(lit, width, node.position.x, node.position.y)
        ? node : { ...node, amount: undefined })),
    },
  };
}

/** Enemy buildings and headquarters stay on the board where they were last seen until their cell is lit again. */
export class FogMemory {
  private readonly buildings = new Map<string, Building>();
  private readonly headquarters = new Map<string, Headquarters>();

  clear(): void {
    this.buildings.clear();
    this.headquarters.clear();
  }

  /** Records what is visible now and returns the state with the remembered ones added back. */
  merge(state: MatchState, lit: Uint8Array, teamId: string): { state: MatchState; fog: Fog } {
    const teams = factionTeams(state, teamId);
    const width = state.mapWidth;
    const remembered = new Set<string>();
    const recall = <T extends { id: string; teamId: string; position: { x: number; y: number } }>(
      memory: Map<string, T>, visible: T[],
    ): T[] => {
      const present = new Set(visible.map((item) => item.id));
      visible.filter((item) => !teams.has(item.teamId)).forEach((item) => memory.set(item.id, item));
      const extra: T[] = [];
      for (const [id, item] of memory) {
        if (present.has(id)) continue;
        // A lit cell with nothing on it means the building is gone.
        if (isLit(lit, width, item.position.x, item.position.y)) memory.delete(id);
        else {
          remembered.add(id);
          extra.push(item);
        }
      }
      return [...visible, ...extra];
    };
    return {
      state: {
        ...state,
        buildings: recall(this.buildings, state.buildings),
        headquarters: recall(this.headquarters, state.headquarters),
      },
      fog: { lit, width, remembered },
    };
  }
}
