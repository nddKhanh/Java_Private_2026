<p align="center"><img src="docs/images/banner.png" alt="Ant Colony Wars" width="100%"></p>

# Ant Colony Wars

Bạn viết code Java, **đội quân trong game làm theo đúng code của bạn**.
Có hai cách chơi: **offline** trên máy của mình, hoặc **online** cùng mọi người tại https://ant-colony-wars.duckdns.org.

## Chơi offline

Chơi một mình hoặc cùng bạn bè chung mạng Wi-Fi, không cần Internet sau lần cài đầu tiên.

**Cài phần mềm** (máy Windows, chỉ làm một lần):

1. Cài [Git](https://git-scm.com/).
2. Cài [JDK 21](https://adoptium.net/).
3. Cài [Node.js 22.18 trở lên](https://nodejs.org/).
4. Cài [IntelliJ IDEA](https://www.jetbrains.com/idea/download/).
5. Đóng mọi cửa sổ PowerShell đang mở để Windows nhận phần mềm vừa cài.

**Tải game** (chỉ làm một lần):

1. Mở PowerShell mới ở thư mục muốn lưu game.
2. Chạy `git clone -b ant-colony-wars https://github.com/nddKhanh/Java_Private_2026.git ant-colony-wars`.

**Chạy game** (mỗi lần chơi):

1. Mở cửa sổ PowerShell thứ nhất trong thư mục `ant-colony-wars`.
2. Chạy `powershell -ExecutionPolicy Bypass -File .\scripts\start-server.ps1` và để nguyên cửa sổ này.
3. Mở cửa sổ PowerShell thứ hai trong thư mục `ant-colony-wars`.
4. Chạy `powershell -ExecutionPolicy Bypass -File .\scripts\start-web.ps1` và để nguyên cửa sổ này.
5. Mở cửa sổ PowerShell thứ ba trong thư mục `ant-colony-wars`.
6. Chạy `powershell -ExecutionPolicy Bypass -File .\scripts\start-desktop.ps1` và để nguyên cửa sổ này.
7. Chờ cửa sổ thứ ba in dòng sau:

   ```
   Desktop đã sẵn sàng tại 127.0.0.1:17321.
   ```

8. Mở trình duyệt vào `http://localhost:5173/`.
9. Bấm **Chơi màn hướng dẫn** (ô số 1).

   <img src="docs/images/readme-tutorial-button.png" width="320" alt="Nút Chơi màn hướng dẫn">

10. Mở IntelliJ IDEA.
11. Chọn **File → Open**.
12. Chọn thư mục `ant-colony-wars\student-bot-template` rồi bấm **OK**.

Muốn tắt game thì bấm `Ctrl+C` trong từng cửa sổ PowerShell.

**Gặp lỗi khi chạy:**

| Lỗi | Cách sửa |
|---|---|
| `running scripts is disabled on this system` | Chạy đúng lệnh ở trên, có đủ phần `powershell -ExecutionPolicy Bypass -File` |
| `npm` hoặc `java` `is not recognized` | Đóng hết cửa sổ PowerShell (và IntelliJ, VS Code nếu chạy lệnh trong đó) rồi mở lại. Vẫn lỗi thì khởi động lại máy, sau đó cài lại Node.js hoặc JDK 21 và giữ nguyên lựa chọn **Add to PATH** |
| `Unknown command: "pm"` | Chạy `git pull` trong thư mục `ant-colony-wars` để lấy script mới rồi chạy lại |

## Chơi online

Không cần cài Java, Git hay Node.js.

**Cài phần mềm** (chỉ làm một lần):

1. Cài [IntelliJ IDEA](https://www.jetbrains.com/idea/download/).

**Tải game** (chỉ làm một lần):

1. Mở trình duyệt vào https://ant-colony-wars.duckdns.org.
2. Bấm **Tải game cho Windows** (ô số 1).

   <img src="docs/images/readme-download.png" width="320" alt="Nút Tải game cho Windows">

3. Giải nén tệp `ant-colony-wars-windows.zip` vừa tải.

**Chạy game** (mỗi lần chơi):

1. Mở thư mục `ant-colony-wars` vừa giải nén.
2. Nhấp đúp `Choi-online.bat`.
3. Nếu Windows hiện **Windows protected your PC**, bấm **More info**.
4. Bấm **Run anyway**.
5. Chờ cửa sổ đen in dòng sau và để nguyên cửa sổ này:

   ```
   Desktop đã sẵn sàng tại 127.0.0.1:17321.
   ```

6. Trên trang https://ant-colony-wars.duckdns.org vừa tự mở, nhập tên đăng nhập ở khung **Đăng ký** (ô số 1).
7. Nhập mật khẩu (ô số 2).
8. Bấm **Tạo tài khoản** (ô số 3).

   <img src="docs/images/readme-register.png" width="280" alt="Khung Đăng ký">

9. Bấm **Tạo trận** (ô số 1) để mở phòng mới.
   Muốn vào phòng của bạn bè thì bấm **Tìm trận** (ô số 2) thay cho bước này, rồi nhập mã trận bạn bè gửi.

   <img src="docs/images/ui-dashboard.png" width="560" alt="Tạo trận và Tìm trận">

10. Mở IntelliJ IDEA.
11. Chọn **File → Open**.
12. Chọn thư mục `student-bot-template` trong thư mục `ant-colony-wars` vừa giải nén rồi bấm **OK**.
13. Nếu IntelliJ hỏi JDK, chọn tải **JDK 21**.

Muốn tắt game thì đóng cửa sổ đen.

Đã tải game theo cách offline thì không cần tải gói zip, thay bằng các bước:

1. Mở cửa sổ PowerShell trong thư mục `ant-colony-wars`.
2. Chạy `powershell -ExecutionPolicy Bypass -File .\scripts\start-desktop.ps1` và để nguyên cửa sổ này.
3. Chờ cửa sổ in dòng `Desktop đã sẵn sàng tại 127.0.0.1:17321.`
4. Mở trình duyệt vào https://ant-colony-wars.duckdns.org.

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
