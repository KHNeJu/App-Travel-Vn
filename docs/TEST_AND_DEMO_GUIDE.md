# Travel VN — Hướng dẫn Kiểm thử, Ghi nhận Pass/Fail & Kịch bản Demo (D5)

Tài liệu này tổng hợp danh sách kiểm thử **Pass/Fail** kèm cột lưu ảnh minh chứng, quy trình kiểm thử **2 tài khoản / 2 thiết bị** (đồng bộ nhóm, hàng đợi ngoại tuyến & xung đột `409`), các hạn chế còn tồn tại cần lưu ý, mẫu ghi nhận lỗi và kịch bản chạy demo bảo vệ đồ án.

---

## 1. Kiểm thử tự động (CI & Local)

Chạy toàn bộ kiểm thử tự động trước khi demo hoặc mở Pull Request (tích hợp sẵn trong [.github/workflows/ci.yml](../.github/workflows/ci.yml)):

```powershell
# 1. Kiểm thử Backend (Node.js 20+)
node --test .\server\index.test.mjs

# 2. Kiểm thử Unit Test Android (Backup D2/D3, Member UUID S4, Sync Queue S5, Settlement, Reminders, Dark Mode) + Build Debug & Release
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks :app:assembleDebug :app:assembleRelease
```

---

## 2. Bảng ghi kết quả kiểm thử Pass / Fail & Ảnh minh chứng

| Ưu tiên | Mã | Kịch bản kiểm thử | Thao tác thực hiện | Kết quả mong đợi | Ảnh minh chứng (`docs/evidence/`) | Kết quả |
|---|---|---|---|---|---|---|
| 🔴 1 | **D3** | Backup thiếu `trips` / JSON hỏng / lỗi ghi | Nhập tệp JSON thiếu khóa `trips`, JSON hỏng mảng `expenses`, hoặc lỗi lưu trữ. | Bị từ chối ngay ở bước kiểm tra trước khi chạm vào `SharedPreferences`; toàn bộ chuyến đi cũ còn nguyên vẹn 100%. | `evidence-d3-invalid-backup.png` | ☐ Pass / ☐ Fail |
| 🔴 2 | **D2** | Backup kèm ảnh/tài liệu lớn sau Base64 | Xuất sao lưu chứa nhiều ảnh nhật ký & tài liệu vượt giới hạn tổng dung lượng JSON (`MAX_EXPORT_JSON_BYTES <= MAX_BYTES`). | Tệp xuất luôn nhập lại được; hộp thoại liệt kê **đích danh** từng ảnh/tài liệu bị bỏ qua; khôi phục sạch trên bản cài mới đủ ảnh & tài liệu trong giới hạn. | `evidence-d2-export-summary.png` | ☐ Pass / ☐ Fail |
| 🟠 3 | **S4** | UUID thành viên ổn định & migration khoản chi cũ | Mở chuyến có dữ liệu cũ -> đổi tên thành viên -> kiểm tra khoản chi & `minRequiredPeople` khi thử giảm số người. | Mỗi thành viên có UUID trong bảng `trip_members`; khoản chi lưu cả `payerId`/`participantIds`; đổi tên không sai người trả; giảm số người dưới mức đang chia bị chặn. | `evidence-s4-members-expense.png` | ☐ Pass / ☐ Fail |
| 🟠 4 | **S3** | SQLite & `TripRepository` + kiểm tra migration | Tạo/sửa chuyến, lịch trình, chi tiêu -> đóng hoàn toàn app -> mở lại -> vào **Menu → Về ứng dụng**. | Toàn bộ đọc/ghi đi qua `TripRepository`; màn hình báo đúng số chuyến/thành viên UUID/lịch trình/chi tiêu và `Toàn vẹn migration: OK`. | `evidence-s3-sqlite-about.png` | ☐ Pass / ☐ Fail |
| 🟠 5 | **S5** | Hàng đợi đồng bộ ngoại tuyến (SQLite `sync_queue`) | Tắt mạng -> sửa lịch trình & thêm khoản chi -> bật lại mạng -> mở **Hàng đợi đồng bộ** -> bấm **Gửi lại tất cả**. | Thay đổi được lưu vào `sync_queue` với trạng thái `⏳ Chờ gửi`; khi có mạng báo số mục chờ; gửi lại chuyển sang `✅ Đã gửi` (hoặc hiện rõ `❌ Gửi lỗi` / `⚠️ Xung đột`). | `evidence-s5-sync-queue.png` | ☐ Pass / ☐ Fail |
| 🟡 6 | **T5** | Dark Mode, màn hình 360dp & cỡ chữ 130% | Bật **Menu → Giao diện → Tối**, đặt độ rộng màn hình `360dp` và cỡ chữ hệ thống `130%`. Rà Trang chủ, Chuyến đi, Chi tiêu, Thành viên, Hộp thoại `AlertDialog`, `EditText`, Trợ lý AI, Tỉnh thành. | Không chìm chữ trên nền tối/thẻ ấm/thẻ xanh, ô nhập liệu rõ chữ, thanh thao tác đầu chuyến (`‹ Chuyến đi`, `Chia sẻ`, `Sửa`, `Xóa`) không bị cắt nút. | `evidence-t5-dark-360dp-130.png` | ☐ Pass / ☐ Fail |
| 🟡 7 | **D4** | Nhắc lịch thực tế (đổi ngày, xóa chuyến, reboot) | Đặt nhắc trước ngày đi 1 ngày -> đổi ngày khởi hành -> khởi động lại máy -> kiểm tra lại bằng `adb shell dumpsys alarm` -> xóa chuyến. | Nhắc lịch lưu bảng `reminders` (SQLite); tự cập nhật khi đổi ngày; tự đặt lại qua `BOOT_COMPLETED` sau reboot; hủy hoàn toàn khi xóa chuyến. | `evidence-d4-reminder-reboot.png` | ☐ Pass / ☐ Fail |
| — | **S2** | Đồng nhất công nợ màn hình & PDF | Mở **Tối ưu công nợ** với khoản chia tiền lẻ (`100.000 ₫ / 3 người`) rồi xuất **Báo cáo PDF**. | Số dư (`33.334 / 33.333 / 33.333`) và đề xuất chuyển tiền giữa màn hình và PDF khớp nhau 100%. | `evidence-s2-pdf-settlement.png` | ☐ Pass / ☐ Fail |
| — | **H1–H5** | Đồng bộ 2 tài khoản, phân quyền & `409` | Thiết bị A tạo mã mời -> Thiết bị B nhập mã -> cùng sửa gây `409` -> A xóa dữ liệu tài khoản. | B nhận chuyến sau tải lại; `viewer` bị chặn sửa (`403`); gặp `409` có hộp thoại chọn Tải bản mới / Ghi đè; xóa tài khoản A không xóa chuyến nhóm của B. | `evidence-h3-h4-conflict.png` | ☐ Pass / ☐ Fail |
| — | **T4** | Xoay màn hình giữ bản nháp | Mở Wizard tạo chuyến (nhập điểm đến, ngày, ngân sách, chỗ ở) -> xoay ngang/dọc thiết bị. | Giữ nguyên bước hiện tại và toàn bộ dữ liệu bản nháp đã nhập. | `evidence-t4-rotate-draft.png` | ☐ Pass / ☐ Fail |

