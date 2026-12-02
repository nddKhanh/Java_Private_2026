# Bàn giao (2026-12-02)

Bốn việc của bản bàn giao trước (hàng rào, ánh sáng bị chặn, đá phá được, bản đồ 200×200) đã xong và đã commit.
Các yêu cầu sau đó cũng đã làm xong; tệp này chỉ ghi những gì còn dở hoặc chưa kiểm.

## Trạng thái hiện tại

- Làm việc trong `local/game`, repo git riêng, nhánh `game`, đã push lên GitHub.
- `student-bot-template/src/main/java/Main.java` có thay đổi chưa commit **không thuộc phiên làm việc**:
  đoạn thử kết nối MySQL có mật khẩu, còn thiếu dấu `;`. Không commit tệp này; hỏi chủ dự án trước khi đụng tới.
- Repo ngoài `local/` đang bỏ qua `game/`, chỉ trên máy này. Không chạy `checkout -f`, `reset --hard` hay `stash` ở repo ngoài.
- Lần chạy test gần nhất đều đạt: Maven 158 test, `tsc`, `npm test` 73/73.
- Server và web đã bị Claude Code tắt vì máy thiếu bộ nhớ; bật lại bằng script khi cần.
- Luật đang ở phiên bản `r10-7`; màn hướng dẫn có 19 bước.

## Việc còn dở

1. **Chụp lại ảnh GUIDE.** `docs/images/ui-arena.png` vẫn là ảnh cũ: còn khung Nhật ký lệnh và đánh số 1–8.
   Script chụp đã sửa (7 mục); chạy lại theo mục "Cách chạy và kiểm" bên dưới.
2. **Chưa xem tận mắt trên trình duyệt:**
   - Hào quang quanh đuốc.
   - Vách hang luôn tối trong vùng sáng.
   - Hoạt ảnh nổ địa lôi: chớp sáng, cầu lửa, tia lửa, khói, rung màn hình, chữ "Địa lôi!".
   - Hai bước mới **Tập hợp đội xung kích** và **Xung phong**.
   Test chỉ kiểm logic: `TutorialExamplesTest` chạy code mẫu tới hết màn và kiểm `m9`, `m10`, `m11` đều chết vì mìn.
3. **Chờ user trả lời: tăng tốc `start-desktop.ps1`.**
   Đo được khoảng 21 giây cho `install` và 13 giây cho `build-classpath`.
   Đề xuất:
   - Chỉ build `game-desktop -am` trong một lần Maven.
   - Bỏ qua Maven khi mã không đổi.
   User chưa trả lời, chưa làm.
4. **"Tường" chỉ áp dụng cho vách hang `#`.**
   Công trình WALL vẫn được soi sáng để thấy tường của địch. Hỏi user nếu cần đổi.

## Vấn đề còn mở khác

1. **Lịch sử lệnh gửi khi mở trang muộn có thể lộ lệnh của địch.**
   - `sendState` lọc sự kiện cũ theo quân đang bị che lúc này. Quân địch đã chết không còn trong trạng thái, nên lệnh cũ của nó không bị lọc.
   - Web đã bỏ bảng Nhật ký lệnh nên không dùng `history.events` nữa.
   - Đề xuất: bỏ `history.events` khỏi tin nhắn, hoặc chỉ gửi sự kiện của chính đội người chơi.
2. **Màn hướng dẫn:**
   - Code mẫu bước truy lùng mới được biên dịch, chưa chạy trong trận thật.
   - Mũi tên bay chéo chưa xem trên trình duyệt.
3. Chưa biết repo GitHub là public hay private; nếu private, người mới không clone được theo README.
4. Màn đấu với bot: chờ user phác thảo.
5. Các mục khác nằm trong `BACKLOG.md`.

## Quyết định đã chốt

- Phát triển trên nhánh `game`; không gỡ `game/` khỏi repo ngoài.
- Luật và cách hiển thị phải giống nhau giữa màn hướng dẫn và trận online; màn hướng dẫn chỉ khác ở dữ liệu kịch bản.
- **Tầm nhìn:**
  - Tháp canh soi 12 ô; nhà chính, đuốc và các công trình khác soi 10 ô.
  - Ánh sáng không xuyên vật cản.
  - Đuốc, cầu, địa lôi, quân và mỏ không chặn sáng.
- **Đuốc:**
  - Giá 10 gỗ và 5 lưu huỳnh, 1 máu.
  - Quân đi xuyên qua được.
  - Quân phe khác bước lên thì tắt; bị ngắm đánh trúng thì vỡ.
  - `hit()` và tháp canh không tự nhắm vào đuốc.
- **Địa lôi:**
  - Thợ, kiếm sĩ và cung thủ trong vùng nổ 3×3 chết ngay; xe nỏ, boss, công trình và nhà chính mất 30 máu.
  - Mọi người xem trận đều nhận vị trí vụ nổ qua `explosions`.
- Tầm đánh 1 ô tính cả ô chéo; tầm dài hơn vẫn đếm bước ngang dọc.
- Thợ dùng `hit()` tự phá đá kề bên; quân khác phải ngắm thẳng vào đá.
- **Bản đồ mẫu:**
  - Hang sâu 200×200.
  - Hang tự do 100×100: 10 đội, mỗi đội một phe.
  - Hang đồng minh 100×100: 5 cặp đồng minh.
  - Sinh bằng `node scripts/generate-deep-cave-map.mjs <preset> [seed]`.
- Đã bỏ nút Nhật ký lệnh; lệnh bị từ chối hiện trong khung Kết quả chạy.
- Commit và push chỉ khi user ra lệnh; commit message bằng tiếng Anh; không thêm `Co-Authored-By`.

## Cách chạy và kiểm

- **Chơi:**
  1. Chạy `.\scripts\start-server.ps1`, `.\scripts\start-web.ps1`, `.\scripts\start-desktop.ps1`.
  2. Mở `http://127.0.0.1:5173/`.
  Chờ server lên xong mới bật Desktop, vì cả hai cùng build Maven.
- **Test:** `.\mvnw.cmd test`; trong `game-web`: `npm test` và `npx tsc --noEmit -p .`.
- **Chụp ảnh GUIDE:** bật server với `-Fresh`, bật web và Desktop, rồi chạy `node scripts/capture-guide-images.mjs`. Máy không có Chrome; script dùng Edge chạy ẩn.
- Sửa tệp bằng `python` qua heredoc trong Git Bash hay hỏng chữ; dùng công cụ Edit hoặc ghi script ra tệp.
