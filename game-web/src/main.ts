import Phaser from 'phaser';
import './fonts.css';
import './style.css';
import { BattleScene } from './BattleScene';
import { canvasSize, costParts } from './boardStatus';
import { commandLabel, entityKinds, eventLine, ENTITY_NAMES, hasPending, iconSvg, isPlayerCommand, rejectionLine } from './commandLog';
import { GameSocket, type ConnectionStatus } from './GameSocket';
import caveMap from './maps/hang-hai-canh.json';
import deepCaveMap from './maps/hang-sau.json';
import freeForAllMap from './maps/hang-tu-do.json';
import allianceMap from './maps/hang-dong-minh.json';
import { GUIDE_SECTIONS, type GuideIcon } from './commandGuide';
import { modelDataUrl, type ModelKind } from './models';
import { PALETTE } from './theme';
import { newGuideKeys, sameArea, tutorialCardHtml } from './tutorial';
import type { Account, BotDifficulty, BotMatchView, CommandRejection, Cost, GameEvent, LobbyView, MatchRuntime, MatchState, QueuedCommand, Session, StateUpdatedMessage, TutorialArea, TutorialStart, TutorialView } from './types';
import { applyVision, FogMemory, litFromRuns, type Fog } from './vision';

const SAMPLE_MAP = `{
  "map": "12x12",
  "teams": 2,
  "accountsPerTeam": 5,
  "resources": [
    { "x": 4, "y": 5, "amount": 40, "type": "WOOD" },
    { "x": 7, "y": 6, "amount": 40, "type": "WOOD" },
    { "x": 4, "y": 6, "amount": 20, "type": "SULFUR" },
    { "x": 7, "y": 5, "amount": 20, "type": "SULFUR" }
  ],
  "bosses": [
    { "x": 5, "y": 5 }
  ],
  "terrain": [
    ".....~~...##",
    ".....~~....#",
    ".....~~.....",
    ".....~~.....",
    ".....~~.....",
    "............",
    "............",
    ".....~~.....",
    ".....~~.....",
    ".....~~.....",
    "#....~~.....",
    "##...~~....."
  ]
}`;

/** Ready-made maps for the create form; the large one comes from scripts/generate-cave-map.mjs. */
const MAP_PRESETS = [
  { name: 'Nhỏ 12×12 · 2 đội', script: SAMPLE_MAP },
  { name: 'Hang hai cánh 80×80 · 10 đội × 3 người', script: JSON.stringify(caveMap, null, 2) },
  { name: 'Hang sâu 200×200 · 10 đội rải ngẫu nhiên · đá phá được', script: compactJson(deepCaveMap) },
  { name: 'Hang tự do 100×100 · 10 đội, mỗi đội một phe', script: compactJson(freeForAllMap) },
  { name: 'Hang đồng minh 100×100 · 5 cặp đội đồng minh', script: compactJson(allianceMap) },
];

/** Indented JSON with every small object, such as a resource or a rock, kept on one line. */
function compactJson(value: unknown): string {
  return JSON.stringify(value, null, 2)
    .replace(/\{\n\s+([^{}[\]]*?)\n\s*\}/g, (_match, body: string) => `{ ${body.replace(/\n\s*/g, ' ')} }`);
}

/** The speeds a match can run at, in commands each bot runs per second. */
function speedOptions(): string {
  return [1, 2, 4, 8].map((speed) => `<option value="${speed}">${speed} lệnh/giây</option>`).join('');
}

const BOT_LEVEL_NAMES: Record<BotDifficulty, string> = { EASY: 'Dễ', NORMAL: 'Vừa', HARD: 'Khó' };

function botButtons(): string {
  return '<div class="bot-levels">'
    + '<button class="quiet-button start-bot" type="button" data-level="EASY">Dễ</button>'
    + '<button class="quiet-button start-bot" type="button" data-level="NORMAL">Vừa</button>'
    + '<button class="quiet-button start-bot" type="button" data-level="HARD">Khó</button></div>';
}

const INSTALL_GUIDE_URL = 'https://github.com/nddKhanh/Java_Private_2026/tree/ant-colony-wars#readme';
const app = document.querySelector<HTMLElement>('#app');
if (!app) throw new Error('Missing #app element');