---

## 3. Quy trình kiểm thử thực tế trên thiết bị

### A. Kiểm thử Nhắc lịch sau khởi động lại (D4)
1. Cài bản Debug APK lên thiết bị/Emulator, cấp quyền Thông báo (Android 13+).
2. Tạo chuyến đi có ngày khởi hành sau hôm nay 3 ngày, mở **🔔 Nhắc lịch → Nhắc trước ngày khởi hành 1 ngày**.
3. Đổi ngày khởi hành sang sau hôm nay 5 ngày (bấm **Sửa**), xác nhận báo nhắc lịch đã cập nhật.
4. Khởi động lại thiết bị (`adb reboot`), mở lại khóa màn hình và kiểm tra alarm đã được `ReminderReceiver` khôi phục:
   ```powershell
   adb shell dumpsys alarm | Select-String "vn.travelvn.app"
   ```
5. Xóa chuyến đi và chạy lại lệnh trên để xác nhận không còn alarm cũ.

### B. Kiểm thử 2 tài khoản / 2 thiết bị + Hàng đợi ngoại tuyến (S5 & H2–H5)
1. Khởi chạy backend cục bộ:
   ```powershell
   $env:TRAVEL_DEV_TOKEN="demo-secret"
   $env:TRAVEL_PORT="8787"
   node .\server\index.mjs
   ```
   Kiểm tra `http://127.0.0.1:8787/api/health` trả `{"ok":true,...}`.
