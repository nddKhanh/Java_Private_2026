import Phaser from 'phaser';
import {
  BREAK_MS, diffEntities, headingOf, headquartersFell, HIT_FLASH_MS, MOVE_MS, projectileOrigin, projectileTarget, snapshotEntities,
  type EntityGroup, type EntitySnapshot,
} from './boardDiff';
import {
  areaCamera, BASE_CANVAS, botLight, clampScroll, clampZoom, coordinateStep, groundAt, HIDDEN_CELL, hpColor, hpRatio,
  maxZoom, REJECT_FLASH_MS, screenAt, scrollToKeep, worldAt, type BotLight,
} from './boardStatus';
import { entityName } from './commandLog';
import { modelDataUrl, modelKey, type ModelKind } from './models';
import { BOARD, FONT_FAMILY, FONT_WEIGHTS, hexNumber, PALETTE } from './theme';
import { blockers, lightFrom, type Fog, type VisionRules } from './vision';
import type { MatchState, QueuedCommand, Team, TutorialArea } from './types';

/** Board geometry in world coordinates; it only changes with the map size or the canvas size. */
interface BoardLayout {
  originX: number;
  originY: number;
  cellSize: number;
  columns: number;
  rows: number;
}

/** What the viewer's own connection adds on top of the shared match state. */
export interface ViewerOverlay {
  viewerTeamId: string | null;
  queues: Record<string, QueuedCommand[]>;
  /** Ticks per second; a move glides over the ticks its unit type takes for one step. */
  speed?: number;
  moveTicks?: Record<string, number>;
  /** Torchlight of the team being viewed; null shows the whole map. */
  fog?: Fog | null;
  /** Light radius of each unit type, drawn as a glow around the viewer's units. */
  vision?: VisionRules | null;
  /** Closed tutorial cells beside the open area that are not real rock; drawn plain, without a wall. */
  hiddenCells?: Array<{ x: number; y: number }>;
}

/** One entity as the board draws it: model, footprint in cells, health and owner. */
interface Drawable {
  id: string;
  group: EntityGroup;
  teamId: string | null;
  kind: ModelKind;
  hp: number;
  /** Null for resources and projectiles, which have no health. */
  maxHp: number | null;
  x: number;
  y: number;
  width: number;
  height: number;
  scale: number;
  flip: boolean;
  /** Direction a unit last moved or acted in; null for everything else. */
  facing: string | null;
  /** Heading of a projectile in degrees, from where it was fired toward its target. */
  heading?: number;
  /** A building still under construction, drawn as a faded scaffold. */
  constructing?: boolean;
  /** Unit type as the server names it, for its walking speed. */
  unitType?: string;
  /** Takes commands, so it shows a status light for its own team. */
  commandable: boolean;
  /** Resource amount shown next to a resource node; unknown outside the light. */
  amount?: number;
  /** An enemy building last seen here, drawn faded while its cell is dark. */
  remembered?: boolean;
}

/**
 * The game objects of one entity, kept across states so only what changed is redrawn.
 * `cx`/`cy` is the center on screen, which trails the state while a move animates.
 */
interface EntityView {
  item: Drawable;
  cx: number;
  cy: number;
  image: Phaser.GameObjects.Image | null;
  textureKey: string;
  label: Phaser.GameObjects.Text | null;
  labelDy: number;
  compactId: string;
  detail: string;
  compact: boolean;
  hovered: boolean;
  amount: Phaser.GameObjects.Text | null;
  amountDx: number;
  amountDy: number;
  bar: Phaser.GameObjects.Graphics | null;
  light: Phaser.GameObjects.Graphics | null;
  /** Inputs of the last bar, light and label drawing; nothing is redrawn while it stays the same. */
  signature: string;
  tween: Phaser.Tweens.Tween | null;
}

/** Cells x0..x1-1 by y0..y1-1. */
interface CellWindow {
  x0: number;
  y0: number;
  x1: number;
  y1: number;
}

/** Largest side of the baked ground texture, in pixels; GPUs take at least 4096. */
const MAX_GROUND_TEXTURE = 4096;
/** Sides of a pebble or rock speck; a few pixels wide, it looks round with eight. */
const PEBBLE_SIDES = 8;
/** Quiet time after the last zoom change before the ground is baked again at the new zoom. */
const GROUND_REBAKE_MS = 160;

interface CoordinateLabel {
  axis: 'column' | 'row';
  index: number;
  text: Phaser.GameObjects.Text;
}

const LIGHT_COLORS: Record<BotLight, { fill: string; glow: boolean }> = {
  idle: { fill: '#334155', glow: false },
  busy: { fill: PALETTE.success, glow: true },
  rejected: { fill: PALETTE.warning, glow: true },
};

/** Widest a cell may get on screen when zoomed in, in base-canvas pixels. */
const MAX_CELL_PIXELS = 220;
/** Mouse movement, in base-canvas pixels, before a press turns into dragging instead of a click. */
const DRAG_THRESHOLD = 6;
const WHEEL_STEP = 1.2;
const HIT_COLOR = 0xf87171;
const BREAK_PIECES = 8;

/** Stable pseudo-random value in [0, 1) for a cell, so decoration does not change between redraws. */
function noise(x: number, y: number, salt: number): number {
  let hash = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(salt, 1442695041);
  hash = Math.imul(hash ^ (hash >>> 13), 1274126177);
  return ((hash ^ (hash >>> 16)) >>> 0) / 4294967296;
}

/** Color between two `#rrggbb` values as the number Phaser expects; share 0 gives the first. */
function mixColor(from: string, to: string, share: number): number {
  const a = hexNumber(from);
  const b = hexNumber(to);
  const channel = (shift: number) => Math.round(((a >> shift) & 0xff) + ((((b >> shift) & 0xff) - ((a >> shift) & 0xff)) * share));
  return (channel(16) << 16) | (channel(8) << 8) | channel(0);
}
const TURN_MS = 140;
/** A shot flies this long per cell, capped so a long shot still lands quickly. */
const ARROW_CELL_MS = 35;
const ARROW_MAX_MS = 220;
/** The ballista is drawn from above pointing up; it turns to face where it moves. */
const SIEGE_ANGLES: Record<string, number> = { UP: 0, RIGHT: 90, DOWN: 180, LEFT: -90 };

export class BattleScene extends Phaser.Scene {
  private latestState: MatchState | null = null;
  private overlay: ViewerOverlay = { viewerTeamId: null, queues: {} };
  private layout: BoardLayout | null = null;
  private selectedId: string | null = null;
  private selectListener: (id: string | null) => void = () => {};
  private zoomListener: (zoom: number, max: number) => void = () => {};
  private readonly rejectedAt = new Map<string, number>();
  private readonly pendingTextures = new Set<string>();
  private redrawQueued = false;
  private zoom = 1;
  /** Draws coordinate labels unzoomed on top of the board; the main camera draws the zoomable world. */
  private uiCamera: Phaser.Cameras.Scene2D.Camera | null = null;
  private uiObjects: Phaser.GameObjects.GameObject[] = [];
  private coordinateLabels: CoordinateLabel[] = [];
  private readonly coordinateIndex = new Map<string, CoordinateLabel>();
  private coordinateBands: Phaser.GameObjects.Graphics | null = null;
  /** Every how many cells a coordinate label stands, and the text style of the labels, for the current zoom. */
  private coordinateStep = 1;
  private coordinateStyle: Phaser.Types.GameObjects.Text.TextStyle = {};
  private drag: { x: number; y: number; scrollX: number; scrollY: number; moved: boolean } | null = null;

  /** Entities on the board by id, and the state they were last synced to. */
  private readonly views = new Map<string, EntityView>();
  private shown = new Map<string, EntitySnapshot>();
  /** Pieces of break effects and entities fading out; dropped at once when the tab comes back. */
  private readonly effects = new Set<Phaser.GameObjects.GameObject>();
  /** Running turn of each model, so a new heading replaces it without stopping its other tweens. */
  private readonly turning = new WeakMap<Phaser.GameObjects.Image, Phaser.Tweens.Tween>();
  /** Ground of the cells in groundWindow, baked into one texture so a frame draws it as a single image. */
  private ground: Phaser.GameObjects.RenderTexture | null = null;
  /** Cells baked into the ground texture and the zoom they were baked at; null before the first bake. */
  private groundWindow: CellWindow & { zoom: number } | null = null;
  /** Ground part of the style key: map size, canvas width, terrain and hidden cells, without the zoom. */
  private groundKey = '';
  /** Terrain array of the last state and its rows joined, rebuilt only when the array changes. */
  private terrainRows: string[] | undefined;
  private terrainText = '';
  /** Pending sharp bake after the zoom stops changing. */
  private groundRebake: Phaser.Time.TimerEvent | null = null;
  /** What the ground is drawn from, kept so a drag can bake the cells it brings into view. */
  private groundSource: { state: MatchState; cellOnScreen: number; at: (x: number, y: number) => string } | null = null;
  private glow: Phaser.GameObjects.Graphics | null = null;
  private zones: Phaser.GameObjects.Graphics | null = null;
  private darkness: Phaser.GameObjects.Graphics | null = null;
  private torchlight: Phaser.GameObjects.Graphics | null = null;
  /** Warm halo around every burning torch, like the one around each headquarters. */
  private torchHalo: Phaser.GameObjects.Graphics | null = null;
  /** Line each shot flies along, fixed when it is fired: from its shooter to the center of its target. */
  private readonly shots = new Map<string, { start: { x: number; y: number }; end: { x: number; y: number }; heading: number }>();
  private selection: Phaser.GameObjects.Graphics | null = null;
  private waitingText: Phaser.GameObjects.Text | null = null;
  /** Layout and zoom the ground, coordinates and sizes were last drawn for. */
  private styleKey = '';
  /** Tutorial cell the arrow points at and the entities that pulse. */
  private marks: { arrow: { x: number; y: number } | null; highlight: string[] } = { arrow: null, highlight: [] };
  private marksKey = '';
  private markRings: Phaser.GameObjects.Graphics | null = null;
  private markArrow: Phaser.GameObjects.Graphics | null = null;
  /** Area to frame once the board has a layout. */
  private pendingFocus: { area: TutorialArea; animate: boolean; topShare: number } | null = null;
  private focusTween: Phaser.Tweens.Tween | null = null;

  constructor() {
    super('battle');
  }