app.innerHTML = `
  <div class="shell">
    <header class="topbar">
      <div class="brand-lockup"><span class="brand-mark"><img id="brand-model" alt="" width="34" height="34"></span><div><p class="eyebrow">ĐẤU TRƯỜNG LẬP TRÌNH JAVA</p><h1>Ant Colony Wars</h1></div></div>
      <div class="header-actions"><span id="account-chip" class="account-chip hidden"></span><button id="logout" class="quiet-button compact hidden" type="button">Đăng xuất</button><div id="connection" class="connection"><span class="connection-dot"></span><span id="connection-label">Chưa vào trận</span></div></div>
    </header>
    <main>
      <section id="auth" class="auth-layout">
        <div class="hero-copy"><p class="eyebrow">SẢNH NGƯỜI CHƠI</p><h2>Đăng nhập để tạo hoặc tìm trận</h2><p>Mỗi tài khoản giữ một vị trí trong đội. Khi trận chạy, viết Main.java trong IDE, lưu rồi bấm Chạy để Desktop trên máy này gửi lệnh cho đội của bạn.</p><button class="start-tutorial" type="button">Chơi màn hướng dẫn</button><div class="bot-start"><p class="panel-label">ĐÁNH VỚI BOT</p>${botButtons()}</div><p class="muted-copy">Không cần tài khoản, chạy ngay trên máy này.</p><a class="install-guide" href="${INSTALL_GUIDE_URL}" target="_blank" rel="noopener">Hướng dẫn cài game</a><p class="muted-copy">Tải game về rồi chạy <code>start.bat</code> (Ubuntu: <code>start.sh</code>) để bật Desktop.</p></div>
        <div class="auth-grid">
          <form id="login-form" class="card form-stack"><div><p class="panel-label">ĐÃ CÓ TÀI KHOẢN</p><h3>Đăng nhập</h3></div><label>Tên đăng nhập<input name="username" autocomplete="username" required minlength="3" maxlength="32"></label><label>Mật khẩu<input name="password" type="password" autocomplete="current-password" required maxlength="72"></label><button type="submit">Đăng nhập</button><p class="form-message" data-message="login"></p></form>
          <form id="register-form" class="card form-stack"><div><p class="panel-label">NGƯỜI CHƠI MỚI</p><h3>Đăng ký</h3></div><label>Tên đăng nhập<input name="username" autocomplete="username" required minlength="3" maxlength="32"></label><label>Mật khẩu<input name="password" type="password" autocomplete="new-password" required maxlength="72"></label><button type="submit">Tạo tài khoản</button><p class="form-message" data-message="register"></p></form>
        </div>
      </section>

      <section id="dashboard" class="hidden">
        <div class="section-heading"><div><p class="eyebrow">TRUNG TÂM TRẬN ĐẤU</p><h2 id="welcome">Chọn cách vào trận</h2></div></div>
        <div class="action-grid"><button id="show-create" class="action-card" type="button"><span class="action-icon">＋</span><strong>Tạo trận</strong><small>Nhập script bản đồ và mở phòng chờ mới.</small></button><button id="show-find" class="action-card" type="button"><span class="action-icon">⌕</span><strong>Tìm trận</strong><small>Nhập mã trận rồi chọn ô trống trong đội.</small></button><button class="action-card start-tutorial" type="button"><span class="action-icon">?</span><strong>Màn hướng dẫn</strong><small>Học từng lệnh qua một trận chơi một mình.</small></button><div class="action-card bot-card"><span class="action-icon">⚔</span><strong>Đánh với bot</strong><small>Mở phòng chờ tối đa 5 đội, thêm bot ba mức và mời bạn bè bằng mã trận.</small><button id="create-bot-lobby" type="button">Tạo phòng</button><small>Hoặc chơi nhanh một mình với một bot:</small>${botButtons()}</div></div>
        <section class="card demo-strip"><div><p class="panel-label">TRẬN ĐANG CHẠY</p><p class="muted-copy">Có thể mở nhanh một trận để quan sát.</p></div><select id="match-select"><option value="">Đang tải…</option></select><button id="watch-match" class="quiet-button" type="button">Xem trận</button></section>
      </section>

      <section id="create-panel" class="card editor-panel hidden"><div class="section-heading"><div><p class="eyebrow">TẠO TRẬN</p><h2>Tạo bản đồ</h2><p class="muted-copy">JSON mô tả bản đồ vuông nxn, tài nguyên, nhà chính, lính, số đội và số tài khoản mỗi đội.</p><p class="muted-copy"><code>terrain</code> gồm n dòng, mỗi ký tự một ô: <code>.</code> đất, <code>#</code> ô cấm (không gì đi hay bắn qua được), <code>~</code> sông (đạn bay qua, quân phải đi trên cầu).</p><p class="muted-copy"><code>bosses</code> đặt trùm hang 2×2 trung lập theo ô góc trên trái; trùm đuổi đánh quân đến gần trong 4 ô, không đánh công trình.</p><p class="muted-copy"><code>rocks</code> đặt đá phá được theo ô; đá chặn quân và đạn, chỉ Thợ và Xe nỏ ngắm vào mới phá được. <code>"shuffleHeadquarters": true</code> chia ngẫu nhiên các vị trí nhà chính cho các đội, mỗi trận một kiểu.</p></div><button class="quiet-button back-dashboard" type="button">Quay lại</button></div><form id="create-form" class="form-stack"><label>Bản đồ mẫu<select id="map-preset">${MAP_PRESETS.map((preset, index) => `<option value="${index}">${preset.name}</option>`).join('')}</select></label><label>Script bản đồ<textarea id="map-script" spellcheck="false"></textarea></label><button type="submit">Tạo phòng chờ</button><p class="form-message" data-message="create"></p></form></section>

      <section id="find-panel" class="card find-panel hidden"><div class="section-heading"><div><p class="eyebrow">TÌM TRẬN</p><h2>Nhập mã để tham gia</h2></div><button class="quiet-button back-dashboard" type="button">Quay lại</button></div><form id="find-form" class="form-stack narrow-form"><label>Mã trận<input name="matchCode" autocomplete="off" maxlength="6" placeholder="ABC234" required></label><button type="submit">Vào phòng chờ</button><p class="form-message" data-message="find"></p></form></section>

      <section id="waiting-room" class="hidden"><div class="section-heading"><div><p class="eyebrow">PHÒNG CHỜ</p><h2>Phòng <span id="waiting-code">—</span></h2><p id="waiting-status" class="muted-copy">Đang chờ chủ phòng bắt đầu.</p><div class="code-boxes"><div class="code-box"><span>MÃ TRẬN</span><strong id="waiting-match-code">—</strong><small>Người chơi khác nhập mã này ở Tìm trận để vào phòng.</small></div></div></div><button id="leave-waiting" class="quiet-button" type="button">Về sảnh</button></div><div id="team-grid" class="team-grid"></div><section class="card spectator-box"><div class="spectator-head"><p class="panel-label">GHẾ KHÁN GIẢ <span id="spectator-count"></span></p><button id="to-spectator" class="quiet-button hidden" type="button">Ra ghế khán giả</button></div><p id="spectator-list" class="muted-copy">Chưa có ai.</p></section><div class="waiting-actions"><button id="start-game" class="hidden" type="button">Bắt đầu trận đấu</button><button id="open-game" class="hidden" type="button">Mở bản đồ trận đấu</button><p class="form-message" data-message="waiting"></p></div></section>

      <section id="arena" class="arena hidden"><aside id="tutorial-card" class="panel tutorial-card hidden" aria-live="polite"></aside><div class="board-tools"><div class="tool-buttons"><button id="run-code" class="tool-button run-button hidden" type="button" title="Biên dịch và chạy Main.java đã lưu bằng Desktop trên máy này">▶ Chạy</button><button id="toggle-pause" class="tool-button hidden" type="button">⏸ Tạm dừng</button><label id="bot-speed" class="tool-button vision-view hidden" title="Số lệnh mỗi quân chạy trong một giây">Tốc độ<select id="bot-speed-select">${speedOptions()}</select></label><button id="restart-bot" class="tool-button hidden" type="button">Ván mới</button><button id="toggle-match" class="tool-button" type="button" aria-expanded="false" aria-controls="match-panel">Thông tin trận</button><button id="toggle-guide" class="tool-button" type="button" aria-expanded="false" aria-controls="guide-panel">Hướng dẫn</button><label id="vision-view" class="tool-button vision-view hidden" title="Xem bản đồ như một đội nhìn thấy">Tầm nhìn<select id="vision-select"></select></label></div><section id="match-panel" class="panel floating-panel match-panel hidden"><p class="panel-label">TRẬN ĐẤU</p><div class="status-row"><span>Trạng thái</span><strong id="match-status">Đang chờ</strong></div><div class="status-row"><span>Mã trận</span><strong id="match-code" class="code-value">—</strong></div><div class="status-row"><span>Tốc độ</span><select id="speed-select" class="speed-select" title="Chỉ chủ phòng đổi được tốc độ" disabled>${speedOptions()}</select></div><div class="status-row"><span>Lượt cập nhật</span><strong id="revision">—</strong></div><div class="status-row"><span>Đội thắng</span><strong id="winner">—</strong></div><div class="status-row"><span>Nhịp mô phỏng</span><strong id="tick">—</strong></div></section><section id="guide-panel" class="panel floating-panel guide-panel hidden"><p class="panel-label">HƯỚNG DẪN LỆNH</p><p class="muted-copy">Viết trong <code>Main.main(Bot bot)</code>; chọn bot bằng <code>bot.select(...)</code> rồi gọi lệnh.</p><div id="guide-list"></div></section></div><div class="arena-heading"><div><p class="eyebrow">TRẬN TRỰC TIẾP</p><h2 id="arena-title">match-default</h2></div><button id="change-match" class="quiet-button" type="button">Về sảnh</button></div><div class="workspace"><div class="board-column"><section class="board-card" aria-label="Bản đồ trận đấu"><div id="game"></div><div class="zoom-controls" role="group" aria-label="Phóng to bản đồ"><button id="zoom-out" class="zoom-button" type="button" title="Thu nhỏ (-)" aria-label="Thu nhỏ">−</button><span id="zoom-level" class="zoom-level">100%</span><button id="zoom-in" class="zoom-button" type="button" title="Phóng to (+)" aria-label="Phóng to">+</button><button id="zoom-reset" class="zoom-button zoom-fit" type="button" title="Xem toàn bản đồ (0)">Vừa khung</button></div><p class="zoom-hint">Lăn chuột để phóng to · kéo để di chuyển bản đồ</p><div id="defeat-notice" class="defeat-notice hidden" role="alert"><strong>Bạn đã thua</strong><p>Nhà chính đã vỡ. Bạn chuyển sang ghế khán giả; bot Khó điều khiển quân còn lại của đội.</p><button id="close-defeat" type="button">Đóng</button></div><div id="result-banner" class="result-banner hidden"></div></section><section id="run-panel" class="panel console-panel hidden" aria-live="polite"><div class="console-head"><p class="panel-label">KẾT QUẢ CHẠY</p><p id="run-status" class="run-status">Lưu Main.java rồi bấm ▶ Chạy.</p><details id="console-settings" class="console-settings"><summary>⚙ Cài đặt</summary><div class="console-settings-body"><label class="run-folder">Thư mục project<input id="project-folder" type="text" spellcheck="false" placeholder="Mặc định: student-bot-template"></label><label id="clear-main-option" class="run-clear" title="Sau mỗi lần chạy thành công, Desktop xóa code trong hàm main để lần sau không gửi lại cùng các lệnh; bản vừa chạy lưu ở target/last-run/Main.java."><input id="clear-main" type="checkbox">Xóa code trong main sau khi chạy</label><label class="run-clear"><input id="console-top" type="checkbox">Đặt khung Kết quả chạy lên trên bản đồ</label></div></details></div><pre id="run-output" class="run-output empty-output">Chưa chạy lần nào. Lỗi biên dịch và dòng in ra từ Main.java sẽ hiện ở đây.</pre></section></div><aside class="sidebar"><section class="panel"><p class="panel-label">TÀI NGUYÊN</p><div id="resources" class="resources empty">Chưa có dữ liệu trận.</div></section><section class="panel"><div class="side-head"><p id="side-label" class="panel-label">LỰC LƯỢNG</p><span id="unit-count" class="unit-count"></span></div><div id="forces" class="forces empty">Chưa có dữ liệu trận.</div><div id="queue-panel" class="queue-panel hidden"></div></section></aside></div></section>
    </main>
    <footer>Trạng thái trận đấu được xác nhận bởi Java server.</footer>
  </div>`;

const lanHost = window.location.hostname || 'localhost';
const socketProtocol = window.location.protocol === 'https:' ? 'wss' : 'ws';
const httpProtocol = window.location.protocol === 'https:' ? 'https' : 'http';
/** Desktop listens only on this machine; the page talks to it directly. */
const DESKTOP_URL = 'http://127.0.0.1:17321';
const PROJECT_FOLDER_KEY = 'acw-project-folder';
const CLEAR_MAIN_KEY = 'acw-clear-main';
const CONSOLE_TOP_KEY = 'acw-console-top';
/**
 * The last run, followed in the console until its commands have all had their turn: pending while followed,
 * queued once the server shows them waiting, how many failed, and lines that came before Desktop answered.
 */
const runWatch = {
  pending: false, queued: false, failed: 0, waitingForDesktop: false, early: [] as Array<{ text: string; ok: boolean }>,
};
// The built page is served by the game server itself; the dev page finds it on port 8080.
const serverHost = import.meta.env.DEV ? `${lanHost}:8080` : window.location.host;
const socketBase = import.meta.env.VITE_GAME_WS_URL ?? `${socketProtocol}://${serverHost}/game`;
const httpBase = import.meta.env.VITE_GAME_HTTP_URL ?? `${httpProtocol}://${serverHost}`;
let battleScene = new BattleScene();
let latestState: MatchState | null = null;
let latestQueues: Record<string, QueuedCommand[]> = {};
/** Type of every entity seen in this match, so console lines can still name one that has since died. */
const knownKinds = new Map<string, string>();
const kindOf = (id: string) => knownKinds.get(id);
let selectedSubjectId: string | null = null;
/** Rejections already flashed on the board; a later state may repeat them. */
const seenRejections = new Set<string>();
let game: Phaser.Game | null = null;
let gameSocket: GameSocket | null = null;
let sessionToken = window.localStorage.getItem('acw-session') ?? '';
let currentAccount: Account | null = null;
let currentLobby: LobbyView | null = null;
let lobbyPoll: number | null = null;
let viewerTeamId: string | null = null;
/** Match and token of the open arena, sent to Desktop when the player presses Chạy. */
let arenaMatchId = '';
let arenaToken = '';
/** Last state message, so a spectator can switch whose torchlight the board shows. */
let latestMessage: StateUpdatedMessage | null = null;
/** Team whose torchlight a spectator watches; empty shows the whole map. */
let spectatorView = '';
const fogMemory = new FogMemory();
let maxUnitsPerTeam = 0;
/** Grows with every run and every new match, so a late answer from Desktop is told apart. */
let runNumber = 0;
const BOT_KEY = 'acw-bot-match';
let botMatch: BotMatchView | null = null;
/** Prices under the open match's rules, shown beside each unit and building. */
let costs: Record<string, Cost> = {};
/** Match and token of this browser's tutorial, so it can be continued later. */
const TUTORIAL_KEY = 'acw-tutorial';
let tutorialMode = false;
let tutorialView: TutorialView | null = null;
/** Open area the camera last framed; undefined before the first tutorial state. */
let tutorialArea: TutorialArea | null | undefined;
let tutorialCommand = 0;
/** Results of the current step's page checks, undefined while unknown. */
const tutorialChecks: Record<string, boolean | undefined> = {};
/** Guide calls already introduced in this browser's tutorial; kept so a reload does not replay them. */
const INTRODUCED_KEY = 'acw-tutorial-introduced';
/** Step whose new calls were last introduced, so each step plays its introduction once. */
let introducedStep = '';
let introRunning = false;
/** When the last state reached the board, so the tutorial can wait for a run to play out. */
let lastStateAt = 0;
let checkTimer: number | null = null;

