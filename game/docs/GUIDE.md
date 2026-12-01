# Ant Colony Wars — Hướng dẫn chơi và mẫu kiểm thử

Tài liệu này mô tả những gì người chơi có thể nhìn thấy và thực hiện trong các kịch bản hiện tại.
Đây cũng là mẫu checklist dùng lại sau mỗi lần cập nhật game.

Đánh dấu `[x]` khi đã kiểm tra thành công.
Đánh dấu `[~]` khi dùng được nhưng còn giới hạn đã ghi rõ.
Đánh dấu `[ ]` khi chưa dùng được hoặc chưa có bằng chứng kiểm tra.

## 1. Trạng thái hiện tại

- Ngày cập nhật: 2026-11-27.
- Kịch bản đã hoàn thành: R1, R2, R3, R4, R4.1, R5, R6 và R8.1–R8.4.
- Người chơi điều khiển quân của mình bằng chương trình Java hoặc Desktop Code Studio.
- Phaser là màn hình quan sát bản đồ và trạng thái trận đấu.
- Máy chủ giữ kết quả chính thức của mọi hành động.
- Web viewer mở đầu bằng phòng chọn trận, tự đọc danh sách từ `/api/matches` và cho phép nhập mã session token.
- Trong trận, cột phải hiện tài nguyên và số quân từng loại của đội mình; thông tin trận và nhật ký lệnh mở bằng hai nút ở góc trên bên trái màn hình.

Khi README cấp gốc thay đổi về cách dùng, chức năng, trạng thái hoặc quy trình, phải cập nhật lại tài liệu này cùng `docs/README.md` và `docs/CHANGELOG.md`.

## 2. Chuẩn bị

- [ ] Cài JDK 21.
- [ ] Cài Node.js 22.18 trở lên.
- [ ] Mở PowerShell tại thư mục gốc của dự án.
- [ ] Đã tải xong các thư viện Maven và npm.

## 3. Bắt đầu một trận

Mở ba cửa sổ PowerShell tại thư mục gốc.

### Cửa sổ 1 — bật máy chủ

```powershell
.\scripts\start-server.ps1
```

Lệnh này dùng database H2 dạng file và tiếp tục account, lobby cùng trận đã lưu sau khi khởi động lại.
Để chạy một trận tạm thời từ state seed mà không đụng database đã lưu, thay lệnh trên bằng:

```powershell
.\scripts\start-server.ps1 -Fresh
```

### Cửa sổ 2 — bật màn hình bản đồ

```powershell
.\scripts\start-web.ps1
```

Mở `http://127.0.0.1:5173/` và chờ dòng trạng thái trực tuyến.

Đăng ký hoặc đăng nhập ngay trên web. Sau đó có thể tạo trận mới, tìm trận bằng mã, hoặc mở một trận đang chạy để quan sát.

![Sảnh sau khi đăng nhập](images/ui-dashboard.png)

1. **Tạo trận:** nhập script bản đồ và mở phòng chờ mới.
2. **Tìm trận:** nhập mã trận để vào phòng chờ.
3. **Trận đang chạy:** chọn một trận rồi bấm **Xem trận** để xem như khán giả.

### Tạo và tìm trận trên web

1. Chọn **Tạo trận**, giữ hoặc sửa JSON mẫu rồi bấm **Tạo phòng chờ**.
2. Chọn bản đồ mẫu hoặc tự viết; map script dùng `map: "nxn"` (từ 6x6 đến 100x100), `teams`, `accountsPerTeam` và các mảng tùy chọn `headquarters`, `resources`, `units`, `terrain`, `bosses`.
   Bỏ trống `headquarters` thì server tự đặt HQ ở góc và dọc mép bản đồ; mỗi đội tự nhận gói khởi tạo quanh HQ.
   `resources` thêm mỏ chung với `type` là `WOOD`, `MEAT` hoặc `SULFUR`.
   `terrain` gồm n dòng, mỗi ký tự một ô: `.` đất, `#` ô cấm, `~` sông; HQ, mỏ và quân khởi đầu phải đứng trên đất.
   `bosses` đặt boss trung lập 2×2 theo ô góc trên trái, ví dụ `[{ "x": 5, "y": 5 }]`.
   Mảng `factions` tùy chọn ghi phe cho từng đội theo thứ tự, ví dụ `["FACTION_1", "FACTION_2"]`, và phải có đúng hai phe.
   Bỏ trống `factions` thì nửa đầu số đội thuộc `FACTION_1`, phần còn lại thuộc `FACTION_2`.
3. Gửi mã trận cho người cần vào trận.
4. Người chơi khác chọn **Tìm trận** và nhập mã trận; họ vào ghế khán giả rồi bấm **Ngồi vào đây** ở một ô trống của đội muốn chơi.
   Trước khi bắt đầu có thể đổi sang ô trống của đội khác hoặc bấm **Ra ghế khán giả**; khi trận đã chạy thì không đổi được nữa.
