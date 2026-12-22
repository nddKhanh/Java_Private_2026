# Ant Colony Wars

MVP game chiến thuật 2D trong đó chương trình Java gửi command và Phaser hiển thị state do server xác nhận theo thời gian thực.

**Trạng thái:** Phase 00–05, Desktop D00–D05 và R1–R6 `VERIFIED`; R8.1–R8.4 đã triển khai trong web viewer.

README cấp gốc [`../README.md`](../README.md) chỉ hướng dẫn người mới tải repo và chơi màn hướng dẫn offline; tài liệu này là tài liệu kỹ thuật đầy đủ.
`GUIDE.md` chỉ liệt kê khả năng người chơi có thể cảm nhận và cách tương tác hiện tại, không liệt kê chi tiết triển khai hệ thống.

### Quy tắc đồng bộ tài liệu

- Thay đổi cách dùng, chức năng, trạng thái hoặc quy trình thì cập nhật đồng thời `GUIDE.md`, `README.md` này và `CHANGELOG.md`; README cấp gốc chỉ sửa khi cách cài hoặc cách chơi màn hướng dẫn đổi.
- Thay đổi làm lệch phase, tiêu chí nghiệm thu hoặc giới hạn kiểm chứng thì cập nhật thêm `roadmap.md`, `PROGRESS.md` và `../plan.md`.
- Mỗi thay đổi tài liệu giữ link, command, số test và trạng thái chức năng nhất quán giữa các file liên quan.
- Sau khi cập nhật, chạy `git diff --check` và ghi commit bằng tiếng Anh, không thêm trailer `Co-Authored-By`.

## Chức năng hiện có

