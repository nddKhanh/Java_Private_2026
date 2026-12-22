# Ant Colony Wars — Hướng dẫn chơi và mẫu kiểm thử

![Ant Colony Wars](images/banner.png)

Tài liệu này mô tả những gì người chơi có thể nhìn thấy và thực hiện trong các kịch bản hiện tại.
Đây cũng là mẫu checklist dùng lại sau mỗi lần cập nhật game.

Đánh dấu `[x]` khi đã kiểm tra thành công.
Đánh dấu `[~]` khi dùng được nhưng còn giới hạn đã ghi rõ.
Đánh dấu `[ ]` khi chưa dùng được hoặc chưa có bằng chứng kiểm tra.

## <img src="images/models/hq.png" width="28" alt=""> 1. Trạng thái hiện tại

- Ngày cập nhật: 2026-12-02.
- Kịch bản đã hoàn thành: R1, R2, R3, R4, R4.1, R5, R6, R8.1–R8.4 và màn hướng dẫn 20 bước.
- Người chơi viết chương trình Java trong `student-bot-template`, lưu tệp rồi bấm **Chạy** trên trang trận đấu; Desktop chạy ngầm trên cùng máy để biên dịch và chạy.
- Phaser là màn hình quan sát bản đồ và trạng thái trận đấu.
- Máy chủ giữ kết quả chính thức của mọi hành động.
- Web viewer mở đầu bằng phòng chọn trận, tự đọc danh sách từ `/api/matches` và cho phép nhập mã session token.
- Trong trận, cột phải hiện tài nguyên, số quân từng loại và bảng giá của đội mình; nút **Chạy** và **Thông tin trận** ở góc trên bên trái, bảng **Hướng dẫn** mở ở góc trên bên phải.

Khi cách dùng, chức năng, trạng thái hoặc quy trình thay đổi, phải cập nhật lại tài liệu này cùng `docs/README.md` và `docs/CHANGELOG.md`.

## <img src="images/models/worker.png" width="28" alt=""> 2. Chuẩn bị

- [ ] Máy Windows 10, 11 hoặc Ubuntu bản 64-bit, có Internet ở lần chạy đầu.
- [ ] Đã tải game về máy.

JDK 21, Node.js và Maven còn thiếu thì `start.bat` tự tải vào thư mục game.

## <img src="images/models/barracks.png" width="28" alt=""> 3. Bắt đầu một trận

Nhấp đúp `start.bat` ở thư mục gốc, hoặc chạy trong PowerShell:

```powershell
.\start.bat
```

Trên Ubuntu, chạy `bash start.sh`; các tùy chọn giống `start.bat`.

Một cửa sổ này bật máy chủ, trang game và Desktop, rồi mở trang offline, trang online và `Main.java`.
Giữ cửa sổ mở trong khi chơi; nó in kết quả mỗi lần chạy code.
Trang game ở `http://localhost:8080/`; cổng 8080 bận thì game dùng cổng khác và in địa chỉ ra cửa sổ.
Account, lobby và trận đang chơi được lưu lại cho lần chạy sau; trận đã kết thúc hoặc bỏ quá 24 giờ thì tự xóa.

> [!TIP]
> Muốn chạy một trận tạm thời mà không đụng dữ liệu đã lưu, chạy `.\start.bat --fresh`.

Đăng ký hoặc đăng nhập ngay trên web. Sau đó có thể tạo trận mới, tìm trận bằng mã, hoặc mở một trận đang chạy để quan sát.

![Sảnh sau khi đăng nhập](images/ui-dashboard.png)

1. **Tạo trận:** nhập script bản đồ và mở phòng chờ mới.
2. **Tìm trận:** nhập mã trận để vào phòng chờ.
3. **Trận đang chạy:** chọn một trận rồi bấm **Xem trận** để xem như khán giả.

### Tạo và tìm trận trên web

1. Chọn **Tạo trận**, giữ hoặc sửa JSON mẫu rồi bấm **Tạo phòng chờ**.
2. Chọn bản đồ mẫu hoặc tự viết; map script dùng `map: "nxn"` (từ 6x6 đến 300x300), `teams`, `accountsPerTeam` và các mảng tùy chọn `headquarters`, `resources`, `units`, `terrain`, `bosses`.
   Bỏ trống `headquarters` thì server tự đặt HQ ở góc và dọc mép bản đồ; mỗi đội tự nhận gói khởi tạo quanh HQ.
   `resources` thêm mỏ với `type` là `WOOD`, `MEAT` hoặc `SULFUR`; mỗi mỏ ghi `x`, `y`, hoặc dùng `cells` để đặt nhiều mỏ cùng loại.
   Bỏ trống `amount` thì mỗi mỏ gỗ và thịt có 80, mỗi mỏ lưu huỳnh có 160.
   `terrain` gồm n dòng, mỗi ký tự một ô: `.` đất, `#` ô cấm, `~` sông; HQ, mỏ và quân khởi đầu phải đứng trên đất.
   `bosses` đặt boss trung lập 2×2 theo ô góc trên trái, ví dụ `[{ "x": 5, "y": 5 }]`.
   Mảng `factions` tùy chọn ghi phe cho từng đội theo thứ tự, ví dụ `["FACTION_1", "FACTION_2"]`; cần ít nhất hai phe, mỗi đội một phe là đấu tự do.
   Bỏ trống `factions` thì nửa đầu số đội thuộc `FACTION_1`, phần còn lại thuộc `FACTION_2`.
3. Gửi mã trận cho người cần vào trận.
4. Người chơi khác chọn **Tìm trận** và nhập mã trận; họ vào ghế khán giả rồi bấm **Ngồi vào đây** ở một ô trống của đội muốn chơi.
   Trước khi bắt đầu có thể đổi sang ô trống của đội khác hoặc bấm **Ra ghế khán giả**; khi trận đã chạy thì không đổi được nữa.
