# BÁO CÁO PHÂN HỆ & PHÂN CHIA CÔNG VIỆC NHÓM 4 THÀNH VIÊN — MY WALLET (CLIENT – SERVER TCP SOCKET)

Tài liệu đặc tả chi tiết các phân hệ chức năng, quy trình xử lý thực tế đối chiếu trực tiếp từ mã nguồn hệ thống **My Wallet** và kế hoạch phân công / tự động đẩy mã nguồn lên Git cho nhóm **4 thành viên**.

> **Kiến trúc cốt lõi:** Hệ thống chạy **Standalone Client – Server có nối kết bằng TCP Socket thuần** (`java.net.ServerSocket` / `java.net.Socket` cổng **`9090`** + CSDL **MySQL `:3307`**), **tuyệt đối không dùng HTTP/HTTPS, không Web Server, không REST API** (`spring.main.web-application-type: none`, không nhúng Tomcat/WebMVC).

---

## 1. Giới thiệu phân hệ (Nhóm chức năng)

Hệ thống tách bạch 2 chương trình độc lập giao tiếp hoàn toàn qua luồng byte TCP trên cổng `9090`:

1. **Phân hệ Lõi Mạng TCP, Bảo mật & Phiên duy nhất (`TcpWalletServer` + `Security`)**:
   - Lắng nghe kết nối bằng `ServerSocket(9090)` theo chu trình `socket() → bind() → listen() → accept() → read() → write() → close()`.
   - Tách 3 `ThreadPoolExecutor` có ngưỡng tối đa để chống quá tải (`tcp-dispatch` 8..64, `tcp-admin` 4..32, `tcp-user` 8..64).
   - Giới hạn kích thước gói tin đọc vào (`readLineBounded`, tối đa `10 MB` -> trả `PAYLOAD_TOO_LARGE` tránh tràn bộ nhớ).
   - Tường lửa chặn theo `IP` & `ClientId`, `Rate Limit` theo phút/IP, mã hóa mật khẩu `BCrypt`, phiên JWT duy nhất `Single-Session` + `HEARTBEAT` (`10s` idle), chống dò mật khẩu **Brute-Force** (sai `5` lần liên tiếp khóa `60s` -> trả `LOGIN_LOCKED`).
2. **Phân hệ Giao dịch Chuỗi / File Ảnh & Định vị (`Transactions` + `Camera` + `Location`)**:
   - Hỗ trợ Thêm (`ADD_TRANSACTION`), Sửa (`UPDATE_TRANSACTION` tự động hoàn số dư ví cũ và cộng/trừ ví mới), Xóa (`DELETE_TRANSACTION` hoàn số dư ví), Tìm kiếm/Lọc đa tiêu chí (`Duyệt giao dịch`).
   - Hỗ trợ chụp ảnh hóa đơn bằng Webcam (`CameraCapturePanel`) nén JPEG gửi chuỗi Data URL (`FILE` packet) qua TCP lưu bảng `HinhAnhGiaoDich` và tự động lấy vị trí Wi-Fi phần cứng (`wlanapi.dll`) qua `DesktopLocationHelper`.
3. **Phân hệ Ví tiền, Chuyển khoản & Ngân sách lũy kế (`Wallets` + `Budget Rollover`)**:
   - Tạo/Sửa/Xóa nguồn tiền (`Wallet`, `Bank`, `EWALLET`), chuyển tiền giữa các tài khoản (`TRANSFER` đảm bảo nguyên tử `@Transactional`).
   - Tab `Tài khoản & Ví tiền` thống kê theo `Tháng này | Năm nay | Tất cả`, điều hướng `< tháng/năm >`, tính tỷ lệ tiết kiệm.
   - Tab `Ngân sách` quản lý hạn mức theo danh mục và hỗ trợ **Ngân sách lũy kế (`Budget Rollover`)** với 2 chế độ: `POSITIVE_ONLY` (chỉ cộng phần dư tháng trước sang tháng sau) và `BOTH` (cộng dư & trừ phần vượt).
4. **Phân hệ Thống kê Trực quan, Bản đồ & Xuất Excel `.xlsx` (`Analytics` + `Map` + `XlsxExporter`)**:
   - Biểu đồ Donut & đường chi tiêu `Graphics2D` (`AnalyticsChartPanel`) đúng màu & icon từng danh mục (`Ăn uống`, `Mua sắm`, `Di chuyển`, `Cà phê`, `Giải trí`, `Sức khỏe`, `Giáo dục`, `Hóa đơn`, `Khác`, `Lương`, `Quà tặng`, `Thưởng`).
   - Bản đồ phân bố chi tiêu (`SpendingMapPanel`) và bộ xuất sao kê **Excel `.xlsx` 2 sheet** thuần Java OOXML (`XlsxExporter`: `Sao ke giao dich` + `Tai khoan & Ngan sach`).
