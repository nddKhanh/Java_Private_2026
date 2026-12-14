# 🚀 BTVN BUỔI 09: SOLID, DEPENDENCY INJECTION, SINGLETON VÀ FACTORY — HITSHOP

## I. Tổng kết buổi trước

Ở buổi 8, chúng ta đã refactor **HitShop** theo kiến trúc phân tầng: các class được chia vào package `model`, `dto`, `dao`, `service`, `controller`; `HitShop` chỉ còn đóng vai trò View; dữ liệu người dùng nhập được đóng gói trong DTO.

Tuy nhiên, các tầng vẫn còn phụ thuộc chặt vào nhau:

- Mỗi Service tự tạo DAO bằng `new ...DAOImpl()`, mỗi Controller tự tạo Service bằng `new ...ServiceImpl()`. Field đã khai báo kiểu interface nhưng class vẫn biết chính xác implementation nào đang được dùng.
- Mỗi lần mở kết nối database, chương trình lại đọc file `application.properties`.
- Controller thanh toán tự quyết định tạo `MoMoPaymentService` hay `BankPaymentService`; thêm hình thức thanh toán mới phải sửa Controller.

### Cấu trúc thư mục sau buổi 8

```text
HitShop/
├── pom.xml
├── README.md
├── orders.txt
└── src/main/
    ├── resources/
    │   └── application.properties
    └── java/
        ├── HitShop.java
        ├── model/
        │   ├── Product.java
        │   ├── GeneralProduct.java
        │   ├── Book.java
        │   ├── Cake.java
        │   ├── Customer.java
        │   └── Order.java
        ├── dto/
        │   ├── CustomerDTO.java
        │   ├── ProductDTO.java
        │   └── OrderDTO.java
        ├── dao/
        │   ├── DbConnection.java
        │   ├── OrderFileStore.java
        │   ├── CustomerDAO.java
        │   ├── ProductDAO.java
        │   ├── OrderDAO.java
        │   └── impl/
        │       ├── CustomerDAOImpl.java
        │       ├── ProductDAOImpl.java
        │       └── OrderDAOImpl.java
        ├── service/
        │   ├── ProductService.java
        │   ├── OrderService.java
        │   ├── PaymentService.java
        │   └── impl/
        │       ├── ProductServiceImpl.java
        │       ├── OrderServiceImpl.java
        │       ├── MoMoPaymentService.java
        │       └── BankPaymentService.java
        └── controller/
            ├── ProductController.java
            ├── OrderController.java
            └── PaymentController.java
```

## II. Giới thiệu bài tập

Ở buổi 9, chúng ta tiếp tục **refactor** HitShop theo các nguyên tắc và mẫu thiết kế đã học:

| Kiến thức | Áp dụng vào HitShop |
|---|---|
| **DIP** và **Dependency Injection** | Service, Controller và `OrderDAOImpl` nhận dependency qua constructor, chỉ biết interface |
| **Composition root** | `HitShop.main()` là nơi duy nhất tạo và lắp các DAO, Service, Controller |
| **Singleton** | `AppConfig` đọc cấu hình một lần, dùng chung cho cả chương trình |
| **Factory** | `PaymentServiceFactory` quyết định tạo hình thức thanh toán nào |

Sau khi hoàn thành, luồng tạo object của chương trình như sau:

```text
HitShop.main()
   ├── tạo DAO          (CustomerDAOImpl, ProductDAOImpl, OrderDAOImpl)
   ├── tạo Service      ← truyền DAO vào constructor
   └── tạo Controller   ← truyền Service vào constructor
```

Đây là bài refactor: **giữ nguyên menu 0–8, database và kết quả của các chức năng buổi 8**. Không bổ sung chức năng mới.

## III. Yêu cầu bài tập

### 1. Tạo class `AppConfig` theo mẫu Singleton

Tạo package `config` trong `src/main/java/` và class `AppConfig.java`.

`AppConfig` đọc file `application.properties` **một lần duy nhất** khi được sử dụng lần đầu, các lần sau dùng lại dữ liệu đã đọc.

**Thuộc tính:**

- `private static AppConfig instance`: object duy nhất của class.
- `private Properties properties`: dữ liệu đọc được từ file cấu hình.

**Constructor:**

- `private AppConfig()`: đọc `application.properties` vào `properties`. Nếu không tìm thấy hoặc không đọc được file, throw `IllegalStateException` với thông báo phù hợp.

