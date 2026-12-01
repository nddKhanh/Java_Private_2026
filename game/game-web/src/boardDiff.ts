/**
 * Compares two match states entity by entity, so the board only creates, updates or removes what changed
 * and knows which animation each change needs.
 */
import type { MatchState, Position } from './types';

/** How long a unit or projectile takes to slide one step; matches the 250 ms simulation tick. */
export const MOVE_MS = 250;
/** Red flash on an entity that lost HP. */
export const HIT_FLASH_MS = 280;
/** Break-apart effect before a destroyed unit or building leaves the board. */
export const BREAK_MS = 450;

export type EntityGroup = 'unit' | 'headquarters' | 'building' | 'resource' | 'projectile';

/** The parts of an entity that decide how it is drawn and animated. */
export interface EntitySnapshot {
  id: string;
  group: EntityGroup;
  x: number;
  y: number;
  /** Null for resources and projectiles, which have no health. */
  hp: number | null;
}

export type EntityChange =
  /** Appears on the board. */
  | { type: 'create'; id: string; group: EntityGroup }
  /** Still on the board; any of moved/damaged may be true, or neither when only other fields changed. */
  | { type: 'update'; id: string; group: EntityGroup; moved: boolean; damaged: boolean }
  /** Leaves the board: `destroyed` plays the break effect, otherwise it simply goes (spent shot, empty resource). */
  | { type: 'remove'; id: string; group: EntityGroup; destroyed: boolean };

/** Everything the board shows, keyed by id. Units and buildings at 0 HP are gone; a fallen HQ stays as a ruin. */
export function snapshotEntities(state: MatchState): Map<string, EntitySnapshot> {
  const entities = new Map<string, EntitySnapshot>();
  const add = (entity: EntitySnapshot) => entities.set(entity.id, entity);
  for (const item of state.resourceNodes) {
    add({ id: item.id, group: 'resource', x: item.position.x, y: item.position.y, hp: null });
  }
  for (const item of state.buildings) {
    if (item.hp > 0) add({ id: item.id, group: 'building', x: item.position.x, y: item.position.y, hp: item.hp });
  }
  for (const item of state.headquarters) {
    add({ id: item.id, group: 'headquarters', x: item.position.x, y: item.position.y, hp: item.hp });
  }
  for (const item of state.units) {
    if (item.hp > 0) add({ id: item.id, group: 'unit', x: item.position.x, y: item.position.y, hp: item.hp });
  }
  for (const item of state.projectiles) {
    add({ id: item.id, group: 'projectile', x: item.position.x, y: item.position.y, hp: null });
  }
  return entities;
}

/** Changes from `previous` to `next`, in the order of `next` for creates and updates, then removals. */
export function diffEntities(
  previous: ReadonlyMap<string, EntitySnapshot>,
  next: ReadonlyMap<string, EntitySnapshot>,
): EntityChange[] {
  const changes: EntityChange[] = [];
  for (const entity of next.values()) {
    const before = previous.get(entity.id);
    if (!before) {
      changes.push({ type: 'create', id: entity.id, group: entity.group });
      continue;
    }
    const moved = before.x !== entity.x || before.y !== entity.y;
    const damaged = before.hp !== null && entity.hp !== null && entity.hp < before.hp;
    changes.push({ type: 'update', id: entity.id, group: entity.group, moved, damaged });
  }
  for (const entity of previous.values()) {
    if (next.has(entity.id)) continue;
    // Units and buildings only leave the board when they fall; shots and resources just run out.
    const destroyed = entity.group === 'unit' || entity.group === 'building';
    changes.push({ type: 'remove', id: entity.id, group: entity.group, destroyed });
  }
  return changes;
}

/** A headquarters that just fell also breaks apart, then stays as a ruin. */
export function headquartersFell(before: EntitySnapshot | undefined, after: EntitySnapshot): boolean {
  return after.group === 'headquarters' && before !== undefined
    && (before.hp ?? 0) > 0 && (after.hp ?? 0) <= 0;
}

/**
 * Where a shot appears to come from: the unit or tower that fired it, when it is on the board,
 * so a new projectile flies out of its shooter instead of popping up one cell ahead.
 */
export function projectileOrigin(
  state: MatchState,
  projectileId: string,
): { x: number; y: number } | null {
  const projectile = state.projectiles.find((item) => item.id === projectileId);
  if (!projectile) return null;
  const unit = state.units.find((item) => item.id === projectile.sourceUnitId);
  if (unit) return { x: unit.position.x + (unit.width - 1) / 2, y: unit.position.y + (unit.height - 1) / 2 };
  const building = state.buildings.find((item) => item.id === projectile.sourceUnitId);
  return building ? { x: building.position.x, y: building.position.y } : null;
}

/** Where a shot lands: the center of the entity it was fired at, or its target cell when that entity is not shown. */
export function projectileTarget(state: MatchState, projectileId: string): { x: number; y: number } | null {
  const projectile = state.projectiles.find((item) => item.id === projectileId);
  if (!projectile) return null;
  const sized = [...state.units, ...state.headquarters, ...state.buildings]
    .find((item) => item.id === projectile.targetId) as { position: Position; width?: number; height?: number } | undefined;
  if (!sized) return projectile.targetPosition;
  return { x: sized.position.x + ((sized.width ?? 1) - 1) / 2, y: sized.position.y + ((sized.height ?? 1) - 1) / 2 };
}

/** Heading in degrees of the straight line from one point to another; 0 points right. */
export function headingOf(from: { x: number; y: number }, to: { x: number; y: number }): number {
  return (Math.atan2(to.y - from.y, to.x - from.x) * 180) / Math.PI;
}