5. Chủ phòng bấm **Bắt đầu trận đấu**. Mỗi người chơi nhập pairing key cùng tài khoản đã vào đội trong Desktop Code Studio để điều khiển quân.

![Phòng chờ nhìn từ chủ phòng](images/ui-waiting-room.png)

1. **Mã trận:** gửi cho người cần vào trận.
2. **Mã ghép Desktop:** nhập cùng tài khoản của bạn trong Desktop Code Studio.
3. **Đội:** tên, màu và các ô tài khoản; ô viền vàng là của bạn.
4. **Ô trống:** bấm để ngồi vào đội đó, chỉ được khi trận chưa bắt đầu.
5. **Ghế khán giả:** người vừa vào bằng mã trận và người chưa chọn đội.
6. **Bắt đầu trận đấu:** chỉ chủ phòng thấy nút này.

### Chơi cùng Wi-Fi trong mạng LAN

Một máy làm máy chủ và chạy cả server lẫn web viewer.
Tìm địa chỉ IPv4 của máy đó bằng `ipconfig`, ví dụ `192.168.1.23`.
Chạy `.\scripts\start-server.ps1`, sau đó chạy `.\scripts\start-web.ps1`.
Mở cổng TCP `8080` và `5173` trên Windows Firewall nếu máy khác không truy cập được.
Người chơi khác cùng Wi-Fi mở `http://192.168.1.23:5173/` bằng địa chỉ IPv4 vừa tìm.
Viewer tự nối API và WebSocket về đúng máy đang phát trang, nên không cần sửa mã nguồn hay đặt `localhost` thủ công.
LAN nhanh hơn đường Internet vì dữ liệu đi thẳng trong mạng nội bộ.

### Cửa sổ 3 — mở nơi viết, biên dịch và chạy Java

```powershell
.\scripts\start-desktop.ps1
```

Chờ cửa sổ Desktop Code Studio xuất hiện.
Giữ cả ba cửa sổ PowerShell hoạt động trong khi chơi; mỗi cửa sổ chạy một lệnh ở trên.

Trong Desktop Code Studio, nhập pairing key đang hiển thị tại phòng chờ cùng username và mật khẩu của tài khoản đã vào đội, rồi nhấn **Pair**.
Ứng dụng quét các subnet IPv4 local trên cổng `8080`, chỉ đăng nhập vào server khớp pairing key, rồi tự điền Server, Match code và Token điều khiển.
Token điều khiển gắn với tài khoản và trận đó; mỗi lần Pair cấp token mới và token cũ của tài khoản hết hiệu lực.
Nếu Windows Firewall chặn kết nối, mở TCP `8080` trên máy chủ.

### Viết bot trong IntelliJ

1. Mở thư mục `student-bot-template` bằng IntelliJ và chọn JDK 21.
2. Sao chép `.env.example` thành `.env`, rồi điền pairing key sáu ký tự vào `MATCH_KEY`, username vào `USERNAME` và mật khẩu vào `PASSWORD`.
   Tài khoản phải vào đội trên web trước; đội được lấy theo tài khoản nên không cần khai ID đội.
   `.env` nằm trong `.gitignore` nên mật khẩu không bị commit.
3. Viết chương trình trong `src/main/java/Main.java` với entry point `public static void main(Bot bot)`.
4. Chạy `Submit.main()` trong IntelliJ khi Desktop Code Studio đang mở.
5. Theo dõi trạng thái gửi, biên dịch, chạy và kết quả server ngay trong console IntelliJ.

Desktop nhận source qua `127.0.0.1:17321`, tự pair, compile, chạy bot và trả kết quả về lần Run đang chờ.
Thiếu tài khoản, sai mật khẩu hoặc tài khoản chưa vào trận sẽ dừng Run và trả lỗi về console IntelliJ.
Không cần nhấn thêm Compile hoặc Run trong Desktop.

Source chỉ đi từ IntelliJ tới Desktop trên chính máy đang chạy và không được upload lên game server.

### Tùy chọn — đăng nhập và join team thay cho demo token

Sau khi server đã chạy, mở thêm PowerShell và đăng ký account:

```powershell
$register = @{
    username = "blue_one"
    displayName = "Blue One"
    password = "strong-pass-123"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/accounts -ContentType application/json -Body $register
```

Đăng nhập để nhận session token:

```powershell
$login = @{ username = "blue_one"; password = "strong-pass-123" } | ConvertTo-Json
$session = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/sessions -ContentType application/json -Body $login
```

Join đội BLUE:

```powershell
$headers = @{ Authorization = "Bearer $($session.token)" }
$membership = @{ teamId = "BLUE" } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri http://localhost:8080/api/lobby/membership -Headers $headers -ContentType application/json -Body $membership
```

