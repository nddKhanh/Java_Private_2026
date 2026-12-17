# Backlog

Danh sách chỉ giữ việc còn mở của `game/`.
Mục nào xong thì xóa hẳn khỏi file, không ghi lại diễn biến.

## A. Đúng đắn khi chơi thật

### P1-02. Khóa WebSocket toàn server — chỉ cần khi nhiều trận lớn cùng lúc

- **Hiện trạng:** `handleTextMessage()` và broadcast vẫn `synchronized` trên một handler chung cho mọi trận; phần ghi ra mạng đã nằm ngoài khóa.
- **Hậu quả:** một trận bận có thể làm tăng độ trễ của trận khác; hai trận 25 người trên máy phát triển chưa thấy chậm.
- **Sửa:** tuần tự hóa theo trận thay vì khóa toàn server.
- **Test:** chạy `scripts/load-test.mjs` cho hai trận cùng lúc và so độ trễ với một trận.
- **File:** `game-server/.../GameWebSocketHandler.java`, `MatchCoordinator.java`.

### P1-03. Đo tiếp với người chơi giả lập

Các việc chưa đo nằm ở mục "Chưa đo" trong [`LOAD-TEST.md`](LOAD-TEST.md).

## B. Đồ họa và trải nghiệm (B-06)

- **Nguyên tắc:** học ý tưởng từ [tram-cuoi-cung-hoc-vien](https://github.com/tung51652-alt/tram-cuoi-cung-hoc-vien), không sao chép mã hay tài sản đồ họa; mọi hình do dự án tự vẽ, lưu trong repo.
- **Chủ dự án tự xem tay:**
  1. Ẩn tab rồi quay lại khi trận đang chạy: bản đồ nhảy thẳng tới trạng thái mới, không chạy bù hiệu ứng.
  2. Bản đồ 50×50 đông quân: tốc độ khung hình khi trận chạy và khi phóng to.
  3. Đèn xanh và cam của bot trên bản đồ; phóng hai ngón trên màn hình cảm ứng.
  4. `GUIDE.md` trên GitHub: banner, biểu tượng đầu mục và hộp Mẹo/Lưu ý hiển thị đúng.
  5. Hào quang quanh đuốc, vách hang luôn tối trong vùng sáng, hoạt ảnh nổ địa lôi.
  6. Thông báo Bạn đã thua, hiệu ứng xe nỏ bắn lan và chơi hết một trận nhiều đội có bot.
  7. Màn hướng dẫn: hai bước Tập hợp đội xung kích và Xung phong; code mẫu bước truy lùng chạy trong trận thật; mũi tên bay chéo.
- **Ảnh bản đồ và model:** `capture-guide-images.mjs` hết giờ chờ trang `showcase.html`, nên `board-*.png`, `models/` và `banner.png` chưa chụp lại được.
- **Kết trận trong `check-viewer-animation.mjs`:** trận biểu diễn chưa đánh xong trong giới hạn 90 giây của script, nên cảnh phá nhà chính và kết trận chưa được kiểm.
- **Mỏ đã thấy:** server khởi động lại thì quên, phải chiếu sáng lại.
- **Công cụ:**
  - Ảnh hướng dẫn: bật `.\scripts\start-server.ps1 -Fresh`, `npm run dev -- --host 127.0.0.1 --port 5173` và `.\scripts\start-desktop.ps1`, rồi chạy `node scripts/capture-guide-images.mjs`.
  - Kiểm chuyển động: `node scripts/check-viewer-animation.mjs <thư mục ảnh> <thư mục game>`, server dùng `GAME_DB_URL=jdbc:h2:mem:ant-colony-wars`.
  - Máy phát triển không có Chrome; các script dùng Edge headless qua DevTools Protocol.

## C. Rủi ro triển khai — chỉ ưu tiên nếu chạy trên máy chung hoặc public

1. **Code Java của người chơi không được sandbox:** `BotProcessRunner` chỉ giới hạn heap, thời gian và output; tiến trình vẫn đọc/ghi file và gọi mạng theo tài khoản OS.
   Chấp nhận được khi mỗi người chỉ chạy code của chính mình trên máy riêng.
2. **CORS và origin mở rộng:** API và WebSocket nhận yêu cầu từ mọi trang.

## D. Chơi online

Bản online chạy ở https://ant-colony-wars.duckdns.org; mục C áp dụng cho bản này.

1. **Chạy thử phần mã online:** chưa thử duyệt khán giả, khóa trận mẫu và WebSocket sau đăng nhập.
2. **Thử nút Chạy trên tên miền thật:** trình duyệt có thể hỏi quyền hoặc chặn trang gọi Desktop ở `127.0.0.1`.
3. **Mật khẩu:** `AccountService.validatePassword()` chấp nhận 1 ký tự; nâng tối thiểu lên 8.
4. **Tài liệu:** thêm mục "Chơi qua Internet" vào `GUIDE.md` cho người mở server và người chơi, viết sau khi đã thử trên tên miền thật.

## Không làm

- Tạm dừng, xem chậm/nhanh, đổi tốc độ xem trận: trận đấu online, viewer luôn hiện trực tiếp.
