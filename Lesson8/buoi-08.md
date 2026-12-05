# Buổi 8: Tách Tầng, DAO, Service, MVC Và Refactor

---

## Mục tiêu buổi học

Sau buổi học, học viên có thể:

- Giải thích kiến trúc phân tầng và hướng gọi giữa các tầng.
- Xây dựng **DAO** gồm interface và implementation JDBC.
- Xây dựng **Service** chứa quy tắc nghiệp vụ.
- Giải thích vai trò của Model, View, Controller trong **MVC**; viết Controller điều phối yêu cầu.
- Sử dụng **DTO** để mang dữ liệu giữa các tầng và **enum** cho tập giá trị cố định.
- Hiểu khái niệm **Dependency Injection** ở mức giới thiệu.
- Refactor code theo từng bước mà vẫn giữ nguyên hành vi; áp dụng một số quy tắc clean code.

> **Kết quả cuối buổi:** học viên tổ chức được một chức năng theo luồng Controller → Service → DAO, mỗi class đảm nhận đúng một loại công việc.

> **Môi trường:** JDK 17, Maven, MySQL 8.x; dùng lại `DbConnection` và `application.properties` của buổi 7. Đã học interface, exception và JDBC ở các buổi trước.

## I. Kiến Trúc Phân Tầng (Layered Architecture)

### 1. Khái niệm

**Kiến trúc phân tầng** là cách tổ chức chương trình thành nhiều tầng (layer), mỗi tầng đảm nhận một loại công việc và chỉ giao tiếp với tầng liền kề qua method.

Một chương trình Java quản lý dữ liệu thường có các tầng sau:

```text
View          Nhập dữ liệu, hiển thị kết quả
  ↓
Controller    Nhận yêu cầu, gọi Service, chọn phản hồi
  ↓
Service       Kiểm tra và xử lý quy tắc nghiệp vụ
  ↓
DAO           Đọc/ghi dữ liệu (SQL qua JDBC)
  ↓
Database
```

**Model** (ví dụ `Student`) là các object mang dữ liệu, được truyền qua lại giữa các tầng.

### 2. Quy tắc hướng gọi

- Tầng trên gọi tầng dưới; tầng dưới **không gọi ngược** tầng trên.
- Tầng dưới trả kết quả hoặc ném exception, không tự hiển thị thông báo.
- Mỗi tầng chỉ gọi tầng liền kề: Controller không gọi thẳng DAO.

### 3. Quy ước đặt tên

Tên class gồm **tên model + trách nhiệm**:

| Trách nhiệm | Ví dụ |
|---|---|
| Model | `Student` |
| Truy cập dữ liệu | `StudentDAO` (interface), `StudentDAOImpl` (implementation JDBC) |
| Nghiệp vụ | `StudentService` |
| Điều phối | `StudentController` |
| Mang dữ liệu giữa các tầng | `StudentDTO` |

Đọc tên class là biết nó thuộc tầng nào và làm việc với dữ liệu gì.

### 4. Tác dụng

- Mỗi loại thay đổi chỉ ảnh hưởng một tầng: đổi SQL sửa DAO, đổi quy tắc sửa Service, đổi giao diện sửa View.
- Dễ đọc: biết cần tìm code ở đâu theo loại công việc.
- Dễ tái sử dụng: cùng một Service dùng được cho giao diện console lẫn giao diện cửa sổ.

### Kiểm tra nhanh

Vì sao tầng dưới không được gọi ngược tầng trên? Nếu DAO tự in thông báo ra console thì DAO đang làm việc của tầng nào?

## II. DAO (Data Access Object)

### 1. Khái niệm

**DAO** là thành phần chịu trách nhiệm giao tiếp với nguồn dữ liệu. Mọi câu SQL và việc chuyển `ResultSet` thành object đều nằm trong DAO.

DAO gồm hai phần:

- **Interface** `StudentDAO`: khai báo các thao tác dữ liệu cần có.
- **Implementation** `StudentDAOImpl`: cài đặt các thao tác đó bằng JDBC.

### 2. Cách dùng

Model:

```java
public class Student {
    private final String id;
    private final String name;
    private final String email;

    public Student(String id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }
}
```