2. **Thiết bị A** kết nối `http://10.0.2.2:8787` (Emulator) hoặc IP LAN/HTTPS tunnel, tạo chuyến **"Đà Lạt 3N2Đ"**, tạo mã mời quyền `editor`.
3. **Thiết bị B** vào tab **Chuyến đi → 🔗 Nhập mã mời**, nhập mã 8 ký tự -> nhận chuyến đầy đủ lịch trình, chi tiêu, UUID thành viên.
4. **Thử S5 ngoại tuyến**: Tắt mạng trên Thiết bị A -> thêm khoản chi `100.000 ₫` -> vào **Hàng đợi đồng bộ** thấy `⏳ Chờ gửi` -> bật mạng lại -> bấm **↻ Gửi lại tất cả** -> chuyển sang `✅ Đã gửi`.
5. **Thử H4 xung đột `409`**: B đẩy v2 lên server, A đẩy từ v1 -> xuất hiện hộp thoại **⚠️ Xung đột phiên bản (v2)** -> chọn **Tải bản mới từ máy chủ** hoặc **Ghi đè**.

---

## 4. Hạn chế còn tồn tại & Lưu ý khi nghiệm thu / demo

| Hạng mục | Mô tả hạn chế hiện tại | Hướng xử lý tiếp theo (sau đồ án) |
|---|---|---|
| **Hàng đợi xóa chuyến ngoại tuyến** | Khi xóa chuyến lúc mất mạng, chuyến được xóa cục bộ và hủy hàng đợi cũ của chuyến đó; chưa đẩy lệnh `DELETE /api/trips/:id` tự động lên server cho chuyến đã từng đồng bộ nhóm. | Lưu thêm action `delete_trip` kèm `cloudId` vào `sync_queue` nếu chuyến đã có `cloudId`. |
| **Giới hạn tài liệu nội dung lớn** | Mỗi ảnh nhật ký giới hạn `1.5 MB`, mỗi tài liệu `2 MB`, tổng JSON xuất tối đa `28 MB` để đảm bảo luôn nhỏ hơn giới hạn nhập `32 MB` sau khi mã hóa Base64. | Nén ảnh JPEG thông minh hơn hoặc xuất gói `.zip` thay vì nhúng Base64 vào JSON đơn. |
| **Kiểm thử tự động trên thiết bị thật (Instrumented Test)** | Hiện mới có JVM Unit Test (Android + Node.js) chạy trên CI; kiểm thử `BOOT_COMPLETED`, xoay màn hình thực và 360dp/130% cần xác minh trực tiếp trên thiết bị/Emulator theo bảng mục 2. | Bổ sung `androidTest` Espresso/UI Automator chạy trên Firebase Test Lab hoặc GitHub Actions Emulator. |
| **Backend lưu tệp JSON** | `server/data/trips-store.json` lưu nguyên tử bằng ghi tệp tạm + rename, phù hợp đồ án và thử nghiệm nhóm nhỏ, chưa phù hợp tải đồng thời hàng nghìn người dùng. | Chuyển backend sang PostgreSQL / Firestore khi triển khai sản phẩm thực tế. |

---

## 5. Mẫu báo cáo & tái hiện lỗi (Bug Report Template)

```markdown
### [MÃ LỖI] Tiêu đề ngắn gọn
- **Thiết bị & Android**: (VD: Pixel 6 Emulator, Android 14 / API 34, 360dp, Font 130%, Dark Mode: Bật/Tắt)
- **Phiên bản app / Commit**:
- **Các bước tái hiện**:
  1. ...
  2. ...
- **Kết quả thực tế**:
- **Kết quả mong đợi**:
- **Logcat / Ảnh chụp màn hình**:
```

---

## 6. Kịch bản Demo 5 phút (Bảo vệ đồ án)

1. **Dark Mode & UI Responsive (30s)**: Chuyển **Menu → Giao diện → Tối**, minh họa toàn bộ màn hình chính, hộp thoại nhập liệu và thẻ đặc sản đều rõ tương phản.
2. **Chi tiêu, UUID thành viên & Xuất PDF (60s)**: Đổi tên thành viên -> thêm khoản chi chia lẻ `100.000 ₫ / 3 người` -> mở **Tối ưu công nợ** -> xuất PDF đối chiếu số liệu trùng khớp 100%.
3. **Đồng bộ nhóm, Hàng đợi ngoại tuyến & Xử lý `409` (90s)**: Tắt mạng sửa lịch trình -> xem **Hàng đợi đồng bộ** -> bật mạng gửi lại -> demo 2 tài khoản nhập mã mời & xử lý xung đột `409`.
4. **Backup an toàn D2/D3 & Nhắc lịch D4 (60s)**: Thử nhập tệp JSON lỗi (dữ liệu cũ vẫn nguyên vẹn) -> xuất sao lưu kèm ảnh/tài liệu -> xem **Menu → Về ứng dụng** báo trạng thái SQLite v4 & migration OK.
5. **CI GitHub Actions & Kết quả kiểm thử (30s)**: Trình bày CI chạy xanh toàn bộ unit test Android, backend test và build APK Debug/Release.
