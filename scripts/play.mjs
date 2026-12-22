// Prepares and starts the offline game: JDK, Maven, web page, server, Desktop, browser and IDE.
// Started by start.bat on Windows and start.sh on Linux. Options: --fresh, --ide, --no-open.
import { spawn, spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import fs from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import { createInterface } from 'node:readline/promises';
import { fileURLToPath } from 'node:url';

const options = new Set(process.argv.slice(2));
const unknown = [...options].filter((option) => !['--fresh', '--ide', '--no-open'].includes(option));
const realRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const tools = path.join(realRoot, '.tools');
const logs = path.join(tools, 'logs');
const windows = process.platform === 'win32';
const script = windows ? 'start.bat' : 'start.sh';
const exe = (name) => (windows ? `${name}.exe` : name);
const pathFolders = (process.env.PATH ?? '').split(path.delimiter).map((folder) => folder.replaceAll('"', '')).filter(Boolean);
const system32 = path.join(process.env.SystemRoot ?? 'C:\\Windows', 'System32');
const cmd = process.env.ComSpec ?? path.join(system32, 'cmd.exe');
const DESKTOP_URL = 'http://127.0.0.1:17321/status';
const PORTS = [8080, 8081, 8082, 8090, 18080, 28080];
const ADOPTIUM = 'https://github.com/adoptium/temurin21-binaries/releases/download';
const JDKS = {
  'win32-x64': {
    url: `${ADOPTIUM}/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip`,
    sha256: 'bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2',
  },
  'win32-arm64': {
    url: `${ADOPTIUM}/jdk-21.0.12.1%2B1/OpenJDK21U-jdk_aarch64_windows_hotspot_21.0.12.1_1.zip`,
    sha256: 'ccf2e51f527d542a70ba5794a600d3aac04b4e967950e227834c7566cb1bec7b',
  },
  'linux-x64': {
    url: `${ADOPTIUM}/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz`,
    sha256: 'bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e',
  },
  'linux-arm64': {
    url: `${ADOPTIUM}/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_aarch64_linux_hotspot_21.0.13.1_2.tar.gz`,
    sha256: '8c72816a6b308842d5ed1f13e5826b69c567da4784f7238d7e800efa71fe54b1',
  },
};

/** A problem the player can act on; shown without a stack trace. */
class PlayError extends Error {}

const children = [];
let drive = null;
let stopping = false;
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const say = (text) => console.log(`\n▶ ${text}`);

// ---------------------------------------------------------------- commands

/** Runs a command with its output in a log file; returns the log when it fails, null when it succeeds. */
async function logged(name, command, args, settings = {}) {
  const file = path.join(logs, `${name}.log`);
  const output = fs.openSync(file, 'w');
  const startedAt = Date.now();
  const timer = setInterval(() => {
    console.log(`  ... vẫn đang chạy (${Math.round((Date.now() - startedAt) / 1000)} giây)`);
  }, 20_000);
  try {
    const code = await new Promise((resolve, reject) => {
      const child = spawn(command, args, { ...settings, stdio: ['ignore', output, output] });
      child.on('error', reject);
      child.on('exit', resolve);
    });
    return code === 0 ? null : fs.readFileSync(file, 'utf8') || `Mã lỗi ${code}`;
  } finally {
    clearInterval(timer);
    fs.closeSync(output);
  }
}

function failure(title, log, name) {
  const hints = [
    [/PKIX path|certificate|SELF_SIGNED/i, 'Mạng hoặc phần mềm diệt virus đang chen vào kết nối HTTPS. Thử mạng khác (ví dụ 4G).'],
    [/UnknownHost|ENOTFOUND|ETIMEDOUT|ECONNRESET|timed out|Connection reset/i, 'Không tải được thư viện. Kiểm tra Internet rồi chạy lại.'],
    [/already in use|locked by another process/i, 'Dữ liệu game đang được một server khác dùng. Đóng cửa sổ game cũ rồi chạy lại.'],
    [/EPERM|EBUSY|EACCES|Access is denied|being used by another process/i, 'Một tệp đang bị khóa. Đóng các cửa sổ game cũ; nếu vẫn lỗi, kiểm tra phần mềm diệt virus.'],
    [/ENOSPC|not enough space/i, 'Ổ đĩa đã đầy.'],
  ];
  const hint = hints.find(([pattern]) => pattern.test(log))?.[1];
  const tail = log.trimEnd().split(/\r?\n/).slice(-25).join('\n');
  return new PlayError(`${tail}\n\n✗ ${title}${hint ? `\n  ${hint}` : ''}\n  Log đầy đủ: ${path.join(logs, `${name}.log`)}`);
}

/** curl uses the certificates and proxy of the system; the path is relative because curl and tar break on Vietnamese letters. */
function download(url, name) {
  const file = path.join(tools, name);
  const curl = ['-fL', '--retry', '3', '-o', name, url];
  const system = path.join(system32, 'curl.exe');
  const commands = windows ? [[system, curl], [system, ['--ssl-no-revoke', ...curl]]] : [['curl', curl], ['wget', ['-O', name, url]]];
  for (const [command, args] of commands) {
    const result = spawnSync(command, args, { cwd: tools, stdio: 'inherit' });
    if (result.status === 0) return file;
  }
  fs.rmSync(file, { force: true });
  throw new PlayError(`✗ Không tải được ${url}\n  Kiểm tra Internet rồi chạy lại.`);
}

/** An antivirus scan can hold new files for a moment, so a refused rename is tried again. */
async function rename(from, to) {
  for (let attempt = 1; ; attempt++) {
    try {
      fs.renameSync(from, to);
      return;
    } catch (error) {
      if (attempt === 10) throw error;
      await sleep(1000);
    }
  }
}

// ---------------------------------------------------------------- project path

/** On Windows Java and Maven cannot start from a path with Vietnamese letters, so such a project gets a drive letter. */
function plainRoot() {
  if (!windows || /^[A-Za-z]:[A-Za-z0-9 _.\-()\\]+$/.test(realRoot)) return realRoot;
  const real = fs.realpathSync.native(realRoot).toLowerCase();
  for (const letter of 'ZYXWVUTSRQPONMLKJIHG') {
    const root = `${letter}:\\`;
    if (fs.existsSync(root)) {
      let target = '';
      try {
        target = fs.realpathSync.native(root).toLowerCase();
      } catch { /* A drive that cannot be read is not ours. */ }
      if (target === real) return root;
      continue;
    }
    const result = spawnSync(path.join(system32, 'subst.exe'), [`${letter}:`, realRoot]);
    if (result.status === 0 && fs.existsSync(path.join(root, 'pom.xml'))) {
      drive = `${letter}:`;
      console.log(`  Đường dẫn game có ký tự đặc biệt nên game chạy qua ổ ảo ${drive}`);
      return root;
    }
  }
  throw new PlayError('✗ Java không chạy được trong thư mục có dấu tiếng Việt.\n  Chuyển thư mục game sang chỗ khác, ví dụ C:\\ant-colony-wars, rồi chạy lại.');
}

/** Warns about a game folder that OneDrive syncs, or files of the game that were deleted, for example by an antivirus. */
function checkFolder() {
  const synced = [process.env.OneDrive, process.env.OneDriveConsumer, process.env.OneDriveCommercial]
    .filter(Boolean).some((folder) => realRoot.toLowerCase().startsWith(path.resolve(folder).toLowerCase() + path.sep));
  if (windows && synced) {
    console.log('⚠ Thư mục game nằm trong OneDrive: khi đồng bộ, OneDrive có thể khóa hoặc tạm xóa tệp làm game lỗi.');
    console.log('  Nên chuyển thư mục game ra ngoài, ví dụ C:\\ant-colony-wars.');
  }
  if (!fs.existsSync(path.join(realRoot, '.git'))) return;
  const result = spawnSync('git', ['-c', 'core.quotepath=false', 'ls-files', '--deleted'], { cwd: realRoot, encoding: 'utf8' });
  const deleted = result.status === 0 ? result.stdout.split('\n').filter(Boolean) : [];
  if (!deleted.length) return;
  console.log(`⚠ ${deleted.length} tệp của game đã bị xóa, ví dụ ${deleted.slice(0, 3).join(', ')}.`);
  console.log('  Nếu không phải bạn xóa, khôi phục tệp trong phần mềm diệt virus hoặc chạy "git checkout -- ." trong thư mục game.');
}

/** IPv4 addresses of this machine that other machines on the same Wi-Fi can open, without virtual adapters. */
function lanAddresses() {
  return Object.entries(os.networkInterfaces())
    .filter(([name]) => !/virtual|vmware|vethernet|wsl|hyper-v|docker|br-|veth|tailscale|zerotier/i.test(name))
    .flatMap(([, addresses]) => addresses ?? [])
    .filter((address) => address.family === 'IPv4' && !address.internal
      && /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(address.address))
    .map((address) => address.address);
}

// ---------------------------------------------------------------- JDK

/** Version of a usable 64-bit JDK, or 0. Spring Boot 3.5 supports Java up to 25. */
function jdkMajor(home) {
  try {
    const release = fs.readFileSync(path.join(home, 'release'), 'utf8');
    const major = Number(/JAVA_VERSION="(\d+)/.exec(release)?.[1] ?? 0);
    if (major < 21 || major > 25 || /OS_ARCH="(x86|i\d86)"/.test(release)) return 0;
    if (!fs.existsSync(path.join(home, 'bin', exe('javac')))) return 0;
    // The launcher of Windows fails in a folder with Vietnamese letters, so it has to prove itself.
    return spawnSync(path.join(home, 'bin', exe('java')), ['-version']).status === 0 ? major : 0;
  } catch {
    return 0;
  }
}

function subfolders(folder) {
  try {
    return fs.readdirSync(folder).map((name) => path.join(folder, name));
  } catch {
    return [];
  }
}

async function findJdk(root) {
  const programs = process.env.ProgramW6432 ?? process.env.ProgramFiles ?? 'C:\\Program Files';
  const vendors = ['Java', 'Eclipse Adoptium', 'Microsoft', 'Amazon Corretto', 'Zulu', 'BellSoft', 'OpenJDK', 'Semeru'];
  // On Linux /usr/bin/java is a link into the JDK.
  const onPath = pathFolders.filter((folder) => fs.existsSync(path.join(folder, exe('java'))))
    .map((folder) => path.resolve(windows ? folder : path.dirname(fs.realpathSync(path.join(folder, 'java'))), '..'));
  const installed = windows
    ? vendors.flatMap((vendor) => subfolders(path.join(programs, vendor)))
    : ['/usr/lib/jvm', path.join(os.homedir(), '.sdkman', 'candidates', 'java')].flatMap(subfolders);
  const candidates = [
    ...(process.env.JAVA_HOME ? [process.env.JAVA_HOME.replaceAll('"', '')] : []),
    ...onPath,
    ...installed,
    ...subfolders(path.join(os.homedir(), '.jdks')),
    path.join(root, '.tools', 'jdk-21'),
  ];
  let newer = null;
  for (const home of new Set(candidates)) {
    const major = jdkMajor(home);
    if (major === 21) return home;
    if (major > 21) newer ??= home;
  }
  if (newer) return newer;

  const jdk = JDKS[`${process.platform}-${process.arch}`];
  if (!jdk) throw new PlayError('✗ Game cần Windows hoặc Linux 64-bit, và Node.js 64-bit.');
  say('Chưa có JDK 21, đang tải vào thư mục game (khoảng 200 MB, chỉ một lần)');
  const zip = download(jdk.url, 'jdk.download');
  const hash = createHash('sha256');
  for await (const chunk of fs.createReadStream(zip)) hash.update(chunk);
  if (hash.digest('hex') !== jdk.sha256) {
    fs.rmSync(zip, { force: true });
    throw new PlayError('✗ Tệp JDK tải về bị hỏng. Chạy lại để tải lại.');
  }
  const unpacked = path.join(tools, 'jdk-unpack');
  const target = path.join(tools, 'jdk-21');
  for (const folder of [unpacked, target]) fs.rmSync(folder, { recursive: true, force: true });
  fs.mkdirSync(unpacked);
  const tar = spawnSync(windows ? path.join(system32, 'tar.exe') : 'tar', ['-xf', 'jdk.download', '-C', 'jdk-unpack', '--strip-components', '1'], { cwd: tools, stdio: 'inherit' });
  if (tar.status !== 0) throw new PlayError('✗ Không giải nén được JDK. Kiểm tra dung lượng ổ đĩa và phần mềm diệt virus rồi chạy lại.');
  await rename(unpacked, target);
  fs.rmSync(zip, { force: true });
  const home = path.join(root, '.tools', 'jdk-21');
  if (!jdkMajor(home)) throw new PlayError('✗ JDK vừa tải không chạy được. Kiểm tra phần mềm diệt virus rồi chạy lại.');
  return home;
}

// ---------------------------------------------------------------- builds

/** Hash of the named files and folders, so a build runs only when its sources changed. */
function fingerprint(...names) {
  const hash = createHash('sha256');
  const add = (file) => {
    if (fs.statSync(file).isDirectory()) {
      for (const name of fs.readdirSync(file).sort()) add(path.join(file, name));
    } else {
      hash.update(path.relative(realRoot, file)).update('\0').update(fs.readFileSync(file)).update('\0');
    }
  };
  for (const name of names) add(path.join(realRoot, name));
  return hash.digest('hex');
}

const stampFile = path.join(tools, 'stamps.json');
let stamps = {};

function current(name, value, ...outputs) {
  return stamps[name] === value && outputs.every((output) => fs.existsSync(path.join(realRoot, output)));
}

function stamp(name, value) {
  stamps[name] = value;
  fs.writeFileSync(stampFile, JSON.stringify(stamps, null, 2));
}

const SERVER_JAR = 'game-server-0.1.0-SNAPSHOT-exec.jar';
const DESKTOP_LIB = 'game-desktop/target/lib';

function javaFingerprint() {
  const modules = ['game-core', 'game-client-java', 'game-runner', 'game-server', 'game-desktop'];
  return fingerprint('pom.xml', ...modules.flatMap((module) => [`${module}/pom.xml`, `${module}/src/main`]));
}

function javaIsBuilt() {
  return current('java', javaFingerprint(), `game-server/target/${SERVER_JAR}`, DESKTOP_LIB, 'game-desktop/target/classes');
}

async function maven(root, env, name, args) {
  const [command, prefix] = windows ? [cmd, ['/d', '/c', '.\\mvnw.cmd']] : ['sh', ['./mvnw']];
  const run = (extra, runEnv) => logged(name, command, [...prefix, '-B', '-ntp', ...extra, ...args], { cwd: root, env: runEnv });
  let log = await run([], env);
  // Only a failed download is worth a second try.
  if (log && /Could not (transfer|find|resolve)|PKIX|could not be downloaded|zip END header/i.test(log)) {
    console.log('  Tải thư viện bị lỗi, đang thử lại...');
    log = await run(['-U'], windows && /PKIX/.test(log)
      ? { ...env, MAVEN_OPTS: `${env.MAVEN_OPTS ?? ''} -Djavax.net.ssl.trustStoreType=Windows-ROOT`.trim() }
      : env);
  }
  if (log) throw failure('Build Java thất bại.', log, name);
}

async function buildJava(root, env) {
  if (javaIsBuilt()) return;
  say('Đang build phần Java (lần đầu phải tải thư viện, có thể mất vài phút)');
  const value = javaFingerprint();
  stamp('java', null);
  await maven(root, env, 'maven-install', ['-DskipTests', '-pl', 'game-server,game-desktop,game-client-java', '-am', 'install']);
  fs.rmSync(path.join(realRoot, DESKTOP_LIB), { recursive: true, force: true });
  // Jars beside the Desktop keep the user folder, which may have Vietnamese letters, off the Java command line.
  await maven(root, env, 'maven-desktop', ['-f', 'game-desktop/pom.xml', 'dependency:copy-dependencies',
    '-DincludeScope=runtime', '-DoutputDirectory=target/lib']);
  stamp('java', value);
}

async function buildWeb() {
  const web = path.join(realRoot, 'game-web');
  const env = { ...process.env };
  // npm trusts the certificates of Windows too, for networks and antivirus programs that inspect HTTPS.
  if (windows && process.allowedNodeEnvironmentFlags.has('--use-system-ca')) {
    env.NODE_OPTIONS = `${env.NODE_OPTIONS ?? ''} --use-system-ca`.trim();
  }
  // The packages hold programs for one system, so a folder shared by two systems installs again.
  const lock = process.platform + fingerprint('game-web/package.json', 'game-web/package-lock.json');
  const vite = path.join('node_modules', 'vite', 'bin', 'vite.js');
  if (!current('npm', lock, path.join('game-web', vite))) {
    say('Đang tải thư viện của trang web');
    stamp('npm', null);
    // npm-cli.js through node: no npm.ps1 ("Unknown command: pm", blocked scripts) and no install scripts.
    const npm = path.join(path.dirname(process.execPath), ...(windows ? [] : ['..', 'lib']), 'node_modules', 'npm', 'bin', 'npm-cli.js');
    const [command, prefix] = fs.existsSync(npm) ? [process.execPath, [npm]] : windows ? [cmd, ['/d', '/c', 'npm.cmd']] : ['npm', []];
    const log = await logged('npm', command,
      [...prefix, 'ci', '--include=dev', '--include=optional', '--ignore-scripts', '--no-audit', '--no-fund'], { cwd: web, env });
    if (log) throw failure('Không cài được thư viện của trang web.', log, 'npm');
    stamp('npm', lock);
  }
  const sources = fingerprint('game-web/package-lock.json', 'game-web/index.html', 'game-web/src');
  if (!current('web', sources, 'game-web/dist/index.html')) {
    say('Đang build trang web');
    stamp('web', null);
    const log = await logged('web', process.execPath, [vite, 'build'], { cwd: web, env });
    if (log) throw failure('Build trang web thất bại.', log, 'web');
    stamp('web', sources);
  }
}

// ---------------------------------------------------------------- server and Desktop

async function fetchText(url) {
  try {
    const response = await fetch(url, { signal: AbortSignal.timeout(2000) });
    return response.ok ? await response.text() : '';
  } catch {
    return '';
  }
}

const isGameServer = async (port) => /"phase"/.test(await fetchText(`http://127.0.0.1:${port}/health`));
const hasPage = async (port) => /<html/i.test(await fetchText(`http://127.0.0.1:${port}/`));
const desktopIsUp = async () => /"ok":true/.test(await fetchText(DESKTOP_URL));

function canListen(port, host) {
  return new Promise((resolve) => {
    const probe = net.createServer();
    probe.once('error', (error) => resolve(error.code === 'EADDRNOTAVAIL' || error.code === 'EAFNOSUPPORT'));
    probe.listen({ port, host, exclusive: true }, () => probe.close(() => resolve(true)));
  });
}

async function freePort() {
  for (const port of PORTS) {
    if (await canListen(port, '127.0.0.1') && await canListen(port, '::1') && await canListen(port, '0.0.0.0')) return port;
    console.log(`  Cổng ${port} đang bận, thử cổng khác.`);
  }
  throw new PlayError(`✗ Các cổng ${PORTS.join(', ')} đều bận. Khởi động lại máy rồi chạy lại.`);
}

/** The port of a game that is already open, or null. */
async function runningServer() {
  for (const port of PORTS) {
    if (!await isGameServer(port)) continue;
    if (await hasPage(port)) return port;
    throw new PlayError(`✗ Một server game khác đang chạy ở cổng ${port} (start-server.ps1). Đóng cửa sổ đó rồi chạy lại.`);
  }
  return null;
}

function start(name, command, args, settings) {
  const child = spawn(command, args, settings);
  children.push(child);
  child.on('error', (error) => console.error(`✗ ${name}: ${error.message}`));
  return child;
}

async function startServer(root, java, env) {
  const port = await freePort();
  say('Đang bật server game');
  const logFile = path.join(logs, 'server.log');
  const output = fs.openSync(logFile, 'w');
  const server = start('Server', java, [
    '-jar', `target/${SERVER_JAR}`,
    `--server.port=${port}`, '--spring.web.resources.static-locations=file:../game-web/dist/',
    ...(options.has('--fresh') ? ['--spring.datasource.url=jdbc:h2:mem:ant-colony-wars'] : []),
  ], { cwd: path.join(root, 'game-server'), env, stdio: ['ignore', output, output] });
  fs.closeSync(output);
  for (let second = 0; second < 180; second++) {
    if (server.exitCode !== null || server.pid === undefined) break;
    if (await isGameServer(port)) return { port, server };
    await sleep(1000);
  }
  throw failure('Server game không bật được.', fs.readFileSync(logFile, 'utf8'), 'server');
}

async function startDesktop(root, java, env) {
  const desktop = start('Desktop', java, ['-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8',
    '-cp', ['game-desktop/target/classes', 'game-desktop/target/lib/*'].join(path.delimiter), 'com.antcolonywars.desktop.DesktopMain',
  ], { cwd: root, env, stdio: ['ignore', 'inherit', 'inherit'] });
  for (let attempt = 0; attempt < 120; attempt++) {
    if (desktop.exitCode !== null || desktop.pid === undefined) break;
    if (await desktopIsUp()) return desktop;
    await sleep(500);
  }
  throw new PlayError('✗ Desktop không bật được. Đọc dòng báo lỗi ngay phía trên.');
}

// ---------------------------------------------------------------- browser and IDE

function open(command, args, env = process.env) {
  const child = spawn(command, args, { detached: true, stdio: 'ignore', env });
  child.on('error', () => console.log(`  Không tự mở được, hãy tự mở: ${args.at(-1)}`));
  child.unref();
}

const openPage = (url) => (windows ? open(path.join(system32, 'rundll32.exe'), ['url.dll,FileProtocolHandler', url]) : open('xdg-open', [url]));

/** Address of the online game that Desktop accepts runs from; empty when there is none. */
function onlineUrl() {
  const file = path.join(realRoot, 'game-desktop', 'src', 'main', 'resources', 'online.properties');
  return /^web\.origin=(https:\/\/[A-Za-z0-9.:\-/]+)\s*$/m.exec(fs.readFileSync(file, 'utf8'))?.[1] ?? '';
}

/** Programs among the installed apps of Windows whose icon is the given executable. */
function registered(executable) {
  const found = [];
  for (const key of ['HKCU\\Software', 'HKLM\\Software', 'HKLM\\Software\\WOW6432Node']) {
    const result = spawnSync(path.join(system32, 'reg.exe'),
      ['query', `${key}\\Microsoft\\Windows\\CurrentVersion\\Uninstall`, '/s', '/v', 'DisplayIcon'],
      { encoding: 'utf8', maxBuffer: 16 * 1024 * 1024 });
    for (const match of (result.stdout ?? '').matchAll(/REG_(?:EXPAND_)?SZ\s+"?([^"\r\n]+?\.exe)/gi)) {
      if (path.basename(match[1]).toLowerCase() === executable) found.push(match[1]);
    }
  }
  return found;
}

