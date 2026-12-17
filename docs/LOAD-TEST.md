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
| `--no-deflate` | tắt | Không nén, để bộ đệm của người chậm đầy nhanh |
| `--map` | `hang-hai-canh` | Tên bản đồ trong `game-web/src/maps/` |

Script không đo CPU và RAM của server; xem bằng Task Manager, `top` hoặc `/proc/<pid>`.

Đo trên VPS: chạy server thử ở cổng 18090 cạnh server thật với `-Xmx640m`, nối bằng `ssh -N -L 18091:127.0.0.1:18090`, rồi trỏ `--url` vào `http://127.0.0.1:18091`.
Kiểm không có ai đang chơi trước khi đo, và tắt server thử ngay sau khi đo.

## Kết quả trên VPS

EC2 `t3.small`, 2 CPU, 1,9 GB RAM; đo ngày 2026-12-16 với bản `bd0efe6`, nối qua SSH, mỗi lần 35–40 giây.
Các cột "Giữa trận" có `--units 25`.
CPU tính cho cả máy, 200% là dùng hết 2 CPU.

| Trung vị, trừ chỗ ghi khác | 10 người | 30 người | 50 người | 30 người, giữa trận | 50 người, giữa trận | 50 người, giữa trận, tốc độ 8 |
|---|---|---|---|---|---|---|
| Khoảng cách hai lần bản đồ đổi | 251 ms | 248 ms | 246 ms | 243 ms | 232 ms | 229 ms (cần 125) |
| Người nhận cuối chậm hơn người đầu | 15 ms | 47 ms | 81 ms | 95 ms | 180 ms | 223 ms |
| Gửi lệnh → thấy trên trang mình | 55 ms | 94 ms | 94 ms | 138 ms | 218 ms | 243 ms |
| Gửi lệnh → thấy, p95 | 80 ms | 141 ms | 153 ms | 327 ms | 320 ms | 504 ms |
| Tải về mỗi người | 1 KB/giây | 2 KB/giây | 1 KB/giây | 29 KB/giây | 31 KB/giây | 33 KB/giây |
| Server gửi ra, tổng | 0,1 Mbps | 0,5 Mbps | 0,5 Mbps | 7,2 Mbps | 12,7 Mbps | 13,5 Mbps |
| CPU trung bình | 21% | 36% | 42% | 60% | 92% | 115% |
| CPU đỉnh | 74% | 55% | 80% | 94% | 141% | 169% |
| RAM server thử, cao nhất | 342 MB | 533 MB | 747 MB | 716 MB | 843 MB | 704 MB |
| Đăng ký và đăng nhập cùng lúc | 1,5 giây | 2,6 giây | 4,1 giây | 2,5 giây | 4,1 giây | 5,5 giây |

Không ai bị rớt kết nối.
Năm cột đầu chạy nối tiếp trên cùng một server nên RAM cộng dồn; cột cuối chạy trên server mới bật.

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

1. Bản có hàng đợi gửi riêng trên VPS, gồm cả tốc độ 8.
2. Đường thật qua Caddy và HTTPS, và địa chỉ người chơi mà Caddy chuyển vào.
3. Nhiều trận cùng lúc và 50 người ở màn riêng trên VPS.
4. Trận dài hàng giờ: RAM có tăng dần không, kích thước bản tin cuối trận.
5. Độ mượt khi vẽ trên trình duyệt thật.
6. Mạng trễ và mất gói như Wi-Fi lớp học, và người rớt mạng nối lại giữa trận.
