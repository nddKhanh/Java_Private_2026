<p align="center"><img src="docs/images/banner.png" alt="Ant Colony Wars" width="100%"></p>

# Ant Colony Wars

Bạn viết code Java, **đội quân trong game làm theo đúng code của bạn**.
Có hai cách chơi: **offline** trên máy của mình, hoặc **online** cùng mọi người tại https://ant-colony-wars.duckdns.org.

## Chơi offline

Chơi một mình hoặc cùng bạn bè chung mạng Wi-Fi, không cần Internet sau lần cài đầu tiên.

**Bước 1: Cài phần mềm** (máy Windows):
[Git](https://git-scm.com/), [JDK 21](https://adoptium.net/), [Node.js 22.18 trở lên](https://nodejs.org/) và một trình soạn thảo như IntelliJ IDEA.

**Bước 2: Tải game** bằng PowerShell:

```powershell
git clone -b ant-colony-wars https://github.com/nddKhanh/Java_Private_2026.git ant-colony-wars
cd ant-colony-wars
```

**Bước 3: Chạy game.**
Mở ba cửa sổ PowerShell trong thư mục vừa tải, mỗi cửa sổ chạy một lệnh và để nguyên trong lúc chơi:

```powershell
.\scripts\start-server.ps1
.\scripts\start-web.ps1
.\scripts\start-desktop.ps1
```

Khi cửa sổ thứ ba in `Desktop đã sẵn sàng`, mở `http://127.0.0.1:5173/` và bấm **Chơi màn hướng dẫn**.
Muốn tắt game thì bấm `Ctrl+C` trong từng cửa sổ.

## Chơi online

Không cần cài Java, Git hay Node.js; chỉ cần máy Windows và IntelliJ IDEA để viết code.

1. Mở https://ant-colony-wars.duckdns.org, bấm **Tải game cho Windows** rồi giải nén.
2. Chạy `Choi-online.bat` trong thư mục vừa giải nén.
   Cửa sổ Desktop mở ra và trình duyệt mở trang game; để nguyên cửa sổ Desktop trong lúc chơi.
3. Đăng ký tài khoản trên trang, rồi tạo hoặc tìm trận.
4. Mở thư mục `student-bot-template` bằng IntelliJ IDEA để viết code.
   Máy chưa có JDK thì IntelliJ sẽ đề nghị tải JDK 21; chọn đồng ý.

Đã clone repo theo cách offline thì không cần tải gói: chạy `.\scripts\start-desktop.ps1` rồi mở link trên.

## Vòng chơi

```
Sửa Main.java  →  Lưu (Ctrl+S)  →  Bấm ▶ Chạy trên trang  →  Xem quân làm  →  Đọc Kết quả chạy
```

Tệp cần sửa là `student-bot-template/src/main/java/Main.java`.

## Chơi gì?

| Chế độ | Mô tả |
|---|---|
| Màn hướng dẫn | 20 bước, từ tạo người thợ đầu tiên tới phá nhà chính địch |
| Đánh nhanh với bot | Một mình đấu một bot Dễ, Vừa hoặc Khó, không cần tài khoản |
| Phòng có bot | Tối đa 5 đội, thêm bot vào đội trống và mời bạn bè bằng mã trận |
| Trận nhiều người | Tối đa 10 đội, mỗi đội 5 người, chơi chung mạng Wi-Fi hoặc online |

Trong trận, nút **Hướng dẫn** ở góc trên liệt kê mọi lệnh kèm ví dụ.

## Hỏi nhanh

- **PowerShell không cho chạy script?** Chạy một lần `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` rồi mở lại cửa sổ.
- **Trang báo không kết nối được Desktop?** Kiểm tra cửa sổ Desktop (cửa sổ thứ ba, hoặc cửa sổ của `Choi-online.bat`) còn chạy.
- **Cổng 17321 đang bận?** Đã có một Desktop khác đang chạy, dùng luôn cửa sổ đó.
- **Lệnh bị từ chối thì sao?** Khung **Kết quả chạy** ghi ✗ kèm lý do; sửa code, lưu rồi chạy lại.
- **Chạy lại bị lặp lệnh cũ?** Bật **⚙ Cài đặt** → **Xóa code trong main sau khi chạy**.

## Tài liệu

- [Luật chơi và mọi lệnh](docs/GUIDE.md)
- [Tài liệu kỹ thuật](docs/README.md)

## Lời cảm ơn

Xin chân thành cảm ơn nhà tài trợ **anh Phạm Minh Khương** (HIT-15), Trưởng ban Đào tạo và Phát triển, đã đồng hành và hỗ trợ dự án.

Cảm ơn bạn **Trần Quang Tùng** (HIT-16), Leader lớp Python Private, đã tạo cảm hứng cho đề tài thú vị này.
