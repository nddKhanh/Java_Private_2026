# Ant Colony Wars

Ant Colony Wars là game chiến thuật 2D trong đó chương trình Java gửi command, server xử lý luật và Phaser hiển thị state được xác nhận qua WebSocket.

## Trạng thái hiện tại

- MVP Phase 00–05, Desktop D00–D05 và gameplay R1–R6 đã được ghi nhận `VERIFIED`.
- Chức năng hiện có gồm MOVE, WAIT, ATTACK, SPAWN, HARVEST, BUILD và GET_STATE.
- SPAWN hỗ trợ WORKER, MELEE, RANGED và SIEGE.
- ATTACK có ba cách: `hit()` tự đánh địch gần nhất trong tầm, ưu tiên quân rồi mới tới công trình, không có ai thì đứng yên một nhịp; `hit(hướng)` đánh mục tiêu đầu tiên theo hướng; `hit(x, y)` đánh đối tượng ở ô chỉ định.
- Tầm đánh tính bằng số ô ngang cộng số ô dọc; đạn bay thẳng tới ô đích, kể cả chéo, và dừng ở ô cấm hoặc đối tượng địch đầu tiên trên đường.
- Đạn của mọi quân và Tháp canh bay xuyên quân, nhà chính và công trình đồng minh.
- Server là nguồn sự thật duy nhất cho vị trí, HP, damage, resource, building, revision và winner.
- Mỗi unit, HQ và công trình có hàng chờ lệnh riêng trên server; bot chạy lệnh kế tiếp khi xong lệnh trước.
- Mỗi lệnh mất số nhịp theo luật: quân đi nhanh chậm khác nhau, có thời gian hồi giữa hai đòn, khai thác, xây và luyện quân đều mất thời gian.
- Công trình đang xây hiện dạng mờ, nhận đòn nhưng chưa hoạt động; thợ bận tới khi xây xong.
- Mỗi ô chỉ chứa tối đa một quân; chỉ thợ đứng được trên ô quặng, quân khác và công trình không đè lên quặng; xe nỏ gây gấp đôi sát thương lên công trình và nhà chính.
- Chủ phòng chỉnh tốc độ trận từ 1 đến 8 nhịp mỗi giây, mặc định 4 nhịp mỗi giây (250 ms một nhịp).
- Mỗi lần Run chỉ nối lệnh vào cuối hàng chờ; lệnh lỗi khi tới lượt sẽ bỏ các lệnh còn lại của đúng bot đó trong đúng lần gửi đó.
- Bấm vào bot của đội mình trên viewer để xem hàng chờ và xóa toàn bộ lệnh đang chờ; lệnh bị từ chối hiện màu cam trong nhật ký.
- Nhật ký lệnh của người chơi chỉ giữ lệnh của đội mình; khán giả thấy mọi đội.
- R4.1 thêm footprint 2×2 cho SIEGE, projectile và nhịp mô phỏng mặc định 250 ms.
- R5 thêm account, đăng nhập, lobby team, session token và H2/Flyway để phục hồi state cùng lịch sử trận sau khi khởi động lại.
- R6 hoàn thiện 10 đội/2 phe, hai match độc lập, tối đa 5 account cùng đội và reconnect theo snapshot mới nhất.
- R8.1–R8.3 thêm màn hình chọn trận, mã truy cập, bảng trạng thái trận và phản hồi thắng/thua cho Phaser viewer.
- R8.4 thêm đăng ký/đăng nhập trên web, tạo trận từ JSON map script, tìm trận bằng mã và phòng chờ theo slot.
- R8 LAN cho phép một máy phát server/viewer để nhiều máy cùng Wi-Fi truy cập trực tiếp, không qua dịch vụ trung gian.
- Người chơi viết `Main.main(Bot)` trong project mẫu bằng IntelliJ hoặc trình soạn thảo bất kỳ, lưu tệp rồi bấm **Chạy** trên trang trận đấu.
- Desktop chạy ngầm trên cùng máy, không có giao diện: nhận yêu cầu từ trang web qua `127.0.0.1`, biên dịch và chạy `Main.java` đã lưu bằng phiên đăng nhập web, rồi trả lỗi hoặc output về khung **Kết quả chạy**.
- P2 bắt buộc nguồn sản xuất theo HQ/BARRACKS, cho công trình chặn và nhận damage, tower tự bắn tầm 5 và projectile khóa tọa độ đích theo Bresenham.
- Tài nguyên gồm gỗ, thịt và lưu huỳnh: quân tốn thịt, công trình tốn gỗ, SIEGE tốn cả thịt và gỗ, địa lôi tốn thêm lưu huỳnh; mỗi đội chỉ nhận kho của chính đội mình, kể cả với đồng minh.
- HQ tự đặt ở góc và dọc mép bản đồ; mỗi đội nhận một quân thợ ở ô ngẫu nhiên sát HQ cùng mỏ gỗ, mỏ thịt và mỏ lưu huỳnh.
- Map script khai địa hình theo lưới ký tự: ô cấm chặn mọi thứ, sông chặn quân và công trình nhưng để đạn bay qua.
- Thợ xây cầu trên sông để quân đi qua; thợ của đội nào cũng phá được cầu, cầu sập thì quân trên cầu chết đuối.
- Địa lôi ẩn với phe địch và nổ lên 3×3 ô khi có quân bất kỳ bước lên.
- Mỗi phe chỉ thấy trong ánh đuốc của mình: công trình và nhà chính soi 10 ô, thợ 7 ô, kiếm sĩ và cung thủ 4 ô, xe nỏ 8 ô; quân, boss và mũi tên của phe khác ngoài vùng sáng không được gửi tới người chơi, kể cả bot Java.
- Viewer phủ tối ngoài vùng sáng và giữ mờ công trình địch đã thấy; khán giả thấy toàn bản đồ và chọn được tầm nhìn của một đội.
- Màn **Tạo trận** có sẵn bản đồ mẫu "Hang hai cánh" 80×80 cho 10 đội, mỗi đội 3 người: hốc riêng từng đội, sảnh chung mỗi phe, sông giữa có ba chỗ lội do boss canh và hầm vòng hai bên; script sinh bản đồ là `scripts/generate-cave-map.mjs`.
- Boss trung lập 2×2 do map script đặt, canh mỏ: đuổi đánh quân trong 4 ô, bằng tầm cung, với nửa tốc độ, không đánh công trình, hết mục tiêu thì về chỗ canh.
- Thông số cân bằng (HP, sát thương, tầm, giá, tháp, kinh tế) nằm trong `game-server/src/main/resources/game-rules.yml`.
- Nút **Chơi màn hướng dẫn** ở sảnh mở màn hướng dẫn 17 bước trên một máy, không cần tài khoản: từ tạo thợ, lấy gỗ và thịt, xây trại lính, đánh boss, chặn đợt địch tới phá nhà chính địch.
  Mỗi bước có lời dẫn và code mẫu, trận chỉ chạy khi bấm **Chạy**, chưa đạt mục tiêu thì dừng lại kèm gợi ý và nút thử lại bước; kịch bản nằm ở `game-server/src/main/resources/tutorial/tutorial.json`.

