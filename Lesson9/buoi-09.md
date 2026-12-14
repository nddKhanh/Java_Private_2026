# Buổi 9: MVC, SOLID Cơ Bản, Singleton Và Factory

---

## Mục tiêu buổi học

Sau buổi học, học viên có thể:

- Gọi tên các thành phần MVC và kiến trúc phân tầng trong project đã tách ở buổi 8.
- Giải thích nhóm nguyên tắc **SOLID**; áp dụng **SRP** và **DIP** vào việc chia class.
- Truyền dependency qua constructor (**Dependency Injection**) và lắp object tại **composition root**.
- Cài đặt mẫu thiết kế **Singleton** cho cấu hình ứng dụng và **Factory** để chọn implementation.
- Refactor Service, DAO để Service chỉ phụ thuộc vào interface.

> **Kết quả cuối buổi:** Service không còn tự tạo DAO; đổi cách lưu trữ (MySQL hoặc bộ nhớ) chỉ bằng cấu hình, không sửa Service và Controller.

> **Môi trường:** JDK 17, Maven, MySQL 8.x; project quản lý môn học của buổi 8. Khoảng 1 giờ cuối buổi dành cho bài kiểm tra CRUD JDBC và OOP.

## I. Nhìn Lại MVC Và Kiến Trúc Phân Tầng

### 1. Các thành phần đã có

Sau buổi 8, project đã được chia theo tầng:

```text
View → Controller → Service → DAO → Database
       ↑ Model và DTO được truyền qua các tầng ↑
```

| Thành phần | Thuộc | Trách nhiệm |
|---|---|---|
| View | MVC | Nhập dữ liệu, hiển thị kết quả |
| Controller | MVC | Nhận yêu cầu, gọi Service, chọn phản hồi |
| Model | MVC | Dữ liệu của ứng dụng (`Student`, `Course`) |
| Service | Tầng nghiệp vụ | Quy tắc nghiệp vụ |
| DAO | Tầng truy cập dữ liệu | Đọc/ghi database |
| DTO | Dữ liệu trao đổi | Mang dữ liệu giữa các tầng |

**MVC** tổ chức phần tương tác với người dùng; Service và DAO nằm phía sau Controller. Hai cách chia này kết hợp với nhau chứ không thay thế nhau.

### 2. Điểm còn phụ thuộc chặt

Ở buổi 8, mỗi class tự tạo dependency của mình bằng `new`:

```java
public class StudentService {
    private final StudentDAO studentDAO = new StudentDAOImpl();
}

public class StudentController {
    private final StudentService studentService = new StudentService();
}
```

Field `studentDAO` có kiểu interface, nhưng dòng `new StudentDAOImpl()` vẫn nằm trong `StudentService`. Muốn Service dùng một cách lưu trữ khác, vẫn phải mở `StudentService` ra sửa.

Buổi này dùng các nguyên tắc thiết kế để gỡ phụ thuộc đó.

### Kiểm tra nhanh

Field `studentDAO` đã khai báo kiểu interface, vì sao `StudentService` vẫn bị gắn với JDBC?

## II. SOLID

### 1. Khái niệm

**SOLID** là năm nguyên tắc thiết kế hướng đối tượng, giúp code dễ đọc, dễ sửa và dễ mở rộng:

| Chữ | Nguyên tắc | Ý chính |
|---|---|---|
| S | Single Responsibility Principle | Mỗi class chỉ có một lý do để thay đổi |
| O | Open/Closed Principle | Mở rộng bằng cách thêm code mới, hạn chế sửa code cũ |
| L | Liskov Substitution Principle | Object lớp con thay được cho lớp cha mà chương trình vẫn đúng |
| I | Interface Segregation Principle | Không ép class phụ thuộc vào method nó không dùng |
| D | Dependency Inversion Principle | Phụ thuộc vào abstraction, không phụ thuộc vào class cụ thể |

Buổi này học **S** và **D**. Ba nguyên tắc còn lại được giới thiệu ở phần Mở rộng.

### 2. Lưu ý

SOLID là **nguyên tắc định hướng**, không phải luật bắt buộc. Áp dụng máy móc (tách quá nhiều class, tạo interface cho mọi thứ) cũng làm code khó đọc.

