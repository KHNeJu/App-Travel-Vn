# Tài liệu Thiết kế Dữ liệu Cloud & API — Travel VN (H1 & H5)

## 1. Mô hình dữ liệu Cloud

### Chuyến đi (`Trip`)
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "version": 3,
  "role": "owner",
  "ownerUid": "uid_huy",
  "createdAt": 1797589000000,
  "updatedAt": 1797592600000,
  "updatedBy": "uid_son",
  "data": {
    "title": "Đà Lạt 3 ngày cùng nhóm",
    "destination": "Đà Lạt",
    "days": 3,
    "people": 4,
    "budget": 8000000,
    "interests": "Ẩm thực, thiên nhiên",
    "startAt": 1798000000000,
    "stops": ["Hồ Xuân Hương", "Chợ Đà Lạt"],
    "manual": false,
    "plans": { "0": ["08:30   Hồ Xuân Hương", "12:00   Lẩu gà lá é Tao Ngộ"] },
    "done": { "0": ["ho xuan huong"] },
    "expenses": [
      { "name": "Lẩu gà lá é", "payer": 0, "amount": 420000, "participants": 15, "category": "Ăn uống" }
    ],
    "packing": [
      { "name": "Áo khoác ấm", "checked": true }
    ],
    "memberNames": ["Huy", "Sơn", "Thịnh", "Đạt"],
    "lodging": { "2026-12-23": "Homestay Hồ Xuân Hương" },
    "coords": {}
  },
  "members": [
    { "uid": "uid_huy", "name": "Huy", "email": "huy@example.com", "role": "owner", "joinedAt": 1797589000000 },
    { "uid": "uid_son", "name": "Sơn", "email": "son@example.com", "role": "editor", "joinedAt": 1797589500000 }
  ],
  "invites": [
    { "code": "K7P2M9QX", "role": "editor", "expiresAt": 1797848200000, "createdAt": 1797589000000 }
  ]
}
```

### Quy tắc phân quyền (RBAC)
| Hành động | `owner` (Chủ chuyến) | `editor` (Thành viên) | `viewer` (Chỉ xem) | Người ngoài |
| --- | :---: | :---: | :---: | :---: |
| Xem chuyến đi (`GET /api/trips/:id`) | ✅ | ✅ | ✅ | ❌ `403` |
| Cập nhật chuyến đi (`PUT /api/trips/:id`) | ✅ | ✅ | ❌ `403` | ❌ `403` |
| Xóa chuyến đi (`DELETE /api/trips/:id`) | ✅ | ❌ `403` | ❌ `403` | ❌ `403` |
| Tạo / thu hồi mã mời | ✅ | ❌ `403` | ❌ `403` | ❌ `403` |
| Thay quyền / xóa thành viên khác | ✅ | ❌ `403` | ❌ `403` | ❌ `403` |
| Tự rời chuyến (`DELETE .../members/:self`) | ✅ *(chuyển chủ)* | ✅ | ✅ | ❌ `403` |

### Kiểm soát xung đột phiên bản (`version`)
- Mọi thao tác `PUT /api/trips/:id` **bắt buộc** gửi kèm `"version": <currentVersion>`.
- Nếu máy chủ có `version` mới hơn, API trả về **`409 Conflict`** kèm `currentVersion` và bản `trip` mới nhất để ứng dụng hiển thị lựa chọn *Tải bản mới* hoặc *Ghi đè*.

### Hạn mức (Quota) & Xóa tài khoản an toàn
- Tối đa **50 chuyến đi** mỗi chủ tài khoản, **20 thành viên/chuyến**, **10 mã mời hoạt động/chuyến**.
- `DELETE /api/account/data`: xóa các chuyến chỉ có 1 mình chủ tài khoản; với chuyến đi chung có thành viên khác, **tự động chuyển quyền `owner`** cho thành viên tham gia sớm nhất để không làm mất dữ liệu của người khác.

---

## 2. Danh sách Endpoints

| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| `GET` | `/api/health` | Kiểm tra trạng thái máy chủ, thời gian chạy, số chuyến đã lưu (không cần token). |
| `GET` | `/api/trips` | Lấy danh sách tất cả chuyến đi của tài khoản hiện tại. |
| `POST` | `/api/trips` | Tạo chuyến đi mới (gán người tạo làm `owner`, `version = 1`). |
| `GET` | `/api/trips/:id` | Xem chi tiết chuyến đi (chỉ thành viên). |
| `PUT` | `/api/trips/:id` | Cập nhật chuyến đi có kiểm tra `version` (`owner` / `editor`). |
| `DELETE` | `/api/trips/:id` | Xóa chuyến đi (chỉ `owner`). |
| `POST` | `/api/trips/:id/invites` | Tạo mã mời 8 ký tự (`role`: `editor`/`viewer`, `ttlMs`). |
| `DELETE` | `/api/trips/:id/invites/:code` | Thu hồi mã mời (chỉ `owner`). |
| `POST` | `/api/invites/:code/join` | Tham gia chuyến đi bằng mã mời hợp lệ. |
| `PATCH` | `/api/trips/:id/members/:uid` | Đổi quyền thành viên hoặc chuyển quyền chủ chuyến (chỉ `owner`). |
| `DELETE` | `/api/trips/:id/members/:uid` | Xóa thành viên (chỉ `owner`) hoặc tự rời chuyến. |
| `DELETE` | `/api/account/data` | Xóa dữ liệu tài khoản hiện tại một cách an toàn. |
| `POST` | `/api/places` | Tìm địa điểm Google Places (cache 15 phút). |
| `POST` | `/api/chat` | Trợ lý AI Gemini theo ngữ cảnh chuyến đi. |

---

## 3. Lưu trữ bền vững & Hướng dẫn cấu hình HTTPS (H5)

### Lưu trữ trên đĩa
- Mặc định dữ liệu cloud lưu nguyên tử tại `server/data/trips-store.json` (có thể đổi bằng biến `TRAVEL_STORE_PATH`). Khởi động lại server không làm mất chuyến đi, thành viên hay mã mời.

### Chạy cục bộ (máy ảo Android)
```powershell
$env:TRAVEL_AI_TOKEN = "demo-secret-token-24-chars-min"
$env:TRAVEL_STORE_PATH = ".\server\data\trips-store.json"
node .\server\index.mjs
# Kiểm tra health check:
Invoke-RestMethod http://127.0.0.1:8787/api/health
```
> Trên máy ảo Android Studio dùng URL `http://10.0.2.2:8787` (bản `debug`).

### Triển khai thử nghiệm qua HTTPS (máy thật / production)
1. Chạy `node ./server/index.mjs` trên `127.0.0.1:8787` (chỉ lắng nghe loopback).
2. Đặt sau reverse proxy có chứng chỉ TLS tự động (ví dụ **Caddy** hoặc **Cloudflare Tunnel**):
   ```caddyfile
   api.travelvn.example.com {
       reverse_proxy 127.0.0.1:8787
   }
   ```
   Hoặc dùng Cloudflare Tunnel nhanh cho buổi demo:
   ```powershell
   cloudflared tunnel --url http://127.0.0.1:8787
   ```
3. Build APK trỏ về URL HTTPS vừa có:
   ```powershell
   $env:TRAVEL_BACKEND_URL = "https://api.travelvn.example.com"
   .\gradlew.bat :app:assembleDebug
   ```