Interface:

```java
import java.sql.SQLException;
import java.util.List;

public interface StudentDAO {
    Student findById(String id) throws SQLException;

    List<Student> findAll() throws SQLException;

    void insert(Student student) throws SQLException;
}
```

Implementation:

```java
public class StudentDAOImpl implements StudentDAO {
    @Override
    public Student findById(String id) throws SQLException {
        String sql = "SELECT id, name, email FROM students WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return toStudent(result);
                }
                return null;
            }
        }
    }

    // findAll() và insert() viết theo cách đã học ở buổi 7.

    private Student toStudent(ResultSet result) throws SQLException {
        return new Student(
                result.getString("id"),
                result.getString("name"),
                result.getString("email"));
    }
}
```

`findById` trả `null` khi không có dòng phù hợp. Method `toStudent` gom việc chuyển một dòng thành object để `findById` và `findAll` dùng chung.

### 3. Tác dụng

- SQL tập trung ở một chỗ; đổi cấu trúc bảng chỉ sửa DAO.
- Tầng trên làm việc với object `Student`, không cần biết SQL hay `ResultSet`.
- Có interface nên tầng trên chỉ cần biết DAO **làm được gì**, không cần biết **làm bằng cách nào**.

### 4. Lưu ý

- DAO không chứa quy tắc nghiệp vụ như "email phải hợp lệ"; DAO chỉ đọc/ghi.
- DAO không đọc bàn phím, không in thông báo.
- Không tìm thấy dữ liệu (`null`) khác với lỗi truy cập dữ liệu (`SQLException`).

### Kiểm tra nhanh

Interface `StudentDAO` và class `StudentDAOImpl` mỗi bên trả lời câu hỏi gì? Vì sao không tìm thấy dữ liệu không được báo bằng exception giống lỗi kết nối?

## III. Service

### 1. Khái niệm

**Service** là tầng chứa **quy tắc nghiệp vụ** (business logic): các điều kiện dữ liệu phải thỏa mãn và các bước xử lý của một chức năng. Service gọi DAO để đọc/ghi dữ liệu.

### 2. Cách dùng

```java
import java.sql.SQLException;

public class StudentService {
    private final StudentDAO studentDAO = new StudentDAOImpl();

    public Student findById(String id) throws SQLException {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Mã sinh viên không được trống.");
        }
        return studentDAO.findById(id.trim());
    }

    public void addStudent(Student student) throws SQLException {
        if (student.getName() == null || student.getName().isBlank()) {
            throw new IllegalArgumentException("Tên sinh viên không được trống.");
        }
        if (student.getEmail() == null || !student.getEmail().contains("@")) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }
        if (studentDAO.findById(student.getId()) != null) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại.");
        }
        studentDAO.insert(student);
    }
}
```

Field `studentDAO` khai báo kiểu interface `StudentDAO` và được tạo bằng `new StudentDAOImpl()`. Service kiểm tra quy tắc trước, chỉ gọi `insert` khi dữ liệu hợp lệ. Khi vi phạm, Service ném `IllegalArgumentException` để tầng trên quyết định cách thông báo.

### 3. Tác dụng

- Quy tắc nghiệp vụ nằm ở một chỗ, không lặp lại ở mỗi giao diện.
- Tầng trên chỉ cần gọi một method, không cần biết các bước kiểm tra bên trong.

### 4. Lưu ý

- Service không chứa SQL, không đọc bàn phím, không in thông báo.
- Một method Service có thể gọi nhiều method DAO (ví dụ `addStudent` gọi `findById` rồi `insert`).

### Kiểm tra nhanh

Quy tắc "email phải chứa @" có thể đặt trong DAO được không? Vì sao nên đặt trong Service?

## IV. Mô Hình MVC

### 1. Khái niệm

**MVC (Model–View–Controller)** là mô hình tổ chức phần **tương tác với người dùng** thành ba thành phần:

| Thành phần | Vai trò |
|---|---|
| Model | Dữ liệu của ứng dụng (`Student`, `Course`, ...) |
| View | Giao diện: nhận thao tác của người dùng và hiển thị dữ liệu |
| Controller | Nhận yêu cầu từ View, gọi Service xử lý, trả kết quả cho View |