## III. SRP — Single Responsibility Principle

### 1. Khái niệm

**Một class chỉ nên có một lý do để thay đổi.**

"Lý do thay đổi" là một nhóm yêu cầu có thể thay đổi độc lập: giao diện, quy tắc nghiệp vụ, cách lưu trữ dữ liệu... Những phần thay đổi vì cùng một lý do thì đặt chung; thay đổi vì lý do khác nhau thì tách riêng.

### 2. Cách nhận biết vi phạm

```java
public class StudentManager {
    public void register() {
        // đọc tên, email bằng Scanner
        // kiểm tra email có chứa @
        // INSERT vào bảng students
        // in "Đăng ký thành công"
    }
}
```

| Lý do thay đổi | Phần bị sửa trong `StudentManager` |
|---|---|
| Đổi giao diện console sang cửa sổ | Đọc dữ liệu, in thông báo |
| Đổi quy tắc kiểm tra email | Kiểm tra dữ liệu |
| Đổi cấu trúc bảng | Câu SQL |

Một class có ba lý do thay đổi. Sau khi tách theo SRP:

| Lý do thay đổi | Class |
|---|---|
| Giao diện | View, `StudentController` |
| Quy tắc nghiệp vụ | `StudentService` |
| Cách lưu trữ | `StudentDAOImpl` |

Kiến trúc phân tầng của buổi 8 chính là kết quả của việc áp dụng SRP.

### 3. Tác dụng

- Mỗi thay đổi chỉ ảnh hưởng một class, phạm vi sửa nhỏ và dễ đoán.
- Class ngắn, dễ đọc, dễ đặt tên.

### 4. Lưu ý

- SRP không có nghĩa mỗi class chỉ có một method. `StudentDAOImpl` có nhiều method nhưng chỉ có một lý do thay đổi: cách lưu trữ dữ liệu sinh viên.
- Câu hỏi để kiểm tra: "Class này sẽ phải sửa khi nào?" Nếu câu trả lời có nhiều ý không liên quan, class đang ôm nhiều trách nhiệm.

### Kiểm tra nhanh

Vì sao SRP định nghĩa bằng "lý do thay đổi" thay vì "số lượng method"?

## IV. DIP — Dependency Inversion Principle

### 1. Khái niệm

DIP gồm hai ý:

- Module cấp cao không phụ thuộc module cấp thấp; cả hai cùng phụ thuộc vào **abstraction** (interface hoặc abstract class).
- Abstraction không phụ thuộc chi tiết; chi tiết phụ thuộc abstraction.

Trong project:

- **Module cấp cao**: `StudentService`, chứa nghiệp vụ, là phần quan trọng và ít thay đổi.
- **Module cấp thấp**: `StudentDAOImpl`, chứa chi tiết kỹ thuật (JDBC, SQL), dễ thay đổi.
- **Abstraction**: interface `StudentDAO`.

### 2. "Đảo ngược" ở đâu?

```text
Chưa áp dụng DIP:    StudentService ──→ StudentDAOImpl

Áp dụng DIP:         StudentService ──→ StudentDAO (interface)
                                            ↑ implements
                                      StudentDAOImpl
```

Trước đây mũi tên đi từ nghiệp vụ xuống chi tiết JDBC. Sau khi áp dụng DIP, `StudentDAOImpl` phải "hướng lên" để tuân theo interface mà phía nghiệp vụ cần. Chiều phụ thuộc vào chi tiết bị đảo ngược.

Để đạt DIP hoàn toàn, `StudentService` không được chứa dòng `new StudentDAOImpl()`. Cách loại bỏ dòng này là Dependency Injection (phần V).

### 3. Tác dụng

- Đổi cách lưu trữ (MySQL, file, bộ nhớ) không phải sửa Service.
- Có thể chạy thử nghiệp vụ mà không cần database.

### Kiểm tra nhanh

Nếu `StudentService` chỉ khai báo field kiểu `StudentDAO` nhưng vẫn tự `new StudentDAOImpl()`, đã đạt DIP chưa? Vì sao?

## V. Dependency Injection Và Composition Root

