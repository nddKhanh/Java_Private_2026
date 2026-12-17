# Tiến độ dự án

## 2026-12-17 — Chơi đông người

- **Trạng thái:** `IMPLEMENTED`; Maven 154 test, `npm test` 73/73 và build web đạt; bản online chạy `9cca513`.
- **Đã đạt:** 30 người, mỗi người 10 bot, trên server thử ở VPS: từ lúc gửi lệnh đến khi thấy trên màn hình chậm nhất 143 ms, server gửi ra 0,3 Mbps.
- **Đã đạt:** 50 người ở tốc độ 8: chậm nhất 147 ms, CPU trung bình 49% trên tổng 200%.
- **Đã đạt:** Server chỉ giữ trận đang chơi và tự xóa trận cũ.
- **Bằng chứng:** Số đo ở `LOAD-TEST.md`; 515 bản tin ghép từ phần thay đổi giống hệt bản đầy đủ; deploy tự động đạt sau mỗi lần push.
- **Chưa kiểm chứng:** Trận dài hàng giờ, Wi-Fi yếu, trận chung đông người qua HTTPS và nút Chạy trên bản online.

## 2026-12-14 — Bản online và CI/CD

- **Trạng thái:** `IMPLEMENTED`; server chạy trên VPS sau Caddy, workflow CI và deploy đã viết.
- **Đã đạt:** https://ant-colony-wars.duckdns.org trả trang game qua HTTPS, `http://` chuyển sang `https://`.
- **Bằng chứng:** Deploy tay jar `exec` và `dist` lên VPS: service khởi động sau khoảng 10 giây, dùng khoảng 640 MB RAM; user `deploy` đăng nhập bằng key của GitHub secret.
- **Bằng chứng:** CI trên PR đạt.
- **Chưa kiểm chứng:** Lần chạy đầu của deploy; đăng nhập, vào trận và nút Chạy trên bản online.

## 2026-12-03 — Đánh với bot

- **Trạng thái:** `IMPLEMENTED`; Maven 155 test, `npm test` 73/73 và build web đạt.
- **Đã đạt:** Trận một mình và phòng có bot, ba mức khó, bản đồ 2–5 đội, đội thua thành khán giả.
- **Đã đạt:** Mỏ ẩn trong bóng tối, khai thác tự động, xe nỏ bắn lan, quân đi qua mỏ.
- **Bằng chứng:** 36 trận bot đấu bot, 35 trận phân thắng bại và bên mạnh hơn thắng 32; chạy code Java thật qua Desktop trong trận với bot; thử phòng có bot, thua trận và khởi động lại server bằng WebSocket thật.
- **Đã đạt:** Giai đoạn sụp đổ 300 nhịp sau khi hết mỏ; bot gom quân ở vùng tập kết rồi cùng xung phong, thợ xuất trận khi quân không tới được nhà địch.
- **Bằng chứng:** Bot Khó đấu nhau trên 9 bản đồ: 51/54 trận phân thắng bại trong 10.000 nhịp, trước khi sửa là 8/18.
- **Chưa kiểm chứng:** Chơi hết một trận nhiều đội trên trình duyệt; độ mượt khi có hàng trăm quân; giai đoạn sụp đổ trên trình duyệt.

## 2026-12-02 — Đuốc, địa lôi kết liễu và bản đồ hang 100×100

- **Trạng thái:** `IMPLEMENTED`; Maven 158 test, `npm test` 73/73 và `tsc` đạt.
- **Đã đạt:** Công trình Đuốc soi 10 ô, có hào quang; tháp canh soi 12 ô, nhà chính 10 ô; vách hang luôn tối.
- **Đã đạt:** Địa lôi giết ngay lính đi bộ và có hoạt ảnh nổ thấy được cả với mìn ẩn; kiếm sĩ đánh ô chéo.
- **Đã đạt:** Màn hướng dẫn 19 bước, có bước Cắm đuốc, Tập hợp đội xung kích và Xung phong.
- **Đã đạt:** Bản đồ Hang tự do và Hang đồng minh 100×100 cho 10 đội; kịch bản nhận nhiều phe; phòng chờ xếp đội theo số.
- **Đã đạt:** Bỏ nút Nhật ký lệnh.
- **Bằng chứng:**
  - `GameEngineTorchTest` và `GameEngineMineTest` kiểm luật đuốc, mìn và tầm đánh chéo.
  - `TutorialExamplesTest` chạy code mẫu hết màn và kiểm cả đội xung kích chết vì mìn.
  - `MapScriptParserTest` nạp hai bản đồ 100×100 với đúng 10 và 5 phe.
  - `LobbyTeamOrderTest` kiểm phòng chờ xếp đội theo số.
- **Chưa kiểm chứng:**
  - Chưa xem trên trình duyệt: hào quang đuốc, hoạt ảnh nổ và hai bước mới.
  - `docs/images/ui-arena.png` chưa chụp lại.

## 2026-12-02 — Màn hướng dẫn cho người mới (B-08)

