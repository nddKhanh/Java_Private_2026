# 🚀 BTVN BUỔI 08: TÁCH TẦNG, MVC VÀ DTO — HITSHOP

## I. Tổng kết buổi trước

Ở buổi 7, chúng ta đã chuyển **HitShop** sang Maven project và lưu dữ liệu khách hàng, sản phẩm, đơn hàng trong MySQL thông qua JDBC. Các class `CustomerDAO`, `ProductDAO`, `OrderDAO` đảm nhận việc đọc/ghi dữ liệu.

Tuy nhiên, các class trong chương trình vẫn đang làm thay việc của nhau:

- `HitShop` vừa hiển thị menu, nhập dữ liệu, vừa tạo object, kiểm tra khách hàng/sản phẩm đã tồn tại và gọi trực tiếp DAO.
- Các Service vừa xử lý nghiệp vụ, vừa in danh sách và thông báo ra console; chức năng sửa đơn hàng còn phải gọi ngược lại `HitShop` để nhập dữ liệu.
- Toàn bộ class nằm chung một thư mục, khó nhận biết class nào thuộc phần nào của chương trình.

### Cấu trúc thư mục sau buổi 7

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
        ├── DbConnection.java
        ├── CustomerDAO.java
        ├── ProductDAO.java
        ├── OrderDAO.java
        ├── OrderFileStore.java
        ├── Product.java
        ├── GeneralProduct.java
        ├── Book.java
        ├── Cake.java
        ├── Customer.java
        ├── Order.java
        ├── ProductService.java
        ├── ProductServiceImpl.java
        ├── OrderService.java
        ├── OrderServiceImpl.java
        ├── PaymentService.java
        ├── MoMoPaymentService.java
        └── BankPaymentService.java