### 1. Khái niệm

**Dependency Injection (DI)** là cách cung cấp dependency **từ bên ngoài** thay vì để class tự tạo. **Constructor injection** truyền dependency qua constructor.

DI là **kỹ thuật**, DIP là **nguyên tắc**. Constructor injection với tham số kiểu interface là cách thông dụng nhất để đạt DIP.

### 2. Cách dùng

Service nhận DAO qua constructor:

```java
public class StudentService {
    private final StudentDAO studentDAO;

    public StudentService(StudentDAO studentDAO) {
        this.studentDAO = studentDAO;
    }

    // các method nghiệp vụ giữ nguyên
}
```

Controller nhận Service qua constructor:

```java
public class StudentController {
    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }
}
```

Các class không tự tạo dependency, nên cần một nơi tạo và nối chúng lại. Nơi đó gọi là **composition root**, thường là `main`:

```java
public class Main {
    public static void main(String[] args) {
        StudentDAO studentDAO = new StudentDAOImpl();
        StudentService studentService = new StudentService(studentDAO);
        StudentController studentController = new StudentController(studentService);

        System.out.println(studentController.findStudent("SV01"));
    }
}
```

Object được tạo từ tầng dưới lên: DAO → Service → Controller, vì tầng trên cần tầng dưới khi khởi tạo.

Muốn chạy thử không cần MySQL, chỉ cần một implementation khác của `StudentDAO` (lưu trong `ArrayList`) và đổi đúng một dòng trong `main`:

```java
StudentDAO studentDAO = new StudentMemoryDAO();
```

`StudentService` và `StudentController` không phải sửa.

### 3. Tác dụng

- Class không gắn chặt với implementation cụ thể.
- Nhìn constructor là biết class cần những gì để hoạt động.
- Chỉ composition root biết class cụ thể; các class còn lại chỉ biết interface.

### 4. Lưu ý

- Kiểu tham số constructor nên là interface; nhận `StudentDAOImpl` thì vẫn chưa đạt DIP.
- Field dependency khai báo `final` để chỉ gán một lần trong constructor.
- `main` chỉ tạo và lắp object, không chứa nghiệp vụ.
- Spring Framework tự động hóa đúng cơ chế này; khi học Spring, cách làm thủ công ở đây giúp hiểu Spring đang làm gì.

### Kiểm tra nhanh

Vì sao object phải được tạo theo thứ tự DAO → Service → Controller? Sau khi áp dụng DI, từ khóa `new StudentDAOImpl()` còn xuất hiện ở bao nhiêu chỗ?

## VI. Singleton

### 1. Khái niệm

**Mẫu thiết kế (design pattern)** là cách giải quyết đã được đặt tên cho một vấn đề thiết kế thường gặp.

**Singleton** là mẫu thiết kế bảo đảm một class **chỉ có duy nhất một object** trong chương trình và cung cấp một điểm truy cập chung tới object đó.

Ví dụ: cấu hình ứng dụng trong `application.properties` chỉ cần đọc một lần. Nếu mỗi lần mở kết nối lại đọc file, chương trình làm lặp một việc không cần thiết.

### 2. Cách dùng

```java
public class AppConfig {
    private static AppConfig instance;

    private final Properties properties = new Properties();

    private AppConfig() {
        // đọc application.properties vào properties
    }

    public static AppConfig getInstance() {
        if (instance == null) {
            instance = new AppConfig();
        }
        return instance;
    }

    public String getDbUrl() {
        return properties.getProperty("db.url");
    }
}
```

Ba thành phần bắt buộc:

| Thành phần | Tác dụng |
|---|---|
| Constructor `private` | Bên ngoài không thể `new AppConfig()` |
| Field `static` giữ object duy nhất | Object thuộc về class, tồn tại suốt chương trình |
| Method `static getInstance()` | Lần đầu tạo object, các lần sau trả lại đúng object đó |

Sử dụng:

```java
String url = AppConfig.getInstance().getDbUrl();
```

### 3. Tác dụng

- Tránh tạo nhiều object cho thứ chỉ cần một, như cấu hình.
- Mọi nơi dùng chung một dữ liệu nhất quán.

### 4. Lưu ý

