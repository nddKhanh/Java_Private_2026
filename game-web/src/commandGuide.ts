/**
 * Content of the in-match "Hướng dẫn" panel: each line pairs an icon with the syntax of a short Java call a
 * player writes in `Main.main(Bot)` and the bot that must be selected; "Chi tiết" adds one point per line and
 * a sample call. Pure data with no browser dependency; numbers live in game-rules.yml and the guide, not here.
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
  /** Which bot must be selected with `bot.select(...)` first. */
  condition: string;
  /** One point per line under "Chi tiết"; left out for calls that explain themselves. */
  details?: string[];
  example?: string;
}

export interface GuideSection {
  title: string;
  entries: GuideEntry[];
}

const DIRECTION = 'Hướng: 1 lên, 2 phải, 3 xuống, 4 trái.';
const PLACE = 'Đặt ở ô kề bot theo hướng đã chọn; ô đó phải trống.';

export const GUIDE_SECTIONS: GuideSection[] = [
  {
    title: 'Điều khiển chung',
    entries: [
      {
        icon: { special: 'pointer' },
        syntax: 'bot.select(id);',
        condition: 'ID một quân, nhà chính hoặc công trình của đội mình',
        details: [
          'Các lệnh sau đó áp dụng cho bot vừa chọn, tới khi chọn bot khác.',
          'Rê chuột lên đối tượng trên bản đồ để xem ID.',
        ],
        example: 'bot.select("worker-blue");',
      },
      {
        icon: { special: 'moving' },
        syntax: 'bot.go(hướng);',
        condition: 'Bot là quân',
        details: [
          DIRECTION,
          'Mỗi lệnh đi một ô.',
          'Không đi vào ô cấm, sông chưa có cầu, hay ô đã có quân, nhà chính hoặc công trình.',
          'Bước lên địa lôi thì mìn nổ.',
        ],
        example: 'bot.go(2);',
      },
      {
        icon: { action: 'attack' },
        syntax: 'bot.hit(hướng);',
        condition: 'Bot là quân',
        details: [
          DIRECTION,
          'Bắn đối tượng địch đầu tiên trên đường thẳng theo hướng đó, trong tầm của quân.',
          'Cung thủ bắn xa hơn các quân khác.',
          'Không có địch trong tầm thì lệnh bị từ chối.',
          'Đạn bay qua sông và cầu, bị ô cấm chặn.',
          'Boss cũng là mục tiêu; Thợ đánh được cầu của bất kỳ đội nào.',
        ],
        example: 'bot.hit(4);',
      },
      { icon: { action: 'wait' }, syntax: 'bot.stay();', condition: 'Bot bất kỳ đứng yên một nhịp' },
    ],
  },
  {
    title: 'Khai thác',
    entries: [
      { icon: { model: 'WOOD' }, syntax: 'bot.mine();', condition: 'Thợ đứng trên mỏ gỗ', details: ['Gỗ dùng để xây công trình và xe nỏ.'] },
      { icon: { model: 'MEAT' }, syntax: 'bot.mine();', condition: 'Thợ đứng trên mỏ thịt', details: ['Thịt dùng để xuất quân.'] },
      { icon: { model: 'SULFUR' }, syntax: 'bot.mine();', condition: 'Thợ đứng trên mỏ lưu huỳnh', details: ['Lưu huỳnh dùng để chế tạo địa lôi.'] },
    ],
  },
  {
    title: 'Xuất quân',
    entries: [
      {
        icon: { model: 'WORKER' },
        syntax: 'bot.spawn(id, "WORKER", hướng);',
        condition: 'Bot chọn là Nhà chính',
        details: [DIRECTION, PLACE, 'Tốn thịt.', 'Thợ khai thác mỏ và xây công trình.'],
        example: 'bot.spawn("tho-2", "WORKER", 2);',
      },
      {
        icon: { model: 'MELEE' },
        syntax: 'bot.spawn(id, "MELEE", hướng);',
        condition: 'Bot chọn là Trại lính',
        details: [DIRECTION, PLACE, 'Tốn thịt.', 'Kiếm sĩ đánh ô kề bên.'],
        example: 'bot.spawn("kiem-1", "MELEE", 3);',
      },
      {
        icon: { model: 'RANGED' },
        syntax: 'bot.spawn(id, "RANGED", hướng);',
        condition: 'Bot chọn là Trại lính',
        details: [DIRECTION, PLACE, 'Tốn thịt.', 'Cung thủ bắn xa hơn các quân khác.'],
        example: 'bot.spawn("cung-1", "RANGED", 3);',
      },
      {
        icon: { model: 'SIEGE' },
        syntax: 'bot.spawn(id, "SIEGE", hướng);',
        condition: 'Bot chọn là Trại lính',
        details: [DIRECTION, 'Xe nỏ chiếm 2×2 ô nên cần đủ 4 ô trống.', 'Tốn thịt và gỗ.', 'Sát thương cao.'],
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
        condition: 'Bot là Thợ',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ, không đè lên mỏ.', 'Tốn gỗ.', 'Trại lính xuất Kiếm sĩ, Cung thủ và Xe nỏ.'],
        example: 'bot.build("trai-1", "BARRACKS", 3);',
      },
      {
        icon: { model: 'TOWER' },
        syntax: 'bot.build(id, "TOWER", hướng);',
        condition: 'Bot là Thợ',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', 'Tháp tự bắn địch gần nhất trong tầm.'],
        example: 'bot.build("thap-1", "TOWER", 2);',
      },
      {
        icon: { model: 'WALL' },
        syntax: 'bot.build(id, "WALL", hướng);',
        condition: 'Bot là Thợ',
        details: [DIRECTION, 'Đặt trên ô đất trống kề thợ.', 'Tốn gỗ.', 'Tường chặn đường đi và đạn của địch.'],
        example: 'bot.build("tuong-1", "WALL", 2);',
      },
      {
        icon: { model: 'BRIDGE' },
        syntax: 'bot.build(id, "BRIDGE", hướng);',
        condition: 'Bot là Thợ, ô theo hướng đó là sông',
        details: [
          DIRECTION,
          'Tốn gỗ.',
          'Quân đi qua sông trên cầu; đạn bay qua được.',
          'Thợ của đội nào cũng phá được cầu.',
          'Cầu sập thì quân đứng trên cầu chết đuối.',
        ],
        example: 'bot.build("cau-1", "BRIDGE", 2);',
      },
      {
        icon: { model: 'MINE' },
        syntax: 'bot.build(id, "MINE", hướng);',
        condition: 'Bot là Thợ',
        details: [
          DIRECTION,
          'Đặt trên ô đất trống kề thợ.',
          'Tốn gỗ và lưu huỳnh.',
          'Phe địch không thấy địa lôi.',
          'Quân bất kỳ bước lên, kể cả quân mình, thì mìn nổ.',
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
        condition: 'Trung lập, server tự điều khiển',
        details: [
          'Canh mỏ lớn.',
          'Quân đến gần trong 3 ô thì boss đuổi đánh.',
          'Chậm bằng nửa các bot khác.',
          'Không đánh công trình hay nhà chính.',
          'Không còn ai gần thì boss về chỗ canh.',
        ],
      },
    ],
  },
];
