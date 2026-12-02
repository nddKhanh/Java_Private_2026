/**
 * Content of the in-match "Hướng dẫn" panel: each line pairs an icon with the syntax of a short Java call a
 * player writes in `Main.main(Bot)` and what the call does; "Chi tiết" starts with the bot that must be
 * selected, then one point per line and a sample call.
 * Pure data with no browser dependency; numbers live in game-rules.yml and the guide, not here.
 */
import type { LogKind } from './commandLog';
import type { ModelKind } from './models';

export type GuideIcon =
  | { model: ModelKind }
  | { action: LogKind }
  /** Drawn by the panel: a mouse pointer for select, a worker with motion lines for go. */
  | { special: 'pointer' | 'moving' };

export interface GuideEntry {
  icon: GuideIcon;
  /** Stable name a tutorial step uses to point at this call. */
  key?: string;
  syntax: string;
  /** What the call does, shown under the syntax. */
  purpose: string;
  /** Which bot must be selected with `bot.select(...)` first; the first point under "Chi tiết". */
  condition?: string;
  /** One point per line under "Chi tiết". */
  details?: string[];
  example?: string;
}

export interface GuideSection {
  title: string;
  entries: GuideEntry[];
}

const DIRECTION = 'Hướng: "up" lên, "right" phải, "down" xuống, "left" trái; viết số 1, 2, 3, 4 cũng được.';
const RANGE = 'Tầm tính bằng số ô ngang cộng số ô dọc; cung thủ và xe nỏ bắn xa hơn, mỗi quân phải chờ một lúc giữa hai đòn.';
const PLACE = 'Đặt ở ô kề bot theo hướng đã chọn; ô đó phải trống.';
const TRAIN_TIME = 'Luyện mất một lúc; trong lúc đó nơi xuất quân không nhận lệnh khác.';
const BUILD_TIME = 'Xây mất một lúc: công trình hiện mờ, chưa hoạt động, và thợ bận cho tới khi xong.';

