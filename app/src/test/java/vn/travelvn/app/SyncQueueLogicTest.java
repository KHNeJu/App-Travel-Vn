package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SyncQueueLogicTest {

    @Test
    public void processesRetryableItemsAndTracksDoneFailedAndConflictStates() {
        MemoryQueueStore store = new MemoryQueueStore();
        store.add(new SyncQueueLogic.QueueItem(1, "trip-a", "upsert_trip", "Cập nhật Đà Lạt", "{}",
                SyncQueueLogic.STATUS_PENDING, 0, "", 1000, 1000));
        store.add(new SyncQueueLogic.QueueItem(2, "trip-b", "upsert_trip", "Cập nhật Huế", "{}",
                SyncQueueLogic.STATUS_PENDING, 0, "", 1001, 1001));
        store.add(new SyncQueueLogic.QueueItem(3, "trip-c", "upsert_trip", "Cập nhật Sa Pa", "{}",
                SyncQueueLogic.STATUS_PENDING, 0, "", 1002, 1002));

        SyncQueueLogic.BatchSummary summary = SyncQueueLogic.processAll(store, item -> switch (item.tripId()) {
            case "trip-a" -> new SyncQueueLogic.SendResult(true, false, "Đã đồng bộ v2");
            case "trip-b" -> new SyncQueueLogic.SendResult(false, true, "Xung đột phiên bản 409");
            default -> new SyncQueueLogic.SendResult(false, false, "Mất kết nối mạng");
        }, 2000L);

        assertEquals(1, summary.succeeded());
        assertEquals(1, summary.conflicts());
        assertEquals(1, summary.failed());
        assertEquals(SyncQueueLogic.STATUS_DONE, store.get(1).status());
        assertEquals(SyncQueueLogic.STATUS_CONFLICT, store.get(2).status());
        assertEquals(SyncQueueLogic.STATUS_FAILED, store.get(3).status());
        assertEquals(1, store.get(3).attempts());
        assertEquals("Mất kết nối mạng", store.get(3).lastError());

        // Retry when network returns -> previously failed trip-c succeeds on attempt #2
        SyncQueueLogic.BatchSummary retrySummary = SyncQueueLogic.processAll(store,
                item -> new SyncQueueLogic.SendResult(true, false, "Đã đồng bộ lại thành công"), 3000L);
        assertEquals(1, retrySummary.succeeded());
        assertEquals(SyncQueueLogic.STATUS_DONE, store.get(3).status());
        assertEquals(2, store.get(3).attempts());
        assertTrue(store.loadRetryable().isEmpty());
    }

    @Test
    public void queuesAndRetriesOfflineCloudTripDeletionUntilDone() {
        MemoryQueueStore store = new MemoryQueueStore();
        store.add(new SyncQueueLogic.QueueItem(10, "local-1", "delete_trip",
                "Xóa chuyến trên Cloud: Đà Lạt", "{\"cloudId\":\"cloud-xyz\"}",
                SyncQueueLogic.STATUS_PENDING, 0, "", 1000, 1000));

        // First attempt fails while offline
        SyncQueueLogic.BatchSummary offlineAttempt = SyncQueueLogic.processAll(store,
                item -> new SyncQueueLogic.SendResult(false, false, "Mất kết nối"), 2000L);
        assertEquals(1, offlineAttempt.failed());
        assertEquals(SyncQueueLogic.STATUS_FAILED, store.get(10).status());

        // Second attempt after reconnect succeeds (DELETE /api/trips/cloud-xyz)
        SyncQueueLogic.BatchSummary onlineAttempt = SyncQueueLogic.processAll(store, item -> {
            assertEquals("delete_trip", item.action());
            assertTrue(item.payloadJson().contains("cloud-xyz"));
            return new SyncQueueLogic.SendResult(true, false, "Đã xóa chuyến đi trên Cloud.");
        }, 3000L);
        assertEquals(1, onlineAttempt.succeeded());
        assertEquals(SyncQueueLogic.STATUS_DONE, store.get(10).status());
        assertEquals(2, store.get(10).attempts());
    }

    @Test
    public void mapsAllStatusesToReadableVietnameseLabels() {
        assertTrue(SyncQueueLogic.statusLabel(SyncQueueLogic.STATUS_PENDING).contains("Chờ gửi"));
        assertTrue(SyncQueueLogic.statusLabel(SyncQueueLogic.STATUS_DONE).contains("Đã gửi"));
        assertTrue(SyncQueueLogic.statusLabel(SyncQueueLogic.STATUS_FAILED).contains("lỗi"));
        assertTrue(SyncQueueLogic.statusLabel(SyncQueueLogic.STATUS_CONFLICT).contains("Xung đột"));
        assertFalse(SyncQueueLogic.statusLabel(null).isEmpty());
    }

    private static final class MemoryQueueStore implements SyncQueueLogic.Store {
        private final Map<Long, SyncQueueLogic.QueueItem> map = new LinkedHashMap<>();

        void add(SyncQueueLogic.QueueItem item) { map.put(item.id(), item); }
        SyncQueueLogic.QueueItem get(long id) { return map.get(id); }

        @Override
        public List<SyncQueueLogic.QueueItem> loadRetryable() {
            List<SyncQueueLogic.QueueItem> out = new ArrayList<>();
            for (SyncQueueLogic.QueueItem item : map.values()) {
                if (SyncQueueLogic.STATUS_PENDING.equals(item.status())
                        || SyncQueueLogic.STATUS_FAILED.equals(item.status())) {
                    out.add(item);
                }
            }
            return out;
        }

        @Override
        public void updateStatus(long id, String status, int attempts, String lastError, long updatedAt) {
            SyncQueueLogic.QueueItem old = map.get(id);
            if (old == null) return;
            map.put(id, new SyncQueueLogic.QueueItem(old.id(), old.tripId(), old.action(), old.summary(),
                    old.payloadJson(), status, attempts, lastError, old.createdAt(), updatedAt));
        }
    }
}
