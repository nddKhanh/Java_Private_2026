# Buổi 10: Làm việc nhóm với Git và giao diện Swing cơ bản

Mục tiêu buổi học:

- Phân biệt bốn khu vực của Git và các lệnh di chuyển thay đổi.
- Làm việc với branch theo Git Flow: `main`, `develop`, `feature/*`.
- Tạo pull request, review code và xử lý conflict.
- Dựng cửa sổ Swing gồm một form và một bảng, lấy dữ liệu qua Controller.

> **Môi trường:** JDK 17, Maven, Git 2.23 trở lên, tài khoản GitHub, project quản lý môn học của buổi 9. Swing có sẵn trong JDK.

---

## Các khu vực của Git

### Một thay đổi đi qua những đâu?

![Các khu vực của Git và lệnh di chuyển thay đổi](assets/buoi-10-git-areas.png)

- **Working Directory:** thư mục project, nơi bạn đang sửa file.
- **Staging Area:** những thay đổi đã chọn cho commit tiếp theo.
- **Local Repository:** lịch sử commit và branch trên máy, nằm trong thư mục `.git`.
- **Remote Repository:** bản dùng chung của cả nhóm trên GitHub.

### Các lệnh di chuyển thay đổi

#### Đưa thay đổi đi

| Lệnh | Tác dụng |
|---|---|
| `git add <file>` | Đưa thay đổi vào Staging Area |
| `git commit` | Lưu Staging Area thành một commit trên máy |
| `git push` | Gửi commit lên GitHub |

#### Lấy về hoặc bỏ ra

| Lệnh | Tác dụng |
|---|---|
| `git reset <file>` | Bỏ file khỏi Staging Area, nội dung đã sửa vẫn còn |
| `git fetch` | Tải commit mới về Local Repository, **chưa** đổi file đang làm |
| `git pull` | `git fetch` rồi gộp luôn vào branch hiện tại, file đang làm cũng được cập nhật |

`git restore --staged <file>` là lệnh mới, tương đương `git reset <file>`.

### Lưu ý

- Dùng `git status` để biết file đang ở khu vực nào.
- Commit xong nhưng chưa `push` thì thay đổi mới chỉ có trên máy.
- `git reset --hard` xóa cả thay đổi chưa commit. Không dùng khi chưa hiểu rõ.

---

## Branch và Git Flow

### Branch là gì?

**Branch (nhánh)** là một dòng lịch sử commit riêng, tách ra từ một commit có sẵn.

```text
main      A───B───────────E     ← merge: đưa C, D vào main
               \         /
feature         C───D───
```

- Commit trên nhánh này không ảnh hưởng nhánh khác, cho đến khi hai nhánh được **merge** (gộp).
- Bản chất của branch chỉ là **một con trỏ trỏ tới một commit**, nên tạo branch gần như tức thì.

#### Khi nào nên sử dụng

- Nhiều người cùng làm một project, mỗi người một chức năng.
- Thử nghiệm một ý tưởng: không dùng nữa thì chỉ cần xóa branch.

#### Các lệnh thường dùng

| Lệnh | Tác dụng |
|---|---|
| `git branch` | Liệt kê branch, dấu `*` là branch hiện tại |
| `git switch -c <tên>` | Tạo branch mới và chuyển sang |
| `git switch <tên>` | Chuyển sang branch đã có |
| `git merge <tên>` | Gộp branch `<tên>` vào **branch hiện tại** |
| `git branch -d <tên>` | Xóa branch đã được merge |

Tài liệu cũ dùng `git checkout -b` thay cho `git switch -c`.

### Git Flow là gì?

**Git Flow** là mô hình quy định mỗi branch dùng để làm gì và code đi qua các branch theo thứ tự nào. Lớp dùng bản rút gọn gồm ba loại:

| Branch | Vai trò | Tồn tại |
|---|---|---|
| `main` | Bản ổn định, dùng để demo hoặc nộp | Suốt dự án |
| `develop` | Nơi tích hợp chức năng đã hoàn thành | Suốt dự án |
| `feature/*` | Phát triển **một** chức năng | Xóa sau khi merge |