- Singleton là một dạng biến toàn cục: lạm dụng làm các class phụ thuộc ngầm vào nhau, khó thay thế khi cần.
- Chỉ dùng cho đối tượng thật sự chỉ cần một và ít thay đổi, như cấu hình.
- **Không** dùng Singleton cho `Connection`: một kết nối dùng chung cho mọi thao tác dễ bị đóng giữa chừng hoặc bị dùng đồng thời. Mỗi thao tác vẫn mở và đóng kết nối như buổi 7.
- Cách viết `getInstance()` ở trên chưa an toàn khi nhiều thread cùng gọi lần đầu; đủ dùng cho chương trình một thread.

### Kiểm tra nhanh

Vì sao constructor của Singleton phải là `private`? Nếu để `public` thì điều gì không còn được bảo đảm?

## VII. Factory

### 1. Khái niệm

**Factory** là mẫu thiết kế gom việc **quyết định và tạo object** vào một chỗ. Nơi sử dụng chỉ yêu cầu "cho tôi một `StudentDAO`", không cần biết class cụ thể nào được tạo.

Buổi này dùng dạng đơn giản nhất: một class có method `static` trả về object theo điều kiện.

### 2. Cách dùng

Thêm cấu hình chọn loại DAO vào `application.properties`:

```properties
dao.type=jdbc
```

Factory đọc cấu hình qua `AppConfig` và tạo implementation tương ứng:

```java
public class StudentDAOFactory {
    public static StudentDAO create() {
        String type = AppConfig.getInstance().getDaoType();

        if (type.equals("memory")) {
            return new StudentMemoryDAO();
        }
        return new StudentDAOImpl();
    }
}
```

Composition root dùng Factory:

```java
StudentDAO studentDAO = StudentDAOFactory.create();
StudentService studentService = new StudentService(studentDAO);
```

Đổi `dao.type=memory` trong file cấu hình là chương trình chuyển sang lưu trong bộ nhớ, không sửa và không biên dịch lại file `.java` nào.

### 3. Tác dụng

- Logic chọn class cụ thể nằm ở một chỗ.
- Thêm implementation mới (ví dụ lưu file) chỉ sửa Factory, không sửa nơi sử dụng.

### 4. Lưu ý

- Kiểu trả về của Factory là interface.
- Không cần Factory khi chỉ có một implementation và không có điều kiện lựa chọn; khi đó `new` trong composition root là đủ.

### Kiểm tra nhanh

Factory và composition root cùng tạo object. Mỗi bên chịu trách nhiệm phần nào?

## VIII. Refactor Service Và DAO Theo SOLID

### 1. Quy trình

Refactor phải giữ nguyên hành vi: trước khi sửa, chạy chương trình và ghi lại output; sau mỗi bước, chạy lại và so sánh.

| Bước | Thay đổi | Nguyên tắc |
|---|---|---|
| 1 | Service nhận DAO qua constructor, bỏ `new ...DAOImpl()` trong Service | DIP, DI |
| 2 | Controller nhận Service qua constructor | DI |
| 3 | `main` tạo và lắp các object | Composition root |
| 4 | Tạo `AppConfig` Singleton; `DbConnection` lấy thông tin kết nối từ `AppConfig` | Singleton |
| 5 | Tạo implementation DAO lưu trong bộ nhớ và Factory chọn DAO theo cấu hình | Factory, DIP |

### 2. Kiểm tra sau refactor

- Không Service nào chứa `new ...DAOImpl()`.
- Không Controller nào chứa `new ...Service()`.
- Chỉ composition root và Factory biết tên class implementation.
- Đổi `dao.type` giữa `jdbc` và `memory`, chức năng nghiệp vụ cho cùng kết quả.

### Kiểm tra nhanh

Vì sao chạy chương trình bằng DAO lưu trong bộ nhớ cho cùng kết quả với MySQL lại là bằng chứng Service đã độc lập với JDBC?

## Mở Rộng

### 1. Ba nguyên tắc SOLID còn lại