- **Trạng thái:** `IMPLEMENTED`, test server, SDK, Desktop và web đạt.
- **Đã đạt:** Màn 17 bước chơi trên một máy, không cần tài khoản: lời dẫn, code mẫu, mục tiêu đọc từ bản đồ, gợi ý chỉ chỗ địch còn sót, thử lại bước và đợt địch do kịch bản điều khiển.
- **Đã đạt:** SDK nhận hướng bằng chữ, `Main.java` mẫu import sẵn thư viện thường dùng, khung Kết quả chạy ghi từng lệnh kèm tên quân.
- **Đã đạt:** Đạn mỗi nhịp bay 3 ô; nhật ký lệnh có 50 dòng gần nhất khi mở trang muộn; README chỉ hướng dẫn clone repo và chơi offline; `GUIDE.md` có banner, ảnh màn hướng dẫn và khung Kết quả chạy.
- **Bằng chứng:** `TutorialPlaythroughTest` cho máy tự chơi hết màn; `TutorialExamplesTest` chép nguyên code mẫu từng bước tới hết màn mà không có lệnh bị từ chối ngoài ý muốn; `GameEngineAttackTest` kiểm đạn bay nhiều ô mỗi nhịp, `MatchCoordinatorTest` kiểm nhật ký giữ 50 dòng; `npm test` và `tsc` đạt.
- **Bằng chứng:** `capture-guide-images.mjs` chụp ảnh màn hướng dẫn sau khi Desktop chạy code mẫu bước 2.
- **Bằng chứng:** Chạy thật code mẫu cả 17 bước qua web và Desktop; mũi tên bay thẳng, dòng lặp gộp `×n`, đợt địch dừng sau 2 lần hạ quân.
- **Chưa kiểm chứng:** Chơi lại trên trình duyệt sau khi đổi đợt địch và tăng tốc đạn; code mẫu bước truy lùng mới chỉ được biên dịch, chưa chạy trong trận; mũi tên bay chéo.
- **Tiếp theo:** Chủ dự án tự xem tay các mục còn lại của BACKLOG B; phác thảo màn đấu với bot.

## 2026-12-01 — Chạy code từ web qua Desktop chạy ngầm

- **Trạng thái:** `VERIFIED` bằng `mvnw install`, test web, production build và Edge headless trên server thật.
- **Đã đạt:** Người chơi viết `Main.java` trong IDE, bấm **Chạy** trên web; Desktop không giao diện biên dịch, chạy bằng session token của trang web và trả lỗi về bảng **Kết quả chạy**.
- **Đã đạt:** Bỏ Desktop Code Studio, pairing key, token điều khiển riêng và `Submit`; migration V7 xóa hai cột pairing.
- **Chưa kiểm chứng:** Trang mở bằng IP mạng LAN gọi Desktop qua preflight Private Network Access của Chrome; app-image `package-desktop.ps1` chưa đóng gói lại.

## 2026-11-30 — Đồ họa đợt 3: chuyển động trên bản đồ (B-06)

- **Trạng thái:** `IMPLEMENTED`; đã kiểm bằng `mvnw test`, test web, production build và Edge headless trên server thật, còn vài mục chờ người dùng xem tay.
- **Đã đạt:** Viewer giữ đối tượng theo id, quân và đạn trượt 250 ms, trúng đòn nháy đỏ kèm số HP mất, quân và công trình vỡ mảnh, HQ để lại tàn tích.
- **Bằng chứng:** `WinningScenario` kết thúc FINISHED, BLUE thắng ở revision 154; khoảng 60 khung hình/giây khi trận chạy và 60,2 khi phóng to; ảnh phóng to 299% cho thấy quân dịch dần trong một nhịp, `hq-mage` nháy đỏ "-1", vỡ mảnh rồi thành tàn tích; không có lỗi console.
- **Chưa kiểm chứng:** Đạn bay xa (bot demo chỉ đánh ô kề), ẩn tab rồi quay lại, bản đồ 50×50 đông quân.

## 2026-11-30 — Đồ họa đợt 2: nhật ký lệnh có màu (B-06)

- **Trạng thái:** `VERIFIED` bằng `mvnw test`, `npm test`, production build và ảnh chụp Edge headless trên server thật.
- **Đã đạt:** Nhật ký web hiện tiếng Việt với biểu tượng và màu theo loại lệnh, giữ 50 dòng có cuộn, lọc "Chỉ đội tôi" và "Chỉ lỗi", bấm dòng đội mình để chọn bot.
- **Đã đạt:** Console Desktop là danh sách dòng có màu, sao chép được; lỗi biên dịch thường gặp có câu giải thích tiếng Việt.
- **Bằng chứng:** Trận 12×12 hai tài khoản: đủ dòng Đi, Đứng yên, Xây, Tạo quân và lệnh bị từ chối màu cam; "Chỉ đội tôi" còn 6/8 dòng, "Chỉ lỗi" còn 3/9; bấm dòng `blue-scout` mở hàng chờ của nó, dòng đội đối thủ không bấm được.
- **Chưa kiểm chứng:** Chưa chụp ảnh console Desktop có màu, mới có unit test cho quy tắc phân loại.

## 2026-11-28 — Phóng to bản đồ và HP tối đa từ server

- **Trạng thái:** `VERIFIED` bằng `mvnw test`, `npm test`, production build và ảnh chụp Edge headless trên server thật.
- **Đã đạt:** Lăn chuột, nút và phím phóng to quanh vị trí chuột; kéo để di chuyển; tọa độ nằm trên camera riêng nên không phóng theo.
- **Đã đạt:** `maxHp` đi từ `game-rules.yml` vào Unit, HQ và Building, giữ nguyên khi bị đánh và khi lưu, khôi phục snapshot.
- **Bằng chứng:** Mục Lực lượng hiện `3/3 HP`; ảnh phóng to 516% trên `match-default` và 301% trên 12×12; server mở bản sao DB cũ không lỗi, các trận cũ bắt đầu lại từ revision 0.
- **Chưa kiểm chứng:** Chưa thử phóng to bằng hai ngón trên màn hình cảm ứng; chưa đo tốc độ khung hình khi phóng to bản đồ 50×50 nhiều quân trên máy yếu.