5. Chủ phòng bấm **Bắt đầu trận đấu**; mỗi người chơi bấm **Chạy** trên trang trận đấu để gửi lệnh cho đội của mình.

![Phòng chờ nhìn từ chủ phòng](images/ui-waiting-room.png)

1. **Mã trận:** gửi cho người cần vào trận.
2. **Đội:** tên, màu và các ô tài khoản; ô viền vàng là của bạn.
3. **Ô trống:** bấm để ngồi vào đội đó, chỉ được khi trận chưa bắt đầu.
4. **Ghế khán giả:** người vừa vào bằng mã trận và người chưa chọn đội.
5. **Bắt đầu trận đấu:** chỉ chủ phòng thấy nút này.

### Chơi cùng Wi-Fi trong mạng LAN

Một máy làm máy chủ và chạy `start.bat`.
Khi game sẵn sàng, cửa sổ đó in dòng `Máy khác cùng Wi-Fi mở: http://192.168.1.23:8080/`.

> [!WARNING]
> Nếu Windows hỏi có cho Java dùng mạng không, bấm cho phép; nếu máy khác vẫn không truy cập được, mở cổng TCP `8080` trên Windows Firewall.

Người chơi khác cùng Wi-Fi mở địa chỉ vừa in.
Viewer tự nối API và WebSocket về đúng máy đang phát trang, nên không cần sửa mã nguồn hay đặt `localhost` thủ công.
LAN nhanh hơn đường Internet vì dữ liệu đi thẳng trong mạng nội bộ.

Người chơi khác cũng chạy `start.bat` trên máy của mình để có Desktop, rồi mở địa chỉ của máy chủ thay cho trang vừa tự mở.

> [!NOTE]
> Desktop chỉ nghe tại `127.0.0.1:17321`, nên mở trang trận đấu trên chính máy chạy Desktop thì mới bấm **Chạy** được.

### Khi bản online gặp sự cố

Cả lớp chuyển sang chơi cùng Wi-Fi như trên, với một laptop làm máy chủ.
Mọi người đăng ký lại tài khoản trên trang của laptop, vì tài khoản của bản online không đi theo.
Nếu mạng của phòng chặn các máy nhìn thấy nhau, laptop phát Wi-Fi riêng cho cả lớp.

### Viết bot trong IntelliJ

1. Mở thư mục `student-bot-template` bằng IntelliJ (hoặc trình soạn thảo bất kỳ) và chọn JDK 21.
2. Viết chương trình trong `src/main/java/Main.java` với entry point `public static void main(Bot bot)` rồi lưu tệp.
   Tệp mẫu đã import sẵn `java.util.*`, `java.util.stream.*`, `com.antcolonywars.core.*` và `GameState`, nên chỉ cần viết trong `main`.
3. Trên trang trận đấu, bấm **Chạy** ở góc trên bên trái.
4. Khung **Kết quả chạy** dưới bản đồ hiện lỗi biên dịch, lỗi khi chạy, các dòng `System.out` và mỗi lệnh một dòng: ✓ khi đã chạy, ✗ kèm lý do khi bị từ chối.
   Mỗi dòng ghi tên quân kèm id, ví dụ `✓ Tấn công · Kiếm sĩ (m1) → Trùm hang (boss-1)`; dòng lặp lại liên tiếp gộp thành `×n`.

Desktop đọc `Main.java` đã lưu, biên dịch, chạy trên máy này bằng phiên đăng nhập của trang web, rồi xếp lệnh vào hàng chờ của đội tài khoản đó.
Không cần đăng nhập lại hay nhập mã nào ở Desktop; source không được upload lên game server.
Nút **⚙ Cài đặt** của khung **Kết quả chạy** có ô **Thư mục project** cho project ở thư mục khác, tùy chọn xóa code trong `main` sau mỗi lần chạy thành công (bản vừa chạy lưu ở `target/last-run/Main.java`) và tùy chọn đặt khung lên trên bản đồ; trình duyệt nhớ các lựa chọn này.
Desktop chỉ nhận yêu cầu từ trang mở trên máy này hoặc trong mạng LAN và chỉ chạy một lần mỗi lúc; mỗi lần chạy tối đa 30 giây.

### Màn hướng dẫn cho người mới

Bấm **Chơi màn hướng dẫn** ở sảnh; không cần tài khoản, chỉ cần server, web và Desktop chạy trên cùng máy.
Màn có 20 bước trên bản đồ 40×40: tạo thợ, lấy gỗ và thịt, xây trại lính, tạo quân, cắm đuốc soi đường, phá đá, đánh boss trong bóng tối, chặn đợt địch, truy lùng địch còn sót, tạo xe nỏ, phá tháp canh, tập hợp đội xung kích, dẫm phải bãi mìn và phá nhà chính địch.

- Cột trái hiện lời dẫn và code mẫu của bước; nút chép lấy đúng phần cần dán vào `main`.
- Trận đứng yên tới khi bấm **Chạy**; đạt mục tiêu thì sang bước kế, chưa đạt mà mọi quân đã dừng thì trận dừng kèm gợi ý.
- Gợi ý của bước cần hạ địch nêu tên và ô của con còn lại, mũi tên trên bản đồ chỉ tới đó.
  Ở đợt địch, nếu con còn sót đều đứng trong bóng tối thì màn chuyển sang bước truy lùng.
- **Thử lại bước này** đưa trận về đầu bước; trận đang chơi được giữ khi tải lại trang.
- Bước dùng lệnh chưa gặp sẽ giới thiệu lệnh đó trước, bảng **Hướng dẫn** đánh dấu các lệnh của bước.

