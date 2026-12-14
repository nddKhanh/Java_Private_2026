/** The tutorial's floating card as pure functions: the card's HTML for the current step. */
import type { TutorialArea, TutorialView } from './types';

/** Guide calls a step uses that no earlier step showed, in the step's order; these get a short introduction. */
export function newGuideKeys(stepKeys: readonly string[], seen: ReadonlySet<string>): string[] {
  return stepKeys.filter((key, index) => !seen.has(key) && stepKeys.indexOf(key) === index);
}

/** Same area, or both missing; the camera moves only when the open area changes. */
export function sameArea(a: TutorialArea | null | undefined, b: TutorialArea | null | undefined): boolean {
  if (!a || !b) return !a && !b;
  return a.x === b.x && a.y === b.y && a.w === b.w && a.h === b.h;
}

/** What each page check shows while unknown, passed and failed. */
const CHECK_TEXT: Record<string, [string, string, string]> = {
  desktop: [
    'Đang tìm Desktop trên máy này…',
    '✓ Desktop đang chạy trên máy này.',
    '✗ Chưa thấy Desktop. Chạy .\\scripts\\start-desktop.ps1 (hoặc Choi-online.bat trong gói tải về) và chờ dòng "Desktop đã sẵn sàng".',
  ],
};

/**
 * Card for the current step: progress, title, message, example code to copy, links to the guide entries the step
 * uses, the hint when the match stopped short of the goal, the page checks, and what the player does next.
 * `guide` maps a guide key to the call it shows; `checks` holds each check's result, undefined while unknown.
 * Continue stays disabled until every check of the step has passed.
 */
export function tutorialCardHtml(
  view: TutorialView, guide: ReadonlyMap<string, string>, checks: Readonly<Record<string, boolean | undefined>> = {},
): string {
  if (view.finished) {
    return `<p class="tutorial-progress">Hoàn thành ${view.stepCount}/${view.stepCount} bước</p>`
      + '<h3>Bạn đã xong màn hướng dẫn</h3>'
      + '<p>Giờ bạn đã biết đủ lệnh để vào trận thật. Bảng Hướng dẫn vẫn ở góc trên khi cần tra lại.</p>'
      + '<div class="tutorial-actions"><button type="button" data-tutorial="restart" class="quiet-button">Chơi lại từ đầu</button>'
      + '<button type="button" data-tutorial="leave">Về sảnh</button></div>';
  }
  const progress = `<p class="tutorial-progress">Bước ${view.step}/${view.stepCount}</p>`;
  const state = view.waiting
    ? '<p class="tutorial-state waiting">Trận đang dừng, chờ bạn</p>'
    : '<p class="tutorial-state running">Trận đang chạy…</p>';
  const example = view.example ? exampleHtml(view.example) : '';
  const links = view.guide
    .filter((key) => guide.has(key))
    .map((key) => `<button type="button" class="tutorial-guide-link" data-guide-key="${escapeHtml(key)}">`
      + `→ <code>${escapeHtml(guide.get(key) ?? '')}</code></button>`)
    .join('');
  const guideBlock = links ? `<div class="tutorial-guide"><small>Tra trong bảng Hướng dẫn:</small>${links}</div>` : '';
  const hint = view.hint ? `<p class="tutorial-hint">${inlineCode(view.hint)}</p>` : '';
  const checkLines = view.checks.map((check) => {
    const [unknown, passed, failed] = CHECK_TEXT[check] ?? [check, `✓ ${check}`, `✗ ${check}`];
    const state = checks[check];
    const text = state === undefined ? unknown : state ? passed : failed;
    return `<p class="tutorial-check ${state === undefined ? '' : state ? 'ok' : 'error'}">${escapeHtml(text)}</p>`;
  }).join('');
  const ready = view.checks.every((check) => checks[check] === true);
  const next = !view.waiting ? '' : view.mode === 'continue'
    ? `<button type="button" data-tutorial="continue"${ready ? '' : ' disabled'}>Tiếp tục</button>`
    : `<p class="tutorial-next">${inlineCode('Sửa {Main.java}, lưu tệp rồi bấm ▶ Chạy.')}</p>`;
  const retry = view.step > 1 || view.hint
    ? '<button type="button" data-tutorial="retry" class="quiet-button">Thử lại bước này</button>'
    : '';
  return `${progress}<h3>${escapeHtml(view.title)}</h3>${state}${hint}${messageHtml(view.message)}${example}`
    + `${guideBlock}${checkLines}<div class="tutorial-actions">${retry}${next}</div>`;
}

