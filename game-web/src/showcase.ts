/**
 * Development page that draws the models and live boards for the guide images; `scripts/capture-guide-images.mjs`
 * opens it and waits for `window.showcaseReady`. It is not part of the production build.
 *   ?view=models                      every model in team 1 color
 *   ?view=banner                      title banner of the guide, drawn from the models
 *   ?view=board&match=CODE&mode=zones numbered areas of the board and the attack route
 *   ?view=board&match=CODE&mode=coords origin, axes, directions and one projectile path
 */
import Phaser from 'phaser';
import './fonts.css';
import { BattleScene } from './BattleScene';
import { GameSocket } from './GameSocket';
import { MODEL_KINDS, modelDataUrl, type ModelKind } from './models';
import { FONT_FAMILY, PALETTE } from './theme';
import type { MatchState, Position } from './types';

declare global {
  interface Window { showcaseReady?: boolean }
}

const TEAM_COLOR = '#2563eb';
const ENEMY_COLOR = '#dc2626';
const MARK = '#ef4444';
const BOARD_PIXELS = 960;

const params = new URLSearchParams(window.location.search);
const root = document.querySelector<HTMLElement>('#showcase')!;
document.body.style.cssText = `margin:0;background:${PALETTE.surface};font-family:${FONT_FAMILY};color:#f8fafc`;

if (params.get('view') === 'board') void showBoard(params.get('match') ?? '', params.get('mode') === 'coords');
else if (params.get('view') === 'banner') void showBanner();
else void showModels();

async function showModels(): Promise<void> {
  root.style.cssText = 'display:flex;flex-wrap:wrap;gap:16px;padding:16px';
  root.innerHTML = MODEL_KINDS.map((kind) =>
    `<figure id="model-${kind}" style="margin:0;padding:12px;background:${PALETTE.surface}"><img src="${modelDataUrl(kind, TEAM_COLOR)}" width="96" height="96" alt="${kind}"></figure>`,
  ).join('');
  await Promise.all([...root.querySelectorAll('img')].map((image) => image.decode()));
  window.showcaseReady = true;
}

/** Title, one line on what the game is, and two armies facing each other with resources between them. */
async function showBanner(): Promise<void> {
  const row = (kinds: readonly ModelKind[], color: string, flip: boolean) => kinds.map((kind) =>
    `<img src="${modelDataUrl(kind, color)}" width="72" height="72" alt="${kind}"${flip ? ' style="transform:scaleX(-1)"' : ''}>`,
  ).join('');
  root.innerHTML = `<div id="banner" style="width:1200px;height:300px;box-sizing:border-box;padding:36px 48px;`
    + `background:radial-gradient(circle at 50% 130%,#3b2a12 0%,${PALETTE.background} 70%);border-radius:16px;`
    + 'display:flex;flex-direction:column;justify-content:space-between">'
    + `<div><div style="font-size:56px;font-weight:800;color:${PALETTE.accent}">Ant Colony Wars</div>`
    + `<div style="font-size:24px;color:${PALETTE.text};margin-top:6px">Viết Java, chỉ huy đội quân, xem trận đấu trên bản đồ.</div></div>`
    + '<div style="display:flex;align-items:flex-end;justify-content:space-between">'
    + `<div style="display:flex;gap:8px">${row(['HQ', 'WORKER', 'MELEE', 'RANGED', 'SIEGE'], TEAM_COLOR, false)}</div>`
    + `<div style="display:flex;gap:8px">${row(['WOOD', 'MEAT', 'SULFUR'], TEAM_COLOR, false)}</div>`
    + `<div style="display:flex;gap:8px">${row(['SIEGE', 'RANGED', 'MELEE', 'TOWER', 'HQ'], ENEMY_COLOR, true)}</div></div></div>`;
  await Promise.all([...root.querySelectorAll('img')].map((image) => image.decode()));
  window.showcaseReady = true;
}