document.querySelector<HTMLTextAreaElement>('#map-script')!.value = SAMPLE_MAP;
document.querySelector<HTMLSelectElement>('#map-preset')?.addEventListener('change', (event) => {
  const preset = MAP_PRESETS[Number((event.currentTarget as HTMLSelectElement).value)];
  if (preset) document.querySelector<HTMLTextAreaElement>('#map-script')!.value = preset.script;
});
document.querySelector<HTMLImageElement>('#brand-model')!.src = modelDataUrl('HQ', PALETTE.accent);
bindForms();
void restoreSession();

function bindForms(): void {
  document.querySelector<HTMLFormElement>('#login-form')?.addEventListener('submit', (event) => void authenticate(event, false));
  document.querySelector<HTMLFormElement>('#register-form')?.addEventListener('submit', (event) => void authenticate(event, true));
  document.querySelector('#logout')?.addEventListener('click', logout);
  document.querySelector('#show-create')?.addEventListener('click', () => showScreen('create-panel'));
  document.querySelector('#create-bot-lobby')?.addEventListener('click', () => void createBotLobby());
  document.querySelector('#close-defeat')?.addEventListener('click', () => document.querySelector('#defeat-notice')?.classList.add('hidden'));
  document.querySelector('#show-find')?.addEventListener('click', () => showScreen('find-panel'));
  document.querySelectorAll('.back-dashboard').forEach((button) => button.addEventListener('click', showDashboard));
  document.querySelector('#leave-waiting')?.addEventListener('click', showDashboard);
  document.querySelector('#watch-match')?.addEventListener('click', () => {
    const matchId = document.querySelector<HTMLSelectElement>('#match-select')?.value ?? '';
    if (!matchId) return;
    // A lobby match is watched with the member's session.
    startMatch(matchId, sessionToken);
  });
  document.querySelector<HTMLFormElement>('#create-form')?.addEventListener('submit', (event) => void createLobby(event));
  document.querySelector<HTMLFormElement>('#find-form')?.addEventListener('submit', (event) => void findLobby(event));
  document.querySelector('#start-game')?.addEventListener('click', () => void startLobby());
  document.querySelector('#team-grid')?.addEventListener('click', (event) => {
    const bot = (event.target as HTMLElement).closest<HTMLElement>('[data-bot-team]');
    if (bot) return void setBot(bot.dataset.botTeam ?? '', bot.dataset.botLevel || null);
    const slot = (event.target as HTMLElement).closest<HTMLElement>('[data-seat-team]');
    if (slot) void takeSeat(slot.dataset.seatTeam ?? null);
  });
  document.querySelector('#spectator-list')?.addEventListener('click', (event) => {
    const button = (event.target as HTMLElement).closest<HTMLElement>('[data-approve]');
    if (button?.dataset.approve) void approveSpectator(button.dataset.approve);
  });
  document.querySelector('#to-spectator')?.addEventListener('click', () => void takeSeat(null));
  document.querySelector('#open-game')?.addEventListener('click', () => {
    if (currentLobby) startMatch(currentLobby.matchCode, sessionToken);
  });
  document.querySelector('#change-match')?.addEventListener('click', leaveArena);
  document.querySelectorAll('.start-tutorial').forEach((button) => button.addEventListener('click', () => void startTutorial(false)));
  document.querySelectorAll<HTMLButtonElement>('.start-bot').forEach((button) => button.addEventListener('click', () => {
    void startBotMatch(button.dataset.level as BotDifficulty);
  }));
  document.querySelector('#toggle-pause')?.addEventListener('click', () => {
    if (botMatch?.solo) sendSetting({ type: 'SET_PAUSED', paused: !botMatch.paused });
    else if (botMatch) void pauseLobbyMatch(!botMatch.paused);
  });
  document.querySelector<HTMLSelectElement>('#bot-speed-select')?.addEventListener('change', (event) => {
    const speed = Number((event.currentTarget as HTMLSelectElement).value);
    if (botMatch?.solo) sendSetting({ type: 'SET_SPEED', speed });
    else void changeSpeed(speed);
  });
  document.querySelector('#restart-bot')?.addEventListener('click', () => {
    if (botMatch && window.confirm('Bỏ ván đang chơi và bắt đầu ván mới?')) void startBotMatch(Object.values(botMatch.bots)[0], true);
  });
  document.querySelector('#tutorial-card')?.addEventListener('click', (event) => void tutorialAction(event.target as HTMLElement));
  document.querySelector('#zoom-in')?.addEventListener('click', () => battleScene.zoomBy(1.25));
  document.querySelector('#zoom-out')?.addEventListener('click', () => battleScene.zoomBy(1 / 1.25));
  document.querySelector('#zoom-reset')?.addEventListener('click', () => battleScene.resetZoom());
  bindToggle('#toggle-match', '#match-panel');
  const folder = document.querySelector<HTMLInputElement>('#project-folder');
  if (folder) {
    folder.value = window.localStorage.getItem(PROJECT_FOLDER_KEY) ?? '';
    folder.addEventListener('change', () => window.localStorage.setItem(PROJECT_FOLDER_KEY, folder.value.trim()));
  }
  const clearMain = document.querySelector<HTMLInputElement>('#clear-main');
  if (clearMain) {
    clearMain.checked = window.localStorage.getItem(CLEAR_MAIN_KEY) === 'true';
    clearMain.addEventListener('change', () => window.localStorage.setItem(CLEAR_MAIN_KEY, String(clearMain.checked)));
  }
  const consoleTop = document.querySelector<HTMLInputElement>('#console-top');
  if (consoleTop) {
    const place = () => document.querySelector('.board-column')?.classList.toggle('console-top', consoleTop.checked);
    consoleTop.checked = window.localStorage.getItem(CONSOLE_TOP_KEY) === 'true';
    place();
    consoleTop.addEventListener('change', () => {
      window.localStorage.setItem(CONSOLE_TOP_KEY, String(consoleTop.checked));
      place();
    });
  }
  document.querySelector('#run-code')?.addEventListener('click', () => void runCode());
  bindToggle('#toggle-guide', '#guide-panel', 'guide-open');
  // The guide docks under the tool buttons, which wrap onto a second row when Run shows.
  const tools = document.querySelector<HTMLElement>('.tool-buttons');
  if (tools) {
    new ResizeObserver(() => document.documentElement.style.setProperty('--tools-height', `${tools.offsetHeight}px`))
      .observe(tools);
  }
  renderGuide(PALETTE.info);
  document.querySelector<HTMLSelectElement>('#vision-select')?.addEventListener('change', (event) => {
    spectatorView = (event.currentTarget as HTMLSelectElement).value;
    fogMemory.clear();
    knownKinds.clear();
    if (latestMessage) drawBoard(latestMessage);
  });
  document.querySelector<HTMLSelectElement>('#speed-select')?.addEventListener('change', (event) => {
    void changeSpeed(Number((event.currentTarget as HTMLSelectElement).value));
  });
  document.addEventListener('keydown', (event) => {
    const typing = event.target instanceof HTMLInputElement || event.target instanceof HTMLTextAreaElement
      || event.target instanceof HTMLSelectElement;
    if (typing || event.ctrlKey || event.metaKey || document.querySelector('#arena')?.classList.contains('hidden')) return;
    if (event.key === '+' || event.key === '=') battleScene.zoomBy(1.25);
    else if (event.key === '-' || event.key === '_') battleScene.zoomBy(1 / 1.25);
    else if (event.key === '0') battleScene.resetZoom();
    else return;
    event.preventDefault();
  });
}

/** Command guide: icon, the Java call, the bot it needs, and the details behind "Chi tiết". */
function renderGuide(color: string): void {
  const list = document.querySelector<HTMLElement>('#guide-list');
  if (!list) return;
  const nav = `<nav class="guide-nav" aria-label="Mục hướng dẫn">${GUIDE_SECTIONS.map((section, index) =>
    `<button type="button" class="guide-chip" data-guide-target="guide-group-${index}">${escapeHtml(section.title)}</button>`).join('')}</nav>`;
  list.innerHTML = nav + GUIDE_SECTIONS.map((section, index) => `<section class="guide-group" id="guide-group-${index}"><p class="guide-section">${escapeHtml(section.title)}</p>${section.entries.map((entry) => {
    const condition = entry.condition ? `<li><strong>Điều kiện:</strong> ${escapeHtml(entry.condition)}</li>` : '';
    const points = condition + (entry.details ?? []).map((point) => `<li>${escapeHtml(point)}</li>`).join('');
    const example = entry.example ? `<p class="guide-example">Ví dụ: <code>${escapeHtml(entry.example)}</code></p>` : '';
    const detail = points || example ? `<details><summary>Chi tiết</summary>${points ? `<ul>${points}</ul>` : ''}${example}</details>` : '';
    const key = entry.key ? ` data-guide-entry="${escapeHtml(entry.key)}"` : '';
    return `<div class="guide-row"${key}>${guideIcon(entry.icon, color)}<div><code>${escapeHtml(entry.syntax)}</code><small>${escapeHtml(entry.purpose)}</small>${detail}</div></div>`;
  }).join('')}</section>`).join('');
  list.addEventListener('click', (event) => {
    const target = (event.target as HTMLElement).closest<HTMLElement>('[data-guide-target]')?.dataset.guideTarget;
    if (target) document.getElementById(target)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });
}

function guideIcon(icon: GuideIcon, color: string): string {
  if ('model' in icon) return `<img src="${modelDataUrl(icon.model, color)}" alt="" width="40" height="40">`;
  if ('action' in icon) return `<span class="guide-icon kind-${icon.action}">${iconSvg(icon.action)}</span>`;
  if (icon.special === 'pointer') {
    return '<span class="guide-icon"><svg viewBox="0 0 24 24" width="24" height="24" aria-hidden="true"><path d="M5 3 L5 19 L9.5 15 L12.5 21.5 L15.5 20 L12.5 13.8 L18.5 13.5 Z" fill="#f8fafc" stroke="#0b1020" stroke-width="1.5" stroke-linejoin="round"/></svg></span>';
  }
  return `<span class="guide-icon guide-moving"><svg viewBox="0 0 40 40" width="40" height="40" aria-hidden="true"><path d="M2 14 H12 M5 21 H14 M2 28 H11" stroke="#e2e8f0" stroke-width="2.4" stroke-linecap="round" opacity=".85"/><image href="${modelDataUrl('WORKER', color)}" x="10" y="4" width="30" height="32"/></svg></span>`;
}