![Màn hướng dẫn ở bước 3](images/ui-tutorial.png)

1. **Thẻ của bước:** lời dẫn, code mẫu với nút **Chép code**, lệnh cần tra trong bảng Hướng dẫn và nút **Thử lại bước này**.
2. **Chạy:** gửi `Main.java` đã lưu qua Desktop; trận chỉ chạy tiếp sau khi bấm.
3. **Bản đồ:** chỉ phần đã mở của màn; phần còn lại là đá.
4. **Kết quả chạy:** dòng in ra từ `System.out` và mỗi lệnh một dòng ✓ hoặc ✗.
5. **Lực lượng:** số quân, công trình và giá của từng loại.

> [!TIP]
> Bật **⚙ Cài đặt** → **Xóa code trong main sau khi chạy** để mỗi lần chỉ gửi lệnh của bước mới; bản vừa chạy vẫn lưu ở `target/last-run/Main.java`.

Kịch bản nằm ở `game-server/src/main/resources/tutorial/tutorial.json`; sửa tệp này thì khởi động lại server.

### Đánh với bot

Ở trang đăng nhập hoặc sảnh, chọn **Dễ**, **Vừa** hoặc **Khó** để đấu nhanh một mình với một bot; trận chờ tới khi bấm **▶ Bắt đầu**.
Muốn chơi nhiều đội thì đăng nhập rồi bấm **Tạo phòng** ở mục **Đánh với bot**:

1. Phòng có tối đa 5 đội, mỗi đội 5 chỗ và mỗi đội một phe.
2. Chủ phòng thêm bot vào đội trống; người khác vào bằng mã trận.
3. Cần ít nhất hai đội có người hoặc bot; đội trống không tham gia.
4. Chủ phòng tạm dừng và đổi tốc độ 1, 2, 4 hoặc 8 lệnh mỗi giây; không ai xem thì trận tự dừng.

Bot chỉ biết những gì nó soi thấy và dùng cùng luật, cùng giá với người chơi.
Ba mức dùng chung một cách chơi; bot Dễ và Vừa bị hụt dần tài nguyên khai thác.
Trận với bot không giới hạn số quân.

### Giai đoạn sụp đổ

Để trận với bot luôn kết thúc, 300 nhịp sau khi mỏ trên bản đồ cạn thì trận chuyển sang giai đoạn sụp đổ:

- Tường và tháp canh đổ ngay; doanh trại mất dần máu và sụp sau 10 nhịp.
- Công trình xây mới trong giai đoạn này cũng đổ như vậy; nhà chính không bị ảnh hưởng.
- Cả bản đồ sáng cho mọi phe, chỉ địa lôi của địch vẫn ẩn.

Ô trạng thái trận ghi **Sụp đổ** trong suốt giai đoạn này.

### Khi nhà chính vỡ

Đội mất nhà chính là thua: người chơi sang ghế khán giả, bot Khó điều khiển quân còn lại.
Còn đồng minh đang chơi thì chỉ xem được tầm nhìn của phe mình.

### Tùy chọn — đăng nhập và join team thay cho demo token

Sau khi server đã chạy, mở thêm PowerShell và đăng ký account:

```powershell
$register = @{
    username = "blue_one"
    displayName = "Blue One"
    password = "strong-pass-123"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/accounts -ContentType application/json -Body $register
```

Đăng nhập để nhận session token:

```powershell
$login = @{ username = "blue_one"; password = "strong-pass-123" } | ConvertTo-Json
$session = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/sessions -ContentType application/json -Body $login
```

Join đội BLUE:

```powershell
$headers = @{ Authorization = "Bearer $($session.token)" }
$membership = @{ teamId = "BLUE" } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri http://localhost:8080/api/lobby/membership -Headers $headers -ContentType application/json -Body $membership
```

Dùng `$session.token` làm tham số thứ hai của `GameClient.connect` khi kết nối `match-default`.
Account phải join team trước khi session token được phép điều khiển quân qua WebSocket.
Có thể tạo tối đa năm account và join cùng BLUE; tất cả account dùng chung state của đội.
Account thứ sáu bị từ chối với mã `TEAM_FULL`.

## <img src="images/models/ranged.png" width="28" alt=""> 4. Viết và chạy chương trình điều khiển

API IntelliJ được khuyến nghị cho người học mới:

```java
import com.antcolonywars.client.GameState;
import com.antcolonywars.core.*;
import com.antcolonywars.sdk.Bot;
import java.util.*;
import java.util.stream.*;

public final class Main {
    public static void main(Bot bot) {
        bot.select("hq-1");
        bot.spawn("w1", "worker", "right");
        bot.select("w1");
        bot.go("right");
        bot.stay();
    }
}
```

Hướng viết bằng chữ `"up"`, `"right"`, `"down"`, `"left"`, hoặc bằng số `1` lên, `2` phải, `3` xuống, `4` trái.
API ngắn còn có `hit`, `mine`, `build`, `spawn` và `state`.
`bot.hit()` tự đánh địch gần nhất trong tầm, `bot.hit(hướng)` đánh theo hướng, `bot.hit(x, y)` đánh đối tượng ở ô `(x, y)`.
Để tạo quân, chọn HQ hoặc BARRACKS trước rồi gọi `bot.spawn(id, type, dir)`.
Tên loại quân và công trình viết thường, ví dụ `"worker"`, `"barracks"`; viết hoa cũng được.
HQ chỉ tạo WORKER; BARRACKS chỉ tạo MELEE, RANGED hoặc SIEGE; TOWER và WALL không thể tạo quân.
Hai overload `spawn` cũ không có `sourceId` đã deprecated và báo lỗi ngay tại client; dùng overload đầy đủ có ID HQ/BARRACKS.