/** The first of the named programs found in PATH or /snap/bin, for Linux. */
function command(...names) {
  return names.flatMap((name) => [...pathFolders, '/snap/bin'].map((folder) => path.join(folder, name)))
    .find((file) => fs.existsSync(file)) ?? null;
}

function findIntellij() {
  if (!windows) {
    const share = path.join(os.homedir(), '.local', 'share', 'JetBrains', 'Toolbox');
    const homes = [path.join(share, 'apps'), '/opt', os.homedir()].flatMap(subfolders)
      .filter((folder) => /idea/i.test(path.basename(folder))).sort().reverse();
    return command('idea', 'idea.sh', 'intellij-idea', 'intellij-idea-ultimate', 'intellij-idea-community')
      ?? [path.join(share, 'scripts', 'idea'), ...homes.flatMap((home) => [path.join(home, 'bin', 'idea'), path.join(home, 'bin', 'idea.sh')])]
        .find((file) => fs.existsSync(file)) ?? null;
  }
  const local = process.env.LOCALAPPDATA ?? path.join(os.homedir(), 'AppData', 'Local');
  const toolbox = path.join(local, 'JetBrains', 'Toolbox', 'apps');
  const homes = [
    ...subfolders(path.join(process.env.ProgramFiles ?? 'C:\\Program Files', 'JetBrains')),
    ...subfolders(path.join(local, 'Programs')),
    ...subfolders(path.join(local, 'JetBrains')),
    ...subfolders(toolbox),
    // Older Toolbox versions: apps\IDEA-U\ch-0\<build>.
    ...subfolders(toolbox).flatMap(subfolders).flatMap(subfolders),
  ].sort().reverse();
  const onPath = pathFolders.map((folder) => path.join(folder, 'idea64.exe'));
  return [...registered('idea64.exe'), ...homes.map((home) => path.join(home, 'bin', 'idea64.exe')), ...onPath]
    .find((file) => fs.existsSync(file)) ?? null;
}