```text
main      ●───────────────────────────●     bản ổn định
           \                         /
develop     ●───────●───────●───────●       tích hợp
             \     / \     /
feature/*     ●───●   ●───●                 từng chức năng
```

### Quy trình làm một chức năng

#### Bước 0: Tạo `develop` (chỉ làm một lần)

```bash
git switch main
git switch -c develop
git push -u origin develop
```

#### Bước 1: Cập nhật `develop` và tạo nhánh

```bash
git switch develop
git pull
git switch -c feature/student-window
```

#### Bước 2: Code và commit từng phần

```bash
git add .
git commit -m "feat: add student window layout"
```

#### Bước 3: Đưa nhánh lên GitHub

```bash
git push -u origin feature/student-window
```

Sau đó tạo pull request vào `develop`.

#### Bước 4: Dọn nhánh sau khi merge

```bash
git switch develop
git pull
git branch -d feature/student-window
```

Khi `develop` chạy ổn định, tạo pull request từ `develop` vào `main`.

### Lưu ý

- Không commit trực tiếp lên `main` và `develop`.
- Luôn `git pull` trước khi tách nhánh mới; tách từ bản cũ dễ sinh conflict.
- Mỗi feature branch chỉ chứa một chức năng và nên merge sớm.
- Tên branch viết thường, không dấu, nối bằng gạch ngang: `feature/student-search`.

---

## Commit message và .gitignore

### Viết commit message thế nào?

Lớp dùng dạng rút gọn của quy ước **Conventional Commits**:

```text
<loại>: <mô tả ngắn>
```

| Loại | Dùng khi | Ví dụ |
|---|---|---|
| `feat` | Thêm chức năng | `feat: add student table` |
| `fix` | Sửa lỗi | `fix: reject blank student id` |
| `refactor` | Đổi cấu trúc, giữ nguyên hành vi | `refactor: inject StudentDAO via constructor` |
| `docs` | Sửa tài liệu | `docs: add run instructions` |
| `chore` | Cấu hình, việc phụ trợ | `chore: ignore local config` |

- Mỗi commit chứa **một thay đổi có ý nghĩa** và chạy được.
- Tránh message như `update`, `done`: người đọc không biết điều gì đã thay đổi.

### .gitignore là gì?

**`.gitignore`** liệt kê những file, thư mục mà Git không theo dõi. Đặt file này ở thư mục gốc của repository:

```text
# Kết quả biên dịch
target/

# Cấu hình riêng của IDE
.idea/
*.iml

# Chứa mật khẩu database
src/main/resources/application.properties
```

#### File cấu hình mẫu

Người khác clone về sẽ không có `application.properties`. Vì vậy, commit kèm file `application.properties.example`:

```properties
db.url=jdbc:mysql://localhost:3306/ten_database
db.username=ten_dang_nhap
db.password=mat_khau_cua_ban
dao.type=jdbc
```

Mỗi người sao chép file mẫu, đổi tên thành `application.properties` và điền thông tin máy mình.

#### File đã lỡ commit thì sao?

`.gitignore` **không có tác dụng với file đã được commit**. Cần cho Git ngừng theo dõi; file trên máy vẫn được giữ lại:

```bash
git rm --cached src/main/resources/application.properties
git commit -m "chore: stop tracking local config"
```

> **Chú ý:** file vẫn còn trong các commit cũ. Mật khẩu đã push lên GitHub phải coi là **đã lộ** và cần đổi.

---

## Pull Request và Code Review

### Pull Request là gì?

**Pull request (PR)** là yêu cầu gộp một branch vào branch khác trên GitHub, cho phép mọi người xem và nhận xét thay đổi trước khi gộp.

- PR là chức năng của **GitHub**, không phải lệnh của Git.
- Git chỉ có `merge`; PR đặt thêm bước kiểm tra trước khi `merge`.