/** A button in the page's top-left corner that opens or closes its floating panel. */
function bindToggle(buttonSelector: string, panelSelector: string, bodyClass?: string): void {
  const button = document.querySelector<HTMLButtonElement>(buttonSelector);
  const panel = document.querySelector<HTMLElement>(panelSelector);
  button?.addEventListener('click', () => {
    const open = panel?.classList.toggle('hidden') === false;
    button.setAttribute('aria-expanded', String(open));
    button.classList.toggle('active', open);
    // The guide docks to the left and pushes the page aside, so the map stays visible next to it.
    if (bodyClass) document.body.classList.toggle(bodyClass, open);
    // The board canvas fits its box again once the page has moved aside.
    if (bodyClass) window.dispatchEvent(new Event('resize'));
  });
}

/** Shows the zoom level and greys out the buttons at either limit. */
function showZoom(zoom: number, max: number): void {
  setText('#zoom-level', `${Math.round(zoom * 100)}%`);
  const zoomIn = document.querySelector<HTMLButtonElement>('#zoom-in');
  const zoomOut = document.querySelector<HTMLButtonElement>('#zoom-out');
  const reset = document.querySelector<HTMLButtonElement>('#zoom-reset');
  if (zoomIn) zoomIn.disabled = zoom >= max - 1e-6;
  if (zoomOut) zoomOut.disabled = zoom <= 1 + 1e-6;
  if (reset) reset.disabled = zoom <= 1 + 1e-6;
  // The hint sits over the row numbers, which only matter once the board is zoomed.
  document.querySelector('.zoom-hint')?.classList.toggle('hidden', zoom > 1 + 1e-6);
}

async function restoreSession(): Promise<void> {
  if (!sessionToken) return showScreen('auth');
  try {
    currentAccount = await api<Account>('/api/lobby/me');
    showDashboard();
  } catch {
    clearSession();
    showScreen('auth');
  }
}

async function authenticate(event: SubmitEvent, register: boolean): Promise<void> {
  event.preventDefault();
  const form = event.currentTarget as HTMLFormElement;
  const data = new FormData(form);
  const username = String(data.get('username') ?? '').trim();
  const password = String(data.get('password') ?? '');
  const message = register ? 'register' : 'login';
  setMessage(message, register ? 'Đang tạo tài khoản…' : 'Đang đăng nhập…');
  try {
    if (register) await api<Account>('/api/accounts', { method: 'POST', body: JSON.stringify({ username, password }) }, false);
    const session = await api<Session>('/api/sessions', { method: 'POST', body: JSON.stringify({ username, password }) }, false);
    sessionToken = session.token;
    currentAccount = session.account;
    window.localStorage.setItem('acw-session', sessionToken);
    form.reset();
    showDashboard();
  } catch (error) {
    setMessage(message, errorMessage(error), true);
  }
}

async function createLobby(event: SubmitEvent): Promise<void> {
  event.preventDefault();
  const mapScript = document.querySelector<HTMLTextAreaElement>('#map-script')?.value ?? '';
  setMessage('create', 'Đang kiểm tra script và tạo phòng…');
  try {
    currentLobby = await api<LobbyView>('/api/lobbies', { method: 'POST', body: JSON.stringify({ mapScript }) });
    showWaitingRoom();
  } catch (error) {
    setMessage('create', errorMessage(error), true);
  }
}

async function createBotLobby(): Promise<void> {
  try {
    currentLobby = await api<LobbyView>('/api/lobbies/bots', { method: 'POST' });
    showWaitingRoom();
  } catch (error) {
    window.alert(errorMessage(error));
  }
}

/** Owner only; level null takes the bot out of the team. */
async function setBot(teamId: string, level: string | null): Promise<void> {
  if (!currentLobby) return;
  try {
    currentLobby = await api<LobbyView>(`/api/lobbies/${encodeURIComponent(currentLobby.matchCode)}/bots`, {
      method: 'POST',
      body: JSON.stringify({ teamId, level }),
    });
    renderLobby(currentLobby);
  } catch (error) {
    setMessage('waiting', errorMessage(error), true);
  }
}

async function findLobby(event: SubmitEvent): Promise<void> {
  event.preventDefault();
  const form = event.currentTarget as HTMLFormElement;
  const data = new FormData(form);
  setMessage('find', 'Đang tìm phòng…');
  try {
    currentLobby = await api<LobbyView>('/api/lobbies/join', {
      method: 'POST',
      body: JSON.stringify({
        matchCode: String(data.get('matchCode') ?? '').trim().toUpperCase(),
      }),
    });
    form.reset();
    showWaitingRoom();
  } catch (error) {
    setMessage('find', errorMessage(error), true);
  }
}

/** teamId null moves to the spectator seats; seats are fixed once the match runs. */
async function takeSeat(teamId: string | null): Promise<void> {
  if (!currentLobby) return;
  setMessage('waiting', 'Đang đổi chỗ…');
  try {
    currentLobby = await api<LobbyView>(`/api/lobbies/${encodeURIComponent(currentLobby.matchCode)}/seat`, {
      method: 'POST',
      body: JSON.stringify({ teamId }),
    });
    renderLobby(currentLobby);
  } catch (error) {
    setMessage('waiting', errorMessage(error), true);
  }
}

/** Owner only; the approved spectator may open the match and sees the whole map. */
async function approveSpectator(accountId: string): Promise<void> {
  if (!currentLobby) return;
  try {
    currentLobby = await api<LobbyView>(
      `/api/lobbies/${encodeURIComponent(currentLobby.matchCode)}/spectators/${encodeURIComponent(accountId)}/approve`,
      { method: 'POST' },
    );
    renderLobby(currentLobby);
  } catch (error) {
    setMessage('waiting', errorMessage(error), true);
  }
}

async function startLobby(): Promise<void> {
  if (!currentLobby) return;
  setMessage('waiting', 'Đang khởi tạo trận đấu…');
  try {
    currentLobby = await api<LobbyView>(`/api/lobbies/${encodeURIComponent(currentLobby.matchCode)}/start`, { method: 'POST' });
    renderLobby(currentLobby);
    startMatch(currentLobby.matchCode, sessionToken);
  } catch (error) {
    setMessage('waiting', errorMessage(error), true);
  }
}

function showDashboard(): void {
  stopLobbyPoll();
  gameSocket?.disconnect();
  game?.destroy(true);
  game = null;
  showScreen('dashboard');
  setConnection('idle');
  setText('#welcome', `Xin chào ${currentAccount?.username ?? ''}`);
  document.querySelector('#account-chip')?.classList.remove('hidden');
  document.querySelector('#logout')?.classList.remove('hidden');
  setText('#account-chip', currentAccount?.username ?? '');
  void loadMatches();
}

function showWaitingRoom(): void {
  if (!currentLobby) return;
  showScreen('waiting-room');
  renderLobby(currentLobby);
  stopLobbyPoll();
  lobbyPoll = window.setInterval(() => void refreshLobby(), 2000);
}

async function refreshLobby(): Promise<void> {
  if (!currentLobby || document.querySelector('#waiting-room')?.classList.contains('hidden')) return;
  try {
    currentLobby = await api<LobbyView>(`/api/lobbies/${encodeURIComponent(currentLobby.matchCode)}`);
    renderLobby(currentLobby);
  } catch (error) {
    setMessage('waiting', errorMessage(error), true);
  }
}

/** Owner only; every viewer gets the new speed with the next state. */
async function changeSpeed(speed: number): Promise<void> {
  const matchCode = currentLobby?.matchCode;
  if (!matchCode || !Number.isInteger(speed)) return;
  try {
    await api<{ speed: number }>(`/api/lobbies/${encodeURIComponent(matchCode)}/speed`, {
      method: 'POST',
      body: JSON.stringify({ speed }),
    });
  } catch (error) {
    window.alert(errorMessage(error));
  }
}