**OCP — Open/Closed Principle:** class nên **mở để mở rộng, đóng để sửa đổi**. Thêm hành vi mới bằng cách thêm class mới thay vì sửa class đang chạy ổn định. Ví dụ đã gặp: thêm một hình thức thanh toán mới chỉ cần viết class mới `implements PaymentService`, không sửa code thanh toán cũ. Factory là nơi duy nhất cần bổ sung.

**LSP — Liskov Substitution Principle:** object lớp con phải **thay được** cho object lớp cha mà chương trình vẫn đúng. Ví dụ: mọi class `implements StudentDAO` phải trả `null` khi không tìm thấy như interface quy định; một implementation ném exception trong trường hợp đó sẽ làm Service chạy sai dù vẫn biên dịch được.

**ISP — Interface Segregation Principle:** nên có **nhiều interface nhỏ, đúng mục đích** thay vì một interface lớn. Ví dụ: một interface gồm cả `insert`, `findById`, `exportToExcel`, `sendEmail` buộc mọi class triển khai phải viết cả những method không liên quan đến lưu trữ.

### 2. Khái niệm nâng cao để tự tìm hiểu

- Inversion of Control (IoC) và DI container trong Spring.
- Các mẫu thiết kế thường gặp: Builder, Strategy, Observer, Adapter, Template Method.
- Singleton an toàn đa luồng: double-checked locking, `enum` Singleton.
- Abstract Factory, Factory Method.
- Unit test với JUnit và mock object (Mockito).
- Clean Architecture, Hexagonal Architecture.

## IX. Thực Hành Có Hướng Dẫn

1. Chạy chương trình quản lý sinh viên của buổi 8, ghi lại output với mã có, mã không có, mã rỗng.
2. Sửa `StudentService` nhận `StudentDAO` qua constructor; sửa `StudentController` nhận `StudentService`; lắp object tại `main`. Chạy lại, so sánh output.
3. Viết `StudentMemoryDAO` lưu trong `ArrayList`; đổi một dòng trong `main` để dùng nó. Xác nhận Service không phải sửa.
4. Viết `AppConfig` Singleton; sửa `DbConnection` lấy thông tin kết nối từ `AppConfig`.
5. Thêm `dao.type` vào cấu hình, viết `StudentDAOFactory`; chạy với `jdbc` và `memory`.
6. Tìm trong project từ khóa `DAOImpl()`, xác nhận chỉ còn xuất hiện trong Factory.

Sau mỗi bước, trả lời: **class nào biết dữ liệu được lưu ở đâu?**

## Tổng kết buổi 9

MVC và kiến trúc phân tầng chia chương trình theo trách nhiệm; SRP là nguyên tắc đứng sau cách chia đó. DIP yêu cầu nghiệp vụ phụ thuộc vào interface, và Dependency Injection là kỹ thuật thực hiện: class nhận dependency qua constructor, composition root lắp các object. Singleton bảo đảm một object duy nhất cho cấu hình dùng chung; Factory gom việc chọn implementation vào một chỗ.

Điều cốt lõi là **phần nghiệp vụ không biết và không cần biết chi tiết kỹ thuật bên dưới; mọi quyết định "dùng class cụ thể nào" được đưa ra ở một nơi duy nhất**.

### Câu hỏi chốt buổi

1. **MVC và kiến trúc phân tầng khác nhau ở đâu, kết hợp với nhau thế nào?**
2. **"Lý do thay đổi" trong SRP nghĩa là gì?** Vì sao một class có nhiều method vẫn có thể tuân theo SRP?
3. **DIP "đảo ngược" điều gì?** Vẽ lại mũi tên phụ thuộc trước và sau khi áp dụng.
4. **DI và DIP khác nhau thế nào?** Có thể dùng DI mà vẫn vi phạm DIP không?
5. **Ba thành phần nào tạo nên Singleton,** và mỗi thành phần bảo đảm điều gì?
6. **Vì sao không nên dùng Singleton cho `Connection`** dù cấu hình kết nối lại dùng Singleton?
7. **Factory giúp ích gì khi thêm một implementation mới?** Khi nào không cần Factory?

## Bài tập nhỏ trên lớp — Refactor quản lý môn học

Sử dụng project quản lý môn học (`course-demo`) của bài tập nhỏ buổi 8. Refactor theo các yêu cầu:

- `CourseService`: nhận `CourseDAO` qua constructor, không tự tạo `CourseDAOImpl`.
- `CourseController`: nhận `CourseService` qua constructor.
- `CourseMemoryDAO implements CourseDAO`: lưu trong `ArrayList`, khởi tạo sẵn IT01, IT02 như dữ liệu mẫu trong database.
- `AppConfig`: Singleton đọc `application.properties` một lần; có các getter `getDbUrl()`, `getDbUsername()`, `getDbPassword()`, `getDaoType()` (mặc định `jdbc`).
- `DbConnection`: lấy thông tin kết nối từ `AppConfig`.
- `CourseDAOFactory`: method `static CourseDAO create()` trả `CourseMemoryDAO` khi `dao.type=memory`, ngược lại trả `CourseDAOImpl`.
- `Main`: lắp các object qua Factory, giữ nguyên các lệnh chạy thử của buổi 8.

**Kết quả mong đợi:** với `dao.type=jdbc` và `dao.type=memory`, output giống hệt output của buổi 8; `CourseService`, `CourseController` không chứa từ khóa `new` cho dependency.

Thời gian làm khoảng 25 phút.

### Code thực hành hoàn chỉnh

Giữ nguyên `Course`, `CourseDTO`, `CourseDAO`, `CourseDAOImpl` của buổi 8.

```text
course-demo/
└── src/main/
    ├── java/
    │   ├── AppConfig.java           (Mới)
    │   ├── DbConnection.java        (Cập nhật)
    │   ├── Course.java
    │   ├── CourseDTO.java
    │   ├── CourseDAO.java
    │   ├── CourseDAOImpl.java
    │   ├── CourseMemoryDAO.java     (Mới)
    │   ├── CourseDAOFactory.java    (Mới)
    │   ├── CourseService.java       (Cập nhật)
    │   ├── CourseController.java    (Cập nhật)
    │   └── Main.java                (Cập nhật)
    └── resources/
        └── application.properties   (Cập nhật)
```

#### 1. File `application.properties` — Thêm cấu hình loại DAO

```properties
db.url=jdbc:mysql://localhost:3306/shop_db
db.username=java_student
db.password=JavaDemo_2026!Local
# jdbc: lưu trong MySQL; memory: lưu trong bộ nhớ
dao.type=jdbc
```

#### 2. File `AppConfig.java` — Singleton cấu hình

```java
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

// Singleton: cấu hình ứng dụng chỉ đọc từ file một lần và dùng chung.
public class AppConfig {
    private static AppConfig instance;

    private final Properties properties = new Properties();

    // Constructor private: bên ngoài không thể tạo AppConfig bằng new.
    private AppConfig() {
        try (InputStream input = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (input == null) {
                throw new IllegalStateException("Không tìm thấy application.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file cấu hình", e);
        }
    }

    // Lần gọi đầu tiên tạo object, các lần sau trả lại đúng object đó.
    public static AppConfig getInstance() {
        if (instance == null) {
            instance = new AppConfig();
        }
        return instance;
    }

    public String getDbUrl() {
        return properties.getProperty("db.url");
    }

    public String getDbUsername() {
        return properties.getProperty("db.username");
    }

    public String getDbPassword() {
        return properties.getProperty("db.password");
    }

    // Loại DAO cần dùng: "jdbc" hoặc "memory"; mặc định là "jdbc".
    public String getDaoType() {
        return properties.getProperty("dao.type", "jdbc");
    }
}
```

#### 3. File `DbConnection.java` — Lấy cấu hình từ AppConfig

```java
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DbConnection {
    public static Connection open() throws SQLException {
        // Lấy thông tin kết nối từ cấu hình dùng chung, không đọc file lại.
        AppConfig config = AppConfig.getInstance();
        return DriverManager.getConnection(
                config.getDbUrl(),
                config.getDbUsername(),
                config.getDbPassword());
    }
}
```

#### 4. File `CourseMemoryDAO.java` — DAO lưu trong bộ nhớ