async function showBoard(matchId: string, coords: boolean): Promise<void> {
  root.innerHTML = `<div id="board" style="position:relative;width:${BOARD_PIXELS}px;height:${BOARD_PIXELS}px"><div id="game"></div><svg id="marks" viewBox="0 0 ${BOARD_PIXELS} ${BOARD_PIXELS}" style="position:absolute;inset:0;width:100%;height:100%;pointer-events:none"></svg></div>`;
  const scene = new BattleScene();
  new Phaser.Game({
    type: Phaser.AUTO, width: BOARD_PIXELS, height: BOARD_PIXELS, parent: 'game', backgroundColor: PALETTE.surface, scene,
  });
  const state = await new Promise<MatchState>((resolve) => {
    const socket = new GameSocket(`ws://${window.location.hostname}:8080/game?matchId=${encodeURIComponent(matchId)}`, () => undefined, (message) => {
      socket.disconnect();
      resolve(message.state);
    });
    socket.connect();
  });
  // The coordinate image shows the bare grid so nothing hides the origin and the arrows.
  const shown = coords
    ? { ...state, units: [], headquarters: [], buildings: [], resourceNodes: [], projectiles: [] }
    : state;
  scene.updateSnapshot(shown, { viewerTeamId: null, queues: {} });
  while (!scene.cellBox(0, 0)) await sleep(50);
  // New units fade in, so the overlay waits until the board has settled.
  await sleep(1500);
  const marks = document.querySelector<SVGSVGElement>('#marks')!;
  marks.innerHTML = coords ? coordinateMarks(scene, state) : zoneMarks(scene, state);
  window.showcaseReady = true;
}

/**
 * Small maps number HQ, wood, meat, open ground and the attack route.
 * Large maps number the team 1 base, the middle of the map and the attack route.
 */
function zoneMarks(scene: BattleScene, state: MatchState): string {
  const home = state.headquarters.find((item) => item.teamId === state.teams[0]?.id) ?? state.headquarters[0];
  if (!home) return '';
  const nearest = (type: 'WOOD' | 'MEAT') => state.resourceNodes
    .filter((node) => node.type === type)
    .sort((a, b) => distance(a.position, home.position) - distance(b.position, home.position))[0]?.position;
  const enemy = state.headquarters
    .filter((item) => item.teamId !== home.teamId)
    .sort((a, b) => distance(b.position, home.position) - distance(a.position, home.position))[0]?.position;
  const wood = nearest('WOOD');
  const meat = nearest('MEAT');
  const small = scene.cellBox(0, 0)!.size >= 40;
  let svg = enemy ? arrow(scene, home.position, enemy, small ? 5 : 3, small ? 0.3 : 0.2) : '';
  if (small) {
    svg += region(scene, home.position, home.position, 1);
    if (wood) svg += region(scene, wood, wood, 2);
    if (meat) svg += region(scene, meat, meat, 3);
    const open = openCellNear(state, { x: Math.floor(state.mapWidth / 2), y: Math.floor(state.mapHeight / 2) });
    if (open) svg += region(scene, open, open, 4);
    return svg;
  }
  const base = [home.position, wood, meat, ...state.units.filter((unit) => unit.teamId === home.teamId).map((unit) => unit.position)]
    .filter((cell): cell is Position => cell !== undefined);
  const clampX = (x: number) => Math.max(0, Math.min(state.mapWidth - 1, x));
  const clampY = (y: number) => Math.max(0, Math.min(state.mapHeight - 1, y));
  svg += region(scene,
    { x: clampX(Math.min(...base.map((cell) => cell.x)) - 1), y: clampY(Math.min(...base.map((cell) => cell.y)) - 1) },
    { x: clampX(Math.max(...base.map((cell) => cell.x)) + 1), y: clampY(Math.max(...base.map((cell) => cell.y)) + 1) }, 1);
  const third = (length: number) => Math.floor(length / 3);
  svg += region(scene,
    { x: third(state.mapWidth), y: third(state.mapHeight) },
    { x: state.mapWidth - 1 - third(state.mapWidth), y: state.mapHeight - 1 - third(state.mapHeight) }, 2);
  return svg;
}

