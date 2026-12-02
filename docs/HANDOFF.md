# Bàn giao (2026-12-02)

Có bốn việc: sửa hàng rào, ánh sáng bị vật cản chặn, đá phá được, bản đồ hang 200×200.
Cả bốn **chưa viết dòng mã nào**; phiên trước mới đọc mã và chốt hướng.
Làm theo thứ tự 1 → 4 → 3 → 2, vì bản đồ cần đá và ánh sáng mới để thử.
User đã chốt cả bốn, không còn câu hỏi nào chờ trả lời.

## Trạng thái hiện tại

- Làm việc trong `local/game`, repo git riêng, nhánh `game`, commit `7b5d418`, khớp với GitHub.
- Tệp này là thay đổi duy nhất chưa commit.
- PR #14 (màn hướng dẫn) đã merge vào `develop`; nội dung giống nhánh `game`, chỉ khác lệnh clone trong README.
- Repo ngoài `local/` đang bỏ qua `game/`, chỉ trên máy này (`.git/info/exclude` và `skip-worktree` cho 244 tệp).
  Không chạy `checkout -f`, `reset --hard` hay `stash` ở repo ngoài.
- Lần chạy test gần nhất đều đạt: Maven, `tsc`, `npm test` 59/59.
- Server, web và Desktop đang tắt.

## Việc 1. Sửa hàng rào

**Yêu cầu của user:** chỉ vẽ hàng rào ở biên bản đồ hoặc cạnh khối cấm, không vẽ ở mép vùng nhìn thấy.

**Nguyên nhân:** ở màn hướng dẫn, `TutorialDirector.openTerrain()` đổi mọi ô ngoài vùng đang mở thành `#`.
Web không phân biệt được ô chưa mở với đá thật, nên `BattleScene.drawGround()` vẽ rào quanh vùng mở.
Vùng tối ở trận online không vẽ rào.

**Cách sửa:**

1. Server: thêm vào `TutorialDirector.View` danh sách các ô chưa mở, không phải đá thật và nằm sát vùng mở.
2. Web: coi các ô đó là ô ẩn, tô màu trơn, không vẽ rào, mặt đá, bóng đổ hay đuốc cạnh chúng.
3. Đá thật nằm sát vùng mở vẫn phải có rào; ví dụ cột x=0, vì các vùng mở bắt đầu từ x=1.
4. Thêm danh sách này vào `styleKey` để nền được vẽ lại khi đổi bước.

## Việc 2. Bản đồ hang cho 10 đội

**Yêu cầu của user:**

- Giống hang động, nhiều khối cấm tạo thành đường đi.
- Cỡ 200×200 hoặc 300×300.
- 10 đội nằm rải ngẫu nhiên, không cần ở mép, cố gắng cách đều nhau.

**User đã chốt:** 200×200.
Căn cứ dự kiến cách nhau khoảng 50–60 ô; thợ và quân thường đi 2 nhịp một ô, nên mất khoảng 30 giây.
Cỡ 300×300 làm quãng đường dài thêm rưỡi.

**Sinh bản đồ:** viết script mới trong `scripts/`, xuất JSON vào `game-web/src/maps/`, thêm vào `MAP_PRESETS` trong `main.ts`.

1. Rải 10 điểm ngẫu nhiên theo hạt giống cố định, rồi đẩy dần cho cách đều.
2. Đào hang bằng nhiễu ngẫu nhiên rồi làm mịn; mỗi căn cứ có khoảng trống bán kính khoảng 8 ô.
3. Nối các căn cứ bằng hầm uốn lượn; có thể thêm vài hồ nước.
4. Đặt mỏ cho từng căn cứ với quãng đường gần bằng nhau; mỏ lớn có boss canh ở giữa.
5. Script tự kiểm: mọi đội đi được tới nhau kể cả xe nỏ 2×2, và quãng đường tới đội gần nhất không chênh nhiều.
   Không đạt thì thử hạt giống khác.

**Chia chỗ cho đội:** thêm khóa tùy chọn `shuffleHeadquarters` vào map script.
Server xáo vị trí theo mã trận, nên mỗi trận khác nhau nhưng nạp lại vẫn giữ nguyên.
Phải nạp lại ra đúng vị trí cũ vì `LobbyService` phân tích lại script khi khởi động.

