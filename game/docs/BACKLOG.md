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
  - Chụp lại ảnh trong `GUIDE.md` khi giao diện ổn định: chưa có khung Kết quả chạy dưới bản đồ, bảng giá và màn hướng dẫn.
  - Ảnh Desktop có ô số đỏ như ảnh web, kèm ảnh console có màu.
  - Banner đầu `GUIDE.md` vẽ từ bộ model, biểu tượng nhỏ cho từng mục, hộp "Mẹo" và "Lưu ý", chú giải màu nhật ký; hiển thị đúng trên GitHub.
- **Công cụ:**
  - Ảnh hướng dẫn: bật `.\scripts\start-server.ps1 -Fresh` và `npm run dev -- --host 127.0.0.1 --port 5173`, rồi chạy `node scripts/capture-guide-images.mjs`.
  - Kiểm chuyển động: `node scripts/check-viewer-animation.mjs <thư mục ảnh> <thư mục game>`, server dùng `GAME_DB_URL=jdbc:h2:mem:ant-colony-wars`.
  - Máy phát triển không có Chrome; các script dùng Edge headless qua DevTools Protocol.

## C. Đóng gói màn hướng dẫn chạy local (B-08)

- **Mục tiêu:** người mới tải một file zip cho Windows, giải nén, chạy một lệnh là có server, web và Desktop rồi vào thẳng màn hướng dẫn, không cần cài Java, Node hay Maven.
- **Còn làm:**
  - `scripts/start-tutorial.ps1` bật cả ba thành phần và mở trình duyệt ở màn hướng dẫn.
  - Zip kèm JRE có `jdk.compiler` để biên dịch code người chơi; server phục vụ luôn bản build web, dựa trên `scripts/package-desktop.ps1` (`jpackage` app-image).

## D. Rủi ro triển khai — chỉ ưu tiên nếu chạy trên máy chung hoặc public

1. **Code Java của người chơi không được sandbox:** `BotProcessRunner` chỉ giới hạn heap, thời gian và output; tiến trình vẫn đọc/ghi file và gọi mạng theo tài khoản OS.
   Chấp nhận được khi mỗi người chỉ chạy code của chính mình trên máy riêng.
2. **Xác thực chưa đủ cho Internet:** `AccountService.validatePassword()` chấp nhận mật khẩu dài 1 ký tự, chưa có throttling đăng nhập, WebSocket dùng `ws://`, CORS và origin mở rộng.

## Không làm

- Tạm dừng, xem chậm/nhanh, đổi tốc độ xem trận: trận đấu online, viewer luôn hiện trực tiếp.