export const GUIDE_SECTIONS: GuideSection[] = [
  {
    title: 'Điều khiển chung',
    entries: [
      {
        icon: { special: 'pointer' },
        key: 'select',
        syntax: 'bot.select(id);',
        purpose: 'Chọn bot nhận các lệnh tiếp theo.',
        condition: 'ID một quân, nhà chính hoặc công trình của đội mình.',
        details: [
          'Các lệnh sau đó áp dụng cho bot vừa chọn, tới khi chọn bot khác.',
          'Rê chuột lên đối tượng trên bản đồ để xem ID.',
        ],
        example: 'bot.select("w1");',
      },
      {
        icon: { special: 'moving' },
        key: 'go',
        syntax: 'bot.go(hướng);',
        purpose: 'Đi một ô theo hướng.',
        condition: 'Bot là quân.',
        details: [
          DIRECTION,
          'Mỗi ô chỉ có tối đa một quân; không đi vào ô cấm, sông chưa có cầu, hay ô đã có quân, nhà chính hoặc công trình.',
          'Chỉ Thợ đứng được trên ô quặng; quân khác phải đi vòng.',
          'Xe nỏ và boss đi chậm hơn các quân khác.',
          'Bước lên địa lôi thì mìn nổ.',
        ],
        example: 'bot.go("right");',
      },
      {
        icon: { action: 'attack' },
        key: 'hit',
        syntax: 'bot.hit();',
        purpose: 'Tự tấn công địch gần nhất trong tầm, ưu tiên quân rồi mới tới công trình.',
        condition: 'Bot là quân.',
        details: [
          RANGE,
          'Không có địch trong tầm thì bot đứng yên một nhịp, lệnh không bị từ chối; địch bị vách hang hoặc đá che thì bỏ qua.',
          'Đạn bay theo đường thẳng tới mục tiêu, kể cả chéo; dừng ở ô cấm, đá hoặc đối tượng địch đầu tiên, bay xuyên quân và công trình đồng minh.',
          'Boss cũng là mục tiêu; không bao giờ tự đánh cầu hay đuốc.',
          'Thợ không có địch trong tầm thì tự phá Đá kề bên.',
        ],
        example: 'bot.hit();',
      },
      {
        icon: { action: 'attack' },
        key: 'hit-direction',
        syntax: 'bot.hit(hướng);',
        purpose: 'Tấn công đối tượng địch đầu tiên theo hướng.',
        condition: 'Bot là quân; có địch trong tầm trên đường thẳng theo hướng đó.',
        details: [
          DIRECTION,
          'Thợ đánh được cầu của bất kỳ đội nào.',
          'Đá đầu tiên trên đường là mục tiêu: Thợ phá trong 2 giây, Xe nỏ bắn một phát là vỡ; quân khác ngắm vào đá thì lệnh bị từ chối.',
        ],
        example: 'bot.hit("left");',
      },
      {
        icon: { action: 'attack' },
        key: 'hit-cell',
        syntax: 'bot.hit(x, y);',
        purpose: 'Tấn công đối tượng ở ô chỉ định.',
        condition: 'Bot là quân; ô có địch, cầu (với Thợ) hoặc đá (với Thợ và Xe nỏ) và nằm trong tầm.',
        details: [
          RANGE,
          'Đếm ô theo số cột phía trên và số hàng bên trái bản đồ.',
          'Đá vỡ thì mở lối đi, không rơi tài nguyên.',
        ],
        example: 'bot.hit(12, 7);',
      },
      { icon: { action: 'wait' }, key: 'stay', syntax: 'bot.stay();', purpose: 'Đứng yên một nhịp.' },
    ],
  },
  {
    title: 'Khai thác',
    entries: [
      ...([
        ['WOOD', 'mine-wood', 'gỗ', 'xây công trình và xe nỏ'],
        ['MEAT', 'mine-meat', 'thịt', 'xuất quân'],
        ['SULFUR', 'mine-sulfur', 'lưu huỳnh', 'chế tạo địa lôi và đuốc'],
      ] as const).map(([model, key, name, use]): GuideEntry => ({
        icon: { model },
        key,
        syntax: 'bot.mine();',
        purpose: `Khai thác tự động: lấy ${name}, dùng để ${use}.`,
        condition: `Bot là Thợ; có mỏ ${name} còn trữ lượng ngay dưới chân hoặc trong 2 ô xung quanh.`,
        details: [
          'Mỗi lần gọi là một lượt khai thác. Muốn khai thác 10 lượt thì gọi 10 lần.',
          'Thợ đang đứng trên mỏ còn trữ lượng thì khai thác ngay.',
          'Thợ không đứng trên mỏ, hoặc mỏ dưới chân đã hết: game tự chèn lệnh đi tới mỏ gần nhất trong 2 ô xung quanh (tính cả ô chéo), rồi khai thác. Các bước đi này không trừ vào số lượt.',
          'Mỏ gần nhất có thể là loại khác. Muốn lấy đúng một loại thì đi tới tận nơi rồi dùng bot.harvest().',
          'Thợ tự tránh quân khác và địa lôi của phe mình; mỏ đang có quân đứng thì bỏ qua.',
          'Không có mỏ nào tới được trong 2 ô thì lệnh bị từ chối.',
          'Mỗi lượt khai thác thợ bận một lúc.',
        ],
        example: 'for (int i = 0; i < 10; i++) {\n    bot.mine();\n}',
      })),
      {
        icon: { action: 'harvest' },
        key: 'harvest',
        syntax: 'bot.harvest();',
        purpose: 'Khai thác thủ công: lấy tài nguyên ở đúng ô thợ đang đứng.',
        condition: 'Bot là Thợ, đứng trên mỏ còn trữ lượng.',
        details: [
          'Thợ không tự di chuyển: phải dùng bot.go(hướng) đi tới đúng ô mỏ trước.',
          'Dùng khi muốn chọn chính xác mỏ và loại tài nguyên.',
          'Không đứng trên mỏ, hoặc mỏ đã hết, thì lệnh bị từ chối.',
          'Mỗi lần gọi là một lượt khai thác; mỗi lượt thợ bận một lúc.',
        ],
        example: 'bot.go("right");\nbot.harvest();',
      },
    ],
  },
  {
    title: 'Xuất quân',
    entries: [
      {
        icon: { model: 'WORKER' },
        key: 'spawn-worker',
        syntax: 'bot.spawn(id, "worker", hướng);',
        purpose: 'Tạo Thợ để khai thác mỏ và xây công trình.',
        condition: 'Bot chọn là Nhà chính.',
        details: [DIRECTION, PLACE, 'Tốn thịt.', TRAIN_TIME],
        example: 'bot.spawn("w2", "worker", "right");',
      },
      {
        icon: { model: 'MELEE' },
        key: 'spawn-melee',
        syntax: 'bot.spawn(id, "melee", hướng);',
        purpose: 'Tạo Kiếm sĩ đánh 8 ô xung quanh, kể cả ô chéo.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, PLACE, 'Tốn thịt và gỗ.', TRAIN_TIME],
        example: 'bot.spawn("m1", "melee", "down");',
      },
      {
        icon: { model: 'RANGED' },
        key: 'spawn-ranged',
        syntax: 'bot.spawn(id, "ranged", hướng);',
        purpose: 'Tạo Cung thủ bắn xa hơn các quân khác.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, PLACE, 'Tốn thịt và gỗ.', TRAIN_TIME],
        example: 'bot.spawn("r1", "ranged", "down");',
      },
      {
        icon: { model: 'SIEGE' },
        key: 'spawn-siege',
        syntax: 'bot.spawn(id, "siege", hướng);',
        purpose: 'Tạo Xe nỏ sát thương cao, chiếm 2×2 ô.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, 'Cần đủ 4 ô trống kề trại lính theo hướng đã chọn.', 'Tốn thịt và gỗ.', TRAIN_TIME,
          'Đi chậm, bắn xa 8 ô, mỗi phát trúng mọi địch trong 4 ô (2×2), gây gấp đôi sát thương lên công trình, nhà chính.',
          'bot.hit() tự chọn 4 ô có nhiều địch nhất, ưu tiên quân; bắn theo ô hoặc hướng thì ô đó là góc dưới bên trái của 4 ô.'],
        example: 'bot.spawn("s1", "siege", "down");',
      },
    ],
  },
  {
    title: 'Xây dựng',
    entries: [
      {
        icon: { model: 'BARRACKS' },
        key: 'build-barracks',
        syntax: 'bot.build(id, "barracks", hướng);',
        purpose: 'Xây Trại lính để xuất Kiếm sĩ, Cung thủ và Xe nỏ.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ, không đè lên mỏ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("bk1", "barracks", "down");',
      },
      {
        icon: { model: 'TOWER' },
        key: 'build-tower',
        syntax: 'bot.build(id, "tower", hướng);',
        purpose: 'Xây Tháp canh tự bắn địch gần nhất trong tầm.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("tw1", "tower", "right");',
      },
      {
        icon: { model: 'WALL' },
        key: 'build-wall',
        syntax: 'bot.build(id, "wall", hướng);',
        purpose: 'Xây Tường chặn đường đi và đạn của địch.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("wl1", "wall", "right");',
      },
      {
        icon: { model: 'BRIDGE' },
        key: 'build-bridge',
        syntax: 'bot.build(id, "bridge", hướng);',
        purpose: 'Bắc Cầu cho quân đi qua sông.',
        condition: 'Bot là Thợ; ô theo hướng đó là sông.',
        details: [
          DIRECTION,
          'Tốn gỗ.',
          BUILD_TIME,
          'Đạn bay qua cầu được.',
          'Thợ của đội nào cũng phá được cầu.',
          'Cầu sập thì quân đứng trên cầu chết đuối.',
        ],
        example: 'bot.build("br1", "bridge", "right");',
      },
      {
        icon: { model: 'MINE' },
        key: 'build-mine',
        syntax: 'bot.build(id, "mine", hướng);',
        purpose: 'Đặt Địa lôi nổ khi có quân bước lên.',
        condition: 'Bot là Thợ.',
        details: [
          DIRECTION,
          'Đặt trên ô đất trống kề thợ.',
          'Tốn gỗ và lưu huỳnh.',
          BUILD_TIME,
          'Phe địch không thấy địa lôi.',
          'Quân bất kỳ bước lên, kể cả quân mình, cũng làm mìn nổ.',
          'Vụ nổ trên 3×3 ô giết ngay Thợ, Kiếm sĩ và Cung thủ; Xe nỏ, công trình và Nhà chính mất 30 máu.',
        ],
        example: 'bot.build("mn1", "mine", "down");',
      },
      {
        icon: { model: 'TORCH' },
        key: 'build-torch',
        syntax: 'bot.build(id, "torch", hướng);',
        purpose: 'Cắm Đuốc soi sáng 10 ô quanh nó.',
        condition: 'Bot là Thợ.',
        details: [
          DIRECTION,
          'Đặt trên ô đất trống kề thợ.',
          'Tốn ít gỗ và lưu huỳnh, xây rất nhanh.',
          'Quân của mọi đội đi xuyên qua đuốc; ánh sáng cũng không bị đuốc che.',
          'Quân phe khác bước lên đuốc thì đuốc tắt.',
          'Đuốc chỉ có 1 máu: bị ngắm đánh trúng (theo hướng hoặc theo ô) là vỡ; hit() tự chọn mục tiêu và tháp canh không nhắm vào đuốc.',
        ],
        example: 'bot.build("t1", "torch", "up");',
      },
    ],
  },
  {
    title: 'Cần biết',
    entries: [
      {
        icon: { model: 'ROCK' },
        key: 'rock',
        syntax: 'Đá phá được',
        purpose: 'Khối đá trung lập chặn đường tắt; mép phát sáng cam để phân biệt với vách hang.',
        details: [
          'Chặn quân và đạn như vách hang, nhưng phá được.',
          'Chỉ Thợ và Xe nỏ phá được: Thợ mất 2 giây, Xe nỏ bắn một phát là vỡ.',
          'Thợ dùng bot.hit() tự tìm đá kề bên; Xe nỏ phải ngắm bằng bot.hit(hướng) hoặc bot.hit(x, y).',
          'Đá vỡ thì mở lối đi, không rơi tài nguyên.',
          'Tháp canh và địa lôi không làm hại đá.',
        ],
        example: 'bot.hit();',
      },
      {
        icon: { model: 'BOSS' },
        syntax: 'Trùm hang (Boss)',
        purpose: 'Quái trung lập canh mỏ lớn, đuổi đánh quân đến gần.',
        details: [
          'Server tự điều khiển, không đội nào ra lệnh được.',
          'Quân đến gần trong 4 ô, bằng tầm cung, thì boss đuổi đánh.',
          'Chậm bằng nửa các bot khác.',
          'Không đánh công trình hay nhà chính.',
          'Không còn ai gần thì boss về chỗ canh.',
        ],
      },
    ],
  },
];