### Bước 1 — chạy và quan sát

1. Sửa `Main.java`, lưu tệp, rồi bấm **Chạy** trên trang trận đấu.
2. Desktop gom các hành động của lần chạy thành một batch rồi xếp vào hàng chờ của từng bot trên server.
3. Trên bản đồ, nhà chính tạo thợ `w1`, thợ đi sang phải một ô rồi đứng chờ; id nhà chính hiện trên nhãn của nó, ví dụ `hq-1`.
   Quân thợ khởi đầu ở một ô ngẫu nhiên sát HQ, nên đọc vị trí từ `bot.state()` trước khi tính đường đi.

Mỗi unit, HQ và công trình có hàng chờ riêng; bot chạy lệnh kế tiếp khi xong lệnh trước, các bot khác nhau chạy song song.
Mỗi lệnh mất số nhịp ghi trong `game-rules.yml`: đi một ô, hồi giữa hai đòn, khai thác, xây và luyện quân.
Chủ phòng chọn tốc độ từ 1 đến 8 lệnh mỗi giây trong **Thông tin trận**, mặc định 4 lệnh mỗi giây.
Mỗi lần chạy chỉ nối lệnh vào cuối hàng chờ, không thay lệnh đang chờ.
Mỗi bot giữ tối đa 40 lệnh chờ và mỗi lần chạy gửi tối đa 256 lệnh.
Lệnh lỗi khi tới lượt bỏ các lệnh còn lại của bot đó trong lần chạy đó và hiện dòng ✗ kèm lý do trong khung **Kết quả chạy**.
Lỗi biên dịch thường gặp có thêm một câu giải thích ngay dưới số dòng.
Lệnh tạo quân từ nhà lính vừa xây, hoặc lệnh của quân vừa tạo, tự chờ tới khi lệnh xây hay lệnh tạo quân trước nó chạy xong.
Các lời gọi đọc state trong lúc tạo batch dùng snapshot nhận tại đầu lần chạy, chưa tính lệnh còn trong hàng chờ.
Batch chỉ được gửi sau khi `main` kết thúc bình thường; exception trước thời điểm đó bỏ toàn bộ batch chưa gửi.
Khung **Kết quả chạy** báo lệnh bị từ chối ngay khi gửi, rồi thêm một dòng cho mỗi lệnh khi nó chạy hoặc bị từ chối lúc tới lượt.

Muốn hủy lệnh đã vào hàng chờ, bấm vào bot trên viewer rồi chọn **Xóa toàn bộ lệnh**.
Khởi động lại server mặc định sẽ phục hồi trận đã lưu.
Để thử kịch bản từ state seed mà không xóa dữ liệu, dừng máy chủ bằng `Ctrl+C`, chạy `.\start.bat --fresh` rồi chờ bản đồ kết nối lại.

### Bước 2 — thay hành động muốn thử

Thay các dòng bên trong `Main.main` bằng hành động dưới đây, lưu tệp rồi bấm **Chạy**.
Mỗi dòng là một ví dụ riêng; cần chọn đúng bot bằng `bot.select(id)` và đưa quân tới vị trí phù hợp trước khi khai thác, xây dựng hoặc tấn công.

| Muốn thực hiện | Lệnh trong `Main.main` | Điều kiện hoặc kết quả |
|---|---|---|
| Chọn bot | `bot.select("w1");` | Quân, HQ hoặc công trình thuộc đội đang điều khiển. |
| Đi một ô | `bot.go("right");` | Ô đích trống và nằm trong bản đồ; mọi quân đi qua được ô mỏ. |
| Đứng chờ | `bot.stay();` | Giữ nguyên vị trí một nhịp. |
| Tự tấn công | `bot.hit();` | Bắn địch gần nhất trong tầm, ưu tiên quân; không có ai hoặc địch bị vách hang hay đá che thì đứng yên một nhịp; không bao giờ tự đánh cầu hay đuốc; riêng thợ tự tìm đá kề bên để phá. |
| Tấn công theo hướng | `bot.hit("right");` | Quét sang phải đến hết tầm; mục tiêu đầu tiên trên đường bắn nhận projectile, kể cả đá. |
| Tấn công một ô | `bot.hit(12, 7);` | Bắn đối tượng ở ô `(12, 7)`; ô trống hoặc ngoài tầm thì bị từ chối. |
| Phá đá | `bot.hit();`, `bot.hit("right");` hoặc `bot.hit(12, 7);` | Chỉ WORKER và SIEGE, và chỉ thợ tự tìm đá bằng `bot.hit()`; thợ phá một khối trong 2 giây, xe nỏ bắn một phát là vỡ; đá vỡ không rơi tài nguyên. |
| Tạo quân | `bot.spawn("r1", "ranged", "down");` | Chọn HQ hoặc BARRACKS trước; HQ chỉ tạo `WORKER`, BARRACKS tạo `MELEE`, `RANGED`, `SIEGE` sau khi xây xong; vùng xuất quân phải trống. |
| Khai thác tự động | `bot.mine();` | Chỉ WORKER; mỗi lần gọi là một lượt khai thác. Không đứng trên mỏ còn trữ lượng thì thợ tự đi tới mỏ gần nhất trong 2 ô xung quanh trước; không có mỏ nào tới được thì bị từ chối. |
| Khai thác thủ công | `bot.harvest();` | Chỉ WORKER; phải đứng đúng trên mỏ còn trữ lượng. |
| Xây doanh trại | `bot.build("bk1", "barracks", "right");` | Chỉ WORKER xây được công trình; ô bên phải trống; giá và thời gian xây xem bảng model. |
| Xây tháp | `bot.build("tw1", "tower", "down");` | Ô bên dưới trống. |
| Xây tường | `bot.build("wl1", "wall", "left");` | Ô bên trái trống. |
| Cắm đuốc | `bot.build("t1", "torch", "up");` | Ô bên trên trống; đuốc soi sáng 10 ô, quân đi xuyên qua được. |

