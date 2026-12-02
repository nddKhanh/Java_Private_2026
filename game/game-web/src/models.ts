/**
 * Hand-drawn SVG models of every unit, building and resource. Team-colored parts take the team color, so one
 * function serves every team. The same SVG is used by the Phaser board and by the documentation images.
 * Pure module with no browser or Phaser dependency.
 */
export type ModelKind =
  | 'WORKER' | 'MELEE' | 'RANGED' | 'SIEGE' | 'BOSS'
  | 'HQ' | 'BARRACKS' | 'TOWER' | 'WALL' | 'BRIDGE' | 'MINE' | 'ROCK' | 'TORCH'
  | 'WOOD' | 'MEAT' | 'SULFUR' | 'PROJECTILE';

export const MODEL_KINDS: readonly ModelKind[] = [
  'WORKER', 'MELEE', 'RANGED', 'SIEGE', 'BOSS', 'HQ', 'BARRACKS', 'TOWER', 'WALL', 'BRIDGE', 'MINE', 'ROCK', 'TORCH',
  'WOOD', 'MEAT', 'SULFUR', 'PROJECTILE',
];

/** Models that do not belong to a team and ignore the color argument. */
const NEUTRAL: ReadonlySet<ModelKind> = new Set<ModelKind>(['WOOD', 'MEAT', 'SULFUR', 'BOSS', 'ROCK']);

/** Pixel size the SVG is rasterized at; the board scales it down to the cell. */
export const MODEL_PIXELS = 256;

const OUTLINE = '#0b1020';
const SKIN = '#f1c27d';
const WOOD = '#9a6434';
const WOOD_DARK = '#5c3a1a';
const STEEL = '#d5dde7';
const STEEL_DARK = '#7b8794';
const STONE = '#a3a9b3';
const STONE_DARK = '#6f7782';
const GOLD = '#fbbf24';
const NEUTRAL_COLOR = '#64748b';
/** Blocked cave rock and its specks, as BattleScene paints blocked cells. */
const ROCK_FILL = '#0b1221';
const ROCK_SPECK = '#1c2638';
/** Orange glow of a breakable rock. */
const EMBER = '#f97316';
const EMBER_CORE = '#ffb347';
const ROCK_CRACKS = 'M30 3 L34 18 L27 30 L33 42 L29 61 M34 18 L48 24 M27 30 L12 36';

/** Mixes `#rrggbb` toward white (amount > 0) or black (amount < 0); amount is in [-1, 1]. */
export function shade(color: string, amount: number): string {
  const value = /^#[0-9a-fA-F]{6}$/.test(color) ? Number.parseInt(color.slice(1), 16) : 0x64748b;
  const target = amount >= 0 ? 255 : 0;
  const weight = Math.min(1, Math.abs(amount));
  const channel = (shift: number) => {
    const current = (value >> shift) & 0xff;
    return Math.round(current + (target - current) * weight).toString(16).padStart(2, '0');
  };
  return `#${channel(16)}${channel(8)}${channel(0)}`;
}

/** Full SVG document of a model drawn in the given team color. */
export function modelSvg(kind: ModelKind, teamColor: string): string {
  const team = /^#[0-9a-fA-F]{6}$/.test(teamColor) ? teamColor : NEUTRAL_COLOR;
  const body = DRAWERS[kind](team, shade(team, -0.35), shade(team, 0.45));
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="${MODEL_PIXELS}" height="${MODEL_PIXELS}">`
    + `<g stroke="${OUTLINE}" stroke-width="2" stroke-linejoin="round" stroke-linecap="round">${body}</g></svg>`;
}

/** `data:` URL of the model, usable as an image source with no network access. */
export function modelDataUrl(kind: ModelKind, teamColor: string): string {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(modelSvg(kind, teamColor))}`;
}

/** Texture key shared by every entity of the same kind and color. */
export function modelKey(kind: ModelKind, teamColor: string): string {
  return NEUTRAL.has(kind) ? `model-${kind}` : `model-${kind}-${teamColor.toLowerCase()}`;
}

