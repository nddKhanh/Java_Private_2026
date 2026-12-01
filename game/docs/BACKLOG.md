# Backlog

Danh sách chỉ giữ việc còn mở của `game/`.
Mục nào xong thì xóa hẳn khỏi file, không ghi lại diễn biến.

## A. Đúng đắn khi chơi thật

### P1-02. Khóa WebSocket toàn server — chỉ cần khi đông người chơi

- **Hiện trạng:** `handleTextMessage()` vẫn `synchronized` trên một handler chung cho mọi trận; broadcast gửi tuần tự tới từng socket.
- **Hậu quả:** một trận bận hoặc viewer chậm làm tăng độ trễ của trận khác.
  Với khoảng 30 người chơi, chưa cần xử lý.
- **Sửa:** tuần tự hóa theo trận thay vì khóa toàn server; giới hạn hoặc đệm gửi tới viewer chậm.
- **Test:** hai trận gửi đồng thời không chặn nhau; load test nhiều kết nối.
- **File:** `game-server/.../GameWebSocketHandler.java`, `MatchCoordinator.java`.

## B. Đồ họa và trải nghiệm (B-06)

- **Nguyên tắc:** học ý tưởng từ [tram-cuoi-cung-hoc-vien](https://github.com/tung51652-alt/tram-cuoi-cung-hoc-vien), không sao chép mã hay tài sản đồ họa; mọi hình do dự án tự vẽ, lưu trong repo.
- **Chủ dự án tự xem tay:**
  1. Đạn bay xa: cần một trận có RANGED hoặc TOWER bắn từ xa, vì `WinningScenario` chỉ đánh ô kề.
  2. Ẩn tab rồi quay lại khi trận đang chạy: bản đồ nhảy thẳng tới trạng thái mới, không chạy bù hiệu ứng.
  3. Bản đồ 50×50 đông quân: tốc độ khung hình khi trận chạy và khi phóng to.
  4. Đèn xanh và cam của bot trên bản đồ; phóng hai ngón trên màn hình cảm ứng.
- **Nhật ký lệnh:** chỉ có các dòng từ lúc mở viewer, vì server chỉ gửi sự kiện mới.
- **Hướng dẫn có hình, phần trang trí:**
  - Ảnh Desktop có ô số đỏ như ảnh web, kèm ảnh console có màu.
  - Banner đầu `GUIDE.md` vẽ từ bộ model, biểu tượng nhỏ cho từng mục, hộp "Mẹo" và "Lưu ý", chú giải màu nhật ký; hiển thị đúng trên GitHub.
- **Công cụ:**
  - Ảnh hướng dẫn: bật `.\scripts\start-server.ps1 -Fresh` và `npm run dev -- --host 127.0.0.1 --port 5173`, rồi chạy `node scripts/capture-guide-images.mjs`.
  - Kiểm chuyển động: `node scripts/check-viewer-animation.mjs <thư mục ảnh> <thư mục game>`, server dùng `GAME_DB_URL=jdbc:h2:mem:ant-colony-wars`.
  - Máy phát triển không có Chrome; các script dùng Edge headless qua DevTools Protocol.

## C. Quyết định còn mở — cần chủ dự án chốt trước khi làm

### B-11. Tấn công tự chọn mục tiêu

- **Mục tiêu:** `bot.hit()` không cần hướng; bot tự đánh địch gần nhất trong tầm, ưu tiên quân rồi mới tới công trình; không có ai thì đứng yên, lệnh không bị từ chối.
- **Nâng cao:** `bot.hit(hướng)` giữ như hiện tại; `bot.hit(x, y)` đánh đúng ô chỉ định thay vì tự chọn.
- **Đường đạn:** bắn được chéo hoặc lệch theo đường Bresenham sẵn có; đạn dừng ở ô đầu tiên trên đường có vật cản.
- **Khả thi:** được; chọn mục tiêu và giao thức thêm tọa độ đích là thay đổi nhỏ ở engine, SDK và Desktop.
- **Cần chốt:** tầm đo theo hình vuông, hình thoi hay hình tròn; vật cản là ô cấm và công trình hay cả quân đồng minh; khi đứng yên vì không có ai thì có tính thời gian hồi đòn không.

### B-10. Đuốc và vùng tối

- **Ý tưởng:** mọi quân cầm đuốc, đuốc thợ soi xa hơn đuốc lính; ngoài tầm đuốc chỉ còn địa hình và công trình nhìn thấy lần cuối, không hiện quân.
- **Cần chốt:** bán kính từng loại, công trình và nhà chính có soi sáng không, khán giả thấy toàn bản đồ hay không.

### B-07. Viết code trong trình soạn thảo bất kỳ

- **Hiện trạng:** người chơi phải dùng ô soạn thảo của Desktop Code Studio, hoặc project IntelliJ mẫu chạy `Submit.main()`.
- **Mục tiêu:** một file mẫu mà người chơi mở bằng IDE hay trình soạn thảo nào cũng chạy được.
- **Hướng có thể chọn:**
  - Desktop theo dõi một file người chơi chọn và nút Run luôn biên dịch bản đã lưu.
  - File mẫu tự chứa một lớp nhỏ chỉ dùng thư viện chuẩn của JDK 21 để gửi lệnh tới Desktop qua loopback, chạy được bằng `java Main.java` hay nút Run của IDE bất kỳ.
- **Cần chốt:** chọn hướng gửi code, file mẫu đặt ở đâu và có giữ project IntelliJ mẫu hiện tại không.

## D. App hướng dẫn chạy local (B-08) — làm khi game thật hoàn thành

Làm sau để không phải đồng bộ hai bản trong lúc luật và giao diện còn đổi.

- **Mục tiêu:** người mới tải một file zip, giải nén, chạy và được dẫn từng bước tới chiến thắng dễ dàng.
- **Đã chốt:**
  - App tách riêng khỏi bản chơi thật; máy người chơi tự làm server, không cần máy chủ dự án.
  - Phát hành bằng file zip cho Windows, kèm JRE, không cần cài Java, Node hay Maven.
  - Tái hiện gần nhất với game thật: viết code ở Desktop Code Studio hoặc IntelliJ, bản đồ và hướng dẫn hiện trên web.
  - Bỏ mọi thông số kết nối (server, match code, token, pairing key, tài khoản); Desktop và `Submit` của IntelliJ tự tìm server local.
  - Chỉ tập trung vào trải nghiệm chơi; tài khoản, LAN và phòng chờ để cho bản chơi thật.
  - Mỗi bước kiểm lệnh người chơi gửi, hoặc kết quả sau lệnh, có khớp kỳ vọng không; server hay web kiểm đều được, chọn cách gọn nhất khi làm.
  - Các bước dự kiến: làm quen bản đồ, đi tới ô chỉ định, lấy gỗ và thịt, xây BARRACKS, xuất quân, tiêu diệt kẻ địch, phá HQ.
- **Chọn khi làm:**
  - Bản đồ cố định để hướng dẫn chỉ đúng tọa độ, hoặc bản đồ ngẫu nhiên với bước đặt theo mục tiêu ("lấy thịt", "đi tới ô x").
  - Đối thủ: bot di chuyển theo kịch bản cố định khớp với bước hướng dẫn, hoặc không có bot, chỉ có công trình địch đứng yên.
- **Đóng gói:** dựa trên `scripts/package-desktop.ps1` (`jpackage` app-image); server phục vụ luôn bản build web, JRE phải có `jdk.compiler` để biên dịch code người chơi.

## E. Rủi ro triển khai — chỉ ưu tiên nếu chạy trên máy chung hoặc public

1. **Code Java của người chơi không được sandbox:** `BotProcessRunner` chỉ giới hạn heap, thời gian và output; tiến trình vẫn đọc/ghi file và gọi mạng theo tài khoản OS.
   Chấp nhận được khi mỗi người chỉ chạy code của chính mình trên máy riêng.
2. **Xác thực chưa đủ cho Internet:** `AccountService.validatePassword()` chấp nhận mật khẩu dài 1 ký tự, chưa có throttling đăng nhập, WebSocket dùng `ws://`, CORS và origin mở rộng.

## Không làm

- Tạm dừng, xem chậm/nhanh, đổi tốc độ xem trận: trận đấu online, viewer luôn hiện trực tiếp.