Dùng `$session.token` ở trường Token của Desktop Code Studio khi kết nối `match-default`.
Account phải join team trước khi session token được phép điều khiển quân qua WebSocket.
Có thể tạo tối đa năm account và join cùng BLUE; tất cả account dùng chung state của đội.
Account thứ sáu bị từ chối với mã `TEAM_FULL`.

## 4. Viết và chạy chương trình điều khiển

API IntelliJ được khuyến nghị cho người học mới:

```java
import com.antcolonywars.sdk.Bot;

public final class Main {
    public static void main(Bot bot) {
        bot.select("worker-blue");
        bot.go(2);
        bot.stay();
    }
}
```

Các hướng của `go` là `1` lên, `2` phải, `3` xuống và `4` trái.
API ngắn còn có `hit`, `mine`, `build`, `spawn` và `state`.
`bot.hit()` tự đánh địch gần nhất trong tầm, `bot.hit(hướng)` đánh theo hướng, `bot.hit(x, y)` đánh đối tượng ở ô `(x, y)`.
Để tạo quân, chọn HQ hoặc BARRACKS trước rồi gọi `bot.spawn(id, type, dir)`.
HQ chỉ tạo WORKER; BARRACKS chỉ tạo MELEE, RANGED hoặc SIEGE; TOWER và WALL không thể tạo quân.
API `BotProgram`/`GameBot` đầy đủ bên dưới vẫn được giữ để tương thích.
Hai overload `spawn` cũ không có `sourceId` đã deprecated và báo lỗi ngay tại client; dùng overload đầy đủ có ID HQ/BARRACKS.

### Bước 1 — chọn đội và nhập chương trình

Với trận tạo từ web, nhập pairing key cùng username và mật khẩu rồi nhấn **Pair**.
Server, Match code và Token điều khiển được điền tự động theo đội của tài khoản.
Luồng thủ công vẫn hỗ trợ nhập `ws://192.168.1.23:8080/game`, mã trận và session token của thành viên trận khi không thể quét LAN.
Với `match-default`, để trống Match code và dùng demo token `blue-token` hoặc `red-token`.
Giữ tên lớp là `MyBot` cho chương trình `BotProgram` dưới đây; chương trình `Main.main(Bot)` dùng tên lớp `Main`.
Thay nội dung ô soạn thảo bằng chương trình sau để thử trên trận mới:

```java
import com.antcolonywars.bot.BotProgram;
import com.antcolonywars.bot.GameBot;
import com.antcolonywars.client.Direction;
import com.antcolonywars.client.BuildingType;

public final class MyBot implements BotProgram {
    @Override
    public void run(GameBot bot) {
        bot.selectUnit("worker-blue");
        bot.move(Direction.RIGHT);
        bot.waitTurn();
    }
}
```

### Bước 2 — biên dịch, chạy và quan sát

1. Nhấn `Compile` (`Ctrl+B`); nếu có lỗi, sửa theo dòng và cột được thông báo.
2. Nhấn `Run` (`Ctrl+R`) sau khi biên dịch thành công.
3. Desktop gom các hành động của lần Run thành một batch rồi xếp vào hàng chờ của từng bot trên server.
4. Mở trang bản đồ: quân xanh đi sang phải một ô rồi đứng chờ.
   Quân thợ khởi đầu ở một ô ngẫu nhiên sát HQ, nên đọc vị trí từ `state()` trước khi tính đường đi.
5. Nhấn `Stop` (`Ctrl+K`) khi cần dừng chương trình đang chạy.

Mỗi unit, HQ và công trình có hàng chờ riêng; bot chạy lệnh kế tiếp khi xong lệnh trước, các bot khác nhau chạy song song.
Mỗi lệnh mất số nhịp ghi trong `game-rules.yml`: đi một ô, hồi giữa hai đòn, khai thác, xây và luyện quân.
Chủ phòng chọn tốc độ từ 1 đến 8 lệnh mỗi giây trong **Thông tin trận**, mặc định 4 lệnh mỗi giây.
Run chỉ nối lệnh vào cuối hàng chờ, không thay lệnh đang chờ.
Mỗi bot giữ tối đa 40 lệnh chờ và mỗi lần Run gửi tối đa 256 lệnh.
Lệnh lỗi khi tới lượt bỏ các lệnh còn lại của bot đó trong lần Run đó và hiện màu cam trong nhật ký lệnh.
Nhật ký lệnh giữ 50 dòng mới nhất của đội mình, mỗi loại lệnh có biểu tượng và màu riêng; bật **Chỉ lỗi** để lọc, bấm vào một dòng để chọn bot đó trên bản đồ.
Console Desktop tô màu từng dòng: đỏ là lỗi biên dịch hoặc exception, cam là lệnh bị từ chối, xanh là bước thành công, xám là thông tin.
Lỗi biên dịch thường gặp có thêm một câu giải thích ngay dưới số dòng; chuột phải vào console để sao chép.
Lệnh tạo quân từ nhà lính vừa xây, hoặc lệnh của quân vừa tạo, tự chờ tới khi lệnh xây hay lệnh tạo quân trước nó chạy xong.
Các lời gọi đọc state trong lúc tạo batch dùng snapshot nhận tại đầu lần Run, chưa tính lệnh còn trong hàng chờ.
Batch chỉ được gửi sau khi `main` hoặc `run` kết thúc bình thường.
Exception hoặc thao tác Stop trước thời điểm đó sẽ bỏ toàn bộ batch chưa gửi.
Console báo số lệnh đã xếp và nêu số lệnh, ID bot, hành động cùng nguyên nhân của lệnh bị từ chối ngay khi gửi.

