# BÁO CÁO TỔNG HỢP DỰ ÁN TRAVEL VN
> **Ngày lập báo cáo:** 15/12/2026  
> **Dự án:** Travel VN (Android Java + Node.js Backend)  
> **Thư mục mã nguồn:** `e:\ltdd\App-Travel-Vn-main\App-Travel-Vn-main`

---

## PHẦN 1 — LỊCH SỬ ĐẦY ĐỦ CÁC YÊU CẦU TỪ ĐẦU ĐẾN HIỆN TẠI

Tổng cộng có **20 lượt trao đổi** xuyên suốt quá trình cải tiến ứng dụng, sửa lỗi máy ảo, nâng cấp tính năng và chuẩn hóa dữ liệu địa điểm:

| # | Thời gian | Nội dung bạn đã nhắn | Kết quả đã thực hiện |
| :-: | --- | --- | --- |
| 1 | 03/12/2026 00:13 | *"bạn cải tiến app này giúp tôi"* | Rà soát toàn bộ mã nguồn Android & server, phân tích điểm yếu về CRUD, bản đồ lộ trình, chế độ khách và dữ liệu địa điểm, đề xuất lộ trình nâng cấp. |
| 2 | 03/12/2026 00:17 | Yêu cầu làm 2 hạng mục: **(1) Bổ sung thao tác Sửa/Xóa cốt lõi** (chuyến đi, hoạt động, chi tiêu, đổi tên thành viên, hành lý tùy chỉnh, nhật ký, tài liệu) và **(2) Bản đồ lộ trình dùng đủ 10.528 địa điểm & phóng to ghim khi bấm**. | Hoàn thiện toàn bộ CRUD trong `MainActivity.java`; xây dựng `PlaceIndex.java` (chỉ mục địa điểm bộ nhớ đệm); nâng cấp `RouteActivity.java` & `assets/route/index.html` để bấm điểm dừng sẽ focus/highlight ghim + nút Maps riêng + lưu tọa độ `coords:<tripId>`. |
| 3 | 03/12/2026 00:41 | *"bạn là tiếp ý 3 đi"* | Mở khóa **chế độ khách (Guest mode)** đầy đủ cho Trang chủ, Hỏi AI, Khám phá, Thống kê, Công nợ, Đánh giá; mở rộng ảnh bìa `destinationPhoto()` phủ 25+ tỉnh/thành. |
| 4 | 03/12/2026 00:43 | *"bạn còn ý tưởng phát triển và hoàn thiện không"* | Đề xuất các gói nâng cấp tiếp theo (Combo tối ưu lộ trình, AI offline, sao lưu/khôi phục JSON, ảnh nhật ký…). |
| 5 | 03/12/2026 00:44 | *"2 đi"* | Triển khai **Combo 2**: nâng cấp **Trợ lý AI offline** (`LocalTravelGuide.java`, `AssistantActivity.java`) tra cứu đủ 70 khu vực, lưu lịch sử chat theo chuyến (`chat:<tripId>`), nút `+ Thêm địa điểm`; thêm **Tối ưu thứ tự lộ trình** (Nearest-Neighbor + 2-opt); tạo **`TripBackup.java`** sao lưu/khôi phục toàn bộ hoặc xuất/nhập từng chuyến `.json`; hỗ trợ **đính kèm & xem trước ảnh trong Nhật ký**. |
| 6 | 03/12/2026 00:54 | *(+ ảnh)* *"sao tôi chạy trên adroid app studio, nó có màn mình đen , k chạy app được v"* | Chẩn đoán nguyên nhân máy ảo `Pixel 6 API 37` bị treo Quick Boot snapshot (`animation-leash of starting_reveal`). |
| 7 | 03/12/2026 01:01 | *"bạn fix lại lỗi dó giúp giúp tôi"* | Xóa snapshot lỗi và cập nhật `Pixel_6.avd\config.ini` (`fastboot.forceColdBoot=yes`, `hw.gpu.mode=auto`, `hw.ramSize=3072`). |
| 8 | 03/12/2026 01:08 | *(+ ảnh)* *"này là sao"* | Phát hiện PowerShell ghi UTF-8 BOM vào `config.ini` khiến Android Studio Device Manager báo `Failed to parse properties`. |
| 9 | 03/12/2026 01:09 | *"fixx giúp sau"* | Ghi lại `config.ini` chuẩn UTF-8 không BOM, xác minh máy ảo khởi động và chạy Travel VN bình thường. |
| 10 | 03/12/2026 08:50 | *"còn vấn đề về dữ liệu các địa điểm"* | Kiểm toán toàn diện `places-vn.tsv` & `server/index.mjs`: phát hiện 81 điểm biên tập thiếu tọa độ, thiếu mô tả, 231 dòng OSM rác, thiếu danh mục ở một số tỉnh và backend chưa trả tọa độ/cache. |
| 11 | 03/12/2026 08:53 | *"bạn làm cả 3 luôn đi"* | Bổ sung tọa độ GPS cho 100% địa điểm, thêm 58 mô tả, xóa 231 dòng OSM rác, bổ sung địa điểm cho tỉnh thưa (Hậu Giang, Tuyên Quang, Bắc Kạn, Bạc Liêu…); nâng cấp `server/index.mjs` trả về `lat`/`lon` + bộ nhớ đệm 15 phút (4/4 test pass). |
| 12 | 03/12/2026 09:04 | *"ở mục chọn nơi ở thành phố nào đso , sao thấy chọn được 1 vài đạ danhbtreen thành phố thôi v"* | Kết nối bước chọn điểm đến & chọn địa điểm tạo chuyến với toàn bộ 70 khu vực và `PlaceIndex` (thay vì 11 điểm cứng), tự gộp thành phố du lịch với tỉnh (Đà Lạt ↔ Lâm Đồng, Nha Trang ↔ Khánh Hòa, Hội An ↔ Quảng Nam, Phú Quốc ↔ Kiên Giang…). |
| 13 | 03/12/2026 09:11 | *"ví chọn chọn xong địa điểm là xong hả , sau khi chọn địa điểm , bạn gowijys các món ăn , nhà nghỉ khách sạn gần đó nx chứ , các món đặc sản , và giá cả của chúng nx chứ"* | Xây dựng **`RegionalGuide.java`** (đặc sản, giá món VNĐ, giá nhà nghỉ/khách sạn, mẹo chọn khu vực); thêm **Bước 5 `chooseFoodAndStay()`** gợi ý món đặc sản + quán ăn/cà phê & khách sạn gần tọa độ trung tâm các điểm đã chọn (kèm khoảng cách km, nút chọn làm chỗ ở & tra giá Google Hotels). |
| 14 | 03/12/2026 09:19 | *(+ ảnh)* *"s địa điểm gợi ý là có 3 chổ mấy vậy"* | Khắc phục lỗi giao diện khiến vùng cuộn bị ép chỉ lộ 3 thẻ đầu; thêm chỉ dẫn số lượng và tối ưu không gian hiển thị danh sách địa điểm. |
| 15 | 03/12/2026 09:23 | *"làm cái thanh đó gọn gàn hơn không"* | Thu gọn thanh tiêu đề, banner, ô tìm kiếm, dải chip lọc và thanh nút chân trang về 1 hàng gọn gàng để hiển thị được nhiều địa điểm hơn trên màn hình. |
| 16 | 03/12/2026 13:39 | *(+ ảnh)* *"sao owr trang awn uoongs k cos thong tin j heets v"* | Xóa **43 mục rác tiếng Nga/Trung/Hàn/Nhật** (như `Сходить поесть`, `Фобо`, `Скутер`, `챵ㅗ마오`), làm sạch 11 tên quán dính ngoại ngữ, thêm 35 quán đặc sản nổi tiếng; bổ sung `describePlace(...)` hiển thị loại món, giá tham khảo, khoảng cách, khung đặc sản & nút xem Maps trên mỗi thẻ. |
| 17 | 03/12/2026 13:55 | *"ví dụ như mục chọn quán thì có mục mở rộng ở bế bên tên quán , mở rộng xem thông tin ,xem các món của quán , giá và lượt đánh quá"* | Thêm nút **`Chi tiết ▾` / `Thu gọn ▴`** ngay cạnh tên quán ở Bước 4, Bước 5 và Tab Khám phá: mở khung thông tin quán, giờ phục vụ, 3–4 món tiêu biểu kèm giá tham khảo, đánh giá sao + lượt nhận xét (hỗ trợ chấm 1★–5★ ngay trong app + tải đánh giá Google Maps khi online). |
| 18 | 15/12/2026 22:04 | *"bạn phát triển những tính năng hiện có đi"* | Nâng cấp 5 tính năng lõi: **(1) Lịch trình** (tick hoàn thành `✓ X/Y`, nút Maps từng điểm, chuyển ngày, chọn từ địa điểm gợi ý, tự động gợi ý lịch ngày); **(2) Chi tiêu** (6 danh mục, biểu đồ thanh phân bổ %, lọc danh mục, nút nhập nhanh `+50k/+100k/+200k/+500k`, bảng tổng hợp thành viên trong Công nợ); **(3) Hành lý** (thanh tiến độ % + 4 bộ thêm nhanh Đi biển/Lên núi/Mùa mưa/Công nghệ); **(4) Lịch chuyến đi** (dòng thời gian phân nhóm & đếm ngược ngày khởi hành); **(5) Đánh giá của tôi & Địa điểm đã lưu** (chấm sao, xóa đánh giá, menu thao tác nhanh cho điểm đã lưu) + đồng bộ `TripBackup`. |
| 19 | 15/12/2026 22:11 | *"về vấn dề data thông tin địa đimê rbajn phát triển thêm đi"* | Mở rộng mạnh kho dữ liệu: tăng địa điểm có mô tả từ **1,4% → 100%** (`10.396/10.396`), thêm/nâng cấp **173 điểm biên tập chuẩn** (tổng **314 điểm**, phủ **70/70 khu vực**), xóa thêm 66 điểm OSM vô danh, hoàn thiện `RegionalGuide.java` phủ **100% 63 tỉnh thành** (0 tỉnh bị fallback mặc định) và cải thiện xếp hạng `PlaceIndex`. |
| 20 | 15/12/2026 22:29 | *"bạn gửi tôi thông tin từ đầu tôi nhắn với bạn vÀ THÔNG TIN VỀ APP NÀY và những điều cần cải thiện vòa 1 file đầy đủ chi tiết dược khoong"* | Tổng hợp toàn bộ lịch sử trao đổi, kiến trúc ứng dụng hiện tại và lộ trình cải thiện chi tiết vào tài liệu này. |