## 2026-11-28 — Đồ họa đợt 1 (B-06)

- **Trạng thái:** `VERIFIED` bằng `npm test`, production build và ảnh chụp Edge headless trên server thật.
- **Đã đạt:** Font, model SVG và mọi tài nguyên đồ họa nằm trong repo; build đưa font vào `dist/assets`.
- **Đã đạt:** Bản đồ có tọa độ, lưới mỗi 5 ô, vùng HQ, thanh máu và đèn trạng thái bot; nhãn web đã Việt hóa.
- **Bằng chứng:** Ảnh trận 12×12, 50×50 và `match-default` hiện đủ model, tọa độ và bảng bên phải; `WinningScenario` kết thúc FINISHED, BLUE thắng ở revision 154 khi viewer mới đang mở.
- **Chưa kiểm chứng:** Chưa nhìn thấy đèn xanh và cam trên ảnh chụp, mới có unit test cho quy tắc màu; thang máu lấy HP cao nhất đã thấy của mỗi loại vì server chưa gửi HP tối đa.

## 2026-11-27 — Hàng chờ lệnh cho từng bot

- **Trạng thái:** `VERIFIED` bằng test tự động, production build, bot mẫu trên server thật và Chrome chạy ẩn.
- **Đã đạt:** Mỗi bot chạy một lệnh mỗi nhịp 250 ms từ hàng chờ riêng; Run chỉ nối lệnh; lệnh lỗi bỏ phần còn lại của cùng bot trong cùng lần gửi.
- **Đã đạt:** Giới hạn 40 lệnh chờ mỗi bot và 256 lệnh mỗi lần gửi; hàng chờ được xóa khi trận kết thúc.
- **Đã đạt:** Viewer hiện và xóa hàng chờ của bot được chọn, tô màu cam lệnh bị từ chối, hiện đúng kho đội mình và vẽ lại bản đồ khi đổi trận.
- **Bằng chứng:** `mvnw test`, `npm test` và `npm run build` hoàn tất với exit code 0; `WinningScenario` cho BLUE thắng ở revision 154; người dùng chạy chương trình khai thác, xây, xuất quân, tấn công và thắng trên viewer.
- **Chưa kiểm chứng:** Hàng chờ không giữ qua lần khởi động lại server; chưa thử nhiều máy cùng gửi lệnh cho một bot.

## 2026-11-27 — Thông số tập trung, vị trí HQ và ẩn kho đối thủ

- **Trạng thái:** `VERIFIED` bằng test tự động, production build và chạy bot mẫu trên server thật.
- **Đã đạt:** Mọi thông số cân bằng nằm trong `game-rules.yml`, mỗi biến có chú thích; giá trị giữ như trước.
- **Đã đạt:** HQ tự đặt ở góc và dọc mép bản đồ cho profile lẫn map script bỏ trống `headquarters`; quân thợ khởi đầu ở ô ngẫu nhiên sát HQ.
- **Đã đạt:** `STATE_UPDATED` chỉ chứa kho gỗ và thịt của đội người xem; vị trí và HP mọi đội vẫn hiển thị.
- **Bằng chứng:** `mvnw test`, `npm test` và `npm run build` hoàn tất với exit code 0; `WinningScenario` cho BLUE thắng ở revision 154; state đọc bằng token BLUE không có kho của CYAN và GREEN.
- **Chưa kiểm chứng:** Chưa xem trực quan vị trí HQ và quân thợ mới trên trình duyệt.

## 2026-11-27 — Viewer hình người và lực lượng theo đội

- **Trạng thái:** `VERIFIED` bằng `npm test`, production build và Maven test của server.
- **Đã đạt:** HQ nằm đúng giữa ô; HQ, công trình, mỏ và đạn co theo kích thước ô; nhãn ID hiện khi rê chuột nếu ô nhỏ.
- **Đã đạt:** WORKER, MELEE và RANGED vẽ thành hình người cầm cuốc, kiếm hoặc cung; SIEGE giữ hình xe 2×2.
- **Đã đạt:** Mục Lực lượng chỉ hiện đội của người xem.
- **Đã đạt:** Trận tạo trên web được dựng lại từ map script khi bản lưu theo luật cũ không đọc được; trận không còn hợp lệ bị bỏ qua thay vì làm server dừng.
- **Chưa kiểm chứng:** Chưa xem trực quan bản đồ 50×50 sau khi sửa; server vẫn gửi thông tin mọi đội.

## 2026-11-27 — Gỗ, thịt và gói khởi tạo đội

- **Trạng thái:** `VERIFIED` bằng test tự động, production build và chạy bot mẫu trên server thật.
- **Đã đạt:** Tài nguyên tách thành gỗ và thịt; quân tốn thịt, công trình tốn gỗ, SIEGE tốn cả hai; mỗi đội khởi đầu 100 gỗ và 100 thịt.
- **Đã đạt:** Gói khởi tạo đặt quân thợ, mỏ gỗ, mỏ thịt và công trình mặc định quanh mỗi HQ, áp dụng cho profile lẫn map script.
- **Đã đạt:** Bản đồ mặc định 50×50; map script cho phép tới 50x50; snapshot cũ khác bản đồ hoặc phiên bản luật được bỏ để trận bắt đầu mới.
- **Đã đạt:** Viewer hiện gỗ và thịt của từng đội và tô màu riêng cho từng loại mỏ.
- **Bằng chứng:** `mvnw -q test`, `npm test` và `npm run build` hoàn tất với exit code 0; `WinningScenario`, `ReinforcementBot` và `ResourceBuilderBot` chạy thành công.
- **Chưa kiểm chứng:** Chưa xem trực quan bản đồ 50×50 trên trình duyệt; các nhãn tối thiểu có thể chồng nhau khi ô nhỏ.

