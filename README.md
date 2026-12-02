# Ant Colony Wars

Ant Colony Wars là trò chơi học lập trình Java: bạn viết code điều khiển một đội quân, còn trận đấu hiện trên bản đồ trong trình duyệt.
Màn hướng dẫn dẫn bạn qua 17 bước, từ tạo người thợ đầu tiên tới phá nhà chính của phe địch.
Màn chơi trên một máy, không cần tài khoản và không cần Internet sau lần cài đầu tiên.

## Cần cài trước

- Windows có PowerShell.
- [Git](https://git-scm.com/).
- JDK 21, ví dụ [Eclipse Temurin](https://adoptium.net/).
- [Node.js](https://nodejs.org/) 22.18 trở lên.
- IntelliJ IDEA hoặc trình soạn thảo bất kỳ để sửa tệp Java.

Lần chạy đầu cần Internet để tải thư viện; từ lần sau chơi offline được.

## Tải trò chơi

```powershell
git clone -b game https://github.com/nddKhanh/Java_Private_2026.git ant-colony-wars
cd ant-colony-wars
```

## Chơi màn hướng dẫn

1. Mở ba cửa sổ PowerShell trong thư mục `ant-colony-wars` vừa tải về, mỗi cửa sổ chạy một lệnh dưới đây và để nguyên trong lúc chơi:

   ```powershell
   .\scripts\start-server.ps1
   .\scripts\start-web.ps1
   .\scripts\start-desktop.ps1
   ```

2. Chờ cửa sổ thứ ba in dòng `Desktop đã sẵn sàng`.
3. Mở `http://127.0.0.1:5173/` trong trình duyệt rồi bấm **Chơi màn hướng dẫn**.
4. Mở tệp `student-bot-template/src/main/java/Main.java` bằng IntelliJ hoặc trình soạn thảo.
5. Ở mỗi bước, đọc lời dẫn ở cột trái, chép code mẫu vào hàm `main`, lưu tệp rồi bấm **▶ Chạy** trên trang.
6. Khung **Kết quả chạy** dưới bản đồ ghi mỗi lệnh một dòng: ✓ là lệnh đã chạy, ✗ là lệnh bị từ chối kèm lý do.

Mẹo:

- Nút **Hướng dẫn** ở góc trên liệt kê mọi lệnh, kèm ví dụ.
- **Thử lại bước này** đưa trận về đầu bước đang chơi.
- Tải lại trang vẫn giữ màn đang chơi; muốn chơi lại từ đầu thì bấm **Chơi lại từ đầu** khi xong màn.
- **⚙ Cài đặt** của khung Kết quả chạy có tùy chọn tự xóa code trong `main` sau mỗi lần chạy, để lần sau không gửi lại lệnh cũ.

## Tắt trò chơi

Bấm `Ctrl+C` trong từng cửa sổ PowerShell.

## Khi gặp lỗi

- PowerShell báo không cho chạy script: chạy một lần `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` rồi mở lại cửa sổ.
- Trang báo không kết nối được Desktop: kiểm tra cửa sổ thứ ba còn chạy và đã in `Desktop đã sẵn sàng`.
- Desktop báo cổng 17321 đang bận: đã có một Desktop khác đang chạy, dùng luôn cửa sổ đó.
- Khung Kết quả chạy báo lỗi biên dịch: đọc dòng lỗi, sửa `Main.java`, lưu rồi bấm **▶ Chạy** lại.

## Tài liệu khác

- [`docs/GUIDE.md`](docs/GUIDE.md): các lệnh, loại quân, công trình và luật chơi.
- [`docs/README.md`](docs/README.md): tài liệu kỹ thuật đầy đủ cho người phát triển.