Kết hợp với các tầng đã học:

```text
View → Controller → Service → DAO → Database
           ↑ Model được truyền qua các tầng ↑
```

Service và DAO nằm phía sau Controller; chúng không phải thành phần của MVC. Model không đồng nghĩa với database.

### 2. View

View là phần giao diện: ô nhập, nút bấm, bảng hiển thị. View chỉ thu nhận dữ liệu người dùng nhập và trình bày kết quả; không kiểm tra nghiệp vụ, không gọi Service hay DAO.

Giao diện được học ở buổi 10. Trong buổi này, `main` tạm đảm nhận vai trò View: gửi dữ liệu vào Controller và in phản hồi ra console.

### 3. Controller

```java
import java.sql.SQLException;

public class StudentController {
    private final StudentService studentService = new StudentService();

    public String findStudent(String id) {
        try {
            Student student = studentService.findById(id);
            if (student == null) {
                return "Không tìm thấy sinh viên.";
            }
            return student.getName() + " - " + student.getEmail();
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi dữ liệu: " + e.getMessage();
        }
    }
}
```

Controller nhận dữ liệu của yêu cầu, gọi Service, và chuyển mọi kết quả (tìm thấy, không tìm thấy, dữ liệu sai, lỗi database) thành phản hồi cho View.

Chạy thử từ `main`:

```java
public class Main {
    public static void main(String[] args) {
        StudentController studentController = new StudentController();
        System.out.println(studentController.findStudent("SV01"));
    }
}
```

### 4. Tác dụng

- Giao diện và xử lý tách rời: đổi giao diện console sang cửa sổ không đụng đến Service.
- Controller là điểm vào rõ ràng của mỗi chức năng.

### 5. Lưu ý

- Controller không kiểm tra quy tắc nghiệp vụ, không viết SQL.
- Controller chỉ gọi Service, không gọi thẳng DAO.
- Trong buổi này Controller trả `String` cho đơn giản; khi có View thật, Controller thường trả dữ liệu để View tự trình bày.

### Kiểm tra nhanh

Controller và Service đều "xử lý yêu cầu". Điểm khác nhau về bản chất giữa hai tầng này là gì?

## V. enum

### 1. Khái niệm

**enum** là kiểu dữ liệu đặc biệt khai báo một **tập giá trị cố định**. Mỗi giá trị là một hằng số object duy nhất.

Khi dùng `String` cho trạng thái, chương trình chấp nhận cả những chuỗi gõ sai như `"GRADUATD"`. enum giới hạn giá trị ngay từ lúc biên dịch.

### 2. Cách dùng

Khai báo:

```java
public enum StudentStatus {
    STUDYING, SUSPENDED, GRADUATED
}
```

Dùng làm kiểu field của model:

```java
public class Student {
    private final String id;
    private final String name;
    private final String email;
    private StudentStatus status;

    // constructor, getter, setter
}
```

So sánh và rẽ nhánh:

```java
if (student.getStatus() == StudentStatus.GRADUATED) {
    System.out.println("Đã tốt nghiệp");
}

switch (student.getStatus()) {
    case STUDYING:
        System.out.println("Đang học");
        break;
    case SUSPENDED:
        System.out.println("Bảo lưu");
        break;
    case GRADUATED:
        System.out.println("Đã tốt nghiệp");
        break;
}
```

Các method có sẵn:

| Method | Ví dụ | Kết quả |
|---|---|---|
| `name()` | `StudentStatus.GRADUATED.name()` | `"GRADUATED"` |
| `valueOf(String)` | `StudentStatus.valueOf("STUDYING")` | `StudentStatus.STUDYING` |
| `values()` | `StudentStatus.values()` | Mảng tất cả giá trị |

Lưu xuống database (cột `status VARCHAR`) và đọc lên trong DAO:

```java
statement.setString(4, student.getStatus().name());
StudentStatus status = StudentStatus.valueOf(result.getString("status"));
```

enum có thể có field và constructor để gắn thêm thông tin:

```java
public enum StudentStatus {
    STUDYING("Đang học"),
    SUSPENDED("Bảo lưu"),
    GRADUATED("Đã tốt nghiệp");

    private final String label;

    StudentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
```

### 3. Tác dụng

- Trình biên dịch phát hiện giá trị sai.
- So sánh an toàn bằng `==`.
- IDE gợi ý đầy đủ các giá trị hợp lệ.

### 4. Lưu ý

- `valueOf` phân biệt hoa thường và ném `IllegalArgumentException` khi tên không tồn tại.
- enum giới hạn **giá trị**, không kiểm soát **chuyển trạng thái**. Quy tắc như "đã tốt nghiệp thì không bảo lưu" vẫn phải viết trong Service hoặc Model.

### Kiểm tra nhanh

Vì sao so sánh enum bằng `==` là đúng, còn so sánh String bằng `==` thì không đáng tin?

## VI. DTO (Data Transfer Object)

### 1. Khái niệm

**DTO** là object chỉ dùng để **mang dữ liệu qua ranh giới giữa các tầng**. DTO chỉ có field, constructor và getter; không chứa nghiệp vụ, không gọi DAO.

Model và DTO có mục đích khác nhau:

| | Model | DTO |
|---|---|---|
| Đại diện cho | Một đối tượng nghiệp vụ hoàn chỉnh (một dòng dữ liệu) | Dữ liệu của một lần trao đổi |
| Dữ liệu | Đầy đủ, đã hợp lệ | Đúng những gì phía gửi có, có thể chưa kiểm tra |
| Ví dụ | `Student(id, name, email, status)` | `StudentDTO(id, name, email)` từ form đăng ký |

Khi đăng ký sinh viên, người dùng chỉ nhập mã, tên, email; trạng thái do hệ thống gán là `STUDYING`. Dữ liệu nhập vào chưa phải một `Student` hoàn chỉnh và chưa được kiểm tra, nên dùng DTO để mang nó.

### 2. Cách dùng

```java
public class StudentDTO {
    private final String id;
    private final String name;
    private final String email;

    public StudentDTO(String id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }
}
```

Luồng dữ liệu khi thêm sinh viên:

```text
View tạo StudentDTO → Controller → Service kiểm tra DTO → tạo Student → DAO lưu
```

Service nhận DTO, kiểm tra rồi mới chuyển thành model:

```java
public void addStudent(StudentDTO dto) throws SQLException {
    if (dto.getName() == null || dto.getName().isBlank()) {
        throw new IllegalArgumentException("Tên sinh viên không được trống.");
    }
    // ... các quy tắc khác

    Student student = new Student(dto.getId(), dto.getName(), dto.getEmail(),
            StudentStatus.STUDYING);
    studentDAO.insert(student);
}
```

### 3. Tác dụng

- Mỗi tầng nhận đúng dữ liệu cần thiết, không phải tạo model "dở dang".
- Dữ liệu do hệ thống quyết định (như trạng thái ban đầu) không đến từ người dùng.
- Khi model thay đổi field, dữ liệu trao đổi với View không nhất thiết thay đổi theo.

### 4. Lưu ý

- DTO không chứa method nghiệp vụ.
- Việc chuyển DTO thành model đặt ở Service, sau khi kiểm tra hợp lệ.
- Không tạo DTO cho mọi thứ; chỉ dùng khi dữ liệu trao đổi khác với model.

### Kiểm tra nhanh

Vì sao không truyền thẳng `Student` từ View xuống khi đăng ký sinh viên? DTO khác model ở mục đích nào?

## VII. Giới Thiệu Dependency Injection

### 1. Khái niệm

**Dependency** là object mà một class cần để làm việc: `StudentService` cần một `StudentDAO`, `StudentController` cần một `StudentService`.

Trong bài, mỗi class **tự tạo** dependency của mình bằng `new`:

```java
public class StudentService {
    private final StudentDAO studentDAO = new StudentDAOImpl();
}
```

**Dependency Injection (DI)** là cách làm ngược lại: class **không tự tạo** dependency mà nhận nó **từ bên ngoài**, thường qua constructor:

```java
public class StudentService {
    private final StudentDAO studentDAO;

    public StudentService(StudentDAO studentDAO) {
        this.studentDAO = studentDAO;
    }
}
```

Nơi tạo Service quyết định truyền implementation nào: `new StudentService(new StudentDAOImpl())`.

### 2. Tác dụng

- Class không gắn chặt với một implementation cụ thể; đổi implementation không phải sửa class.
- Nhìn constructor là biết class phụ thuộc vào những gì.
- Là cơ chế nền tảng của các framework như Spring.

### 3. Lưu ý

Trong các buổi học hiện tại, code vẫn tạo dependency bằng `new` để dễ tiếp cận. DI được học sâu hơn cùng các nguyên tắc thiết kế ở buổi 10.

### Kiểm tra nhanh

Khi Service tự `new StudentDAOImpl()`, muốn Service dùng một cách lưu trữ khác thì phải sửa class nào? Với DI thì sao?

## VIII. Refactor Và Clean Code

### 1. Refactor

**Refactor** là thay đổi cấu trúc bên trong của code mà **giữ nguyên hành vi** bên ngoài: cùng input cho cùng output.

Quy trình:

1. Xác định và ghi lại input/output hiện tại của chức năng.
2. Thay đổi từng bước nhỏ (tách một class, đổi tên một method...).
3. Chạy lại cùng input sau mỗi bước, so sánh output.
4. Commit sau mỗi bước chạy đúng.

Không thêm chức năng mới trong lúc refactor.

### 2. Clean code

**Clean code** là code dễ đọc, dễ hiểu và dễ sửa với người khác. Một số quy tắc cơ bản:

| Quy tắc | Ví dụ |
|---|---|
| Đặt tên thể hiện vai trò | `StudentService`, `findById` thay vì `XuLy`, `doIt` |
| Method làm một việc | `toStudent()` chỉ chuyển một dòng thành object |
| Không lặp code | Gom đoạn đọc `ResultSet` dùng chung vào `toStudent()` |
| Không dùng giá trị "ma thuật" | Dùng enum hoặc hằng số thay cho chuỗi/số rời rạc |
| Method ít tham số | Gom nhiều tham số liên quan vào một DTO |

Clean code không được đo bằng số lượng class hay package.

### Kiểm tra nhanh

Dựa vào đâu để khẳng định một lần refactor không làm hỏng chương trình?

## Mở Rộng

### 1. Optional

**`Optional<T>`** (gói `java.util`) là object bao một giá trị **có thể có hoặc không**, thường dùng làm kiểu trả về của method tìm kiếm thay cho `null`.

Với kiểu trả về `Student`, chữ ký method không cho nơi gọi biết kết quả có thể là `null`; quên kiểm tra là gặp `NullPointerException`. `Optional<Student>` thể hiện rõ khả năng vắng mặt ngay trên chữ ký.

```java
// Trong StudentDAO
Optional<Student> findById(String id) throws SQLException;

// Trong StudentDAOImpl
if (result.next()) {
    return Optional.of(toStudent(result));
}
return Optional.empty();
```

```java
// Nơi sử dụng
Optional<Student> result = studentService.findById(id);
if (result.isPresent()) {
    return result.get().getName();
}
return "Không tìm thấy sinh viên.";
```

| Method | Ý nghĩa |
|---|---|
| `Optional.of(value)` / `Optional.empty()` | Tạo Optional có giá trị / rỗng |
| `isPresent()` / `isEmpty()` | Kiểm tra có giá trị hay không |
| `get()` | Lấy giá trị; ném exception nếu rỗng |
| `orElse(defaultValue)` | Lấy giá trị, hoặc trả giá trị thay thế khi rỗng |

Chỉ gọi `get()` sau khi kiểm tra; không dùng Optional cho field hoặc tham số. Lỗi kết nối vẫn báo bằng exception, không biến thành `Optional.empty()`.

### 2. record

**record** (JDK 16+) là cú pháp khai báo ngắn gọn một class chỉ mang dữ liệu bất biến, rất phù hợp để viết DTO:

```java
public record StudentDTO(String id, String name, String email) {}
```

