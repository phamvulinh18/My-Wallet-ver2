# Tiến Trình Phát Triển Dự Án My Wallet

Tài liệu theo dõi trạng thái triển khai các tính năng, giao diện và logic hệ thống (Android App, Backend API, Database, Web Admin).

*Cập nhật lần cuối: 23/11/2026*

---

## 🎨 Design System & UI Tokens
- [x] Màu chủ đạo: `#6D57FA` (Primary Purple) & `#D7DAFC` (Soft Purple Accent)
- [x] Nền Dark Mode: `#121316` (Background Dark), `#1E2024` (Card Dark), `#282A30` (Input / Item Surface)
- [x] **Font chữ iOS SF Pro Typography**: `-apple-system, BlinkMacSystemFont, "SF Pro Rounded", "SF Pro Display", "SF Pro Text", "Nunito", sans-serif-medium`
- [x] **Tiêu chuẩn icon Apple SF Symbols**: 100% Vector Drawable / SVG chuẩn Apple (`house.fill`, `chart.pie.fill`, `doc.text.fill`, `creditcard.fill`, `person.fill`, `moon.fill`, `magnifyingglass`, `ellipsis`, `tray.fill`, `chevron.left`, `chevron.right`, `bag.fill`, `fork.knife`, `camera.fill`, `plus...` — tuyệt đối không dùng emoji)

---

## 📱 1. Android Mobile App (`android-app`)

### Giao diện Khởi tạo & Onboarding
- [x] Khởi tạo cấu trúc dự án Android (Gradle 9.5, compileSdk 37, minSdk 26, ViewBinding, Java 21)
- [x] Dựng màn hình thiết lập ban đầu (Onboarding / Profile Setup):
  - [x] Avatar gradient `#D7DAFC` ➔ `#6D57FA` + icon Camera SVG + nút thêm ảnh SVG:
    - [x] Tích hợp bộ chọn ảnh từ bộ sưu tập (Image Picker)
    - [x] Validation kiểm tra kích thước ảnh: **tối đa dưới 6MB** (thông báo lỗi chi tiết nếu vượt dung lượng, cập nhật ảnh avatar bo tròn nếu hợp lệ)
  - [x] Trường nhập họ tên người dùng (Edit text bo góc)
  - [x] Lựa chọn Tiền tệ (Kho tiền tệ toàn diện ISO 4217 với hơn 35+ quốc gia khắp Châu Á, Châu Âu, Châu Mỹ, Châu Đại Dương, Trung Đông, Châu Phi) kèm cờ quốc gia dạng SVG vector
  - [x] **Bottom Sheet Dialog chọn Tiền tệ**:
    - [x] Danh sách đầy đủ toàn cầu: VND, USD, EUR, JPY, GBP, KRW, CNY, SGD, THB, MYR, IDR, PHP, INR, TWD, HKD, CAD, BRL, MXN, ARS, CHF, RUB, SEK, NOK, DKK, PLN, TRY, AUD, NZD, AED, SAR, QAR, ILS, ZAR, EGP...
    - [x] 100% Cờ quốc gia thiết kế dạng SVG Vector sắc nét, không dùng emoji
    - [x] Nút "Xong" góc trên bên phải đóng sheet
    - [x] Thanh tìm kiếm (Search bar) dạng viên thuốc nổi ở dưới thuận tiện thao tác 1 tay
    - [x] Bộ lọc tìm kiếm tức thì theo: Tên quốc gia tiếng Việt, tên tiền tệ tiếng Anh, mã tiền tệ ISO (gõ "nhật", "yên", "jpy", "hàn", "krw", "usd", "anh", "đức"...)
  - [x] Lựa chọn Ngôn ngữ (Tiếng Việt, English, 日本語, 한국어, Français...) dạng thanh cuộn ngang kèm cờ SVG vector và hiệu ứng viền chọn `#6D57FA`
  - [x] **Bottom Sheet Dialog chọn Ngôn ngữ nói (Voice Input)**:
    - [x] Nút "Đóng" dạng pill ở góc trên bên trái
    - [x] Tiêu đề căn giữa "Ngôn ngữ nói" + mô tả hướng dẫn
    - [x] Danh sách ngôn ngữ giọng nói kèm ví dụ thực tế (English: "lunch twenty dollars", Tiếng Việt: "ăn trưa 50k", 日本語: "ランチ 1500円", 한국어: "점심 만 오천원", 简体中文: "午餐 250块", 繁體中文: "午餐 250塊"...)
    - [x] Vùng item được chọn có nền tím than `#2D2B3D` và dấu tick tròn tím `#6D57FA` ở bên phải đúng theo ảnh mẫu
  - [x] Nút bấm hành động chính "Bắt đầu" (Primary Button) -> Điều hướng mở chuỗi 6 màn hình giới thiệu tính năng
