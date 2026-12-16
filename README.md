<p align="center"><img src="docs/images/banner.png" alt="Ant Colony Wars" width="100%"></p>

# Ant Colony Wars

Bạn viết code Java, **đội quân trong game làm theo đúng code của bạn**.
Có hai cách chơi: **offline** trên máy của mình, hoặc **online** cùng mọi người tại https://ant-colony-wars.duckdns.org.

## Cài và chạy game

Cần máy Windows 10, 11 hoặc Ubuntu bản 64-bit, và Internet ở lần chạy đầu.
Máy thiếu JDK 21, Node.js hay Maven thì game tự tải vào thư mục của nó, không cần quyền quản trị.

### Windows

**Tải game** (chỉ làm một lần), chọn một trong hai cách:

- Có [Git](https://git-scm.com/): mở PowerShell ở thư mục muốn lưu game rồi chạy `git clone -b ant-colony-wars https://github.com/nddKhanh/Java_Private_2026.git ant-colony-wars`.
- Không có Git: tải [tệp ZIP](https://github.com/nddKhanh/Java_Private_2026/archive/refs/heads/ant-colony-wars.zip) rồi giải nén ra một thư mục.

Nên cài thêm [IntelliJ IDEA](https://www.jetbrains.com/idea/download/) để viết code.

**Chạy game** (mỗi lần chơi):

1. Mở thư mục game.
2. Nhấp đúp `start.bat`.
3. Nếu Windows hiện **Windows protected your PC**, bấm **More info** rồi bấm **Run anyway**.
4. Chờ cửa sổ đen in dòng `Game đã sẵn sàng` và để nguyên cửa sổ này; lần đầu có thể mất vài phút.

### Ubuntu

**Tải game** (chỉ làm một lần):

1. Mở Terminal bằng `Ctrl+Alt+T`.
2. Chạy hai lệnh sau:

   ```bash
   sudo apt install git
   git clone -b ant-colony-wars https://github.com/nddKhanh/Java_Private_2026.git ant-colony-wars
   ```

Nên cài thêm IntelliJ IDEA từ **App Center** hoặc từ [trang JetBrains](https://www.jetbrains.com/idea/download/) để viết code.

**Chạy game** (mỗi lần chơi):

1. Mở Terminal bằng `Ctrl+Alt+T`.
2. Chạy hai lệnh sau:

   ```bash
   cd ~/ant-colony-wars
   bash start.sh
   ```

3. Chờ Terminal in dòng `Game đã sẵn sàng` và để nguyên cửa sổ này; lần đầu có thể mất vài phút.

### Khi game đã sẵn sàng

- Trang offline, trang online và tệp `Main.java` tự mở.
  Máy chưa có IntelliJ thì cửa sổ vừa chạy game hỏi bạn muốn mở bằng gì.
- Nếu IntelliJ hỏi **Trust Project**, bấm đồng ý; nếu hỏi JDK, chọn **JDK 21**.
- Muốn tắt game thì bấm `Ctrl+C` trong cửa sổ đó hoặc đóng cửa sổ.

### Gặp lỗi khi chạy

| Lỗi | Cách sửa |
|---|---|
| Không tải được thư viện | Kiểm tra Internet hoặc đổi sang mạng khác rồi chạy lại |
| Tệp đang bị khóa | Đóng các cửa sổ game cũ rồi chạy lại |
| Tệp trong thư mục game tự biến mất | Phần mềm diệt virus đã xóa; khôi phục tệp trong phần mềm đó rồi chạy lại |
| Muốn đổi chương trình viết code | Chạy `.\start.bat --ide`, trên Ubuntu là `bash start.sh --ide` |

## Chơi offline

Chơi một mình hoặc cùng bạn bè chung mạng Wi-Fi, không cần Internet sau lần chạy đầu tiên.

1. Chạy game như trên.
2. Trên trang `localhost` vừa tự mở, bấm **Chơi màn hướng dẫn** (ô số 1).

   <img src="docs/images/readme-tutorial-button.png" width="320" alt="Nút Chơi màn hướng dẫn">

## Chơi online

1. Chạy game như trên và để nguyên cửa sổ đó.
2. Chuyển sang trang https://ant-colony-wars.duckdns.org vừa tự mở.
3. Nhập tên đăng nhập ở khung **Đăng ký** (ô số 1).
4. Nhập mật khẩu (ô số 2).
5. Bấm **Tạo tài khoản** (ô số 3).

   <img src="docs/images/readme-register.png" width="280" alt="Khung Đăng ký">

6. Bấm **Tạo trận** (ô số 1) để mở phòng mới.
   Muốn vào phòng của bạn bè thì bấm **Tìm trận** (ô số 2) thay cho bước này, rồi nhập mã trận bạn bè gửi.

   <img src="docs/images/ui-dashboard.png" width="560" alt="Tạo trận và Tìm trận">

Nếu trình duyệt hỏi quyền truy cập thiết bị hoặc mạng nội bộ, bấm cho phép.

## Vòng chơi

```
Sửa Main.java  →  Lưu (Ctrl+S)  →  Bấm ▶ Chạy trên trang  →  Xem quân làm  →  Đọc Kết quả chạy
```

File code để bắt đầu trò chơi: `student-bot-template/src/main/java/Main.java`.

<img src="docs/images/ui-tutorial.png" width="720" alt="Màn hướng dẫn">

Trong trận: ô số 1 là bước hướng dẫn và code mẫu, ô số 2 là nút **▶ Chạy**, ô số 4 là khung **Kết quả chạy**.

## Chơi gì?

| Chế độ | Mô tả |
|---|---|
| Màn hướng dẫn | 20 bước, từ tạo người thợ đầu tiên tới phá nhà chính địch |
| Đánh nhanh với bot | Một mình đấu một bot Dễ, Vừa hoặc Khó, không cần tài khoản |
| Phòng có bot | Tối đa 5 đội, thêm bot vào đội trống và mời bạn bè bằng mã trận |
| Trận nhiều người | Tối đa 10 đội, mỗi đội 5 người, chơi chung mạng Wi-Fi hoặc online |

Trong trận, nút **Hướng dẫn** ở góc trên liệt kê mọi lệnh kèm ví dụ.

## Tài liệu

- [Luật chơi và mọi lệnh](docs/GUIDE.md)
- [Tài liệu kỹ thuật](docs/README.md)

## Lời cảm ơn

Xin chân thành cảm ơn nhà tài trợ **anh Phạm Minh Khương** (HIT-15), Trưởng ban Đào tạo và Phát triển, đã đồng hành và hỗ trợ dự án.

Cảm ơn bạn **Trần Quang Tùng** (HIT-16), Leader lớp Python Private, đã tạo cảm hứng cho đề tài thú vị lần này.