/**
 * Example code. Lines starting with "+" are the ones the player writes: they stand out and are all the copy button
 * takes; the other lines only show where they go and are dimmed. Without any "+" line, every line is to write.
 */
export function exampleHtml(example: string): string {
  const lines = example.split('\n');
  const marked = lines.some((line) => line.startsWith('+'));
  // Marked lines in more than one place, such as imports and the body of main, are copied as the whole file.
  const blocks = lines.filter((line, index) => line.startsWith('+') && !lines[index - 1]?.startsWith('+')).length;
  const wholeFile = blocks > 1;
  const toWrite = !marked ? lines
    : wholeFile ? lines.map((line) => (line.startsWith('+') ? line.slice(1) : line))
      : lines.filter((line) => line.startsWith('+')).map((line) => line.slice(1));
  const indent = Math.min(...toWrite.filter((line) => line.trim()).map((line) => line.length - line.trimStart().length));
  const copy = toWrite.map((line) => line.slice(indent)).join('\n');
  const body = lines.map((line) => {
    if (!marked) return escapeHtml(line);
    return line.startsWith('+')
      ? `<span class="code-write">${escapeHtml(line.slice(1))}</span>`
      : `<span class="code-context">${escapeHtml(line)}</span>`;
  }).join('\n');
  const label = !marked ? 'Chép code' : wholeFile ? 'Chép cả tệp' : 'Chép các dòng tô sáng';
  return codeBar(marked ? 'Code mẫu · dòng tô sáng là phần cần viết' : 'Code mẫu', copy, label)
    + `<pre class="tutorial-code-body"><code>${body}</code></pre></div>`;
}

function codeBar(title: string, copy: string, label: string): string {
  return `<div class="tutorial-code"><div class="tutorial-code-bar"><span>${escapeHtml(title)}</span>`
    + `<button type="button" data-tutorial="copy" data-copy="${escapeHtml(copy)}" class="quiet-button compact">${label}</button></div>`;
}

/**
 * One paragraph per line; lines that start with "1.", "2."… become a numbered list.
 * A line that is only `code` becomes a block with a copy button, inside the list item above it if there is one;
 * `code` inside a sentence shows as code, and {name} as a file, or as a folder when the name has no extension.
 */
export function messageHtml(message: string): string {
  let html = '';
  let list: string[] = [];
  const flush = () => {
    if (list.length) html += `<ol>${list.map((item) => `<li>${item}</li>`).join('')}</ol>`;
    list = [];
  };
  for (const line of message.split('\n')) {
    const block = /^\s*`([^`]+)`\s*$/.exec(line);
    const item = /^\d+\.\s+(.*)$/.exec(line);
    if (block) {
      const code = codeBlock(block[1]);
      if (list.length) list[list.length - 1] += code;
      else html += code;
    } else if (item) {
      list.push(inlineCode(item[1]));
    } else {
      flush();
      if (line.trim()) html += `<p>${inlineCode(line)}</p>`;
    }
  }
  flush();
  return html;
}

function codeBlock(code: string): string {
  return codeBar('Lệnh', code, 'Chép') + `<pre class="tutorial-code-body"><code>${escapeHtml(code)}</code></pre></div>`;
}

export function inlineCode(text: string): string {
  return escapeHtml(text)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\{([^{}]+)\}/g, (_, name: string) => {
      const folder = !/\.[A-Za-z0-9]+$/.test(name);
      return `<span class="tutorial-file ${folder ? 'folder' : ''}">${name}</span>`;
    });
}

export function escapeHtml(value: string | null | undefined): string {
  return (value ?? '').replace(/[&<>"']/g, (character) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  })[character] ?? character);
}