## 2026-11-27 — Giá quân, xây trên mỏ và đạn xuyên

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** Spawn trừ tài nguyên theo loại quân, mặc định WORKER 1, MELEE 2, RANGED 3, SIEGE 5.
- **Đã đạt:** Không xây được công trình lên điểm tài nguyên.
- **Đã đạt:** Đạn đi từng ô ngang hoặc dọc nên không lọt khe chéo; quân địch bước vào ô có đạn thì bị trúng.
- **Bằng chứng:** `mvnw -q test` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa xem trực quan đường đạn mới trên trình duyệt; bản đồ mặc định chỉ có một điểm tài nguyên 10 đơn vị cho 10 đội.

## 2026-11-27 — Giới hạn batch theo profile

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** Giới hạn tổng lệnh của batch tính theo số quân tối đa và số công trình của đội nhân hạn mức hành động, thay cho con số cố định 256.
- **Đã đạt:** WebSocket nhận message tới 1 MB nên batch lớn hợp lệ không bị đóng kết nối.
- **Bằng chứng:** `GameWebSocketIntegrationTest` gửi batch 300 lệnh và 2000 lệnh; `mvnw -q test` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa load test nhiều trận gửi đồng thời; handler vẫn dùng một khóa chung cho mọi trận.

## 2026-11-27 — Một cập nhật state cho mỗi batch

- **Trạng thái:** `VERIFIED` bằng test tự động và production build.
- **Đã đạt:** Mỗi batch phát một `STATE_UPDATED` kèm danh sách `events` theo thứ tự; viewer thêm đủ các event vào log.
- **Bằng chứng:** `mvnw -q test`, `npm test` và `npm run build` trong `game-web` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa xem trực quan log lệnh trên trình duyệt với batch nhiều lệnh.

## 2026-11-27 — Giới hạn ID lệnh trong snapshot

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** Snapshot chỉ giữ 1024 ID lệnh gần nhất để chống trùng và không lưu ID của tick mô phỏng.
- **Bằng chứng:** `mvnw -q -pl game-core,game-server -am test` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa đo kích thước snapshot trong trận dài thật; lệnh gửi lại sau hơn 1024 lệnh mới hơn không còn bị coi là trùng.

## 2026-11-25 — Token điều khiển Desktop

- **Trạng thái:** `VERIFIED` bằng test tự động và production build.
- **Đã đạt:** Desktop đăng nhập khi Pair, chỉ gửi mật khẩu tới server khớp pairing key và nhận token điều khiển riêng cho đội của tài khoản.
- **Đã đạt:** Token điều khiển chỉ dùng trong trận đó, được thay mới ở mỗi lần Pair; tài khoản chưa vào trận nhận `NOT_IN_MATCH`.
- **Đã đạt:** Project IntelliJ dùng `USERNAME`/`PASSWORD` trong `.env` thay cho `TEAM_ID`.
- **Bằng chứng:** `mvnw -q -pl game-server,game-desktop,student-bot-template -am test` và `npm run build` trong `game-web` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa chạy luồng IntelliJ → Desktop → server bằng GUI thật trên trận tạo từ web.

## 2026-11-21 — Backlog update_fix_v2_part5

- **Trạng thái:** `DOING`.
- **Đã đạt:** Lobby chỉ trả token đội hiện tại; pairing không trả token; WebSocket của lobby dùng session membership. Reconnect phân biệt rời chủ động với đứt kết nối. Map script chia đúng hai phe mặc định và cho phép khai báo phe. Thành viên có thể vào lại trận đang chạy. Batch đầu vào giới hạn 256 command. Batch snapshot/event được persist một lần trong transaction. State RAM chỉ commit sau persist thành công. Socket close đánh thức Java client. Sửa quota/API lỗi thời.
- **Bằng chứng:** `LobbyFlowIntegrationTest`, `MatchCoordinatorTest`, `GameWebSocketIntegrationTest` pass; frontend `npm test` (2 tests) và production build pass. Commit `c43c94b` và `ba2fb94` đã push lên `develop`.
- **Chưa kiểm chứng:** Chưa áp dụng queue capacity để tạo backpressure, bỏ khóa handler toàn cục (đã giữ serialization để bảo toàn thứ tự), giới hạn bytes WebSocket, hay load test. Chưa có browser visual sign-off. Kiểm thử thủ công được bỏ qua theo yêu cầu.

Chỉ ghi kết quả đã đạt được và bằng chứng kiểm tra được.
Không dùng kế hoạch dự kiến như một kết quả đã hoàn thành.

## 2026-11-14 — Sửa Update V2 phần 4

- **Trạng thái:** `VERIFIED` bằng test tự động và production build.
- **Đã đạt:** IntelliJ truyền `TEAM_ID`; Desktop ánh xạ đúng token đội và từ chối ID thiếu hoặc không tồn tại trước khi chạy bot.
- **Đã đạt:** API spawn cũ không có nguồn báo lỗi tại client mà không gửi command; API có `sourceId` tiếp tục hoạt động.
- **Đã đạt:** ID unit, HQ và building nằm trong badge phủ biểu tượng, có rút gọn và hover hiện đầy đủ.
- **Bằng chứng:** Maven reactor test, `npm test` và `npm run build` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa chạy E2E bằng GUI IntelliJ/Desktop thật và chưa kiểm tra trực quan bản đồ đông đối tượng ở nhiều kích thước.

