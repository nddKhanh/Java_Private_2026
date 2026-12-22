# 🚀 BTVN BUỔI 10: GIT FLOW, PULL REQUEST VÀ GIAO DIỆN SWING — HITSHOP

## I. Tổng kết buổi trước

Ở buổi 9, chúng ta đã gỡ sự phụ thuộc giữa các tầng của **HitShop**: Service và Controller nhận dependency qua constructor, `HitShop.main()` là composition root, `AppConfig` là Singleton và `PaymentServiceFactory` chọn hình thức thanh toán.

Tuy nhiên, vẫn còn hai hạn chế:

- Mọi thay đổi được commit thẳng lên `main`; chưa có bước kiểm tra trước khi đưa code vào phiên bản chính.
- Người dùng chỉ thao tác được qua console, khó quan sát danh sách sản phẩm.

## II. Giới thiệu bài tập

| Kiến thức | Áp dụng vào HitShop |
|---|---|
| **Git Flow** | Làm việc trên `feature/*`, tích hợp vào `develop` |
| **Pull request, code review** | Mỗi chức năng là một PR, có người khác review trước khi merge |
| **Conflict** | Xử lý một conflict trong `README.md` |
| **Swing** | Thêm cửa sổ quản lý sản phẩm: một form và một bảng |

Cửa sổ Swing là **View thứ hai**, dùng chung Controller với giao diện console:

```text
HitShop (console) ──┐
                    ├──→ ProductController → ProductService → ProductDAO
ProductFrame ───────┘
```

**Giữ nguyên menu 0–8, database và kết quả của các chức năng buổi 9**; chỉ bổ sung chức năng số 9.

**Hình thức làm bài:** mỗi người làm trên repository của mình, ghép cặp với một bạn để review chéo. Thêm bạn đó tại **Settings → Collaborators** của repository.

## III. Yêu cầu bài tập

### 1. Chuẩn bị repository

- Tạo branch `develop` từ `main` và push lên GitHub.
- Tạo branch `feature/project-config` từ `develop`, bổ sung:
  - `.gitignore` gồm: `target/`, `.idea/`, `*.iml`, `src/main/resources/application.properties`.
  - `src/main/resources/application.properties.example`: đủ các khóa cấu hình như file thật, giá trị là dữ liệu mẫu.
- Nếu `application.properties` đã từng được commit, cho Git ngừng theo dõi bằng `git rm --cached`. Nếu mật khẩu trong file là mật khẩu bạn còn dùng, hãy đổi mật khẩu đó.
- Tạo **PR số 1** vào `develop`, nhờ bạn cùng cặp review rồi merge.

**Yêu cầu:** Sau khi merge, `develop` trên GitHub không còn `application.properties` và `target/`; chương trình trên máy vẫn chạy được.

### 2. Bổ sung `ProductController`

Tạo branch `feature/product-window` từ `develop` mới nhất. Các mục 2, 3, 4 thực hiện trên branch này.

| Method | Mô tả |
|---|---|
| `public List<Product> getProducts()` | Trả về danh sách sản phẩm lấy từ `ProductService` |

- Khi có `SQLException`, throw `IllegalStateException` với thông báo `Lỗi cơ sở dữ liệu: ` kèm `e.getMessage()`.
- Method `checkExpensive` giữ nguyên.

### 3. Tạo `ProductFrame`

Tạo package `view` và class `ProductFrame.java`, kế thừa `JFrame`.

**Thuộc tính:**

- `ProductController productController`.
- `DefaultTableModel tableModel`.
- Bốn ô nhập `JTextField`: `idField`, `nameField`, `priceField`, `stockField`.
- `JButton addButton`.

**Constructor:**

```java
public ProductFrame(ProductController productController)
```

**Giao diện:**

| Thành phần | Yêu cầu |
|---|---|
| Cửa sổ | Tiêu đề `Quản lý sản phẩm`, kích thước 700×450, nằm giữa màn hình |
| Khi đóng | `DISPOSE_ON_CLOSE`: chỉ đóng cửa sổ, menu console vẫn hoạt động |
| Form (phía trên) | Nhãn và ô nhập cho mã, tên, đơn giá, tồn kho; nút `Thêm` đang bị khóa |
| Bảng (ở giữa) | Bốn cột `Mã`, `Tên sản phẩm`, `Đơn giá`, `Tồn kho`; nằm trong `JScrollPane`; không sửa được trên ô |