```

`OrderFileStore` là class đọc/ghi file `orders.txt`. Nếu chức năng đọc/ghi file đang được viết trong class khác, xem class đó là `OrderFileStore` khi làm bài.

## II. Giới thiệu bài tập

Ở buổi 8, chúng ta **refactor** HitShop theo **kiến trúc phân tầng** và mô hình **MVC**:

```text
HitShop (View) → Controller → Service → DAO → MySQL
```

| Tầng | Trách nhiệm |
|---|---|
| View (`HitShop`) | Hiển thị menu, nhập dữ liệu, in kết quả |
| Controller | Nhận dữ liệu từ View, gọi Service, trả về nội dung cần hiển thị |
| Service | Kiểm tra quy tắc nghiệp vụ, tạo model, gọi DAO |
| DAO | Đọc/ghi dữ liệu trong MySQL |

Dữ liệu người dùng nhập được đóng gói trong các class **DTO** và chuyển từ View xuống Service. Các class được chia vào **package** theo tầng.

Đây là bài refactor: **giữ nguyên menu 0–8, database và kết quả của các chức năng buổi 7**. Không bổ sung chức năng mới.

## III. Yêu cầu bài tập

### 1. Chia package

Tạo các package trong `src/main/java/` và chuyển các class vào package tương ứng:

| Package | Class |
|---|---|
| `model` | `Product`, `GeneralProduct`, `Book`, `Cake`, `Customer`, `Order` |
| `dto` | `CustomerDTO`, `ProductDTO`, `OrderDTO` (tạo mới ở bước 3) |
| `dao` | `DbConnection`, `OrderFileStore`, các interface DAO (bước 2) |
| `dao.impl` | Các class `...DAOImpl` triển khai interface DAO (bước 2) |
| `service` | `ProductService`, `OrderService`, `PaymentService` |
| `service.impl` | `ProductServiceImpl`, `OrderServiceImpl`, `MoMoPaymentService`, `BankPaymentService` |
| `controller` | `ProductController`, `OrderController`, `PaymentController` (tạo mới ở bước 5) |

`impl` là package con nằm trong `dao` và `service`, chứa các class triển khai interface của package cha. Package con được khai báo bằng tên đầy đủ, ví dụ `package dao.impl;`; class trong `dao.impl` vẫn phải `import` các interface của `dao`.

`HitShop.java` giữ nguyên tại `src/main/java/`, không khai báo package.

Khi chuyển class vào package:

- Dòng đầu tiên của file khai báo package, ví dụ `package model;` hoặc `package service.impl;`.
- Khi sử dụng class ở package khác, thêm `import`, ví dụ `import model.Product;`.
- Class, constructor và method được gọi từ package khác phải khai báo `public`.

Trong IntelliJ IDEA, có thể kéo thả file vào package hoặc dùng **Refactor → Move**; IntelliJ tự cập nhật dòng `package` và `import`.

**Yêu cầu:** Sau bước này, chương trình chạy được bằng `mvn compile exec:java` và các chức năng hoạt động như buổi 7.

### 2. Tầng DAO: tách interface và implementation

Mỗi DAO gồm một **interface** khai báo các thao tác dữ liệu và một **class triển khai** chứa câu SQL.

- Đổi tên các class DAO hiện có thành `CustomerDAOImpl`, `ProductDAOImpl`, `OrderDAOImpl` và chuyển vào package `dao.impl`.
- Tạo ba interface mang tên `CustomerDAO`, `ProductDAO`, `OrderDAO` trong package `dao`.
- Mỗi class `...DAOImpl` `implements` interface tương ứng, dùng `@Override` cho các method.

**`CustomerDAO.java`**

```java
public interface CustomerDAO {
    void addCustomer(Customer customer) throws SQLException;
    Customer findById(String id) throws SQLException;
}
```

**`ProductDAO.java`**

```java
public interface ProductDAO {
    void addProduct(Product product) throws SQLException;
    Product findById(String id) throws SQLException;
    List<Product> findAll() throws SQLException;
}
```

**`OrderDAO.java`**

```java
public interface OrderDAO {
    void addOrder(Order order) throws SQLException;
    Order findById(String id) throws SQLException;
    List<Order> findAll() throws SQLException;
    boolean updateOrder(String oldId, Order order) throws SQLException;
    boolean deleteOrder(String id) throws SQLException;
}
```

- `findById` trả về `null` nếu không tìm thấy.
- `updateOrder` và `deleteOrder` trả về `true` nếu có dòng được cập nhật/xóa, `false` nếu không có dòng nào. DAO không tự báo lỗi "không tìm thấy đơn hàng"; việc này do Service quyết định.
- Khi một DAO cần dùng DAO khác, khai báo field theo kiểu interface:

```java
private CustomerDAO customerDAO = new CustomerDAOImpl();
```

Trong IntelliJ IDEA, chọn class DAO hiện có, dùng **Refactor → Extract Interface**, chọn **Rename original class and use interface where possible** để IntelliJ tạo interface và đổi tên class; sau đó dùng **Refactor → Move** chuyển class `...DAOImpl` vào `dao.impl`.

**Yêu cầu:** Câu SQL chỉ nằm trong các class `...DAOImpl`. DAO không dùng `Scanner`, không in ra console.

### 3. Tạo các class DTO

DTO (Data Transfer Object) dùng để mang dữ liệu người dùng nhập từ View xuống Service. DTO chỉ gồm thuộc tính, constructor nhận đủ thuộc tính và getter; không kiểm tra dữ liệu, không chứa nghiệp vụ.

**`CustomerDTO.java`**

- Thuộc tính: `String id`, `String name`, `String phone`.

**`ProductDTO.java`**

- Thuộc tính: `String type`, `String id`, `String name`, `double price`, `int stock`, `String author`, `String brand`.
- `type` nhận một trong ba giá trị `GENERAL`, `BOOK`, `CAKE`.
- `author` chỉ có giá trị khi `type` là `BOOK`, `brand` chỉ có giá trị khi `type` là `CAKE`; các trường hợp còn lại để `null`.

**`OrderDTO.java`**

- Thuộc tính: `String id`, `CustomerDTO customer`, `ProductDTO product`, `int quantity`.

**Vì sao cần DTO?** Khi thêm đơn hàng, nếu mã khách hàng đã tồn tại thì chương trình dùng khách hàng đã lưu, dữ liệu vừa nhập không được dùng. Dữ liệu nhập chỉ trở thành `Customer`, `Product` sau khi Service kiểm tra và quyết định cần tạo mới.

### 4. Tầng Service

Service chứa quy tắc nghiệp vụ và gọi DAO để đọc/ghi dữ liệu.

**Yêu cầu chung:**

- Service không dùng `Scanner`, không in ra console, không gọi đến `HitShop`.
- Khai báo DAO theo kiểu interface, khởi tạo bằng class triển khai: `private OrderDAO orderDAO = new OrderDAOImpl();`.
- Khi dữ liệu không hợp lệ hoặc không tìm thấy dữ liệu, `throw new IllegalArgumentException(...)` với thông báo như buổi 7.
- Chuyển DTO thành model trong Service; constructor và setter của model tiếp tục kiểm tra dữ liệu như các buổi trước.

#### 4.1. `ProductService`

```java
public interface ProductService {
    Product findById(String id) throws SQLException;
    List<Product> getProducts() throws SQLException;
}
```

- `findById`: trả về sản phẩm; nếu không tìm thấy, throw exception `Không tìm thấy sản phẩm!`.
- `getProducts`: trả về danh sách sản phẩm, không in ra console.

#### 4.2. `OrderService`

```java
public interface OrderService {
    void addOrder(OrderDTO orderDTO) throws SQLException;
    List<Order> getOrders() throws SQLException;
    void updateOrderId(String id, String newId) throws SQLException;
    void updateOrderCustomer(String id, CustomerDTO customerDTO) throws SQLException;
    void updateOrderProduct(String id, ProductDTO productDTO) throws SQLException;
    void updateOrderQuantity(String id, int quantity) throws SQLException;
    void deleteOrder(String id) throws SQLException;
    void saveOrdersToFile() throws SQLException, IOException;
    List<String> readOrdersFromFile() throws IOException;
}
```

`OrderServiceImpl` sử dụng `OrderDAO`, `CustomerDAO`, `ProductDAO` và `OrderFileStore`.

| Method | Yêu cầu |
|---|---|
| `addOrder` | Từ chối nếu mã đơn hàng đã tồn tại. Nếu mã khách hàng đã có trong database thì dùng khách hàng đã lưu, ngược lại tạo `Customer` từ `CustomerDTO`; làm tương tự với sản phẩm (tạo `GeneralProduct`, `Book` hoặc `Cake` theo `type`). Tạo `Order` để kiểm tra số lượng; chỉ khi tạo thành công mới lưu khách hàng/sản phẩm mới và đơn hàng |
| `getOrders` | Trả về danh sách đơn hàng |
| `updateOrderId` | Đổi mã đơn hàng |
| `updateOrderCustomer` | Đổi khách hàng của đơn; mã đã có thì dùng khách hàng đã lưu, chưa có thì tạo và lưu khách hàng mới |
| `updateOrderProduct` | Đổi sản phẩm của đơn; mã đã có thì dùng sản phẩm đã lưu, chưa có thì tạo và lưu sản phẩm mới |
| `updateOrderQuantity` | Đổi số lượng mua |
| `deleteOrder` | Xóa đơn hàng |
| `saveOrdersToFile` | Lấy danh sách đơn hàng từ database rồi ghi ra file |
| `readOrdersFromFile` | Trả về các dòng đọc được từ file |

Với bốn method `updateOrder...` và `deleteOrder`, nếu không tìm thấy đơn hàng thì throw exception `Không tìm thấy đơn hàng!`.

#### 4.3. `PaymentService`

Đổi kiểu trả về của `pay` từ `void` thành `String`:

```java
public interface PaymentService {
    String pay(String orderId);
}
```

`MoMoPaymentService` và `BankPaymentService` trả về câu thông báo thanh toán thay vì in ra console. Nội dung thông báo giữ nguyên như buổi 5.

### 5. Tầng Controller

Controller nhận dữ liệu từ View, gọi Service, bắt exception và **trả về `String`** là nội dung View cần in.

**Yêu cầu chung:**

- Controller khai báo Service theo kiểu interface và khởi tạo bằng `new`.
- Controller không dùng `Scanner`, không in ra console, không gọi DAO.
- Khi bắt exception:
  - `IllegalArgumentException`: trả về `e.getMessage()`.
  - `SQLException`: trả về `Lỗi cơ sở dữ liệu: ` kèm `e.getMessage()`.
  - `IOException`: trả về thông báo lỗi đọc/ghi file như buổi 7.

**`ProductController.java`**

- Thuộc tính: `ProductService productService`.
- `public String checkExpensive(String productId)`: trả về `Sản phẩm đắt`, `Sản phẩm không đắt` hoặc thông báo lỗi.

**`OrderController.java`**

- Thuộc tính: `OrderService orderService`.

| Method | Kết quả trả về khi thành công |
|---|---|
| `public String addOrder(OrderDTO orderDTO)` | `Thêm đơn hàng thành công!` |
| `public String getOrderList()` | Mỗi đơn hàng một dòng; danh sách rỗng trả về `Danh sách đơn hàng trống!` |
| `public String updateOrderId(String id, String newId)` | `Sửa đơn hàng thành công!` |
| `public String updateOrderCustomer(String id, CustomerDTO customerDTO)` | `Sửa đơn hàng thành công!` |
| `public String updateOrderProduct(String id, ProductDTO productDTO)` | `Sửa đơn hàng thành công!` |
| `public String updateOrderQuantity(String id, int quantity)` | `Sửa đơn hàng thành công!` |
| `public String deleteOrder(String id)` | `Xóa đơn hàng thành công!` |
| `public String saveOrders()` | `Lưu danh sách đơn hàng thành công.` |
| `public String readOrders()` | Các dòng trong file; file rỗng trả về `File không có đơn hàng nào.` |

**`PaymentController.java`**

- `public String pay(String orderId, int method)`: `method` bằng `1` thanh toán qua MoMo, bằng `2` thanh toán qua HITBank; lựa chọn khác trả về `Lựa chọn không hợp lệ!`.

### 6. Cập nhật `HitShop.java`

`HitShop` đóng vai trò **View**: hiển thị menu, nhập dữ liệu, tạo DTO, gọi Controller và in kết quả trả về.

Khai báo ba Controller:

```java
public static OrderController orderController = new OrderController();
public static ProductController productController = new ProductController();
public static PaymentController paymentController = new PaymentController();
```

Giữ nguyên menu buổi 7:

```text
===== HITSHOP - QUẢN LÝ ĐƠN HÀNG =====
1. Thêm đơn hàng
2. Xem danh sách đơn hàng
3. Sửa đơn hàng theo ID
4. Xóa đơn hàng theo ID
5. Kiểm tra sản phẩm có đắt không
6. Thanh toán đơn hàng
7. Lưu danh sách đơn hàng ra file
8. Đọc danh sách đơn hàng từ file
0. Thoát
```

Khi thực hiện các chức năng:

- **Thêm đơn hàng:** nhập mã đơn hàng, thông tin khách hàng, loại và thông tin sản phẩm, số lượng như buổi 7; tạo `CustomerDTO`, `ProductDTO`, `OrderDTO` rồi gọi `orderController.addOrder()`.
- **Sửa đơn hàng:** nhập mã đơn hàng, chọn thông tin cần sửa (ID, khách hàng, sản phẩm, số lượng), nhập dữ liệu mới; gọi method `updateOrder...` tương ứng của `OrderController`.
- **Xem, xóa, lưu file, đọc file:** gọi method tương ứng của `OrderController`.
- **Kiểm tra giá:** nhập mã sản phẩm, gọi `productController.checkExpensive()`.
- **Thanh toán:** nhập mã đơn hàng và hình thức thanh toán, gọi `paymentController.pay()`.
- In ra kết quả `String` mà Controller trả về.

**Yêu cầu:**

- `HitShop` không khai báo hoặc gọi Service, DAO; không tạo object `Customer`, `Product`, `Order`.
- Giữ `try/catch` cho lỗi nhập số (`NumberFormatException`) trong `HitShop`, vì chuyển dữ liệu nhập thành số là việc của View.
- Lỗi database được Controller xử lý; `HitShop` không cần bắt `SQLException`.

**Thay đổi được chấp nhận so với buổi 7:**

- Không cần thông báo "khách hàng/sản phẩm đã có, dùng thông tin đã lưu".
- Khi sửa đơn hàng không tồn tại, thông báo `Không tìm thấy đơn hàng!` có thể hiển thị sau khi nhập dữ liệu cần sửa.

## IV. Kết quả mong đợi

Sau khi hoàn thành, HitShop vẫn hoạt động như buổi 7, nhưng mỗi class chỉ đảm nhận một loại công việc:

| Thành phần | Trách nhiệm |
|---|---|
| `HitShop` | Hiển thị menu, nhập dữ liệu, tạo DTO, in kết quả |
| `controller` | Nhận yêu cầu, gọi Service, trả nội dung hiển thị |
| `service`, `service.impl` | Interface khai báo nghiệp vụ; class triển khai kiểm tra nghiệp vụ, chuyển DTO thành model, gọi DAO |
| `dao`, `dao.impl` | Interface khai báo thao tác dữ liệu; class triển khai đọc/ghi MySQL; `OrderFileStore` đọc/ghi file |
| `dto` | Mang dữ liệu người dùng nhập |
| `model` | Đại diện khách hàng, sản phẩm, đơn hàng |

### Một số trường hợp cần kiểm tra

Dữ liệu ban đầu: khách hàng C01, C02, sản phẩm P01, P02 như buổi 7; chưa có đơn hàng.

| Trường hợp | Kết quả mong đợi |
|---|---|
| Thêm đơn O01 với C01, P01, số lượng 2 | Thêm thành công; không lưu trùng C01, P01 |
| Thêm đơn với khách hàng mới và Book mới | Khách hàng, sản phẩm, đơn hàng được lưu vào database |
| Thêm lại đơn mã O01 | `Mã đơn hàng đã tồn tại!` |
| Thêm đơn với khách hàng mới có số điện thoại rỗng | Báo lỗi; khách hàng không được lưu |
| Thêm đơn với khách hàng mới, số lượng vượt tồn kho | Báo lỗi; khách hàng và đơn hàng không được lưu |
| Xem danh sách đơn hàng | Hiển thị như buổi 7 |
| Sửa mã đơn, sửa khách hàng, sửa sản phẩm thành Cake mới | Sửa thành công, dữ liệu trong database cập nhật đúng |
| Sửa số lượng vượt tồn kho | Báo lỗi, dữ liệu không thay đổi |
| Sửa hoặc xóa đơn không tồn tại | `Không tìm thấy đơn hàng!` |
| Kiểm tra giá sản phẩm thường, Book, Cake và mã không tồn tại | Đúng ngưỡng giá từng loại; mã không tồn tại báo `Không tìm thấy sản phẩm!` |
| Lưu file rồi đọc file | Nội dung file đúng danh sách đơn hàng trong database |
| Dừng MySQL rồi xem danh sách | Báo `Lỗi cơ sở dữ liệu: ...`, chương trình không thoát |
| Thanh toán bằng MoMo, HITBank | Thông báo như buổi 7 |

Kiểm tra thêm:

- `Scanner` và `System.out` chỉ xuất hiện trong `HitShop.java`.
- Câu SQL chỉ xuất hiện trong các class `...DAOImpl`.
- Không class nào gọi đến `HitShop`.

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
        ├── HitShop.java                  (Cập nhật)
        ├── model/
        │   ├── Product.java
        │   ├── GeneralProduct.java
        │   ├── Book.java
        │   ├── Cake.java
        │   ├── Customer.java
        │   └── Order.java
        ├── dto/
        │   ├── CustomerDTO.java          (Mới)
        │   ├── ProductDTO.java           (Mới)
        │   └── OrderDTO.java             (Mới)
        ├── dao/
        │   ├── DbConnection.java
        │   ├── OrderFileStore.java
        │   ├── CustomerDAO.java          (Mới - Interface)
        │   ├── ProductDAO.java           (Mới - Interface)
        │   ├── OrderDAO.java             (Mới - Interface)
        │   └── impl/
        │       ├── CustomerDAOImpl.java  (Đổi tên từ CustomerDAO)
        │       ├── ProductDAOImpl.java   (Đổi tên từ ProductDAO)
        │       └── OrderDAOImpl.java     (Đổi tên từ OrderDAO, cập nhật)
        ├── service/
        │   ├── ProductService.java       (Cập nhật)
        │   ├── OrderService.java         (Cập nhật)
        │   ├── PaymentService.java       (Cập nhật)
        │   └── impl/
        │       ├── ProductServiceImpl.java   (Cập nhật)
        │       ├── OrderServiceImpl.java     (Cập nhật)
        │       ├── MoMoPaymentService.java   (Cập nhật)
        │       └── BankPaymentService.java   (Cập nhật)
        └── controller/
            ├── ProductController.java    (Mới)
            ├── OrderController.java      (Mới)
            └── PaymentController.java    (Mới)
```

