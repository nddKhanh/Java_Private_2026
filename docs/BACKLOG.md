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

### P1-03. Lịch sử lệnh gửi cho người mở trang muộn có thể lộ lệnh của địch

- **Hiện trạng:** `sendState` lọc sự kiện cũ theo quân đang bị che lúc này; quân địch đã chết không còn trong trạng thái nên lệnh cũ của nó vẫn được gửi.
  Web đã bỏ bảng Nhật ký lệnh nên không còn dùng `history.events`.
- **Sửa:** bỏ `history.events` khỏi tin nhắn, hoặc chỉ gửi sự kiện của chính đội người chơi.
- **Test:** người chơi kết nối sau khi quân địch chết không nhận lệnh cũ của quân đó.
- **File:** `game-server/.../GameWebSocketHandler.java`.

## B. Đồ họa và trải nghiệm (B-06)

- **Nguyên tắc:** học ý tưởng từ [tram-cuoi-cung-hoc-vien](https://github.com/tung51652-alt/tram-cuoi-cung-hoc-vien), không sao chép mã hay tài sản đồ họa; mọi hình do dự án tự vẽ, lưu trong repo.
- **Chủ dự án tự xem tay:**
  1. Ẩn tab rồi quay lại khi trận đang chạy: bản đồ nhảy thẳng tới trạng thái mới, không chạy bù hiệu ứng.
  2. Bản đồ 50×50 đông quân: tốc độ khung hình khi trận chạy và khi phóng to.
  3. Đèn xanh và cam của bot trên bản đồ; phóng hai ngón trên màn hình cảm ứng.
  4. `GUIDE.md` trên GitHub: banner, biểu tượng đầu mục và hộp Mẹo/Lưu ý hiển thị đúng.
  5. Hào quang quanh đuốc, vách hang luôn tối trong vùng sáng, hoạt ảnh nổ địa lôi.
  6. Màn hướng dẫn: hai bước Tập hợp đội xung kích và Xung phong; code mẫu bước truy lùng chạy trong trận thật; mũi tên bay chéo.
- **Chụp lại ảnh:** `docs/images/ui-arena.png` còn khung Nhật ký lệnh đã bỏ; script chụp đã sửa.
- **Chờ chủ dự án quyết:**
  1. Tăng tốc `scripts/start-desktop.ps1` (đo khoảng 21 giây `install` và 13 giây `build-classpath`): chỉ build `game-desktop -am` một lần, bỏ qua Maven khi mã không đổi.
  2. Công trình Tường (WALL) có cần tối như vách hang khi được soi không; hiện vẫn sáng để thấy tường địch.
  3. Repo GitHub public hay private; private thì người mới không clone được theo README.
  4. Màn đấu với bot: chờ phác thảo.
- **Công cụ:**
  - Ảnh hướng dẫn: bật `.\scripts\start-server.ps1 -Fresh`, `npm run dev -- --host 127.0.0.1 --port 5173` và `.\scripts\start-desktop.ps1`, rồi chạy `node scripts/capture-guide-images.mjs`.
  - Kiểm chuyển động: `node scripts/check-viewer-animation.mjs <thư mục ảnh> <thư mục game>`, server dùng `GAME_DB_URL=jdbc:h2:mem:ant-colony-wars`.
  - Máy phát triển không có Chrome; các script dùng Edge headless qua DevTools Protocol.

## C. Rủi ro triển khai — chỉ ưu tiên nếu chạy trên máy chung hoặc public

1. **Code Java của người chơi không được sandbox:** `BotProcessRunner` chỉ giới hạn heap, thời gian và output; tiến trình vẫn đọc/ghi file và gọi mạng theo tài khoản OS.
   Chấp nhận được khi mỗi người chỉ chạy code của chính mình trên máy riêng.
2. **Xác thực chưa đủ cho Internet:** `AccountService.validatePassword()` chấp nhận mật khẩu dài 1 ký tự, chưa có throttling đăng nhập, WebSocket dùng `ws://`, CORS và origin mở rộng.

## Không làm

- Tạm dừng, xem chậm/nhanh, đổi tốc độ xem trận: trận đấu online, viewer luôn hiện trực tiếp.
- Đóng gói zip kèm JRE cho màn hướng dẫn: người mới clone repo và làm theo README.