- Chức năng gồm MOVE, WAIT, ATTACK, SPAWN, HARVEST, AUTO_HARVEST, BUILD và GET_STATE; SPAWN hỗ trợ WORKER, MELEE, RANGED và SIEGE.
- ATTACK có ba cách: `hit()` tự đánh địch gần nhất trong tầm, ưu tiên quân rồi mới tới công trình, không có ai thì đứng yên một nhịp; `hit(hướng)` đánh mục tiêu đầu tiên theo hướng; `hit(x, y)` đánh đối tượng ở ô chỉ định.
- Tầm đánh tính bằng số ô ngang cộng số ô dọc; đạn bay thẳng tới ô đích, kể cả chéo, mỗi nhịp đi 3 ô, và dừng ở ô cấm hoặc đối tượng địch đầu tiên trên đường.
- Đạn của mọi quân và Tháp canh bay xuyên quân, nhà chính và công trình đồng minh.
- Server là nguồn sự thật duy nhất cho vị trí, HP, damage, resource, building, revision và winner.
- Mỗi unit, HQ và công trình có hàng chờ lệnh riêng trên server; bot chạy lệnh kế tiếp khi xong lệnh trước.
- Mỗi lệnh mất số nhịp theo luật: quân đi nhanh chậm khác nhau, có thời gian hồi giữa hai đòn, khai thác, xây và luyện quân đều mất thời gian.
- Công trình đang xây hiện dạng mờ, nhận đòn nhưng chưa hoạt động; thợ bận tới khi xây xong.
- Mỗi ô chỉ chứa tối đa một quân; mọi quân đi qua được ô mỏ, công trình không đè lên mỏ còn trữ lượng; xe nỏ gây gấp đôi sát thương lên công trình và nhà chính.
- Chủ phòng chỉnh tốc độ trận từ 1 đến 8 nhịp mỗi giây, mặc định 4 nhịp mỗi giây (250 ms một nhịp).
- Mỗi lần Run chỉ nối lệnh vào cuối hàng chờ; lệnh lỗi khi tới lượt sẽ bỏ các lệnh còn lại của đúng bot đó trong đúng lần gửi đó.
- Bấm vào bot của đội mình trên viewer để xem hàng chờ và xóa toàn bộ lệnh đang chờ; lệnh bị từ chối hiện dòng ✗ kèm lý do trong khung Kết quả chạy.
- Account, đăng nhập, lobby team, session token và H2/Flyway phục hồi state cùng lịch sử trận sau khi khởi động lại.
- 10 đội chia 2 phe, nhiều match độc lập, tối đa 5 account cùng đội và reconnect theo snapshot mới nhất.
- Web có đăng ký/đăng nhập, tạo trận từ JSON map script, tìm trận bằng mã, phòng chờ theo slot và bảng trạng thái trận.
- Một máy phát server và viewer để nhiều máy cùng Wi-Fi truy cập trực tiếp, không qua dịch vụ trung gian.
- Desktop chạy ngầm trên máy người chơi: nhận yêu cầu từ trang web qua `127.0.0.1`, biên dịch và chạy `Main.java` đã lưu, rồi trả lỗi hoặc output về khung **Kết quả chạy**.
- Tài nguyên gồm gỗ, thịt và lưu huỳnh: quân tốn thịt, công trình tốn gỗ, SIEGE tốn cả thịt và gỗ, địa lôi tốn thêm lưu huỳnh; mỗi đội chỉ nhận kho của chính đội mình, kể cả với đồng minh.
- HQ tự đặt ở góc và dọc mép bản đồ; mỗi đội nhận một quân thợ ở ô ngẫu nhiên sát HQ cùng mỏ gỗ, mỏ thịt và mỏ lưu huỳnh.
- Map script khai địa hình theo lưới ký tự: ô cấm chặn mọi thứ, sông chặn quân và công trình nhưng để đạn bay qua.
- Thợ xây cầu trên sông để quân đi qua; thợ của đội nào cũng phá được cầu, cầu sập thì quân trên cầu chết đuối.
- Địa lôi ẩn với phe địch và nổ lên 3×3 ô khi có quân bất kỳ bước lên.
- Mỗi phe chỉ thấy trong ánh đuốc của mình: tháp canh soi 12 ô, nhà chính, đuốc và công trình khác soi 10 ô, thợ 7 ô, kiếm sĩ và cung thủ 4 ô, xe nỏ 8 ô; quân, boss và mũi tên của phe khác ngoài vùng sáng không được gửi tới người chơi, kể cả bot Java.
- Ánh sáng không xuyên ô cấm, đá và công trình của bất kỳ ai (trừ cầu, địa lôi và đuốc): phía sau vật cản tối, mặt quay về nguồn sáng vẫn sáng; server tính vùng sáng cho người chơi (`Sightlines.java`), viewer tính cho khán giả bằng cùng cách (`vision.ts`), hai bên kiểm chung `game-web/tests/fixtures/light-cases.json`.
- Viewer phủ tối ngoài vùng sáng và giữ mờ công trình địch đã thấy; khán giả thấy toàn bản đồ và chọn được tầm nhìn của một đội.
- Màn **Tạo trận** có sẵn bản đồ mẫu "Hang hai cánh" 80×80 cho 10 đội, mỗi đội 5 người; script sinh bản đồ là `scripts/generate-cave-map.mjs`.
- Boss trung lập 2×2 do map script đặt, canh mỏ: đuổi đánh quân trong 4 ô với nửa tốc độ, không đánh công trình, hết mục tiêu thì về chỗ canh.
- Viewer vẽ bản đồ như hang đá có đuốc cùng model SVG tự vẽ theo màu đội; có thanh máu, đèn trạng thái bot, số tọa độ, phóng to và kéo, mũi tên bay thẳng, quầng sáng theo tầm nhìn, hiệu ứng trúng đòn, bị phá và mìn nổ; font và model nằm trong repo.
- Thông số cân bằng (HP, sát thương, tầm, giá, tháp, tốc độ đạn, kinh tế) nằm trong `game-server/src/main/resources/game-rules.yml`.

## Kiến trúc

```text
Java bot → batch → GameClient → WebSocket /game → hàng chờ của từng bot → nhịp mô phỏng → Game Core → STATE_UPDATED → Phaser
```