Không xây được công trình lên điểm tài nguyên.
Sau khi tạo quân mới, gọi `bot.select` với id đã đặt, ví dụ `bot.select("r1");`, để điều khiển quân đó.
API đầy đủ `GameBot` (`selectUnit`, `move`, `attack`, `attackNearest`, `attackAt`…) vẫn dùng được khi `Main` hiện thực `BotProgram`.

Nếu không có mục tiêu trên đường bắn trong tầm, server trả `TARGET_NOT_FOUND`.
Đạn giữ tọa độ của mục tiêu tại lúc khai hỏa, đi từng ô ngang hoặc dọc bám theo đường thẳng tới đích, mỗi nhịp 3 ô, và không đổi hướng khi mục tiêu di chuyển.
Đạn không đi chéo nên không lọt qua khe giữa hai công trình đặt chéo nhau.
Đá chặn mọi đường đạn; nó chỉ mất máu khi chính nó là mục tiêu, còn quân khác ngoài thợ và xe nỏ ngắm vào đá thì nhận lỗi `ROCK_NEEDS_WORKER_OR_SIEGE`.
Quân địch bước vào ô đạn đang bay cũng bị trúng đạn.
Công trình địch trên đường bay chặn đạn và nhận sát thương; công trình biến mất khi HP về 0.
TOWER tự bắn mục tiêu địch gần nhất trong phạm vi 5 ô và mỗi tháp khai hỏa tối đa một lần mỗi giây.
Đạn của mọi quân và tháp bay xuyên quân, nhà chính và công trình đồng minh mà không gây sát thương hay dừng lại.
Viewer dùng model riêng cho từng loại quân và công trình; nhãn trên model là ID thực tế, trỏ chuột vào để xem ID đầy đủ kèm `HP/HP tối đa`.

### Cách khác — chạy kịch bản có sẵn

Nếu muốn thử nhanh mà không viết Java, mở một cửa sổ PowerShell khác và chạy một kịch bản:

```powershell
.\scripts\run-demo.ps1 ResourceBuilderBot
```

| Tên thay vào lệnh | Điều quan sát được |
|---|---|
| `BlueBot` | Quân xanh di chuyển. |
| `RedBot` | Quân đỏ di chuyển. |
| `WinningScenario` | Đội xanh hạ đủ năm HQ phe SWARM và thắng. |
| `ReinforcementBot` | Khai thác tài nguyên, tạo quân mới rồi điều khiển quân đó. |
| `ResourceBuilderBot` | Quân tới điểm tài nguyên, khai thác và xây doanh trại. |

Khởi động lại máy chủ trước mỗi kịch bản độc lập.

## <img src="images/models/melee.png" width="28" alt=""> 5. Các khả năng người chơi có thể sử dụng

### Quân, công trình và tài nguyên

Số liệu lấy từ `game-server/src/main/resources/game-rules.yml`; chạy `node scripts/capture-guide-images.mjs` để cập nhật bảng và ảnh khi luật hoặc hình vẽ đổi.
Thời gian tính bằng nhịp; ở tốc độ mặc định 4 nhịp mỗi giây, một nhịp là 250 ms.