function renderLobby(lobby: LobbyView): void {
  setText('#waiting-code', lobby.matchCode);
  setText('#waiting-match-code', lobby.matchCode);
  const waiting = lobby.status === 'WAITING';
  const ownTeam = lobby.teams.find((team) => team.members.some((member) => member.accountId === lobby.currentAccountId));
  const status = !waiting ? 'Trận đã bắt đầu, các vị trí đã được giữ cố định.'
    : ownTeam ? 'Đang chờ chủ phòng bắt đầu. Có thể đổi sang ô trống của đội khác.'
      : 'Bạn đang ở ghế khán giả. Bấm vào một ô trống để vào đội.';
  const botNote = waiting && lobby.botLobby ? ' Cần ít nhất hai đội có người hoặc bot; đội trống sẽ không tham gia.' : '';
  setText('#waiting-status', status + botNote);
  const grid = document.querySelector<HTMLElement>('#team-grid');
  if (grid) {
    const gridHtml = lobby.teams.map((team) => {
      const head = (count: string) => `<div class="lobby-team-head"><div><span class="team-swatch"></span><strong>${escapeHtml(team.displayName)}</strong></div><span>${count}</span></div>`;
      const open = `<article class="lobby-team" style="--team-color:${safeColor(team.color)}">`;
      const canManage = Boolean(lobby.botLobby) && lobby.owner && waiting;
      if (team.botLevel) {
        const remove = canManage
          ? `<button class="player-slot open" type="button" data-bot-team="${escapeHtml(team.teamId)}" data-bot-level="">Bỏ bot</button>` : '';
        return `${open}${head('Bot')}<div class="slot-grid"><div class="player-slot">Bot ${BOT_LEVEL_NAMES[team.botLevel]}</div>${remove}</div></article>`;
      }
      const addBots = canManage && team.members.length === 0
        ? `<div class="bot-levels">${(Object.keys(BOT_LEVEL_NAMES) as BotDifficulty[]).map((level) => `<button class="quiet-button" type="button" data-bot-team="${escapeHtml(team.teamId)}" data-bot-level="${level}">+ Bot ${BOT_LEVEL_NAMES[level]}</button>`).join('')}</div>` : '';
      const canSit = waiting && team !== ownTeam;
      const slots = Array.from({ length: team.capacity }, (_, index) => {
        const member = team.members[index];
        if (member) {
          const own = member.accountId === lobby.currentAccountId ? ' own' : '';
          return `<div class="player-slot${own}">${escapeHtml(member.username)}</div>`;
        }
        return canSit
          ? `<button class="player-slot open" type="button" data-seat-team="${escapeHtml(team.teamId)}">Ngồi vào đây</button>`
          : '<div class="player-slot"><span>Trống</span></div>';
      }).join('');
      return `${open}${head(`${team.members.length}/${team.capacity}`)}<div class="slot-grid">${slots}</div>${addBots}</article>`;
    }).join('');
    // Left alone while unchanged, so the refresh does not replace a button being clicked.
    if (grid.dataset.html !== gridHtml) {
      grid.dataset.html = gridHtml;
      grid.innerHTML = gridHtml;
    }
  }
  setText('#spectator-count', lobby.spectators.length ? `· ${lobby.spectators.length}` : '');
  const spectatorList = document.querySelector<HTMLElement>('#spectator-list');
  const spectatorHtml = lobby.spectators.map((member) => {
    const name = escapeHtml(member.username) + (member.accountId === lobby.currentAccountId ? ' (bạn)' : '');
    if (member.approved) return name;
    return lobby.owner
      ? `${name} <button class="quiet-button" type="button" data-approve="${escapeHtml(member.accountId)}">Cho xem trận</button>`
      : `${name} (chờ chủ phòng duyệt)`;
  }).join(', ') || 'Chưa có ai.';
  // Left alone while unchanged, so the refresh does not replace a button being clicked.
  if (spectatorList && spectatorList.dataset.html !== spectatorHtml) {
    spectatorList.dataset.html = spectatorHtml;
    spectatorList.innerHTML = spectatorHtml;
  }
  const canOpen = Boolean(ownTeam)
    || lobby.spectators.some((member) => member.accountId === lobby.currentAccountId && member.approved);
  document.querySelector('#to-spectator')?.classList.toggle('hidden', !waiting || !ownTeam);
  document.querySelector('#start-game')?.classList.toggle('hidden', !lobby.owner || lobby.status !== 'WAITING');
  document.querySelector('#open-game')?.classList.toggle('hidden', lobby.status !== 'RUNNING' || !canOpen);
  setMessage('waiting', '');
}

async function loadMatches(): Promise<void> {
  try {
    const matches = await api<MatchRuntime[]>('/api/matches');
    const select = document.querySelector<HTMLSelectElement>('#match-select');
    if (!select) return;
    if (matches.length === 0) {
      select.innerHTML = '<option value="">Chưa có trận nào</option>';
      return;
    }
    select.innerHTML = matches.map((match) => `<option value="${escapeHtml(match.matchId)}">${escapeHtml(match.matchId)} · ${match.status === 'RUNNING' ? 'đang chạy' : 'đã kết thúc'}</option>`).join('');
  } catch {
    // Create and find forms surface their own connection errors.
  }
}

function startMatch(matchId: string, token: string): void {
  arenaMatchId = matchId;
  arenaToken = token;
  stopLobbyPoll();
  gameSocket?.disconnect();
  game?.destroy(true);
  setText('#arena-title', matchId);
  const lobby = currentLobby?.matchCode === matchId ? currentLobby : null;
  setText('#match-code', matchId);
  const speedSelect = document.querySelector<HTMLSelectElement>('#speed-select');
  if (speedSelect) {
    speedSelect.disabled = !lobby?.owner;
    speedSelect.title = lobby?.owner ? 'Số lệnh mỗi bot chạy trong một giây' : 'Chỉ chủ phòng đổi được tốc độ';
  }
  // The arena must be visible before Phaser measures its parent, or FIT scaling sizes the canvas to 0x0.
  showScreen('arena');
  // A destroyed game cannot host its old scene again, so every match gets a fresh one.
  battleScene = new BattleScene();
  resetArena();
  // The canvas has more pixels than its on-screen box on high-density screens, so models and text stay sharp.
  const boardWidth = document.querySelector<HTMLElement>('#game')?.clientWidth ?? 960;
  const size = canvasSize(boardWidth, window.devicePixelRatio || 1);
  game = new Phaser.Game({
    type: Phaser.AUTO,
    width: size,
    height: size,
    parent: 'game',
    backgroundColor: PALETTE.surface,
    scene: battleScene,
    input: { mouse: { preventDefaultWheel: true } },
    scale: { mode: Phaser.Scale.FIT, autoCenter: Phaser.Scale.CENTER_BOTH },
  });
  battleScene.onZoom(showZoom);
  showZoom(1, 1);
  latestState = null;
  latestQueues = {};
  seenRejections.clear();
  selectedSubjectId = null;
  battleScene.onSelect(selectSubject);
  viewerTeamId = null;
  latestMessage = null;
  spectatorView = '';
  fogMemory.clear();
  knownKinds.clear();
  tutorialView = null;
  tutorialArea = undefined;
  watchChecks(null);
  showBotControls(null, undefined);
  document.querySelectorAll('.tutorial-pulse').forEach((element) => element.classList.remove('tutorial-pulse'));
  document.body.classList.toggle('tutorial-mode', tutorialMode);
  document.querySelector('#tutorial-card')?.classList.add('hidden');
  // No token, or the session of a player without a team, watches as a spectator.
  const query = new URLSearchParams({ matchId, watch: '1' });
  if (token) query.set('token', token);
  const url = `${socketBase}${socketBase.includes('?') ? '&' : '?'}${query.toString()}`;
  gameSocket = new GameSocket(url, setConnection, receiveState);
  gameSocket.connect();
}

/** Clears the previous match's panels until the new match sends its first state. */
function resetArena(): void {
  clearConsole();
  document.querySelector('#defeat-notice')?.classList.add('hidden');
  setText('#match-status', 'Đang chờ');
  setText('#revision', '—');
  setText('#winner', '—');
  setText('#tick', '—');
  document.querySelector('#result-banner')?.classList.add('hidden');
  const forces = document.querySelector<HTMLElement>('#forces');
  if (forces) { forces.classList.remove('hidden'); forces.classList.add('empty'); forces.textContent = 'Chưa có dữ liệu trận.'; }
  const resources = document.querySelector<HTMLElement>('#resources');
  if (resources) { resources.classList.add('empty'); resources.textContent = 'Chưa có dữ liệu trận.'; }
  setText('#unit-count', '');
  document.querySelector('#queue-panel')?.classList.add('hidden');
  setText('#side-label', 'LỰC LƯỢNG');
}

/** Tells the player once that their team has lost; they watch the rest of the match. */
function showDefeat(): void {
  document.querySelector('#defeat-notice')?.classList.remove('hidden');
  clearConsole();
}

/** Empties the run console, so nothing of one match shows in the next. */
function clearConsole(): void {
  runNumber += 1;
  Object.assign(runWatch, { pending: false, queued: false, failed: 0, waitingForDesktop: false, early: [] });
  const status = document.querySelector<HTMLElement>('#run-status');
  const output = document.querySelector<HTMLElement>('#run-output');
  if (status) { status.className = 'run-status'; status.textContent = 'Lưu Main.java rồi bấm ▶ Chạy.'; }
  if (output) {
    output.className = 'run-output empty-output';
    output.textContent = 'Chưa chạy lần nào. Lỗi biên dịch và dòng in ra từ Main.java sẽ hiện ở đây.';
  }
}

/**
 * Asks Desktop on this machine to compile and run the saved Main.java with this page's session;
 * the source never leaves the machine and errors show in the run panel.
 */
async function runCode(): Promise<void> {
  const button = document.querySelector<HTMLButtonElement>('#run-code');
  const panel = document.querySelector<HTMLElement>('#run-panel');
  const output = document.querySelector<HTMLElement>('#run-output');
  const status = document.querySelector<HTMLElement>('#run-status');
  if (!button || !panel || !output || !status) return;
  button.disabled = true;
  const run = ++runNumber;
  status.className = 'run-status';
  status.textContent = 'Đang biên dịch và chạy…';
  output.className = 'run-output empty-output';
  output.textContent = 'Đang chờ Desktop…';
  // Commands can fail on the first tick, before Desktop answers; their lines wait and follow Desktop's output.
  Object.assign(runWatch, { pending: true, queued: false, failed: 0, waitingForDesktop: true, early: [] });
  // The console sits under the map; bring it into view so the result is seen without scrolling.
  panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  try {
    const response = await fetch(`${DESKTOP_URL}/run`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        serverUrl: socketBase,
        matchId: arenaMatchId,
        token: arenaToken,
        projectDirectory: document.querySelector<HTMLInputElement>('#project-folder')?.value.trim() ?? '',
        clearMain: document.querySelector<HTMLInputElement>('#clear-main')?.checked ?? false,
      }),
    });
    const result = await response.json() as { ok: boolean; output: string };
    // The player has gone to another match meanwhile.
    if (run !== runNumber) return;
    status.classList.add(result.ok ? 'ok' : 'error');
    status.textContent = `${result.ok ? 'Đang chạy lệnh' : 'Có lỗi, xem chi tiết bên dưới'} · ${new Date().toLocaleTimeString('vi-VN')}`;
    output.textContent = result.output;
    output.className = `run-output${result.ok ? '' : ' error'}`;
    runWatch.waitingForDesktop = false;
    runWatch.pending = result.ok;
    runWatch.early.forEach((line) => consoleLine(line.text, line.ok ? 'done' : 'error'));
    if (!output.textContent) {
      output.className = 'run-output empty-output';
      output.textContent = result.ok ? 'Đang chờ lệnh tới lượt…' : 'Bot dừng mà không báo lỗi.';
    }
    if (result.ok && runWatch.failed > 0) {
      status.className = 'run-status error';
      status.textContent = 'Có lệnh bị từ chối, xem bên dưới';
    }
  } catch {
    if (run !== runNumber) return;
    Object.assign(runWatch, { pending: false, waitingForDesktop: false });
    status.classList.add('error');
    status.textContent = 'Không kết nối được Desktop.';
    output.className = 'run-output error';
    output.textContent = 'Chạy start.bat (Ubuntu: start.sh) trong thư mục game trên máy này, chờ dòng "Desktop đã sẵn sàng" rồi bấm ▶ Chạy lại.';
  } finally {
    button.disabled = false;
  }
}