Sau mỗi lần sửa, biên dịch lại trước khi chạy.
Stop không hủy lệnh đã vào hàng chờ; bấm vào bot trên viewer rồi chọn **Xóa toàn bộ lệnh** để hủy.
Khởi động lại server mặc định sẽ phục hồi trận đã lưu.
Để thử kịch bản từ state seed mà không xóa dữ liệu, dừng máy chủ bằng `Ctrl+C`, chạy `.\scripts\start-server.ps1 -Fresh` rồi chờ bản đồ kết nối lại.

### Bước 3 — thay hành động muốn thử

Thay các dòng bên trong hàm `run` bằng hành động dưới đây.
Mỗi dòng là một ví dụ riêng; cần đưa quân tới vị trí phù hợp trước khi khai thác, xây dựng hoặc tấn công.

| Muốn thực hiện | Lệnh trong hàm `run` | Điều kiện hoặc kết quả |
|---|---|---|
| Chọn quân | `bot.selectUnit("worker-blue");` | Quân thuộc đội đang điều khiển. |
| Đi một ô | `bot.move(Direction.RIGHT);` | Ô đích trống và nằm trong bản đồ. |
| Đứng chờ | `bot.waitTurn();` | Giữ nguyên vị trí. |
| Tấn công | `bot.attack("ranged-blue-1", Direction.RIGHT);` | Quét sang phải đến hết tầm; mục tiêu đầu tiên trên đường bắn nhận projectile. |
| Tự tấn công | `bot.attackNearest();` | Bắn địch gần nhất trong tầm, ưu tiên quân; không có ai thì đứng yên một nhịp. |
| Tấn công một ô | `bot.attackAt(12, 7);` | Bắn đối tượng ở ô `(12, 7)`; ô trống hoặc ngoài tầm thì bị từ chối. |
| Chờ đạn chạm mục tiêu | `bot.awaitSimulationIdle();` | Chờ toàn bộ projectile hiện tại kết thúc trước khi đọc HP hoặc winner. |
| Tạo quân | `bot.spawn("barracks-blue", "ranged-blue-1", "Linh danh xa", UnitType.RANGED, Direction.DOWN);` | HQ chỉ tạo `WORKER`; BARRACKS tạo `MELEE`, `RANGED`, `SIEGE`, sau khi xây xong; vùng xuất quân phải trống; giá xem bảng model. |
| Khai thác | `bot.harvest();` | Chỉ WORKER; đứng tại điểm tài nguyên còn trữ lượng; nhận gỗ, thịt hoặc lưu huỳnh theo loại điểm. |
| Xây doanh trại | `bot.build("barracks-blue", BuildingType.BARRACKS, Direction.RIGHT);` | Chỉ WORKER xây được công trình; ô bên phải trống; giá và thời gian xây xem bảng model. |
| Xây tháp | `bot.build("tower-blue", BuildingType.TOWER, Direction.DOWN);` | Ô bên dưới trống. |
| Xây tường | `bot.build("wall-blue", BuildingType.WALL, Direction.LEFT);` | Ô bên trái trống. |

Không xây được công trình lên điểm tài nguyên.

Đổi `Direction.RIGHT` thành `UP`, `DOWN` hoặc `LEFT` để đi lên, xuống hoặc trái.
Sau khi tạo quân mới, gọi `bot.selectUnit("worker-blue-2");` để điều khiển quân đó.
Để thử đội đỏ, dùng mã truy cập `red-token` và chọn `worker-red`.

**Tạo loại quân khác:** Thêm import sau ở đầu chương trình Desktop Code Studio:

```java
import com.antcolonywars.core.UnitType;
```

Trong hàm `run`, có thể tạo và điều khiển quân đánh xa như sau:

```java
bot.spawn("barracks-blue", "ranged-blue-1", "Linh danh xa", UnitType.RANGED, Direction.DOWN);
bot.selectUnit("ranged-blue-1");
bot.move(Direction.RIGHT);
bot.attack(Direction.RIGHT);
```