---

## PHẦN 2 — THÔNG TIN CHI TIẾT VỀ ỨNG DỤNG TRAVEL VN

### 2.1. Thông số kỹ thuật & Công nghệ
- **Tên ứng dụng:** Travel VN (`vn.travelvn.app`), phiên bản `1.9` (`versionCode 11`).
- **Nền tảng Android:** Viết thuần **Java 17** trên **Android SDK thuần** (không phụ thuộc thư viện AndroidX/Material bên ngoài — nhẹ, biên dịch nhanh, tương thích rộng).
  - `compileSdk`: 35 · `targetSdk`: 35 · `minSdk`: 24 (Android 7.0 trở lên).
  - Build tool: Android Gradle Plugin `8.7.3`.
- **Bản đồ & Lộ trình:** WebView nhúng **Leaflet 1.9.4** + bản đồ nền OpenStreetMap + định tuyến **OSRM** + tối ưu thứ tự lộ trình cục bộ (Nearest-Neighbor + 2-opt) + liên kết Google Maps / Google Hotels.
- **Lưu trữ cục bộ:** `SharedPreferences` (`travel-vn`) lưu JSON cấu trúc, file ảnh nhật ký lưu nội bộ trong `filesDir`, hỗ trợ xuất/nhập tệp `.json` qua Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`).
- **Backend tùy chọn (`server/`):** **Node.js ESM** (`server/index.mjs`, không phụ thuộc framework nặng) cung cấp 2 endpoint:
  - `POST /api/chat`: Trợ lý AI dùng **Gemini** (hỗ trợ Google Search / Maps grounding).
  - `POST /api/places`: Tra cứu **Google Places API (New)** có bộ nhớ đệm TTL 15 phút, trả về ảnh, đánh giá, giờ mở cửa, khoảng giá và tọa độ `lat`/`lon`.
  - Xác thực qua **Firebase Authentication (Email/Password)** hoặc `TRAVEL_AI_TOKEN` (bản debug).
- **Hoạt động Offline-first:** Ứng dụng chạy hoàn chỉnh ngay cả khi **không có mạng / không cấu hình backend** nhờ kho dữ liệu offline 10.396 địa điểm, cẩm nang đặc sản 63 tỉnh thành và trợ lý AI cục bộ.

### 2.2. Cấu trúc mã nguồn hiện tại

#### Ứng dụng Android (`app/src/main/java/vn/travelvn/app/` — 37 tệp Java, 12.723 dòng)

| Tệp | Số dòng | Vai trò chính |
| --- | ---: | --- |
| `MainActivity.java` | 3.004 | Trung tâm điều hướng; wizard, lịch trình, chi tiêu, nhật ký/hành lý và mở rộng chi tiết địa điểm đã được chuyển sang các section riêng. |
| `TripWizardController.java` | 94 | Quản lý state bản nháp 5 bước, điều hướng, tính số ngày và save/restore khi Activity được tạo lại. |
| `TripWizardSection.java` | 769 | Dựng giao diện wizard 5 bước, chọn điểm đến/ngày/ngân sách/địa điểm/đặc sản và chỗ ở; gọi controller để lưu state. |
| `PlaceDetailExpander.java` | 382 | Mở rộng thông tin/đánh giá địa điểm và tải ảnh tham khảo Commons có ghi tác giả, giấy phép; dùng lại ở wizard và Khám phá, tự nạp ảnh đã lưu trong cache. |
| `ItinerarySection.java` | 647 | Màn lịch trình theo ngày, trạng thái đã đi, gợi ý hoạt động, dự báo thời tiết và mở bản đồ tuyến. |
| `ExpenseSection.java` | 361 | Chi tiêu, biểu đồ danh mục, lọc và thêm/sửa/xóa khoản chi; gọi luồng quyết toán dùng chung. |
| `JournalAndPackingSection.java` | 648 | Nhật ký và ảnh, hành lý, tài liệu chuyến đi; `MainActivity` giữ phần điều hướng và nhận kết quả chọn ảnh. |
| `ItineraryPlanner.java` | 55 | Quy tắc chọn hoạt động theo ngày, bỏ điểm đã lên lịch và giữ tọa độ của các gợi ý. |
| `TripTimeline.java` | 50 | Phân nhóm chuyến đang đi/sắp đi/chưa đặt ngày/đã hoàn tất và tính ngày hiện tại, ngày còn lại. |
| `ExpenseSettlementDialog.java` | 125 | Trình bày bảng quyết toán và chia sẻ giao dịch; nhận kết quả từ `ExpenseSettlement`, thẻ bo góc đồng bộ giao diện. |
| `ExpenseSettlement.java` | 62 | Chia đều số tiền và tính các giao dịch chuyển tối thiểu, độc lập với giao diện. |
| `TripRepository.java` | 49 | Ranh giới đọc/ghi chuyến đi và di chuyển dữ liệu legacy sang SQLite. |
| `RouteOptimizer.java` | 92 | Thuật toán Nearest-Neighbor + 2-opt độc lập giao diện. |
| `PlaceFeed.java` | 835 | Tải và hiển thị danh sách địa điểm online (Google Places) hoặc offline (`PlaceIndex`), trang chi tiết địa điểm, gợi ý đặc sản vùng miền, chỗ ở gần đó, lưu điểm & đánh giá. |
| `RegionalGuide.java` | 685 | Cẩm nang **đủ 63 tỉnh thành + 7 thành phố du lịch**: món đặc sản + giá tham khảo VNĐ, khung giá nhà nghỉ/khách sạn, mẹo chọn khu vực, nhận diện loại quán & tạo thực đơn/hạng phòng mẫu (`placeDetails`, `describePlace`). |
| `AssistantActivity.java` | 556 | Giao diện Trợ lý AI theo từng chuyến đi, lưu lịch sử hội thoại (`chat:<tripId>`), tạo nút bấm `+ Tên địa điểm` để thêm thẳng vào lịch trình. |
| `RouteActivity.java` | 541 | Màn hình bản đồ lộ trình theo ngày, vị trí GPS “Gần tôi”, phóng to & làm nổi bật ghim khi chọn điểm dừng, tính quãng đường OSRM, tối ưu thứ tự ghé thăm (2-opt) và mở Google Maps. |
| `AccountActivity.java` | 376 | Đăng ký, đăng nhập Email/Password (Firebase Auth), quên mật khẩu, cấu hình máy chủ thử nghiệm. |
| `PlaceIndex.java` | 354 | Chỉ mục tìm kiếm trong bộ nhớ cho `places-vn.tsv`, gộp tỉnh ↔ thành phố du lịch, tính tâm khu vực, tìm điểm gần nhất theo bán kính (`nearest`) và xếp hạng thông minh. |
| `TripBackup.java` | 400 | Xuất/nhập sao lưu toàn bộ dữ liệu hoặc chia sẻ từng chuyến đi dưới dạng `.json`; đính kèm ảnh nhật ký Base64 có giới hạn, khôi phục ảnh bằng tên tệp mới và kiểm tra định dạng JPEG. |
| `TravelAppearance.java` | 68 | Lưu lựa chọn Theo thiết bị/Sáng/Tối và cập nhật bảng màu cho các giao diện tự dựng trong ứng dụng. |
| `LocalTravelGuide.java` | 241 | Bộ trả lời AI ngoại tuyến theo ngữ cảnh chuyến đi, lịch trình, chi tiêu, hành lý và dữ liệu 70 khu vực. |
| `TravelCloud.java` | 175 | Giao tiếp HTTP với backend `/api/chat`, `/api/places` và phiên Firebase Auth. |
| `ProvinceActivity.java` | 144 | Màn khám phá nhanh theo tỉnh/thành và tải ảnh điểm đến. |
| `TravelIcon.java` | 140 | Bộ biểu tượng vector vẽ bằng Canvas thuần (không cần icon library ngoài). |
| `TravelScreen.java` | 138 | Lớp Activity cơ sở cung cấp helper tạo UI (`column`, `label`, `button`, `round`, `dp`). |
| `ExplorePhoto.java` | 98 | Ánh xạ ảnh minh họa và ghi công tác giả/giấy phép Wikimedia Commons. |
| `TravelCatalog.java` | 95 | Danh mục điểm đến nổi bật, ảnh bìa và hàm chuẩn hóa chuỗi không dấu (`fold`). |
| `TravelBroadcast.java` & `TravelNetworkReceiver.java` | 119 | Lắng nghe thay đổi kết nối mạng, trạng thái pin và đồng bộ cập nhật chuyến đi nội bộ. |

#### Dữ liệu & Tài nguyên
- `app/src/main/assets/places-vn.tsv`: **10.396 địa điểm** (8 cột chuẩn: khu vực, danh mục, tên, mô tả, ảnh minh họa, cờ nguồn, vĩ độ, kinh độ).
- `app/src/main/assets/route/`: `index.html`, `leaflet.js`, `leaflet.css`, giấy phép Leaflet.
- `app/src/main/res/drawable-nodpi/`: Ảnh điểm đến thực tế từ Wikimedia Commons.
- `server/index.mjs` & `server/index.test.mjs`: Máy chủ proxy bảo mật cho Gemini + Google Places + Firebase Auth, kèm 4 bài test tự động.

### 2.3. Tổng hợp các tính năng đã hoàn thiện
1. **Trang chủ & Điều hướng (hỗ trợ đầy đủ Chế độ khách):** Thẻ chuyến đi đang diễn ra/sắp tới, lối tắt nhanh, gợi ý địa điểm theo khu vực, danh sách chuyến đi gần đây, checklist chuẩn bị.
2. **Tạo chuyến đi thông minh (Wizard 5 bước gọn gàng):**
   - Bước 1: Chọn điểm đến (tìm trong toàn bộ 70 khu vực: 63 tỉnh thành + 7 thành phố du lịch).
   - Bước 2: Chọn ngày đi – ngày về & số thành viên.
   - Bước 3: Đặt ngân sách nhóm.
   - Bước 4: Chọn địa điểm yêu thích theo bộ lọc danh mục (`Tham quan`, `Ăn uống`, `Cà phê`, `Chỗ ở`, `Thiên nhiên`, `Biển`, `Lịch sử`, `Mua sắm`), kèm **khung đặc sản/giá phòng đầu trang** và **nút mở rộng `Chi tiết ▾`** ngay cạnh tên quán để xem mô tả, món tiêu biểu & giá, số sao & viết đánh giá.
   - Bước 5: Gợi ý món đặc sản + quán ăn/cà phê & khách sạn/nhà nghỉ gần các điểm đã chọn (có khoảng cách km, chọn sẵn chỗ ở cho các đêm).
3. **Quản lý Chuyến đi toàn diện (đủ CRUD):** Sửa/xóa chuyến đi, đổi tên thành viên nhóm, chia sẻ lịch trình văn bản, xuất/nhập tệp chuyến đi `.json`.
4. **Lịch trình theo ngày nâng cao:**
   - Đánh dấu đã đi (`✓ X/Y`), tự gạch ngang hoạt động hoàn thành.
   - Nút `🗺️ Maps` chỉ đường ngay trên từng hoạt động.
   - Thêm/sửa/xóa hoạt động có `TimePicker`, **chọn nhanh từ địa điểm gợi ý** (lưu sẵn tọa độ) và **chuyển hoạt động sang ngày khác**.
   - **Tự động gợi ý lịch ngày (`⚡ Gợi ý ngày N`)** tránh trùng các điểm đã xếp.
5. **Bản đồ Lộ trình (`RouteActivity`):** Hiển thị ghim cho toàn bộ địa điểm (kể cả địa điểm ngoài danh mục mẫu), bấm hàng để focus/highlight ghim trên bản đồ, tính đường OSRM, **tối ưu thứ tự ngắn nhất (2-opt)** và lưu ngược lại lịch trình.
6. **Chi tiêu & Chia tiền nhóm:**
   - Phân loại **6 danh mục** + **biểu đồ thanh phân bổ %** + chip lọc theo danh mục.
   - Nhập nhanh số tiền (`+50k/+100k/+200k/+500k`), sửa/xóa khoản chi, chia theo thành viên chọn lọc.
   - **Tối ưu công nợ**: bảng tổng hợp chi tiết từng thành viên (đã trả / phần chia / dư-thiếu) + danh sách giao dịch chuyển tiền tối thiểu + nút chia sẻ.
7. **Hành lý, Tài liệu & Nhật ký:**
   - Hành lý có **thanh tiến độ %**, thêm/xóa món tùy chỉnh và **4 bộ gợi ý 1 chạm** (*Đi biển, Lên núi/lạnh, Mùa mưa, Công nghệ*).
   - Tài liệu lưu/xóa ghi chú vé, mã đặt phòng.
   - Nhật ký ghi theo thời gian thực, hỗ trợ **đính kèm ảnh**, xem ảnh phóng to, sửa/xóa ghi chép.
8. **Lịch chuyến đi (Timeline):** Tự động phân nhóm *Đang diễn ra*, *Sắp khởi hành (đếm ngược ngày)*, *Chưa đặt ngày*, *Đã hoàn thành*, hiển thị thống kê điểm dừng/hành lý/chi tiêu.
9. **Khám phá, Kỷ niệm, Đánh giá & Lưu địa điểm:** Tìm kiếm 10.396 điểm trên 70 khu vực, đánh dấu tỉnh đã đi, quản lý **Đánh giá của tôi** (chấm 1★–5★, xóa), **Địa điểm đã lưu** (mở Khám phá / thêm vào chuyến / mở Maps / bỏ lưu).
10. **Trợ lý AI (Online Gemini + Offline Local Guide):** Hỏi đáp theo ngữ cảnh chuyến đi, lưu lịch sử chat theo từng chuyến, thêm nhanh điểm gợi ý vào lịch trình.
11. **Sao lưu & Khôi phục:** Xuất/nhập toàn bộ dữ liệu ứng dụng hoặc từng chuyến đi ra tệp `.json`.

### 2.4. Chỉ số chất lượng dữ liệu hiện tại
- **Tổng số địa điểm:** `10.396` điểm
- **Địa điểm biên tập chuẩn (Curated):** `314` điểm (phủ **70/70 khu vực**, không còn khu vực nào bằng 0)
- **Tỷ lệ có mô tả tiếng Việt:** **100%** (`10.396 / 10.396`)
- **Tỷ lệ có tọa độ GPS hợp lệ:** **100%** (`10.396 / 10.396`)
- **Độ phủ cẩm nang đặc sản & giá (`RegionalGuide`):** **63/63 tỉnh thành + 7/7 thành phố du lịch** (0 khu vực rơi vào mặc định)
- **Dữ liệu rác ngoại ngữ / tên vô danh:** **0**

---

## PHẦN 3 — NHỮNG ĐIỀU CẦN CẢI THIỆN & LỘ TRÌNH PHÁT TRIỂN TIẾP THEO

Các hạng mục cần cải thiện được xếp theo thứ tự ưu tiên từ **P0 (quan trọng nhất về kỹ thuật)** đến **P3 (nâng tầm sản phẩm & phát hành)**:

### P0 — Kiến trúc mã nguồn, Lưu trữ & Kiểm thử (Quan trọng nhất để dễ bảo trì)
1. **Tách nhỏ `MainActivity.java` (số liệu ban đầu 5.235 dòng; hiện 3.004 dòng):**
   - *Vấn đề:* Toàn bộ 10+ màn hình, hộp thoại và xử lý dữ liệu đang dồn trong một file duy nhất, dễ gây trùng lặp code và khó mở rộng khi làm việc nhóm.
   - *Hướng cải thiện:* Tách theo module rõ ràng: `TripRepository` (đọc/ghi dữ liệu), `WizardController`, `ItinerarySection`, `ExpenseSection`, `ExploreSection`, `CalendarSection`, `PlaceCardHelper`.
2. **Nâng cấp lưu trữ từ `SharedPreferences` sang cơ sở dữ liệu SQLite:**
   - *Vấn đề:* `SharedPreferences` đọc toàn bộ XML vào RAM khi mở app; khi người dùng tạo nhiều chuyến đi, nhiều lịch sử chat và đánh giá sẽ tốn bộ nhớ và khó truy vấn/lọc phức tạp.
   - *Hướng cải thiện:* Dùng `SQLiteOpenHelper` (vẫn giữ nguyên nguyên tắc không thêm thư viện ngoài) với các bảng `trips`, `activities`, `expenses`, `packing_items`, `journal`, `reviews`, có bước tự động di chuyển (migrate) dữ liệu cũ.
3. **Bổ sung bộ kiểm thử tự động phía Android (JUnit / Robolectric / Instrumentation):**
   - *Vấn đề:* Hiện chỉ có 4 test cho backend (`server/index.test.mjs`), phía Java Android chưa có test tự động.
   - *Hướng cải thiện:* Viết unit test cho thuật toán chia tiền/tối ưu công nợ (`showSettlement`), thuật toán tối ưu lộ trình 2-opt, tìm kiếm/xếp hạng `PlaceIndex`, suy luận giá `RegionalGuide` và xuất/nhập `TripBackup`.

### P1 — Nâng cấp Dữ liệu Thực tế & Tính năng Du lịch Thông minh
4. **Tích hợp thời tiết theo ngày đi (miễn phí qua Open-Meteo):**
   - *Vấn đề:* Người dùng lên lịch biển/núi nhưng chưa thấy dự báo mưa/nắng, nhiệt độ ngay trên thẻ Ngày 1, Ngày 2…
   - *Hướng cải thiện:* Gọi Open-Meteo API theo `lat`/`lon` của điểm đến (không cần API key) để hiện icon nắng/mưa & nhiệt độ trên đầu mỗi ngày trong lịch trình và Trang chủ, có cache 3 giờ.
5. **Định vị GPS thực của người dùng ("Gần tôi ngay lúc này"):**
   - *Vấn đề:* Khoảng cách hiện tính từ tâm thành phố hoặc trung bình các điểm đã chọn, chưa lấy tọa độ GPS thực của điện thoại.
   - *Hướng cải thiện:* Xin quyền `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` tùy chọn để sắp xếp quán ăn, cà phê, khách sạn theo khoảng cách thật từ vị trí đang đứng và hiển thị chấm xanh vị trí hiện tại trên bản đồ `RouteActivity`.
6. **Dự toán tổng chi phí tự động cho cả chuyến đi:**
   - *Vấn đề:* Đã có giá món ăn & giá phòng tham khảo ở từng mục, nhưng chưa tự động cộng thành bảng dự toán tổng (Ví dụ: `3 ngày · 2 người: Phòng ~1,8tr + Ăn uống ~1,5tr + Vé ~400k = ~3,7tr ₫`) để so sánh trực tiếp với ngân sách người dùng nhập ở Bước 3.
7. **Cải thiện sâu hơn dữ liệu thực đơn & ảnh thật cho từng địa điểm:**
   - *Vấn đề:* Khi offline, các điểm OSM vẫn dùng ảnh minh họa theo danh mục và thực đơn/giá tham khảo suy luận từ loại quán; chưa có ảnh riêng, số điện thoại hay địa chỉ đường cụ thể cho toàn bộ 10.000 điểm OSM.
   - *Hướng cải thiện:* Bổ sung cột địa chỉ ngắn & khung giờ chuẩn cho top 500–1.000 quán/điểm hot nhất; triển khai backend Google Places thực tế để cache ảnh/số sao thật khi người dùng online; bổ sung bộ lọc theo **tầm giá** và **khoảng cách**.

### P2 — Đồng bộ Đám mây, Cộng tác Nhóm & Tiện ích
8. **Đồng bộ đám mây (Cloud Sync) & Cộng tác thời gian thực:**
   - *Vấn đề:* Hiện dữ liệu chỉ nằm trên máy cá nhân; nếu đổi điện thoại hoặc đi nhóm 5 người muốn cùng sửa lịch/ghi chi tiêu thì phải gửi file `.json` thủ công.
   - *Hướng cải thiện:* Tích hợp Firestore / backend đồng bộ theo mã mời chuyến đi (Join Code / Link) để cả nhóm cùng cập nhật lịch trình & chia tiền theo thời gian thực.
9. **Hoàn thiện Đăng nhập Google & Apple:**
   - *Vấn đề:* Trong `AccountActivity`, hiện mới có đăng nhập Email/Password hoạt động thật; nút Google/Apple mới ở mức giao diện.
   - *Hướng cải thiện:* Tích hợp Credential Manager / Google Sign-In hoặc ẩn nút chưa kích hoạt để tránh gây hiểu nhầm khi phát hành.
10. **Thông báo nhắc lịch (Local Notifications):**
    - Nhắc trước 1–3 ngày khởi hành (kiểm tra hành lý còn thiếu) và nhắc trước giờ các hoạt động quan trọng trong ngày bằng `AlarmManager` + `NotificationChannel`.
11. **Xuất lịch trình & bảng quyết toán chi tiêu ra PDF:**
    - Dùng `android.graphics.pdf.PdfDocument` (có sẵn trong Android SDK) để xuất 1 tệp PDF đẹp chứa lịch từng ngày + bản tóm tắt chi tiêu/công nợ để in hoặc gửi qua Zalo/Messenger.

### P3 — Giao diện, Hiệu năng & Chuẩn bị Phát hành (Play Store)
12. **Tối ưu hiệu năng danh sách dài & bộ nhớ ảnh:**
    - Thay việc dựng nhiều card bằng vòng lặp `LinearLayout` trong `ScrollView` bằng `ListView` / `Adapter` tái sử dụng view khi danh sách vượt 50–100 mục; đảm bảo decode ảnh nhật ký/địa điểm luôn thực hiện trên background thread với `inSampleSize`.
13. **Hỗ trợ Dark Mode (Giao diện tối) & Đa ngôn ngữ (Việt / Anh):**
    - Hiện toàn bộ màu sắc (`WHITE`, `NAVY`, `PAGE`, `BORDER`…) đang gán cứng trong Java; nên chuyển sang resource colors theo theme để hỗ trợ chế độ tối ban đêm và tách chuỗi sang `strings.xml` để hỗ trợ tiếng Anh cho khách quốc tế.
14. **Chuẩn bị bản Release phát hành chính thức:**
    - Cấu hình ký số (`signingConfigs`), bật tối ưu/làm rối mã nguồn (`minifyEnabled true`, `shrinkResources true`), thêm trang Chính sách quyền riêng tư & Điều khoản sử dụng, triển khai server backend sau HTTPS tên miền thật với giới hạn tốc độ (rate limit) và hạn mức Google Cloud.
    - Cập nhật `README.md` đồng bộ với số liệu mới (`10.396` địa điểm đã làm sạch, 100% mô tả & tọa độ, 63/63 tỉnh thành).

---

## PHẦN 4 — LỆNH BUILD, CHẠY & KIỂM THỬ NHANH

```powershell
# 1. Build APK debug (Android)
.\gradlew.bat :app:assembleDebug
# Kết quả: app\build\outputs\apk\debug\app-debug.apk