function otherEditors() {
  if (!windows) {
    return [['VS Code', true, 'code'], ['Cursor', true, 'cursor'], ['Antigravity', true, 'antigravity'],
      ['Text Editor', false, 'gnome-text-editor', 'gedit', 'kate']].flatMap(([name, project, ...names]) => {
      const file = command(...names);
      return file ? [{ name, file, project }] : [];
    });
  }
  const local = process.env.LOCALAPPDATA ?? '';
  const programs = process.env.ProgramFiles ?? 'C:\\Program Files';
  const known = [
    ['VS Code', 'code.exe', path.join(local, 'Programs', 'Microsoft VS Code', 'Code.exe'), path.join(programs, 'Microsoft VS Code', 'Code.exe')],
    ['Cursor', 'cursor.exe', path.join(local, 'Programs', 'cursor', 'Cursor.exe')],
    ['Antigravity', 'antigravity.exe', path.join(local, 'Programs', 'Antigravity', 'Antigravity.exe')],
  ];
  return known.flatMap(([name, executable, ...files]) => {
    const file = [...files, ...registered(executable)].find((candidate) => fs.existsSync(candidate));
    return file ? [{ name, file, project: true }] : [];
  });
}

/** IntelliJ when it is installed, else the program the player picked; --ide asks again. */
async function chooseEditor() {
  const choiceFile = path.join(tools, 'editor.json');
  const found = findIntellij();
  const intellij = found ? [{ name: 'IntelliJ IDEA', file: found, project: true }] : [];
  let saved = null;
  try {
    saved = JSON.parse(fs.readFileSync(choiceFile, 'utf8'));
  } catch { /* Nothing was chosen yet. */ }
  if (!options.has('--ide')) {
    // A choice made while IntelliJ was missing ends once it is installed.
    if (saved && fs.existsSync(saved.file) && (saved.overIntellij || !found)) return saved;
    if (found) return intellij[0];
  }
  const choices = [
    ...intellij,
    ...otherEditors(),
    ...(windows ? [{ name: 'Notepad', file: path.join(system32, 'notepad.exe'), project: false }] : []),
    ...(found ? [] : [{ name: 'Mở trang tải IntelliJ IDEA (cài xong thì chạy lại)', page: 'https://www.jetbrains.com/idea/download/' }]),
    { name: 'Không mở gì, tôi tự mở' },
  ];
  if (!process.stdin.isTTY) return choices.at(-1);
  say(found ? 'Chọn chương trình để viết code:' : 'Không tìm thấy IntelliJ IDEA. Bạn muốn viết code bằng gì?');
  choices.forEach((choice, index) => console.log(`  ${index + 1}. ${choice.name}`));
  const prompt = createInterface({ input: process.stdin, output: process.stdout });
  prompt.on('SIGINT', () => stop(0));
  let choice;
  while (!choice) choice = choices[Number((await prompt.question('  Nhập số rồi bấm Enter: ')).trim()) - 1];
  prompt.close();
  if (choice.file) fs.writeFileSync(choiceFile, JSON.stringify({ ...choice, overIntellij: Boolean(found) }, null, 2));
  return choice;
}

