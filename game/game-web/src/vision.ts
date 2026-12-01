import type { Building, Headquarters, MatchState } from './types';

/** Torchlight radius in cells for every building and headquarters, and per unit type. */
export interface VisionRules {
  buildings: number;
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

/** Cells within each source's radius, measured as a circle from the nearest cell of its footprint. */
export function litCells(state: MatchState, teams: Set<string>, vision: VisionRules): Uint8Array {
  const width = state.mapWidth;
  const height = state.mapHeight;
  const lit = new Uint8Array(width * height);
  const light = (x: number, y: number, w: number, h: number, radius: number) => {
    if (radius <= 0) return;
    const right = x + w - 1;
    const bottom = y + h - 1;
    for (let cy = Math.max(0, y - radius); cy <= Math.min(height - 1, bottom + radius); cy += 1) {
      const dy = Math.max(0, y - cy, cy - bottom);
      for (let cx = Math.max(0, x - radius); cx <= Math.min(width - 1, right + radius); cx += 1) {
        const dx = Math.max(0, x - cx, cx - right);
        if (dx * dx + dy * dy <= radius * radius) lit[cy * width + cx] = 1;
      }
    }
  };
  state.units.forEach((unit) => {
    if (teams.has(unit.teamId)) light(unit.position.x, unit.position.y, unit.width, unit.height, vision.units[unit.type] ?? 0);
  });
  state.headquarters.forEach((hq) => {
    if (teams.has(hq.teamId) && hq.hp > 0) light(hq.position.x, hq.position.y, 1, 1, vision.buildings);
  });
  state.buildings.forEach((building) => {
    if (teams.has(building.teamId)) light(building.position.x, building.position.y, 1, 1, vision.buildings);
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

/** The state as one team sees it: other factions outside the light are dropped and resource amounts there hidden. */
export function applyVision(state: MatchState, teamId: string, vision: VisionRules): { state: MatchState; lit: Uint8Array } {
  const teams = factionTeams(state, teamId);
  const lit = litCells(state, teams, vision);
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