**Phải sửa để chạy được bản đồ lớn:**

| Chỗ | Vấn đề | Cách sửa |
|---|---|---|
| `MapScriptParser.MAX_SIZE` | Đang giới hạn 100 | Nâng lên 300 |
| `GameWebSocketHandler.sendState` | Gửi lại địa hình mỗi lần cập nhật, khoảng 40 KB ở cỡ 200×200 | Chỉ gửi khi phiên mới kết nối hoặc địa hình đổi |
| `GameSocket.ts`, `GameClient.java` | Sẽ thiếu địa hình ở các tin sau | Giữ lại địa hình của tin trước |
| `BattleScene.drawGround` | Vẽ cả bản đồ, kể cả phần ngoài màn hình | Phóng to: chỉ vẽ phần đang thấy; thu nhỏ: vẽ một lần vào ảnh rồi dùng lại |
| `BattleScene.drawCoordinates` | Tạo nhãn cho mọi hàng và cột | Chỉ tạo nhãn đang thấy |

Khi kéo bản đồ, chỉ vẽ lại nền và nhãn, không vẽ lại quân.

**Cần đo:** tốc độ khung hình khi xem toàn cảnh, khi phóng to và khi kéo; dung lượng mỗi tin.

## Việc 3. Đá phá được

**User đã chốt:**

- Đá nằm sẵn trên bản đồ, chặn đường và chặn đạn; phá để mở lối.
- Chỉ thợ và xe nỏ phá được.
- Phải chỉ rõ mục tiêu bằng `hit(hướng)` hoặc `hit(x, y)`; `hit()` không bao giờ tự đánh đá.
- Một thợ phá trong 2 giây; xe nỏ bắn một phát là vỡ.
- Phá xong không rơi tài nguyên.

**HP của đá: 6.**
Thợ gây 3 sát thương, mỗi giây một đòn, nên hai đòn là vỡ và thợ rảnh sau 2 giây.
Xe nỏ gây 24 lên công trình, nên một phát là vỡ.

**Cách làm:** thêm loại công trình `ROCK` thuộc đội trung lập, để dùng lại phần HP và phá hủy có sẵn.

| Phần | Việc cần làm |
|---|---|
| Luật | Thêm `ROCK` vào `BuildingType` và HP vào `game-rules.yml`; không ai xây được; chặn quân và đạn |
| Ai đánh được | Chỉ thợ và xe nỏ ngắm được; quân khác ngắm vào thì lệnh bị từ chối; Tháp canh và boss không ngắm |
| Đạn bay ngang | Đạn gặp đá thì dừng; đá chỉ mất máu khi nó là mục tiêu của phát bắn, giống cầu hiện nay |
| Map script | Thêm danh sách `rocks`; tạo đội trung lập khi có `rocks`, vì hiện chỉ tạo khi có boss |
| Web | Hình đá, hiệu ứng vỡ, tên trong nhật ký; không hiện trong cột Lực lượng |
| SDK và tài liệu | Bot thấy `ROCK` trong `bot.state()`; cập nhật `commandGuide.ts`, GUIDE, `docs/README.md`, CHANGELOG |
| Bản đồ mới | Chặn lối tắt bằng đá; mọi đội vẫn có đường tới nhau khi chưa phá khối nào |
| Test | Thợ phá đúng 2 giây; xe nỏ một phát; kiếm sĩ, cung thủ, tháp không phá được; `hit()` bỏ qua đá; vỡ rồi thì đi qua được |

Kiểm lại mọi chỗ xử lý theo `BuildingType` và phần tìm đường trong `TutorialMoves`.

## Việc 4. Ánh sáng bị vật cản chặn

**User đã chốt:** ánh sáng không đi xuyên vật thể.
Vùng phía sau khối cấm, đá hoặc công trình thì tối; phá vật cản thì sáng ra.
Mọi công trình đều chặn: của mình, đồng minh, địch, kể cả nhà chính và công trình đang xây dở.
Cầu và địa lôi không chặn.

**Cách làm:**

1. Giữ bán kính soi như hiện nay, thêm bước kiểm: từ nguồn sáng tới ô phải không bị vật nào che.
2. Vật cản tự nó vẫn sáng ở mặt nhìn thấy; chỉ phần phía sau tối.
   Nhờ vậy vẫn thấy được khối đá hay công trình địch đứng ngay trước mặt.