5. **Phân hệ Quản trị Hệ thống Từ xa (`AdminPanel` qua luồng `tcp-admin`)**:
   - Dành riêng cho tài khoản `role = ADMIN` gồm 6 màn hình: Tổng quan (`DASH`), Quản lý User (`USERS` + Nhật ký hành vi user + Export Excel), Danh mục (`CATS`), Tiền tệ (`CURR`), Phản hồi (`FB`), Nhật ký & Cấu hình hệ thống (`SYS`: chế độ bảo trì, `Single-Session`).
6. **Phân hệ Giám sát Server Console (`TcpServerDesktopFrame` — UI/UX Pro Max)**:
   - Giao diện Apple iOS/macOS có điều hướng bàn phím & Focus Ring WCAG AA với 4 trang: **Tổng quan** (sơ đồ kết nối sống `Clients ⇄ Server ⇄ MySQL`, 4 KPI, biểu đồ lưu lượng/độ trễ), **Clients** (online, tường lửa IP/ClientID, Rate Limit, công tắc `Remote Admin TCP`, cảnh báo Brute-Force & Thread Pool), **Nhật ký** (Terminal phân màu, Packet Inspector & **`Xuất XLSX`**), **Kiểm thử** (Checklist 4 tiêu chí, Benchmark 10–80 luồng Socket, Giả lập gửi chuỗi TCP thô) + nút **`Sao lưu DB (.json)`**.

---

## 2. Chức năng chi tiết theo phân hệ

| STT | Phân hệ | Mã lệnh TCP chính | Mô tả hoạt động |
|---|---|---|---|
| 1 | **Kết nối & Xác thực** | `PING`, `GET_OVERVIEW`, `REGISTER`, `LOGIN`, `LOGOUT`, `HEARTBEAT`, `CHANGE_PASSWORD` | Kiểm tra cổng `9090`, đăng ký tạo mặc định ví `Wallet` + `Bank`, đăng nhập JWT phiên duy nhất, khóa tạm `60s` nếu sai mật khẩu 5 lần. |
| 2 | **Tổng quan & Giao dịch** | `GET_DASHBOARD`, `ADD_TRANSACTION`, `SYNC_TRANSACTIONS`, `UPDATE_TRANSACTION`, `DELETE_TRANSACTION` | Tải toàn bộ dashboard qua 1 lệnh TCP; Thêm/Sửa/Xóa giao dịch kèm ảnh hóa đơn & tọa độ, tự cân đối số dư ví liên quan. |
| 3 | **Ví tiền & Ngân sách lũy kế** | `GET_WALLETS`, `CREATE_WALLET`, `UPDATE_WALLET`, `DELETE_WALLET`, `TRANSFER`, `GET_BUDGETS`, `SET_BUDGET`, `DELETE_BUDGET` | Quản lý ví, chuyển khoản nội bộ, đặt hạn mức tháng có bật/tắt **lũy kế** (`rolloverEnabled`, `carryOverMode`, `startMonth`). |
| 4 | **Danh mục & Hồ sơ** | `GET_CATEGORIES`, `CREATE_CATEGORY`, `DELETE_CATEGORY`, `UPDATE_PROFILE`, `GET_CURRENCIES`, `GET_NOTIFICATIONS`, `MARK_NOTIFICATION_READ`, `SEND_REVIEW`, `GET_REVIEWS` | Thêm danh mục cá nhân chọn màu/icon, xóa danh mục cá nhân, cập nhật họ tên & ảnh đại diện Base64, đọc thông báo, gửi đánh giá. |
| 5 | **Quản trị Admin (`@admin`)** | `ADMIN_OVERVIEW`, `ADMIN_USERS`, `ADMIN_UPDATE_USER`, `ADMIN_DELETE_USER`, `ADMIN_SEND_NOTIFY`, `ADMIN_CATEGORIES`, `ADMIN_SAVE_CATEGORY`, `ADMIN_CURRENCIES`, `ADMIN_SAVE_CURRENCY`, `ADMIN_FEEDBACKS`, `ADMIN_UPDATE_FEEDBACK`, `ADMIN_SYSTEM_OVERVIEW`, `ADMIN_UPDATE_SETTING`, `ADMIN_USER_ACTIVITIES` | Chỉ thực thi trên luồng `tcp-admin` khi bật `Remote Admin TCP`; ghi log thao tác user (`NhatKyNguoiDung`) và nhật ký quản trị (`AdminAudit`). |