#### Các bước tạo PR

1. Push feature branch lên GitHub.
2. Chọn **Pull requests → New pull request**.
3. Chọn **base** là `develop` (nhánh nhận), **compare** là `feature/student-window` (nhánh gửi).
4. Viết tiêu đề, mô tả, chọn **Reviewers**.
5. Bấm **Create pull request**.

#### Mẫu mô tả PR

```markdown
## Nội dung
Thêm cửa sổ hiển thị danh sách sinh viên.

## Cách chạy
Chạy `mvn compile exec:java`, cửa sổ tự mở.

## Đã kiểm tra
- Bảng hiển thị đúng dữ liệu trong database.
- Tắt MySQL: hiện thông báo lỗi, chương trình không dừng.

## Chưa làm
Nút Thêm chưa xử lý sự kiện.
```

PR có thay đổi giao diện nên kèm ảnh chụp màn hình.

#### Lưu ý

- GitHub thường chọn sẵn base là `main`, cần đổi thành `develop`.
- Khi sửa theo nhận xét, chỉ cần push thêm commit; PR đang mở **tự cập nhật**.
- PR càng nhỏ càng dễ review kỹ.

### Code Review là gì?

**Code review** là việc một người khác đọc thay đổi trước khi merge để tìm lỗi và góp ý. Đối tượng được đánh giá là **code**, không phải người viết.

#### Kiểm tra những gì?

1. **Đúng chức năng:** lấy nhánh về chạy thử, thử cả trường hợp sai.
2. **Đúng kiến trúc:** View có gọi DAO hoặc viết SQL không?
3. **An toàn:** có mật khẩu, thư mục `target/` trong PR không?
4. **Dễ đọc:** tên biến, tên method, code lặp.

Lấy nhánh của người khác về máy:

```bash
git fetch origin
git switch feature/student-window
```

#### Nhận xét ở đâu?

Mở tab **Files changed**, bấm dấu `+` cạnh dòng code để nhận xét. Sau đó chọn **Review changes** và một kết luận:

- **Comment:** chỉ góp ý hoặc hỏi.
- **Approve:** đồng ý merge.
- **Request changes:** cần sửa trước khi merge.

Tác giả không thể tự Approve PR của mình.

#### Nhận xét thế nào cho tốt?

Nêu rõ **vị trí, vấn đề và hướng sửa**:

| Chưa tốt | Tốt |
|---|---|
| "Code này sai rồi" | "Khi mã sinh viên rỗng, dòng này vẫn gọi DAO. Nên kiểm tra trong Service trước." |
| "Đặt tên xấu" | "`list1` chưa cho biết nội dung, có thể đổi thành `students`." |

---

## Conflict

### Conflict là gì?

**Conflict (xung đột)** xảy ra khi hai branch cùng sửa **một vùng của một file** theo hai cách khác nhau. Git không biết nên giữ bản nào nên để con người quyết định.

Hai branch sửa hai file khác nhau thường được Git gộp tự động.

### Các bước xử lý

Ví dụ: hai feature branch cùng sửa một dòng trong `README.md`, nhánh thứ nhất đã merge vào `develop`.

#### Bước 1: Lấy `develop` mới nhất về nhánh đang làm

```bash
git switch feature/student-window
git fetch origin
git merge origin/develop
```

Git báo conflict:

```text
Auto-merging README.md
CONFLICT (content): Merge conflict in README.md
Automatic merge failed; fix conflicts and then commit the result.
```

#### Bước 2: Đọc hai phiên bản

```text
<<<<<<< HEAD
Chương trình quản lý sinh viên có giao diện cửa sổ Swing.
=======
Chương trình quản lý sinh viên, lưu dữ liệu trong MySQL hoặc bộ nhớ.
>>>>>>> origin/develop
```

- Phần trên dấu `=======`: phiên bản của **branch hiện tại**.
- Phần dưới dấu `=======`: phiên bản của **branch đang được gộp vào**.