Java tự sinh constructor, accessor `id()`, `name()`, `email()` (không có tiền tố `get`), cùng `equals()`, `hashCode()`, `toString()`. Một dòng trên tương đương toàn bộ class `StudentDTO` ở phần VI.

Thành phần record là `final`, không có setter. DTO là **vai trò**, record là **cú pháp**: DTO có thể viết bằng class thường, và record không nhất thiết là DTO.

### 3. Checked và unchecked exception

**Checked exception** là exception mà trình biên dịch bắt buộc phải `catch` hoặc khai báo `throws` (ví dụ `SQLException`, `IOException`). **Unchecked exception** kế thừa `RuntimeException`, không bắt buộc khai báo (ví dụ `IllegalArgumentException`, `NullPointerException`).

Trong bài, `SQLException` là checked nên mọi tầng từ DAO đến Controller đều phải khai báo hoặc bắt nó. Một cách thường gặp là DAO bọc `SQLException` vào exception unchecked tự định nghĩa:

```java
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

```java
} catch (SQLException e) {
    throw new DataAccessException("Không truy cập được dữ liệu sinh viên", e);
}
```

Khi đó interface DAO và Service không còn `throws SQLException`. Tham số `cause` giữ lại lỗi gốc để tra cứu khi cần.

### 4. Khái niệm nâng cao để tự tìm hiểu

- Repository pattern và sự khác nhau với DAO.
- Inversion of Control (IoC) và DI container trong Spring.
- Generic DAO: một interface DAO dùng chung cho nhiều model.
- Unit test với JUnit và mock object (Mockito).
- Connection pool (HikariCP).
- Clean Architecture, Hexagonal Architecture.

## IX. Thực Hành Có Hướng Dẫn

1. Tạo bảng `students(id, name, email)` và vài dòng dữ liệu mẫu.
2. Viết `Student`, `StudentDAO`, `StudentDAOImpl`; gọi thử `findById` với mã có và không có.
3. Viết `StudentService` với quy tắc tên không trống, email chứa `@`, mã không trùng.
4. Viết `StudentController`; gọi thử từ `main` với mã hợp lệ, mã không tồn tại và mã rỗng.
5. Thêm enum `StudentStatus` vào `Student` và cột `status` vào bảng; lưu và đọc bằng `name()`/`valueOf()`.
6. Viết `StudentDTO`, đổi `addStudent` sang nhận DTO; Service gán trạng thái `STUDYING` khi tạo `Student`.

Sau mỗi bước, xác định: **yêu cầu đi qua những class nào, và mỗi class đang làm loại công việc gì?**

## Tổng kết buổi 8

Kiến trúc phân tầng chia chương trình theo loại công việc: Controller điều phối, Service giữ nghiệp vụ, DAO truy cập dữ liệu; MVC tổ chức phần tương tác với người dùng. DTO mang dữ liệu giữa các tầng, enum giới hạn tập giá trị hợp lệ. Dependency Injection là hướng tổ chức tiếp theo khi muốn các class không tự tạo dependency.

Điều cốt lõi là **mỗi class có một trách nhiệm rõ ràng, và lời gọi giữa các tầng chỉ đi theo một chiều**.

### Câu hỏi chốt buổi

1. **Tách tầng thực chất giải quyết vấn đề gì?** Nếu chương trình không bao giờ thay đổi, tách tầng còn mang lại lợi ích gì không?
2. **Vì sao DAO cần có interface?** Interface tách biệt điều gì với điều gì?
3. **Controller và Service khác nhau ở bản chất nào?** Vì sao quy tắc nghiệp vụ không được đặt trong Controller?
4. **Vì sao lời gọi giữa các tầng chỉ đi một chiều?** Điều gì xảy ra với khả năng tái sử dụng khi tầng dưới biết đến tầng trên?
5. **DTO khác model ở bản chất nào?** Vì sao dữ liệu người dùng nhập chưa nên trở thành model ngay?
6. **enum khác hằng số `String` ở điểm nào về bản chất?** Vì sao lỗi gõ sai được phát hiện ở thời điểm biên dịch?
7. **Điều gì phân biệt refactor với sửa lỗi hoặc thêm chức năng?**

## Bài tập nhỏ trên lớp — Quản lý môn học

Tạo bảng `courses` trong database học tập bằng tài khoản quản trị MySQL:

```sql
USE shop_db;