const shadow = (rx: number) => `<ellipse cx="32" cy="58" rx="${rx}" ry="4" fill="#000" fill-opacity=".35" stroke="none"/>`;
const legs = `<rect x="24" y="44" width="6" height="12" rx="2" fill="#3b2f2a"/><rect x="34" y="44" width="6" height="12" rx="2" fill="#3b2f2a"/>`;
const eyes = `<circle cx="28.5" cy="22" r="1.4" fill="${OUTLINE}" stroke="none"/><circle cx="35.5" cy="22" r="1.4" fill="${OUTLINE}" stroke="none"/>`;
const tunic = (team: string, dark: string) =>
  `<rect x="20" y="28" width="24" height="20" rx="6" fill="${team}"/>`
  + `<path d="M24 46 h16" stroke="${dark}" stroke-width="2.5"/>`;

const DRAWERS: Record<ModelKind, (team: string, dark: string, light: string) => string> = {
  WORKER: (team, dark) => shadow(13) + legs + tunic(team, dark)
    + `<rect x="20" y="39" width="24" height="3.5" fill="${WOOD_DARK}" stroke="none"/>`
    + `<circle cx="32" cy="20" r="10" fill="${SKIN}"/>` + eyes
    + `<path d="M21 18 a11 11 0 0 1 22 0 z" fill="${GOLD}"/><rect x="19" y="16.5" width="26" height="3.5" rx="1.5" fill="${GOLD}"/>`
    + `<circle cx="32" cy="12.5" r="7" fill="#fde68a" stroke="none" opacity=".35"/>`
    + `<circle cx="32" cy="12.5" r="3.6" fill="#fffbeb" stroke="${WOOD_DARK}" stroke-width="1.4"/>`
    + `<path d="M46 54 L55 18" stroke="${WOOD}" stroke-width="4"/>`
    + `<path d="M44 22 Q53 10 63 19" fill="none" stroke="${STEEL}" stroke-width="5"/>`
    + `<circle cx="48" cy="44" r="4" fill="${SKIN}"/>`,

  MELEE: (team, dark, light) => shadow(14) + legs + tunic(team, dark)
    + `<circle cx="32" cy="20" r="10" fill="${SKIN}"/>` + eyes
    + `<path d="M21 21 a11 11 0 0 1 22 0 v1 h-22 z" fill="${STEEL}"/><rect x="30.5" y="17" width="3" height="8" fill="${STEEL_DARK}"/>`
    + `<rect x="49" y="6" width="5" height="30" rx="1" fill="${STEEL}"/>`
    + `<rect x="44" y="35" width="15" height="4" rx="1.5" fill="${GOLD}"/><rect x="49.5" y="39" width="4" height="9" fill="${WOOD_DARK}"/>`
    + `<path d="M5 27 h20 v11 q0 12 -10 17 q-10 -5 -10 -17 z" fill="${team}"/>`
    + `<path d="M10 33 l5 6 l5 -6" fill="none" stroke="${light}" stroke-width="3"/>`,

  RANGED: (team, dark, light) => shadow(13) + legs
    + `<rect x="44" y="22" width="8" height="20" rx="2" fill="${WOOD_DARK}"/>`
    + `<path d="M46 22 l-2 -6 M50 22 l2 -6" stroke="${light}" stroke-width="2.5"/>`
    + tunic(team, dark)
    + `<path d="M19 28 q0 -20 13 -20 q13 0 13 20 z" fill="${dark}"/>`
    + `<circle cx="32" cy="22" r="7.5" fill="${SKIN}"/>` + eyes
    + `<path d="M15 8 Q-1 32 15 56" fill="none" stroke="${WOOD}" stroke-width="4"/>`
    + `<path d="M15 8 V56" stroke="#e5e7eb" stroke-width="1.2"/>`
    + `<path d="M7 32 H40" stroke="${WOOD}" stroke-width="2.5"/><path d="M3 32 l6 -4 v8 z" fill="${STEEL}" stroke-width="1.5"/>`
    + `<circle cx="40" cy="34" r="4" fill="${SKIN}"/>`,

  SIEGE: (team, dark, light) => `<ellipse cx="32" cy="36" rx="24" ry="26" fill="#000" fill-opacity=".3" stroke="none"/>`
    + `<rect x="13" y="16" width="7" height="12" rx="3" fill="${WOOD_DARK}"/><rect x="44" y="16" width="7" height="12" rx="3" fill="${WOOD_DARK}"/>`
    + `<rect x="13" y="48" width="8" height="13" rx="3" fill="${WOOD_DARK}"/><rect x="43" y="48" width="8" height="13" rx="3" fill="${WOOD_DARK}"/>`
    + `<rect x="27" y="10" width="10" height="52" rx="2" fill="${WOOD}"/><path d="M29.5 14 V58" stroke="${WOOD_DARK}" stroke-width="1"/>`
    + `<rect x="19" y="49" width="26" height="7" rx="2" fill="${team}"/><path d="M21 52.5 H43" stroke="${light}" stroke-width="1.5"/>`
    + `<path d="M3 30 Q32 4 61 30" fill="none" stroke="${WOOD_DARK}" stroke-width="5"/>`
    + `<path d="M3 30 Q32 4 61 30" fill="none" stroke="${dark}" stroke-width="1.5"/>`
    + `<path d="M3 30 L32 38 L61 30" fill="none" stroke="#e5e7eb" stroke-width="1.2"/>`
    + `<path d="M32 40 V7" stroke="${STEEL_DARK}" stroke-width="3"/><path d="M32 1 l-5 8 h10 z" fill="${STEEL}" stroke-width="1.5"/>`
    + `<path d="M29 40 l3 -5 l3 5" fill="${team}" stroke-width="1"/>`,

  BOSS: () => `<ellipse cx="32" cy="58" rx="28" ry="5" fill="#000" fill-opacity=".45" stroke="none"/>`
    + `<path d="M20 56 L22 44 H30 L29 56 z M35 56 L34 44 H42 L44 56 z" fill="#4b4453"/>`
    + `<path d="M14 46 L10 26 L18 14 L32 10 L46 14 L54 26 L50 46 L40 50 H24 z" fill="#6d6577"/>`
    + `<path d="M18 14 L32 10 L46 14 L40 22 H24 z" fill="#857c90" stroke-width="1.5"/>`
    + `<path d="M14 46 L10 26 L18 30 L22 44 z" fill="#575062" stroke-width="1.5"/><path d="M50 46 L54 26 L46 30 L42 44 z" fill="#575062" stroke-width="1.5"/>`
    + `<path d="M10 26 L3 36 L4 48 L13 50 L16 40" fill="#5e5768"/><circle cx="7" cy="49" r="6" fill="#4b4453"/>`
    + `<path d="M54 26 L61 36 L60 48 L51 50 L48 40" fill="#5e5768"/><circle cx="57" cy="49" r="6" fill="#4b4453"/>`
    + `<path d="M22 26 L29 28 M42 26 L35 28" stroke="#2a2530" stroke-width="2.5"/>`
    + `<circle cx="26" cy="31" r="3.4" fill="#f97316" stroke="none"/><circle cx="38" cy="31" r="3.4" fill="#f97316" stroke="none"/>`
    + `<circle cx="26" cy="31" r="1.4" fill="#fde68a" stroke="none"/><circle cx="38" cy="31" r="1.4" fill="#fde68a" stroke="none"/>`
    + `<path d="M25 40 L29 37 L32 40 L35 37 L39 40" fill="none" stroke="#2a2530" stroke-width="2"/>`
    + `<path d="M15 20 q4 -3 7 0 M44 17 q4 -2 6 2" stroke="#4d7c0f" stroke-width="2.5"/>`,

  HQ: (team, dark, light) => shadow(29)
    + `<rect x="11" y="28" width="42" height="28" fill="${STONE}"/>`
    + `<path d="M11 36 H53 M11 46 H53 M22 28 V36 M42 28 V36 M17 36 V46 M32 36 V46 M47 36 V46" stroke="${STONE_DARK}" stroke-width="1.2"/>`
    + `<rect x="4" y="20" width="14" height="36" fill="${STONE}"/><rect x="46" y="20" width="14" height="36" fill="${STONE}"/>`
    + `<path d="M2 21 L11 5 L20 21 z" fill="${team}"/><path d="M44 21 L53 5 L62 21 z" fill="${team}"/>`
    + `<path d="M11 5 V21 M53 5 V21" stroke="${dark}" stroke-width="1.5"/>`
    + `<path d="M25 56 v-11 a7 7 0 0 1 14 0 v11 z" fill="${WOOD_DARK}"/><path d="M32 39 V56" stroke="${WOOD}" stroke-width="1.5"/>`
    + `<path d="M32 28 V5" stroke="${WOOD_DARK}" stroke-width="2.5"/><path d="M32 6 h15 l-4 5 l4 5 h-15 z" fill="${team}"/>`
    + `<circle cx="38" cy="11" r="2" fill="${light}" stroke="none"/>`
    + `<rect x="8" y="30" width="6" height="8" rx="3" fill="${OUTLINE}" stroke="none"/><rect x="50" y="30" width="6" height="8" rx="3" fill="${OUTLINE}" stroke="none"/>`,

  BARRACKS: (team, dark) => shadow(28)
    + `<rect x="8" y="30" width="48" height="25" fill="${WOOD}"/>`
    + `<path d="M8 38 H56 M8 46 H56" stroke="${WOOD_DARK}" stroke-width="1.2"/>`
    + `<path d="M3 33 L32 9 L61 33 z" fill="${team}"/><path d="M12 28 L32 12 L52 28" fill="none" stroke="${dark}" stroke-width="2"/>`
    + `<rect x="25" y="40" width="14" height="15" fill="${WOOD_DARK}"/>`
    + `<path d="M24 18 L40 30 M40 18 L24 30" stroke="${STEEL}" stroke-width="3.5"/>`
    + `<path d="M24 18 L40 30 M40 18 L24 30" stroke="${OUTLINE}" stroke-width="1" fill="none"/>`,

  TOWER: (team, dark) => shadow(17)
    + `<path d="M18 58 L22 20 H42 L46 58 z" fill="${STONE}"/>`
    + `<path d="M20.5 34 H43.5 M19.5 46 H44.5 M28 20 V34 M36 34 V46 M28 46 V58" stroke="${STONE_DARK}" stroke-width="1.2"/>`
    + `<rect x="16" y="12" width="32" height="10" fill="${STONE}"/>`
    + `<rect x="16" y="6" width="7" height="7" fill="${STONE}"/><rect x="28.5" y="6" width="7" height="7" fill="${STONE}"/><rect x="41" y="6" width="7" height="7" fill="${STONE}"/>`
    + `<rect x="20" y="22" width="24" height="6" fill="${team}"/><path d="M20 28 H44" stroke="${dark}" stroke-width="1.5"/>`
    + `<rect x="30" y="34" width="4" height="10" rx="2" fill="${OUTLINE}" stroke="none"/>`,

  WALL: (team, dark) => `<ellipse cx="32" cy="52" rx="30" ry="4" fill="#000" fill-opacity=".35" stroke="none"/>`
    + `<rect x="2" y="22" width="60" height="28" fill="${STONE}"/>`
    + `<rect x="2" y="15" width="10" height="8" fill="${STONE}"/><rect x="18" y="15" width="10" height="8" fill="${STONE}"/>`
    + `<rect x="36" y="15" width="10" height="8" fill="${STONE}"/><rect x="52" y="15" width="10" height="8" fill="${STONE}"/>`
    + `<path d="M2 31 H62 M12 22 V31 M27 22 V31 M42 22 V31 M57 22 V31 M20 31 V40 M35 31 V40 M50 31 V40" stroke="${STONE_DARK}" stroke-width="1.2"/>`
    + `<rect x="2" y="40" width="60" height="5" fill="${team}" stroke-width="1.5"/><path d="M2 45 H62" stroke="${dark}" stroke-width="1"/>`,

  BRIDGE: (team, dark) => `<rect x="0" y="12" width="64" height="40" fill="${WOOD}"/>`
    + `<path d="M9 12 V52 M19 12 V52 M29 12 V52 M39 12 V52 M49 12 V52 M59 12 V52" stroke="${WOOD_DARK}" stroke-width="1.4"/>`
    + `<rect x="0" y="8" width="64" height="5" rx="2" fill="${dark}"/><rect x="0" y="51" width="64" height="5" rx="2" fill="${dark}"/>`
    + `<rect x="3" y="4" width="6" height="10" rx="1.5" fill="${team}"/><rect x="55" y="4" width="6" height="10" rx="1.5" fill="${team}"/>`
    + `<rect x="3" y="50" width="6" height="10" rx="1.5" fill="${team}"/><rect x="55" y="50" width="6" height="10" rx="1.5" fill="${team}"/>`,

  MINE: (team, dark) => `<ellipse cx="32" cy="46" rx="22" ry="6" fill="#000" fill-opacity=".35" stroke="none"/>`
    + `<path d="M12 44 a20 14 0 0 1 40 0 z" fill="${STEEL_DARK}"/>`
    + `<path d="M14 40 H50" stroke="${team}" stroke-width="4"/><path d="M14 42.5 H50" stroke="${dark}" stroke-width="1"/>`
    + `<path d="M22 32 l-4 -6 M32 30 V22 M42 32 l4 -6" stroke="${STEEL}" stroke-width="3"/>`
    + `<circle cx="32" cy="35" r="3.5" fill="#ef4444"/>`,

  // A short wooden post in the team color with a flame on top; the glow around it shows it lights the cave.
  TORCH: (team, dark) => `<ellipse cx="32" cy="58" rx="12" ry="3.5" fill="#000" fill-opacity=".4" stroke="none"/>`
    + `<circle cx="32" cy="17" r="15" fill="${GOLD}" fill-opacity=".22" stroke="none"/>`
    + `<path d="M29 26 H35 L34 57 H30 z" fill="${WOOD}"/>`
    + `<path d="M28.5 33 H35.5 M28.8 40 H35.2" stroke="${WOOD_DARK}" stroke-width="1.2"/>`
    + `<rect x="26" y="22" width="12" height="6" rx="1.5" fill="${team}"/><path d="M26 28 H38" stroke="${dark}" stroke-width="1.2"/>`
    + `<path d="M32 4 C39 11 41 16 38 21 Q35 25 32 24 Q29 25 26 21 C23 16 26 11 32 4 z" fill="#f97316"/>`
    + `<path d="M32 11 C36 15 36 19 34.5 21.5 Q32 23 29.5 21.5 C28 19 29 15 32 11 z" fill="${GOLD}" stroke="none"/>`,

  // The same dark stone as a blocked cell, with an orange glow along its edge and through its cracks, so it reads as
  // cave wall that can be broken.
  ROCK: () => `<rect x="0" y="0" width="64" height="64" fill="${ROCK_FILL}" stroke="none"/>`
    + `<ellipse cx="20" cy="22" rx="7" ry="4" fill="${ROCK_SPECK}" stroke="none"/>`
    + `<ellipse cx="44" cy="44" rx="8" ry="4.5" fill="${ROCK_SPECK}" stroke="none"/>`
    + `<rect x="3" y="3" width="58" height="58" rx="3" fill="none" stroke="${EMBER}" stroke-width="7" stroke-opacity=".18"/>`
    + `<rect x="3" y="3" width="58" height="58" rx="3" fill="none" stroke="${EMBER}" stroke-width="3.5" stroke-opacity=".5"/>`
    + `<rect x="3" y="3" width="58" height="58" rx="3" fill="none" stroke="${EMBER_CORE}" stroke-width="1.3" stroke-opacity=".95"/>`
    + `<path d="${ROCK_CRACKS}" fill="none" stroke="${EMBER}" stroke-width="3.5" stroke-opacity=".35"/>`
    + `<path d="${ROCK_CRACKS}" fill="none" stroke="${EMBER_CORE}" stroke-width="1.2"/>`,

  WOOD: () => `<ellipse cx="32" cy="55" rx="27" ry="5" fill="#000" fill-opacity=".4" stroke="none"/>`
    + `<rect x="6" y="40" width="44" height="12" rx="6" fill="${WOOD}"/><circle cx="50" cy="46" r="6" fill="#e0b07a"/>`
    + `<rect x="12" y="29" width="40" height="12" rx="6" fill="${WOOD}"/><circle cx="52" cy="35" r="6" fill="#e0b07a"/>`
    + `<rect x="18" y="18" width="32" height="12" rx="6" fill="#8a5a2e"/><circle cx="50" cy="24" r="6" fill="#d9a46c"/>`
    + `<circle cx="50" cy="46" r="2.5" fill="none" stroke="${WOOD}" stroke-width="1"/><circle cx="52" cy="35" r="2.5" fill="none" stroke="${WOOD}" stroke-width="1"/>`
    + `<circle cx="50" cy="24" r="2.5" fill="none" stroke="${WOOD}" stroke-width="1"/>`
    + `<path d="M12 46 H40 M18 35 H44 M24 24 H42" stroke="${WOOD_DARK}" stroke-width="1"/>`,

  MEAT: () => `<ellipse cx="32" cy="54" rx="26" ry="5" fill="#000" fill-opacity=".4" stroke="none"/>`
    + `<path d="M40 46 L56 46" stroke="#f5f5f4" stroke-width="5"/><path d="M40 46 L56 46" stroke="${OUTLINE}" stroke-width="1" fill="none"/>`
    + `<circle cx="57" cy="43" r="3.5" fill="#f5f5f4"/><circle cx="57" cy="49" r="3.5" fill="#f5f5f4"/>`
    + `<path d="M6 46 Q6 30 22 30 Q38 30 42 42 Q44 52 30 53 H12 Q6 53 6 46 z" fill="#b4431c"/>`
    + `<path d="M12 42 Q14 35 22 35 Q30 35 33 41" fill="none" stroke="#e2683a" stroke-width="4" stroke-linecap="round"/>`
    + `<ellipse cx="20" cy="37" rx="4" ry="2" fill="#f8b28c" stroke="none"/>`,

  SULFUR: () => `<ellipse cx="32" cy="55" rx="27" ry="5" fill="#000" fill-opacity=".4" stroke="none"/>`
    + `<path d="M5 52 L12 36 L22 30 L30 18 L40 22 L48 32 L56 38 L60 52 z" fill="#6b6f76"/>`
    + `<path d="M22 30 L30 18 L40 22 L34 34 z" fill="#8a8f97" stroke-width="1.2"/><path d="M12 36 L22 30 L26 42 L14 48 z" fill="#575b62" stroke-width="1.2"/>`
    + `<path d="M40 22 L48 32 L42 42 L34 34 z" fill="#7b8088" stroke-width="1.2"/>`
    + `<circle cx="28" cy="27" r="2.6" fill="#facc15" stroke="none"/><circle cx="40" cy="36" r="3" fill="#fde047" stroke="none"/>`
    + `<circle cx="20" cy="44" r="2.4" fill="#eab308" stroke="none"/><circle cx="50" cy="45" r="2.6" fill="#facc15" stroke="none"/>`
    + `<circle cx="33" cy="46" r="2" fill="#fde047" stroke="none"/><circle cx="45" cy="28" r="1.8" fill="#fef08a" stroke="none"/>`,

  PROJECTILE: (team, _dark, light) => `<path d="M6 32 H50" stroke="${WOOD}" stroke-width="4"/>`
    + `<path d="M62 32 L48 24 V40 z" fill="${STEEL}"/>`
    + `<path d="M4 32 L14 22 H22 L14 32 L22 42 H14 z" fill="${team}"/><path d="M8 32 H18" stroke="${light}" stroke-width="1.5"/>`,
};