# 2. Chạy kiểm thử máy chủ Node.js
node --test .\server\index.test.mjs

# 3. Khởi chạy máy chủ backend (tùy chọn, khi có khóa Firebase / Places / Gemini)
node .\server\index.mjs
```

> **Trạng thái kiểm định mới nhất (15/12/2026):**
> - Android Debug Build (`:app:assembleDebug`): **BUILD SUCCESSFUL**
> - Server Unit Tests (`server/index.test.mjs`): **4/4 PASSED**
> - Dataset Audit (`places-vn.tsv` + `RegionalGuide.java`): **10.396 điểm · 100% mô tả · 100% tọa độ · 70/70 khu vực · 0 lỗi định dạng**

---

## PHẦN 5 — ĐỐI CHIẾU VÀ HOÀN THIỆN CÁC HẠNG MỤC CÒN THIẾU

Phần 3 là lộ trình lập trước đó; một số việc nay đã có trong mã nguồn. Bảng dưới đây cập nhật trạng thái theo mã đang có, không xem các mục phụ thuộc tài khoản/dịch vụ bên ngoài là đã triển khai.

| Ưu tiên | Hạng mục | Trạng thái sau rà soát |
| --- | --- | --- |
| P0 | Tách `MainActivity.java` | **Đã tách thêm, còn phần cần làm.** Bên cạnh `TripRepository`, `RouteOptimizer`, `ExpenseSettlement`, `ItineraryPlanner`, `TripTimeline` và wizard, đã tách `ItinerarySection`, `ExpenseSection`, `JournalAndPackingSection` và `PlaceDetailExpander` dùng chung. `MainActivity` giảm còn 3.004 dòng; khám phá, lịch, tài khoản và một số tiện ích vẫn còn ở Activity. |
| P0 | Lưu trữ SQLite & di chuyển dữ liệu | **Đã mở rộng, chưa loại bỏ lớp tương thích.** Có bảng `trips`, `activities`, `done_stops`, `expenses`, `weather_cache`, `packing_items`, `journal_entries`, `reviews` và di chuyển từ SharedPreferences. App hiện vẫn đọc/ghi SharedPreferences song song cho nhiều luồng để giữ tương thích backup; chưa thể coi là chuyển hoàn toàn sang SQLite chuẩn hóa. |
| P0 | Kiểm thử Android | **Đã bổ sung và chạy 22 unit tests.** Bao gồm tối ưu tuyến đường, chia công nợ, lịch trình ngày, phân loại timeline, dữ liệu lõi, xếp hạng địa điểm, backup và chọn ngày dự báo; `:app:testDebugUnitTest` đã thành công. Chưa có kiểm thử giao diện/device cho toàn luồng. |
| P1 | Thời tiết theo ngày | **Đã có.** Có gọi Open-Meteo, cache, hiển thị trong lịch; chỉ ghép dự báo với đúng ngày, ngày ngoài khoảng dự báo không bị gán nhầm dự báo đầu kỳ. |
| P1 | GPS gần tôi | **Đã có ở bản đồ tuyến.** Nút “Gần tôi” xin quyền vị trí khi cần, lấy vị trí hiện tại và đặt dấu vị trí người dùng trên bản đồ; thiết bị cần bật dịch vụ vị trí. |
| P1 | Dự toán chuyến đi | **Đã có.** Kiểm tra hiện trạng trong wizard/chi tiết chuyến; giá là ước lượng tham khảo. |
| P1 | Dữ liệu địa điểm/Places | **Đã có cục bộ và tích hợp tùy chọn.** Tệp hiện có 10.396 dòng; backend Google Places có TTL cache 15 phút, giới hạn 15 yêu cầu/phút và tối đa 2 yêu cầu đồng thời trong một tiến trình. Dữ liệu ngoài phụ thuộc API key, hạn mức và cấu hình backend; không đồng nghĩa mọi điểm offline đều có ảnh/đánh giá thật. |
| P1 | Ảnh cho địa điểm | **Đã gắn vào chi tiết wizard và Khám phá.** `PlaceDetailExpander` hiển thị ảnh đóng gói nếu có, tự tải ảnh Commons đã cache và cho tìm ảnh mới theo yêu cầu; kèm tác giả/giấy phép. Cần kết nối mạng khi tìm ảnh chưa có trong cache. Hiện APK có 52 ảnh đóng gói. |
| P1 | Sao lưu ảnh nhật ký | **Đã bổ sung vào tệp JSON.** Mỗi ảnh tối đa 1,5 MB, tổng ảnh tối đa 20 MB trong một lần xuất; tệp nhập giới hạn 32 MB. Ảnh vượt giới hạn được nêu rõ khi xuất, và ảnh hợp lệ được tạo lại với tên tệp mới khi khôi phục. |
| P2 | Đồng bộ cloud/cộng tác | **Chưa triển khai.** Firebase hiện dùng cho xác thực; dữ liệu chuyến vẫn lưu riêng trên thiết bị và chia sẻ thủ công bằng backup. Cần thiết kế lưu trữ, phân quyền, xung đột và quy tắc bảo mật trước khi bật đồng bộ. |
| P2 | Google/Apple Sign-In | **Đã xử lý phần giao diện gây hiểu nhầm.** App chỉ hiển thị phương thức email/khách; OAuth chưa có vì cần client ID, cấu hình nhà cung cấp và kiểm tra redirect. |
| P2 | Nhắc lịch & PDF | **Đã có trong app.** Nhắc chuyến đi bằng `AlarmManager`/notification; xuất lịch và tóm tắt chi tiêu bằng PDF. Quyền thông báo phụ thuộc Android/thiết lập người dùng. |
| P3 | Hiệu năng danh sách/ảnh | **Đã tối ưu một phần.** Danh sách Khám phá tải theo trang; ảnh có giới hạn kích thước/`inSampleSize` và cache. Một số màn hình vẫn dựng view thủ công, chưa chuyển toàn bộ sang adapter tái sử dụng. |
| P3 | Dark Mode/tiếng Anh | **Đã có chọn Theo thiết bị/Sáng/Tối trong Menu** và bảng màu tối cho giao diện tự dựng. Một số chi tiết dùng màu cứng hoặc hộp thoại hệ thống vẫn cần rà soát trực quan trên thiết bị. Giao diện hiện chỉ có tiếng Việt. |
| P3 | Release, pháp lý và hosting | **Đã cấu hình một phần.** Release bật R8/minify và shrink resources; cấu hình ký chỉ hoạt động khi chủ dự án cung cấp keystore/mật khẩu qua Gradle properties hoặc biến môi trường. Chưa có keystore, backend HTTPS/domain production, trang chính sách pháp lý công khai hoặc thông tin đơn vị/email hỗ trợ. |

### Thông tin quyền riêng tư trong ứng dụng

Đã thêm mục **Menu → Quyền riêng tư & điều khoản**, giải thích dữ liệu nào ở trên thiết bị và các dịch vụ bên ngoài có thể nhận dữ liệu khi tính năng được bật. Nội dung này giúp minh bạch trong ứng dụng, nhưng **chưa thay thế văn bản pháp lý để phát hành**. Chủ dự án cần cung cấp tên đơn vị/cá nhân phát hành và email hỗ trợ, quyết định thời hạn lưu dữ liệu và quy trình xử lý yêu cầu xóa tài khoản; sau đó cần đưa chính sách lên URL HTTPS công khai.

### README

README đã được đồng bộ số lượng địa điểm theo tệp dữ liệu (10.396) và làm rõ rằng đăng nhập Google/Apple chưa được cung cấp trong giao diện. README mô tả cấu hình backend; khi phát hành, cần thay URL thử nghiệm bằng domain HTTPS và đặt hạn mức/billing cho Google Cloud.

README cũng nêu rõ hiện có 52 ảnh trong APK và phân biệt chúng với ảnh Wikimedia tải/cache theo yêu cầu. API tra cứu metadata/tệp ảnh Wikimedia bị chặn bằng HTTP 403 trong môi trường hiện tại; vì vậy không ghi nhận lượt bổ sung này là đã thêm hàng trăm ảnh offline.

## PHẦN 6 — KIỂM TRA SAU KHI CẬP NHẬT

Các lệnh đã chạy trong dự án:

```powershell
# Android unit tests
.\gradlew.bat :app:testDebugUnitTest

# Release build (chưa ký nếu chưa cấu hình keystore)
.\gradlew.bat :app:assembleRelease
```

**Kết quả xác minh ngày 15/12/2026:**

- `:app:testDebugUnitTest`: **BUILD SUCCESSFUL**.
- `node --test .\server\index.test.mjs`: **4/4 PASSED**.
- `:app:assembleRelease`: **BUILD SUCCESSFUL**, gồm R8/minify, shrink resources và lintVital.
- APK tạo được: `app/build/outputs/apk/release/app-release-unsigned.apk` (~6.8 MB). Máy hiện không có cấu hình keystore nên đây là **APK unsigned**, chưa dùng phát hành/Play Store. Để ký, chủ dự án cần cung cấp keystore và 4 biến `TRAVEL_RELEASE_STORE_FILE`, `TRAVEL_RELEASE_STORE_PASSWORD`, `TRAVEL_RELEASE_KEY_ALIAS`, `TRAVEL_RELEASE_KEY_PASSWORD` (hoặc Gradle properties tương ứng).