#### Bước 3: Viết nội dung cuối cùng

Giữ ý của cả hai bên và xóa cả ba dòng ký hiệu:

```text
Chương trình quản lý sinh viên có giao diện cửa sổ Swing, lưu dữ liệu trong MySQL hoặc bộ nhớ.
```

#### Bước 4: Chạy lại chương trình, rồi commit và push

```bash
git add README.md
git commit -m "merge: resolve README conflict with develop"
git push
```

IntelliJ IDEA hỗ trợ xử lý trực quan qua **Git → Resolve Conflicts**.

### Lưu ý

- Muốn quay về trước khi merge: `git merge --abort`.
- Xử lý conflict trên **feature branch**, không làm trực tiếp trên `develop`.
- Chọn toàn bộ một phía có thể xóa mất công việc của người khác. Chưa hiểu phần code của họ thì hãy hỏi.
- Hết ký hiệu conflict chưa có nghĩa là chương trình đúng, nên phải chạy lại.

---

## Swing

### Swing là gì?

**Swing** là thư viện tạo giao diện cửa sổ (GUI) có sẵn trong JDK, thuộc package `javax.swing`.

Swing nằm ở tầng **View**: thay console bằng cửa sổ, còn Controller, Service, DAO vẫn dùng lại được.

#### Khác gì với console?

| Console | Swing |
|---|---|
| Chương trình hỏi, người dùng trả lời theo thứ tự | Người dùng thao tác bất kỳ lúc nào |
| `Scanner` chờ tại một dòng lệnh | Chương trình chờ **sự kiện** (bấm nút, gõ phím) rồi phản hồi |

### Các thành phần cơ bản

| Class | Vai trò |
|---|---|
| `JFrame` | Cửa sổ chính |
| `JPanel` | Vùng chứa, gom nhóm các thành phần |
| `JLabel` | Nhãn chữ |
| `JTextField` | Ô nhập một dòng |
| `JButton` | Nút bấm |
| `JTable` | Bảng dữ liệu |
| `JScrollPane` | Khung cuộn, bọc quanh bảng |
| `JOptionPane` | Hộp thoại thông báo |

Các thành phần lồng nhau thành cây:

```text
JFrame
├── JPanel (form)
│   ├── JLabel, JTextField
│   └── JButton
└── JScrollPane
    └── JTable
```

### Tạo cửa sổ với JFrame

Viết một class kế thừa `JFrame` và cấu hình trong constructor:

```java
public class StudentFrame extends JFrame {
    public StudentFrame() {
        setTitle("Quản lý sinh viên");
        setSize(640, 360);              // rộng x cao, đơn vị pixel
        setLocationRelativeTo(null);    // đặt giữa màn hình
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }
}
```

Cửa sổ chỉ hiện ra khi gọi `setVisible(true)`, sau khi đã thêm đủ thành phần.

#### Điều gì xảy ra khi đóng cửa sổ?

- `EXIT_ON_CLOSE`: dừng **toàn bộ chương trình**.
- `DISPOSE_ON_CLOSE`: chỉ hủy cửa sổ này, phần còn lại vẫn chạy.
- `HIDE_ON_CLOSE` (mặc định): chỉ ẩn cửa sổ, chương trình vẫn chạy ngầm.

### Sắp xếp với Layout

**Layout manager** quyết định vị trí và kích thước các thành phần, thay cho việc tự tính tọa độ.

- **`FlowLayout`** (mặc định của `JPanel`): xếp từ trái sang phải, hết chỗ thì xuống hàng.
- **`BorderLayout`** (mặc định của `JFrame`): chia năm vùng `NORTH`, `SOUTH`, `WEST`, `EAST`, `CENTER`.

Đặt form phía trên, bảng ở giữa:

```java
JPanel formPanel = new JPanel();
formPanel.add(new JLabel("Mã:"));
formPanel.add(new JTextField(6));
formPanel.add(new JButton("Thêm"));

add(formPanel, BorderLayout.NORTH);
add(new JScrollPane(table), BorderLayout.CENTER);
```