Server là nguồn sự thật duy nhất cho movement, damage, HP và winner.
Phaser chỉ render snapshot và không tự tính gameplay.
Bot có thể spawn `WORKER`, `MELEE`, `RANGED`, `SIEGE`; lệnh attack không kèm gì thì server chọn địch gần nhất trong tầm (quân trước, công trình sau, bỏ qua cầu và đá), kèm `direction` thì chọn mục tiêu đầu tiên trên đường bắn, kèm `targetX`/`targetY` thì đánh đối tượng ở ô đó.
Tầm đo theo khoảng cách Manhattan như tháp; attack tự chọn không có ai trong tầm thì được chấp nhận, không bắn và chỉ giữ bot một nhịp.
HQ chỉ sản xuất WORKER; BARRACKS sản xuất MELEE, RANGED và SIEGE.
Projectile giữ tọa độ đích lúc khai hỏa, đi từng ô ngang hoặc dọc theo đường thẳng, mỗi nhịp 3 ô (`projectile.cells-per-tick` trong `game-rules.yml`), bị công trình địch và ô cấm chặn, bay qua sông và cầu, không đuổi theo mục tiêu.
TOWER tự bắn mục tiêu địch gần nhất trong phạm vi 5 ô, bỏ qua cầu, địa lôi và đá.
Map script khai `terrain` (`.` đất, `#` ô cấm, `~` sông), `bosses` và `rocks` (danh sách `{"x", "y"}` của đá phá được, thuộc đội trung lập NEUTRAL); quân chỉ đi trên đất hoặc cầu, cầu chỉ xây trên sông, công trình khác chỉ xây trên đất.
Mọi quân đi qua được ô mỏ, chỉ WORKER khai thác được; công trình không đè lên mỏ còn trữ lượng.
`AUTO_HARVEST` giữ đầu hàng chờ và chạy từng bước `MOVE` tới mỏ gần nhất trong 2 ô, rồi mới thành một `HARVEST`.
Đạn của SIEGE gây sát thương mọi địch trong 2×2 ô; tự bắn thì server chọn 2×2 ô nhiều địch nhất, ưu tiên quân.
Đội mất HQ thì kết nối của đội thành khán giả và `BotBrain` điều khiển quân còn lại.
Chỉ WORKER tấn công được cầu, của đội nào cũng được; cầu về 0 HP thì quân đứng trên đó chết đuối.
Đá (`ROCK`, 6 HP) chặn quân và mọi đường đạn; chỉ WORKER (3 sát thương mỗi giây) và SIEGE (24 lên công trình) phá được khi ngắm đúng nó bằng hướng hoặc ô, không ai xây được đá và đá vỡ không rơi tài nguyên.
Mỗi phe chỉ nhận quân, boss, mũi tên, HQ và công trình của phe khác nằm trong ánh đuốc của mình; mỏ chưa từng được phe chiếu sáng không được gửi, mỏ đã thấy mà ngoài vùng sáng thì không có `amount`.
Bán kính nằm ở khối `vision` của `game-rules.yml` (`headquarters`, `buildings`, `building-types` theo loại công trình, `units` theo loại quân), đo theo hình tròn từ ô gần nhất của nguồn sáng; `STATE_UPDATED` gửi kèm `vision` để viewer phủ tối, khán giả nhận state đầy đủ.
Kết nối mở với `delta=1` nhận `STATE_UPDATED` đầy đủ một lần, sau đó `STATE_DELTA` chỉ chứa phần thay đổi; định dạng ghi ở `StateDelta.java` và `stateDelta.ts`.
Kết nối không có `delta=1`, như SDK Java, luôn nhận `STATE_UPDATED` đầy đủ.
Địa lôi tốn gỗ và lưu huỳnh, bị ẩn khỏi state gửi cho phe địch, nổ khi có quân bất kỳ bước lên: trong 3×3 ô, WORKER, MELEE và RANGED chết ngay, SIEGE, BOSS, công trình và HQ mất `damage` máu; mọi người xem trận, kể cả phe địch, nhận vị trí vụ nổ trong `explosions` của `STATE_UPDATED`.
Boss thuộc đội trung lập `NEUTRAL`, server tự điều khiển: đuổi và đánh quân trong 4 ô (bằng tầm cung, xe nỏ vẫn bắn được từ ngoài tầm này), cứ 4 nhịp hành động một lần, không đánh công trình hay HQ, hết mục tiêu thì về ô canh.
Web viewer có đăng ký/đăng nhập, tạo/tìm trận, phòng chờ theo đội có mã trận, cột tài nguyên và lực lượng, hàng chờ lệnh, nút **Chạy** cùng các bảng kết quả chạy và thông tin trận mở từ góc màn hình.
Bản đồ vẽ như hang đá có đuốc, dùng model SVG và font Be Vietnam Pro lưu trong `game-web`, hiện tọa độ, thanh máu theo `maxHp` server gửi, đèn trạng thái bot, quân lướt theo nhịp trận, hiệu ứng trúng đòn, bị phá và mìn nổ, và phóng to/kéo được.
Khi chạy `start-web.ps1`, viewer mở trên mọi địa chỉ mạng để các máy cùng Wi-Fi truy cập bằng IPv4 của máy chủ.

