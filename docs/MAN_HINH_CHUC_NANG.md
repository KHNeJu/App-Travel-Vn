# Travel VN — Bộ Màn Hình Theo Trình Tự Chức Năng

- **Kho mã nguồn GitHub**: https://github.com/KHNeJu/App-Travel-Vn
- **Tổng số màn hình**: 17 màn hình chụp trực tiếp từ ứng dụng Android (độ phân giải gốc `1080 × 2400 px`).
- **Tệp Word nộp bài**: [Travel_VN_Man_Hinh_Chuc_Nang.docx](Travel_VN_Man_Hinh_Chuc_Nang.docx)

---

## 1. Màn hình Trang chủ (Home)

Hiển thị lời chào theo buổi, thẻ gợi ý điểm đến kèm thời tiết trực tiếp từ Open-Meteo, lối tắt nhanh (Tạo Trip, Ghi chi tiêu, Tài liệu, Lịch trình), tìm kiếm quanh bạn theo GPS và nút truy cập Trợ lý AI.

<img src="screenshots/01_trang_chu.png" alt="1. Màn hình Trang chủ (Home)" width="420" />

---

## 2. Màn hình Khám phá địa điểm (Explore)

Cho phép tìm kiếm địa điểm, món ăn, tỉnh thành trên toàn quốc; lọc theo hạng mục (Tất cả, Cẩm nang, Chỗ ở, Tham quan, Ăn uống, Biển...) và xem bộ cẩm nang lịch trình gợi ý.

<img src="screenshots/02_kham_pha.png" alt="2. Màn hình Khám phá địa điểm (Explore)" width="420" />

---

## 3. Màn hình Chi tiết địa điểm & Đánh giá

Hiển thị ảnh điểm đến kèm thông tin tác giả/giấy phép Wikimedia Commons, mô tả chi tiết, nút lưu yêu thích, mở Google Maps, tìm ảnh miễn phí, viết đánh giá cá nhân và thêm nhanh vào chuyến đi.

<img src="screenshots/03_chi_tiet_dia_diem.png" alt="3. Màn hình Chi tiết địa điểm & Đánh giá" width="420" />

---

## 4. Màn hình Danh sách Chuyến đi của bạn

Quản lý toàn bộ chuyến đi đã lưu trong SQLite, hỗ trợ hai thao tác chính là Tạo chuyến đi mới hoặc Nhập mã mời để tham gia chuyến đi nhóm; hiển thị thời gian, số ngày, số người và menu Sửa · Xóa.

<img src="screenshots/04_danh_sach_chuyen_di.png" alt="4. Màn hình Danh sách Chuyến đi của bạn" width="420" />

---

## 5. Tạo chuyến đi — Bước 1: Chọn điểm đến

Cho phép tìm từ 63 tỉnh/thành hoặc chọn trực tiếp từ lưới điểm đến nổi tiếng Việt Nam kèm hình ảnh minh họa sắc nét.

<img src="screenshots/05_tao_chuyen_di_buoc1.png" alt="5. Tạo chuyến đi — Bước 1: Chọn điểm đến" width="420" />

---

## 6. Tạo chuyến đi — Bước 2: Chọn thời gian

Chọn ngày bắt đầu và ngày kết thúc chuyến đi bằng DatePicker trực quan; thanh tiến trình phía trên thể hiện rõ vị trí bước hiện tại.

<img src="screenshots/06_tao_chuyen_di_buoc2_thoi_gian.png" alt="6. Tạo chuyến đi — Bước 2: Chọn thời gian" width="420" />

---

## 7. Tạo chuyến đi — Bước 4: Chọn địa điểm yêu thích

Gợi ý hàng trăm địa điểm thực tế tại điểm đến (ví dụ 215 địa điểm tại Đà Lạt) kèm khoảng cách tới trung tâm, khoảng giá tham khảo, nút mở rộng Chi tiết và bộ lọc theo loại hình.

<img src="screenshots/07_tao_chuyen_di_chon_dia_diem.png" alt="7. Tạo chuyến đi — Bước 4: Chọn địa điểm yêu thích" width="420" />

---

## 8. Chi tiết chuyến đi — Tab Kế hoạch (Lịch trình theo ngày)

Hiển thị thanh trạng thái đồng bộ Cloud/Ngoại tuyến, nhóm công cụ nhanh (Hành lý, Tài liệu, Thành viên, Nhắc lịch), thời tiết từng ngày, nút Lộ trình, Gợi ý tự động theo ngày và đánh dấu hoàn thành từng điểm dừng.

