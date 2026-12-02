/**
 * Pure rules behind the command log: Vietnamese labels shared with the queue panel, the kind (icon and color)
 * of each line, the 50-line window and the "errors only" filter.
 */
import type { CommandRejection, GameEvent, MatchState, QueuedCommand } from './types';

/** Lines kept in the log; older ones scroll out. */
export const MAX_LOG_ENTRIES = 50;

export const ACTION_LABELS: Record<string, string> = {
  MOVE: 'Đi', ATTACK: 'Tấn công', WAIT: 'Đứng yên', HARVEST: 'Khai thác', AUTO_HARVEST: 'Khai thác tự động', BUILD: 'Xây', SPAWN: 'Tạo quân',
  COMPLETE: 'Xây xong',
};
export const DIRECTION_LABELS: Record<string, string> = { UP: 'lên', RIGHT: 'phải', DOWN: 'xuống', LEFT: 'trái' };

/** Vietnamese name of every unit, building and resource, and the English name of the type the API uses. */
export const ENTITY_NAMES: Record<string, { vi: string; en: string }> = {
  WORKER: { vi: 'Thợ', en: 'Worker' },
  MELEE: { vi: 'Kiếm sĩ', en: 'Melee' },
  RANGED: { vi: 'Cung thủ', en: 'Ranged' },
  SIEGE: { vi: 'Xe nỏ', en: 'Siege' },
  BOSS: { vi: 'Trùm hang', en: 'Boss' },
  HQ: { vi: 'Nhà chính', en: 'HQ' },
  BARRACKS: { vi: 'Trại lính', en: 'Barracks' },
  TOWER: { vi: 'Tháp canh', en: 'Tower' },
  WALL: { vi: 'Tường', en: 'Wall' },
  BRIDGE: { vi: 'Cầu', en: 'Bridge' },
  MINE: { vi: 'Địa lôi', en: 'Mine' },
  TORCH: { vi: 'Đuốc', en: 'Torch' },
  ROCK: { vi: 'Đá', en: 'Rock' },
  WOOD: { vi: 'Gỗ', en: 'Wood' },
  MEAT: { vi: 'Thịt', en: 'Meat' },
  SULFUR: { vi: 'Lưu huỳnh', en: 'Sulfur' },
};

/** "Thợ (Worker)"; unknown types come back as they are. */
export function entityName(kind: string | null | undefined): string {
  if (!kind) return '';
  const name = ENTITY_NAMES[kind];
  return name ? `${name.vi} (${name.en})` : kind;
}

export type LogKind = 'move' | 'attack' | 'harvest' | 'build' | 'spawn' | 'wait' | 'other' | 'rejected';

export interface LogEntry {
  /** Unique per line, so a state that repeats an event or rejection never adds it twice. */
  key: string;
  kind: LogKind;
  /** Team that issued the command; null when the server did not say. */
  teamId: string | null;
  /** Bot, headquarters or building that ran the command. */
  subjectId: string;
  /** Short tag on the left: the event number, or "!" for a refused command. */
  tag: string;
  title: string;
  detail: string;
}

export interface LogFilter {
  errorsOnly: boolean;
}

const KIND_BY_ACTION: Record<string, LogKind> = {
  MOVE: 'move', ATTACK: 'attack', HARVEST: 'harvest', AUTO_HARVEST: 'harvest', BUILD: 'build', SPAWN: 'spawn', WAIT: 'wait',
  COMPLETE: 'build',
};

export function kindOf(action: string | null | undefined): LogKind {
  return (action && KIND_BY_ACTION[action]) || 'other';
}

export function actionLabel(action: string | null | undefined): string {
  if (!action) return 'Lệnh';
  return ACTION_LABELS[action] ?? action;
}

/** "Đi phải", "Tạo quân WORKER lên → unit-7": the same wording in the queue panel and the log. */
export function commandLabel(command: QueuedCommand): string {
  const parts = [actionLabel(command.action)];
  if (command.type) parts.push(entityName(command.type));
  if (command.direction) parts.push(DIRECTION_LABELS[command.direction] ?? command.direction);
  if (command.target) parts.push(`→ ${command.target}`);
  return parts.join(' ');
}

export function eventEntry(event: GameEvent): LogEntry {
  return {
    key: `e${event.sequence}`,
    kind: kindOf(event.action),
    teamId: event.actorTeamId || null,
    subjectId: event.unitId,
    tag: `#${event.sequence}`,
    title: actionLabel(event.action),
    detail: event.targetId ? `${event.unitId} → ${event.targetId}` : event.unitId,
  };
}

/** The server only sends rejections of the viewer's own team, so they belong to `viewerTeamId`. */
export function rejectionEntry(rejection: CommandRejection, viewerTeamId: string | null): LogEntry {
  const reason = (rejection.errorMessage || rejection.error).replace(/\.+$/, '');
  const dropped = rejection.droppedCount > 0 ? ` Đã bỏ ${rejection.droppedCount} lệnh sau của bot này.` : '';
  return {
    key: `r${rejection.commandId}`,
    kind: 'rejected',
    teamId: viewerTeamId,
    subjectId: rejection.subjectId,
    tag: '!',
    title: `${actionLabel(rejection.action)} bị từ chối`,
    detail: `${rejection.subjectId} · ${reason}.${dropped}`,
  };
}