## 2026-11-14 — Sửa Update V2 phần 2

- **Trạng thái:** `VERIFIED` bằng test tự động và production build.
- **Đã đạt:** Atomic và Partial xử lý nhất quán lỗi chuyển đổi command lẫn lỗi luật chơi theo đúng thứ tự batch.
- **Đã đạt:** Giới hạn hành động được tính độc lập cho unit và công trình sản xuất; spawn tính cho công trình nguồn.
- **Đã đạt:** Projectile bỏ qua mọi đối tượng cùng phe, kể cả đội đồng minh khác, rồi tiếp tục đường Bresenham cố định đến va chạm địch.
- **Đã đạt:** Console IntelliJ nhận lỗi có số lệnh, ID chủ thể, hành động và nguyên nhân; viewer phân biệt silhouette và hiển thị ID thực tế.
- **Bằng chứng:** Toàn bộ Maven reactor test và `npm run build` trong `game-web` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa thao tác bằng IntelliJ GUI thật và chưa kiểm tra trực quan bản đồ đông đối tượng trên trình duyệt.

## 2026-11-14 — Sửa hợp đồng Update V2

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** API học viên đúng bộ lệnh ngắn; spawn lấy nguồn từ công trình đã chọn và áp đúng luật HQ/BARRACKS/TOWER/WALL.
- **Đã đạt:** Batch chỉ được gửi sau khi chương trình Java kết thúc bình thường; exception hoặc Stop bỏ batch chưa gửi.
- **Đã đạt:** Một lần Run trong IntelliJ chờ Desktop compile, chạy và trả log hoặc lỗi server về đúng console gọi.
- **Đã đạt:** Projectile đi theo đường Bresenham cố định, va chạm đối tượng đầu tiên; TOWER có cooldown một giây.
- **Bằng chứng:** Test Maven bao phủ các hợp đồng trên; frontend production build xác nhận schema projectile vẫn tương thích.
- **Chưa kiểm chứng:** Chưa thao tác trực quan bằng nút Run trong IntelliJ thật hoặc quan sát animation đường đạn trên trình duyệt.

## 2026-11-14 — P2 công trình và đường đạn cố định

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** SPAWN nhận ID nguồn sản xuất; HQ chỉ tạo WORKER và BARRACKS chỉ tạo MELEE, RANGED hoặc SIEGE.
- **Đã đạt:** Projectile giữ tọa độ đích tại thời điểm bắn, đi thẳng theo Bresenham và có thể trượt khi mục tiêu di chuyển.
- **Đã đạt:** Công trình chặn đạn, giảm HP, biến mất ở HP 0; TOWER tự bắn trong phạm vi 5 ô với cooldown một giây.
- **Bằng chứng:** `mvnw -q test` và `npm run build` trong `game-web` đều hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan đường đạn chéo, tower và animation phá hủy công trình trên trình duyệt thật.

## 2026-11-14 — P1 IntelliJ và API bot rút gọn

- **Trạng thái:** `VERIFIED` bằng test tự động.
- **Đã đạt:** Thêm project mẫu IntelliJ với `.env`, `Main.main(Bot)` và lớp `Submit` gửi source tới Desktop qua loopback.
- **Đã đạt:** Desktop tự điền pairing key, chọn Atomic/Partial, biên dịch và chạy source; game server không nhận source hoặc class Java.
- **Đã đạt:** API ngắn gồm `select`, `go`, `hit`, `mine`, `build`, `spawn`, `stay` và `state`; API đầy đủ cũ vẫn hoạt động.
- **Bằng chứng:** `mvnw -q -pl student-bot-template,game-desktop -am test` hoàn tất với exit code 0.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan thao tác Run `Submit` trong IntelliJ với app-image Desktop đã đóng gói.
- **Tiếp theo:** Kiểm thử trực quan P2 trên viewer và cân bằng tốc độ bắn nếu cần.

## 2026-11-14 — P0 batch và kiểm tra lệnh

- **Trạng thái:** VERIFIED.
- **Đã đạt:** Mỗi lần Run trên Desktop tạo một batch; mỗi unit hoặc công trình có tối đa 10 hành động và thao tác chọn không tính hạn mức.
- **Đã đạt:** Desktop cho chọn Atomic hoặc Partial; server kiểm tra lại tuần tự trên state sau từng lệnh và trả lỗi tiếng Việt tại lệnh đầu tiên không hợp lệ.
- **Đã đạt:** Đã bỏ rate limit theo giây; simulation tick tiếp tục chạy độc lập với batch của người chơi.
- **Bằng chứng:** Toàn bộ Maven test pass, gồm test Game Core, coordinator, WebSocket schema 7, Java client, runner và Desktop.
- **Tiếp theo:** P1 project mẫu IntelliJ, API rút gọn và luồng chuyển source qua Desktop.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan combobox chế độ batch trong app-image đã đóng gói.

## 2026-11-14 — Desktop pairing trong LAN

- **Trạng thái:** `IMPLEMENTED`.
- **Đã đạt:** Mỗi lobby động có pairing key riêng; endpoint pairing trả LAN WebSocket URL, match code và token đội theo màu.
- **Đã đạt:** Desktop quét LAN từ một key, tự điền cấu hình và cho chọn team token; nhập thủ công vẫn được giữ.
- **Bằng chứng:** Maven reactor test qua `game-desktop` pass; frontend production build pass; Flyway V4 chạy trên H2 test database.
- **Chưa kiểm chứng:** Chưa kiểm thử pairing giữa hai máy vật lý hoặc qua Windows Firewall; quét tự động dùng cổng server mặc định `8080` và subnet IPv4 `/24` hiện hoạt.