<!-- model-table:start -->
| Hình | Loại | Vai trò | HP | Sát thương | Tầm | Giá | Thời gian (nhịp) |
|---|---|---|---|---|---|---|---|
| <img src="images/models/worker.png" width="48" alt="WORKER"> | Thợ (`WORKER`) | Khai thác và xây công trình; HQ tạo ra. | 25 | 3 | 1 | 50 thịt | đi 2, đánh 4, luyện 12 |
| <img src="images/models/melee.png" width="48" alt="MELEE"> | Kiếm sĩ (`MELEE`) | Đánh 8 ô xung quanh, kể cả ô chéo; BARRACKS tạo ra. | 45 | 6 | 1 | 60 thịt, 20 gỗ | đi 2, đánh 4, luyện 16 |
| <img src="images/models/ranged.png" width="48" alt="RANGED"> | Cung thủ (`RANGED`) | Bắn xa hơn quân cận chiến; BARRACKS tạo ra. | 30 | 5 | 4 | 45 thịt, 25 gỗ | đi 2, đánh 5, luyện 18 |
| <img src="images/models/siege.png" width="48" alt="SIEGE"> | Xe nỏ (`SIEGE`) | Sát thương cao, tốn cả thịt và gỗ, quay theo hướng đi; BARRACKS tạo ra. Chiếm 2×2 ô. Mỗi phát trúng mọi địch trong 4 ô; `bot.hit()` chọn 4 ô nhiều địch nhất, ưu tiên quân, còn ngắm ô thì ô đó là góc dưới bên trái. Gây ×2 sát thương lên công trình. | 50 | 18 | 8 | 80 thịt, 150 gỗ | đi 4, đánh 10, luyện 30 |
| <img src="images/models/boss.png" width="48" alt="BOSS"> | Trùm hang (`BOSS`) | Trung lập, do map script đặt; đuổi đánh quân trong 4 ô, không đánh công trình, hết mục tiêu thì về chỗ canh. Chiếm 2×2 ô. | 300 | 15 | 1 | — | mỗi 4 nhịp một hành động |
| <img src="images/models/hq.png" width="48" alt="HQ"> | Nhà chính (`HQ`) | Tạo WORKER; mất HQ là đội thua. | 1500 | — | — | — | — |
| <img src="images/models/barracks.png" width="48" alt="BARRACKS"> | Trại lính (`BARRACKS`) | Tạo MELEE, RANGED và SIEGE. | 600 | — | — | 150 gỗ | xây 40 |
| <img src="images/models/tower.png" width="48" alt="TOWER"> | Tháp (`TOWER`) | Tự bắn mục tiêu địch trong tầm, mỗi phát cách nhau 1 giây. | 450 | 6 | 5 | 100 gỗ | xây 32 |
| <img src="images/models/wall.png" width="48" alt="WALL"> | Tường (`WALL`) | Chặn đường đi và đạn của địch. | 300 | — | — | 10 gỗ | xây 8 |
| <img src="images/models/bridge.png" width="48" alt="BRIDGE"> | Cầu (`BRIDGE`) | Chỉ xây trên sông; quân đi qua được, đạn bay qua; chỉ thợ (đội nào cũng được) phá được, cầu sập thì quân trên cầu chết đuối. | 150 | — | — | 40 gỗ | xây 16 |
| <img src="images/models/mine.png" width="48" alt="MINE"> | Địa lôi (`MINE`) | Phe địch không thấy; quân bất kỳ bước lên thì nổ trên 3×3 ô: thợ, kiếm sĩ và cung thủ chết ngay, xe nỏ, công trình và nhà chính mất 30 máu. | 1 | 30 | 3×3 | 10 gỗ, 20 lưu huỳnh | xây 8 |
| <img src="images/models/torch.png" width="48" alt="TORCH"> | Đuốc (`TORCH`) | Soi sáng 10 ô; quân mọi đội đi xuyên qua và ánh sáng không bị đuốc che; quân phe khác bước lên thì tắt; bị ngắm đánh trúng thì vỡ, còn `hit()` tự chọn mục tiêu và tháp canh bỏ qua đuốc. | 1 | — | — | 10 gỗ, 5 lưu huỳnh | xây 4 |
| <img src="images/models/rock.png" width="48" alt="ROCK"> | Đá (`ROCK`) | Trung lập, do map script đặt; cùng màu vách hang, mép phát sáng cam; chặn quân và đạn; chỉ thợ (tự tìm bằng `bot.hit()`) và xe nỏ (phải ngắm) phá được; không hiện thanh máu, vỡ không rơi tài nguyên. | 6 | — | — | — | thợ 2 giây, xe nỏ 1 phát |
| <img src="images/models/wood.png" width="48" alt="WOOD"> | Mỏ gỗ (`WOOD`) | Mỗi lệnh khai thác lấy 8 gỗ. | — | — | — | — | khai thác 4 |
| <img src="images/models/meat.png" width="48" alt="MEAT"> | Mỏ thịt (`MEAT`) | Mỗi lệnh khai thác lấy 8 thịt. | — | — | — | — | khai thác 4 |
| <img src="images/models/sulfur.png" width="48" alt="SULFUR"> | Mỏ lưu huỳnh (`SULFUR`) | Mỗi lệnh khai thác lấy 8 lưu huỳnh; dùng để chế tạo địa lôi. | — | — | — | — | khai thác 4 |
| <img src="images/models/projectile.png" width="48" alt="PROJECTILE"> | Mũi tên (`PROJECTILE`) | Bay mỗi nhịp 3 ô theo đường thẳng tới ô đích, xuyên qua đồng minh; sát thương theo quân bắn. | — | — | — | — | — |
<!-- model-table:end -->

### Bản đồ và hệ tọa độ

![Các vùng trên bản đồ 12×12](images/board-12-zones.png)

1. **HQ** của đội 1, đặt ở góc bản đồ.
2. **Mỏ gỗ** gần HQ nhất.
3. **Mỏ thịt** gần HQ nhất.
4. **Bãi trống** giữa bản đồ, nơi hai bên dễ chạm trán.
5. **Đường tiến quân** tới HQ địch xa nhất.

![Các vùng trên bản đồ 50×50](images/board-50-zones.png)

Bản đồ 50×50 có 10 đội, HQ đặt ở góc và dọc mép bản đồ.

1. **Căn cứ** của đội 1: HQ, quân thợ và hai mỏ riêng của đội.
2. **Vùng giữa** bản đồ.
3. **Đường tiến quân** tới HQ địch xa nhất.

![Hệ tọa độ, hướng đi và đường đạn](images/board-12-coords.png)

- Gốc `(0,0)` là ô trên cùng bên trái; `x` tăng sang phải, `y` tăng xuống dưới.
- `UP` giảm `y`, `DOWN` tăng `y`, `LEFT` giảm `x`, `RIGHT` tăng `x`.
- Các ô đỏ là đường đạn từ ô viền trắng tới đích: mỗi bước đi một ô ngang hoặc dọc, bám sát đường thẳng.

### Quan sát trận đấu

![Màn trận đấu](images/ui-arena.png)

1. **Bản đồ:** lăn chuột để phóng to, kéo để di chuyển; rê chuột lên đối tượng để xem tên, ID và HP.
2. **Phóng to:** nút −/+ và **Vừa khung**.
3. **Thông tin trận** (nút góc trên bên trái): trạng thái, mã trận, tốc độ, lượt cập nhật, đội thắng và nhịp mô phỏng.
4. **Tài nguyên:** gỗ, thịt và lưu huỳnh của đội mình.
5. **Lực lượng:** số quân trên giới hạn, số quân từng loại, số công trình từng loại và bảng giá của trận; bấm bot trên bản đồ để xem hàng chờ lệnh.
6. **Chạy** (góc trên bên trái), chỉ người chơi thấy: gửi `Main.java` đã lưu qua Desktop.
7. **Kết quả chạy** (dưới bản đồ): lỗi biên dịch, output và kết quả từng lệnh của lần chạy gần nhất.

