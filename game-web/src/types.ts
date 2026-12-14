import type { VisionRules } from './vision';

export interface Position {
  x: number;
  y: number;
}

export interface Team {
  id: string;
  displayName: string;
  color: string;
  /** Teams of one faction are allies and share their torchlight. */
  factionId?: string;
  /** Present only for the viewer's own team. */
  wood?: number;
  meat?: number;
  sulfur?: number;
}

export interface Unit {
  id: string;
  displayName: string;
  teamId: string;
  type: string;
  position: Position;
  hp: number;
  facing: 'UP' | 'RIGHT' | 'DOWN' | 'LEFT';
  width: number;
  height: number;
  /** HP the unit spawned with; the server sends it so health bars stay right when the rules change. */
  maxHp: number;
}

export interface Headquarters {
  id: string;
  teamId: string;
  position: Position;
  hp: number;
  maxHp: number;
}

export interface ResourceNode {
  id: string;
  type: 'WOOD' | 'MEAT' | 'SULFUR';
  position: Position;
  /** Left out for players when the node is outside their torchlight. */
  amount?: number;
}

export interface Building {
  id: string;
  teamId: string;
  /** ROCK is placed by the map script for the neutral team; only workers and siege engines break it. */
  type: 'BARRACKS' | 'TOWER' | 'WALL' | 'BRIDGE' | 'MINE' | 'ROCK' | 'TORCH';
  position: Position;
  hp: number;
  maxHp: number;
  /** Placed but not finished: it takes hits but does not work yet. */
  constructing?: boolean;
}

export interface Projectile {
  id: string;
  teamId: string;
  sourceUnitId: string;
  targetId: string;
  position: Position;
  targetPosition: Position;
  damage: number;
  /** Cells a bolt of a siege engine hurts when it lands. */
  splash?: Position[];
}

export interface MatchState {
  matchId: string;
  setupId: string;
  rulesVersion: string;
  status: 'RUNNING' | 'FINISHED';
  winnerTeamId: string | null;
  revision: number;
  eventSequence: number;
  simulationTick: number;
  mapWidth: number;
  mapHeight: number;
  teams: Team[];
  units: Unit[];
  retiredUnitIds: string[];
  headquarters: Headquarters[];
  resourceNodes: ResourceNode[];
  buildings: Building[];
  projectiles: Projectile[];
  processedCommandIds: string[];
  /** Rows of cells: '.' ground, '#' blocked, '~' river; empty when the whole map is ground. */
  terrain?: string[];
}

export interface GameEvent {
  sequence: number;
  revision: number;
  commandId: string;
  action: string;
  actorTeamId: string;
  unitId: string;
  targetId: string | null;
}

/** One pending command in a bot's queue; target is the new unit or building id when there is one. */
export interface QueuedCommand {
  commandId: string;
  action: string;
  direction: string | null;
  type: string | null;
  target: string | null;
}

/** A command of the viewer's team that failed on its turn; droppedCount counts the later commands removed with it. */
export interface CommandRejection {
  batchId: string | null;
  commandId: string;
  subjectId: string;
  action: string | null;
  error: string;
  errorMessage: string | null;
  droppedCount: number;
}

export type BotDifficulty = 'EASY' | 'NORMAL' | 'HARD';

/** A match with teams played by the computer. */
export interface BotMatchView {
  /** Level of each team the computer plays, by team id. */
  bots: Record<string, BotDifficulty>;
  /** Played by one player without a lobby. */
  solo: boolean;
  paused: boolean;
  /** The mines are spent: walls and towers have fallen, barracks crumble and the whole map is lit. */
  collapse: boolean;
}

export interface StateUpdatedMessage {
  /** Sent once to the players of a team whose headquarters has just fallen; they watch from then on. */
  defeatedTeamId?: string;
  /** Own lost team whose allies fight on: the viewer sees only by their light. */
  watchTeamId?: string;
  /** Only in a match against the computer. */
  botMatch?: BotMatchView;
  type: 'STATE_UPDATED';
  schemaVersion: number;
  matchId: string;
  revision: number;
  sequence: number;
  /** The team this connection plays for, or null for a spectator. */
  viewerTeamId: string | null;
  state: MatchState;
  events: GameEvent[];
  /** Pending commands of the viewer's own bots, keyed by bot id. */
  queues: Record<string, QueuedCommand[]>;
  rejections: CommandRejection[];
  /** Commands each bot runs per second. */
  speed?: number;
  /** Units one team may own at the same time. */
  maxUnitsPerTeam?: number;
  /** Ticks one step takes for each unit type. */
  moveTicks?: Record<string, number>;
  /** Torchlight radii; null when the whole map is shown. */
  vision?: VisionRules | null;
  /** Price of each unit and building type under this match's rules. */
  costs?: Record<string, Cost>;
  /** Current tutorial step; null outside the tutorial. */
  tutorial?: TutorialView | null;
  /** Cells the player's faction lights, as alternating dark and lit run lengths row by row; players only. */
  lit?: number[];
  /** Recent command log of the match, sent once when this connection opens. */
  /** Cells of the mines that blew up in this update, hidden enemy mines included. */
  explosions?: Position[];
}

export interface Cost {
  wood: number;
  meat: number;
  sulfur: number;
}

/** Cells x..x+w-1 by y..y+h-1. */
export interface TutorialArea {
  x: number;
  y: number;
  w: number;
  h: number;
}

/** One tutorial step as the server sends it. */
export interface TutorialView {
  step: number;
  stepCount: number;
  id: string;
  title: string;
  message: string;
  example: string | null;
  /** Why the match stopped short of the goal; null otherwise. */
  hint: string | null;
  /** "code" waits for the player's code, "continue" for the Continue button. */
  mode: 'code' | 'continue';
  /** The match is paused on this step. */
  waiting: boolean;
  finished: boolean;
  /** Open part of the map; null when all of it is open. */
  view: TutorialArea | null;
  arrow: { x: number; y: number } | null;
  /** Ids of units, buildings, headquarters or resources to make stand out. */
  highlight: string[];
  /** Keys of the guide entries the step uses. */
  guide: string[];
  /** What the page confirms before Continue, such as "desktop" for Desktop running on this machine. */
  checks: string[];
  /** Ids of page controls to make blink, such as "run-code". */
  ui: string[];
  /** Closed cells beside the open area that are not real rock; the board draws them without a wall. */
  hiddenCells: Array<{ x: number; y: number }>;
}

export interface TutorialStart {
  matchId: string;
  token: string;
  resumed: boolean;
}

export interface MatchRuntime {
  matchId: string;
  status: 'RUNNING' | 'FINISHED' | string;
  revision: number;
  simulationTick: number;
  lastTickMicros: number;
  maxTickMicros: number;
  tickSamples: number;
}

export interface Account {
  id: string;
  username: string;
  displayName: string;
  teamId: string | null;
}

export interface Session {
  token: string;
  expiresAt: string;
  account: Account;
}

export interface LobbyMember {
  accountId: string;
  username: string;
  /** May watch the match from the spectator seats. */
  approved: boolean;
}

export interface LobbyTeam {
  teamId: string;
  displayName: string;
  color: string;
  capacity: number;
  members: LobbyMember[];
  /** Level of the bot playing this team; null or missing without one. */
  botLevel?: BotDifficulty | null;
}

export interface LobbyView {
  matchCode: string;
  status: 'WAITING' | 'RUNNING';
  currentAccountId: string;
  owner: boolean;
  teams: LobbyTeam[];
  spectators: LobbyMember[];
  /** The owner may fill free teams with bots. */
  botLobby?: boolean;
}