## Template cập nhật

```markdown
## YYYY-MM-DD — [Mốc hoặc phase]

- **Trạng thái:** `TODO | DOING | VERIFIED | BLOCKED`
- **Đã đạt:** [Kết quả ngắn gọn].
- **Bằng chứng:** [File, test, ảnh hoặc lệnh kiểm tra].
- **Tiếp theo:** [Một việc gần nhất].
- **Chưa kiểm chứng:** [Giới hạn còn lại, nếu có].
```

## 2026-11-07 — Thiết kế MVP

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Chốt MVP điều khiển bằng Java 21 client, Spring Boot WebSocket và Phaser viewer.
- **Đã đạt:** Chốt một trận 8×8 với hai đội, hai HQ, hai bot và vòng đời chiến thắng tối thiểu.
- **Đã đạt:** Chia quá trình triển khai thành sáu phase với tiêu chí nghiệm thu cụ thể.
- **Bằng chứng:** `plan.md` v0.4 và `roadmap.md` v0.2.
- **Tiếp theo:** Khởi tạo Phase 00 và xác minh build sạch cho backend cùng frontend.
- **Chưa kiểm chứng:** Chưa có mã nguồn, build, test tự động hoặc demo runtime.

## 2026-11-07 — Phase 00

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Dựng Maven multi-module gồm `game-core`, `game-server`, `game-client-java` và `game-demo-bots`.
- **Đã đạt:** Dựng Spring Boot health shell, Phaser scene placeholder và Maven bootstrap.
- **Bằng chứng:** `mvnw.cmd test` pass cả bốn module với JDK 21; `game-web/npm run build` pass; `/health` trả HTTP 200.
- **Tiếp theo:** Bắt đầu Phase 01, triển khai `MatchState` và luật engine thuần Java.
- **Chưa kiểm chứng:** Chưa có gameplay, WebSocket protocol hoặc Java bot điều khiển thật.

## 2026-11-07 — Chuẩn bị khả năng chuyển đổi kiến trúc

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Giữ server-authoritative làm hướng phát triển chính.
- **Đã đạt:** Bổ sung vào kế hoạch các seam cho `MatchSetup`, `RuleSet`, Game Core deterministic, snapshot serialization, command log và schema version.
- **Bằng chứng:** `../plan.md` v0.4 và `roadmap.md` đã cập nhật; migration document vẫn ghi rõ trạng thái proposal.
- **Tiếp theo:** Khi bắt đầu Phase 01, triển khai setup/config và Game Core thuần trước khi viết handler mạng.
- **Chưa kiểm chứng:** Chưa triển khai client simulation, relay-only server, tick 24 Hz hoặc Java runner trên client.

## 2026-11-07 — Phase 01

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Triển khai state bất biến, setup cấu hình được và toàn bộ luật MOVE, WAIT, ATTACK, GET_STATE của MVP.
- **Đã đạt:** Bổ sung bounds, occupancy, ownership, attack range, HP, kết thúc trận, idempotency, revision và event sequence.
- **Đã đạt:** Bổ sung snapshot JSON, state hash, command log và replay xác định.
- **Bằng chứng:** `mvnw.cmd test` pass toàn bộ Maven reactor; riêng `game-core` có 11 test, 0 failure và 0 error.
- **Tiếp theo:** Bắt đầu Phase 02, bọc Game Core bằng Spring Boot WebSocket và quản lý command tuần tự theo match.
- **Chưa kiểm chứng:** Chưa có WebSocket protocol, token mapping, broadcast state hoặc kiểm thử nhiều client.

## 2026-11-07 — Phase 02

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Triển khai `/game` WebSocket, token/team profile, protocol version, command result và state broadcast tuần tự.
- **Bằng chứng:** 5 test `game-server` pass với WebSocket thật trên cổng ngẫu nhiên.
- **Tiếp theo:** Xây Java client SDK và bot mẫu ở Phase 03.
- **Chưa kiểm chứng:** Chưa có Java SDK hoặc giao diện trực quan.

## 2026-11-07 — Phase 03

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Triển khai Java 21 `GameClient`, timeout, error code, close sạch và ba chương trình demo.
- **Bằng chứng:** 4 integration test `game-client-java` pass; Maven chạy được bot mẫu và kịch bản thắng.
- **Tiếp theo:** Dựng Phaser viewer ở Phase 04.
- **Chưa kiểm chứng:** Chưa có renderer trong trình duyệt.

## 2026-11-07 — Phase 04

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Phaser render map động, unit, HQ, HP, winner, revision, trạng thái kết nối và năm command gần nhất.
- **Bằng chứng:** TypeScript/Vite production build pass; người dùng xác nhận các kịch bản UI, bot BLUE/RED, damage, winner và offline đều thành công.
- **Tiếp theo:** Đóng gói lệnh chạy, regression và hướng dẫn MVP ở Phase 05.
- **Chưa kiểm chứng:** Chưa kiểm thử trình duyệt hoặc thiết bị ngoài máy phát triển local.

