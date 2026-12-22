# Checklist chấm bài đánh giá năng lực: Đặt vé xem phim

**Học viên:** ........................  **Link repo:** ........................

Mục có dấu ⭐ là mục dễ sai, nên thử kỹ.

---

## 1. Chạy được, kết quả đúng

### Khởi động
- [ ] Chạy câu lệnh SQL trong repo là tạo được bảng, không phải sửa gì
- [ ] Chương trình chạy được sau khi đổi thông tin kết nối database
- [ ] Menu lặp lại sau mỗi chức năng, chọn `0` thì thoát

### Chạy thử theo ví dụ trong đề
Bắt đầu với bảng rỗng, làm lần lượt:

- [ ] Xem danh sách → báo chưa có vé
- [ ] Vé Thường, `A1`, Linh, 80000 → thành công, phải trả 80000
- [ ] Vé VIP, `a2`, An, 80000 → thành công, phải trả 120000
- [ ] ⭐ Vé Thường, `a1`, Bình, 80000 → báo ghế đã có người đặt
- [ ] Vé VIP, `B1`, không nhập tên → báo tên khách không được để trống
- [ ] Vé VIP, `B1`, Chi, giá `abc` → báo giá không hợp lệ
- [ ] Xem danh sách → đúng hai vé `A1`, `A2`, tổng 200000
- [ ] Thoát, mở lại, xem danh sách → vẫn hai vé, tổng 200000

### Mã ghế
- [ ] ⭐ Ghế `a1` với `A1` là một nha, đừng để hai khách phải ngồi chung ghế 🥲
- [ ] ⭐ Nhập `"  a1  "` (thừa khoảng trắng hai đầu) → vẫn là ghế `A1`
- [ ] Mã ghế để trống → báo lỗi

### Các trường hợp nhập sai khác
- [ ] ⭐ Mã ghế hoặc tên khách chỉ gồm khoảng trắng → coi như để trống
- [ ] Giá `0` và giá `-1000` → báo lỗi
- [ ] Loại vé rạp không bán → báo lỗi
- [ ] Menu nhập `abc`, `9` hoặc bỏ trống → báo lỗi, không dừng chương trình
- [ ] Mỗi lỗi có thông báo riêng, đọc vào biết sai ở đâu
- [ ] Sau khi báo lỗi: không lưu vé và quay lại menu

### Doanh thu và database
- [ ] ⭐ Tổng doanh thu cộng theo **giá phải trả**, không phải giá gốc
- [ ] Danh sách có đủ mã ghế, tên khách, loại vé, giá phải trả
- [ ] ⭐ Tắt MySQL rồi đặt vé hoặc xem danh sách → báo lỗi, chương trình không dừng đột ngột

---

## 2. Code sạch, phân tầng rõ ràng

Học viên được tự chọn cách chia tầng và tên gọi, chỉ xét việc có tách đúng trách nhiệm hay không.

### Phân tầng
- [ ] Phần giao tiếp với người dùng chỉ nhập, xuất; không có SQL
- [ ] Phần xử lý quy định của rạp không dùng `Scanner`, không có SQL
- [ ] Phần làm việc với database chỉ đọc, ghi dữ liệu; không tính giá, không in menu
- [ ] ⭐ Quy định (trùng ghế, để trống, giá lớn hơn 0) và cách tính giá không nằm lẫn trong phần giao diện

### Hướng đối tượng
- [ ] Thuộc tính để `private`, truy cập qua phương thức
- [ ] ⭐ Mỗi loại vé có cách tính giá riêng; thêm loại mới không phải sửa `if/else` ở nhiều nơi

### Code sạch
- [ ] Tên class, phương thức, biến đọc là hiểu; đúng quy ước Java
- [ ] Mỗi phương thức làm một việc, không quá dài
- [ ] Không lặp code, không còn code thừa hoặc code bị comment lại
- [ ] Hệ số giá và các giá trị cố định khác được đặt tên, không viết rải rác

### Làm việc với database
- [ ] Dùng `PreparedStatement`, không nối chuỗi SQL
- [ ] Đóng kết nối sau khi dùng (ví dụ `try-with-resources`)
- [ ] ⭐ Bảng có ràng buộc để mã ghế không trùng (`PRIMARY KEY` hoặc `UNIQUE`)
- [ ] Không có `catch` rỗng nuốt mất lỗi

---

## 3. Git và nộp bài

### Commit có tuân theo Git Flow không?
- [ ] Có nhánh `main` và nhánh `develop`
- [ ] Mỗi chức năng làm trên một nhánh riêng tách từ `develop`, ví dụ `feature/dat-ve`, `feature/xem-doanh-thu`
- [ ] Làm xong chức năng thì gộp nhánh đó về `develop`
- [ ] Chỉ gộp `develop` vào `main` khi bản đó đã chạy ổn
- [ ] ⭐ Không commit thẳng chức năng lên `main`

### Chất lượng commit
- [ ] Commit theo từng chức năng, không dồn tất cả vào một commit
- [ ] Nội dung commit nói rõ đã làm gì, không phải `update`, `fix`, `abc`
- [ ] Không đẩy lên file thừa như `target/`, `.idea/`, `*.class`

### Nội dung repository
- [ ] Mở được link (repo để công khai hoặc đã cấp quyền)
- [ ] Có đủ source code, câu lệnh SQL tạo bảng và `README.md`
- [ ] README nêu các tầng và việc của từng tầng, khớp với code thật
- [ ] README trả lời được cách thêm vé **Sinh viên** giảm 20% (giá gốc × 0.8), khớp với code thật

---

## 4. Phần không bắt buộc

- [ ] Xuất được danh sách vé và tổng doanh thu ra file văn bản
- [ ] Phần ghi file tách riêng, không viết lẫn trong giao diện

---

## Câu hỏi thêm cho học viên

1. Vì sao bạn chia tầng như vậy?
2. Quy định "không đặt trùng ghế" đang nằm ở đâu, vì sao đặt ở đó?
3. Thêm loại vé Sinh viên thì sửa những file nào? Mở code và chỉ ra.

---

## Nhận xét

- **Làm tốt:**
- **Cần sửa:**
- **Nên ôn lại buổi:**
