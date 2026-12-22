# Giả lập nhiều người chơi

`scripts/load-test.mjs` giả lập nhiều người chơi và đo độ trễ, băng thông.
Mỗi người giả mở một kết nối xem trận và định kỳ bấm Chạy như Desktop.
Mặc định mọi người đăng ký, đăng nhập rồi vào chung một trận; `--scene` cho mỗi người một màn riêng.

## Cách chạy

Luôn dùng server thử riêng với database trong bộ nhớ, vì script tạo tài khoản và để lại trận.

1. Build: `.\mvnw.cmd -pl game-server -am package`.
   Tắt game đang chạy trước khi build: ghi đè file jar làm hỏng server đang dùng file đó.
2. Chép `game-server/target/game-server-*-exec.jar` ra một thư mục tạm rồi chạy:

   ```
   java -Xmx768m -jar server.jar --server.port=18090 --server.address=127.0.0.1 --spring.datasource.url=jdbc:h2:mem:load
   ```

   Thêm `--game.online.enabled=true` để bật giới hạn số lần gọi như bản online.
3. Ở cửa sổ khác, trong thư mục game:

   ```
   node scripts/load-test.mjs --url http://127.0.0.1:18090 --players 50 --units 25 --seconds 40
   ```

| Tham số | Mặc định | Ý nghĩa |
|---|---|---|
| `--url` | `http://127.0.0.1:8080` | Server cần đo |
| `--players` | 50 | Số người, bản đồ mẫu chứa tối đa 50 |
| `--seconds` | 60 | Thời gian đo |
| `--units` | 0 | Số quân thêm cho mỗi đội, dùng 25 để giống giữa trận |
| `--speed` | 4 | Tốc độ trận, 1 đến 8 |
| `--every` | 8 | Số giây giữa hai lần bấm Chạy của một người |
| `--slow` | 0 | Số người ngừng nhận dữ liệu từ giữa buổi đo |
| `--scene` | `match` | `match` là chung một trận, `tutorial` là mỗi người một màn hướng dẫn, `bot` là mỗi người một trận với bot Khó |
| `--full` | tắt | Nhận trạng thái đầy đủ mỗi lần thay vì chỉ phần thay đổi |
| `--no-deflate` | tắt | Không nén, để bộ đệm của người chậm đầy nhanh |
| `--map` | `hang-hai-canh` | Tên bản đồ trong `game-web/src/maps/` |

Script không đo CPU và RAM của server; xem bằng Task Manager, `top` hoặc `/proc/<pid>`.

Đo trên VPS: chạy server thử ở cổng 18090 cạnh server thật với `-Xmx640m`, nối bằng `ssh -N -L 18091:127.0.0.1:18090`, rồi trỏ `--url` vào `http://127.0.0.1:18091`.
Kiểm không có ai đang chơi trước khi đo, và tắt server thử ngay sau khi đo.

## Kết quả trên VPS

EC2 `t3.small`, 2 CPU, 1,9 GB RAM; đo ngày 2026-12-17, server thử `-Xmx640m`, nối qua SSH, mỗi lần 35 giây.
Đường mạng từ máy đo tới VPS đi và về mất khoảng 45 ms, đã nằm trong các số đo độ trễ.
CPU tính cho cả máy, 200% là dùng hết 2 CPU.

### Chung một trận

Trang web chỉ nhận phần thay đổi.
Mọi cột có `--units 25`, tức khoảng 30 quân mỗi đội và 300 quân cả trận; 30 người là mỗi người 10 bot.
Tốc độ 4 trừ chỗ ghi khác.

| Trung vị, trừ chỗ ghi khác | 10 người | 30 người | 30 người, tốc độ 8 | 50 người | 50 người, tốc độ 8 |
|---|---|---|---|---|---|
| Khoảng cách hai lần bản đồ đổi | 250 ms | 246 ms | 134 ms (cần 125) | 246 ms | 136 ms (cần 125) |
| Đứng hình lâu nhất | 0,6 giây | 0,4 giây | 0,3 giây | 0,3 giây | 0,3 giây |
| Bấm Chạy → nhận trạng thái | 107 ms | 162 ms | 156 ms | 158 ms | 157 ms |
| Gửi lệnh → thấy trên trang mình | 56 ms | 95 ms | 94 ms | 91 ms | 93 ms |
| Gửi lệnh → thấy, p95 | 83 ms | 138 ms | 140 ms | 141 ms | 138 ms |
| Gửi lệnh → thấy, chậm nhất | 161 ms | 143 ms | 142 ms | 146 ms | 147 ms |
| Tải về mỗi người | 1 KB/giây | 1 KB/giây | 1 KB/giây | 1 KB/giây | 1 KB/giây |
| Server gửi ra, tổng | 0,1 Mbps | 0,3 Mbps | 0,3 Mbps | 0,5 Mbps | 0,6 Mbps |
| CPU trung bình | 26% | 34% | 31% | 36% | 49% |
| CPU đỉnh | 54% | 67% | 54% | 105% | 96% |
| RAM server thử, cao nhất | 342 MB | 536 MB | 647 MB | 865 MB | 871 MB |
| Đăng ký và đăng nhập cùng lúc | 2,4 giây | 2,8 giây | 2,6 giây | 4,2 giây | 4,2 giây |