## 2026-11-07 — Phase 05

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Bổ sung script chạy server, viewer, demo và toàn bộ test cùng README hướng dẫn dựng lại MVP.
- **Đã đạt:** Bổ sung regression thắng trọn trận qua Java SDK/WebSocket và nâng Vite lên bản 6.4.5 đã vá advisory.
- **Bằng chứng:** Bản source sạch chạy `scripts/test-all.ps1` với 20 test pass, frontend build pass và npm audit 0 vulnerability.
- **Bằng chứng:** `WinningScenario` kết thúc trận với winner `BLUE` ở revision 15; script server và viewer đều khởi động thành công.
- **Tiếp theo:** Bắt đầu D00 để chốt hợp đồng bot và ranh giới tin cậy cho Desktop Code Studio.
- **Chưa kiểm chứng:** Chưa triển khai production deployment, database, nhiều match hoặc load test.

## 2026-11-07 — Desktop Code Studio D00–D05

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Triển khai `BotProgram`/`GameBot`, JavaFX editor, compiler diagnostics, child JVM runner, timeout, Stop và output cap.
- **Đã đạt:** Source mẫu dùng vòng `for` gửi ba MOVE qua SDK và làm server đạt revision 3.
- **Đã đạt:** Đóng gói app-image có runtime, `jdk.compiler` và `java.exe` để chạy bot trong process riêng.
- **Đã đạt:** Bổ sung phím tắt `Ctrl+B`, `Ctrl+R` và `Ctrl+K` cho Compile, Run và Stop.
- **Bằng chứng:** 30 Maven test pass; frontend build pass; npm audit 0 vulnerability; package smoke test pass; app-image mở được trên Windows.
- **Bằng chứng:** Người dùng xác nhận trực tiếp Compile → Run, bot hoàn tất và Phaser cập nhật đúng vị trí cùng revision.
- **Tiếp theo:** Bắt đầu R1 — nhiều đơn vị và spawn.
- **Chưa kiểm chứng:** Chưa thử app-image trên máy Windows thứ hai; chưa có production deployment, database hoặc load test.

## 2026-11-07 — R1 nhiều đơn vị và spawn

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Triển khai SPAWN cạnh HQ, ID toàn trận, tên hiển thị, quota theo đội và chọn unit qua Java SDK.
- **Đã đạt:** Unit bị hạ được loại khỏi danh sách active nhưng ID không được tái sử dụng; Phaser hiển thị đồng thời nhiều unit và command log SPAWN.
- **Bằng chứng:** 35 Maven test pass; frontend production build pass; npm audit 0 vulnerability.
- **Tiếp theo:** Bắt đầu R2 với tài nguyên, khai thác và công trình mà không thay đổi tính xác định của Game Core.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan R1 trên trình duyệt hoặc app-image đóng gói; chưa có chi phí spawn hay production building.

## 2026-11-07 — R2 tài nguyên và xây dựng

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Bổ sung resource node, stockpile theo team, `HARVEST` có range và `BUILD` cho BARRACKS, TOWER, WALL với chi phí/HP cấu hình được.
- **Đã đạt:** Đồng bộ schema 3 qua Game Core, WebSocket, Java SDK và Phaser; viewer hiển thị resource node, tài nguyên và công trình.
- **Đã đạt:** Bổ sung `ResourceBuilderBot` và cập nhật bot mặc định Desktop Code Studio để khai thác rồi xây barracks.
- **Bằng chứng:** 39 Maven test pass; frontend production build pass; npm audit 0 vulnerability.
- **Tiếp theo:** Bắt đầu R3 với loại quân MELEE, RANGED, SIEGE và mở rộng luật chiến đấu.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan R2 trên trình duyệt hoặc app-image đóng gói; building chưa có production/defense behavior.

## 2026-11-07 — R3 loại quân và combat profile

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Bổ sung WORKER, MELEE, RANGED và SIEGE; spawn type đi qua schema 4 từ Java SDK/WebSocket tới snapshot.
- **Đã đạt:** RANGED có tầm đánh xa hơn và SIEGE gây damage cao hơn; Phaser hiển thị type cạnh unit.
- **Bằng chứng:** 40 Maven test pass; frontend production build pass; npm audit 0 vulnerability.
- **Tiếp theo:** Hoàn thiện footprint, projectile và fixed simulation tick trong phase chiến đấu tiếp theo.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan R3 trên trình duyệt hoặc app-image đóng gói.

## 2026-11-08 — R4 hàng đợi và quota

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Thêm rate limit 10 action/giây theo team và queue tuần tự có capacity cấu hình mặc định 32.
- **Ghi chú:** Cơ chế rate limit theo giây của mốc này đã được thay bằng batch tối đa 10 hành động/bot ở P0 ngày 2026-11-14.
- **Đã đạt:** Nhiều client cùng team dùng chung cửa sổ quota; `RATE_LIMITED` và `COMMAND_QUEUE_FULL` không làm tăng revision.
- **Bằng chứng:** 41 Maven test pass; frontend production build pass; npm audit 0 vulnerability.
- **Tiếp theo:** Hoàn thiện footprint, projectile và fixed simulation tick trước khi mở rộng tài khoản/dữ liệu bền vững.
- **Chưa kiểm chứng:** Chưa chạy load test nhiều kết nối hoặc kiểm thử trực quan trên trình duyệt.

## 2026-11-10 — R4.1 footprint, projectile và simulation tick

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** SIEGE dùng footprint 2×2 xuyên suốt spawn, movement, occupancy, attack range, snapshot và Phaser.
- **Đã đạt:** ATTACK tạo projectile; server áp dụng damage và winner theo simulation tick mặc định 250 ms rồi phát state qua WebSocket schema 5.
- **Đã đạt:** Tick nằm ngoài quota team; replay, state hash, Java SDK và `GameBot` đồng bộ được trạng thái sau projectile.
- **Bằng chứng:** 42 Maven test pass; frontend production build pass.
- **Tiếp theo:** Bắt đầu R5 với tài khoản, lobby và dữ liệu bền vững.
- **Chưa kiểm chứng:** Chưa kiểm thử trực quan projectile trên trình duyệt/app-image hoặc load test tick với nhiều kết nối.