Desktop là tiến trình chạy ngầm không có giao diện, biên dịch và chạy source Java local trong JVM con rồi tái sử dụng `GameClient` để điều khiển server.

```text
Main.java đã lưu → nút Chạy trên web → POST 127.0.0.1:17321/run → Java Compiler API → child JVM → GameClient → WebSocket → server → Phaser
```

Trang web gửi cho Desktop địa chỉ WebSocket, mã trận, session token của tài khoản đang đăng nhập và thư mục project; Desktop đọc `src/main/java/Main.java` trong thư mục đó và trả `{ ok, output }`.
Desktop chỉ nhận yêu cầu có `Origin` là máy đó hoặc địa chỉ mạng nội bộ, trả `Access-Control-Allow-Private-Network` cho preflight của Chrome và Edge, chạy một lần mỗi lúc và dừng JVM con sau 30 giây.
Game server chỉ nhận batch command, không nhận source hoặc class Java.

Mỗi lần Run gom các hành động thành một batch rồi nối vào cuối hàng chờ của từng bot; server xác nhận ngay khi đã xếp lệnh.
Mỗi unit, HQ và công trình có hàng chờ lệnh riêng trên server; bot chạy lệnh kế tiếp khi xong lệnh trước.
Mỗi lệnh giữ bot bận theo số nhịp trong `game-rules.yml` (`move-ticks`, `attack-ticks`, `train-ticks`, `build-ticks`, `harvest-ticks`); hàng chờ giữ bộ đếm này trong bộ nhớ.
BUILD đặt giàn giáo với một phần năm HP, server tự gửi `COMPLETE` khi hết thời gian xây; SPAWN từ công trình đang xây chờ tới khi xong.
Lệnh lỗi khi tới lượt bỏ các lệnh còn lại của đúng bot đó trong đúng lần gửi đó; lệnh của lần gửi khác và của bot khác vẫn chạy.
Lệnh không đọc được bị từ chối ngay khi gửi, cùng các lệnh sau nó của cùng bot.
Lệnh SPAWN hoặc lệnh của quân chưa tồn tại chờ tới khi lệnh xây hoặc lệnh tạo quân trước nó trong cùng lần gửi chạy xong.
Mỗi bot giữ tối đa 40 lệnh chờ và mỗi lần gửi tối đa 256 lệnh, cấu hình trong `game-rules.yml`; lần gửi làm hàng chờ của một bot vượt giới hạn thì phần của bot đó bị từ chối.
Khi trận kết thúc, mọi hàng chờ được xóa.

## Yêu cầu

- Windows 10 bản 1803 trở lên, Windows 11 hoặc Ubuntu, 64-bit.
- JDK 21 đến 25 và Node.js 22.18 trở lên; thiếu thì `start.bat` và `start.sh` tải vào `.tools/`.
- PowerShell 5.1 hoặc PowerShell 7 nếu dùng các script `.ps1`.
- Internet ở lần tải Maven và npm dependency đầu tiên.

## Chạy bằng một lệnh

```powershell
.\start.bat
```

Trên Ubuntu:

```bash
bash start.sh
```

`start.bat` và `start.sh` tìm hoặc tải Node.js rồi gọi `scripts/play.mjs`; không tệp nào dùng PowerShell.
`play.mjs` chuẩn bị JDK, build phần đã đổi, chạy server và Desktop, rồi mở trang offline, trang online và `Main.java`.
Server phát luôn trang đã build trên cổng 8080, hoặc cổng trống kế tiếp khi 8080 bận.
`mvnw.cmd` và `mvnw` tải Maven vào `.mvn/` bằng `curl` và `tar`.
Trên Windows, thư mục game có dấu tiếng Việt hoặc ký tự đặc biệt thì được gắn thành ổ ảo bằng `subst` trong lúc chạy.
Khi bắt đầu, `play.mjs` cảnh báo nếu thư mục game nằm trong OneDrive hoặc có tệp của repo đã bị xóa.
Khi sẵn sàng, nó in địa chỉ IPv4 trong mạng LAN để máy khác cùng Wi-Fi mở.
Log nằm ở `.tools/logs/`.

