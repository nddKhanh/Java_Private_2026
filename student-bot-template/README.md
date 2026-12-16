# Project Java mẫu cho học viên

1. Mở thư mục này bằng IntelliJ IDEA (hoặc trình soạn thảo bất kỳ) và chờ Maven tải dependency.
2. Chạy `start.bat` (Ubuntu: `bash start.sh`) ở thư mục gốc để bật Desktop rồi để cửa sổ đó mở.
3. Viết chiến thuật tại `Main.main(Bot bot)` trong `src/main/java/Main.java` và lưu tệp.
4. Trên trang trận đấu, bấm **Chạy**; lỗi biên dịch hoặc lỗi khi chạy hiện ngay dưới nút.

Desktop đọc `Main.java` đã lưu, biên dịch và chạy trên máy này bằng phiên đăng nhập của trang web, rồi xếp lệnh vào hàng chờ của từng bot trên server.
Source Java không được gửi đến server game.
Lệnh chỉ được gửi khi `Main.main(Bot bot)` kết thúc bình thường; exception giữa chương trình sẽ bỏ các lệnh đang gom.
Nếu project nằm ở thư mục khác, nhập đường dẫn vào ô **Thư mục project** cạnh nút Chạy.

API học viên gồm `select`, `go`, `hit`, `mine`, `build`, `spawn`, `stay` và `state`.
`hit()` tự đánh địch gần nhất trong tầm, `hit(hướng)` đánh theo hướng, `hit(x, y)` đánh đối tượng ở ô `(x, y)`.
Muốn tạo quân, gọi `select` với ID của HQ hoặc BARRACKS rồi gọi `spawn(id, type, dir)`.
API đầy đủ phải truyền `sourceId`; overload `spawn` cũ không có ID công trình đã deprecated và sẽ báo lỗi trước khi gửi mạng.