/** Opens Main.java inside the student-bot-template project, from its real folder. */
function openEditor(editor, env) {
  const project = path.join(realRoot, 'student-bot-template');
  const main = path.join(project, 'src', 'main', 'java', 'Main.java');
  if (editor.page) openPage(editor.page);
  else if (editor.file) {
    say(`Đang mở Main.java bằng ${editor.name}`);
    open(editor.file, editor.project ? [project, main] : [main], env);
  }
}

// ---------------------------------------------------------------- main

function stop(code) {
  if (stopping) return;
  stopping = true;
  for (const child of children) if (child.exitCode === null) child.kill();
  if (drive) spawnSync(path.join(system32, 'subst.exe'), [drive, '/d'], { cwd: os.tmpdir() });
  process.exit(code);
}

async function main() {
  if (!windows && process.platform !== 'linux') throw new PlayError('✗ Script này chỉ chạy trên Windows và Linux.');
  if (unknown.length) throw new PlayError(`✗ Không có tùy chọn ${unknown.join(' ')}. Dùng --fresh, --ide hoặc --no-open.`);
  fs.mkdirSync(logs, { recursive: true });
  try {
    stamps = JSON.parse(fs.readFileSync(stampFile, 'utf8'));
  } catch { /* First run. */ }
  checkFolder();

  const root = plainRoot();
  const javaHome = await findJdk(root);
  const java = path.join(javaHome, 'bin', exe('java'));
  console.log(`✓ Node.js ${process.versions.node}\n✓ JDK: ${javaHome}`);
  // Settings of other Spring projects on this machine must not reach the game.
  const env = Object.fromEntries(Object.entries(process.env).filter(([name]) => !/^(SPRING|SERVER)_|^JAVA_HOME$/i.test(name)));
  env.JAVA_HOME = javaHome;
  // Java on Linux reads Vietnamese letters in paths only with a UTF-8 locale.
  if (!windows && !/utf-?8/i.test(env.LC_ALL || env.LC_CTYPE || env.LANG || '')) env.LC_ALL = 'C.UTF-8';
  // "Z:\." instead of "Z:\": mvn.cmd quotes this path and a final backslash would escape the quote.
  env.MAVEN_BASEDIR = root.endsWith('\\') ? `${root}.` : root;

  let port = await runningServer();
  const desktopWasUp = await desktopIsUp();
  if (port !== null) {
    console.log(`✓ Server game đang chạy sẵn ở cổng ${port}`);
    if (!desktopWasUp && !fs.existsSync(path.join(realRoot, DESKTOP_LIB))) {
      throw new PlayError('✗ Server đang chạy từ một thư mục game khác. Đóng cửa sổ đó rồi chạy lại.');
    }
  } else {
    if (desktopWasUp && !javaIsBuilt()) {
      throw new PlayError('✗ Desktop cũ đang chạy trong một cửa sổ khác. Đóng cửa sổ đó rồi chạy lại.');
    }
    await buildJava(root, env);
    await buildWeb();
    console.log('✓ Game đã build xong');
  }

  const editor = options.has('--no-open') ? {} : await chooseEditor();
  let server = null;
  if (port === null) ({ port, server } = await startServer(root, java, env));
  const desktop = desktopWasUp ? null : await startDesktop(root, java, env);

  const url = `http://localhost:${port}/`;
  const online = onlineUrl();
  if (!options.has('--no-open')) {
    openEditor(editor, env);
    if (online) {
      openPage(online);
      await sleep(1500);
    }
    // Last, so the offline page is the one in front.
    openPage(url);
  }
  console.log(`\n=== Game đã sẵn sàng: ${url} ===`);
  if (online) console.log(`Chơi online: ${online}`);
  const lan = lanAddresses().map((address) => `http://${address}:${port}/`);
  if (lan.length) {
    console.log(`Máy khác cùng Wi-Fi mở: ${lan.join(' hoặc ')}`);
    if (windows) console.log('  Không vào được thì cho phép Java qua Windows Firewall trên máy này.');
  }
  console.log('Viết code trong Main.java, lưu (Ctrl+S), rồi bấm ▶ Chạy trên trang game.');
  const running = [['Server game', server], ['Desktop', desktop]].filter(([, child]) => child);
  if (!running.length) {
    console.log('Game đang chạy trong cửa sổ khác, có thể đóng cửa sổ này.');
    return;
  }
  console.log('Giữ cửa sổ này mở khi chơi. Muốn tắt game thì bấm Ctrl+C.');
  const name = await Promise.race(running.map(([label, child]) => new Promise((resolve) => {
    if (child.exitCode !== null) resolve(label);
    else child.once('exit', () => resolve(label));
  })));
  // Ctrl+C reaches the children too; let its handler end the script first.
  await sleep(500);
  throw new PlayError(`✗ ${name} đã dừng. Xem log ở ${logs} rồi chạy lại ${script}.`);
}

process.on('SIGINT', () => stop(0));
process.on('SIGHUP', () => stop(0));
main().then(() => stop(0), (error) => {
  if (stopping) return;
  console.error(`\n${error instanceof PlayError ? error.message : error.stack}`);
  stop(1);
});