<img src="screenshots/08_chi_tiet_chuyen_di_ke_hoach.png" alt="8. Chi tiết chuyến đi — Tab Kế hoạch (Lịch trình theo ngày)" width="420" />

---

## 9. Bản đồ & Lộ trình chuyến đi (OpenStreetMap)

Hiển thị bản đồ tương tác OpenStreetMap với ghim đánh số theo thứ tự lịch trình trong ngày, danh sách điểm dừng chi tiết, định vị gần tôi và mở chỉ đường trực tiếp trên Google Maps.

<img src="screenshots/09_ban_do_lo_trinh.png" alt="9. Bản đồ & Lộ trình chuyến đi (OpenStreetMap)" width="420" />

---

## 10. Chi tiết chuyến đi — Tab Cẩm nang (Đặc sản & Chỗ ở)

Gợi ý các món đặc sản địa phương kèm mức giá tham khảo, mô tả món ăn, nút tìm quán ngon và thêm trực tiếp vào ngày cụ thể trong lịch trình.

<img src="screenshots/10_cam_nang_dac_san.png" alt="10. Chi tiết chuyến đi — Tab Cẩm nang (Đặc sản & Chỗ ở)" width="420" />

---

## 11. Chi tiết chuyến đi — Tab Chi tiêu nhóm

Thống kê tổng chi tiêu, phần chia cá nhân, tiến độ so với ngân sách nhóm và dự toán tham khảo; hỗ trợ phân bổ theo danh mục, thêm khoản chi và xem công nợ.

<img src="screenshots/11_chi_tieu_nhom.png" alt="11. Chi tiết chuyến đi — Tab Chi tiêu nhóm" width="420" />

---

## 12. Hộp thoại Tối ưu công nợ (Chia tiền nhóm)

Tự động tổng hợp số tiền đã trả, phần chia và số dư (+/-) của từng thành viên, đồng thời đề xuất số giao dịch chuyển tiền ít nhất (đồng nhất 100% với báo cáo xuất PDF) và hỗ trợ chia sẻ.

<img src="screenshots/12_toi_uu_cong_no.png" alt="12. Hộp thoại Tối ưu công nợ (Chia tiền nhóm)" width="420" />

---

## 13. Quản lý Thành viên, Mã mời & Đồng bộ nhóm

Hiển thị trạng thái kết nối nhóm, hỗ trợ tạo mã mời 8 ký tự, nhập mã tham gia, đồng bộ lên máy chủ và đổi tên thành viên chia chi tiêu (dùng UUID ổn định trong SQLite).

<img src="screenshots/13_thanh_vien_va_nhom.png" alt="13. Quản lý Thành viên, Mã mời & Đồng bộ nhóm" width="420" />

---

## 14. Màn hình Kỷ niệm & Nhật ký hành trình

Theo dõi số tỉnh/thành đã đặt chân đến trên 63 tỉnh thành Việt Nam và truy cập nhanh nhật ký ghi chép (kèm ảnh) của từng chuyến đi.

<img src="screenshots/14_ky_niem_va_nhat_ky.png" alt="14. Màn hình Kỷ niệm & Nhật ký hành trình" width="420" />

---

## 15. Màn hình Trợ lý Du lịch AI

Hỗ trợ hỏi đáp thông minh về điểm đến, quán ăn, lịch trình theo ngày, chia tiền và chuẩn bị hành lý với các gợi ý câu hỏi nhanh và dữ liệu cẩm nang 10.500+ địa điểm tích hợp sẵn.

<img src="screenshots/15_tro_ly_ai.png" alt="15. Màn hình Trợ lý Du lịch AI" width="420" />

---

## 16. Màn hình Menu — Cài đặt, Sao lưu & Hàng đợi đồng bộ

Tập trung các tính năng quản trị: Ví giấy tờ, Thống kê, Công nợ, Lịch chuyến đi, Địa điểm đã lưu, Sao lưu & khôi phục JSON (kèm ảnh/tài liệu), Hàng đợi đồng bộ ngoại tuyến và Tài khoản.

<img src="screenshots/16_menu_cai_dat_sao_luu.png" alt="16. Màn hình Menu — Cài đặt, Sao lưu & Hàng đợi đồng bộ" width="420" />

---

## 17. Giao diện Chế độ Tối (Dark Mode)

Toàn bộ ứng dụng hỗ trợ chuyển đổi linh hoạt giữa Sáng / Tối / Theo thiết bị với bảng màu tương phản cao, dịu mắt và đồng bộ xuyên suốt các màn hình và hộp thoại.

<img src="screenshots/17_che_do_toi_dark_mode.png" alt="17. Giao diện Chế độ Tối (Dark Mode)" width="420" />

---