  /** Canvas pixels per base-layout pixel; the canvas grows with the screen's pixel density. */
  private get ui(): number {
    return this.scale.width / BASE_CANVAS;
  }

  create(): void {
    this.uiCamera = this.cameras.add(0, 0, this.scale.width, this.scale.height);
    this.renderWaitingState();
    // Text objects add canvas textures too, so only model textures trigger a redraw, batched into one per frame.
    this.textures.on(Phaser.Textures.Events.ADD, (key: string) => {
      if (!this.pendingTextures.delete(key) || this.redrawQueued) return;
      this.redrawQueued = true;
      this.time.delayedCall(0, () => {
        this.redrawQueued = false;
        this.rerender();
      });
    });
    // Phaser draws text on a canvas, which only uses the bundled font once the browser has loaded it.
    void Promise.all(FONT_WEIGHTS.map((weight) => document.fonts.load(`${weight} 16px "Be Vietnam Pro"`, 'Đội Gỗ')))
      .catch(() => undefined)
      .then(() => {
        if (!this.latestState) return this.renderWaitingState();
        // Text drawn before the font arrived keeps the fallback font until its style is set again.
        this.styleKey = '';
        this.views.forEach((view) => { view.signature = ''; });
        this.rerender();
      });
    // A hidden tab gets no animation frames; when it comes back, skip what piled up and show the latest state.
    const onVisibility = () => {
      if (!document.hidden) this.skipToLatest();
    };
    document.addEventListener('visibilitychange', onVisibility);
    this.events.once(Phaser.Scenes.Events.DESTROY, () => document.removeEventListener('visibilitychange', onVisibility));
    if (this.latestState) this.rerender();
    this.bindPointer();
  }

  /** Called with the unit, headquarters or building id under a click, or null when the click hits empty ground. */
  onSelect(listener: (id: string | null) => void): void {
    this.selectListener = listener;
  }

  /** Called with the zoom level and its upper limit whenever either changes. */
  onZoom(listener: (zoom: number, max: number) => void): void {
    this.zoomListener = listener;
  }

  setSelected(id: string | null): void {
    this.selectedId = id;
    this.drawSelection();
  }

  updateSnapshot(state: MatchState, overlay: ViewerOverlay): void {
    const resized = !this.latestState || this.latestState.mapWidth !== state.mapWidth
      || this.latestState.mapHeight !== state.mapHeight;
    this.latestState = state;
    this.overlay = overlay;
    if (this.isActive()) this.sync(state, !document.hidden);
    if (resized) this.zoomListener(this.zoom, this.zoomLimit());
  }

  /** Canvas pixel of a cell's top-left corner and the cell size at zoom 1; null before the first state. */
  cellBox(x: number, y: number): { left: number; top: number; size: number } | null {
    const layout = this.layout;
    if (!layout) return null;
    return { left: layout.originX + x * layout.cellSize, top: layout.originY + y * layout.cellSize, size: layout.cellSize };
  }

  /** Turns the status light of these bots orange for a moment. */
  markRejected(subjectIds: string[]): void {
    if (subjectIds.length === 0) return;
    const now = Date.now();
    subjectIds.forEach((id) => this.rejectedAt.set(id, now));
    if (this.isActive()) {
      this.rerender();
      this.time.delayedCall(REJECT_FLASH_MS + 50, () => this.rerender());
    }
  }

  /** Zooms around the middle of the view; used by the zoom buttons. */
  zoomBy(factor: number): void {
    this.zoomAt(factor, this.scale.width / 2, this.scale.height / 2);
  }

  /** Back to the whole board. */
  resetZoom(): void {
    this.focusTween?.stop();
    this.applyZoom(1, 0, 0);
  }

  /**
   * Frames the open part of the tutorial map below the top `topShare` of the board, where the tutorial card sits;
   * with `animate`, the camera glides out to it.
   */
  focusArea(area: TutorialArea, animate: boolean, topShare = 0): void {
    const layout = this.layout;
    if (!layout || !this.isActive()) {
      this.pendingFocus = { area, animate, topShare };
      return;
    }
    this.pendingFocus = null;
    const target = areaCamera(area, layout, this.scale.width, this.zoomLimit(), topShare);
    this.focusTween?.stop();
    if (!animate) {
      this.applyZoom(target.zoom, target.scrollX, target.scrollY);
      return;
    }
    const camera = this.cameras.main;
    const from = { zoom: this.zoom, scrollX: camera.scrollX, scrollY: camera.scrollY };
    this.focusTween = this.tweens.addCounter({
      from: 0,
      to: 1,
      duration: 1200,
      ease: 'Sine.easeInOut',
      onUpdate: (tween) => {
        const k = tween.getValue() ?? 1;
        this.applyZoom(
          from.zoom + (target.zoom - from.zoom) * k,
          from.scrollX + (target.scrollX - from.scrollX) * k,
          from.scrollY + (target.scrollY - from.scrollY) * k,
        );
      },
    });
  }

  /** Arrow over one cell and a pulsing ring around each listed entity; empty values clear them. */
  setTutorialMarks(arrow: { x: number; y: number } | null, highlight: string[]): void {
    this.marks = { arrow, highlight };
    this.rerender();
  }

  private isActive(): boolean {
    return Boolean(this.sys?.isActive());
  }

  /** True once moves, shots, breaks and camera glides have ended; endless glows and pulses do not count. */
  isSettled(): boolean {
    if (!this.isActive()) return true;
    return this.tweens.getTweens().every((tween) => tween.isInfinite || !tween.isPlaying());
  }

  private bindPointer(): void {
    const camera = this.cameras.main;
    this.input.on('pointerdown', (pointer: Phaser.Input.Pointer) => {
      this.drag = { x: pointer.x, y: pointer.y, scrollX: camera.scrollX, scrollY: camera.scrollY, moved: false };
    });
    this.input.on('pointermove', (pointer: Phaser.Input.Pointer) => {
      const drag = this.drag;
      if (!drag || !pointer.isDown) return;
      const dx = pointer.x - drag.x;
      const dy = pointer.y - drag.y;
      if (!drag.moved && Math.hypot(dx, dy) < DRAG_THRESHOLD * this.ui) return;
      drag.moved = true;
      camera.setScroll(
        clampScroll(drag.scrollX - dx / this.zoom, this.scale.width, this.zoom),
        clampScroll(drag.scrollY - dy / this.zoom, this.scale.height, this.zoom),
      );
      // A drag moves only the ground and the labels; units keep their places on the board.
      this.ensureGround();
      this.positionCoordinates();
    });
    this.input.on('pointerup', (pointer: Phaser.Input.Pointer) => {
      const drag = this.drag;
      this.drag = null;
      if (!drag || drag.moved) return;
      this.selectAt(
        worldAt(pointer.x, this.scale.width, this.zoom, camera.scrollX),
        worldAt(pointer.y, this.scale.height, this.zoom, camera.scrollY),
      );
    });
    this.input.on('wheel', (pointer: Phaser.Input.Pointer, _over: unknown, _dx: number, dy: number) => {
      if (dy !== 0) this.zoomAt(dy < 0 ? WHEEL_STEP : 1 / WHEEL_STEP, pointer.x, pointer.y);
    });
  }

  private zoomLimit(): number {
    return this.layout ? maxZoom(this.layout.cellSize, MAX_CELL_PIXELS * this.ui) : 1;
  }

  /** Zooms while keeping the board point under (screenX, screenY) in place. */
  private zoomAt(factor: number, screenX: number, screenY: number): void {
    const next = clampZoom(this.zoom * factor, this.zoomLimit());
    if (Math.abs(next - this.zoom) < 1e-6) return;
    const camera = this.cameras.main;
    const worldX = worldAt(screenX, this.scale.width, this.zoom, camera.scrollX);
    const worldY = worldAt(screenY, this.scale.height, this.zoom, camera.scrollY);
    this.applyZoom(
      next,
      scrollToKeep(worldX, screenX, this.scale.width, next),
      scrollToKeep(worldY, screenY, this.scale.height, next),
    );
  }

  private applyZoom(zoom: number, scrollX: number, scrollY: number): void {
    this.zoom = zoom;
    this.cameras.main.setZoom(zoom).setScroll(scrollX, scrollY);
    this.rerender();
    this.zoomListener(zoom, this.zoomLimit());
  }

  /** Redraws sizes and decorations for the current state without animating anything. */
  private rerender(): void {
    if (this.latestState && this.isActive()) this.sync(this.latestState, false);
  }

  private selectAt(worldX: number, worldY: number): void {
    const state = this.latestState;
    const layout = this.layout;
    if (!state || !layout) return;
    const x = Math.floor((worldX - layout.originX) / layout.cellSize);
    const y = Math.floor((worldY - layout.originY) / layout.cellSize);
    const unit = state.units.find((item) => item.hp > 0 && x >= item.position.x && x < item.position.x + item.width
      && y >= item.position.y && y < item.position.y + item.height);
    const headquarters = state.headquarters.find((item) => item.hp > 0 && item.position.x === x && item.position.y === y);
    const building = state.buildings.find((item) => item.hp > 0 && item.position.x === x && item.position.y === y);
    this.selectListener(unit?.id ?? headquarters?.id ?? building?.id ?? null);
  }

  /** Font size in world pixels that shows as `screenPixels` base pixels at the current zoom. */
  private fontPx(screenPixels: number): string {
    return `${((screenPixels * this.ui) / this.zoom).toFixed(2)}px`;
  }

  /** Length in world pixels that shows as `screenPixels` base pixels at the current zoom. */
  private screenLength(screenPixels: number): number {
    return (screenPixels * this.ui) / this.zoom;
  }

  /** Text rendered at the zoom level so it stays sharp when zoomed in. */
  private get textResolution(): number {
    return Math.min(4, Math.max(1, this.zoom));
  }

  /** Cells that look this small on screen hide ID labels until the entity is hovered. */
  private get cellOnScreen(): number {
    return this.layout ? (this.layout.cellSize * this.zoom) / this.ui : 0;
  }

  /** Objects drawn by the zoomable main camera only. */
  private world<T extends Phaser.GameObjects.GameObject>(object: T): T {
    this.uiCamera?.ignore(object);
    return object;
  }

  private renderWaitingState(): void {
    if (this.latestState) return;
    this.waitingText?.destroy();
    this.waitingText = this.add.text(this.scale.width / 2, this.scale.height / 2, 'Đang chờ dữ liệu trận từ server…', {
      color: PALETTE.muted,
      fontFamily: FONT_FAMILY,
      fontSize: `${22 * this.ui}px`,
      fontStyle: '500',
    }).setOrigin(0.5);
  }