Đổi `UnitType.RANGED` thành `MELEE` (cận chiến), `SIEGE` (công thành) hoặc `WORKER` (quân thợ).
Nếu đã gọi `bot.selectUnit("ranged-blue-1")`, có thể viết ngắn `bot.attack(Direction.RIGHT)`.
Nếu không có mục tiêu trên đường bắn trong tầm, server trả `TARGET_NOT_FOUND`; nếu đồng minh đứng trước, server trả `FRIENDLY_TARGET`.
Đạn giữ tọa độ của mục tiêu tại lúc khai hỏa, đi từng ô ngang hoặc dọc bám theo đường thẳng tới đích và không đổi hướng khi mục tiêu di chuyển.
Đạn không đi chéo nên không lọt qua khe giữa hai công trình đặt chéo nhau.
Quân địch bước vào ô đạn đang bay cũng bị trúng đạn.
Công trình trên đường bay chặn đạn và nhận sát thương; công trình biến mất khi HP về 0.
TOWER tự bắn mục tiêu địch gần nhất trong phạm vi 5 ô và mỗi tháp khai hỏa tối đa một lần mỗi giây.
Projectile xuyên qua unit, HQ và building cùng phe mà không gây sát thương hoặc dừng lại.
Viewer dùng model riêng cho từng loại quân và công trình; nhãn trên model là ID thực tế, trỏ chuột vào để xem ID đầy đủ kèm `HP/HP tối đa`.

### Cách khác — chạy kịch bản có sẵn

Nếu muốn thử nhanh mà không viết Java, mở một cửa sổ PowerShell khác và chạy một kịch bản:

```powershell
.\scripts\run-demo.ps1 ResourceBuilderBot
```

| Tên thay vào lệnh | Điều quan sát được |
|---|---|
| `BlueBot` | Quân xanh di chuyển. |
| `RedBot` | Quân đỏ di chuyển. |
| `WinningScenario` | Đội xanh hạ đủ năm HQ phe SWARM và thắng. |
| `ReinforcementBot` | Khai thác tài nguyên, tạo quân mới rồi điều khiển quân đó. |
| `ResourceBuilderBot` | Quân tới điểm tài nguyên, khai thác và xây doanh trại. |

Khởi động lại máy chủ trước mỗi kịch bản độc lập.

## 5. Các khả năng người chơi có thể sử dụng

### Quân, công trình và tài nguyên

Số liệu lấy từ `game-server/src/main/resources/game-rules.yml`; chạy `node scripts/capture-guide-images.mjs` để cập nhật bảng và ảnh khi luật hoặc hình vẽ đổi.
Thời gian tính bằng nhịp; ở tốc độ mặc định 4 nhịp mỗi giây, một nhịp là 250 ms.

<!-- model-table:start -->
| Hình | Loại | Vai trò | HP | Sát thương | Tầm | Giá | Thời gian (nhịp) |
|---|---|---|---|---|---|---|---|
| <img src="images/models/worker.png" width="48" alt="WORKER"> | Thợ (`WORKER`) | Khai thác và xây công trình; HQ tạo ra. | 25 | 3 | 1 | 50 thịt | đi 2, đánh 4, luyện 12 |
| <img src="images/models/melee.png" width="48" alt="MELEE"> | Kiếm sĩ (`MELEE`) | Đánh ô kề bên; BARRACKS tạo ra. | 45 | 6 | 1 | 60 thịt, 20 gỗ | đi 2, đánh 4, luyện 16 |
| <img src="images/models/ranged.png" width="48" alt="RANGED"> | Cung thủ (`RANGED`) | Bắn xa hơn quân cận chiến; BARRACKS tạo ra. | 30 | 5 | 4 | 45 thịt, 25 gỗ | đi 2, đánh 5, luyện 18 |
| <img src="images/models/siege.png" width="48" alt="SIEGE"> | Xe nỏ (`SIEGE`) | Sát thương cao, tốn cả thịt và gỗ, quay theo hướng đi; BARRACKS tạo ra. Chiếm 2×2 ô. Gây ×2 sát thương lên công trình. | 50 | 12 | 6 | 60 thịt, 100 gỗ | đi 4, đánh 10, luyện 30 |
| <img src="images/models/boss.png" width="48" alt="BOSS"> | Trùm hang (`BOSS`) | Trung lập, do map script đặt; đuổi đánh quân trong 3 ô, không đánh công trình, hết mục tiêu thì về chỗ canh. Chiếm 2×2 ô. | 300 | 15 | 1 | — | mỗi 4 nhịp một hành động |
| <img src="images/models/hq.png" width="48" alt="HQ"> | Nhà chính (`HQ`) | Tạo WORKER; mất HQ là đội thua. | 1500 | — | — | — | — |
| <img src="images/models/barracks.png" width="48" alt="BARRACKS"> | Trại lính (`BARRACKS`) | Tạo MELEE, RANGED và SIEGE. | 600 | — | — | 150 gỗ | xây 40 |
| <img src="images/models/tower.png" width="48" alt="TOWER"> | Tháp (`TOWER`) | Tự bắn mục tiêu địch trong tầm, mỗi phát cách nhau 1 giây. | 450 | 6 | 5 | 100 gỗ | xây 32 |
| <img src="images/models/wall.png" width="48" alt="WALL"> | Tường (`WALL`) | Chặn đường đi và đạn của địch. | 300 | — | — | 10 gỗ | xây 8 |
| <img src="images/models/bridge.png" width="48" alt="BRIDGE"> | Cầu (`BRIDGE`) | Chỉ xây trên sông; quân đi qua được, đạn bay qua; chỉ thợ (đội nào cũng được) phá được, cầu sập thì quân trên cầu chết đuối. | 150 | — | — | 40 gỗ | xây 16 |
| <img src="images/models/mine.png" width="48" alt="MINE"> | Địa lôi (`MINE`) | Phe địch không thấy; quân bất kỳ bước lên thì nổ, gây sát thương lên mọi thứ trong 3×3 ô. | 1 | 30 | 3×3 | 10 gỗ, 20 lưu huỳnh | xây 8 |
| <img src="images/models/wood.png" width="48" alt="WOOD"> | Mỏ gỗ (`WOOD`) | Mỗi lệnh khai thác lấy 8 gỗ. | — | — | — | — | khai thác 4 |
| <img src="images/models/meat.png" width="48" alt="MEAT"> | Mỏ thịt (`MEAT`) | Mỗi lệnh khai thác lấy 8 thịt. | — | — | — | — | khai thác 4 |
| <img src="images/models/sulfur.png" width="48" alt="SULFUR"> | Mỏ lưu huỳnh (`SULFUR`) | Mỗi lệnh khai thác lấy 8 lưu huỳnh; dùng để chế tạo địa lôi. | — | — | — | — | khai thác 4 |
| <img src="images/models/projectile.png" width="48" alt="PROJECTILE"> | Mũi tên (`PROJECTILE`) | Bay mỗi nhịp một ô theo đường thẳng tới ô đích; sát thương theo quân bắn. | — | — | — | — | — |
<!-- model-table:end -->