/** Empty cell closest to `target`, so the open-ground mark never lands on a mine or a unit. */
function openCellNear(state: MatchState, target: Position): Position | null {
  const taken = new Set<string>();
  const take = (cell: Position, width = 1, height = 1) => {
    for (let dx = 0; dx < width; dx++) for (let dy = 0; dy < height; dy++) taken.add(`${cell.x + dx},${cell.y + dy}`);
  };
  state.units.forEach((unit) => take(unit.position, unit.width, unit.height));
  state.headquarters.forEach((item) => take(item.position));
  state.buildings.forEach((item) => take(item.position));
  state.resourceNodes.forEach((item) => take(item.position));
  const cells: Position[] = [];
  for (let x = 0; x < state.mapWidth; x++) for (let y = 0; y < state.mapHeight; y++) cells.push({ x, y });
  return cells
    .filter((cell) => !taken.has(`${cell.x},${cell.y}`))
    .sort((a, b) => distance(a, target) - distance(b, target))[0] ?? null;
}

function coordinateMarks(scene: BattleScene, state: MatchState): string {
  const origin = scene.cellBox(0, 0)!;
  const size = origin.size;
  const right = scene.cellBox(state.mapWidth - 1, 0)!;
  const bottom = scene.cellBox(0, state.mapHeight - 1)!;
  // Axes run outside the row and column numbers.
  const axis = origin.left - 34;
  let svg = `<rect x="${origin.left}" y="${origin.top}" width="${size}" height="${size}" fill="${MARK}" fill-opacity="0.25" stroke="${MARK}" stroke-width="4"/>`;
  svg += label(origin.left + size / 2, origin.top + size / 2 + 6, '(0,0)', 18);
  svg += line(origin.left, origin.top - 34, right.left + size, origin.top - 34, '#f8fafc', true);
  svg += label(right.left + size + 16, origin.top - 28, 'x', 20);
  svg += line(axis, origin.top, axis, bottom.top + size, '#f8fafc', true);
  svg += label(axis, bottom.top + size + 24, 'y', 20);

  const from = { x: Math.floor(state.mapWidth / 4), y: Math.floor(state.mapHeight / 2) };
  const directions: [string, Position][] = [['UP', { x: 0, y: -1 }], ['RIGHT', { x: 1, y: 0 }], ['DOWN', { x: 0, y: 1 }], ['LEFT', { x: -1, y: 0 }]];
  const start = center(scene, from);
  svg += `<rect x="${start.x - size / 2}" y="${start.y - size / 2}" width="${size}" height="${size}" fill="none" stroke="#f8fafc" stroke-width="3"/>`;
  for (const [name, step] of directions) {
    const end = center(scene, { x: from.x + step.x * 2, y: from.y + step.y * 2 });
    svg += line(start.x + step.x * size * 0.55, start.y + step.y * size * 0.55, end.x, end.y, '#f8fafc', true);
    svg += label(end.x + step.x * size * 0.9, end.y + step.y * size * 0.7 + (step.y === 0 ? 6 : 0), name, 16);
  }

  const shooter = { x: Math.floor(state.mapWidth / 2), y: state.mapHeight - 2 };
  const target = { x: state.mapWidth - 2, y: Math.floor(state.mapHeight / 4) };
  const path = projectilePath(shooter, target);
  path.forEach((cell, index) => {
    const box = scene.cellBox(cell.x, cell.y)!;
    const first = index === 0;
    svg += `<rect x="${box.left + 3}" y="${box.top + 3}" width="${size - 6}" height="${size - 6}" fill="${first ? 'none' : MARK}" fill-opacity="0.35" stroke="${first ? '#f8fafc' : MARK}" stroke-width="${first ? 3 : 2}"/>`;
  });
  const source = center(scene, shooter);
  const goal = center(scene, target);
  svg += label(source.x, source.y + size * 0.95, 'quân bắn', 16);
  svg += label(goal.x, goal.y - size * 0.7, 'đích', 16);
  return svg;
}