**Method:**

| Method | Mô tả |
|---|---|
| `public static AppConfig getInstance()` | Nếu `instance` chưa được tạo thì tạo mới; trả về `instance` |
| `public String getDbUrl()` | Trả về giá trị `db.url` |
| `public String getDbUsername()` | Trả về giá trị `db.username` |
| `public String getDbPassword()` | Trả về giá trị `db.password` |

**Cập nhật `DbConnection`:** không tự đọc file cấu hình nữa; lấy thông tin kết nối qua `AppConfig.getInstance()`.

**Yêu cầu:** Không nơi nào trong chương trình tạo `AppConfig` bằng `new`, ngoài chính class `AppConfig`.

### 2. Truyền dependency cho DAO qua constructor

`OrderDAOImpl` sử dụng `CustomerDAO` và `ProductDAO` để đọc khách hàng, sản phẩm của đơn hàng.

- Hai thuộc tính khai báo theo kiểu interface: `CustomerDAO customerDAO`, `ProductDAO productDAO`.
- Bổ sung constructor nhận hai dependency:

```java
public OrderDAOImpl(CustomerDAO customerDAO, ProductDAO productDAO)
```

- `OrderDAOImpl` không tự tạo `CustomerDAOImpl`, `ProductDAOImpl`.

### 3. Truyền dependency cho Service qua constructor

Các class trong `service.impl` không tự tạo DAO; DAO được truyền vào qua constructor.

**`ProductServiceImpl`**

- Thuộc tính: `ProductDAO productDAO`.
- Constructor:

```java
public ProductServiceImpl(ProductDAO productDAO)
```

**`OrderServiceImpl`**

- Thuộc tính: `OrderDAO orderDAO`, `CustomerDAO customerDAO`, `ProductDAO productDAO`, `OrderFileStore orderFileStore`.
- Constructor:

```java
public OrderServiceImpl(OrderDAO orderDAO, CustomerDAO customerDAO,
                        ProductDAO productDAO, OrderFileStore orderFileStore)
```

**Yêu cầu chung:**

- Kiểu tham số của constructor là **interface** (`ProductDAO`, không phải `ProductDAOImpl`). Riêng `OrderFileStore` không có interface nên giữ nguyên kiểu class.
- Thuộc tính dependency khai báo `private final`.
- Các method nghiệp vụ giữ nguyên.
- Sau bước này, package `service.impl` không còn `import dao.impl...`.

### 4. Truyền dependency cho Controller qua constructor

**`ProductController`**

- Thuộc tính: `ProductService productService`.
- Constructor: `public ProductController(ProductService productService)`.

**`OrderController`**

- Thuộc tính: `OrderService orderService`.
- Constructor: `public OrderController(OrderService orderService)`.

Các method của Controller giữ nguyên. Sau bước này, package `controller` không còn `import service.impl...`.

### 5. Tạo `PaymentServiceFactory` theo mẫu Factory

Tạo class `PaymentServiceFactory.java` trong package `service`.

**Method:**

```java
public static PaymentService create(int method)
```

| `method` | Kết quả |
|---|---|
| `1` | Trả về object `MoMoPaymentService` |
| `2` | Trả về object `BankPaymentService` |
| Giá trị khác | Throw `IllegalArgumentException` với thông báo `Lựa chọn không hợp lệ!` |

Kiểu trả về là interface `PaymentService`.

**Cập nhật `PaymentController`:**

- Method `pay(String orderId, int method)` lấy object thanh toán từ `PaymentServiceFactory.create(method)` thay vì tự chọn class.
- Bắt `IllegalArgumentException` và trả về thông báo lỗi.
- `PaymentController` không còn `import service.impl...`.

### 6. Cập nhật `HitShop.java` thành composition root

`HitShop.main()` là nơi duy nhất tạo các object và nối chúng với nhau.

- Ba thuộc tính `orderController`, `productController`, `paymentController` chỉ khai báo, không khởi tạo ngay tại dòng khai báo.
- Đầu method `main()`, trước vòng lặp menu, tạo các object **theo thứ tự từ tầng dưới lên**:

| Thứ tự | Object | Truyền vào constructor |
|---|---|---|
| 1 | `CustomerDAO`, `ProductDAO` | — |
| 2 | `OrderDAO` | `CustomerDAO`, `ProductDAO` |
| 3 | `OrderFileStore` | — |
| 4 | `ProductService` | `ProductDAO` |
| 5 | `OrderService` | `OrderDAO`, `CustomerDAO`, `ProductDAO`, `OrderFileStore` |
| 6 | `ProductController`, `OrderController` | Service tương ứng |
| 7 | `PaymentController` | — |