- `CENTER` chiếm toàn bộ phần còn lại nên hợp với bảng.
- Mỗi vùng chỉ hiển thị **một** thành phần; nhiều thành phần thì gom vào `JPanel`.

### Hiển thị dữ liệu với JTable

`JTable` chỉ **vẽ** bảng. Dữ liệu nằm trong một object riêng gọi là **table model**:

```text
DefaultTableModel (dữ liệu) ──→ JTable (hiển thị) ──→ JScrollPane (tiêu đề cột, thanh cuộn)
```

Tạo bảng ba cột, chưa có dòng nào:

```java
DefaultTableModel tableModel =
        new DefaultTableModel(new Object[]{"Mã", "Họ tên", "Email"}, 0);
JTable table = new JTable(tableModel);
```

| Lệnh | Tác dụng |
|---|---|
| `tableModel.addRow(new Object[]{...})` | Thêm một dòng, bảng tự vẽ lại |
| `tableModel.setRowCount(0)` | Xóa toàn bộ dòng |
| `table.setDefaultEditor(Object.class, null)` | Không cho sửa trực tiếp trên ô |

#### Lưu ý

- Luôn bọc `JTable` trong `JScrollPane`, nếu không sẽ mất tiêu đề cột.
- Mặc định nhấp đúp là sửa được ô, nhưng thay đổi đó **không được lưu** xuống database. Vì vậy nên khóa lại.

---

## Kết nối Swing với Controller

### Luồng xử lý

- `main` tạo DAO, Service, Controller rồi truyền Controller vào cửa sổ.
- Cửa sổ gọi Controller để lấy danh sách.
- Cửa sổ đưa danh sách vào table model, `JTable` tự hiển thị.

### Bước 1: View nhận Controller qua constructor

Áp dụng Dependency Injection như buổi 9:

```java
public class StudentFrame extends JFrame {
    private final StudentController studentController;

    public StudentFrame(StudentController studentController) {
        this.studentController = studentController;
        // cấu hình cửa sổ, thêm form và bảng
        loadStudents();
    }
}
```

### Bước 2: Controller trả về danh sách

Các method cũ trả `String` để in ra console. Bảng cần từng giá trị cho từng cột, nên thêm method trả `List`:

```java
public List<Student> getStudents() {
    try {
        return studentService.findAll();
    } catch (SQLException e) {
        throw new IllegalStateException("Lỗi dữ liệu: " + e.getMessage(), e);
    }
}
```

Đổi `SQLException` thành `IllegalStateException` để View không phải biết dữ liệu được lưu bằng SQL.

### Bước 3: Nạp dữ liệu vào bảng

```java
private void loadStudents() {
    try {
        List<Student> students = studentController.getStudents();
        tableModel.setRowCount(0);
        for (Student student : students) {
            tableModel.addRow(new Object[]{
                    student.getId(), student.getName(), student.getEmail()
            });
        }
    } catch (IllegalStateException e) {
        JOptionPane.showMessageDialog(this, e.getMessage());
    }
}
```

`setRowCount(0)` đặt sau khi lấy dữ liệu thành công: nếu có lỗi, bảng vẫn giữ nội dung cũ.

### Bước 4: Mở cửa sổ trên Event Dispatch Thread

**Event Dispatch Thread (EDT)** là thread riêng mà Swing dùng để vẽ và xử lý sự kiện. Cửa sổ phải được tạo và cập nhật trên thread này:

```java
SwingUtilities.invokeLater(() -> {
    StudentFrame frame = new StudentFrame(studentController);
    frame.setVisible(true);
});
```

`() -> { ... }` là lambda, đã gặp khi tạo `Thread` ở buổi 6: viết trước đoạn code sẽ được chạy sau.

### Lưu ý

- View không chứa SQL, không gọi DAO, không tự tạo dữ liệu mẫu.
- EDT bận thì cửa sổ bị đứng. Truy vấn nhỏ chạy trực tiếp được; công việc lâu cần chạy ở thread khác.