---

## 3. Mô đun & File mã nguồn thực tế (`src`)

### 3.1. Phía Server (`backend/src/main/java/com/mywallet/`) & Launcher
Đóng gói tại `backend/target/my-wallet-backend-0.0.1-SNAPSHOT.jar`, khởi chạy bằng [start-server.bat](file:///f:/my-wallet/start-server.bat).

| Nhóm mô đun | File thực tế trong `src` | Chức năng đảm nhận |
|---|---|---|
| **Khởi động & Cấu hình** | [MyWalletApplication.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/MyWalletApplication.java)<br>[application.yml](file:///f:/my-wallet/backend/src/main/resources/application.yml)<br>[AdminBootstrapRunner.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/config/AdminBootstrapRunner.java)<br>[start-server.bat](file:///f:/my-wallet/start-server.bat) | Chạy Spring `WebApplicationType.NONE`, kết nối MySQL `:3307`, tự khởi động XAMPP MySQL & tạo DB `my_wallet_db`, nạp tài khoản `@admin`. |
| **Lõi TCP Socket** | [TcpWalletServer.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/tcp/TcpWalletServer.java)<br>[TcpCommandProcessor.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/tcp/TcpCommandProcessor.java) | Tiếp nhận socket, tường lửa IP/ClientID, `Rate Limit`, giới hạn dòng `10 MB`, 3 `ThreadPoolExecutor`, điều phối toàn bộ lệnh TCP & `@Transactional` nghiệp vụ. |
| **Giao diện Server** | [TcpServerDesktopFrame.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/tcp/TcpServerDesktopFrame.java) | Cửa sổ Apple iOS/macOS Console: Sơ đồ trực tiếp, KPI, Sparkline, Clients/Firewall, Nhật ký & Packet Inspector `.xlsx`, Backup DB `.json`, Benchmark đa luồng. |
| **Bảo mật & Giám sát** | [JwtService.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/security/JwtService.java)<br>[SecurityConfig.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/security/SecurityConfig.java)<br>[ServerMonitorService.java](file:///f:/my-wallet/backend/src/main/java/com/mywallet/admin/service/ServerMonitorService.java) | Ký & giải mã JWT (`HS256`), băm mật khẩu `BCrypt`, theo dõi nhật ký Logback & lưu lượng kết nối TCP. |
| **CSDL & Migration** | 12 cặp Entity/Repository (`modules/users`, `wallets`, `transactions`, `transactionimages`, `categories`, `budgets`, `currencies`, `notifications`, `reviews`, `system/*`)<br>Flyway `V1__init_schema.sql` → `V8__budget_rollover.sql` | Quản lý 12 thực thể: `NguoiDung`, `ViTien`, `GiaoDich`, `HinhAnhGiaoDich`, `DanhMuc`, `NganSach` (có `rollover_enabled`, `carry_over_mode`), `TienTe`, `ThongBao`, `DanhGiaUngDung`, `NhatKyQuanTri`, `CauHinhHeThong`, `NhatKyNguoiDung`. |
| **Kiểm thử tự động** | [MyWalletApplicationTests.java](file:///f:/my-wallet/backend/src/test/java/com/mywallet/MyWalletApplicationTests.java)<br>[TcpWalletServerTest.java](file:///f:/my-wallet/backend/src/test/java/com/mywallet/tcp/TcpWalletServerTest.java) | Kiểm thử JUnit 5 cho Socket `PING`, tường lửa `IP_BLOCKED`, `readLineBounded`, JWT, xuất `.xlsx` gói tin. |

### 3.2. Phía Desktop Client (`desktop-client/src/main/java/com/mywallet/client/`)
Đóng gói tại `desktop-client/target/my-wallet-client.jar`, khởi chạy bằng [start-client.bat](file:///f:/my-wallet/start-client.bat) hoặc bấm **`+ Mở Client`** trên Server Console.

| Nhóm mô đun | File thực tế trong `src` | Chức năng đảm nhận |
|---|---|---|
| **Khởi chạy & Mạng TCP** | [MyWalletClientApp.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/MyWalletClientApp.java)<br>[TcpClientTransport.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/net/TcpClientTransport.java)<br>[DesktopLocationHelper.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/net/DesktopLocationHelper.java)<br>[TcpConfigDialog.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/TcpConfigDialog.java) | Giao tiếp TCP Socket tới `IP:9090`, gửi `HEARTBEAT`, lưu trace 5 bước, đo ping xác nhận kết nối, định vị Wi-Fi Windows `wlanapi.dll`. |
| **Giao diện chính User** | [AuthPanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/AuthPanel.java)<br>[MainWorkspacePanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/MainWorkspacePanel.java)<br>[BottomNavPill.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/BottomNavPill.java)<br>[Theme.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/Theme.java)<br>[RootSheetDialog.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/RootSheetDialog.java) | Đăng nhập/Đăng ký; 5 tab điều hướng Apple iOS: Trang chủ (`HOME`), Thống kê (`ANALYTICS`), Tài khoản & Ví (`WALLETS`), Ngân sách lũy kế & Duyệt giao dịch (`TXS`), Hồ sơ (`PROFILE`). |
| **Biểu đồ, Bản đồ, Camera & Excel** | [HomeCalendarWidget.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/HomeCalendarWidget.java)<br>[AnalyticsChartPanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/AnalyticsChartPanel.java)<br>[SpendingMapPanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/SpendingMapPanel.java)<br>[CameraCapturePanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/CameraCapturePanel.java)<br>[XlsxExporter.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/XlsxExporter.java) | Lịch thu/chi, biểu đồ Donut màu danh mục, bản đồ chi tiêu, chụp hóa đơn Webcam, xuất sao kê Excel `.xlsx` 2 sheet không cần POI. |
| **Quản trị Admin trên Client** | [AdminPanel.java](file:///f:/my-wallet/desktop-client/src/main/java/com/mywallet/client/ui/AdminPanel.java) | Phân hệ quản trị từ xa hiển thị khi đăng nhập tài khoản `ADMIN`, có nhật ký thao tác từng User và xuất báo cáo Excel. |

---

## 4. Luồng chính xử lý (Socket & Nghiệp vụ)

```mermaid
sequenceDiagram
    participant C as Desktop Client (Socket)
    participant D as Dispatch Pool (tcp-dispatch)
    participant P as Admin / User Worker Pool
    participant A as TcpCommandProcessor
    participant DB as MySQL (:3307)

    C->>D: connect(ServerIP, 9090) + write(JSON UTF-8 + '\n')
    D->>D: readLineBounded(<=10MB) + Check IP / ClientID Firewall
    alt Bị chặn Firewall hoặc quá tải / >10MB
        D-->>C: write(IP_BLOCKED / CLIENT_BLOCKED / PAYLOAD_TOO_LARGE) & close()
    else Hợp lệ
        D->>P: Phân luồng tcp-admin-N (ADMIN_*) hoặc tcp-user-N
        P->>A: Kiểm tra RateLimit, Brute-Force Lock, JWT Single-Session
        A->>DB: Thực thi @Transactional JPA (Ví, Giao dịch, Ngân sách lũy kế)
        DB-->>A: Kết quả đồng bộ MySQL
        A-->>P: Ghi NhatKyNguoiDung & đóng gói Response + clientAddr
        P-->>C: write(JSON + '\n') & close()
        P-->>ServerUI: Cập nhật Topology, KPI, Sparkline & Nhật ký 5 bước
    end
```

---

## 5. Hoạt động trên Client kết nối đến Server & Database

1. **Khởi động Server:** Chạy [`start-server.bat`](file:///f:/my-wallet/start-server.bat) → script tự bật XAMPP MySQL, chờ tới khi cổng `3307` sẵn sàng, tạo DB `my_wallet_db` nếu chưa có, dọn cổng `9090`, chạy Flyway `V1`–`V8` và mở cửa sổ **My Wallet TCP Server** hiển thị IP LAN (`<LAN_IP>:9090`).
2. **Kết nối Client (1 máy hoặc nhiều máy LAN):** Bấm **`+ Mở Client`** trên cửa sổ Server hoặc chạy [`start-client.bat`](file:///f:/my-wallet/start-client.bat). Nhập `IP LAN : 9090` trong hộp thoại `Cấu hình Kết nối TCP Socket` → `probePing()` kiểm tra `PING` thành công trước khi lưu.
3. **Lưu trữ tập trung tuyệt đối:** Chỉ Server nắm kết nối JDBC tới MySQL `:3307`; Client chỉ cầm duy nhất phiên bản đóng gói giao diện Swing + TCP `Socket`.

---

## 6. Phân chia công việc nhóm 4 thành viên (Theo đúng mã nguồn thực tế)

| Thành viên | Vai trò & Nhánh Git đề xuất | Phân hệ & Chức năng phụ trách | File `src` phụ trách chính |
|---|---|---|---|
| **Thành viên 1**<br>*(Nhóm trưởng — Mạng & Bảo mật)* | `feat/tv1-tcp-core-security` | - Thiết kế giao thức gói tin TCP Socket `:9090` & phân loại luồng (`STRING`, `FILE`, `SESSION`, `SYSTEM`).<br>- Triển khai 3 `ThreadPoolExecutor` có ngưỡng, giới hạn payload `readLineBounded` (`10 MB`), tường lửa IP/ClientID, `Rate Limit`.<br>- Cài đặt JWT `Single-Session`, `BCrypt`, chống Brute-Force Login (`LOGIN_LOCKED`), viết script `start-server.bat` / `start-client.bat` & JUnit 5 test. | - `backend/src/main/java/com/mywallet/MyWalletApplication.java`<br>- `backend/src/main/java/com/mywallet/tcp/TcpWalletServer.java`<br>- `backend/src/main/java/com/mywallet/security/*`<br>- `backend/src/main/java/com/mywallet/config/AdminBootstrapRunner.java`<br>- `backend/src/main/java/com/mywallet/admin/service/ServerMonitorService.java`<br>- `backend/src/test/java/com/mywallet/**`<br>- `start-server.bat`, `start-client.bat`, `backend/pom.xml`, `backend/src/main/resources/application.yml` |
| **Thành viên 2**<br>*(CSDL MySQL & Nghiệp vụ Backend)* | `feat/tv2-db-business-logic` | - Thiết kế CSDL MySQL 12 bảng & viết toàn bộ Flyway migrations (`V1` → `V8`).<br>- Xây dựng nghiệp vụ `@Transactional`: Đăng ký tạo 2 ví mặc định, Thêm/Sửa/Xóa giao dịch cân số dư ví, Chuyển tiền giữa tài khoản (`TRANSFER`), Lưu ảnh hóa đơn JPEG.<br>- Cài đặt **Ngân sách lũy kế (`Budget Rollover`)** 2 chế độ (`POSITIVE_ONLY`, `BOTH`), Nhật ký hành vi User (`NhatKyNguoiDung`) và Sao lưu toàn bộ DB `.json`. | - `backend/src/main/resources/db/migration/V1..V8*.sql`<br>- `backend/src/main/java/com/mywallet/modules/**`<br>- `backend/src/main/java/com/mywallet/tcp/TcpCommandProcessor.java` |
| **Thành viên 3**<br>*(Desktop Client UI/UX & Tiện ích)* | `feat/tv3-client-ui-ios` | - Xây dựng tầng vận chuyển TCP phía Client (`TcpClientTransport`, `HEARTBEAT`), hộp cấu hình IP:Port (`probePing`), định vị Wi-Fi phần cứng `DesktopLocationHelper`.<br>- Thiết kế giao diện Client Apple iOS HIG (`Theme`, `RootSheetDialog`, `BottomNavPill`): Đăng nhập/Đăng ký, Trang chủ & Lịch (`HomeCalendarWidget`), Biểu đồ Donut (`AnalyticsChartPanel`), Bản đồ (`SpendingMapPanel`), Camera hóa đơn.<br>- Làm CRUD giao dịch/ví/danh mục (chọn màu/icon, xóa danh mục cá nhân), Tab **Ngân sách lũy kế** (mục 4) & Bộ xuất Excel `.xlsx` 2 sheet (`XlsxExporter`). | - `desktop-client/pom.xml`<br>- `desktop-client/src/main/java/com/mywallet/client/MyWalletClientApp.java`<br>- `desktop-client/src/main/java/com/mywallet/client/net/*`<br>- `desktop-client/src/main/java/com/mywallet/client/ui/AuthPanel.java`, `MainWorkspacePanel.java`, `Theme.java`, `RootSheetDialog.java`, `BottomNavPill.java`, `TcpConfigDialog.java`, `HomeCalendarWidget.java`, `AnalyticsChartPanel.java`, `SpendingMapPanel.java`, `CameraCapturePanel.java`, `XlsxExporter.java` |
| **Thành viên 4**<br>*(Server Console, Admin Client & Tài liệu)* | `feat/tv4-server-console-admin` | - Thiết kế cửa sổ giám sát Server Apple iOS/macOS Console (`TcpServerDesktopFrame`) chuẩn **UI/UX Pro Max** (tương phản WCAG AA, phím tắt `Ctrl+1..4`/`F5`, focus ring): Sơ đồ sống, KPI, Sparkline, Firewall, Remote Admin toggle, Packet Inspector, Xuất `.xlsx`, Sao lưu DB `.json`, Benchmark 10–80 luồng & Giả lập gửi chuỗi TCP thô.<br>- Xây dựng toàn bộ giao diện Quản trị từ xa `AdminPanel.java` (6 phân hệ: Dashboard, Users + Nhật ký User + Export Excel, Danh mục, Tiền tệ, Phản hồi, Hệ thống).<br>- Tổng hợp báo cáo kỹ thuật (`BAO_CAO_PHAN_HE.md`, `README.md`) & kịch bản kiểm thử trình bày bảo vệ. | - `backend/src/main/java/com/mywallet/tcp/TcpServerDesktopFrame.java`<br>- `desktop-client/src/main/java/com/mywallet/client/ui/AdminPanel.java`<br>- `BAO_CAO_PHAN_HE.md`, `README.md`, `.gitignore` |

---

## 7. Quy trình & Script tự động đẩy lên Git nhóm 4 người

Repository hiện tại đã trỏ remote `origin` tới `https://github.com/phamvulinh18/My-Wallet-ver2.git`. Nhóm có thể làm việc song song theo mô hình **4 Feature Branches → Pull Request → `main`**, hoặc dùng script PowerShell tự động bên dưới để chia commit chuẩn theo đúng phạm vi từng thành viên và đẩy cả 4 nhánh + nhánh `main` lên GitHub.

### 7.1. Quy ước Commit Message tiếng Việt chuẩn của nhóm
Mỗi commit ghi rõ bằng **tiếng Việt có dấu**, liệt kê đầy đủ: **(1) Tính năng thêm mới**, **(2) Sửa đổi / tối ưu gì**, **(3) Giao diện & kiểm thử**:
- `[TV1][tính năng] ...` — Thành viên 1 (Lõi TCP Socket `:9090`, Bảo mật, Test & Script khởi chạy)
- `[TV2][tính năng] ...` — Thành viên 2 (CSDL MySQL V1-V8, Nghiệp vụ Ví/Giao dịch/Ngân sách lũy kế)
- `[TV3][tính năng] ...` — Thành viên 3 (Desktop Client TCP, Giao diện Apple iOS, Xuất Excel XLSX)
- `[TV4][tính năng] ...` — Thành viên 4 (Giao diện Server Console UI/UX Pro Max, Admin 6 phân hệ & Tài liệu)

### 7.2. Script PowerShell tự động chia nhánh, commit tiếng Việt chi tiết & đẩy lên Git nhóm (`origin`)

> Lưu ý: Chạy tại thư mục gốc `f:\my-wallet`. Có thể đổi `--author="..."` thành tên/email GitHub của 4 bạn để lịch sử commit chia đúng 4 thành viên.

```powershell
# Chạy trong PowerShell tại f:\my-wallet
$ErrorActionPreference = "Stop"

# Tạm cất thay đổi chưa commit ở android-app (nếu có) để tránh vướng khi chuyển nhánh
$hasAndroidDirty = [bool](git status --porcelain -- android-app)
if ($hasAndroidDirty) {
  git stash push -u -m "temp-android-app" -- android-app
}

git checkout main

# 1) Nhánh Thành viên 1 - Lõi TCP Socket, Bảo mật, Test & Launcher
git checkout -B feat/tv1-tcp-core-security
git add -A -- `
  backend/pom.xml `
  backend/src/main/resources/application.yml `
  backend/src/main/java/com/mywallet/MyWalletApplication.java `
  backend/src/main/java/com/mywallet/tcp/TcpWalletServer.java `
  backend/src/main/java/com/mywallet/common `
  backend/src/main/java/com/mywallet/security `
  backend/src/main/java/com/mywallet/config `
  backend/src/main/java/com/mywallet/admin `
  backend/src/test `
  start-server.bat start-client.bat
if (git diff --cached --name-only) {
  git commit --author="ThanhVien1 <tv1@mywallet.vn>" `
    -m "[TV1][tính năng] Xây dựng lõi Server TCP Socket cổng 9090 thuần Java, bảo mật và kiểm thử tự động" `
    -m "- Sửa kiến trúc từ Web/HTTP sang thuần TCP ServerSocket: gỡ REST controller/JwtAuthFilter cũ, cấu hình WebApplicationType.NONE trong application.yml." `
    -m "- Thêm 3 ThreadPoolExecutor có giới hạn ngưỡng (dispatch 8..64, admin 4..32, user 8..64), giới hạn gói tin readLineBounded tối đa 10 MB chống tràn RAM." `
    -m "- Thêm Firewall chặn IP & ClientID, Rate Limit theo phút, Single-Session JWT + Heartbeat và AdminBootstrapRunner." `
    -m "- Nâng cấp start-server.bat (tự dò XAMPP C/D, chờ MySQL 3307 sẵn sàng, tự tạo DB my_wallet_db), sửa start-client.bat dùng đường dẫn tương đối và thêm 6 unit test JUnit 5 trong TcpWalletServerTest."
}
git push -u origin feat/tv1-tcp-core-security --force-with-lease

# 2) Nhánh Thành viên 2 - CSDL MySQL, Flyway V1-V8 & Nghiệp vụ Ví/Ngân sách lũy kế
git checkout main
git checkout -B feat/tv2-db-business-logic
git add -A -- `
  backend/src/main/resources/db/migration `
  backend/src/main/java/com/mywallet/modules `
  backend/src/main/java/com/mywallet/tcp/TcpCommandProcessor.java
if (git diff --cached --name-only) {
  git commit --author="ThanhVien2 <tv2@mywallet.vn>" `
    -m "[TV2][tính năng] CSDL MySQL Flyway V1-V8, nghiệp vụ giao dịch hoàn số dư, ngân sách lũy kế và nhật ký User" `
    -m "- Thêm migration V3..V8: chuẩn hóa UTF-8 danh mục/tiền tệ, bảng AdminAudit/AppSetting/UserActivityEntity (NhatKyNguoiDung), gieo đủ 12 danh mục Thu/Chi và thêm rollover_enabled/carry_over_mode cho bảng NganSach." `
    -m "- Gỡ các RestController cũ trong modules/*, xử lý toàn bộ nghiệp vụ @Transactional qua TCP trong TcpCommandProcessor." `
    -m "- Thêm sửa giao dịch UPDATE_TRANSACTION (hoàn số dư ví cũ, cập nhật ví mới), sửa ví UPDATE_WALLET, chuyển tiền TRANSFER, xóa danh mục cá nhân và xuất sao lưu toàn bộ DB (.json)." `
    -m "- Thêm tính năng Ngân sách lũy kế (POSITIVE_ONLY cộng dư, BOTH cộng dư & trừ lố), chống Brute-Force đăng nhập sai 5 lần khóa 60s (LOGIN_LOCKED) và ghi log hành vi User."
}
git push -u origin feat/tv2-db-business-logic --force-with-lease

# 3) Nhánh Thành viên 3 - Desktop Client TCP, Giao diện Apple iOS & Xuất Excel XLSX
git checkout main
git checkout -B feat/tv3-client-ui-ios
git add -A -- `
  desktop-client/pom.xml `
  desktop-client/src/main/resources `
  desktop-client/src/main/java/com/mywallet/client/MyWalletClientApp.java `
  desktop-client/src/main/java/com/mywallet/client/net `
  desktop-client/src/main/java/com/mywallet/client/ui/AuthPanel.java `
  desktop-client/src/main/java/com/mywallet/client/ui/MainWorkspacePanel.java `
  desktop-client/src/main/java/com/mywallet/client/ui/Theme.java `
  desktop-client/src/main/java/com/mywallet/client/ui/RootSheetDialog.java `
  desktop-client/src/main/java/com/mywallet/client/ui/BottomNavPill.java `
  desktop-client/src/main/java/com/mywallet/client/ui/TcpConfigDialog.java `
  desktop-client/src/main/java/com/mywallet/client/ui/HomeCalendarWidget.java `
  desktop-client/src/main/java/com/mywallet/client/ui/AnalyticsChartPanel.java `
  desktop-client/src/main/java/com/mywallet/client/ui/SpendingMapPanel.java `
  desktop-client/src/main/java/com/mywallet/client/ui/CameraCapturePanel.java `
  desktop-client/src/main/java/com/mywallet/client/ui/XlsxExporter.java
if (git diff --cached --name-only) {
  git commit --author="ThanhVien3 <tv3@mywallet.vn>" `
    -m "[TV3][tính năng] Hoàn thiện Desktop Client TCP thuần và thiết kế lại giao diện phong cách Apple iOS HIG" `
    -m "- Giao tiếp TCP thuần qua TcpClientTransport (kèm Heartbeat, probePing trong TcpConfigDialog) và định vị Wi-Fi phần cứng Windows trong DesktopLocationHelper (gỡ hoàn toàn HTTP)." `
    -m "- Giao diện UI Apple iOS Light Grouped đồng bộ màu/icon cho toàn bộ 12+ danh mục trên Trang chủ, Lịch HomeCalendarWidget, Biểu đồ Donut AnalyticsChartPanel và Bản đồ SpendingMapPanel." `
    -m "- Nâng cấp tab 3 (Tài khoản & Ví tiền với Tháng này/Năm nay/Tất cả, sheet chuyển tiền & sửa ví) và chuyển tab 4 sang Quản lý ngân sách lũy kế | Duyệt giao dịch." `
    -m "- Bổ sung sửa giao dịch, xóa & chọn màu/icon danh mục cá nhân, click thống kê Hồ sơ nhảy tab, chụp ảnh Webcam JPEG và bộ xuất sao kê Excel .xlsx 2 sheet thuần Java (XlsxExporter)."
}
git push -u origin feat/tv3-client-ui-ios --force-with-lease

# 4) Nhánh Thành viên 4 - Server Console UI/UX Pro Max, AdminPanel & Báo cáo
git checkout main
git checkout -B feat/tv4-server-console-admin
git add -A -- `
  backend/src/main/java/com/mywallet/tcp/TcpServerDesktopFrame.java `
  backend/src/main/resources/static `
  backend/src/main/resources/templates `
  desktop-client/src/main/java/com/mywallet/client/ui/AdminPanel.java `
  BAO_CAO_PHAN_HE.md README.md .gitignore
if (git diff --cached --name-only) {
  git commit --author="ThanhVien4 <tv4@mywallet.vn>" `
    -m "[TV4][tính năng] Thiết kế lại Server Console chuẩn UI/UX Pro Max, phân hệ Admin 6 màn hình và tài liệu nhóm" `
    -m "- Giao diện Server Console (TcpServerDesktopFrame) Apple iOS/macOS có tương phản WCAG AA, focus ring 2px, phím tắt Ctrl+1..4/F5, sơ đồ kết nối sống, 4 KPI, biểu đồ lưu lượng/độ trễ." `
    -m "- Thêm nút Sao lưu DB (.json), nâng xuất Packet Inspector sang Excel .xlsx, hiển thị Thread Pool & cảnh báo khóa Brute-Force, công tắc Remote Admin TCP và benchmark 10-80 luồng." `
    -m "- Xây dựng giao diện AdminPanel trên Client với 6 phân hệ (Tổng quan, Người dùng + Nhật ký hành vi + Export Excel, Danh mục, Tiền tệ, Phản hồi, Hệ thống) loại bỏ tài khoản ADMIN khỏi thống kê User." `
    -m "- Dọn thư mục static/templates/file rác cũ, cập nhật .gitignore và viết đầy đủ báo cáo phân hệ + quy trình Git 4 thành viên trong BAO_CAO_PHAN_HE.md."
}
git push -u origin feat/tv4-server-console-admin --force-with-lease

# 5) Hợp nhất 4 nhánh về main và đẩy lên origin/main
git checkout main
git merge --no-ff feat/tv1-tcp-core-security -m "Gộp nhánh TV1: Lõi TCP Socket 9090, bảo mật & kiểm thử tự động"
git merge --no-ff feat/tv2-db-business-logic -m "Gộp nhánh TV2: CSDL MySQL V1-V8, nghiệp vụ ví, giao dịch & ngân sách lũy kế"
git merge --no-ff feat/tv3-client-ui-ios -m "Gộp nhánh TV3: Desktop Client giao diện Apple iOS, bản đồ, camera & xuất Excel XLSX"
git merge --no-ff feat/tv4-server-console-admin -m "Gộp nhánh TV4: Server Console UI/UX Pro Max, Admin 6 phân hệ & báo cáo"
git push origin main

if ($hasAndroidDirty) {
  git stash pop
}
```

### 7.3. Quy trình làm việc hàng ngày khi 4 thành viên tự code & push tiếp
1. Trước khi code: `git checkout main && git pull origin main`, sau đó chuyển sang nhánh riêng `git checkout -b feat/tvX-<ten-tinh-nang>`.
2. Kiểm tra build không lỗi trước khi push:
   - Phía Server: `cd backend && .\mvnw.cmd clean test package` (yêu cầu pass `6/6` tests).
   - Phía Client: `cd desktop-client && ..\backend\mvnw.cmd clean package` (`EXIT=0`).
3. Commit & Push lên nhánh riêng (`git push -u origin feat/tvX-...`), tạo Pull Request vào `main` để Nhóm trưởng kiểm tra xung đột rồi Merge.
