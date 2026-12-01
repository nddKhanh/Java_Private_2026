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

const DIRECTION = 'Hướng: 1 lên, 2 phải, 3 xuống, 4 trái.';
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
        syntax: 'bot.select(id);',
        purpose: 'Chọn bot nhận các lệnh tiếp theo.',
        condition: 'ID một quân, nhà chính hoặc công trình của đội mình.',
        details: [
          'Các lệnh sau đó áp dụng cho bot vừa chọn, tới khi chọn bot khác.',
          'Rê chuột lên đối tượng trên bản đồ để xem ID.',
        ],
        example: 'bot.select("worker-blue");',
      },
      {
        icon: { special: 'moving' },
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
        example: 'bot.go(2);',
      },
      {
        icon: { action: 'attack' },
        syntax: 'bot.hit();',
        purpose: 'Tự tấn công địch gần nhất trong tầm, ưu tiên quân rồi mới tới công trình.',
        condition: 'Bot là quân.',
        details: [
          RANGE,
          'Không có địch trong tầm thì bot đứng yên một nhịp, lệnh không bị từ chối.',
          'Đạn bay theo đường thẳng tới mục tiêu, kể cả chéo; trúng ô cấm hoặc công trình đầu tiên trên đường.',
          'Boss cũng là mục tiêu; không tự đánh cầu.',
        ],
        example: 'bot.hit();',
      },
      {
        icon: { action: 'attack' },
        syntax: 'bot.hit(hướng);',
        purpose: 'Tấn công đối tượng địch đầu tiên theo hướng.',
        condition: 'Bot là quân; có địch trong tầm trên đường thẳng theo hướng đó.',
        details: [
          DIRECTION,
          'Thợ đánh được cầu của bất kỳ đội nào.',
        ],
        example: 'bot.hit(4);',
      },
      {
        icon: { action: 'attack' },
        syntax: 'bot.hit(x, y);',
        purpose: 'Tấn công đối tượng ở ô chỉ định.',
        condition: 'Bot là quân; ô có địch hoặc cầu (với Thợ) và nằm trong tầm.',
        details: [
          RANGE,
          'Đếm ô theo số cột phía trên và số hàng bên trái bản đồ.',
        ],
        example: 'bot.hit(12, 7);',
      },
      { icon: { action: 'wait' }, syntax: 'bot.stay();', purpose: 'Đứng yên một nhịp.' },
    ],
  },
  {
    title: 'Khai thác',
    entries: [
      {
        icon: { model: 'WOOD' },
        syntax: 'bot.mine();',
        purpose: 'Lấy gỗ, dùng để xây công trình và xe nỏ.',
        condition: 'Bot là Thợ, đứng trên mỏ gỗ còn trữ lượng.',
        details: ['Mỗi lần khai thác thợ bận một lúc.'],
      },
      {
        icon: { model: 'MEAT' },
        syntax: 'bot.mine();',
        purpose: 'Lấy thịt, dùng để xuất quân.',
        condition: 'Bot là Thợ, đứng trên mỏ thịt còn trữ lượng.',
      },
      {
        icon: { model: 'SULFUR' },
        syntax: 'bot.mine();',
        purpose: 'Lấy lưu huỳnh, dùng để chế tạo địa lôi.',
        condition: 'Bot là Thợ, đứng trên mỏ lưu huỳnh còn trữ lượng.',
      },
    ],
  },
  {
    title: 'Xuất quân',
    entries: [
      {
        icon: { model: 'WORKER' },
        syntax: 'bot.spawn(id, "WORKER", hướng);',
        purpose: 'Tạo Thợ để khai thác mỏ và xây công trình.',
        condition: 'Bot chọn là Nhà chính.',
        details: [DIRECTION, PLACE, 'Tốn thịt.', TRAIN_TIME],
        example: 'bot.spawn("tho-2", "WORKER", 2);',
      },
      {
        icon: { model: 'MELEE' },
        syntax: 'bot.spawn(id, "MELEE", hướng);',
        purpose: 'Tạo Kiếm sĩ đánh ô kề bên.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, PLACE, 'Tốn thịt và gỗ.', TRAIN_TIME],
        example: 'bot.spawn("kiem-1", "MELEE", 3);',
      },
      {
        icon: { model: 'RANGED' },
        syntax: 'bot.spawn(id, "RANGED", hướng);',
        purpose: 'Tạo Cung thủ bắn xa hơn các quân khác.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, PLACE, 'Tốn thịt và gỗ.', TRAIN_TIME],
        example: 'bot.spawn("cung-1", "RANGED", 3);',
      },
      {
        icon: { model: 'SIEGE' },
        syntax: 'bot.spawn(id, "SIEGE", hướng);',
        purpose: 'Tạo Xe nỏ sát thương cao, chiếm 2×2 ô.',
        condition: 'Bot chọn là Trại lính.',
        details: [DIRECTION, 'Cần đủ 4 ô trống kề trại lính theo hướng đã chọn.', 'Tốn thịt và gỗ.', TRAIN_TIME,
          'Đi chậm, bắn rất xa và gây gấp đôi sát thương lên công trình, nhà chính.'],
        example: 'bot.spawn("no-1", "SIEGE", 3);',
      },
    ],
  },
  {
    title: 'Xây dựng',
    entries: [
      {
        icon: { model: 'BARRACKS' },
        syntax: 'bot.build(id, "BARRACKS", hướng);',
        purpose: 'Xây Trại lính để xuất Kiếm sĩ, Cung thủ và Xe nỏ.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ, không đè lên mỏ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("trai-1", "BARRACKS", 3);',
      },
      {
        icon: { model: 'TOWER' },
        syntax: 'bot.build(id, "TOWER", hướng);',
        purpose: 'Xây Tháp canh tự bắn địch gần nhất trong tầm.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("thap-1", "TOWER", 2);',
      },
      {
        icon: { model: 'WALL' },
        syntax: 'bot.build(id, "WALL", hướng);',
        purpose: 'Xây Tường chặn đường đi và đạn của địch.',
        condition: 'Bot là Thợ.',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', BUILD_TIME],
        example: 'bot.build("tuong-1", "WALL", 2);',
      },
      {
        icon: { model: 'BRIDGE' },
        syntax: 'bot.build(id, "BRIDGE", hướng);',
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
        example: 'bot.build("cau-1", "BRIDGE", 2);',
      },
      {
        icon: { model: 'MINE' },
        syntax: 'bot.build(id, "MINE", hướng);',
        purpose: 'Đặt Địa lôi nổ khi có quân bước lên.',
        condition: 'Bot là Thợ.',
        details: [
          DIRECTION,
          'Đặt trên ô đất trống kề thợ.',
          'Tốn gỗ và lưu huỳnh.',
          BUILD_TIME,
          'Phe địch không thấy địa lôi.',
          'Quân bất kỳ bước lên, kể cả quân mình, cũng làm mìn nổ.',
          'Vụ nổ gây sát thương cho mọi thứ trong 3×3 ô.',
        ],
        example: 'bot.build("min-1", "MINE", 3);',
      },
    ],
  },
  {
    title: 'Cần biết',
    entries: [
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