---

## Mở rộng

### Xử lý sự kiện nút bấm

- **Sự kiện (event):** thông báo người dùng vừa thao tác.
- **Listener:** đoạn code đăng ký để được gọi khi sự kiện xảy ra.

Với `JButton`, listener là interface `ActionListener`:

```java
addButton.addActionListener(event -> addStudent());
```

Dòng này **không** chạy `addStudent()` ngay, mà đăng ký để mỗi lần bấm nút thì method được gọi.

#### Method xử lý

Đọc ô nhập, tạo DTO, gọi Controller, hiển thị kết quả:

```java
private void addStudent() {
    StudentDTO dto = new StudentDTO(
            idField.getText(), nameField.getText(), emailField.getText());

    String message = studentController.addStudent(dto);

    JOptionPane.showMessageDialog(this, message);
    loadStudents();
}
```

- `getText()` luôn trả về `String`; trường số phải chuyển kiểu và bắt `NumberFormatException` tại View.
- Quy tắc nghiệp vụ (mã trùng, email sai) vẫn do Service kiểm tra.

### Git Flow đầy đủ

Bản đầy đủ có thêm hai loại branch:

| Branch | Tách từ | Merge vào | Mục đích |
|---|---|---|---|
| `release/*` | `develop` | `main` và `develop` | Chuẩn bị phát hành, chỉ sửa lỗi |
| `hotfix/*` | `main` | `main` và `develop` | Sửa gấp lỗi của bản đang dùng |

`hotfix` phải merge về cả `develop`, nếu không lỗi sẽ xuất hiện lại ở lần phát hành sau.

### Khái niệm nâng cao để tự tìm hiểu

- **Git:** `rebase`, `cherry-pick`, `stash`, `revert`, squash merge.
- **GitHub:** branch protection rule, GitHub Actions (CI), GitHub Flow.
- **Giao diện:** `SwingWorker`, `GridBagLayout`, `AbstractTableModel`, JavaFX, FlatLaf.

---

## Thực hành theo cặp: tạo và xử lý conflict

Hai bạn A và B dùng chung một repository. A tạo repository và thêm B tại **Settings → Collaborators**.

1. A đưa project lên `main`, tạo `.gitignore`, rồi tạo và push `develop`. B clone về.
2. A tạo `feature/readme-storage`, B tạo `feature/readme-window`, **cùng tách từ `develop`** và cùng sửa một dòng trong `README.md`.
3. A push, tạo PR vào `develop`. B review và Approve, A merge.
4. B push, tạo PR. GitHub báo có conflict.
5. B merge `origin/develop` vào nhánh của mình, xử lý conflict rồi push. Quan sát PR tự cập nhật.
6. A kiểm tra nội dung cuối còn đủ ý của cả hai, rồi merge.
7. Cả hai chạy `git switch develop`, `git pull`, `git log --oneline --graph --all` và chỉ ra chỗ hai nhánh tách, gộp.

---

## Tổng kết buổi học

- **Các khu vực của Git:** thay đổi đi từ Working Directory → Staging Area → Local Repository → Remote Repository.
- **Git Flow:** code đi từ `feature/*` qua `develop` rồi đến `main`.
- **Pull request:** đặt bước review vào trước khi merge.
- **Conflict:** Git cần con người quyết định nội dung đúng; xử lý xong phải chạy lại chương trình.
- **Swing:** là một View khác của cùng ứng dụng, nhận Controller qua constructor và hiển thị dữ liệu qua table model.

## Câu hỏi ôn tập

