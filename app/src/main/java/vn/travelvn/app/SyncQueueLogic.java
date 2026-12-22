package vn.travelvn.app;

import java.util.List;

/**
 * S5 — Bộ xử lý hàng đợi đồng bộ ngoại tuyến thuần Java (tách khỏi Android UI để kiểm thử đầy đủ).
 * Theo dõi trạng thái từng thay đổi: pending -> sending -> done / failed / conflict.
 */
final class SyncQueueLogic {
    static final String STATUS_PENDING = "pending";
    static final String STATUS_SENDING = "sending";
    static final String STATUS_FAILED = "failed";
    static final String STATUS_CONFLICT = "conflict";
    static final String STATUS_DONE = "done";

    record QueueItem(long id, String tripId, String action, String summary, String payloadJson,
                     String status, int attempts, String lastError, long createdAt, long updatedAt) {}

    record SendResult(boolean ok, boolean conflict, String message) {}

    record BatchSummary(int succeeded, int failed, int conflicts) {}

    interface Store {
        List<QueueItem> loadRetryable();
        void updateStatus(long id, String status, int attempts, String lastError, long updatedAt);
    }

    interface Sender {
        SendResult send(QueueItem item);
    }

    private SyncQueueLogic() {}

    static BatchSummary processAll(Store store, Sender sender, long nowMs) {
        int ok = 0, failed = 0, conflicts = 0;
        for (QueueItem item : store.loadRetryable()) {
            SendResult res = processOne(store, sender, item, nowMs);
            if (res.ok()) ok++;
            else if (res.conflict()) conflicts++;
            else failed++;
        }
        return new BatchSummary(ok, failed, conflicts);
    }

    static SendResult processOne(Store store, Sender sender, QueueItem item, long nowMs) {
        int nextAttempt = item.attempts() + 1;
        store.updateStatus(item.id(), STATUS_SENDING, nextAttempt, "", nowMs);
        SendResult result = sender.send(item);
        if (result == null) {
            store.updateStatus(item.id(), STATUS_FAILED, nextAttempt, "Không nhận được phản hồi.", nowMs);
            return new SendResult(false, false, "Không nhận được phản hồi.");
        }
        if (result.ok()) {
            store.updateStatus(item.id(), STATUS_DONE, nextAttempt, "", nowMs);
        } else if (result.conflict()) {
            store.updateStatus(item.id(), STATUS_CONFLICT, nextAttempt,
                    result.message() == null ? "Xung đột phiên bản" : result.message(), nowMs);
        } else {
            store.updateStatus(item.id(), STATUS_FAILED, nextAttempt,
                    result.message() == null ? "Đồng bộ thất bại" : result.message(), nowMs);
        }
        return result;
    }

    static String statusLabel(String status) {
        if (status == null) return "⏳ Chờ gửi";
        return switch (status) {
            case STATUS_SENDING -> "🔄 Đang gửi…";
            case STATUS_DONE -> "✅ Đã gửi";
            case STATUS_CONFLICT -> "⚠️ Xung đột";
            case STATUS_FAILED -> "❌ Gửi lỗi";
            default -> "⏳ Chờ gửi";
        };
    }
}