Cùng 30 người nhưng nhận trạng thái đầy đủ (`--full`): 3,9 Mbps, CPU trung bình 52%, chậm nhất 275 ms.
50 người có 5 người mất sóng: những người còn lại đứng hình lâu nhất 0,4 giây, gửi lệnh đến khi thấy chậm nhất 237 ms.
Không ai bị rớt kết nối, trừ người cố ý ngừng nhận.
Các lần đo chạy nối tiếp trên cùng một server nên RAM cộng dồn.

### Trận dài

30 người chung một trận trong 30 phút, `--units 25`, tốc độ 4, đo ngày 2026-12-22 với bản `c442ca7`.
Cả trận có 334.047 lệnh được gửi, không lệnh nào bị từ chối khi nhận và không ai rớt kết nối; cuối trận còn 150 quân.
RAM của server thử lên 825 MB sau 3 phút đầu rồi đứng ở 832–839 MB tới hết trận, không tăng dần.
CPU của server thử khoảng 16–21% một nhân trong suốt trận.

### Qua tên miền thật

50 người, mỗi người một màn riêng, 30 giây, qua Caddy và HTTPS vào server thật.
Đo với bản `5df18c8`, khi server còn gửi trạng thái đầy đủ.

| | Trận với bot Khó | Màn hướng dẫn |
|---|---|---|
| Mở màn cùng lúc, trung vị | 715 ms | 304 ms |
| Khoảng cách hai lần bản đồ đổi, trung vị | 334 ms | không đo được |
| Bấm Chạy → nhận trạng thái, p95 | 173 ms | 165 ms |
| Gửi lệnh → thấy trên trang mình, p95 | 61 ms | 50 ms |
| CPU server game | 123% | 8% |
| RAM server game | 779 MB | 915 MB |
| CPU và RAM của Caddy | 2%, 49 MB | 2%, 50 MB |

Mở trang chủ lần đầu mất 0,53 giây, các lần sau khoảng 0,2 giây; tệp mã của trang nặng 417 KB và tải trong 0,44 giây.
Giới hạn số lần gọi tính theo địa chỉ thật của người chơi, kể cả khi người gọi tự đặt `X-Forwarded-For`.

## Kết quả trên máy phát triển

50 người, `--units 25`, tốc độ 4, server `-Xmx768m`.
Cột `bd0efe6` gửi tuần tự; cột còn lại là bản có hàng đợi gửi riêng cho từng người, đo ngày 2026-12-16.

| | `bd0efe6` | Hàng đợi riêng |
|---|---|---|
| Người nhận cuối chậm hơn người đầu, trung vị | 89 ms | 21 ms |
| Gửi lệnh → thấy trên trang mình, p95 | 25 ms | 6 ms |
| Mỗi bản tin trước khi nén | 57 KB | 36 KB |
| Tải về mỗi người | 33 KB/giây | 17 KB/giây |
| Server gửi ra, tổng | 13,5 Mbps | 7,2 Mbps |
| CPU server, trung vị | 0,62 nhân | 0,45 nhân |
| 1 người mất sóng (`--slow 1 --no-deflate`): đứng hình lâu nhất | 20,3 giây | 0,5 giây |
| 1 người mất sóng: lần bấm Chạy không nhận được trạng thái | 31 | 0 |
| 10 người mất sóng: đứng hình lâu nhất | chưa đo | 0,3 giây |
| 50 người đăng nhập cùng lúc, bật giới hạn online | 30 vào được | 50 vào được |

### Màn riêng và nhiều trận cùng lúc

Đo ngày 2026-12-17, server `-Xmx640m`, đang giữ sẵn 200 màn hướng dẫn và 200 trận với bot không ai xem.
Các trận chung có `--units 25`, tốc độ 4 trừ chỗ ghi khác.

| | 50 người, màn hướng dẫn | 50 người, trận với bot | 1 trận 25 người | 2 trận 25 người cùng lúc | 1 trận 50 người, tốc độ 8 |
|---|---|---|---|---|---|
| Khoảng cách hai lần bản đồ đổi, trung vị | không đo được | 271 ms | 250 ms | 250 ms | 125 ms |
| Gửi lệnh → thấy trên trang mình, p95 | 3 ms | 3 ms | 10 ms | 9 ms | 9 ms |
| Server gửi ra, tổng | dưới 0,1 Mbps | 0,1 Mbps | 3,2 Mbps | 6,4 Mbps | 11,7 Mbps |
| CPU server | 0,04 nhân | 0,26 nhân | 0,26 nhân | 0,43 nhân | 0,66 nhân |
| RAM server | 850 MB | 861 MB | 869 MB | 862 MB | 883 MB |

Không ai mất màn hay rớt kết nối.
400 màn không ai xem tốn gần 0 nhân CPU.
Người giả ở màn hướng dẫn không làm theo các bước, nên chưa phản ánh lúc mọi người đang chơi thật.

## Chưa đo

1. Trận chung nhiều người qua Caddy và HTTPS, vì cần tạo tài khoản trên server thật.
2. Trận dài hàng giờ: kích thước bản tin cuối trận, và CPU của `t3.small` khi hết lượng dùng tích lũy.
3. Độ mượt khi vẽ trên trình duyệt thật.
4. Mạng trễ và mất gói như Wi-Fi lớp học, và người rớt mạng nối lại giữa trận.
5. 50 người làm theo các bước của màn hướng dẫn.