1. **Sửa file, `git add`, sửa tiếp rồi `git commit`: commit chứa lần sửa nào?** Vì sao?
2. **Branch thực chất là gì?** Xóa một branch đã merge thì các commit của nó có mất không?
3. **Vì sao cần cả `main` lẫn `develop`,** thay vì merge thẳng feature branch vào `main`?
4. **Vì sao `.gitignore` không bảo vệ được mật khẩu đã push?**
5. **Pull request bổ sung điều gì cho `git merge`?** PR không có conflict thì vì sao vẫn cần review?
6. **Khi nào Git báo conflict, khi nào tự gộp được?** Vì sao tự gộp thành công chưa chắc chương trình đúng?
7. **`JTable` và `DefaultTableModel` chia trách nhiệm thế nào?** Cách chia này giống nguyên tắc nào ở buổi 9?
8. **Khi thêm giao diện Swing, những tầng nào không phải sửa?** Điều đó nói lên gì về cách chia tầng?
9. **EDT là gì?** Điều gì xảy ra với cửa sổ khi EDT phải chờ một công việc lâu?

---

## Bài tập trên lớp: cửa sổ quản lý môn học

### Yêu cầu

Sử dụng project quản lý môn học (`course-demo`) của bài tập nhỏ buổi 9. Thực hiện trên nhánh `feature/course-window`:

- `CourseController`: thêm method `List<Course> getCourses()`; khi có `SQLException` thì throw `IllegalStateException` kèm thông báo.
- `CourseFrame extends JFrame`: nhận `CourseController` qua constructor; tiêu đề `Quản lý môn học`, kích thước 640×360, giữa màn hình.
- Form phía trên: ba ô nhập mã, tên, số tín chỉ và nút `Thêm` đang bị khóa.
- Bảng ở giữa: ba cột `Mã`, `Tên môn học`, `Số tín chỉ`; không sửa được trên ô.
- `Main`: lắp các object như buổi 9, mở cửa sổ bằng `SwingUtilities.invokeLater`.
- Commit theo quy ước, tạo PR vào `develop`.

### Kết quả mong đợi

- Cửa sổ hiển thị IT01, IT02 với cả `dao.type=jdbc` và `dao.type=memory`.
- `CourseFrame` không `import java.sql`, không nhắc đến Service hoặc DAO.
- Thời gian làm khoảng 25 phút.

### Code hoàn chỉnh

Giữ nguyên các file khác của buổi 9.

```text
course-demo/
├── .gitignore                       (Mới)
└── src/main/
    ├── java/
    │   ├── CourseController.java    (Cập nhật)
    │   ├── CourseFrame.java         (Mới)
    │   ├── Main.java                (Cập nhật)
    │   └── ...
    └── resources/
        ├── application.properties
        └── application.properties.example   (Mới)
```

#### 1. File `CourseController.java` — Thêm method trả danh sách

Thêm vào class, các method cũ giữ nguyên:

```java
// Trả dữ liệu để View tự trình bày, ví dụ đổ vào bảng.
public List<Course> getCourses() {
    try {
        return courseService.findAll();
    } catch (SQLException e) {
        throw new IllegalStateException("Lỗi dữ liệu: " + e.getMessage(), e);
    }
}
```

#### 2. File `CourseFrame.java` — Cửa sổ quản lý môn học

```java
import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

// View: cửa sổ hiển thị danh sách môn học, chỉ làm việc với Controller.
public class CourseFrame extends JFrame {
    private final CourseController courseController;

    private final JTextField idField = new JTextField(6);
    private final JTextField nameField = new JTextField(15);
    private final JTextField creditsField = new JTextField(4);
    private final JButton addButton = new JButton("Thêm");

    private final DefaultTableModel tableModel =
            new DefaultTableModel(new Object[]{"Mã", "Tên môn học", "Số tín chỉ"}, 0);

    public CourseFrame(CourseController courseController) {
        this.courseController = courseController;

        setTitle("Quản lý môn học");
        setSize(640, 360);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        add(createFormPanel(), BorderLayout.NORTH);
        add(createTablePane(), BorderLayout.CENTER);

        loadCourses();
    }

    private JPanel createFormPanel() {
        JPanel panel = new JPanel();
        panel.add(new JLabel("Mã:"));
        panel.add(idField);
        panel.add(new JLabel("Tên:"));
        panel.add(nameField);
        panel.add(new JLabel("Số tín chỉ:"));
        panel.add(creditsField);
        panel.add(addButton);

        // Chưa có xử lý sự kiện nên tạm khóa nút.
        addButton.setEnabled(false);
        return panel;
    }

    private JScrollPane createTablePane() {
        JTable table = new JTable(tableModel);
        // Không cho sửa trực tiếp trên ô.
        table.setDefaultEditor(Object.class, null);
        return new JScrollPane(table);
    }

    // Xóa các dòng cũ rồi nạp lại từ Controller.
    private void loadCourses() {
        try {
            List<Course> courses = courseController.getCourses();
            tableModel.setRowCount(0);
            for (Course course : courses) {
                tableModel.addRow(new Object[]{
                        course.getId(),
                        course.getName(),
                        course.getCredits()
                });
            }
        } catch (IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }
}
```