  /**
   * Brings the board to `state`: entities that appeared are created, changed ones updated and gone ones removed,
   * by id. With `animate`, moves slide, hits flash and destroyed entities break apart; otherwise everything jumps.
   */
  private sync(state: MatchState, animate: boolean): void {
    this.waitingText?.destroy();
    this.waitingText = null;
    // The first state of a match shows the board as it is; only later changes animate.
    animate = animate && this.shown.size > 0;
    this.updateLayout(state);
    const cellOnScreen = this.cellOnScreen;
    const compact = cellOnScreen < 28;
    const teams = new Map(state.teams.map((team) => [team.id, team]));
    const hidden = (this.overlay.hiddenCells ?? []).map((cell) => `${cell.x},${cell.y}`).join(';');
    // States share one terrain array until it changes, so its text is rebuilt only then.
    if (state.terrain !== this.terrainRows) {
      this.terrainRows = state.terrain;
      this.terrainText = (state.terrain ?? []).join('/');
    }
    const groundKey = `${state.mapWidth}x${state.mapHeight}|${this.scale.width}|${this.terrainText}|${hidden}`;
    const key = `${groundKey}|${this.zoom}`;
    if (key !== this.styleKey) {
      this.styleKey = key;
      if (groundKey !== this.groundKey) {
        this.groundKey = groundKey;
        this.drawGround(state, cellOnScreen);
      } else {
        this.groundAfterZoom(cellOnScreen);
      }
      this.drawCoordinates(state, cellOnScreen);
      this.views.forEach((view) => { view.signature = ''; });
    }
    this.drawHeadquartersZones(state, teams);
    this.drawTorchHalos(state);
    this.drawDarkness(state);
    this.drawTorchlight(state);

    const drawables = new Map(this.collectDrawables(state).map((item) => [item.id, item]));
    this.ensureTextures([...drawables.values()], teams);
    const next = snapshotEntities(state);
    const now = Date.now();
    for (const change of diffEntities(this.shown, next)) {
      if (change.type === 'remove') {
        const view = this.views.get(change.id);
        this.views.delete(change.id);
        if (!view) continue;
        // Under fog a unit that left without dying walked into the dark, and a remembered building found gone just fades.
        const outOfSight = Boolean(this.overlay.fog) && (change.group === 'unit'
          ? !state.retiredUnitIds.includes(change.id)
          : Boolean(view.item.remembered));
        // A mine leaves only by blowing up; the server sends the blast, hidden mines included, so it just goes.
        if (view.item.kind === 'MINE') {
          this.destroyView(view);
          continue;
        }
        if (animate && outOfSight) this.fadeOut(view, 1, 300);
        if (outOfSight) continue;
        if (animate && change.destroyed) this.breakApart(view, teams, true);
        else if (animate && change.group === 'projectile') this.fadeOut(view, 1.7, 160);
        else if (animate) this.fadeOut(view, 1, 300);
        else this.destroyView(view);
        continue;
      }
      const item = drawables.get(change.id);
      if (!item) continue;
      const target = this.centerOf(item);
      if (change.type === 'create') {
        const view = this.createView(item, target);
        this.views.set(item.id, view);
        this.refreshView(view, teams, compact, now);
        if (animate) this.animateArrival(view, state, target);
        continue;
      }
      const view = this.views.get(change.id);
      if (!view) continue;
      const lostHp = view.item.maxHp !== null && item.maxHp !== null ? view.item.hp - item.hp : 0;
      if (item.facing === 'UP' || item.facing === 'DOWN') item.flip = view.item.flip;
      view.item = item;
      this.refreshView(view, teams, compact, now);
      // A shot plays its whole flight when it appears, so the server's cell steps do not move it again.
      if (item.group === 'projectile') continue;
      if (change.moved) {
        if (animate) this.slide(view, target, 'Linear');
        else this.snap(view, target);
      } else if (!view.tween && (view.cx !== target.x || view.cy !== target.y)) {
        this.snap(view, target);
      }
      if (animate && change.damaged) this.flashHit(view, lostHp);
      if (animate && headquartersFell(this.shown.get(change.id), next.get(change.id)!)) this.breakApart(view, teams, false);
    }
    // Entities that did not change still need new sizes after a zoom and new lights after a queue update.
    for (const view of this.views.values()) this.refreshView(view, teams, compact, now);
    this.shown = next;
    this.drawSelection();
    this.drawTutorialMarks();
    this.cameras.main.ignore(this.uiObjects);
    if (this.pendingFocus) {
      const { area, animate, topShare } = this.pendingFocus;
      this.time.delayedCall(0, () => this.focusArea(area, animate, topShare));
      this.pendingFocus = null;
    }
  }