/**
 * Adds a line to the run console and keeps the newest line in view; the same line right after itself becomes ×n.
 */
function consoleLine(text: string, kind: 'error' | 'done'): void {
  const output = document.querySelector<HTMLElement>('#run-output');
  if (!output) return;
  if (output.classList.contains('empty-output')) {
    output.classList.remove('empty-output');
    output.textContent = '';
  }
  const last = output.lastElementChild as HTMLElement | null;
  if (last?.dataset.text === text) {
    const count = Number(last.dataset.count ?? '1') + 1;
    last.dataset.count = String(count);
    last.textContent = `${text} ×${count}`;
  } else {
    const line = document.createElement('span');
    line.className = `console-line ${kind}`;
    line.dataset.text = text;
    line.textContent = text;
    if (output.textContent) output.append('\n');
    output.append(line);
  }
  output.scrollTop = output.scrollHeight;
}

/** Follows the last run: one line for each of the viewer's commands that ran or failed, then the final status. */
function followRun(
  events: readonly GameEvent[], rejections: readonly CommandRejection[], queues: Record<string, QueuedCommand[]>,
): void {
  if (!runWatch.pending) return;
  const status = document.querySelector<HTMLElement>('#run-status');
  const lines = [
    ...events.filter((event) => event.actorTeamId === viewerTeamId && isPlayerCommand(event.action))
      .map((event) => ({ text: eventLine(event, kindOf), ok: true })),
    ...rejections.map((rejection) => ({ text: rejectionLine(rejection, kindOf), ok: false })),
  ];
  for (const line of lines) {
    if (!line.ok) runWatch.failed++;
    if (runWatch.waitingForDesktop) {
      runWatch.early.push(line);
      continue;
    }
    consoleLine(line.text, line.ok ? 'done' : 'error');
    if (!line.ok && status) {
      status.className = 'run-status error';
      status.textContent = 'Có lệnh bị từ chối, xem bên dưới';
    }
  }
  if (hasPending(queues)) {
    runWatch.queued = true;
  } else if (runWatch.queued && !runWatch.waitingForDesktop) {
    runWatch.pending = false;
    if (status && runWatch.failed === 0) {
      status.className = 'run-status ok';
      status.textContent = 'Mọi lệnh đã chạy xong';
    }
  }
}

/** Players see their faction's torchlight; a spectator sees everything unless a team is picked. */
function drawBoard(message: StateUpdatedMessage): void {
  lastStateAt = performance.now();
  const team = viewerTeamId ?? message.watchTeamId ?? spectatorView;
  let state = message.state;
  let fog: Fog | null = null;
  if (message.vision && team) {
    // A player's light comes from the server, which knows the buildings the player has not seen.
    const known = message.lit && team === (message.viewerTeamId ?? message.watchTeamId)
      ? litFromRuns(message.lit, state.mapWidth, state.mapHeight) : undefined;
    const view = applyVision(state, team, message.vision, known);
    ({ state, fog } = fogMemory.merge(view.state, view.lit, team));
  }
  battleScene.updateSnapshot(state, {
    viewerTeamId, queues: latestQueues, speed: message.speed, moveTicks: message.moveTicks, fog, vision: message.vision,
    hiddenCells: message.tutorial?.hiddenCells ?? [],
  });
}

/** The torchlight picker shows only to spectators of a match with torchlight. */
function updateVisionSelect(message: StateUpdatedMessage): void {
  const picker = document.querySelector<HTMLElement>('#vision-view');
  const select = document.querySelector<HTMLSelectElement>('#vision-select');
  if (!picker || !select) return;
  const show = viewerTeamId === null && !message.watchTeamId && Boolean(message.vision);
  picker.classList.toggle('hidden', !show);
  if (!show) return;
  const options = `<option value="">Toàn bản đồ</option>${message.state.teams
    .filter((team) => team.id !== 'NEUTRAL')
    .map((team) => `<option value="${escapeHtml(team.id)}">${escapeHtml(team.displayName)}</option>`).join('')}`;
  if (select.dataset.options !== options) {
    select.dataset.options = options;
    select.innerHTML = options;
  }
  select.value = spectatorView;
}

async function api<T>(path: string, init: RequestInit = {}, authenticated = true): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Content-Type', 'application/json');
  if (authenticated && sessionToken) headers.set('Authorization', `Bearer ${sessionToken}`);
  const response = await fetch(`${httpBase}${path}`, { ...init, headers });
  if (!response.ok) {
    const body = await response.json().catch(() => ({})) as { code?: string; message?: string };
    throw new ApiError(body.code ?? 'REQUEST_FAILED', body.message ?? `HTTP ${response.status}`);
  }
  return response.json() as Promise<T>;
}

function receiveState(message: StateUpdatedMessage): void {
  const flying = new Set(message.state.projectiles.map((shot) => shot.id));
  const landed = latestState?.matchId === message.state.matchId
    ? latestState.projectiles.filter((shot) => shot.splash?.length && !flying.has(shot.id)).map((shot) => shot.splash!) : [];
  latestState = message.state;
  latestQueues = message.queues ?? {};
  for (const [id, kind] of entityKinds(message.state)) knownKinds.set(id, kind);
  // The server knows which team this connection plays for; the forces and queue panels follow it.
  viewerTeamId = message.viewerTeamId ?? null;
  latestMessage = message;
  document.querySelector('#run-code')?.classList.toggle('hidden', viewerTeamId === null);
  document.querySelector('#run-panel')?.classList.toggle('hidden', viewerTeamId === null);
  updateVisionSelect(message);
  drawBoard(message);
  const newRejections = (message.rejections ?? []).filter((rejection) => !seenRejections.has(rejection.commandId));
  newRejections.forEach((rejection) => seenRejections.add(rejection.commandId));
  battleScene.markRejected(newRejections.map((rejection) => rejection.subjectId));
  battleScene.explodeAt(message.explosions ?? []);
  battleScene.splashAt(landed);
  if (message.defeatedTeamId) showDefeat();
  if (viewerTeamId) followRun(message.events ?? [], newRejections, latestQueues);
  const speedSelect = document.querySelector<HTMLSelectElement>('#speed-select');
  if (speedSelect && message.speed && document.activeElement !== speedSelect) speedSelect.value = String(message.speed);
  if (message.maxUnitsPerTeam !== undefined) maxUnitsPerTeam = message.maxUnitsPerTeam;
  if (message.costs) costs = message.costs;
  if (selectedSubjectId && !subjectExists(message.state, selectedSubjectId)) selectedSubjectId = null;
  updatePanel(message.state);
  showTutorial(message.tutorial ?? null);
  showBotControls(message.botMatch ?? null, message.speed);
}

/** Starts this browser's tutorial, or continues it unless `restart` is set; no account is needed. */
async function startTutorial(restart: boolean): Promise<void> {
  const saved = JSON.parse(window.localStorage.getItem(TUTORIAL_KEY) ?? '{}') as Partial<TutorialStart>;
  try {
    const started = await api<TutorialStart>('/api/tutorial', {
      method: 'POST',
      body: JSON.stringify({ matchId: saved.matchId ?? null, token: saved.token ?? null, restart }),
    }, false);
    window.localStorage.setItem(TUTORIAL_KEY, JSON.stringify({ matchId: started.matchId, token: started.token }));
    // A new tutorial introduces every call again.
    if (!started.resumed) window.localStorage.removeItem(INTRODUCED_KEY);
    tutorialMode = true;
    startMatch(started.matchId, started.token);
    setText('#arena-title', 'Màn hướng dẫn');
  } catch {
    window.alert('Không mở được màn hướng dẫn. Kiểm tra server trên máy này đã chạy chưa.');
  }
}

/**
 * Continues this browser's match against the computer when it is of the chosen level and not over; otherwise starts
 * a new one. No account is needed.
 */
async function startBotMatch(difficulty: BotDifficulty, restart = false): Promise<void> {
  const saved = JSON.parse(window.localStorage.getItem(BOT_KEY) ?? '{}') as Partial<TutorialStart> & { difficulty?: BotDifficulty };
  const changed = saved.difficulty !== undefined && saved.difficulty !== difficulty;
  if (changed && saved.matchId && !window.confirm('Ván đang chơi ở mức khác sẽ bị bỏ. Bắt đầu ván mới?')) return;
  try {
    const started = await api<TutorialStart>('/api/bot-match', {
      method: 'POST',
      body: JSON.stringify({
        matchId: saved.matchId ?? null, token: saved.token ?? null, difficulty, restart: restart || changed || botOver(saved.matchId),
      }),
    }, false);
    window.localStorage.setItem(BOT_KEY, JSON.stringify({ matchId: started.matchId, token: started.token, difficulty }));
    tutorialMode = false;
    startMatch(started.matchId, started.token);
    setText('#arena-title', 'Đánh với bot');
  } catch {
    window.alert('Không mở được trận đánh với bot. Kiểm tra server trên máy này đã chạy chưa.');
  }
}

/** The match this page last showed has ended, so pressing a level again starts a new one. */
function botOver(matchId: string | undefined): boolean {
  return latestState !== null && latestState.matchId === matchId && latestState.status === 'FINISHED';
}

/** Owner only. */
async function pauseLobbyMatch(paused: boolean): Promise<void> {
  try {
    await api<{ paused: boolean }>(`/api/lobbies/${encodeURIComponent(arenaMatchId)}/pause`, {
      method: 'POST',
      body: JSON.stringify({ paused }),
    });
  } catch (error) {
    window.alert(errorMessage(error));
  }
}

function sendSetting(setting: Record<string, unknown>): void {
  gameSocket?.send({ ...setting, matchId: arenaMatchId, commandId: `setting-${Date.now()}-${++tutorialCommand}` });
}