- Biến lưu object khai báo theo kiểu interface, ví dụ `ProductDAO productDAO = new ProductDAOImpl();`.
- Một object DAO được dùng chung cho mọi nơi cần nó; không tạo hai `ProductDAOImpl` khác nhau.
- Phần menu và các chức năng giữ nguyên như buổi 8.

## IV. Kết quả mong đợi

Sau khi hoàn thành, HitShop vẫn hoạt động như buổi 8, nhưng các class chỉ phụ thuộc vào interface:

| Thành phần | Biết đến class implementation nào |
|---|---|
| `HitShop.main()` | Tất cả DAO, Service: nơi duy nhất tạo và lắp object |
| `PaymentServiceFactory` | `MoMoPaymentService`, `BankPaymentService` |
| `controller` | Không biết class nào trong `service.impl` |
| `service.impl` | Không biết class nào trong `dao.impl` |
| `OrderDAOImpl` | Không biết `CustomerDAOImpl`, `ProductDAOImpl` |
| `DbConnection` | Lấy cấu hình qua `AppConfig`, không đọc file |

### Một số trường hợp cần kiểm tra

Dữ liệu ban đầu: khách hàng C01, C02, sản phẩm P01, P02 như buổi 7; chưa có đơn hàng.

| Trường hợp | Kết quả mong đợi |
|---|---|
| Thêm đơn O01 với C01, P01, số lượng 2 | Thêm thành công; không lưu trùng C01, P01 |
| Thêm đơn với khách hàng mới và Book mới | Khách hàng, sản phẩm, đơn hàng được lưu vào database |
| Thêm lại đơn mã O01 | `Mã đơn hàng đã tồn tại!` |
| Xem danh sách đơn hàng | Hiển thị như buổi 8 |
| Sửa mã, khách hàng, sản phẩm, số lượng của đơn hàng | Kết quả như buổi 8 |
| Xóa đơn không tồn tại | `Không tìm thấy đơn hàng!` |
| Kiểm tra giá sản phẩm | Kết quả như buổi 8 |
| Lưu file rồi đọc file | Nội dung file đúng danh sách đơn hàng trong database |
| Thanh toán bằng MoMo, HITBank | Thông báo như buổi 8 |
| Thanh toán với lựa chọn 9 | `Lựa chọn không hợp lệ!` |
| Đổi `db.password` thành mật khẩu sai rồi xem danh sách | Báo `Lỗi cơ sở dữ liệu: ...`, chương trình không thoát |

Kiểm tra thêm:

- Tìm `new` trong toàn bộ project: các class `...DAOImpl`, `...ServiceImpl` chỉ được tạo trong `HitShop.java`; `MoMoPaymentService`, `BankPaymentService` chỉ được tạo trong `PaymentServiceFactory`.
- Package `controller` không `import service.impl`; package `service.impl` không `import dao.impl`.
- `application.properties` chỉ được đọc trong `AppConfig`.

### Cấu trúc thư mục sau buổi 9

```text
HitShop/
├── pom.xml
├── README.md
├── orders.txt
└── src/main/
    ├── resources/
    │   └── application.properties
    └── java/
        ├── HitShop.java                      (Cập nhật)
        ├── config/
        │   └── AppConfig.java                (Mới)
        ├── model/
        │   ├── Product.java
        │   ├── GeneralProduct.java
        │   ├── Book.java
        │   ├── Cake.java
        │   ├── Customer.java
        │   └── Order.java
        ├── dto/
        │   ├── CustomerDTO.java
        │   ├── ProductDTO.java
        │   └── OrderDTO.java
        ├── dao/
        │   ├── DbConnection.java             (Cập nhật)
        │   ├── OrderFileStore.java
        │   ├── CustomerDAO.java
        │   ├── ProductDAO.java
        │   ├── OrderDAO.java
        │   └── impl/
        │       ├── CustomerDAOImpl.java
        │       ├── ProductDAOImpl.java
        │       └── OrderDAOImpl.java         (Cập nhật)
        ├── service/
        │   ├── ProductService.java
        │   ├── OrderService.java
        │   ├── PaymentService.java
        │   ├── PaymentServiceFactory.java    (Mới)
        │   └── impl/
        │       ├── ProductServiceImpl.java   (Cập nhật)
        │       ├── OrderServiceImpl.java     (Cập nhật)
        │       ├── MoMoPaymentService.java
        │       └── BankPaymentService.java
        └── controller/
            ├── ProductController.java        (Cập nhật)
            ├── OrderController.java          (Cập nhật)
            └── PaymentController.java        (Cập nhật)
```