- [x] **Chuỗi 6 màn hình giới thiệu tính năng (Onboarding Feature Carousel)**:
  - [x] 100% Biểu tượng Vector SVG nhiều màu sắc rực rỡ, không dùng emoji
  - [x] **Đã loại bỏ toàn bộ nhãn PRO** (phù hợp với bản ứng dụng phát triển)
  - [x] Slide 1: **"Mọi ví tiền trong một chỗ"** (Ví tiền, thẻ tín dụng, sổ tiết kiệm, khoản vay)
  - [x] Slide 2: **"Nhìn lại để tiêu tốt hơn"** (Thống kê xu hướng, lịch chi tiêu, xuất báo cáo)
  - [x] Slide 3: **"Chụp một tấm, ghi xong ngay"** (Quét hóa đơn thông minh, clip ngắn, ghi chú vị trí)
  - [x] Slide 4: **"Tiền chung, chia cho rõ ràng"** (Chia bill, quản lý ngân sách gia đình, nhắn tin)
  - [x] Slide 5: **"Đặt ngân sách, giữ đúng kế hoạch"** (Ngân sách chu kỳ, quỹ tiết kiệm, tự động ghi định kỳ)
  - [x] Slide 6: **"Ghi nhanh mọi lúc mọi nơi"** (Widget màn hình chính, lối tắt nhanh, nhắc nhở hóa đơn)
  - [x] Nút "Bỏ qua" góc trên bên phải để vào thẳng ứng dụng
  - [x] Thanh chỉ số 6 dấu chấm (Dots indicator) chuyển động mượt mà
  - [x] Nút gradient tím hồng "Tiếp tục" / "Bắt đầu ngay" ở dưới đáy
- [x] Xây dựng Live Preview HTML tương tác thời gian thực
- [x] Đóng gói và cập nhật bản build APK tự động (`my-wallet-debug.apk`)
- [x] **Hệ thống Custom Toast Notification cao cấp (`AppToast`)**:
  - [x] Thiết kế giao diện Toast dạng viên thuốc (Pill shape), bo góc 24dp, nền kính mờ `#1E2024` viền stroke `#3A3C44`.
  - [x] Tích hợp bộ icon Vector SVG trạng thái: Success (xanh lá `#00E676`), Error (đỏ `#FF5252`), Info (tím `#6D57FA`).
  - [x] **Vị trí hiển thị nổi góc trên bên phải màn hình (Top-Right)** theo đúng chỉ thị.
  - [x] Đồng bộ hiệu ứng mượt mà trên Live Preview Web.