## Kiến trúc

```text
Java bot/GameClient → WebSocket /game → Spring Boot → Game Core → STATE_UPDATED → Phaser
```

Desktop chạy source Java local trong JVM con và tái sử dụng Java SDK.

```text
Main.java đã lưu → nút Chạy trên web → Desktop (127.0.0.1) → compiler → child JVM → GameClient → server
```

## Yêu cầu

- JDK 21.
- Node.js 22.18 trở lên.
- PowerShell 5.1 hoặc PowerShell 7.

## Chạy nhanh

Mở ba cửa sổ PowerShell tại thư mục gốc, chạy mỗi lệnh dưới đây trong một cửa sổ riêng:

```powershell
.\scripts\start-server.ps1
.\scripts\start-web.ps1
.\scripts\start-desktop.ps1
```

Máy chủ mở viewer tại `http://127.0.0.1:5173/`; các máy cùng Wi-Fi mở `http://IP_MAY_CHU:5173/`.
Người mới bấm **Chơi màn hướng dẫn** ở sảnh để học từng bước mà không cần đăng ký.
Ví dụ: `http://192.168.1.23:5173/`.
Token demo mặc định là `blue-token` và `red-token`.
Profile mặc định có bản đồ 50×50, 10 đội thuộc 2 phe, mỗi đội khởi đầu 200 gỗ, 200 thịt và 0 lưu huỳnh, tối đa 30 đơn vị mỗi đội và tối đa 5 account cùng điều khiển một đội.
Hai match `match-default` và `match-training` được tạo từ cùng profile; Java client chọn match bằng overload `GameClient.connect(url, token, matchId)`.

Trên web, đăng ký bằng username/password hoặc đăng nhập tài khoản đã có.
Sau đó chọn **Tạo trận** để dùng map script JSON, hoặc **Tìm trận** để nhập mã trận.
Mã trận là lời mời: người vào phòng chờ ngồi ở ghế khán giả rồi bấm vào một ô trống để vào đội.
Trước khi bắt đầu có thể đổi đội hoặc ra ghế khán giả; khi trận đã chạy, mọi vị trí được giữ cố định đến hết trận.