**Method:**

- `private void loadProducts()`: lấy danh sách từ `productController.getProducts()` và nạp vào bảng. Khi bắt được `IllegalStateException`, hiển thị thông báo bằng `JOptionPane`.

**Yêu cầu:** `ProductFrame` không `import` các package `dao`, `service`, `java.sql`; không tự tạo dữ liệu mẫu.

### 4. Cập nhật `HitShop`

- Thêm dòng menu `9. Mở cửa sổ quản lý sản phẩm` trước dòng `0. Thoát`.
- Khi chọn 9: tạo `ProductFrame` với `productController` có sẵn và hiển thị bằng `SwingUtilities.invokeLater`.
- Không tạo thêm DAO, Service hoặc Controller mới cho cửa sổ.

Commit thành **ít nhất ba commit** theo quy ước, ví dụ một commit cho Controller, một commit cho cửa sổ, một commit cho menu. **Chưa merge** branch này; thực hiện tiếp mục 5.

### 5. Tạo và xử lý conflict

1. Trên `feature/product-window`, sửa dòng tiêu đề của `README.md` thành `# HitShop - Giao diện Swing` rồi commit.
2. Chuyển về `develop`, tạo branch `feature/readme-title`. Sửa **cùng dòng đó** thành `# HitShop - Quản lý đơn hàng` rồi commit, push, tạo **PR số 2** vào `develop` và merge.
3. Push `feature/product-window`, tạo **PR số 3** vào `develop`. GitHub báo có conflict.
4. Trên máy, merge `origin/develop` vào `feature/product-window` và xử lý conflict. Nội dung cuối cùng:

```text
# HitShop - Quản lý đơn hàng với giao diện Swing
```

5. Chạy lại chương trình, commit và push. PR số 3 hết báo conflict.

### 6. Review và merge

**Mô tả PR số 3** gồm: nội dung thay đổi, cách chạy, ảnh chụp cửa sổ, các trường hợp đã kiểm tra, phần chưa làm.

**Người review:**

- Lấy branch về máy và chạy thử.
- Viết ít nhất **hai nhận xét** gắn vào dòng code cụ thể, nêu rõ vấn đề hoặc câu hỏi.
- Chọn **Approve** khi đã đạt yêu cầu.

**Người viết:** trả lời từng nhận xét, push commit chỉnh sửa nếu cần, chỉ merge sau khi được Approve.

Cuối cùng, tạo **PR số 4** từ `develop` vào `main` và merge.

## IV. Kết quả mong đợi

Phần nội dung của cửa sổ với dữ liệu ban đầu (P01, P02 như buổi 7):

![Nội dung cửa sổ quản lý sản phẩm](assets/buoi-10-product-frame.png)

### Một số trường hợp cần kiểm tra

| Trường hợp | Kết quả mong đợi |
|---|---|
| Chọn 9 | Cửa sổ hiện giữa màn hình, bảng có P01, P02 |
| Quan sát form | Bốn ô nhập trống, nút `Thêm` bị khóa |
| Nhấp đúp vào một ô trong bảng | Không sửa được |
| Đóng cửa sổ rồi chọn 2 trên console | Menu vẫn hoạt động, hiển thị danh sách đơn hàng |
| Thêm đơn hàng với sản phẩm mới qua console, chọn 9 | Bảng có sản phẩm mới |
| Dừng MySQL rồi chọn 9 | Hiện hộp thoại `Lỗi cơ sở dữ liệu: ...`, chương trình không dừng |
| Chạy lại các chức năng 1–8 | Kết quả như buổi 9 |

> Khi chọn `0. Thoát` mà cửa sổ còn mở, chương trình chỉ kết thúc sau khi đóng cửa sổ.

Kiểm tra thêm:

- Repository có `main`, `develop` và 4 PR đã merge; PR số 3 có nhận xét và Approve của bạn cùng cặp.
- `README.md` không còn ký hiệu `<<<<<<<`, `=======`, `>>>>>>>`.
- Commit message theo quy ước `feat:`, `fix:`, `docs:`, `chore:`...

### Cấu trúc thư mục sau buổi 10

```text
HitShop/
├── .gitignore                                (Mới)
├── pom.xml
├── README.md                                 (Cập nhật)
└── src/main/
    ├── resources/
    │   ├── application.properties            (Không đưa lên GitHub)
    │   └── application.properties.example    (Mới)
    └── java/
        ├── HitShop.java                      (Cập nhật)
        ├── config/
        ├── model/
        ├── dto/
        ├── dao/
        │   └── impl/
        ├── service/
        │   └── impl/
        ├── controller/
        │   ├── ProductController.java        (Cập nhật)
        │   ├── OrderController.java
        │   └── PaymentController.java
        └── view/
            └── ProductFrame.java             (Mới)
```

### Nộp bài

- Đường dẫn repository.
- Đường dẫn PR số 3.
- Đường dẫn PR bạn đã review cho bạn cùng cặp.

## V. Tổng kết

Sau khi hoàn thành bài tập, học viên cần nắm được:

- **Git Flow:** Code đi từ `feature/*` qua `develop` rồi đến `main`.
- **Pull request:** Đặt bước review vào trước khi merge; commit mới tự động cập nhật vào PR đang mở.
- **Conflict:** Đọc hiểu cả hai phiên bản, viết nội dung cuối, chạy lại chương trình rồi mới commit.
- **`.gitignore`:** Không đưa mật khẩu và file biên dịch lên GitHub.
- **Swing:** Cửa sổ là View, nhận Controller qua constructor, hiển thị dữ liệu qua `DefaultTableModel`.

### 💡 Một số câu hỏi để suy ngẫm

1. Khi thêm cửa sổ Swing, những class nào ở tầng Service và DAO phải sửa? Vì sao?
2. Nếu `ProductFrame` dùng `EXIT_ON_CLOSE`, điều gì xảy ra với menu console khi đóng cửa sổ?
3. Vì sao nên xử lý conflict trên feature branch thay vì trên `develop`?
4. Cửa sổ đang mở, sản phẩm mới được thêm qua console nhưng bảng chưa thay đổi. Vì sao? Cần gọi method nào để cập nhật?

## VI. Mở rộng — Thêm sản phẩm từ cửa sổ

Thực hiện trên branch `feature/add-product` và tạo một PR riêng vào `develop`.

**1. Bổ sung Service và Controller**

| Class | Method | Yêu cầu |
|---|---|---|
| `ProductService` | `void addProduct(ProductDTO productDTO) throws SQLException` | Khai báo trong interface |
| `ProductServiceImpl` | `addProduct` | Nếu mã đã có, throw `IllegalArgumentException` với thông báo `Mã sản phẩm đã tồn tại!`; ngược lại tạo `GeneralProduct` từ DTO và lưu qua `ProductDAO` |
| `ProductController` | `public String addProduct(ProductDTO productDTO)` | Trả về `Thêm sản phẩm thành công!` hoặc thông báo lỗi |

**2. Xử lý nút `Thêm`**

- Bỏ khóa nút, đăng ký sự kiện bằng `addActionListener`.
- Đọc bốn ô nhập, tạo `ProductDTO` với `type` là `GENERAL`, `author` và `brand` để `null`.
- Đơn giá hoặc tồn kho không phải số: hiển thị `Đơn giá và tồn kho phải là số.`, không gọi Controller.
- Hiển thị kết quả bằng `JOptionPane`. Khi thêm thành công, nạp lại bảng.

| Trường hợp | Kết quả mong đợi |
|---|---|
| P03, Sổ tay, 30000, 15 | Thêm thành công, bảng có thêm P03 |
| Nhập lại mã P01 | `Mã sản phẩm đã tồn tại!` |
| Đơn giá `abc` | `Đơn giá và tồn kho phải là số.` |
| Đơn giá `-5` | Thông báo lỗi giá của model; bảng không đổi |