### Bản đồ và hệ tọa độ

![Các vùng trên bản đồ 12×12](images/board-12-zones.png)

1. **HQ** của đội 1, đặt ở góc bản đồ.
2. **Mỏ gỗ** gần HQ nhất.
3. **Mỏ thịt** gần HQ nhất.
4. **Bãi trống** giữa bản đồ, nơi hai bên dễ chạm trán.
5. **Đường tiến quân** tới HQ địch xa nhất.

![Các vùng trên bản đồ 50×50](images/board-50-zones.png)

Bản đồ 50×50 có 10 đội, HQ đặt ở góc và dọc mép bản đồ.

1. **Căn cứ** của đội 1: HQ, quân thợ và hai mỏ riêng của đội.
2. **Vùng giữa** bản đồ.
3. **Đường tiến quân** tới HQ địch xa nhất.

![Hệ tọa độ, hướng đi và đường đạn](images/board-12-coords.png)

- Gốc `(0,0)` là ô trên cùng bên trái; `x` tăng sang phải, `y` tăng xuống dưới.
- `UP` giảm `y`, `DOWN` tăng `y`, `LEFT` giảm `x`, `RIGHT` tăng `x`.
- Các ô đỏ là đường đạn từ ô viền trắng tới đích: mỗi bước đi một ô ngang hoặc dọc, bám sát đường thẳng.

### Quan sát trận đấu

![Màn trận đấu](images/ui-arena.png)

1. **Bản đồ:** lăn chuột để phóng to, kéo để di chuyển; rê chuột lên đối tượng để xem tên, ID và HP.
2. **Phóng to:** nút −/+ và **Vừa khung**.
3. **Thông tin trận** (nút góc trên bên trái): trạng thái, mã trận, mã ghép Desktop, tốc độ, lượt cập nhật, đội thắng và nhịp mô phỏng.
4. **Nhật ký lệnh** (nút góc trên bên trái): lệnh vừa chạy của đội mình, lọc chỉ lỗi.
5. **Tài nguyên:** gỗ, thịt và lưu huỳnh của đội mình.
6. **Lực lượng:** số quân trên giới hạn, số quân từng loại và số công trình từng loại của đội; bấm bot trên bản đồ để xem hàng chờ lệnh.

Mỗi phe chỉ thấy trong ánh đuốc của mình: công trình và nhà chính soi 10 ô, thợ 7 ô, kiếm sĩ và cung thủ 4 ô, xe nỏ 8 ô, đồng minh cùng phe chung tầm nhìn.
Ngoài vùng sáng bản đồ tối đi, chỉ còn địa hình, vị trí mỏ và công trình địch đã thấy vẽ mờ; `bot.state()` cũng chỉ có những gì phe mình thấy.
Khán giả thấy toàn bản đồ và chọn **Tầm nhìn** ở góc trên bên trái để xem như một đội.