```java
import java.util.ArrayList;
import java.util.List;

// Cài đặt CourseDAO bằng danh sách trong bộ nhớ, dùng để chạy thử không cần MySQL.
public class CourseMemoryDAO implements CourseDAO {
    private final List<Course> courses = new ArrayList<>();

    public CourseMemoryDAO() {
        courses.add(new Course("IT01", "Lập trình Java", 3));
        courses.add(new Course("IT02", "Cơ sở dữ liệu", 3));
    }

    @Override
    public Course findById(String id) {
        for (Course course : courses) {
            if (course.getId().equals(id)) {
                return course;
            }
        }
        return null;
    }

    @Override
    public List<Course> findAll() {
        return new ArrayList<>(courses);
    }

    @Override
    public void insert(Course course) {
        courses.add(course);
    }
}
```

`CourseDAO` khai báo `throws SQLException`, nhưng implementation không truy cập database được phép bỏ `throws`.

#### 5. File `CourseDAOFactory.java` — Chọn implementation theo cấu hình

```java
// Factory: nơi duy nhất quyết định tạo implementation nào của CourseDAO.
public class CourseDAOFactory {
    public static CourseDAO create() {
        String type = AppConfig.getInstance().getDaoType();

        if (type.equals("memory")) {
            return new CourseMemoryDAO();
        }
        return new CourseDAOImpl();
    }
}
```

#### 6. File `CourseService.java` — Nhận DAO qua constructor

Thay dòng khai báo field của buổi 8:

```java
private final CourseDAO courseDAO = new CourseDAOImpl();
```

bằng:

```java
private final CourseDAO courseDAO;

// Nhận DAO từ bên ngoài, chỉ biết interface CourseDAO.
public CourseService(CourseDAO courseDAO) {
    this.courseDAO = courseDAO;
}
```

Các method `findById`, `findAll`, `addCourse` giữ nguyên.

#### 7. File `CourseController.java` — Nhận Service qua constructor

Thay dòng khai báo field của buổi 8:

```java
private final CourseService courseService = new CourseService();
```

bằng:

```java
private final CourseService courseService;

public CourseController(CourseService courseService) {
    this.courseService = courseService;
}
```

Các method `findCourse`, `listCourses`, `addCourse` giữ nguyên.

#### 8. File `Main.java` — Composition root

```java
public class Main {
    public static void main(String[] args) {
        // Composition root: tạo và lắp các object từ dưới lên.
        CourseDAO courseDAO = CourseDAOFactory.create();
        CourseService courseService = new CourseService(courseDAO);
        CourseController courseController = new CourseController(courseService);

        // Chưa có View: main tạm gửi yêu cầu và in phản hồi ra console.
        System.out.println(courseController.addCourse(new CourseDTO("IT03", "Cấu trúc dữ liệu", 4)));
        System.out.println(courseController.addCourse(new CourseDTO("IT04", "Môn lỗi", 0)));
        System.out.println(courseController.addCourse(new CourseDTO("IT01", "Trùng mã", 3)));
        System.out.println(courseController.findCourse("IT01"));
        System.out.println(courseController.findCourse("IT99"));
        System.out.println(courseController.findCourse(" "));
        System.out.println("--- Danh sách môn học ---");
        System.out.println(courseController.listCourses());
    }
}
```

#### 9. Chạy chương trình và kiểm tra kết quả

Với `dao.type=memory` (hoặc `dao.type=jdbc` và dữ liệu mẫu ban đầu trong MySQL):

```bash
mvn compile exec:java
```

```text
Thêm môn học IT03 thành công.
Số tín chỉ phải từ 1 đến 5.
Mã môn học đã tồn tại.
IT01 - Lập trình Java - 3 tín chỉ
Không tìm thấy môn học IT99.
Mã môn học không được trống.
--- Danh sách môn học ---
IT01 - Lập trình Java - 3 tín chỉ
IT02 - Cơ sở dữ liệu - 3 tín chỉ
IT03 - Cấu trúc dữ liệu - 4 tín chỉ
```

Output giống hệt buổi 8: refactor không làm thay đổi hành vi. Với `dao.type=memory`, dữ liệu mất khi chương trình kết thúc nên mỗi lần chạy đều cho cùng kết quả; với `dao.type=jdbc`, xóa IT03 trước khi chạy lại như buổi 8.