- [x] **Màn hình Trang chủ Dashboard (`HomeActivity`)**:
  - [x] Header: Lời chào buổi tối kèm trăng khuyết SVG ("Chúc ngủ ngon"), Tên người dùng hiển thị to nổi bật, 2 nhãn trạng thái ("Hôm nay chưa chi tiêu" & "3/3"), Avatar người dùng ở góc trên bên phải.
  - [x] Bộ lọc thời gian dạng viên thuốc: "Ngày" / "Tháng ⊞" chuyển đổi linh hoạt.
  - [x] Nút chức năng Tìm kiếm và Tùy chọn bổ sung bo tròn.
  - [x] 2 thẻ tóm tắt tài chính: **Chi** (icon mũi tên đỏ) & **Thu** (icon mũi tên xanh) kèm biểu tượng con mắt.
  - [x] Bộ chọn tài khoản dạng pill: "Tất cả", "Wallet", "Bank".
  - [x] **Chế độ xem Ngày (Day Mode) & Lọc giao dịch**:
    - [x] **Thiết kế khối chọn ngày siêu gọn (Compact Date Picker Card)** chuẩn theo ảnh mẫu mới với bo góc bo viền sang trọng.
    - [x] **Mũi tên HÀNG TRÊN** (`<` và `>`): Lướt ngày tiếp theo hoặc ngày trước đó (+/- 1 ngày), tự động cập nhật tiêu đề ngày và dải thứ tương ứng.
    - [x] **Nút HOÀN TÁC** (`⟲`): Nút tròn màu xanh bên phải giúp bấm quay nhanh về ngày hiện tại.
    - [x] **Mũi tên HÀNG DƯỚI** (`<` và `>`): **Giữ nguyên thứ đã chọn**, lướt sang tuần tiếp theo hoặc quay lại tuần trước đúng ngày thứ hôm đó (+/- 7 ngày).
    - [x] **Dải 7 ngày trong tuần**: Hiển thị 7 cột đều tăm tắp vừa khít chiều ngang màn hình (THỨ 2 đến CN), thứ đang chọn có nền pill xanh dương `#60A5FA` bo góc nổi bật.
    - [x] **Khi có giao dịch**: Hiển thị danh sách thẻ giao dịch gồm icon danh mục có viền màu glow (Mua sắm, Ăn uống), nhãn camera SVG nếu có ảnh đính kèm, thông tin ví & giờ giao dịch, số tiền âm/dương đỏ rực, cùng tổng chi cập nhật tương ứng.
    - [x] **Khi KHÔNG có giao dịch**: Hiển thị Empty State với biểu tượng hộp thư rỗng SVG (`ic_inbox_empty`) và dòng chữ *"Không có giao dịch"*, tổng chi trở về `0đ`.
  - [x] **Khối Lịch tháng dạng lưới & Điều hướng tháng động**:
    - [x] **Mũi tên `<` và `>` ở tiêu đề tuần**: Bấm chuyển tới tháng tiếp theo hoặc lùi về tháng trước đó.
    - [x] **Watermark số tháng bo tròn chuẩn Apple (100% VectorDrawable SF Pro Rounded)**:
      - [x] Thiết kế vector nét vẽ cong đầu tròn (Pill-like stroke, `stroke-linecap: round`, `stroke-linejoin: round`, độ dày 38dp) mô phỏng chính xác 100% theo ảnh mẫu iOS cho toàn bộ 12 tháng (`wm_month_1.xml` đến `wm_month_12.xml`).
      - [x] **Căn giữa tuyệt đối (Mathematical Exact Centering)**: Tự động tính toán tọa độ `translateX` và `translateY` chính xác theo từng chữ số đơn và đôi, số tháng luôn nằm ngay chính giữa tâm lịch (cả chiều ngang lẫn chiều dọc).
      - [x] **Bao phủ toàn màn hình, không bị khoảng trống**: Tối ưu kích thước ô lịch, tăng chiều cao thở của dải ngày và neo nút FAB `+` xuống góc dưới bên phải màn hình (trên thanh navigation bar), giúp giao diện trải đều cân đối, loại bỏ hoàn toàn khoảng trống thừa bên dưới.
    - [x] **Tự động tính toán lại toàn bộ lưới ngày trong tháng**: Tính chính xác ngày đầu tiên của tháng rơi vào thứ mấy (từ T2 đến CN) và số ngày tối đa của tháng (28/29/30/31 ngày).
    - [x] **Huy hiệu giao dịch nổi bật**: Ngày có giao dịch (như ngày 23/11) hiển thị biểu tượng túi mua sắm viền hồng glow kèm badge `+1` và dấu chấm xanh bên dưới; ngày tương lai hiển thị vòng tròn mờ tối giản.
    - [x] Khi bấm vào ngày bất kỳ trong lịch tháng sẽ lập tức chuyển sang chế độ Ngày của ngày đó.
    - [x] Hàng tiêu đề thứ trong tuần: `< T2 T3 T4 T5 T6 T7 CN >`.
    - [x] Danh sách các ngày từ 1 đến 30 với nút tròn dấu `+` và chỉ số ngày ở dưới.
    - [x] Đánh dấu ngày hiện tại (ngày 23) với chữ xanh dương `#60A5FA` và dấu chấm xanh nổi bật.
    - [x] Nút nổi tròn màu xanh (Floating Action Button) có dấu `+` lớn ở góc dưới bên phải lịch để thêm nhanh giao dịch.
  - [x] Thanh điều hướng dưới đáy (Floating Bottom Navigation Bar) 5 mục: Trang chủ (Home), Biểu đồ phân tích (Analytics), Hóa đơn (Receipt), Thẻ/Ví (Card), Cá nhân (Profile).
- [ ] Màn hình chọn mở rộng Ngôn ngữ nói

### Xác thực & Tài khoản (Auth)
- [ ] Màn hình Đăng ký tài khoản (Register)
- [ ] Màn hình Đăng nhập (Login)
- [ ] Màn hình Quên mật khẩu / Đổi mật khẩu
- [ ] Tích hợp SharedPreferences / DataStore lưu Token JWT

### Quản lý Ví & Giao dịch (Core Features)
- [ ] Màn hình Trang chủ (Dashboard tổng quan số dư, biến động thu chi)
- [ ] Màn hình Quản lý danh sách Ví tiền (Ví tiền mặt, Ví ngân hàng, Ví điện tử)
- [ ] Màn hình Thêm / Sửa / Xóa giao dịch (Thu, Chi, Chuyển tiền)
- [ ] Màn hình Đính kèm hóa đơn / ảnh chụp giao dịch
- [ ] Màn hình Quản lý danh mục thu / chi (Categories)
- [ ] Màn hình Quản lý ngân sách (Budgets)
- [ ] Màn hình Báo cáo & Thống kê biểu đồ (Reports & Charts)

