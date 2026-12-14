# Codebase — HitShop BTVN buổi 09

Codebase làm theo đề `Lesson9/buoi-09-btvn.md` (gồm cả phần Mở rộng): Service, Controller và `OrderDAOImpl` nhận dependency qua constructor; `HitShop.main()` là composition root; `AppConfig` (Singleton) đọc cấu hình một lần; `PaymentServiceFactory` và `DAOFactory` chọn implementation.

Đặt `dao.type=memory` trong `application.properties` để chạy không cần MySQL; mặc định `dao.type=jdbc`.

Giữ cách viết Java console với `Scanner`, `switch-case`, vòng lặp `for`, method `static` và thông báo tiếng Việt.

## Chuẩn bị MySQL

Chạy các câu lệnh sau trong MySQL bằng tài khoản quản trị.

Tạo database và bảng:

```sql
CREATE DATABASE IF NOT EXISTS shop_db CHARACTER SET utf8mb4;
USE shop_db;

CREATE TABLE IF NOT EXISTS customers (
    id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NOT NULL
);

CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    price DECIMAL(12, 2) NOT NULL CHECK (price > 0),
    stock INT NOT NULL CHECK (stock >= 0),
    type VARCHAR(20) NOT NULL CHECK (type IN ('GENERAL', 'BOOK', 'CAKE')),
    author VARCHAR(150),
    brand VARCHAR(150)
);

CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(20) PRIMARY KEY,
    customer_id VARCHAR(20) NOT NULL,
    product_id VARCHAR(20) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    FOREIGN KEY (customer_id) REFERENCES customers(id),
    FOREIGN KEY (product_id) REFERENCES products(id)
);
```

Thêm dữ liệu mẫu (chỉ chạy một lần):

```sql
USE shop_db;

INSERT INTO customers (id, name, phone) VALUES
('C01', 'Linh Nguyễn', '0900000001'),
('C02', 'An', '0900000002');

INSERT INTO products (id, name, price, stock, type, author, brand) VALUES
('P01', 'Áo thun', 150000, 20, 'GENERAL', NULL, NULL),
('P02', 'Bình nước', 50000, 10, 'GENERAL', NULL, NULL);
```

Tạo tài khoản kết nối:

```sql
CREATE USER IF NOT EXISTS 'java_student'@'localhost'
IDENTIFIED BY 'JavaDemo_2026!Local';

GRANT SELECT, INSERT, UPDATE, DELETE ON shop_db.*
TO 'java_student'@'localhost';
```

Thông tin kết nối nằm ở `src/main/resources/application.properties`.
Nếu dùng tài khoản hoặc cổng MySQL khác, sửa các giá trị trong file này.

## Chạy chương trình

Mở terminal tại thư mục `Codebase` (thư mục chứa `pom.xml`):

```powershell
mvn compile
mvn exec:java
```

Trong IntelliJ IDEA, mở `pom.xml` dưới dạng Maven project rồi chạy class `HitShop`.

File `orders.txt` được ghi và đọc tại thư mục chạy chương trình.

## Chức năng

1. Thêm đơn hàng.
   Mã khách hàng hoặc mã sản phẩm đã có trong database thì dùng lại thông tin đã lưu.
2. Xem danh sách đơn hàng.
3. Sửa đơn hàng theo ID.
4. Xóa đơn hàng theo ID.
5. Kiểm tra sản phẩm có đắt không.
6. Thanh toán qua MoMo hoặc HITBank.
7. Lưu danh sách đơn hàng ra file `orders.txt`, mỗi dòng có dạng `O01|C01|P01|2`.
8. Đọc danh sách đơn hàng từ file `orders.txt`.
0. Thoát.

Nhập sai dữ liệu, không tìm thấy dữ liệu hoặc lỗi kết nối MySQL đều được báo lỗi, rồi chương trình hiển thị lại menu.

## Kiến trúc

```text
HitShop (View) → controller → service → dao → MySQL
```

| Package | Class | Trách nhiệm |
|---|---|---|
| (gốc) | `HitShop` | In menu, đọc dữ liệu nhập, tạo DTO, in kết quả do Controller trả về |
| `controller` | `OrderController`, `ProductController`, `PaymentController` | Gọi Service, bắt exception, trả nội dung hiển thị |
| `service` | `OrderService`, `ProductService`, `PaymentService`, `PaymentServiceFactory` | Interface khai báo nghiệp vụ; Factory chọn hình thức thanh toán |
| `service.impl` | `OrderServiceImpl`, `ProductServiceImpl`, `MoMoPaymentService`, `BankPaymentService` | Quy tắc nghiệp vụ, chuyển DTO thành model |
| `config` | `AppConfig` | Singleton đọc `application.properties` |
| `dao` | `CustomerDAO`, `ProductDAO`, `OrderDAO` (interface), `DbConnection`, `OrderFileStore`, `DAOFactory` | Khai báo thao tác dữ liệu; kết nối MySQL; đọc/ghi file; chọn DAO theo `dao.type` |
| `dao.impl` | `...DAOImpl` (JDBC), `...MemoryDAO` (bộ nhớ) | Cài đặt DAO |
| `dto` | `CustomerDTO`, `ProductDTO`, `OrderDTO` | Dữ liệu người dùng nhập |
| `model` | `Product`, `GeneralProduct`, `Book`, `Cake`, `Customer`, `Order` | Đối tượng nghiệp vụ |