CREATE TABLE IF NOT EXISTS courses (
    id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    credits INT NOT NULL
);

INSERT INTO courses(id, name, credits) VALUES
('IT01', 'Lập trình Java', 3),
('IT02', 'Cơ sở dữ liệu', 3);
```

Tổ chức chức năng quản lý môn học theo các tầng:

- `Course`: model gồm `id`, `name`, `credits`.
- `CourseDTO`: mang dữ liệu nhập khi thêm môn học.
- `CourseDAO` và `CourseDAOImpl`: `findById` (trả `null` khi không có), `findAll`, `insert`.
- `CourseService`: khi thêm môn học, kiểm tra mã và tên không trống, số tín chỉ từ 1 đến 5, mã chưa tồn tại; hợp lệ thì chuyển DTO thành `Course` và lưu.
- `CourseController`: `findCourse`, `listCourses`, `addCourse`; trả nội dung phản hồi dạng `String`.
- `Main`: gọi thử các chức năng qua Controller.

SQL chỉ nằm trong `CourseDAOImpl`; quy tắc chỉ nằm trong `CourseService`; Controller không gọi thẳng DAO.

**Kết quả mong đợi:** thêm được IT03; từ chối môn có 0 tín chỉ và môn trùng mã IT01; tìm IT01 thấy, IT99 báo không tìm thấy, mã rỗng báo lỗi; danh sách cuối có IT01, IT02, IT03.

Thời gian làm khoảng 20 phút.

### Code thực hành hoàn chỉnh

Sử dụng `pom.xml`, `application.properties` và `DbConnection.java` của buổi 7.

```text
course-demo/
├── pom.xml
└── src/main/
    ├── java/
    │   ├── DbConnection.java
    │   ├── Course.java
    │   ├── CourseDTO.java
    │   ├── CourseDAO.java
    │   ├── CourseDAOImpl.java
    │   ├── CourseService.java
    │   ├── CourseController.java
    │   └── Main.java
    └── resources/
        └── application.properties
```

#### 1. File `Course.java` — Model

```java
public class Course {
    private final String id;
    private final String name;
    private final int credits;

    public Course(String id, String name, int credits) {
        this.id = id;
        this.name = name;
        this.credits = credits;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getCredits() {
        return credits;
    }

    @Override
    public String toString() {
        return id + " - " + name + " - " + credits + " tín chỉ";
    }
}
```

#### 2. File `CourseDTO.java` — Dữ liệu nhập khi thêm môn học

```java
// Mang dữ liệu người dùng nhập từ View vào Controller/Service.
public class CourseDTO {
    private final String id;
    private final String name;
    private final int credits;

    public CourseDTO(String id, String name, int credits) {
        this.id = id;
        this.name = name;
        this.credits = credits;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getCredits() {
        return credits;
    }
}
```

#### 3. File `CourseDAO.java` — Interface truy cập dữ liệu

```java
import java.sql.SQLException;
import java.util.List;

// Khai báo các thao tác dữ liệu môn học cần có.
public interface CourseDAO {
    // Trả null nếu không có môn học với mã này.
    Course findById(String id) throws SQLException;

    List<Course> findAll() throws SQLException;

    void insert(Course course) throws SQLException;
}
```

#### 4. File `CourseDAOImpl.java` — Cài đặt bằng JDBC

```java
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// Cài đặt CourseDAO bằng JDBC: nơi duy nhất chứa SQL của bảng courses.
public class CourseDAOImpl implements CourseDAO {
    @Override
    public Course findById(String id) throws SQLException {
        String sql = "SELECT id, name, credits FROM courses WHERE id = ?";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                // Mã là khóa chính nên có tối đa một dòng.
                if (result.next()) {
                    return toCourse(result);
                }
                return null;
            }
        }
    }