Để viết code, mở `student-bot-template` bằng IntelliJ, sửa `src/main/java/Main.java` rồi lưu.
`Main.java` mẫu đã import sẵn `java.util.*`, `java.util.stream.*`, `com.antcolonywars.core.*` và `GameState`, nên code dán vào `main` không cần thêm import.
Trên trang trận đấu, bấm **Chạy**: Desktop đang mở ở cửa sổ thứ ba biên dịch và chạy tệp đã lưu cho đội của tài khoản đang đăng nhập.
Khung **Kết quả chạy** dưới bản đồ hiện lỗi biên dịch, output và mỗi lệnh một dòng ✓ hoặc ✗ kèm tên quân, ví dụ `Kiếm sĩ (m1)`; project ở thư mục khác thì nhập đường dẫn trong **⚙ Cài đặt** của khung đó.
Trang web phải mở trên chính máy chạy Desktop thì mới bấm **Chạy** được.
API ngắn dùng `select`, `go`, `hit`, `mine`, `build`, `spawn`, `stay` và `state`; hướng viết bằng chữ như `"right"` hoặc bằng số.

Nếu chỉ muốn chạy kịch bản có sẵn, dùng lệnh sau thay cho Desktop:

```powershell
.\scripts\run-demo.ps1 BlueBot
```

Chạy toàn bộ regression, frontend build và audit:

```powershell
.\scripts\test-all.ps1
```

## Tài liệu dự án

| Tài liệu | Mục đích |
|---|---|
| [`docs/README.md`](docs/README.md) | Hướng dẫn chạy các thành phần và giới hạn MVP. |
| [`docs/GUIDE.md`](docs/GUIDE.md) | Checklist chức năng, cách điều khiển và template test lặp lại. |
| [`docs/roadmap.md`](docs/roadmap.md) | Roadmap phase và tiêu chí nghiệm thu. |
| [`docs/PROGRESS.md`](docs/PROGRESS.md) | Tiến độ, bằng chứng và giới hạn kiểm chứng. |
| [`docs/CHANGELOG.md`](docs/CHANGELOG.md) | Lịch sử thay đổi theo phase. |
| [`docs/BACKLOG.md`](docs/BACKLOG.md) | Việc còn mở và quyết định chờ chốt. |
| [`plan.md`](plan.md) | Kế hoạch sản phẩm, quyết định kiến trúc và hướng phát triển. |

`docs/GUIDE.md` hướng dẫn tuần tự từ khởi chạy, viết và chạy Java, thử từng hành động đến đối chiếu chức năng và ghi kết quả kiểm thử.

## Quy tắc đồng bộ tài liệu

README cấp gốc là điểm vào chính của dự án.
Khi cập nhật README cấp gốc về cách dùng, chức năng, trạng thái hoặc quy trình, bắt buộc cập nhật đồng thời [`docs/GUIDE.md`](docs/GUIDE.md), [`docs/README.md`](docs/README.md) và [`docs/CHANGELOG.md`](docs/CHANGELOG.md).
Nếu thay đổi làm lệch phase, tiêu chí nghiệm thu hoặc giới hạn kiểm chứng, cập nhật thêm [`docs/roadmap.md`](docs/roadmap.md), [`docs/PROGRESS.md`](docs/PROGRESS.md) và [`plan.md`](plan.md).
Mỗi thay đổi tài liệu phải giữ link, command, số test và trạng thái chức năng nhất quán giữa các file liên quan.
Sau khi cập nhật, chạy `git diff --check` và ghi commit bằng tiếng Anh, không thêm trailer `Co-Authored-By`.

## Giới hạn hiện tại

- H2 dạng file chỉ phù hợp demo local; chưa có backup, HA hoặc database production.
- Có thể tạo nhiều trận riêng bằng mã; chưa có danh sách phòng công khai, matchmaking tự động hoặc production deployment.
- Chưa có xác minh email, quên mật khẩu, thu hồi mọi session hoặc giới hạn số account mỗi team.
- Chưa có load test quy mô lớn hoặc kiểm thử trực quan projectile trên nhiều trình duyệt.
- HQ chỉ sản xuất WORKER; BARRACKS sản xuất MELEE/RANGED/SIEGE; đạn xuyên đồng minh nhưng va chạm đối tượng địch, còn mỗi TOWER tự bắn tối đa một phát mỗi giây trong tầm 5.
- Viewer vẽ bản đồ như hang đá có đuốc, sông thấp hơn mặt đất và tường biên, cùng model SVG tự vẽ theo màu đội cho mọi unit, công trình và tài nguyên; có thanh máu `HP/maxHp`, đèn trạng thái bot, số tọa độ, phóng to và kéo, quân lướt theo nhịp trận, xe nỏ quay bốn hướng, mũi tên bay thẳng tới mục tiêu, quầng sáng theo tầm nhìn quanh quân ta, hiệu ứng trúng đòn, bị phá và mìn nổ; font và model nằm trong repo, không tải tài nguyên từ Internet.
- Desktop chỉ nên chạy source do người dùng tin cậy; nó chỉ nhận yêu cầu từ trang mở trên máy đó hoặc trong mạng LAN và chỉ đọc `Main.java` trên đĩa, không nhận source qua mạng.
- Hàng chờ lệnh chỉ nằm trong bộ nhớ server; khởi động lại server thì các lệnh đang chờ mất, state trận vẫn được phục hồi.