![Biểu đồ lớp UML BTVN buổi 9](buoi-09-class-diagram.svg)

## V. Tổng kết

Sau khi hoàn thành bài tập, học viên cần nắm được:

- **SRP:** Mỗi class chỉ có một lý do để thay đổi; kiến trúc phân tầng của buổi 8 là kết quả của SRP.
- **DIP:** Service và Controller phụ thuộc vào interface, không phụ thuộc class cụ thể.
- **Dependency Injection:** Class nhận dependency qua constructor thay vì tự tạo bằng `new`.
- **Composition root:** Một nơi duy nhất tạo và lắp các object, theo thứ tự từ tầng dưới lên.
- **Singleton:** Constructor `private`, thuộc tính `static` giữ object duy nhất, method `getInstance()` để truy cập.
- **Factory:** Gom việc chọn và tạo object vào một chỗ; nơi sử dụng chỉ làm việc với interface.

### 💡 Một số câu hỏi để suy ngẫm

1. Sau khi refactor, nếu muốn đổi cách lưu sản phẩm từ MySQL sang file, cần sửa những class nào? Những class nào giữ nguyên?
2. Vì sao `HitShop.main()` phải tạo DAO trước, rồi mới tạo Service và Controller?
3. Vì sao `AppConfig` dùng Singleton, nhưng `Connection` không nên dùng Singleton?
4. Khi thêm hình thức thanh toán qua ví điện tử mới, cần sửa những class nào? So sánh với cách làm trước khi có `PaymentServiceFactory`.

## VI. Mở rộng — Chạy HitShop không cần MySQL

Mục tiêu: chứng minh tầng Service đã độc lập với JDBC bằng cách chạy toàn bộ HitShop với dữ liệu lưu trong bộ nhớ, chỉ đổi cấu hình, không sửa Service và Controller.

**1. Bổ sung cấu hình**

Thêm vào `application.properties`:

```properties
# jdbc: lưu trong MySQL; memory: lưu trong bộ nhớ
dao.type=jdbc
```

Thêm vào `AppConfig` method `public String getDaoType()`, trả về giá trị `dao.type`; mặc định `jdbc` nếu không khai báo.

**2. Tạo các DAO lưu trong bộ nhớ** trong package `dao.impl`:

| Class | Implements | Yêu cầu |
|---|---|---|
| `CustomerMemoryDAO` | `CustomerDAO` | Lưu trong `List<Customer>`; khởi tạo sẵn C01, C02 như dữ liệu mẫu buổi 7 |
| `ProductMemoryDAO` | `ProductDAO` | Lưu trong `List<Product>`; khởi tạo sẵn P01, P02 như dữ liệu mẫu buổi 7 |
| `OrderMemoryDAO` | `OrderDAO` | Lưu trong `List<Order>`; `updateOrder`, `deleteOrder` trả về `false` khi không tìm thấy đơn hàng |

Các method có cùng ý nghĩa với implementation JDBC: `findById` trả về `null` khi không tìm thấy, `findAll` trả về danh sách mới.

**3. Tạo class `DAOFactory`** trong package `dao`:

| Method | Mô tả |
|---|---|
| `public static CustomerDAO createCustomerDAO()` | `dao.type=memory` trả về `CustomerMemoryDAO`, ngược lại trả về `CustomerDAOImpl` |
| `public static ProductDAO createProductDAO()` | Tương tự với sản phẩm |
| `public static OrderDAO createOrderDAO(CustomerDAO customerDAO, ProductDAO productDAO)` | Tương tự với đơn hàng |

**4. Cập nhật `HitShop.main()`:** tạo các DAO qua `DAOFactory` thay vì `new ...DAOImpl()`.

**Yêu cầu:** Với `dao.type=memory`, tắt MySQL Server, chạy lại các trường hợp kiểm tra tại mục IV (trừ trường hợp mật khẩu sai): kết quả giống với khi dùng MySQL. Dữ liệu bị mất khi thoát chương trình.