## V. Tổng kết

Sau khi hoàn thành bài tập, học viên cần nắm được:

- **Package:** Tổ chức class theo tầng, tách interface và class triển khai bằng package con `impl`; sử dụng `package`, `import` và `public` khi dùng class ở package khác.
- **Kiến trúc phân tầng:** View → Controller → Service → DAO; tầng trên gọi tầng dưới, tầng dưới không gọi ngược lên.
- **DAO:** Interface khai báo thao tác dữ liệu, class triển khai chứa câu SQL.
- **MVC:** View nhập/hiển thị, Controller điều phối, Model là dữ liệu của ứng dụng.
- **DTO:** Mang dữ liệu người dùng nhập qua các tầng; Service kiểm tra rồi mới chuyển thành model.
- **Refactor:** Thay đổi cấu trúc code nhưng giữ nguyên kết quả của chương trình.

### 💡 Một số câu hỏi để suy ngẫm

1. Vì sao Service không nên in thông báo ra console hoặc gọi ngược lại `HitShop`?
2. Nếu sau này thay giao diện console bằng giao diện cửa sổ, những package nào cần thay đổi và những package nào giữ nguyên?
3. Vì sao Service khai báo `OrderDAO orderDAO` theo kiểu interface thay vì `OrderDAOImpl`?
4. `OrderDTO` và `Order` khác nhau ở điểm nào? Vì sao không tạo `Order` ngay trong `HitShop`?
