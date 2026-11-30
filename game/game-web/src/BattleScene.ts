import Phaser from 'phaser';
import {
  BREAK_MS, diffEntities, headquartersFell, HIT_FLASH_MS, MOVE_MS, projectileOrigin, snapshotEntities,
  type EntityGroup, type EntitySnapshot,
} from './boardDiff';
import {
  BASE_CANVAS, botLight, clampScroll, clampZoom, coordinateStep, hpColor, hpRatio, maxZoom, REJECT_FLASH_MS,
  screenAt, scrollToKeep, worldAt, type BotLight,
} from './boardStatus';
import { modelDataUrl, modelKey, type ModelKind } from './models';
import { BOARD, FONT_FAMILY, FONT_WEIGHTS, hexNumber, PALETTE } from './theme';
import type { MatchState, QueuedCommand, Team } from './types';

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
  /** Takes commands, so it shows a status light for its own team. */
  commandable: boolean;
  /** Resource amount shown next to a resource node. */
  amount?: number;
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
  private coordinateBands: Phaser.GameObjects.Graphics | null = null;
  private drag: { x: number; y: number; scrollX: number; scrollY: number; moved: boolean } | null = null;

  /** Entities on the board by id, and the state they were last synced to. */
  private readonly views = new Map<string, EntityView>();
  private shown = new Map<string, EntitySnapshot>();
  /** Pieces of break effects and entities fading out; dropped at once when the tab comes back. */
  private readonly effects = new Set<Phaser.GameObjects.GameObject>();
  private ground: Phaser.GameObjects.Graphics | null = null;
  private zones: Phaser.GameObjects.Graphics | null = null;
  private selection: Phaser.GameObjects.Graphics | null = null;
  private waitingText: Phaser.GameObjects.Text | null = null;
  /** Layout and zoom the ground, coordinates and sizes were last drawn for. */
  private styleKey = '';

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
    this.applyZoom(1, 0, 0);
  }

  private isActive(): boolean {
    return Boolean(this.sys?.isActive());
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
    const key = `${state.mapWidth}x${state.mapHeight}|${this.scale.width}|${this.zoom}`;
    if (key !== this.styleKey) {
      this.styleKey = key;
      this.drawGround(state, cellOnScreen);
      this.drawCoordinates(state, cellOnScreen);
      this.views.forEach((view) => { view.signature = ''; });
    }
    this.drawHeadquartersZones(state, teams);

    const drawables = new Map(this.collectDrawables(state).map((item) => [item.id, item]));
    this.ensureTextures([...drawables.values()], teams);
    const next = snapshotEntities(state);
    const now = Date.now();
    for (const change of diffEntities(this.shown, next)) {
      if (change.type === 'remove') {
        const view = this.views.get(change.id);
        this.views.delete(change.id);
        if (!view) continue;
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
      view.item = item;
      this.refreshView(view, teams, compact, now);
      if (change.moved) {
        if (animate) this.slide(view, target, item.group === 'projectile' ? 'Linear' : 'Sine.easeInOut');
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
    this.cameras.main.ignore(this.uiObjects);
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
      id: item.id, group: 'resource', teamId: null, kind: item.type, hp: 1, maxHp: null, amount: item.amount,
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 0.92, flip: false, commandable: false,
    }));
    const buildings: Drawable[] = state.buildings.map((item) => ({
      id: item.id, group: 'building', teamId: item.teamId, kind: item.type, hp: item.hp, maxHp: item.maxHp,
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 1.02, flip: false,
      commandable: item.type === 'BARRACKS',
    }));
    const headquarters: Drawable[] = state.headquarters.map((item) => ({
      id: item.id, group: 'headquarters', teamId: item.teamId, kind: 'HQ', hp: item.hp, maxHp: item.maxHp,
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 1.18, flip: false, commandable: true,
    }));
    const units: Drawable[] = state.units.map((item) => ({
      id: item.id, group: 'unit', teamId: item.teamId, kind: this.unitKind(item.type), hp: item.hp, maxHp: item.maxHp,
      x: item.position.x, y: item.position.y, width: item.width, height: item.height, scale: 1.04,
      flip: item.facing === 'LEFT', commandable: true,
    }));
    const projectiles: Drawable[] = state.projectiles.map((item) => ({
      id: item.id, group: 'projectile', teamId: item.teamId, kind: 'PROJECTILE', hp: 1, maxHp: null,
      x: item.position.x, y: item.position.y, width: 1, height: 1, scale: 0.55, flip: false, commandable: false,
    }));
    return [...resources, ...buildings, ...headquarters, ...units, ...projectiles];
  }

  private unitKind(type: string): ModelKind {
    return type === 'MELEE' || type === 'RANGED' || type === 'SIEGE' ? type : 'WORKER';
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
    const signature = [key, item.hp, item.maxHp, item.amount, item.flip, item.width, item.height, light, compact,
      this.zoom, cellSize].join('|');
    if (signature === view.signature && view.image) return;
    view.signature = signature;

    if (!this.textures.exists(key)) return;
    if (!view.image || view.textureKey !== key) {
      view.image?.destroy();
      view.image = this.world(this.add.image(view.cx, view.cy, key));
      view.textureKey = key;
      this.bindHover(view, view.image);
    }
    view.image
      .setDisplaySize(width * item.scale, height * item.scale)
      .setFlipX(item.flip)
      .setAlpha(alive ? 1 : 0.28)
      .setDepth(item.group === 'projectile' ? 15 : item.teamId ? 5 : 2);
    if (item.group === 'projectile') return;

    view.labelDy = -height / 2 + Math.min(height * 0.2, cellSize * 0.2);
    if (item.maxHp === null) {
      const resource = item.kind === 'MEAT' ? 'Thịt' : 'Gỗ';
      this.drawResourceAmount(view, compact);
      if (compact) this.setLabel(view, item.id, `${item.id} · ${resource} ${item.amount ?? 0}`, width, true);
      else this.removeLabel(view);
      this.place(view);
      return;
    }

    const ratio = hpRatio(item.hp, item.maxHp);
    view.bar = this.redraw(view.bar, alive, (bar) => this.drawHealthBar(bar, width, height, cellSize, ratio));
    view.light = this.redraw(view.light, light !== null, (graphics) => this.drawStatusLight(graphics, width, height, cellSize, light!));
    this.setLabel(view, item.id, `${item.id} · ${Math.max(0, item.hp)}/${item.maxHp} HP`, width, compact);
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

  /** Slides from where the entity is drawn now to its new cell in one simulation tick. */
  private slide(view: EntityView, target: { x: number; y: number }, ease: string): void {
    view.tween?.stop();
    view.tween = this.tweens.add({
      targets: view,
      cx: target.x,
      cy: target.y,
      duration: MOVE_MS,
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
      const origin = projectileOrigin(state, view.item.id);
      if (!origin) return;
      this.snap(view, this.centerOf({ x: origin.x, y: origin.y, width: 1, height: 1 }));
      this.slide(view, target, 'Linear');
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
    for (const view of this.views.values()) {
      view.tween = null;
      view.image?.clearTint();
      view.signature = '';
      this.snap(view, this.centerOf(view.item));
    }
    this.rerender();
  }

  private drawResourceAmount(view: EntityView, compact: boolean): void {
    // Small cells keep the amount in the hover label so the number does not cover the resource.
    if (compact) {
      view.amount?.destroy();
      view.amount = null;
      return;
    }
    const cellSize = this.layout!.cellSize;
    view.amountDx = cellSize / 2 - this.screenLength(2);
    view.amountDy = cellSize / 2 - this.screenLength(1);
    const style = {
      color: view.item.kind === 'MEAT' ? '#fecaca' : '#d9f99d',
      fontFamily: FONT_FAMILY,
      fontSize: this.fontPx(Math.max(9, Math.min(14, this.cellOnScreen * 0.3))),
      fontStyle: '800',
      stroke: PALETTE.outline,
      strokeThickness: this.screenLength(3),
      resolution: this.textResolution,
    };
    if (!view.amount) view.amount = this.world(this.add.text(0, 0, '', style).setOrigin(1, 1).setDepth(12));
    else view.amount.setStyle(style).setResolution(this.textResolution);
    view.amount.setText(`${view.item.amount ?? 0}`);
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

  /** Checkered ground with faint cell lines and a stronger line every five cells; lines keep their screen width. */
  private drawGround(state: MatchState, cellOnScreen: number): void {
    const { originX, originY, cellSize } = this.layout!;
    const boardWidth = cellSize * state.mapWidth;
    const boardHeight = cellSize * state.mapHeight;
    const frame = 12 * this.ui;
    this.ground?.destroy();
    const ground = this.world(this.add.graphics().setDepth(0));
    this.ground = ground;
    ground.fillStyle(hexNumber(BOARD.frame), 1);
    ground.fillRoundedRect(originX - frame, originY - frame, boardWidth + frame * 2, boardHeight + frame * 2, 14 * this.ui);
    ground.fillStyle(hexNumber(BOARD.groundLight), 1);
    ground.fillRect(originX, originY, boardWidth, boardHeight);
    ground.fillStyle(hexNumber(BOARD.groundDark), 1);
    for (let y = 0; y < state.mapHeight; y += 1) {
      for (let x = (y % 2); x < state.mapWidth; x += 2) {
        ground.fillRect(originX + x * cellSize, originY + y * cellSize, cellSize, cellSize);
      }
    }
    if (cellOnScreen >= 10) {
      ground.lineStyle(this.screenLength(1), hexNumber(BOARD.gridMinor), 0.55);
      for (let x = 1; x < state.mapWidth; x += 1) {
        if (x % 5 !== 0) ground.lineBetween(originX + x * cellSize, originY, originX + x * cellSize, originY + boardHeight);
      }
      for (let y = 1; y < state.mapHeight; y += 1) {
        if (y % 5 !== 0) ground.lineBetween(originX, originY + y * cellSize, originX + boardWidth, originY + y * cellSize);
      }
    }
    ground.lineStyle(this.screenLength(1.5), hexNumber(BOARD.gridMajor), 0.8);
    for (let x = 5; x < state.mapWidth; x += 5) {
      ground.lineBetween(originX + x * cellSize, originY, originX + x * cellSize, originY + boardHeight);
    }
    for (let y = 5; y < state.mapHeight; y += 5) {
      ground.lineBetween(originX, originY + y * cellSize, originX + boardWidth, originY + y * cellSize);
    }
    ground.lineStyle(this.screenLength(2), hexNumber(BOARD.gridMajor), 1);
    ground.strokeRect(originX, originY, boardWidth, boardHeight);
  }

  /**
   * Column numbers above the board and row numbers to its left, so players can count cells for MOVE.
   * They live on the UI camera and follow the visible cells, staying on screen while the board is zoomed.
   */
  private drawCoordinates(state: MatchState, cellOnScreen: number): void {
    this.uiObjects.forEach((object) => object.destroy());
    this.uiObjects = [];
    this.coordinateLabels = [];
    const step = coordinateStep(cellOnScreen);
    const style = {
      color: BOARD.coordinate,
      fontFamily: FONT_FAMILY,
      fontSize: `${Math.max(10, Math.min(13, cellOnScreen * 0.42)) * this.ui}px`,
      fontStyle: '700',
    };
    this.coordinateBands = this.add.graphics().setDepth(50);
    this.uiObjects.push(this.coordinateBands);
    for (let x = 0; x < state.mapWidth; x += step) {
      const text = this.add.text(0, 0, `${x}`, style).setOrigin(0.5, 1).setDepth(51);
      this.coordinateLabels.push({ axis: 'column', index: x, text });
      this.uiObjects.push(text);
    }
    for (let y = 0; y < state.mapHeight; y += step) {
      const text = this.add.text(0, 0, `${y}`, style).setOrigin(1, 0.5).setDepth(51);
      this.coordinateLabels.push({ axis: 'row', index: y, text });
      this.uiObjects.push(text);
    }
    this.cameras.main.ignore(this.uiObjects);
    this.positionCoordinates();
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
      bands.fillStyle(hexNumber(BOARD.frame), 0.88);
      bands.fillRect(0, 0, width, band);
      bands.fillRect(0, band, band + 12 * this.ui, height - band);
    }
    for (const label of this.coordinateLabels) {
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

  /** ID label over the entity; hovering shows the full ID with its HP. Small cells show it only on hover. */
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