Nút **Hướng dẫn** cạnh nhật ký lệnh liệt kê lệnh Java cho từng việc: chọn bot, đi, tấn công, khai thác, xuất quân, xây dựng, kèm chức năng của lệnh; mục **Chi tiết** ghi điều kiện, các ý cần biết và lệnh mẫu.

- [x] Mở bản đồ và xem trạng thái kết nối.
- [x] Xem vị trí, tên, loại quân và HP của từng quân.
- [x] Xem nhà chính của 10 đội và điểm sinh lực còn lại.
- [x] Xem điểm tài nguyên cùng số lượng còn lại; mỏ ngoài vùng sáng hiện `?`.
- [x] Không thấy quân, công trình và mũi tên của phe địch ngoài ánh đuốc của phe mình; công trình địch đã thấy vẫn hiện mờ.
- [x] Khán giả đổi **Tầm nhìn** giữa toàn bản đồ và từng đội.
- [x] Xem số gỗ, thịt và lưu huỳnh hiện có của đội mình trong mục Tài nguyên.
- [x] Không nhận được kho tài nguyên của đội khác, kể cả đồng minh.
- [x] Bấm vào quân, HQ hoặc công trình của đội mình để xem hàng chờ lệnh và xóa toàn bộ lệnh đang chờ.
- [x] Xem lệnh bị từ chối màu cam trong nhật ký lệnh, kèm lý do và số lệnh bị bỏ theo.
- [x] Xem BARRACKS, TOWER và WALL trên bản đồ.
- [x] Xem thanh máu dưới mỗi quân, HQ và công trình: xanh trên 60 %, vàng trên 30 %, đỏ khi thấp hơn.
- [x] Xem đèn ở góc trên bên phải bot của đội mình: xám là rảnh, xanh là còn lệnh chờ, cam là vừa bị từ chối lệnh.
- [x] Đọc số cột phía trên và số hàng bên trái bản đồ để đếm ô khi viết lệnh MOVE.
- [x] Phóng to bằng lăn chuột, nút −/+ ở góc dưới bên phải hoặc phím `+`, `-`; bấm **Vừa khung** hoặc phím `0` để xem cả bản đồ; kéo chuột để di chuyển.
- [x] Xem quân trượt sang ô mới, nháy đỏ kèm số HP mất khi trúng đòn, vỡ thành mảnh khi bị phá; HQ bị phá để lại tàn tích mờ.
- [ ] Xem đạn bay từ quân bắn tới mục tiêu.
- [ ] Ẩn tab rồi quay lại khi trận đang chạy: bản đồ nhảy thẳng tới trạng thái mới, không chạy bù hiệu ứng.
- [x] Theo dõi số lần thay đổi trạng thái của trận đấu.
- [x] Theo dõi đội thắng khi toàn bộ HQ của phe đối phương bị phá hủy.

### Di chuyển và chờ lượt

- [x] Chọn quân đang điều khiển.
- [x] Di chuyển quân lên một ô.
- [x] Di chuyển quân sang phải một ô.
- [x] Di chuyển quân xuống một ô.
- [x] Di chuyển quân sang trái một ô.
- [x] Chờ một lượt mà không đổi vị trí.
- [x] Bị từ chối khi đi ra ngoài bản đồ.
- [x] Bị từ chối khi đi vào ô đã bị chiếm.

### Tấn công và kết thúc trận

- [x] Tấn công quân đối phương trong tầm.
- [x] Tấn công nhà chính đối phương trong tầm.
- [x] Gọi `bot.hit()` để tự đánh địch gần nhất, ưu tiên quân; không có ai thì bot đứng yên một nhịp.
- [x] Gọi `bot.hit(x, y)` để bắn chéo vào đối tượng ở ô chỉ định trong tầm.
- [x] Nhìn thấy projectile di chuyển theo nhịp mô phỏng mặc định 250 ms.
- [x] Làm giảm HP của mục tiêu.
- [x] Hạ quân đối phương khi HP về 0.
- [x] Phá nhà chính và kết thúc trận.
- [x] Bị từ chối khi tấn công đồng đội, mục tiêu không tồn tại hoặc mục tiêu ngoài tầm.
- [x] Quân RANGED có tầm tấn công xa hơn loại cơ bản.
- [x] Quân SIEGE gây sát thương cao hơn loại cơ bản.

### Tạo thêm quân

- [x] Tạo quân mới cạnh nhà chính của đội mình.
- [x] Đặt tên cho quân mới.
- [x] Tạo các loại WORKER, MELEE, RANGED và SIEGE.
- [x] Quân SIEGE chiếm footprint 2×2 khi tạo và di chuyển.
- [x] Chọn quân mới theo mã riêng và điều khiển độc lập.
- [x] Bị từ chối khi vượt giới hạn số quân của đội.
- [x] Bị từ chối khi tạo loại quân không được hỗ trợ.

### Khai thác tài nguyên