### 🎨 Tinh chỉnh Giao diện Pastel Sáng & Hệ Thống Icon / Nút Bấm Chuẩn Root (30/11/2026)
- [x] **Giao diện Chụp ảnh Avatar Chuyên nghiệp (`CameraActivity` & CameraX)**:
  - Khi ấn vào dấu cộng (+) hoặc ảnh đại diện ở màn hình thiết lập: Mở giao diện máy ảnh toàn màn hình khớp 100% theo mẫu thiết kế thực tế:
    - Khung ngắm máy ảnh (Viewfinder) bo góc tròn mềm mại ở dưới (`28dp`).
    - Nút chuyển đổi đèn Flash (Tắt / Bật / Tự động) ở góc trên bên trái.
    - Nút lật máy ảnh trước / sau (Flip camera) ở góc trên bên phải.
    - Thanh trượt zoom nổi trên khung ngắm: `.5x`, `1x` (vàng nổi bật), `2x`.
    - Nút chụp ảnh (Shutter) vòng tròn viền gradient phát sáng (Cyan ➔ Magenta) viền trắng.
    - Nút dạng viên thuốc "Chọn từ thư viện" (kèm icon thư viện tím) cho phép chọn ảnh từ máy.
    - Nút "Bỏ qua ảnh" ở dưới cùng để hủy thao tác.
    - Tự động kiểm tra dung lượng ảnh (< 6MB), lưu ảnh chụp và cập nhật tức thì vào vòng tròn avatar đại diện kèm thông báo thành công.
  - Loại bỏ hoàn toàn các mã màu đen / xám tối (`#232630`, `#282A32`, `#3A3D4A`, `#3E424C`, `#F21E2024`, v.v.).
  - Màn hình Onboarding / Profile (`MainActivity`): Ô chọn ngôn ngữ nền `#EBF4FC`, viền `#3B82F6`; nút (+) avatar đổi sang xanh `#3B82F6` viền trắng.
  - Dialog Bottom Sheet & Toast: Nền sáng `#FFFFFF` / `#F0F6FD`, viền `#D4E5F7`, thanh kéo `#CBD5E1`.
- [x] **Làm nổi bật icon (High Contrast & Sharpness)**:
  - Hero Icon trung tâm: Đổi thành màu trắng tinh khiết (`#FFFFFF`) có độ tương phản tuyệt đối trên nền vòng tròn gradient.
  - 3 Icon tính năng trong thẻ intro: Thiết kế thành các huy hiệu tròn màu sắc sống động (`#38BDF8`, `#0284C7`, `#0D9488`...) với biểu tượng vector màu trắng bên trong rõ nét, không còn bị mờ nhạt.
- [x] **Đồng bộ toàn bộ nút bấm hành động về màu Root**:
  - Nút "Tiếp tục" trong màn Intro đổi từ dải màu tím/hồng sang chuẩn màu xanh root (`#60A5FA` -> `#3B82F6`), đồng bộ 100% với nút "Bắt đầu", nút FAB và các nút chính trong ứng dụng.

---

## 🖥️ 2. Backend REST API (`backend`)
- [x] Cấu trúc dự án Spring Boot 4.1.2 + Maven
- [ ] Cấu hình Spring Security + JWT Authentication
- [ ] Module User & Profile API
- [ ] Module Wallet & Currency API
- [ ] Module Category API
- [ ] Module Transaction API
- [ ] Module Budget API
- [ ] Module Report & Analytics API
- [ ] Module File Upload API (Avatar, Invoice Images)

---

## 🗄️ 3. Cơ sở dữ liệu (`database` / Flyway)
- [ ] Thiết kế ERD hoàn chỉnh
- [ ] Flyway Migration Scripts:
  - [ ] Bảng `users` & `roles`
  - [ ] Bảng `currencies` & `exchange_rates`
  - [ ] Bảng `wallets`
  - [ ] Bảng `categories`
  - [ ] Bảng `transactions` & `transaction_images`
  - [ ] Bảng `budgets`
  - [ ] Bảng `notifications` & `reviews`

---

## 🌐 4. Web Quản trị Admin (Thymeleaf)
- [ ] Giao diện Đăng nhập quản trị viên
- [ ] Dashboard số liệu thống kê người dùng, giao dịch toàn hệ thống
- [ ] Trang Quản lý người dùng
- [ ] Trang Quản lý danh mục & tiền tệ hệ thống
