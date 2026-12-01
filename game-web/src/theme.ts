/**
 * Shared palette and font of the viewer. The CSS custom properties in `style.css` carry the same values;
 * `tests/theme.test.mjs` fails when the two drift apart.
 */
export const FONT_FAMILY = '"Be Vietnam Pro", "Segoe UI", system-ui, sans-serif';

/** Weights bundled in `assets/fonts`; Phaser text waits for them before drawing. */
export const FONT_WEIGHTS = [400, 500, 700, 800] as const;

export const PALETTE = {
  background: '#060b16',
  surface: '#0b1221',
  border: '#334155',
  text: '#e2e8f0',
  textStrong: '#f8fafc',
  muted: '#94a3b8',
  subtle: '#64748b',
  accent: '#fbbf24',
  info: '#60a5fa',
  success: '#4ade80',
  warning: '#fb923c',
  danger: '#f87171',
  outline: '#0b1020',
} as const;

/** Battlefield colors used only by the Phaser board. */
export const BOARD = {
  groundLight: '#2a2520',
  groundDark: '#1b1815',
  pebble: '#3d362e',
  crack: '#110f0d',
  gridMinor: '#3a332b',
  gridMajor: '#5a4e40',
  coordinate: '#8a8073',
  water: '#1c4466',
  waterDeep: '#0b1f33',
  waterLight: '#3b6f99',
  bankFace: '#2b2016',
  bankLine: '#3d2e20',
  rockSpeck: '#1c2638',
  wallFace: '#3a3732',
  wallLine: '#24221f',
  rim: '#6b6459',
  light: '#ffb347',
  flame: '#ffd27a',
  explosion: '#f97316',
} as const;

/** Converts `#rrggbb` to the number Phaser expects. */
export function hexNumber(color: string): number {
  return Number.parseInt(color.slice(1), 16);
}