Mỗi phe chỉ thấy trong ánh đuốc của mình: tháp canh soi 12 ô, nhà chính, đuốc và các công trình khác soi 10 ô, thợ 7 ô, kiếm sĩ và cung thủ 4 ô, xe nỏ 8 ô, đồng minh cùng phe chung tầm nhìn.
Ánh sáng không xuyên vật cản: ô cấm, đá và mọi công trình, kể cả nhà chính và công trình đang xây, làm tối phần phía sau; mặt quay về phía nguồn sáng vẫn được soi.
Quân, sông, cầu, địa lôi, đuốc và mỏ không chặn ánh sáng; phá vật cản thì phía sau sáng ra.
Ngoài vùng sáng bản đồ tối đi, chỉ còn địa hình, mỏ và công trình địch đã thấy; mỏ chưa từng được chiếu sáng thì ẩn hẳn; `bot.state()` cũng chỉ có những gì phe mình thấy.
Khán giả thấy toàn bản đồ và chọn **Tầm nhìn** ở góc trên bên trái để xem như một đội.

Nút **Hướng dẫn** mở bảng ở góc trên bên phải, liệt kê lệnh Java cho từng việc: chọn bot, đi, tấn công, khai thác, xuất quân, xây dựng, kèm chức năng của lệnh; mục **Chi tiết** ghi điều kiện, các ý cần biết và lệnh mẫu.

- [x] Mở bản đồ và xem trạng thái kết nối.
- [x] Xem vị trí, tên, loại quân và HP của từng quân.
- [x] Xem nhà chính của 10 đội và điểm sinh lực còn lại.
- [x] Xem điểm tài nguyên cùng số lượng còn lại; mỏ đã thấy mà nay ngoài vùng sáng hiện `?`, mỏ hết thì mờ đi.
- [x] Không thấy quân, công trình và mũi tên của phe địch ngoài ánh đuốc của phe mình; công trình địch đã thấy vẫn hiện mờ.
- [x] Khán giả đổi **Tầm nhìn** giữa toàn bản đồ và từng đội.
- [x] Xem số gỗ, thịt và lưu huỳnh hiện có của đội mình trong mục Tài nguyên.
- [x] Không nhận được kho tài nguyên của đội khác, kể cả đồng minh.
- [x] Bấm vào quân, HQ hoặc công trình của đội mình để xem hàng chờ lệnh và xóa toàn bộ lệnh đang chờ.
- [x] Xem lệnh bị từ chối trong khung Kết quả chạy, kèm lý do.
- [x] Xem BARRACKS, TOWER và WALL trên bản đồ.
- [x] Xem thanh máu dưới mỗi quân, HQ và công trình: xanh trên 60 %, vàng trên 30 %, đỏ khi thấp hơn.
- [x] Xem đèn ở góc trên bên phải bot của đội mình: xám là rảnh, xanh là còn lệnh chờ, cam là vừa bị từ chối lệnh.
- [x] Đọc số cột phía trên và số hàng bên trái bản đồ để đếm ô khi viết lệnh MOVE.
- [x] Phóng to bằng lăn chuột, nút −/+ ở góc dưới bên phải hoặc phím `+`, `-`; bấm **Vừa khung** hoặc phím `0` để xem cả bản đồ; kéo chuột để di chuyển.
- [x] Xem quân trượt sang ô mới, nháy đỏ kèm số HP mất khi trúng đòn, vỡ thành mảnh khi bị phá; HQ bị phá để lại tàn tích mờ.
- [x] Xem đạn bay từ quân bắn tới mục tiêu.
- [ ] Ẩn tab rồi quay lại khi trận đang chạy: bản đồ nhảy thẳng tới trạng thái mới, không chạy bù hiệu ứng.
- [x] Theo dõi số lần thay đổi trạng thái của trận đấu.
- [x] Theo dõi đội thắng khi toàn bộ HQ của phe đối phương bị phá hủy.

### Di chuyển và chờ lượt

- [x] Chọn quân đang điều khiển.
- [x] Di chuyển quân lên một ô.
- [x] Di chuyển quân sang phải một ô.
- [x] Di chuyển quân xuống một ô.
- [x] Di chuyển quân sang trái một ô.
- [x] Chờ một lượt mà không đổi vị trí.
- [x] Bị từ chối khi đi ra ngoài bản đồ.
- [x] Bị từ chối khi đi vào ô đã bị chiếm.

### Tấn công và kết thúc trận

- [x] Tấn công quân đối phương trong tầm.
- [x] Tấn công nhà chính đối phương trong tầm.
- [x] Gọi `bot.hit()` để tự đánh địch gần nhất, ưu tiên quân; không có ai thì bot đứng yên một nhịp.
- [x] Gọi `bot.hit(x, y)` để bắn chéo vào đối tượng ở ô chỉ định trong tầm.
- [x] Nhìn thấy projectile di chuyển theo nhịp mô phỏng mặc định 250 ms.
- [x] Làm giảm HP của mục tiêu.
- [x] Hạ quân đối phương khi HP về 0.
- [x] Phá nhà chính và kết thúc trận.
- [x] Bị từ chối khi tấn công đồng đội, mục tiêu không tồn tại hoặc mục tiêu ngoài tầm.
- [x] Quân RANGED có tầm tấn công xa hơn loại cơ bản.
- [x] Quân SIEGE gây sát thương cao hơn loại cơ bản.

### Tạo thêm quân

- [x] Tạo quân mới cạnh nhà chính của đội mình.
- [x] Đặt tên cho quân mới.
- [x] Tạo các loại WORKER, MELEE, RANGED và SIEGE.
- [x] Quân SIEGE chiếm footprint 2×2 khi tạo và di chuyển.
- [x] Chọn quân mới theo mã riêng và điều khiển độc lập.
- [x] Bị từ chối khi vượt giới hạn số quân của đội.
- [x] Bị từ chối khi tạo loại quân không được hỗ trợ.