/** Pause, speed and new-match buttons of a match against the computer. */
function showBotControls(view: BotMatchView | null, speed: number | undefined): void {
  botMatch = view;
  // In a match from a lobby only its owner sets the pace.
  const owner = currentLobby?.matchCode === arenaMatchId && currentLobby.owner;
  for (const id of ['#toggle-pause', '#bot-speed']) document.querySelector(id)?.classList.toggle('hidden', !view || !(view.solo || owner));
  document.querySelector('#restart-bot')?.classList.toggle('hidden', !view?.solo);
  if (!view) return;
  const pause = document.querySelector<HTMLElement>('#toggle-pause');
  if (pause) {
    pause.textContent = view.paused ? (latestState?.simulationTick || latestState?.eventSequence ? '▶ Tiếp tục' : '▶ Bắt đầu') : '⏸ Tạm dừng';
    pause.classList.toggle('run-button', view.paused);
  }
  const select = document.querySelector<HTMLSelectElement>('#bot-speed-select');
  if (select && speed && document.activeElement !== select) select.value = String(speed);
}

/** Leaves the arena: back to the lobby, or to the sign-in page when the tutorial was played without an account. */
function leaveArena(): void {
  const wasTutorial = tutorialMode;
  tutorialMode = false;
  document.body.classList.remove('tutorial-mode', 'tutorial-open');
  clearConsole();
  if ((wasTutorial || botMatch) && !currentAccount) {
    gameSocket?.disconnect();
    game?.destroy(true);
    game = null;
    setConnection('idle');
    showBotControls(null, undefined);
    showScreen('auth');
    return;
  }
  showBotControls(null, undefined);
  showDashboard();
}

/** Floating card, camera frame, arrow and highlights of the current tutorial step. */
function showTutorial(view: TutorialView | null): void {
  const card = document.querySelector<HTMLElement>('#tutorial-card');
  const wasOpen = document.body.classList.contains('tutorial-open');
  tutorialView = view;
  if (!card) return;
  card.classList.toggle('hidden', !view);
  // The card is a column beside the page; the board needs a new size once the page moves aside.
  if (document.body.classList.toggle('tutorial-open', Boolean(view)) !== wasOpen) window.dispatchEvent(new Event('resize'));
  if (!view) {
    watchChecks(null);
    return;
  }
  const guide = new Map(GUIDE_SECTIONS.flatMap((section) => section.entries)
    .filter((entry) => entry.key)
    .map((entry) => [entry.key!, entry.syntax] as [string, string]));
  watchChecks(view);
  document.querySelectorAll('.tutorial-pulse').forEach((element) => {
    if (!view.waiting || !view.ui.includes(element.id)) element.classList.remove('tutorial-pulse');
  });
  if (view.waiting) view.ui.forEach((id) => document.getElementById(id)?.classList.add('tutorial-pulse'));
  const html = tutorialCardHtml(view, guide, tutorialChecks);
  if (card.dataset.html !== html) {
    card.dataset.html = html;
    card.innerHTML = html;
  }
  if (!sameArea(tutorialArea, view.view)) {
    const first = tutorialArea === undefined;
    tutorialArea = view.view;
    if (view.view) battleScene.focusArea(view.view, !first);
    else if (!first) battleScene.resetZoom();
  }
  battleScene.setTutorialMarks(view.finished ? null : view.arrow, view.finished ? [] : view.highlight);
  if (view.waiting && !view.finished && introducedStep !== `${arenaMatchId}:${view.id}`) {
    introducedStep = `${arenaMatchId}:${view.id}`;
    const seen = new Set(JSON.parse(window.localStorage.getItem(INTRODUCED_KEY) ?? '[]') as string[]);
    const fresh = newGuideKeys(view.guide, seen);
    if (fresh.length) void introduceCalls(fresh);
  }
}

/**
 * Introduces calls the player meets for the first time like a film scene: the screen darkens between letterbox
 * bars, the guide opens at each call in turn and a light closes in on it with a caption, until "Đã hiểu".
 */
async function introduceCalls(keys: string[]): Promise<void> {
  if (introRunning) return;
  introRunning = true;
  await boardSettled();
  const panel = document.querySelector<HTMLElement>('#guide-panel');
  const guideWasOpen = panel ? !panel.classList.contains('hidden') : false;
  if (!guideWasOpen) document.querySelector<HTMLButtonElement>('#toggle-guide')?.click();
  const stage = document.createElement('div');
  stage.className = 'intro-stage';
  stage.innerHTML = '<div class="intro-bar top"></div><div class="intro-bar bottom"></div><div class="intro-light"></div>'
    + '<div class="intro-caption" role="dialog" aria-live="assertive"></div>';
  document.body.append(stage);
  const light = stage.querySelector<HTMLElement>('.intro-light')!;
  const caption = stage.querySelector<HTMLElement>('.intro-caption')!;
  const entries = new Map(GUIDE_SECTIONS.flatMap((section) => section.entries).filter((entry) => entry.key)
    .map((entry) => [entry.key!, entry]));
  const seen = new Set(JSON.parse(window.localStorage.getItem(INTRODUCED_KEY) ?? '[]') as string[]);
  await nextFrame();
  stage.classList.add('playing');
  for (const [index, key] of keys.entries()) {
    const row = document.querySelector<HTMLElement>(`[data-guide-entry="${CSS.escape(key)}"]`);
    const entry = entries.get(key);
    if (!row || !entry) continue;
    row.scrollIntoView({ block: 'center' });
    // The light starts over the whole screen and closes in on the call.
    light.classList.remove('focused');
    Object.assign(light.style, { left: '0px', top: '0px', width: `${window.innerWidth}px`, height: `${window.innerHeight}px` });
    caption.classList.remove('shown');
    await wait(index === 0 ? 450 : 150);
    const box = row.getBoundingClientRect();
    Object.assign(light.style, {
      left: `${box.left - 8}px`, top: `${box.top - 6}px`, width: `${box.width + 16}px`, height: `${box.height + 12}px`,
    });
    light.classList.add('focused');
    caption.innerHTML = `<p class="intro-label">LỆNH MỚI${keys.length > 1 ? ` · ${index + 1}/${keys.length}` : ''}</p>`
      + `<code>${escapeHtml(entry.syntax)}</code><p>${escapeHtml(entry.purpose)}</p>`
      + `${entry.condition ? `<p class="intro-condition">${escapeHtml(entry.condition)}</p>` : ''}`
      + '<p class="intro-tip">Lệnh này luôn có trong bảng Hướng dẫn ở góc trên bên phải.</p>'
      + '<button type="button" class="intro-ok">Đã hiểu</button>';
    const captionTop = Math.min(window.innerHeight - 260, box.bottom + 18);
    Object.assign(caption.style, { left: `${Math.max(16, box.left - 470)}px`, top: `${Math.max(16, captionTop)}px` });
    await wait(700);
    caption.classList.add('shown');
    await new Promise<void>((resolve) => caption.querySelector('.intro-ok')?.addEventListener('click', () => resolve(), { once: true }));
    seen.add(key);
    window.localStorage.setItem(INTRODUCED_KEY, JSON.stringify([...seen]));
  }
  stage.classList.remove('playing');
  await wait(400);
  stage.remove();
  if (!guideWasOpen) document.querySelector<HTMLButtonElement>('#toggle-guide')?.click();
  introRunning = false;
}

/**
 * Waits until the last run has played out on the board: no state for a while, no moving units, shots or camera,
 * then a moment more to read the run output. Gives up after a while, since enemies may keep walking.
 */
async function boardSettled(): Promise<void> {
  const QUIET_MS = 700;
  const READ_MS = 900;
  const LIMIT_MS = 12_000;
  const start = performance.now();
  await wait(QUIET_MS);
  while (performance.now() - start < LIMIT_MS
    && (performance.now() - lastStateAt < QUIET_MS || !battleScene.isSettled())) {
    await wait(150);
  }
  await wait(READ_MS);
}

function wait(ms: number): Promise<void> {
  return new Promise((resolve) => window.setTimeout(resolve, ms));
}

function nextFrame(): Promise<void> {
  return new Promise((resolve) => window.requestAnimationFrame(() => resolve()));
}

/** Asks Desktop every two seconds whether it runs, while the step waits on that check. */
function watchChecks(view: TutorialView | null): void {
  const needed = Boolean(view?.waiting && view.checks.includes('desktop'));
  if (!needed) {
    if (checkTimer !== null) window.clearInterval(checkTimer);
    checkTimer = null;
    return;
  }
  if (checkTimer !== null) return;
  const check = async () => {
    const running = await fetch(`${DESKTOP_URL}/status`).then((response) => response.ok).catch(() => false);
    if (tutorialChecks.desktop === running) return;
    tutorialChecks.desktop = running;
    showTutorial(tutorialView);
  };
  void check();
  checkTimer = window.setInterval(() => void check(), 2000);
}

async function tutorialAction(target: HTMLElement): Promise<void> {
  const guideKey = target.closest<HTMLElement>('[data-guide-key]')?.dataset.guideKey;
  if (guideKey) return showGuideEntry(guideKey);
  const action = target.closest<HTMLElement>('[data-tutorial]')?.dataset.tutorial;
  const copyText = target.closest<HTMLElement>('[data-copy]')?.dataset.copy ?? tutorialView?.example;
  if (action === 'copy' && copyText) {
    await navigator.clipboard?.writeText(copyText).catch(() => undefined);
    target.textContent = 'Đã chép';
  } else if (action === 'continue' || action === 'retry') {
    gameSocket?.send({
      type: action === 'continue' ? 'TUTORIAL_CONTINUE' : 'TUTORIAL_RETRY',
      matchId: arenaMatchId,
      commandId: `tutorial-${Date.now()}-${++tutorialCommand}`,
    });
  } else if (action === 'restart') {
    await startTutorial(true);
  } else if (action === 'leave') {
    leaveArena();
  }
}

