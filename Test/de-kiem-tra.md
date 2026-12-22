# Bài kiểm tra: Đặt vé xem phim

- **Thời gian:** 60 phút
- **Phạm vi:** kiến thức từ buổi 1 đến buổi 9
- **Được dùng:** giáo án và code cũ của chính bạn, kể cả `pom.xml` và phần kết nối database
- **Không được dùng:** công cụ AI, trao đổi với bạn khác

---

## Bối cảnh

Rạp chiếu phim HIT đang ghi vé bằng sổ tay nên hay bán trùng ghế và cộng sai tiền. Rạp cần một chương trình console để nhân viên đặt vé và xem doanh thu của **một suất chiếu**.

---

## Thông tin về vé

Mỗi vé gồm:

- **Mã ghế:** ví dụ `A1`, `B5`. Mỗi ghế chỉ có một vé.
- **Tên khách.**
- **Loại vé.**
- **Giá gốc:** do nhân viên nhập.

Giá khách phải trả phụ thuộc vào loại vé:

| Loại vé | Giá phải trả |
|---|---|
| Thường | Bằng giá gốc |
| VIP | Giá gốc × 1.5 |

Rạp dự định sẽ có thêm loại vé mới, mỗi loại có cách tính giá riêng.

---

## Chức năng

Chương trình hiển thị menu và lặp lại cho đến khi người dùng chọn thoát:

```text
===== RẠP CHIẾU PHIM HIT =====
1. Đặt vé
2. Xem danh sách vé và doanh thu
0. Thoát
```

### 1. Đặt vé

Nhân viên nhập loại vé, mã ghế, tên khách và giá gốc. Đặt thành công thì chương trình lưu vé và thông báo giá khách phải trả.

Quy định:

- Mã ghế và tên khách không được để trống.
- Giá gốc phải là số lớn hơn 0.
- Loại vé phải là loại rạp đang bán.
- Không được đặt ghế đã có người đặt.
- Mã ghế không phân biệt chữ hoa, chữ thường và khoảng trắng ở hai đầu: `a1` và `A1` là cùng một ghế.

Vi phạm quy định nào thì báo rõ lỗi đó, không lưu vé và quay lại menu.

### 2. Xem danh sách vé và doanh thu

- Hiển thị tất cả vé đã đặt: mã ghế, tên khách, loại vé, giá phải trả.
- Cuối danh sách là tổng doanh thu, tính theo **giá phải trả**.
- Chưa có vé nào thì thông báo cho người dùng.

---

## Yêu cầu chung

- Dữ liệu được lưu trong **MySQL**. Tắt chương trình rồi mở lại, các vé đã đặt vẫn còn.
- Nhập sai hoặc mất kết nối database thì chương trình **báo lỗi, không bị dừng đột ngột**.
- Code phải được **chia tầng**: phần giao tiếp với người dùng, phần xử lý quy định của rạp và phần làm việc với database tách riêng nhau.

Bạn **tự quyết định** bảng dữ liệu, các class, tên gọi và cách chia tầng, miễn là giải thích được lý do.

---

## Ví dụ

Bắt đầu khi chưa có vé nào, thực hiện lần lượt:

| Thao tác | Kết quả |
|---|---|
| Xem danh sách | Thông báo chưa có vé |
| Đặt vé thường, ghế `A1`, khách Linh, giá 80000 | Thành công, giá phải trả 80000 |
| Đặt vé VIP, ghế `a2`, khách An, giá 80000 | Thành công, giá phải trả 120000 |
| Đặt vé thường, ghế `a1`, khách Bình, giá 80000 | Báo ghế đã có người đặt |
| Đặt vé VIP, ghế `B1`, không nhập tên khách | Báo tên khách không được để trống |
| Đặt vé VIP, ghế `B1`, khách Chi, giá `abc` | Báo giá không hợp lệ |
| Xem danh sách | Hai vé `A1`, `A2`, tổng doanh thu 200000 |
| Thoát, mở lại, xem danh sách | Vẫn còn hai vé, tổng doanh thu 200000 |

Câu chữ của thông báo và cách trình bày do bạn tự chọn.

---

## Tiêu chí đánh giá

1. **Chạy được, kết quả đúng:** chương trình thực hiện đúng các chức năng và quy định ở trên.
2. **Code rõ ràng, chia tầng rõ ràng:** tên gọi dễ hiểu, mỗi phần làm đúng một việc, đọc vào biết phần nào phụ trách gì.

---

## Nếu còn thời gian

Phần này không bắt buộc. Thêm chức năng xuất danh sách vé và tổng doanh thu ra một file văn bản để rạp lưu trữ.

---

## Nộp bài

Đưa lên một repository GitHub và gửi đường dẫn trước khi hết giờ. Repository gồm:

- Source code.
- Câu lệnh SQL tạo bảng.
- `README.md` viết ngắn gọn:
  1. Bạn chia chương trình thành những tầng nào, mỗi tầng làm việc gì?
  2. Nếu rạp thêm loại vé **Sinh viên** giảm 20%, bạn cần thêm hoặc sửa những chỗ nào?

Nên hoàn thành từng chức năng rồi commit. Chưa kịp làm hết vẫn nộp phần đã có.