/** Cells a projectile crosses, one horizontal or vertical step at a time, as the server computes them. */
function projectilePath(start: Position, target: Position): Position[] {
  const result: Position[] = [];
  let { x, y } = start;
  const dx = Math.abs(target.x - x);
  const dy = Math.abs(target.y - y);
  const sx = Math.sign(target.x - x);
  const sy = Math.sign(target.y - y);
  let error = dx - dy;
  for (;;) {
    result.push({ x, y });
    if (x === target.x && y === target.y) return result;
    const doubled = error * 2;
    const stepX = doubled > -dy;
    const stepY = doubled < dx;
    if (stepX) { error -= dy; x += sx; }
    if (stepX && stepY) result.push({ x, y });
    if (stepY) { error += dx; y += sy; }
  }
}

/** Red frame around the cells from `from` to `to`, numbered at its top-right corner. */
function region(scene: BattleScene, from: Position, to: Position, number: number): string {
  const first = scene.cellBox(from.x, from.y)!;
  const last = scene.cellBox(to.x, to.y)!;
  const pad = Math.max(3, first.size * 0.1);
  const left = first.left - pad;
  const top = first.top - pad;
  const width = last.left + last.size - first.left + pad * 2;
  const height = last.top + last.size - first.top + pad * 2;
  return `<rect x="${left}" y="${top}" width="${width}" height="${height}" fill="none" stroke="${MARK}" stroke-width="4" rx="4"/>`
    + badge(left + width, top, number);
}

/** Dashed route between two cells, numbered at `share` of the way along. */
function arrow(scene: BattleScene, from: Position, to: Position, number: number, share: number): string {
  const a = center(scene, from);
  const b = center(scene, to);
  return line(a.x, a.y, b.x, b.y, MARK, true, '10 8') + badge(a.x + (b.x - a.x) * share, a.y + (b.y - a.y) * share, number);
}

function badge(x: number, y: number, number: number): string {
  return `<circle cx="${x}" cy="${y}" r="17" fill="${MARK}" stroke="#ffffff" stroke-width="3"/>`
    + `<text x="${x}" y="${y + 6}" text-anchor="middle" font-family='${FONT_FAMILY}' font-weight="800" font-size="18" fill="#ffffff">${number}</text>`;
}

function line(x1: number, y1: number, x2: number, y2: number, color: string, head: boolean, dash = ''): string {
  const angle = Math.atan2(y2 - y1, x2 - x1);
  const tip = (side: number) => `${x2 - 14 * Math.cos(angle + side * 0.45)},${y2 - 14 * Math.sin(angle + side * 0.45)}`;
  return `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="${color}" stroke-width="4" stroke-linecap="round"${dash ? ` stroke-dasharray="${dash}"` : ''}/>`
    + (head ? `<polygon points="${x2},${y2} ${tip(1)} ${tip(-1)}" fill="${color}"/>` : '');
}

function label(x: number, y: number, text: string, size: number): string {
  return `<text x="${x}" y="${y}" text-anchor="middle" font-family='${FONT_FAMILY}' font-weight="800" font-size="${size}" fill="#ffffff" stroke="#0b1020" stroke-width="4" paint-order="stroke">${text}</text>`;
}

function center(scene: BattleScene, cell: Position): { x: number; y: number } {
  const box = scene.cellBox(cell.x, cell.y)!;
  return { x: box.left + box.size / 2, y: box.top + box.size / 2 };
}

function distance(a: Position, b: Position): number {
  return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => window.setTimeout(resolve, ms));
}