/** Type of an entity by id, such as "MELEE" or "HQ"; null when it was never seen. */
export type KindLookup = (id: string) => string | null | undefined;

/** Ids of every unit, building, headquarters and resource in a state, with their type. */
export function entityKinds(state: MatchState): [string, string][] {
  return [
    ...state.units.map((item): [string, string] => [item.id, item.type]),
    ...state.buildings.map((item): [string, string] => [item.id, item.type]),
    ...state.headquarters.map((item): [string, string] => [item.id, 'HQ']),
    ...state.resourceNodes.map((item): [string, string] => [item.id, item.type]),
  ];
}

/** "Kiếm sĩ (m1)"; the bare id when its type is unknown. */
export function namedId(id: string, kindOf: KindLookup): string {
  const name = ENTITY_NAMES[kindOf(id) ?? ''];
  return name ? `${name.vi} (${id})` : id;
}

/** Console line for a command that ran: the command and its bot, and the target when it has one. */
export function eventLine(event: GameEvent, kindOf: KindLookup): string {
  const target = event.targetId ? ` → ${namedId(event.targetId, kindOf)}` : '';
  return `✓ ${actionLabel(event.action)} · ${namedId(event.unitId, kindOf)}${target}`;
}

/** Console line for a command that failed on its turn: the command, its bot, why, and what was dropped with it. */
export function rejectionLine(rejection: CommandRejection, kindOf: KindLookup): string {
  const reason = (rejection.errorMessage || rejection.error).replace(/\.+$/, '');
  const dropped = rejection.droppedCount > 0 ? ` (bỏ ${rejection.droppedCount} lệnh sau)` : '';
  return `✗ ${actionLabel(rejection.action)} · ${namedId(rejection.subjectId, kindOf)}: ${reason}${dropped}`;
}

/** Commands a player sends; the server's own tick and completion events are left out of the console. */
export function isPlayerCommand(action: string): boolean {
  return ['MOVE', 'WAIT', 'ATTACK', 'SPAWN', 'HARVEST', 'AUTO_HARVEST', 'BUILD'].includes(action);
}

/** Whether the viewer's bots still have commands waiting. */
export function hasPending(queues: Readonly<Record<string, readonly unknown[]>> | null | undefined): boolean {
  return Object.values(queues ?? {}).some((queue) => queue.length > 0);
}

/** New lines go on top; lines already shown are skipped and the log keeps at most `MAX_LOG_ENTRIES`. */
export function addEntries(entries: readonly LogEntry[], incoming: readonly LogEntry[]): LogEntry[] {
  const known = new Set(entries.map((entry) => entry.key));
  const fresh: LogEntry[] = [];
  for (const entry of incoming) {
    if (known.has(entry.key)) continue;
    known.add(entry.key);
    fresh.push(entry);
  }
  return [...fresh.reverse(), ...entries].slice(0, MAX_LOG_ENTRIES);
}

export function filterEntries(entries: readonly LogEntry[], filter: LogFilter): LogEntry[] {
  return entries.filter((entry) => !filter.errorsOnly || entry.kind === 'rejected');
}

/** A player keeps only the lines of their own team; a spectator keeps every team's lines. */
export function keepsEvent(event: GameEvent, viewerTeamId: string | null): boolean {
  return event.action !== 'TICK' && (viewerTeamId === null || event.actorTeamId === viewerTeamId);
}

/** Clicking a line selects its bot on the board, but only for the viewer's own team. */
export function selectableSubject(entry: LogEntry, viewerTeamId: string | null): string | null {
  return viewerTeamId !== null && entry.teamId === viewerTeamId ? entry.subjectId : null;
}

/** 14×14 line icons drawn for this project; `currentColor` takes the line's color. */
export const LOG_ICONS: Record<LogKind, string> = {
  move: 'M2 7h9M8 3.5 11.5 7 8 10.5',
  attack: 'M3 3l8 8M11 3l-8 8M2 9.5 4.5 12M9.5 12 12 9.5',
  harvest: 'M7 1.5 11.5 7 7 12.5 2.5 7Z',
  build: 'M2 12.5V6l5-4 5 4v6.5ZM5.5 12.5V9h3v3.5',
  spawn: 'M7 3v8M3 7h8',
  wait: 'M5 3v8M9 3v8',
  other: 'M7 4.5v.01M7 7v3',
  rejected: 'M7 1.8 12.8 12H1.2ZM7 5.5v3.2M7 10.4v.01',
};

export function iconSvg(kind: LogKind): string {
  return `<svg class="log-icon" viewBox="0 0 14 14" width="14" height="14" aria-hidden="true"><path d="${LOG_ICONS[kind]}"/></svg>`;
}