- [x] Đưa WORKER tới điểm tài nguyên.
- [x] Khai thác khi quân đứng trong khoảng cách cho phép.
- [x] Nhận tài nguyên vào kho của đội.
- [x] Làm giảm lượng tài nguyên còn lại tại node.
- [x] Bị từ chối khi đứng quá xa node.
- [x] Bị từ chối khi node đã hết tài nguyên.

### Xây dựng

- [x] Xây BARRACKS cạnh quân đang điều khiển.
- [x] Xây TOWER cạnh quân đang điều khiển.
- [x] Xây WALL cạnh quân đang điều khiển.
- [x] Trừ đúng chi phí xây dựng khỏi kho tài nguyên.
- [x] Bị từ chối khi không đủ tài nguyên.
- [x] Bị từ chối khi ô xây ngoài bản đồ, đã bị chiếm hoặc không kề quân.
- [~] Công trình có vị trí, loại và HP, nhưng chưa sản xuất quân hoặc tự phòng thủ.

### Giới hạn khi chơi

- [x] Mỗi bot chạy một lệnh khi xong lệnh trước; lệnh khác xếp hàng chờ.
- [x] Mỗi bot giữ tối đa 40 lệnh chờ; lần gửi vượt giới hạn bị từ chối phần của bot đó.
- [x] Hai chương trình cùng điều khiển một đội nối lệnh vào chung hàng chờ của từng bot.
- [x] Lệnh lỗi chỉ bỏ các lệnh sau của cùng bot trong cùng lần gửi.
- [x] Trận kết thúc thì mọi hàng chờ được xóa.

### Account, lobby và dữ liệu đã lưu

- [x] Đăng ký account và đăng nhập để nhận session token.
- [x] Join BLUE hoặc RED trước khi dùng session token điều khiển quân.
- [x] Năm account cùng team điều khiển chung state và chung hàng chờ của từng bot.
- [x] Account thứ sáu bị từ chối khi team đã đủ chỗ.
- [x] Reconnect nhận lại snapshot mới nhất; `matchId` tách biệt giữa các match.
- [x] Snapshot cùng event history được ghi vào H2 qua Flyway migration.
- [x] State đã lưu được nạp lại và tiếp tục revision, processed command cùng simulation state.
- [x] Desktop đăng nhập khi Pair và nhận token điều khiển riêng cho tài khoản trong trận.
- [x] Vào phòng chờ chỉ cần mã trận; người mới ngồi ghế khán giả rồi chọn ô trống, khi trận đã chạy thì không đổi vị trí được.
- [~] Demo token `blue-token`/`red-token` vẫn dùng được cho `match-default`.

## 6. Những khả năng chưa có

- [ ] Công trình tự sản xuất quân; TOWER đã tự bắn trong tầm 5.
- [x] Hai match chạy đồng thời với route WebSocket riêng và endpoint tick latency.
- [~] Load gate 400 match-tick đã có trong test; chưa phải benchmark production nhiều máy.
- [ ] Matchmaking, xác minh email, quên mật khẩu, quản lý/thu hồi session.
- [ ] Backup, HA và database production.
- [ ] Kiểm tra hình ảnh trên nhiều trình duyệt hoặc thiết bị.

## 7. Mẫu ghi nhận một lần kiểm thử

### Thông tin lần kiểm thử

- Ngày/giờ:
- Người kiểm thử:
- Nhánh và commit:
- Hệ điều hành:
- Trình duyệt:
- Đội và token:
- Kết quả: `[ ] ĐẠT` `[ ] ĐẠT CÓ GIỚI HẠN` `[ ] KHÔNG ĐẠT`

### Danh sách hành động

- [ ] Kết nối vào đội.
- [ ] Di chuyển lên, phải, xuống hoặc trái.
- [ ] Chờ lượt.
- [ ] Tấn công quân hoặc nhà chính.
- [ ] Tạo quân mới.
- [ ] Chọn và điều khiển quân mới.
- [ ] Khai thác điểm tài nguyên.
- [ ] Xây BARRACKS, TOWER hoặc WALL.
- [ ] Thử một hành động không hợp lệ và xác nhận trạng thái không đổi.
- [ ] Chạy kịch bản thắng hoặc kịch bản xây dựng.

### Ghi nhận kết quả

| Hành động | Kết quả | Trạng thái trước/sau | Thông báo lỗi | Bằng chứng |
|---|---|---:|---|---|
| Kết nối | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Di chuyển | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Chờ lượt | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Tấn công | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Tạo quân | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Khai thác | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Xây dựng | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Hành động không hợp lệ | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |

## 8. Kiểm tra tự động trước khi kiểm tra bằng tay

```powershell
.\scripts\test-all.ps1
```

Không kết luận rằng hình ảnh, thao tác thực tế hoặc khả năng chịu tải đã đạt chỉ dựa trên kiểm tra tự động.
Mỗi phase mới phải cập nhật phần khả năng người chơi, cách điều khiển, kịch bản và mẫu ghi nhận trong tài liệu này.