3. Nguồn sáng không tự che mình.
   Quân, sông, cầu, địa lôi và mỏ không chặn ánh sáng.
4. Dùng cách soi đối xứng: A thấy B thì B cũng thấy A nếu đủ tầm; kiểm khe chéo giữa hai khối để ánh sáng không lọt.
5. Viết cùng một cách tính ở `VisionFilter.java` và `vision.ts`; hai bên phải ra kết quả giống hệt nhau.
   Nên có chung một tệp ví dụ cho test cả hai bên.
6. Quầng sáng quanh quân (`drawTorchlight`) đang vẽ hình tròn, phải cắt theo vùng sáng thật.
7. Không để địa lôi ẩn hay thứ người chơi chưa thấy làm lộ hình bóng: `vision.ts` chỉ biết các vật đã thấy.
   Công trình địch chưa thấy có thể che sáng ở server mà web không biết.
   Nên để server gửi luôn vùng sáng cho người chơi; khán giả thì web tự tính.

**Ảnh hưởng cần kiểm:**

- Màn hướng dẫn: đá và công trình làm đổi vùng tối, nên chạy lại `TutorialExamplesTest` và `TutorialPlaythroughTest`.
- Phần chưa mở của màn hướng dẫn được lưu là đá trong trạng thái, nên cũng sẽ chặn ánh sáng.
- Tốc độ: mỗi lần gửi trạng thái đều tính lại vùng sáng cho từng người; đo với 10 đội, 300 quân, và tính một lần cho cả phe.
- Tháp canh vẫn bắn theo tầm, không theo vùng nhìn thấy, trừ khi user đổi ý.

## Vấn đề còn mở khác

1. **Cần kiểm sớm: nhật ký gửi khi mở trang muộn có thể lộ lệnh của địch.**
   `sendState` lọc 50 sự kiện cũ theo quân đang bị che lúc này.
   Quân địch đã chết không còn trong trạng thái nên lệnh cũ của nó không bị lọc.
   Giao diện web chỉ hiện lệnh đội mình, nhưng dữ liệu vẫn tới máy người chơi.
   Đề xuất: với người chơi, chỉ gửi sự kiện cũ của chính đội họ.
   Chưa có test tái hiện.
2. Chưa chơi lại màn hướng dẫn trên trình duyệt sau khi đổi đợt địch và tốc độ đạn; user tự làm.
3. Code mẫu bước 13 mới biên dịch được, chưa chạy trong trận.
4. Chưa thấy mũi tên bay chéo trên trình duyệt.
5. Chưa biết repo GitHub là public hay private; private thì người mới không clone được theo README.
6. Màn đấu với bot: chờ user phác thảo.
7. Các mục khác nằm trong `BACKLOG.md`.

## Quyết định đã chốt

- Phát triển trên nhánh `game`; không gỡ `game/` khỏi repo ngoài.
- Không đóng gói zip; người mới clone repo và chơi offline theo README.
- Luật và cách hiển thị phải giống nhau giữa màn hướng dẫn và trận online; màn hướng dẫn chỉ khác ở dữ liệu kịch bản.
- Trong màn hướng dẫn, Quái cùng phe với địch.
- Bản đồ mới 200×200; đá phá được và ánh sáng bị chặn theo việc 3 và 4.
- Commit và push chỉ khi user ra lệnh; commit message bằng tiếng Anh; không thêm `Co-Authored-By`.

## Cách chạy và kiểm

- Chơi: `.\scripts\start-server.ps1`, `.\scripts\start-web.ps1`, `.\scripts\start-desktop.ps1`, rồi mở `http://127.0.0.1:5173/`.
  Chờ server lên xong mới bật Desktop, vì cả hai cùng build Maven.
- Test: `.\mvnw.cmd test`; trong `game-web`: `npm test` và `npx tsc --noEmit -p .`.
- Chụp ảnh GUIDE: bật server với `-Fresh`, web và Desktop, rồi chạy `node scripts/capture-guide-images.mjs`.
- Máy không có Chrome; script dùng Edge chạy ẩn.
- Sửa tệp bằng `python` qua heredoc trong Git Bash hay hỏng chữ; dùng công cụ Edit hoặc ghi script ra tệp.