## 2026-11-11 — R5 account, lobby và dữ liệu bền vững

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Thêm REST đăng ký/đăng nhập/join team, BCrypt password, session token lưu hash và quyền WebSocket theo lobby membership.
- **Đã đạt:** Nhiều account cùng team điều khiển chung state/quota; demo token cũ vẫn tương thích.
- **Đã đạt:** Flyway V1 và H2 lưu account, session, membership, match snapshot cùng event history; GameSession tiếp tục được từ snapshot đã lưu.
- **Đã đạt:** `start-server.ps1 -Fresh` chạy state seed bằng database in-memory mà không xóa file dữ liệu mặc định.
- **Bằng chứng:** 46 Maven test pass; frontend không đổi so với production build R4.1 đã pass.
- **Tiếp theo:** R6 — quy mô trận đầy đủ.
- **Chưa kiểm chứng:** Chưa kiểm thử thủ công restart bằng file H2, penetration test, backup/restore hoặc tải đồng thời nhiều session.

## 2026-11-11 — R6 quy mô trận đầy đủ

- **Trạng thái:** `VERIFIED`
- **Đã đạt:** Cấu hình 10 đội thuộc 2 phe, tối đa 50 đơn vị mỗi đội và luật thắng theo phe.
- **Đã đạt:** Hai match route độc lập theo `matchId`; snapshot, event history, revision và tick state không trộn giữa match.
- **Đã đạt:** Khóa database theo team giới hạn 5 account; năm WebSocket cùng team điều khiển chung state/quota, account thứ sáu nhận `TEAM_FULL`.
- **Đã đạt:** Reconnect nhận snapshot authoritative mới nhất; endpoint `/api/matches` hiển thị revision và tick latency.
- **Đã đạt:** Demo `WinningScenario` hạ đủ HQ phe đối phương thay vì chỉ hạ một HQ.
- **Bằng chứng:** 49 Maven test pass; targeted R6 test chạy 400 match-tick và kiểm tra profile, faction, account cap, multi-match cùng reconnect.
- **Tiếp theo:** R8 — trải nghiệm và phát hành; R7 chỉ mở khi Desktop Code Studio không đáp ứng.
- **Chưa kiểm chứng:** Chưa benchmark production nhiều máy, kiểm thử UI 10 đội, penetration test, backup/restore hoặc database production.

## 2026-11-11 — R8.1–R8.3 trải nghiệm viewer

- **Trạng thái:** `IMPLEMENTED`, chưa có browser visual sign-off.
- **Đã đạt:** Phòng vào trận tải danh sách từ `/api/matches`, chọn `matchId` và truyền session token đúng vào WebSocket.
- **Đã đạt:** Viewer hiển thị trạng thái kết nối, revision, tick, winner, lực lượng, command gần nhất và banner kết thúc trận.
- **Đã đạt:** Bố cục desktop/mobile được gom về một hệ giao diện, có đường quay lại đổi trận và tự nối lại khi mất kết nối.
- **Đã đạt:** Server bind `0.0.0.0`, web viewer bind `0.0.0.0` và tự suy ra hostname để nhiều máy cùng Wi-Fi truy cập trực tiếp.
- **Bằng chứng:** `game-web/npm run build` pass; copy lint gaming không có finding; gate không có FAIL trong phần đã chạy.
- **Giới hạn:** consistency/layout browser chưa chạy vì Node 20 không đáp ứng yêu cầu Node 22 của bộ kiểm tra; chưa có visual sign-off thủ công.
- **Tiếp theo:** R8.4 lobby tài khoản và trận động; sau đó cân bằng, animation/tutorial/replay.

## 2026-11-11 — R8.4 lobby tài khoản và trận động

- **Trạng thái:** `IMPLEMENTED`.
- **Đã đạt:** Đăng ký/đăng nhập web tối giản, session khôi phục từ local storage và đăng xuất.
- **Đã đạt:** Tạo setup từ JSON map script, sinh mã trận/token đội, phòng chờ theo slot và chủ phòng bắt đầu.
- **Đã đạt:** Tìm trận bằng mã + token, khóa capacity trong transaction và trả lỗi `TEAM_FULL`.
- **Đã đạt:** Match động được đưa vào registry, simulation và WebSocket; trạng thái lobby/setup phục hồi từ H2.
- **Bằng chứng:** `LobbyFlowIntegrationTest` pass và `game-web/npm run build` pass.
- **Giới hạn:** Chưa có danh sách phòng công khai, mời bạn bè, matchmaking tự động hoặc quyền quản trị phòng nâng cao.

## 2026-11-11 — spawn đa loại và tấn công theo hướng

- **Trạng thái:** `VERIFIED`.
- **Đã đạt:** `GameBot` spawn trực tiếp bốn `UnitType`; attack nhận mã quân và hướng, chọn thực thể đầu tiên trên đường bắn trong tầm riêng của loại quân.
- **Đã đạt:** Bot mẫu đọc state và dùng lệnh an toàn, không còn đi/thu hoạch theo tọa độ cố định của map mặc định.
- **Bằng chứng:** `GameEngineAttackTest`, `GameEngineSpawnTest`, replay, coordinator, `GameClientIntegrationTest` và `BotCompilerTest` pass.