#### 3. File `Main.java` — Composition root mở cửa sổ

```java
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // Composition root: tạo và lắp các object từ dưới lên.
        CourseDAO courseDAO = CourseDAOFactory.create();
        CourseService courseService = new CourseService(courseDAO);
        CourseController courseController = new CourseController(courseService);

        // Tạo và hiển thị cửa sổ trên Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> {
            CourseFrame frame = new CourseFrame(courseController);
            frame.setVisible(true);
        });
    }
}
```

#### 4. Chạy chương trình và kiểm tra kết quả

```bash
mvn compile exec:java
```

![Nội dung cửa sổ quản lý môn học](assets/buoi-10-course-frame.png)

Nếu IT03 của buổi 9 còn trong MySQL, bảng sẽ có thêm dòng này.

#### 5. Đưa vào develop

```bash
git switch -c feature/course-window
git add .
git status
git commit -m "feat: add course management window"
git push -u origin feature/course-window
```

Đọc kết quả `git status` trước khi commit để chắc chắn không có `application.properties` và `target/`. Sau đó tạo PR với base là `develop`.

#### 6. Mở rộng — Nút Thêm

Trong `createFormPanel()`, thay dòng khóa nút bằng:

```java
addButton.addActionListener(event -> addCourse());
```

Thêm method:

```java
private void addCourse() {
    int credits;
    try {
        credits = Integer.parseInt(creditsField.getText().trim());
    } catch (NumberFormatException e) {
        JOptionPane.showMessageDialog(this, "Số tín chỉ phải là số nguyên.");
        return;
    }

    CourseDTO dto = new CourseDTO(idField.getText(), nameField.getText(), credits);
    String message = courseController.addCourse(dto);

    JOptionPane.showMessageDialog(this, message);
    loadCourses();
}
```

| Nhập | Kết quả |
|---|---|
| IT03, Cấu trúc dữ liệu, 4 | `Thêm môn học IT03 thành công.`, bảng có 3 dòng |
| IT04, Môn lỗi, 0 | `Số tín chỉ phải từ 1 đến 5.` |
| IT05, Môn lỗi, abc | `Số tín chỉ phải là số nguyên.` |
| IT01, Trùng mã, 3 | `Mã môn học đã tồn tại.` |

Ba thông báo do Service và Controller của buổi 8 tạo ra; chỉ thông báo về số nguyên là của View.

---

## Nguồn học thêm

- [Learn Git Branching](https://learngitbranching.js.org/?locale=vi): học Git qua các màn chơi, gõ lệnh và xem cây commit thay đổi. Có giao diện tiếng Việt. Nên làm **Introduction Sequence** (tab Main), rồi các bài đầu của tab **Remote**.
- [GitHub Skills](https://skills.github.com/): khóa thực hành miễn phí ngay trên GitHub.
- [Pro Git](https://git-scm.com/book): sách miễn phí, dùng để tra cứu khi muốn hiểu sâu.
- [Git cheat sheet](https://docs.github.com/en/get-started/git-basics/git-cheatsheet): bảng tóm tắt lệnh.