    @Override
    public List<Course> findAll() throws SQLException {
        List<Course> courses = new ArrayList<>();
        String sql = "SELECT id, name, credits FROM courses ORDER BY id";

        try (Connection connection = DbConnection.open();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                courses.add(toCourse(result));
            }
        }
        return courses;
    }

    @Override
    public void insert(Course course) throws SQLException {
        String sql = "INSERT INTO courses(id, name, credits) VALUES (?, ?, ?)";

        try (Connection connection = DbConnection.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, course.getId());
            statement.setString(2, course.getName());
            statement.setInt(3, course.getCredits());
            statement.executeUpdate();
        }
    }

    // Dùng chung cho các truy vấn: chuyển dòng hiện tại thành Course.
    private Course toCourse(ResultSet result) throws SQLException {
        return new Course(
                result.getString("id"),
                result.getString("name"),
                result.getInt("credits"));
    }
}
```

#### 5. File `CourseService.java` — Quy tắc nghiệp vụ

```java
import java.sql.SQLException;
import java.util.List;

// Tầng nghiệp vụ: kiểm tra quy tắc rồi mới gọi DAO.
public class CourseService {
    private final CourseDAO courseDAO = new CourseDAOImpl();

    public Course findById(String id) throws SQLException {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Mã môn học không được trống.");
        }
        return courseDAO.findById(id.trim());
    }

    public List<Course> findAll() throws SQLException {
        return courseDAO.findAll();
    }

    public void addCourse(CourseDTO dto) throws SQLException {
        // Kiểm tra dữ liệu nhập trước khi tạo model.
        if (dto.getId() == null || dto.getId().isBlank()) {
            throw new IllegalArgumentException("Mã môn học không được trống.");
        }
        if (dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("Tên môn học không được trống.");
        }
        if (dto.getCredits() < 1 || dto.getCredits() > 5) {
            throw new IllegalArgumentException("Số tín chỉ phải từ 1 đến 5.");
        }
        if (courseDAO.findById(dto.getId().trim()) != null) {
            throw new IllegalArgumentException("Mã môn học đã tồn tại.");
        }

        // Dữ liệu hợp lệ: chuyển DTO thành model rồi lưu.
        Course course = new Course(dto.getId().trim(), dto.getName().trim(), dto.getCredits());
        courseDAO.insert(course);
    }
}
```

#### 6. File `CourseController.java` — Điều phối yêu cầu

```java
import java.sql.SQLException;
import java.util.List;

// Điều phối yêu cầu: nhận dữ liệu, gọi Service, trả nội dung phản hồi.
public class CourseController {
    private final CourseService courseService = new CourseService();

    public String findCourse(String id) {
        try {
            Course course = courseService.findById(id);
            if (course == null) {
                return "Không tìm thấy môn học " + id + ".";
            }
            return course.toString();
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi dữ liệu: " + e.getMessage();
        }
    }

    public String listCourses() {
        try {
            List<Course> courses = courseService.findAll();
            if (courses.isEmpty()) {
                return "Chưa có môn học nào.";
            }
            StringBuilder builder = new StringBuilder();
            for (Course course : courses) {
                builder.append(course).append("\n");
            }
            return builder.toString().trim();
        } catch (SQLException e) {
            return "Lỗi dữ liệu: " + e.getMessage();
        }
    }

    public String addCourse(CourseDTO dto) {
        try {
            courseService.addCourse(dto);
            return "Thêm môn học " + dto.getId() + " thành công.";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi dữ liệu: " + e.getMessage();
        }
    }
}
```

#### 7. File `Main.java` — Chạy thử

```java
public class Main {
    public static void main(String[] args) {
        CourseController courseController = new CourseController();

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

#### 8. Chạy chương trình và kiểm tra kết quả

Tại thư mục chứa `pom.xml` (cấu hình `mainClass` là `Main`):

```bash
mvn compile exec:java
```

Kết quả mong đợi với dữ liệu mẫu ban đầu:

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

Khi chạy lại, dòng đầu sẽ báo `Mã môn học đã tồn tại.` vì IT03 đã được thêm. Xóa dữ liệu thử để chạy lại từ đầu:

```sql
DELETE FROM courses WHERE id = 'IT03';
```