| Tùy chọn | Tác dụng |
|---|---|
| `--fresh` | Dùng database trong bộ nhớ, không đụng dữ liệu đã lưu |
| `--ide` | Hỏi lại chương trình mở `Main.java` |
| `--no-open` | Không mở trình duyệt và chương trình viết code |

## Chạy từng phần khi phát triển

Mở PowerShell tại thư mục gốc của project.

Terminal thứ nhất chạy server:

```powershell
.\scripts\start-server.ps1
```

Server mặc định lưu account, lobby và snapshot vào `game-server/data/ant-colony-wars.mv.db`.
Trận đã kết thúc bị xóa sau 1 giờ, phòng hoặc trận không ai dùng bị xóa sau 24 giờ.
Muốn chạy một trận tạm thời từ state seed mà không đọc hoặc sửa database đã lưu, dùng `.\scripts\start-server.ps1 -Fresh`.

Terminal thứ hai chạy Phaser viewer:

```powershell
.\scripts\start-web.ps1
```

Máy chủ mở `http://localhost:5173/`; các máy cùng Wi-Fi mở `http://IP_MAY_CHU:5173/` và chờ trạng thái `Đang trực tuyến`.
Ví dụ: `http://192.168.1.23:5173/`.

Đăng ký bằng username/password trên web.
Sau khi đăng nhập, chọn **Tạo trận** để nhập JSON map script hoặc **Tìm trận** để nhập mã trận.
Phòng chờ hiển thị mã trận, slot tài khoản của từng đội, ghế khán giả và nút bắt đầu dành cho chủ phòng.
Người mới vào ngồi ghế khán giả rồi bấm vào một ô trống để vào đội; ghế khán giả không giới hạn số người.
Trước khi bắt đầu có thể đổi đội hoặc ra ghế khán giả.
Khi trận đã chạy, mọi vị trí được giữ cố định để không ai đổi đội mà xem được hàng chờ lệnh của đội khác.

Terminal thứ ba chạy một bot mẫu:

```powershell
.\scripts\run-demo.ps1 BlueBot
.\scripts\run-demo.ps1 RedBot
```

Viewer phải cập nhật vị trí, revision và command log mà không cần refresh.

## Chạy Desktop

Desktop biên dịch và chạy chương trình Java điều khiển quân trên máy người chơi; người chơi viết code trong IDE và bấm **Chạy** trên trang trận đấu.
Khởi động server và Phaser viewer như phần trên.
Sau đó mở terminal thứ ba và để nó chạy suốt trận:

```powershell
.\scripts\start-desktop.ps1
```

Script chỉ chạy Maven khi mã của Desktop hoặc các module nó dùng đã đổi; thêm `-Rebuild` để ép build lại.

1. Mở `student-bot-template` bằng IntelliJ với JDK 21, sửa `src/main/java/Main.java` rồi lưu.
   Tệp mẫu đã import sẵn `java.util.*`, `java.util.stream.*`, `com.antcolonywars.core.*` và `GameState`.
2. Trên trang trận đấu của chính máy này, bấm **Chạy**.
3. Khung **Kết quả chạy** dưới bản đồ hiện lỗi biên dịch, output Java và mỗi lệnh một dòng ✓ hoặc ✗ kèm tên quân, ví dụ `Kiếm sĩ (m1)`.
4. Quan sát Phaser cập nhật theo từng nhịp; bấm vào bot để xem hàng chờ của nó.

**⚙ Cài đặt** của khung có ô **Thư mục project** cho project ở thư mục khác, tùy chọn xóa code trong `main` sau khi chạy và tùy chọn đặt khung lên trên bản đồ; trình duyệt nhớ các lựa chọn này trên máy đó.
API ngắn gồm `select`, `go`, `hit`, `mine` (tự động), `harvest` (thủ công), `build`, `spawn`, `stay` và `state`; hướng viết bằng chữ như `"right"` hoặc bằng số.

## Đánh với bot