  private drawTutorialMarks(): void {
    const layout = this.layout;
    const rings = this.marks.highlight
      .map((id) => this.views.get(id))
      .filter((view): view is EntityView => Boolean(view) && view!.item.hp > 0);
    const key = layout ? JSON.stringify([this.marks.arrow, rings.map((view) => [view.cx, view.cy]),
      layout.cellSize, layout.originX, this.zoom]) : '';
    if (key === this.marksKey) return;
    this.marksKey = key;
    this.markRings?.destroy();
    this.markArrow?.destroy();
    this.markRings = null;
    this.markArrow = null;
    if (!layout) return;
    const color = hexNumber(PALETTE.warning);
    if (rings.length > 0) {
      const graphics = this.world(this.add.graphics().setDepth(40));
      graphics.lineStyle(this.cellPart(layout.cellSize, 0.1, 3, 6), color, 1);
      for (const view of rings) {
        const radius = (Math.max(view.item.width, view.item.height) * layout.cellSize) * 0.75;
        graphics.strokeCircle(view.cx, view.cy, radius);
      }
      this.tweens.add({ targets: graphics, alpha: { from: 1, to: 0.3 }, duration: 650, yoyo: true, repeat: -1 });
      this.markRings = graphics;
    }
    if (this.marks.arrow) {
      const size = Math.max(layout.cellSize * 0.7, this.screenLength(18));
      const x = layout.originX + (this.marks.arrow.x + 0.5) * layout.cellSize;
      const y = layout.originY + this.marks.arrow.y * layout.cellSize - size * 0.15;
      const graphics = this.world(this.add.graphics().setDepth(41)).setPosition(x, y);
      graphics.fillStyle(color, 1).lineStyle(this.screenLength(2), hexNumber(PALETTE.surface), 1);
      graphics.fillTriangle(-size / 2, -size, size / 2, -size, 0, 0);
      graphics.strokeTriangle(-size / 2, -size, size / 2, -size, 0, 0);
      this.tweens.add({ targets: graphics, y: y - size * 0.35, duration: 550, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
      this.markArrow = graphics;
    }
  }

  /** Cell size and board origin that fit the whole map into the canvas. */
  private updateLayout(state: MatchState): void {
    const boardPadding = 42 * this.ui;
    const cellSize = Math.min(
      (this.scale.width - boardPadding * 2) / state.mapWidth,
      (this.scale.height - boardPadding * 2) / state.mapHeight,
    );
    const originX = (this.scale.width - cellSize * state.mapWidth) / 2;
    const originY = (this.scale.height - cellSize * state.mapHeight) / 2;
    this.layout = { originX, originY, cellSize, columns: state.mapWidth, rows: state.mapHeight };
  }

  /** World position of an entity's center at its state cell. */
  private centerOf(item: Pick<Drawable, 'x' | 'y' | 'width' | 'height'>): { x: number; y: number } {
    const layout = this.layout!;
    return {
      x: layout.originX + (item.x + item.width / 2) * layout.cellSize,
      y: layout.originY + (item.y + item.height / 2) * layout.cellSize,
    };
  }

  /** Units, headquarters, buildings, resources and projectiles in drawing order, back to front. */
  private collectDrawables(state: MatchState): Drawable[] {
    const resources: Drawable[] = state.resourceNodes.map((item) => ({
      id: item.id, group: 'resource', teamId: null, kind: item.type, hp: item.amount === 0 ? 0 : 1, maxHp: null,
      amount: item.amount, x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 0.92, flip: false,
      facing: null, commandable: false,
    }));
    const buildings: Drawable[] = state.buildings.map((item) => ({
      id: item.id, group: 'building', teamId: item.teamId, kind: item.type, hp: item.hp, maxHp: item.maxHp,
      // A rock fills its cell exactly, like the blocked rock around it.
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: item.type === 'ROCK' ? 1 : 1.02, flip: false,
      facing: null, commandable: item.type === 'BARRACKS', constructing: Boolean(item.constructing),
      remembered: Boolean(this.overlay.fog?.remembered.has(item.id)),
    }));
    const headquarters: Drawable[] = state.headquarters.map((item) => ({
      id: item.id, group: 'headquarters', teamId: item.teamId, kind: 'HQ', hp: item.hp, maxHp: item.maxHp,
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 1.18, flip: false, facing: null, commandable: true,
      remembered: Boolean(this.overlay.fog?.remembered.has(item.id)),
    }));
    const units: Drawable[] = state.units.map((item) => ({
      id: item.id, group: 'unit', teamId: item.teamId, kind: this.unitKind(item.type), hp: item.hp, maxHp: item.maxHp,
      x: item.position.x, y: item.position.y, width: item.width, height: item.height, scale: 1.04,
      flip: item.facing === 'LEFT' && item.type !== 'SIEGE', facing: item.facing, commandable: item.type !== 'BOSS',
      unitType: item.type,
    }));
    const flying = new Set(state.projectiles.map((item) => item.id));
    [...this.shots.keys()].filter((id) => !flying.has(id)).forEach((id) => this.shots.delete(id));
    const projectiles: Drawable[] = state.projectiles.map((item) => {
      if (!this.shots.has(item.id)) {
        const start = projectileOrigin(state, item.id) ?? item.position;
        const end = projectileTarget(state, item.id) ?? item.targetPosition;
        this.shots.set(item.id, { start, end, heading: headingOf(start, end) });
      }
      const shot = this.shots.get(item.id)!;
      return {
        id: item.id, group: 'projectile', teamId: item.teamId, kind: 'PROJECTILE', hp: 1, maxHp: null,
        x: shot.end.x, y: shot.end.y, width: 1, height: 1, scale: 0.8, flip: false, facing: null, commandable: false,
        heading: shot.heading,
      };
    });
    return [...resources, ...buildings, ...headquarters, ...units, ...projectiles];
  }

  private unitKind(type: string): ModelKind {
    return type === 'MELEE' || type === 'RANGED' || type === 'SIEGE' || type === 'BOSS' ? type : 'WORKER';
  }

  /** Rasterizes each model the first time a team color needs it; the board redraws once it is ready. */
  private ensureTextures(drawables: Drawable[], teams: Map<string, Team>): void {
    const needed = new Map<string, string>();
    for (const item of drawables) {
      const color = item.teamId ? this.teamColor(teams.get(item.teamId)) : PALETTE.subtle;
      needed.set(modelKey(item.kind, color), modelDataUrl(item.kind, color));
    }
    for (const [key, url] of needed) {
      if (this.textures.exists(key) || this.pendingTextures.has(key)) continue;
      this.pendingTextures.add(key);
      this.textures.addBase64(key, url);
    }
  }

  private createView(item: Drawable, at: { x: number; y: number }): EntityView {
    return {
      item, cx: at.x, cy: at.y, image: null, textureKey: '', label: null, labelDy: 0, compactId: '', detail: '',
      compact: false, hovered: false, amount: null, amountDx: 0, amountDy: 0, bar: null, light: null,
      signature: '', tween: null,
    };
  }

  /**
   * Brings one entity's model, health bar, status light and labels up to date. Each part is redrawn only when
   * something it depends on changed: HP, queue light, zoom or the label text.
   */
  private refreshView(view: EntityView, teams: Map<string, Team>, compact: boolean, now: number): void {
    const item = view.item;
    const cellSize = this.layout!.cellSize;
    const width = item.width * cellSize;
    const height = item.height * cellSize;
    const alive = item.hp > 0;
    const color = item.teamId ? this.teamColor(teams.get(item.teamId)) : PALETTE.subtle;
    const key = modelKey(item.kind, color);
    const ownBot = alive && item.commandable && item.teamId !== null && item.teamId === this.overlay.viewerTeamId;
    const light = ownBot ? botLight(this.overlay.queues[item.id]?.length ?? 0, this.rejectedAt.get(item.id), now) : null;
    const angle = item.kind === 'SIEGE' ? SIEGE_ANGLES[item.facing ?? 'UP'] ?? 0 : item.heading ?? 0;
    const signature = [key, item.hp, item.maxHp, item.amount, item.flip, angle, item.constructing, item.remembered, item.width, item.height,
      light, compact, this.zoom, cellSize].join('|');
    if (signature === view.signature && view.image) return;
    view.signature = signature;

    if (!this.textures.exists(key)) return;
    if (!view.image || view.textureKey !== key) {
      view.image?.destroy();
      view.image = this.world(this.add.image(view.cx, view.cy, key).setAngle(angle));
      view.textureKey = key;
      this.bindHover(view, view.image);
    }
    if (view.image.angle !== angle) this.turn(view.image, angle);
    view.image
      .setDisplaySize(width * item.scale, height * item.scale)
      .setFlipX(item.flip)
      // A shot that already landed stays hidden until the server removes it.
      .setAlpha(item.group === 'projectile' ? view.image.alpha : !alive ? (item.group === 'resource' ? 0.1 : 0.28) : item.remembered ? 0.4 : item.constructing ? 0.5 : 1)
      .setDepth(item.group === 'projectile' ? 15 : item.kind === 'BRIDGE' || item.kind === 'MINE' || item.kind === 'TORCH' ? 3 : item.teamId ? 5 : 2);
    if (item.group === 'projectile') return;

    view.labelDy = -height / 2 + Math.min(height * 0.2, cellSize * 0.2);
    if (item.maxHp === null) {
      this.drawResourceAmount(view);
      if (compact) this.setLabel(view, item.id, `${entityName(item.kind)} · ${item.amount ?? '?'}`, width, true);
      else this.removeLabel(view);
      this.place(view);
      return;
    }

    const ratio = hpRatio(item.hp, item.maxHp);
    // A rock shows no health: it reads as part of the cave.
    const rock = item.kind === 'ROCK';
    view.bar = this.redraw(view.bar, alive && !rock, (bar) => this.drawHealthBar(bar, width, height, cellSize, ratio));
    view.light = this.redraw(view.light, light !== null, (graphics) => this.drawStatusLight(graphics, width, height, cellSize, light!));
    const building = item.constructing ? ' · đang xây' : '';
    const health = rock ? '' : ` · ${Math.max(0, item.hp)}/${item.maxHp} HP`;
    this.setLabel(view, item.id, `${entityName(item.kind)} · ${item.id}${health}${building}`, width, true);
    this.place(view);
  }

  /** Clears and redraws a decoration, creating it on first use and removing it when it should not show. */
  private redraw(
    graphics: Phaser.GameObjects.Graphics | null,
    show: boolean,
    draw: (graphics: Phaser.GameObjects.Graphics) => void,
  ): Phaser.GameObjects.Graphics | null {
    if (!show) {
      graphics?.destroy();
      return null;
    }
    const target = graphics ?? this.world(this.add.graphics());
    target.clear();
    draw(target);
    return target;
  }

  /** Moves every part of an entity to its current on-screen center. */
  private place(view: EntityView): void {
    const { cx, cy } = view;
    view.image?.setPosition(cx, cy);
    view.bar?.setPosition(cx, cy);
    view.light?.setPosition(cx, cy);
    view.label?.setPosition(cx, cy + view.labelDy);
    view.amount?.setPosition(cx + view.amountDx, cy + view.amountDy);
    if (this.selection && view.item.id === this.selectedId) this.selection.setPosition(cx, cy);
  }

  private snap(view: EntityView, target: { x: number; y: number }): void {
    view.tween?.stop();
    view.tween = null;
    view.cx = target.x;
    view.cy = target.y;
    this.place(view);
  }

  /** Turns a model to a new heading along the shorter way round. */
  private turn(image: Phaser.GameObjects.Image, angle: number): void {
    this.turning.get(image)?.stop();
    const delta = Phaser.Math.Angle.ShortestBetween(image.angle, angle);
    this.turning.set(image, this.tweens.add({ targets: image, angle: image.angle + delta, duration: TURN_MS, ease: 'Sine.easeOut' }));
  }

  /**
   * Glides from where the entity is drawn now to its new cell over one simulation tick at the match speed,
   * so a unit walking several cells moves smoothly instead of jumping from cell to cell.
   */
  private slide(view: EntityView, target: { x: number; y: number }, ease: string): void {
    view.tween?.stop();
    view.tween = this.tweens.add({
      targets: view,
      cx: target.x,
      cy: target.y,
      duration: (this.overlay.speed ? 1000 / this.overlay.speed : MOVE_MS)
        * (view.item.group === 'unit' ? this.overlay.moveTicks?.[view.item.unitType ?? ''] ?? 1 : 1),
      ease,
      onUpdate: () => this.place(view),
      onComplete: () => {
        view.tween = null;
        this.place(view);
      },
    });
  }

  /** New shots fly out of their shooter; new units and buildings pop in. Resources simply appear. */
  private animateArrival(view: EntityView, state: MatchState, target: { x: number; y: number }): void {
    if (view.item.group === 'projectile') {
      const shot = this.shots.get(view.item.id);
      if (!shot) return;
      this.snap(view, this.centerOf({ ...shot.start, width: 1, height: 1 }));
      const cells = Math.hypot(shot.end.x - shot.start.x, shot.end.y - shot.start.y);
      view.tween = this.tweens.add({
        targets: view, cx: target.x, cy: target.y, duration: Math.min(ARROW_MAX_MS, ARROW_CELL_MS * Math.max(1, cells)),
        ease: 'Quad.easeIn',
        onUpdate: () => this.place(view),
        onComplete: () => {
          view.tween = null;
          this.place(view);
          view.image?.setAlpha(0);
        },
      });
      return;
    }
    const image = view.image;
    if (!image || view.item.group === 'resource') return;
    const scaleX = image.scaleX;
    const scaleY = image.scaleY;
    image.setScale(scaleX * 0.55, scaleY * 0.55).setAlpha(0);
    this.tweens.add({
      targets: image, scaleX, scaleY, alpha: view.item.hp > 0 ? 1 : 0.28, duration: 220, ease: 'Back.easeOut',
    });
  }

  /** Red flash on the model and the HP lost floating up from it. */
  private flashHit(view: EntityView, lostHp: number): void {
    const image = view.image;
    if (!image) return;
    this.tweens.addCounter({
      from: 0,
      to: 4,
      duration: HIT_FLASH_MS,
      onUpdate: (tween) => {
        if (!image.active) return;
        if (Math.floor(tween.getValue() ?? 0) % 2 === 0) image.setTintFill(HIT_COLOR);
        else image.clearTint();
      },
      onComplete: () => {
        if (image.active) image.clearTint();
      },
    });
    if (lostHp <= 0) return;
    const cellSize = this.layout!.cellSize;
    const text = this.world(this.add.text(view.cx, view.cy - cellSize * 0.25, `-${lostHp}`, {
      color: '#fecaca',
      fontFamily: FONT_FAMILY,
      fontSize: this.fontPx(Math.max(11, Math.min(18, this.cellOnScreen * 0.4))),
      fontStyle: '800',
      stroke: PALETTE.outline,
      strokeThickness: this.screenLength(3),
      resolution: this.textResolution,
    }).setOrigin(0.5).setDepth(45));
    this.effects.add(text);
    this.tweens.add({
      targets: text,
      y: text.y - cellSize * 0.6,
      alpha: 0,
      duration: 650,
      ease: 'Cubic.easeOut',
      onComplete: () => this.dropEffect(text),
    });
  }

  /**
   * Pieces in the team color burst out of a destroyed entity. A unit or building then leaves the board;
   * a fallen headquarters stays behind as a faded ruin.
   */
  private breakApart(view: EntityView, teams: Map<string, Team>, remove: boolean): void {
    const cellSize = this.layout!.cellSize;
    const color = hexNumber(view.item.teamId ? this.teamColor(teams.get(view.item.teamId)) : PALETTE.subtle);
    const size = cellSize * view.item.width * 0.16;
    for (let index = 0; index < BREAK_PIECES; index += 1) {
      const angle = (index / BREAK_PIECES) * Math.PI * 2 + 0.4;
      const distance = cellSize * view.item.width * (0.45 + (index % 3) * 0.12);
      const piece = this.world(this.add.rectangle(view.cx, view.cy, size, size * 0.7, index % 2 ? color : 0x1f2937)
        .setStrokeStyle(this.screenLength(1), hexNumber(PALETTE.outline)).setDepth(25).setAngle(index * 37));
      this.effects.add(piece);
      this.tweens.add({
        targets: piece,
        x: view.cx + Math.cos(angle) * distance,
        y: view.cy + Math.sin(angle) * distance,
        angle: piece.angle + 160,
        alpha: 0,
        scale: 0.4,
        duration: BREAK_MS,
        ease: 'Cubic.easeOut',
        onComplete: () => this.dropEffect(piece),
      });
    }
    if (remove) this.fadeOut(view, 0.5, BREAK_MS * 0.7);
  }

  /**
   * A mine blowing up on a cell: a white flash, a fireball over the 3x3 cells it hits, a shock ring, sparks and
   * smoke, a short shake of the view and the word "Địa lôi!" rising from it.
   */
  /** Flashes the block of cells a bolt of a siege engine has just hurt. */
  splashAt(blocks: Array<Array<{ x: number; y: number }>>): void {
    const layout = this.layout;
    if (!layout || !this.isActive()) return;
    const { originX, originY, cellSize } = layout;
    for (const block of blocks) {
      const left = Math.min(...block.map((cell) => cell.x));
      const top = Math.min(...block.map((cell) => cell.y));
      const flash = this.world(this.add.rectangle(
        originX + (left + 1) * cellSize, originY + (top + 1) * cellSize, cellSize * 2, cellSize * 2, 0xf97316, 0.55,
      ).setStrokeStyle(this.screenLength(2), 0xfde68a).setDepth(26).setScale(0.4));
      this.effects.add(flash);
      this.tweens.add({ targets: flash, scale: 1, alpha: 0, duration: 450, ease: 'Cubic.easeOut', onComplete: () => this.dropEffect(flash) });
    }
  }

  explodeAt(cells: Array<{ x: number; y: number }>): void {
    const layout = this.layout;
    if (!layout || !this.isActive()) return;
    const { originX, originY, cellSize } = layout;
    for (const cell of cells) {
      const cx = originX + (cell.x + 0.5) * cellSize;
      const cy = originY + (cell.y + 0.5) * cellSize;
      const effect = <T extends Phaser.GameObjects.GameObject>(object: T): T => {
        this.effects.add(object);
        return this.world(object);
      };
      const flash = effect(this.add.circle(cx, cy, cellSize * 1.2, 0xfffbeb, 0.95).setDepth(27).setScale(0.2));
      this.tweens.add({ targets: flash, scale: 1.3, alpha: 0, duration: 220, ease: 'Quad.easeOut', onComplete: () => this.dropEffect(flash) });
      const fire = effect(this.add.rectangle(cx, cy, cellSize * 3, cellSize * 3, hexNumber(BOARD.explosion), 0.7)
        .setStrokeStyle(this.screenLength(2), hexNumber(PALETTE.accent)).setDepth(26).setScale(0.3));
      this.tweens.add({ targets: fire, scale: 1, alpha: 0, duration: 900, ease: 'Cubic.easeOut', onComplete: () => this.dropEffect(fire) });
      const core = effect(this.add.circle(cx, cy, cellSize * 1.1, 0xf97316, 0.85).setDepth(26.5).setScale(0.3));
      this.tweens.add({ targets: core, scale: 1.2, alpha: 0, duration: 650, ease: 'Cubic.easeOut', onComplete: () => this.dropEffect(core) });
      const ring = effect(this.add.circle(cx, cy, cellSize * 2.2).setStrokeStyle(this.screenLength(3), 0xfde68a, 0.9)
        .setDepth(27).setScale(0.2));
      this.tweens.add({ targets: ring, scale: 1, alpha: 0, duration: 700, ease: 'Quad.easeOut', onComplete: () => this.dropEffect(ring) });
      for (let index = 0; index < 14; index += 1) {
        const angle = (index / 14) * Math.PI * 2 + Math.random() * 0.4;
        const distance = cellSize * (1.4 + Math.random() * 1.2);
        const spark = effect(this.add.rectangle(cx, cy, cellSize * 0.14, cellSize * 0.14, index % 2 ? 0xfbbf24 : 0xef4444)
          .setDepth(27.5).setAngle(Math.random() * 90));
        this.tweens.add({
          targets: spark,
          x: cx + Math.cos(angle) * distance,
          y: cy + Math.sin(angle) * distance,
          alpha: 0,
          angle: spark.angle + 180,
          duration: 500 + Math.random() * 300,
          ease: 'Cubic.easeOut',
          onComplete: () => this.dropEffect(spark),
        });
      }
      for (let index = 0; index < 5; index += 1) {
        const smoke = effect(this.add.circle(cx + (Math.random() - 0.5) * cellSize * 2, cy + (Math.random() - 0.5) * cellSize * 2,
          cellSize * (0.4 + Math.random() * 0.3), 0x475569, 0.55).setDepth(25.5).setScale(0.5));
        this.tweens.add({
          targets: smoke,
          y: smoke.y - cellSize * (0.8 + Math.random()),
          scale: 1.6,
          alpha: 0,
          delay: 150 + index * 60,
          duration: 1100,
          ease: 'Sine.easeOut',
          onComplete: () => this.dropEffect(smoke),
        });
      }
      const word = effect(this.add.text(cx, cy - cellSize, 'Địa lôi!', {
        fontFamily: FONT_FAMILY,
        fontSize: `${Math.max(12, Math.round(cellSize * 0.9))}px`,
        fontStyle: '800',
        color: '#fde68a',
        stroke: '#7c2d12',
        strokeThickness: Math.max(3, Math.round(cellSize * 0.15)),
      }).setOrigin(0.5).setDepth(28));
      this.tweens.add({ targets: word, y: cy - cellSize * 2.4, alpha: 0, delay: 350, duration: 1100, ease: 'Quad.easeOut', onComplete: () => this.dropEffect(word) });
    }
    if (cells.length) this.cameras.main.shake(280, 0.006);
  }

  /** Takes an entity off the board with a short fade; its labels and bars go at once. */
  private fadeOut(view: EntityView, scaleBy: number, duration: number): void {
    view.tween?.stop();
    const image = view.image;
    view.image = null;
    this.destroyView(view);
    if (!image) return;
    image.disableInteractive();
    this.effects.add(image);
    this.tweens.add({
      targets: image,
      alpha: 0,
      scaleX: image.scaleX * scaleBy,
      scaleY: image.scaleY * scaleBy,
      duration,
      ease: 'Quad.easeIn',
      onComplete: () => this.dropEffect(image),
    });
  }

  private dropEffect(object: Phaser.GameObjects.GameObject): void {
    this.effects.delete(object);
    object.destroy();
  }

  private destroyView(view: EntityView): void {
    view.tween?.stop();
    view.tween = null;
    for (const part of [view.image, view.label, view.amount, view.bar, view.light]) part?.destroy();
    view.image = null;
    view.label = null;
    view.amount = null;
    view.bar = null;
    view.light = null;
  }

  /** Drops every running animation and effect and shows the latest state as it is. */
  private skipToLatest(): void {
    if (!this.isActive()) return;
    this.tweens.killAll();
    for (const object of this.effects) object.destroy();
    this.effects.clear();
    this.startFlicker();
    for (const view of this.views.values()) {
      view.tween = null;
      view.image?.clearTint();
      view.signature = '';
      this.snap(view, this.centerOf(view.item));
    }
    this.rerender();
  }

  /** The number a mine still holds, the only thing shown on it; none once it is spent. */
  private drawResourceAmount(view: EntityView): void {
    if (view.item.amount === 0) {
      view.amount?.destroy();
      view.amount = null;
      return;
    }
    const cellSize = this.layout!.cellSize;
    view.amountDx = cellSize / 2 - this.screenLength(2);
    view.amountDy = cellSize / 2 - this.screenLength(1);
    const style = {
      color: view.item.kind === 'MEAT' ? '#fecaca' : view.item.kind === 'SULFUR' ? '#fde68a' : '#d9f99d',
      fontFamily: FONT_FAMILY,
      fontSize: this.fontPx(Math.max(7, Math.min(14, this.cellOnScreen * 0.36))),
      fontStyle: '800',
      stroke: PALETTE.outline,
      strokeThickness: this.screenLength(this.cellOnScreen < 28 ? 2 : 3),
      resolution: this.textResolution,
    };
    if (!view.amount) view.amount = this.world(this.add.text(0, 0, '', style).setOrigin(1, 1).setDepth(3));
    else view.amount.setStyle(style).setResolution(this.textResolution);
    view.amount.setText(`${view.item.amount ?? '?'}`);
  }

  /** Size proportional to the cell, kept between two on-screen sizes so it stays readable at every zoom. */
  private cellPart(cellSize: number, share: number, minScreen: number, maxScreen: number): number {
    return Math.max(this.screenLength(minScreen), Math.min(cellSize * share, this.screenLength(maxScreen)));
  }

  /** Drawn around the entity's center, so moving the graphics moves the bar. */
  private drawHealthBar(bar: Phaser.GameObjects.Graphics, width: number, height: number, cellSize: number, ratio: number): void {
    const barWidth = width * 0.78;
    const barHeight = this.cellPart(cellSize, 0.1, 3, 7);
    const border = this.screenLength(1);
    const x = -barWidth / 2;
    const y = height / 2 - barHeight - Math.max(border, cellSize * 0.04);
    bar.setDepth(18);
    bar.fillStyle(hexNumber(PALETTE.outline), 0.9);
    bar.fillRoundedRect(x - border, y - border, barWidth + border * 2, barHeight + border * 2, barHeight / 2 + border);
    bar.fillStyle(hexNumber(hpColor(ratio)), 1);
    if (ratio > 0) bar.fillRoundedRect(x, y, Math.max(barHeight, barWidth * ratio), barHeight, barHeight / 2);
  }

  /** The bot's "eye": dark when idle, green while commands are queued, orange right after a rejection. */
  private drawStatusLight(graphics: Phaser.GameObjects.Graphics, width: number, height: number, cellSize: number, light: BotLight): void {
    const radius = this.cellPart(cellSize, 0.1, 2.5, 6);
    const inset = Math.max(this.screenLength(1), cellSize * 0.04);
    const x = width / 2 - radius - inset;
    const y = -height / 2 + radius + inset;
    const { fill, glow } = LIGHT_COLORS[light];
    graphics.setDepth(19);
    if (glow) {
      graphics.fillStyle(hexNumber(fill), 0.35);
      graphics.fillCircle(x, y, radius * 1.9);
    }
    graphics.fillStyle(hexNumber(fill), 1);
    graphics.fillCircle(x, y, radius);
    graphics.lineStyle(radius * 0.35, hexNumber(light === 'idle' ? PALETTE.muted : PALETTE.outline), 1);
    graphics.strokeCircle(x, y, radius);
  }

  /** Draws the ground for a new map, zoom or terrain: the cells in view are baked, the torches lit. */
  private drawGround(state: MatchState, cellOnScreen: number): void {
    const at = groundAt(state.terrain ?? [], state.mapWidth, state.mapHeight, this.overlay.hiddenCells ?? []);
    this.groundSource = { state, cellOnScreen, at };
    this.bakeGround();
    this.drawLights(state, at);
  }

  /** Cells on screen, widened by `margin` screens on every side and kept on the board. */
  private visibleCells(margin: number): CellWindow {
    const layout = this.layout!;
    const camera = this.cameras.main;
    const width = this.scale.width;
    const height = this.scale.height;
    const spanX = width / this.zoom;
    const spanY = height / this.zoom;
    const cellX = (screen: number, extra: number) =>
      (worldAt(screen, width, this.zoom, camera.scrollX) + extra - layout.originX) / layout.cellSize;
    const cellY = (screen: number, extra: number) =>
      (worldAt(screen, height, this.zoom, camera.scrollY) + extra - layout.originY) / layout.cellSize;
    return {
      x0: Math.max(0, Math.floor(cellX(0, -spanX * margin))),
      y0: Math.max(0, Math.floor(cellY(0, -spanY * margin))),
      x1: Math.min(layout.columns, Math.ceil(cellX(width, spanX * margin))),
      y1: Math.min(layout.rows, Math.ceil(cellY(height, spanY * margin))),
    };
  }

  /** After a drag or zoom: bakes the ground again once cells outside the baked window come into view. */
  private ensureGround(): void {
    const baked = this.groundWindow;
    if (!this.groundSource || !this.layout) return;
    const visible = this.visibleCells(0);
    if (baked && visible.x0 >= baked.x0 && visible.y0 >= baked.y0
      && visible.x1 <= baked.x1 && visible.y1 <= baked.y1) return;
    this.bakeGround();
  }

  /**
   * While the zoom changes, the baked ground just scales with the camera, so a wheel turn or a camera glide
   * stays smooth; once the zoom rests, it is baked again sharp and with the detail of the new cell size.
   */
  private groundAfterZoom(cellOnScreen: number): void {
    if (!this.groundSource) return;
    this.groundSource = { ...this.groundSource, cellOnScreen };
    this.ensureGround();
    this.groundRebake?.remove();
    this.groundRebake = this.time.delayedCall(GROUND_REBAKE_MS, () => {
      this.groundRebake = null;
      if (this.groundWindow?.zoom !== this.zoom) this.bakeGround();
    });
  }

  /**
   * Paints the cells in view plus half a screen around them into one texture at the current zoom, so the ground
   * stays sharp when zoomed in and costs one image per frame however large the map is.
   */
  private bakeGround(): void {
    const source = this.groundSource;
    const layout = this.layout;
    if (!source || !layout) return;
    const window = this.visibleCells(0.5);
    const painter = this.make.graphics({}, false);
    this.paintGround(painter, source.state, source.cellOnScreen, source.at, window);
    const left = layout.originX + window.x0 * layout.cellSize;
    const top = layout.originY + window.y0 * layout.cellSize;
    const worldWidth = Math.max(1, (window.x1 - window.x0) * layout.cellSize);
    const worldHeight = Math.max(1, (window.y1 - window.y0) * layout.cellSize);
    const resolution = Math.min(this.zoom, MAX_GROUND_TEXTURE / (Math.max(worldWidth, worldHeight) + 4));
    // A little room around the window takes the rock fill that reaches past the edge cells.
    const pad = 2;
    const texture = this.add.renderTexture(left - pad / resolution, top - pad / resolution,
      Math.ceil(worldWidth * resolution) + pad * 2, Math.ceil(worldHeight * resolution) + pad * 2)
      .setOrigin(0, 0).setScale(1 / resolution).setDepth(0);
    painter.setScale(resolution);
    texture.draw(painter, pad - left * resolution, pad - top * resolution);
    painter.destroy();
    this.ground?.destroy();
    this.ground = this.world(texture);
    this.groundWindow = { ...window, zoom: this.zoom };
  }

  /**
   * Cave floor of the cells in `window`: stone ground with uneven shade and pebbles, rivers darker in the middle,
   * blocked cells as rock in the page color with a lit rim and a wall face, and a thin stone wall around the
   * playable area. Grid lines keep their screen width.
   */
  private paintGround(
    ground: Phaser.GameObjects.Graphics, state: MatchState, cellOnScreen: number,
    at: (x: number, y: number) => string, window: CellWindow,
  ): void {
    const { originX, originY, cellSize } = this.layout!;
    const columns = state.mapWidth;
    const rows = state.mapHeight;
    const floor = (x: number, y: number) => at(x, y) !== '#' && at(x, y) !== HIDDEN_CELL;
    const left = (x: number) => originX + x * cellSize;
    const top = (y: number) => originY + y * cellSize;
    const { x0, y0, x1, y1 } = window;

    for (let y = y0; y < y1; y += 1) {
      for (let x = x0; x < x1; x += 1) {
        const cell = at(x, y);
        if (!floor(x, y)) continue;
        const shade = noise(x, y, 1);
        if (cell === '~') {
          this.drawRiverCell(ground, x, y, at, left(x), top(y), cellSize, shade);
          continue;
        }
        ground.fillStyle(mixColor(BOARD.groundDark, BOARD.groundLight, shade), 1);
        ground.fillRect(left(x), top(y), cellSize, cellSize);
        if (cellOnScreen >= 14) {
          const pebbles = Math.floor(noise(x, y, 3) * 3);
          for (let index = 0; index < pebbles; index += 1) {
            const px = left(x) + cellSize * (0.15 + noise(x, y, 10 + index) * 0.7);
            const py = top(y) + cellSize * (0.15 + noise(x, y, 20 + index) * 0.7);
            ground.fillStyle(hexNumber(BOARD.pebble), 0.55);
            ground.fillEllipse(px, py, cellSize * 0.12, cellSize * 0.08, PEBBLE_SIDES);
          }
          if (noise(x, y, 4) > 0.8) {
            ground.lineStyle(Math.max(this.screenLength(1), cellSize * 0.03), hexNumber(BOARD.crack), 0.6);
            const cx = left(x) + cellSize * 0.3;
            const cy = top(y) + cellSize * 0.4;
            ground.lineBetween(cx, cy, cx + cellSize * 0.2, cy + cellSize * 0.15);
            ground.lineBetween(cx + cellSize * 0.2, cy + cellSize * 0.15, cx + cellSize * 0.35, cy + cellSize * 0.1);
          }
        }
        // Rock above casts a shadow on the floor, which gives the walls their height.
        if (at(x, y - 1) === '#') {
          ground.fillStyle(0x000000, 0.35);
          ground.fillRect(left(x), top(y), cellSize, cellSize * 0.28);
        }
      }
    }

    if (cellOnScreen >= 10) {
      ground.lineStyle(this.screenLength(1), hexNumber(BOARD.gridMinor), 0.35);
      for (let x = Math.max(1, x0); x <= Math.min(columns - 1, x1); x += 1) {
        if (x % 5 !== 0) ground.lineBetween(left(x), top(y0), left(x), top(y1));
      }
      for (let y = Math.max(1, y0); y <= Math.min(rows - 1, y1); y += 1) {
        if (y % 5 !== 0) ground.lineBetween(left(x0), top(y), left(x1), top(y));
      }
    }
    ground.lineStyle(this.screenLength(1.5), hexNumber(BOARD.gridMajor), 0.5);
    for (let x = Math.max(5, Math.ceil(x0 / 5) * 5); x <= Math.min(columns - 1, x1); x += 5) {
      ground.lineBetween(left(x), top(y0), left(x), top(y1));
    }
    for (let y = Math.max(5, Math.ceil(y0 / 5) * 5); y <= Math.min(rows - 1, y1); y += 5) {
      ground.lineBetween(left(x0), top(y), left(x1), top(y));
    }

    // Blocked cells keep the page color as rock: speckled top, lit rim, and a wall face toward open floor below.
    // Hidden cells take the page color alone, so the closed part of the tutorial has no edge.
    const overlap = this.screenLength(1);
    for (let y = y0; y < y1; y += 1) {
      for (let x = x0; x < x1; x += 1) {
        if (floor(x, y)) continue;
        ground.fillStyle(hexNumber(PALETTE.surface), 1);
        ground.fillRect(left(x) - overlap, top(y) - overlap, cellSize + overlap * 2, cellSize + overlap * 2);
        if (at(x, y) === HIDDEN_CELL) continue;
        if (cellOnScreen >= 14 && noise(x, y, 5) > 0.5) {
          ground.fillStyle(hexNumber(BOARD.rockSpeck), 0.5);
          ground.fillEllipse(left(x) + cellSize * (0.2 + noise(x, y, 6) * 0.6), top(y) + cellSize * (0.2 + noise(x, y, 7) * 0.5), cellSize * 0.22, cellSize * 0.12, PEBBLE_SIDES);
        }
        if (y + 1 < rows && floor(x, y + 1)) {
          const faceTop = top(y) + cellSize * 0.62;
          ground.fillStyle(hexNumber(BOARD.wallFace), 1);
          ground.fillRect(left(x), faceTop, cellSize, top(y + 1) - faceTop);
          ground.lineStyle(Math.max(this.screenLength(1), cellSize * 0.03), hexNumber(BOARD.wallLine), 0.9);
          ground.lineBetween(left(x), faceTop + cellSize * 0.19, left(x) + cellSize, faceTop + cellSize * 0.19);
          const joint = cellSize * (0.3 + noise(x, y, 8) * 0.4);
          ground.lineBetween(left(x) + joint, faceTop, left(x) + joint, faceTop + cellSize * 0.19);
          ground.lineStyle(Math.max(this.screenLength(1.5), cellSize * 0.05), hexNumber(BOARD.rim), 0.9);
          ground.lineBetween(left(x), faceTop, left(x) + cellSize, faceTop);
        }
      }
    }

    // A thin stone wall runs along every edge between playable cells and rock or the map border.
    const wall = Math.max(this.screenLength(3), cellSize * 0.1);
    const edges: Array<[number, number, number, number]> = [];
    for (let y = y0; y < y1; y += 1) {
      for (let x = x0; x < x1; x += 1) {
        if (!floor(x, y)) continue;
        if (at(x, y - 1) === '#') edges.push([left(x), top(y), left(x) + cellSize, top(y)]);
        if (at(x, y + 1) === '#') edges.push([left(x), top(y + 1), left(x) + cellSize, top(y + 1)]);
        if (at(x - 1, y) === '#') edges.push([left(x), top(y), left(x), top(y + 1)]);
        if (at(x + 1, y) === '#') edges.push([left(x + 1), top(y), left(x + 1), top(y + 1)]);
      }
    }
    ground.lineStyle(wall, hexNumber(BOARD.wallFace), 1);
    for (const [ax, ay, bx, by] of edges) ground.lineBetween(ax, ay, bx, by);
    ground.lineStyle(Math.max(this.screenLength(1), wall * 0.3), hexNumber(BOARD.rim), 0.8);
    for (const [ax, ay, bx, by] of edges) ground.lineBetween(ax, ay, bx, by);
    for (const [cornerX, cornerY] of edges) {
      ground.fillStyle(hexNumber(BOARD.wallFace), 1);
      ground.fillRect(cornerX - wall / 2, cornerY - wall / 2, wall, wall);
    }
  }

  /**
   * Water sunk below the floor: an earth bank drops into it from the ground above, the banks at the sides
   * cast shade on it, and the far bank shows only a lit lip, so the river reads as lower than the ground.
   */
  private drawRiverCell(
    ground: Phaser.GameObjects.Graphics, x: number, y: number, at: (x: number, y: number) => string,
    left: number, top: number, cellSize: number, shade: number,
  ): void {
    // A hidden cell may be more river, so no bank is drawn toward it.
    const dry = (cx: number, cy: number) => at(cx, cy) !== '~' && at(cx, cy) !== HIDDEN_CELL;
    ground.fillStyle(mixColor(BOARD.waterDeep, BOARD.water, 0.25 + shade * 0.35), 1);
    ground.fillRect(left, top, cellSize, cellSize);
    ground.lineStyle(Math.max(this.screenLength(1), cellSize * 0.035), hexNumber(BOARD.waterLight), 0.25 + shade * 0.3);
    const dy = 0.4 + noise(x, y, 2) * 0.4;
    ground.lineBetween(left + cellSize * 0.15, top + cellSize * dy, left + cellSize * 0.45, top + cellSize * dy);
    ground.lineBetween(left + cellSize * 0.55, top + cellSize * Math.min(0.9, dy + 0.25), left + cellSize * 0.82, top + cellSize * Math.min(0.9, dy + 0.25));
    const face = cellSize * 0.32;
    const side = cellSize * 0.12;
    if (dry(x - 1, y)) {
      ground.fillStyle(0x000000, 0.45);
      ground.fillRect(left, top, side * 1.6, cellSize);
      ground.fillStyle(hexNumber(BOARD.bankFace), 1);
      ground.fillRect(left, top, side, cellSize);
    }
    if (dry(x + 1, y)) {
      ground.fillStyle(0x000000, 0.3);
      ground.fillRect(left + cellSize - side * 1.4, top, side * 1.4, cellSize);
      ground.fillStyle(hexNumber(BOARD.bankFace), 1);
      ground.fillRect(left + cellSize - side * 0.8, top, side * 0.8, cellSize);
    }
    if (dry(x, y - 1)) {
      ground.fillStyle(0x000000, 0.5);
      ground.fillRect(left, top + face, cellSize, cellSize * 0.18);
      ground.fillStyle(hexNumber(BOARD.bankFace), 1);
      ground.fillRect(left, top, cellSize, face);
      ground.lineStyle(Math.max(this.screenLength(1), cellSize * 0.03), hexNumber(BOARD.bankLine), 0.9);
      ground.lineBetween(left, top + face * 0.5, left + cellSize, top + face * 0.5);
      ground.lineStyle(Math.max(this.screenLength(1.5), cellSize * 0.05), hexNumber(BOARD.rim), 0.9);
      ground.lineBetween(left, top, left + cellSize, top);
    }
    if (dry(x, y + 1)) {
      ground.lineStyle(Math.max(this.screenLength(1.5), cellSize * 0.05), hexNumber(BOARD.rim), 0.75);
      ground.lineBetween(left, top + cellSize, left + cellSize, top + cellSize);
    }
    ground.lineStyle(Math.max(this.screenLength(1), cellSize * 0.04), hexNumber(BOARD.rim), 0.6);
    if (dry(x - 1, y)) ground.lineBetween(left, top, left, top + cellSize);
    if (dry(x + 1, y)) ground.lineBetween(left + cellSize, top, left + cellSize, top + cellSize);
  }

  /**
   * Dim lantern light: warm glows on torches along the walls and around each headquarters, added on top of the
   * dark floor and flickering slowly.
   */
  private drawLights(state: MatchState, at: (x: number, y: number) => string): void {
    const { originX, originY, cellSize } = this.layout!;
    this.glow?.destroy();
    const lights = this.world(this.add.graphics().setDepth(1).setBlendMode(Phaser.BlendModes.ADD));
    this.glow = lights;
    const spots: Array<{ x: number; y: number; torch: boolean }> = [];
    const spacing = Math.max(5, Math.round(Math.min(state.mapWidth, state.mapHeight) / 4));
    for (let y = 0; y < state.mapHeight; y += 1) {
      for (let x = 0; x < state.mapWidth; x += 1) {
        if (at(x, y) !== '.' || at(x, y - 1) !== '#') continue;
        if (spots.some((spot) => Math.abs(spot.x - x) + Math.abs(spot.y - y) < spacing)) continue;
        spots.push({ x, y, torch: true });
      }
    }
    state.headquarters.forEach((hq) => spots.push({ x: hq.position.x, y: hq.position.y, torch: false }));
    const warm = hexNumber(BOARD.light);
    for (const spot of spots) {
      const cx = originX + (spot.x + 0.5) * cellSize;
      const cy = originY + (spot.y + (spot.torch ? 0.1 : 0.5)) * cellSize;
      for (let ring = 8; ring >= 1; ring -= 1) {
        lights.fillStyle(warm, 0.03);
        lights.fillCircle(cx, cy, cellSize * ring * 0.45);
      }
      if (spot.torch) {
        lights.fillStyle(hexNumber(BOARD.flame), 0.9);
        lights.fillEllipse(cx, cy, cellSize * 0.14, cellSize * 0.22);
      }
    }
    this.startFlicker();
  }

  private startFlicker(): void {
    if (!this.glow) return;
    this.glow.setAlpha(1);
    this.tweens.add({ targets: this.glow, alpha: 0.82, duration: 1400, ease: 'Sine.easeInOut', yoyo: true, repeat: -1 });
  }

  /**
   * Column numbers above the board and row numbers to its left, so players can count cells for MOVE.
   * They live on the UI camera and follow the visible cells, staying on screen while the board is zoomed.
   */
  private drawCoordinates(_state: MatchState, cellOnScreen: number): void {
    this.uiObjects.forEach((object) => object.destroy());
    this.uiObjects = [];
    this.coordinateLabels = [];
    this.coordinateIndex.clear();
    this.coordinateStep = coordinateStep(cellOnScreen);
    this.coordinateStyle = {
      color: BOARD.coordinate,
      fontFamily: FONT_FAMILY,
      fontSize: `${Math.max(10, Math.min(13, cellOnScreen * 0.42)) * this.ui}px`,
      fontStyle: '700',
    };
    this.coordinateBands = this.add.graphics().setDepth(50);
    this.uiObjects.push(this.coordinateBands);
    this.cameras.main.ignore(this.uiObjects);
    this.positionCoordinates();
  }

  /** The label of a column or row, made the first time that column or row comes into view. */
  private coordinateLabel(axis: 'column' | 'row', index: number): CoordinateLabel {
    const existing = this.coordinateIndex.get(`${axis}:${index}`);
    if (existing) return existing;
    const text = this.add.text(0, 0, `${index}`, this.coordinateStyle)
      .setOrigin(axis === 'column' ? 0.5 : 1, axis === 'column' ? 1 : 0.5).setDepth(51);
    this.cameras.main.ignore(text);
    const label: CoordinateLabel = { axis, index, text };
    this.coordinateLabels.push(label);
    this.coordinateIndex.set(`${axis}:${index}`, label);
    this.uiObjects.push(text);
    return label;
  }

  /** Moves coordinate labels next to their cells after a zoom or drag; labels of off-screen cells hide. */
  private positionCoordinates(): void {
    const layout = this.layout;
    if (!layout) return;
    const camera = this.cameras.main;
    const width = this.scale.width;
    const height = this.scale.height;
    const toScreenX = (worldX: number) => screenAt(worldX, width, this.zoom, camera.scrollX);
    const toScreenY = (worldY: number) => screenAt(worldY, height, this.zoom, camera.scrollY);
    const boardLeft = toScreenX(layout.originX);
    const boardTop = toScreenY(layout.originY);
    const boardRight = toScreenX(layout.originX + layout.columns * layout.cellSize);
    const boardBottom = toScreenY(layout.originY + layout.rows * layout.cellSize);
    const band = 28 * this.ui;
    const columnY = Math.max(band - 6 * this.ui, boardTop - 14 * this.ui);
    const rowX = Math.max(band + 6 * this.ui, boardLeft - 14 * this.ui);

    const bands = this.coordinateBands;
    bands?.clear();
    if (bands && this.zoom > 1) {
      bands.fillStyle(hexNumber(PALETTE.surface), 0.88);
      bands.fillRect(0, 0, width, band);
      bands.fillRect(0, band, band + 12 * this.ui, height - band);
    }
    // Only the columns and rows in view get a label, so a large map does not make hundreds of texts at once.
    const step = this.coordinateStep;
    const visible = this.visibleCells(0);
    const shown = new Set<CoordinateLabel>();
    for (let x = Math.ceil(visible.x0 / step) * step; x < visible.x1; x += step) shown.add(this.coordinateLabel('column', x));
    for (let y = Math.ceil(visible.y0 / step) * step; y < visible.y1; y += step) shown.add(this.coordinateLabel('row', y));
    for (const label of this.coordinateLabels) {
      if (!shown.has(label)) {
        label.text.setVisible(false);
        continue;
      }
      const center = label.axis === 'column'
        ? toScreenX(layout.originX + (label.index + 0.5) * layout.cellSize)
        : toScreenY(layout.originY + (label.index + 0.5) * layout.cellSize);
      if (label.axis === 'column') {
        label.text.setPosition(center, columnY).setVisible(center >= Math.max(boardLeft, band) && center <= boardRight);
      } else {
        label.text.setPosition(rowX, center).setVisible(center >= Math.max(boardTop, band) && center <= boardBottom);
      }
    }
  }

  /** Tints the 3×3 area around each living headquarters in its team color. */
  private drawHeadquartersZones(state: MatchState, teams: Map<string, Team>): void {
    const { originX, originY, cellSize } = this.layout!;
    const zones = this.zones ?? this.world(this.add.graphics().setDepth(1));
    this.zones = zones;
    zones.clear();
    for (const headquarters of state.headquarters) {
      if (headquarters.hp <= 0) continue;
      const color = hexNumber(this.teamColor(teams.get(headquarters.teamId)));
      const minX = Math.max(0, headquarters.position.x - 1);
      const minY = Math.max(0, headquarters.position.y - 1);
      const maxX = Math.min(state.mapWidth, headquarters.position.x + 2);
      const maxY = Math.min(state.mapHeight, headquarters.position.y + 2);
      const x = originX + minX * cellSize;
      const y = originY + minY * cellSize;
      const width = (maxX - minX) * cellSize;
      const height = (maxY - minY) * cellSize;
      const radius = Math.min(10 * this.ui, cellSize * 0.3);
      zones.fillStyle(color, 0.12);
      zones.fillRoundedRect(x, y, width, height, radius);
      zones.lineStyle(this.screenLength(1.5), color, 0.55);
      zones.strokeRoundedRect(x, y, width, height, radius);
    }
  }

  /** The halo of every burning torch on the board, drawn like the one around each headquarters, flickering. */
  private drawTorchHalos(state: MatchState): void {
    const torches = state.buildings.filter((building) => building.type === 'TORCH' && building.hp > 0 && !building.constructing);
    if (!torches.length) {
      this.torchHalo?.destroy();
      this.torchHalo = null;
      return;
    }
    const { originX, originY, cellSize } = this.layout!;
    let halo = this.torchHalo;
    if (!halo) {
      halo = this.world(this.add.graphics().setDepth(1).setBlendMode(Phaser.BlendModes.ADD));
      this.torchHalo = halo;
      this.tweens.add({ targets: halo, alpha: 0.8, duration: 1100, ease: 'Sine.easeInOut', yoyo: true, repeat: -1 });
    }
    halo.clear();
    const warm = hexNumber(BOARD.light);
    for (const torch of torches) {
      const cx = originX + (torch.position.x + 0.5) * cellSize;
      const cy = originY + (torch.position.y + 0.5) * cellSize;
      for (let ring = 8; ring >= 1; ring -= 1) {
        halo.fillStyle(warm, 0.03);
        halo.fillCircle(cx, cy, cellSize * ring * 0.45);
      }
    }
  }

  /** Darkens every cell outside the viewed team's torchlight; terrain and resources stay visible beneath it. */
  private drawDarkness(state: MatchState): void {
    const fog = this.overlay.fog;
    if (!fog) {
      this.darkness?.destroy();
      this.darkness = null;
      return;
    }
    const { originX, originY, cellSize } = this.layout!;
    const darkness = this.darkness ?? this.world(this.add.graphics().setDepth(4));
    this.darkness = darkness;
    darkness.clear();
    darkness.fillStyle(0x000000, 0.62);
    const terrain = state.terrain ?? [];
    // One rectangle per run of dark cells in a row keeps large maps cheap to redraw.
    // Cave walls stay dark even in the light: only the open cells around them brighten.
    for (let y = 0; y < state.mapHeight; y += 1) {
      let start = -1;
      const row = terrain[y] ?? '';
      for (let x = 0; x <= state.mapWidth; x += 1) {
        const dark = x < state.mapWidth && (!fog.lit[y * fog.width + x] || row[x] === '#');
        if (dark && start < 0) start = x;
        if (!dark && start >= 0) {
          darkness.fillRect(originX + start * cellSize, originY + y * cellSize, (x - start) * cellSize, cellSize);
          start = -1;
        }
      }
    }
  }

  /**
   * A warm glow around each of the viewer's units and torches, as wide as its torchlight and brighter toward it.
   * It covers only open cells the light reaches and the faction sees, so it stops at walls and buildings and leaves
   * the walls themselves dark.
   */
  private drawTorchlight(state: MatchState): void {
    const vision = this.overlay.vision;
    const viewer = this.overlay.viewerTeamId;
    const fog = this.overlay.fog;
    if (!vision || !viewer || !fog) {
      this.torchlight?.destroy();
      this.torchlight = null;
      return;
    }
    const { originX, originY, cellSize } = this.layout!;
    const glow = this.torchlight ?? this.world(this.add.graphics().setDepth(4.5));
    this.torchlight = glow;
    glow.clear();
    const width = state.mapWidth;
    const blocked = blockers(state);
    const strength = new Float32Array(width * state.mapHeight);
    const reached = new Uint8Array(width * state.mapHeight);
    const terrain = state.terrain ?? [];
    const sources = [
      ...state.units
        .filter((unit) => unit.teamId === viewer && unit.hp > 0)
        .map((unit) => ({ ...unit.position, width: unit.width, height: unit.height, radius: vision.units[unit.type] ?? 0 })),
      ...state.buildings
        .filter((building) => building.type === 'TORCH' && building.teamId === viewer && building.hp > 0 && !building.constructing)
        .map((torch) => ({ ...torch.position, width: 1, height: 1, radius: vision.buildingTypes?.TORCH ?? vision.buildings })),
    ];
    for (const source of sources) {
      const radius = source.radius;
      if (radius <= 0) continue;
      reached.fill(0);
      lightFrom(reached, blocked, width, source.x, source.y, source.width, source.height, radius);
      const cx = source.x + source.width / 2;
      const cy = source.y + source.height / 2;
      const reach = radius + 0.5;
      for (let y = Math.max(0, source.y - radius); y < Math.min(state.mapHeight, source.y + source.height + radius); y += 1) {
        const row = terrain[y] ?? '';
        for (let x = Math.max(0, source.x - radius); x < Math.min(width, source.x + source.width + radius); x += 1) {
          const index = y * width + x;
          if (!reached[index] || !fog.lit[index] || row[x] === '#') continue;
          // Six rings of light, as before: a cell gets one share for each ring its center falls inside.
          const distance = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
          const rings = 6 - Math.max(0, Math.ceil((distance / reach) * 6) - 1);
          if (rings > 0) strength[index] += rings * 0.035;
        }
      }
    }
    for (let index = 0; index < strength.length; index += 1) {
      if (strength[index] <= 0) continue;
      glow.fillStyle(0xfbbf24, Math.min(0.35, strength[index]));
      glow.fillRect(originX + (index % width) * cellSize, originY + Math.floor(index / width) * cellSize, cellSize, cellSize);
    }
  }

  /** Yellow outline that follows the selected entity, also while it slides. */
  private drawSelection(): void {
    const view = this.selectedId ? this.views.get(this.selectedId) : undefined;
    const layout = this.layout;
    if (!view || !layout || view.item.hp <= 0) {
      this.selection?.setVisible(false);
      return;
    }
    const selection = this.selection ?? this.world(this.add.graphics().setDepth(30));
    this.selection = selection;
    const width = view.item.width * layout.cellSize;
    const height = view.item.height * layout.cellSize;
    selection.clear().setVisible(true).setPosition(view.cx, view.cy);
    selection.lineStyle(this.cellPart(layout.cellSize, 0.08, 2, 4), hexNumber(PALETTE.accent), 1);
    selection.strokeRoundedRect(-width / 2, -height / 2, width, height, Math.min(8 * this.ui, layout.cellSize * 0.2));
  }

  /** ID label over the entity, shown only on hover with its HP; models tell entities apart otherwise. */
  private setLabel(view: EntityView, id: string, detail: string, availableWidth: number, compact: boolean): void {
    const widthOnScreen = (availableWidth * this.zoom) / this.ui;
    const maxCharacters = Math.max(7, Math.floor(widthOnScreen / 6));
    view.compactId = id.length > maxCharacters ? `${id.slice(0, maxCharacters - 1)}…` : id;
    view.detail = detail;
    view.compact = compact;
    const style = {
      align: 'center',
      backgroundColor: '#020617cc',
      color: PALETTE.textStrong,
      fontFamily: FONT_FAMILY,
      fontSize: this.fontPx(Math.max(9, Math.min(13, widthOnScreen * 0.16))),
      fontStyle: '700',
      padding: { x: this.screenLength(4), y: this.screenLength(1) },
      resolution: this.textResolution,
    };
    if (!view.label) {
      view.label = this.world(this.add.text(0, 0, '', style).setOrigin(0.5).setInteractive());
      this.bindHover(view, view.label);
    } else {
      view.label.setStyle(style).setResolution(this.textResolution);
    }
    this.showLabel(view);
  }

  private removeLabel(view: EntityView): void {
    view.label?.destroy();
    view.label = null;
  }

  private showLabel(view: EntityView): void {
    const label = view.label;
    if (!label) return;
    label.setText(view.compact || view.hovered ? view.detail : view.compactId);
    label.setVisible(!view.compact || view.hovered).setDepth(view.hovered ? 40 : 20);
  }

  /** Hovering the model or its label shows the full ID and HP; the handlers read the view, so they stay valid. */
  private bindHover(view: EntityView, target: Phaser.GameObjects.Image | Phaser.GameObjects.Text): void {
    target.setInteractive();
    target.on('pointerover', () => {
      view.hovered = true;
      this.showLabel(view);
    });
    target.on('pointerout', () => {
      view.hovered = false;
      this.showLabel(view);
    });
  }

  private teamColor(team: Team | undefined): string {
    return team?.color && /^#[0-9a-fA-F]{6}$/.test(team.color) ? team.color.toLowerCase() : PALETTE.subtle;
  }
}