/** Opens the guide panel at one call and makes it blink, so the player learns where to look it up later. */
function showGuideEntry(key: string): void {
  const panel = document.querySelector<HTMLElement>('#guide-panel');
  if (panel?.classList.contains('hidden')) document.querySelector<HTMLButtonElement>('#toggle-guide')?.click();
  const row = document.querySelector<HTMLElement>(`[data-guide-entry="${CSS.escape(key)}"]`);
  if (!row) return;
  row.scrollIntoView({ behavior: 'smooth', block: 'center' });
  row.classList.remove('guide-flash');
  void row.offsetWidth;
  row.classList.add('guide-flash');
}

/** Only the viewer's own units, headquarters and buildings open their queue; anything else closes it. */
function selectSubject(id: string | null): void {
  const state = latestState;
  selectedSubjectId = id && state && ownerOf(state, id) === viewerTeamId ? id : null;
  battleScene.setSelected(selectedSubjectId);
  if (state) updatePanel(state);
}

function ownerOf(state: MatchState, id: string): string | null {
  return state.units.find((item) => item.id === id)?.teamId
    ?? state.headquarters.find((item) => item.id === id)?.teamId
    ?? state.buildings.find((item) => item.id === id)?.teamId
    ?? null;
}

function subjectExists(state: MatchState, id: string): boolean {
  return state.units.some((item) => item.id === id && item.hp > 0)
    || state.headquarters.some((item) => item.id === id && item.hp > 0)
    || state.buildings.some((item) => item.id === id && item.hp > 0);
}

function renderQueuePanel(): void {
  const panel = document.querySelector<HTMLElement>('#queue-panel');
  const forces = document.querySelector<HTMLElement>('#forces');
  if (!panel || !forces) return;
  const open = selectedSubjectId !== null;
  panel.classList.toggle('hidden', !open);
  forces.classList.toggle('hidden', open);
  setText('#side-label', open ? 'HÀNG CHỜ LỆNH' : 'LỰC LƯỢNG');
  if (!selectedSubjectId) return;
  const queue = latestQueues[selectedSubjectId] ?? [];
  const items = queue.length
    ? queue.map((command, index) => `<li><span class="queue-index">${index + 1}</span>${escapeHtml(commandLabel(command))}</li>`).join('')
    : '<li class="empty">Không có lệnh đang chờ.</li>';
  panel.innerHTML = `<div class="queue-head"><strong>${escapeHtml(selectedSubjectId)}</strong><small>${queue.length} lệnh · mỗi nhịp chạy một lệnh</small></div><ol class="queue-list">${items}</ol><div class="queue-actions"><button id="clear-queue" class="danger-button" type="button" ${queue.length ? '' : 'disabled'}>Xóa toàn bộ lệnh</button><button id="close-queue" class="quiet-button" type="button">Quay lại lực lượng</button></div>`;
}

document.querySelector('#queue-panel')?.addEventListener('click', (event) => {
  const target = event.target as HTMLElement;
  if (target.id === 'close-queue') selectSubject(null);
  if (target.id === 'clear-queue' && selectedSubjectId && latestState) {
    gameSocket?.send({ type: 'CLEAR_QUEUE', matchId: latestState.matchId, commandId: crypto.randomUUID(), subjectId: selectedSubjectId });
  }
});

function updatePanel(state: MatchState): void {
  const finished = state.status === 'FINISHED';
  setText('#match-status', finished ? 'Đã kết thúc' : botMatch?.paused ? 'Tạm dừng' : botMatch?.collapse ? 'Sụp đổ: hết mỏ, công trình đổ, cả bản đồ sáng' : 'Đang diễn ra');
  setText('#revision', String(state.revision));
  setText('#winner', state.winnerTeamId ?? '—');
  setText('#tick', String(state.simulationTick));
  const banner = document.querySelector<HTMLElement>('#result-banner');
  if (banner) { banner.classList.toggle('hidden', !finished); banner.textContent = !state.winnerTeamId ? 'Trận đã kết thúc' : botMatch?.solo ? (state.winnerTeamId === viewerTeamId ? 'Bạn đã thắng bot!' : 'Bot đã thắng ván này') : `Đội ${state.winnerTeamId} thắng trận`; }
  renderQueuePanel();
  const forces = document.querySelector<HTMLElement>('#forces');
  const resources = document.querySelector<HTMLElement>('#resources');
  if (!forces || !resources) return;
  const team = state.teams.find((item) => item.id === viewerTeamId);
  forces.classList.toggle('empty', !team);
  resources.classList.toggle('empty', !team);
  if (!team) {
    forces.textContent = 'Bạn không thuộc đội nào trong trận này.';
    resources.textContent = 'Chỉ người chơi trong đội mới thấy tài nguyên của đội.';
    setText('#unit-count', '');
    return;
  }
  const color = safeColor(team.color);
  const stock = { WOOD: team.wood ?? 0, MEAT: team.meat ?? 0, SULFUR: team.sulfur ?? 0 };
  resources.innerHTML = (['WOOD', 'MEAT', 'SULFUR'] as const).map((kind) => entityRow(kind, color, stock[kind])).join('');
  const units = state.units.filter((unit) => unit.teamId === team.id && unit.hp > 0);
  setText('#unit-count', maxUnitsPerTeam ? `${units.length} / ${maxUnitsPerTeam} quân` : `${units.length} quân`);
  const buildings = state.buildings.filter((building) => building.teamId === team.id && building.hp > 0);
  const headquarters = state.headquarters.filter((hq) => hq.teamId === team.id && hq.hp > 0).length;
  forces.innerHTML = (['WORKER', 'MELEE', 'RANGED', 'SIEGE'] as const)
    .map((kind) => entityRow(kind, color, units.filter((unit) => unit.type === kind).length))
    .join('')
    + '<p class="panel-label forces-subhead">CÔNG TRÌNH</p>'
    + entityRow('HQ', color, headquarters)
    + (['BARRACKS', 'TOWER', 'WALL', 'BRIDGE', 'MINE', 'TORCH'] as const)
      .map((kind) => entityRow(kind, color, buildings.filter((building) => building.type === kind).length))
      .join('');
}

/** Model, Vietnamese name with the English one beside it, its price under it, and a count on the right. */
function entityRow(kind: ModelKind, color: string, count: number): string {
  const name = ENTITY_NAMES[kind] ?? { vi: kind, en: kind };
  const parts = costParts(costs[kind]);
  const price = parts.length
    ? `<span class="entity-price" title="Giá">${parts.map((part) => `<span><img src="${modelDataUrl(part.kind, PALETTE.info)}" alt="${escapeHtml(ENTITY_NAMES[part.kind]?.vi ?? part.kind)}" width="16" height="16">${part.amount}</span>`).join('')}</span>`
    : '';
  return `<div class="entity-row"><img src="${modelDataUrl(kind, color)}" alt="" width="34" height="34"><span><strong>${escapeHtml(name.vi)}</strong> <small>(${escapeHtml(name.en)})</small>${price}</span><b>${count}</b></div>`;
}

function setConnection(status: ConnectionStatus | 'idle'): void {
  const connection = document.querySelector<HTMLElement>('#connection');
  if (!connection) return;
  connection.className = `connection ${status === 'idle' ? '' : status}`;
  setText('#connection-label', status === 'online' ? 'Đang trực tuyến' : status === 'connecting' ? 'Đang kết nối' : status === 'offline' ? 'Mất kết nối' : 'Chưa vào trận');
}

function showScreen(id: string): void {
  ['auth', 'dashboard', 'create-panel', 'find-panel', 'waiting-room', 'arena'].forEach((screen) => document.querySelector(`#${screen}`)?.classList.toggle('hidden', screen !== id));
}

function stopLobbyPoll(): void {
  if (lobbyPoll !== null) window.clearInterval(lobbyPoll);
  lobbyPoll = null;
}

function logout(): void {
  stopLobbyPoll();
  gameSocket?.disconnect();
  game?.destroy(true);
  game = null;
  clearSession();
  document.querySelector('#account-chip')?.classList.add('hidden');
  document.querySelector('#logout')?.classList.add('hidden');
  showScreen('auth');
  setConnection('idle');
}

function clearSession(): void {
  sessionToken = '';
  currentAccount = null;
  currentLobby = null;
  window.localStorage.removeItem('acw-session');
}

function setMessage(name: string, value: string, error = false): void {
  const element = document.querySelector<HTMLElement>(`[data-message="${name}"]`);
  if (!element) return;
  element.textContent = value;
  element.classList.toggle('error', error);
}

function errorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) return 'Không thể kết nối máy chủ.';
  const messages: Record<string, string> = {
    USERNAME_TAKEN: 'Username này đã được sử dụng.',
    INVALID_CREDENTIALS: 'Username hoặc password không đúng.',
    INVALID_SESSION: 'Phiên đăng nhập đã hết hạn.',
    TEAM_FULL: 'Đội này đã đủ người.',
    MATCH_NOT_FOUND: 'Không tìm thấy mã trận.',
    TEAM_NOT_FOUND: 'Không tìm thấy đội này trong trận.',
    MATCH_ALREADY_STARTED: 'Trận đã bắt đầu, không thể đổi vị trí.',
    NOT_MATCH_OWNER: 'Chỉ chủ phòng mới làm được việc này.',
    MATCH_NOT_STARTED: 'Trận chưa bắt đầu.',
    TOO_MANY_REQUESTS: 'Bạn thao tác quá nhanh, chờ một lúc rồi thử lại.',
    SPECTATOR_NOT_FOUND: 'Người này không còn ở ghế khán giả.',
    NOT_ENOUGH_TEAMS: 'Cần ít nhất hai đội có người chơi hoặc bot.',
    TEAM_HAS_BOT: 'Đội này đang do bot điều khiển.',
    TEAM_HAS_PLAYERS: 'Đội này đã có người chơi.',
    INVALID_SPEED: 'Tốc độ phải từ 1 đến 8 lệnh mỗi giây.',
  };
  return messages[error.code] ?? error.message;
}

function setText(selector: string, value: string): void {
  const element = document.querySelector<HTMLElement>(selector);
  if (element) element.textContent = value;
}

function escapeHtml(value: string): string {
  return value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}

function safeColor(value: string): string {
  return /^#[0-9a-fA-F]{6}$/.test(value) ? value : '#64748b';
}

class ApiError extends Error {
  constructor(readonly code: string, message: string) {
    super(message);
  }
}