`BotBrain` quyết định cho một đội, chỉ từ phần trạng thái đội đó soi thấy, và gửi lệnh qua hàng chờ như người chơi.
`BotEconomy` trừ phần tài nguyên bot Dễ và Vừa bị hụt, và giữ kho đầy khi mọi mỏ đã hết để trận luôn kết thúc được.
`BotCollapse` mở giai đoạn sụp đổ 300 nhịp sau đó: phá tường, tháp, doanh trại và làm sáng cả bản đồ (xem [GUIDE](GUIDE.md#giai-đoạn-sụp-đổ)).
`POST /api/bot-match` mở trận một mình với bot, giữ trong bộ nhớ server.
`POST /api/lobbies/bots` tạo phòng có bot; `POST /api/lobbies/{matchCode}/bots` thêm hoặc bỏ bot, `POST /api/lobbies/{matchCode}/pause` tạm dừng.
Bản đồ nằm ở `game-server/src/main/resources/bot/`, sinh bằng `scripts/generate-bot-maps.mjs` (2 đội) và `scripts/generate-bot-team-maps.mjs` (3–5 đội).
Sau khi sinh lại bản đồ mẫu thì chạy `scripts/enrich-cave-maps.mjs` một lần để thêm mỏ, sông và mỏ giấu.
Trận nhiều người cho mỗi đội tối đa `max(30, số người × 10 / số đội)` quân; trận với bot không giới hạn.

## Màn hướng dẫn

Bật server, web và Desktop như trên rồi bấm **Chơi màn hướng dẫn** ở sảnh; không cần tài khoản.
`POST /api/tutorial` tạo một trận hướng dẫn riêng trong bộ nhớ server cho trình duyệt đó; tải lại trang thì tiếp tục đúng trận.
Màn có 20 bước, kịch bản (bản đồ, luật ghi đè, nhóm địch, lời dẫn, code mẫu, điều kiện xong) nằm ở `game-server/src/main/resources/tutorial/tutorial.json`; sửa tệp này thì khởi động lại server.
Phần bản đồ chưa mở là đá trong trạng thái trận và không được gửi về người chơi.
`spawn(id, type, dir)` dùng HQ hoặc BARRACKS đã chọn làm nguồn sản xuất.
API đầy đủ phải truyền `sourceId`; overload cũ không có nguồn sẽ báo lỗi tại client trước khi gửi request.
Desktop chỉ gửi batch sau khi chương trình kết thúc bình thường.
Lệnh lỗi khi tới lượt chạy hiện trong khung Kết quả chạy trên viewer; lệnh đã vào hàng chờ được hủy bằng nút xóa hàng chờ trên viewer.

## Account và lobby team

REST API hỗ trợ đăng ký qua `POST /api/accounts`, đăng nhập qua `POST /api/sessions`, xem account qua `GET /api/lobby/me` và join team qua `PUT /api/lobby/membership`.
Web viewer gọi trực tiếp các API này; display name mặc định bằng username nên form đăng ký chỉ cần username/password.
Lobby động dùng `POST /api/lobbies`, `POST /api/lobbies/join`, `GET /api/lobbies/{matchCode}`, `POST /api/lobbies/{matchCode}/seat` và `POST /api/lobbies/{matchCode}/start`.
`seat` nhận `teamId` của đội muốn ngồi, hoặc `null` để ra ghế khán giả.
Mật khẩu được lưu bằng BCrypt; session token trả về cho client chỉ được lưu dưới dạng SHA-256 trong database.
Sau khi join team, dùng session token làm tham số thứ hai của `GameClient.connect`/`GameBots.connect`.
Tối đa 5 account có thể join cùng team và dùng chung unit cùng state server-authoritative; account thứ 6 nhận lỗi `TEAM_FULL`.
Các demo token `blue-token` và `red-token` vẫn hoạt động cho kịch bản local cũ.

Danh sách match và tick latency đọc tại `GET /api/matches`; match training dùng WebSocket `ws://localhost:8080/game?matchId=match-training` hoặc thay `localhost` bằng IPv4 máy chủ khi chạy qua LAN.

## Đóng gói desktop

```powershell
.\scripts\package-desktop.ps1
```

App-image được tạo tại `game-desktop/target/package/AntColonyDesktop/`.
Gói này chứa Java runtime, `jdk.compiler` và `java.exe` riêng cho child JVM.

## Kịch bản chiến thắng

Khởi động lại server để trận trở về state seed rồi chạy:

```powershell
.\scripts\run-demo.ps1 WinningScenario
```

Bot BLUE đi qua bản đồ, hạ đủ năm HQ của phe `SWARM` và kết thúc trận với winner `BLUE`.

Khởi động lại server rồi chạy demo spawn và chọn đơn vị:

```powershell
.\scripts\run-demo.ps1 ReinforcementBot
```

Bot tạo `worker-blue-2`, chọn unit này và di chuyển ba ô mà không đổi vị trí `worker-blue`.

Chạy bot khai thác và xây dựng:

```powershell
.\scripts\run-demo.ps1 ResourceBuilderBot
```

## Chạy toàn bộ kiểm tra

```powershell
.\scripts\test-all.ps1
```

Script chạy Maven reactor tests, cài frontend theo lockfile và build TypeScript/Vite.

Hướng dẫn tại [`GUIDE.md`](GUIDE.md) đi tuần tự từ khởi chạy game đến viết và chạy Java, thử hành động, đối chiếu chức năng và ghi kết quả kiểm thử.

## CI và triển khai online

- `.github/workflows/ci.yml` chạy trên mọi PR: `mvn install` kèm test, rồi `npm ci`, `npm test`, `npm run build` trong `game-web`.
- `.github/workflows/deploy.yml` chạy khi push vào `ant-colony-wars`: chạy CI, chép `game-server-*-exec.jar` và `game-web/dist` lên VPS, khởi động lại service và chờ server trả lời.
- Bản online: https://ant-colony-wars.duckdns.org, EC2 `t3.small` Ubuntu ở Singapore, Elastic IP `54.169.242.52`.
- Trên VPS, service systemd `ant-colony-wars` chạy jar ở `/opt/ant-colony-wars` với profile `online`, nghe `127.0.0.1:8080`; dữ liệu H2 ở `/opt/ant-colony-wars/data`.
- Caddy nhận cổng 80 và 443, tự xin chứng chỉ HTTPS và chuyển tiếp vào server.
- Secret của repo: `VPS_HOST`, `VPS_USER`, `VPS_SSH_KEY`, `VPS_KNOWN_HOSTS`; user `deploy` chỉ được khởi động lại service.
- `web.origin` trong `game-desktop/src/main/resources/online.properties` là tên miền trên, để Desktop nhận lệnh Chạy từ trang online.

## Cấu hình trận

Profile mặc định nằm tại `game-server/src/main/resources/application.yml`.
Map, match list, team, faction, màu, token demo, unit, HQ, resource node, building, tick interval và session lifetime đều có thể đổi mà không sửa Phaser renderer.
Thông số cân bằng và giới hạn hàng chờ nằm riêng trong `game-server/src/main/resources/game-rules.yml`, mỗi biến có chú thích.
Đổi giá trị thì tăng `version` trong file đó; trận đã lưu theo phiên bản cũ sẽ được tạo lại từ đầu.

Map script nhận bản đồ tới 300×300; `scripts/generate-cave-map.mjs` sinh bản đồ mẫu "Hang hai cánh" 80×80 vào `game-web/src/maps/`.
Profile mặc định dùng bản đồ 50×50, mỗi đội khởi đầu 200 gỗ, 200 thịt và 0 lưu huỳnh, và nhịp mô phỏng mặc định 250 ms (`limits.tick-millis`).
Chủ phòng đổi tốc độ trận đang chạy từ 1 đến 8 lệnh mỗi giây qua `POST /api/lobbies/{matchCode}/speed`; viewer có ô chọn tương ứng.
Danh sách `headquarters` để trống thì HQ tự đặt: phe đầu ở mép trái, phe sau ở mép phải, đội đầu tiên của mỗi phe ở hai góc đối nhau và các đội còn lại cách đều dọc mép.
Khối `starter-pack` khai báo quân, mỏ và công trình mà mỗi đội nhận quanh HQ.
Mỏ và công trình đặt theo độ lệch so với HQ, tự đảo chiều ở nửa xa của bản đồ để hướng vào trong.
Quân không khai `dx`/`dy` xuất hiện ở một ô trống ngẫu nhiên sát HQ; cùng một trận luôn cho cùng vị trí.

Token mặc định chỉ dùng cho demo local:

- BLUE: `blue-token`.
- CYAN: `cyan-token`.
- GREEN: `green-token`.
- TEAL: `teal-token`.
- NAVY: `navy-token`.
- RED: `red-token`.
- ORANGE: `orange-token`.
- YELLOW: `yellow-token`.
- MAGENTA: `magenta-token`.
- MAROON: `maroon-token`.

Không dùng các token này cho môi trường public hoặc production.

## Hành vi và giới hạn hiện tại

- Server mặc định phục hồi state từ H2 sau khi restart; chế độ `-Fresh` mới chủ ý giữ state trong RAM.
- Có 10 team trong 2 faction; mỗi team có một unit seed, một HQ và có thể spawn tối đa 30 unit theo `game-rules.yml`.
- Gameplay gồm MOVE, WAIT, ATTACK, SPAWN, HARVEST, AUTO_HARVEST, BUILD và GET_STATE; mỗi bot chạy một lệnh trong hàng chờ của mình mỗi nhịp.
- Hàng chờ và lệnh bị từ chối của một đội chỉ gửi tới thành viên đội đó; mọi thành viên cùng đội được xóa hàng chờ, đồng minh khác đội thì không.
- Hàng chờ chỉ nằm trong bộ nhớ server; khởi động lại server thì các lệnh đang chờ mất.
- SIEGE chiếm footprint 2×2; ATTACK tạo projectile và server cập nhật quỹ đạo, damage cùng winner theo nhịp mô phỏng.
- Spawn tạo unit ở ô kề nguồn sản xuất, trừ thịt theo loại quân và trừ thêm gỗ với SIEGE; HQ chỉ tạo WORKER và BARRACKS chỉ tạo quân chiến đấu.
- Resource node, harvest và building đã có, chỉ WORKER được harvest và build; công trình chặn/nhận damage, bị phá hủy ở HP 0 và mỗi TOWER tự bắn tối đa một phát mỗi giây trong tầm 5.
- Projectile bỏ qua đối tượng cùng phe và viewer dùng model riêng kèm ID thực tế cho mọi unit, HQ và building.
- Unit, HQ và building mang `maxHp` lấy từ `game-rules.yml`; giao thức WebSocket ở schema 9, snapshot lưu theo định dạng cũ bị bỏ khi server khởi động.
- Account, lobby membership, session và snapshot được lưu bằng H2/Flyway; file database mặc định nằm trong `game-server/data/`.
- Hai match được route độc lập theo `matchId`; reconnect nhận snapshot authoritative mới nhất.
- Chưa có danh sách phòng công khai, matchmaking tự động, email verification, quên mật khẩu, backup hoặc database production.
- Đã giả lập tới 50 người chơi, xem `LOAD-TEST.md`; chưa có kiểm thử trực quan projectile trên nhiều trình duyệt.
- Desktop chỉ biên dịch và chạy source trên máy local; source/class không được gửi lên server.
- JVM con có heap 64 MB, timeout 30 giây và output giới hạn 64 KiB mỗi stream.
- Các giới hạn process không phải sandbox an toàn cho code không tin cậy.
- Chỉ chạy source do chính người dùng tin cậy; code từ bên ngoài cần cô lập bằng hệ điều hành hoặc container.
- Server-authoritative là kiến trúc chính.
- Client simulation trong `ANT_COLONY_WARS_CLIENT_SIMULATION_MIGRATION_PLAN.md` chỉ là phương án dự phòng sau MVP.

## Cấu trúc

- `game-core`: state, rules, snapshot và replay thuần Java.
- `game-server`: Spring Boot WebSocket, profile và xử lý command tuần tự.
- `game-client-java`: SDK Java 21 có timeout và error code.
- `student-bot-template`: project IntelliJ tối thiểu có `Main.main(Bot)`; Desktop đọc tệp này khi người chơi bấm **Chạy**.
- `game-demo-bots`: BlueBot, RedBot và WinningScenario.
- `game-runner`: entry point tối thiểu chạy `BotProgram` trong JVM con.
- `game-desktop`: tiến trình chạy ngầm nhận lệnh chạy từ web qua loopback, compiler diagnostics và process control.
- `game-web`: Phaser viewer đọc snapshot WebSocket.
- `scripts`: lệnh chạy server, viewer, desktop, demo, đóng gói và toàn bộ test.
- `.github/workflows`: CI và triển khai lên VPS.

## Tài liệu

- `../plan.md`: phạm vi và thiết kế sản phẩm.
- `roadmap.md`: phase và điều kiện nghiệm thu.
- `CHANGELOG.md`: thay đổi đã hoàn thành.
- `PROGRESS.md`: tiến độ và bằng chứng.
- `BACKLOG.md`: việc còn mở và quyết định chờ chốt.
- `LOAD-TEST.md`: cách giả lập nhiều người chơi và kết quả đo.