### Khai thác tài nguyên

- [x] Đưa WORKER tới điểm tài nguyên.
- [x] Khai thác khi quân đứng trong khoảng cách cho phép.
- [x] Nhận tài nguyên vào kho của đội.
- [x] Làm giảm lượng tài nguyên còn lại tại node.
- [x] Bị từ chối khi đứng quá xa node.
- [x] Bị từ chối khi node đã hết tài nguyên.

### Xây dựng

- [x] Xây BARRACKS cạnh quân đang điều khiển.
- [x] Xây TOWER cạnh quân đang điều khiển.
- [x] Xây WALL cạnh quân đang điều khiển.
- [x] Trừ đúng chi phí xây dựng khỏi kho tài nguyên.
- [x] Bị từ chối khi không đủ tài nguyên.
- [x] Bị từ chối khi ô xây ngoài bản đồ, đã bị chiếm hoặc không kề quân.
- [~] Công trình có vị trí, loại và HP, nhưng chưa sản xuất quân hoặc tự phòng thủ.

### Giới hạn khi chơi

- [x] Mỗi bot chạy một lệnh khi xong lệnh trước; lệnh khác xếp hàng chờ.
- [x] Mỗi bot giữ tối đa 40 lệnh chờ; lần gửi vượt giới hạn bị từ chối phần của bot đó.
- [x] Hai chương trình cùng điều khiển một đội nối lệnh vào chung hàng chờ của từng bot.
- [x] Lệnh lỗi chỉ bỏ các lệnh sau của cùng bot trong cùng lần gửi.
- [x] Trận kết thúc thì mọi hàng chờ được xóa.

### Account, lobby và dữ liệu đã lưu

- [x] Đăng ký account và đăng nhập để nhận session token.
- [x] Join BLUE hoặc RED trước khi dùng session token điều khiển quân.
- [x] Năm account cùng team điều khiển chung state và chung hàng chờ của từng bot.
- [x] Account thứ sáu bị từ chối khi team đã đủ chỗ.
- [x] Reconnect nhận lại snapshot mới nhất; `matchId` tách biệt giữa các match.
- [x] Snapshot được ghi vào H2 qua Flyway migration.
- [x] State đã lưu được nạp lại và tiếp tục revision, processed command cùng simulation state.
- [x] Bấm **Chạy** trên trang trận đấu để Desktop biên dịch và chạy `Main.java` đã lưu bằng phiên đăng nhập web; lỗi và kết quả từng lệnh hiện trong khung **Kết quả chạy**.
- [~] Bấm **Chơi màn hướng dẫn** ở sảnh và đi hết 20 bước; test máy tự chơi đi hết màn, chạy thật code mẫu qua Desktop mới kiểm tới bước 12.
- [x] Vào phòng chờ chỉ cần mã trận; người mới ngồi ghế khán giả rồi chọn ô trống, khi trận đã chạy thì không đổi vị trí được.
- [~] Demo token `blue-token`/`red-token` vẫn dùng được cho `match-default`.

## <img src="images/models/mine.png" width="28" alt=""> 6. Những khả năng chưa có

- [ ] Công trình tự sản xuất quân; TOWER đã tự bắn trong tầm 5.
- [x] Hai match chạy đồng thời với route WebSocket riêng và endpoint tick latency.
- [~] Load gate 400 match-tick đã có trong test; chưa phải benchmark production nhiều máy.
- [ ] Matchmaking, xác minh email, quên mật khẩu, quản lý/thu hồi session.
- [ ] Backup, HA và database production.
- [ ] Kiểm tra hình ảnh trên nhiều trình duyệt hoặc thiết bị.

## <img src="images/models/wall.png" width="28" alt=""> 7. Mẫu ghi nhận một lần kiểm thử

### Thông tin lần kiểm thử

- Ngày/giờ:
- Người kiểm thử:
- Nhánh và commit:
- Hệ điều hành:
- Trình duyệt:
- Đội và token:
- Kết quả: `[ ] ĐẠT` `[ ] ĐẠT CÓ GIỚI HẠN` `[ ] KHÔNG ĐẠT`

### Danh sách hành động

- [ ] Kết nối vào đội.
- [ ] Di chuyển lên, phải, xuống hoặc trái.
- [ ] Chờ lượt.
- [ ] Tấn công quân hoặc nhà chính.
- [ ] Tạo quân mới.
- [ ] Chọn và điều khiển quân mới.
- [ ] Khai thác điểm tài nguyên.
- [ ] Xây BARRACKS, TOWER hoặc WALL.
- [ ] Thử một hành động không hợp lệ và xác nhận trạng thái không đổi.
- [ ] Chạy kịch bản thắng hoặc kịch bản xây dựng.

### Ghi nhận kết quả

| Hành động | Kết quả | Trạng thái trước/sau | Thông báo lỗi | Bằng chứng |
|---|---|---:|---|---|
| Kết nối | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Di chuyển | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Chờ lượt | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Tấn công | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Tạo quân | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Khai thác | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Xây dựng | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |
| Hành động không hợp lệ | `[ ] ĐẠT` `[ ] KHÔNG ĐẠT` |  |  |  |

## <img src="images/models/tower.png" width="28" alt=""> 8. Kiểm tra tự động trước khi kiểm tra bằng tay

```powershell
.\scripts\test-all.ps1
```

Không kết luận rằng hình ảnh, thao tác thực tế hoặc khả năng chịu tải đã đạt chỉ dựa trên kiểm tra tự động.
Mỗi phase mới phải cập nhật phần khả năng người chơi, cách điều khiển, kịch bản và mẫu ghi nhận trong tài liệu này.
