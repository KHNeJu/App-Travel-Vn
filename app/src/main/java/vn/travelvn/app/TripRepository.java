package vn.travelvn.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * S3 + S4 + S5 — Persistence boundary thống nhất cho toàn bộ dữ liệu cục bộ:
 * chuyến đi, thành viên (UUID ổn định), lịch trình, chi tiêu, dữ liệu phụ trợ,
 * metadata đồng bộ, hàng đợi đồng bộ ngoại tuyến và nhắc lịch.
 */
final class TripRepository {
    interface TripValues {
        String id();
        String title();
        String destination();
        int days();
        int people();
        long budget();
        String interests();
        long startAt();
        List<String> stops();
        boolean manual();
    }

    private final TravelDb database;

    TripRepository(Context context) {
        database = TravelDb.get(context.getApplicationContext());
    }

    TravelDb.MigrationReport migrateLegacyData(SharedPreferences preferences) {
        return database.migrateFromPrefsIfNeeded(preferences);
    }

    TravelDb.MigrationReport verifyMigrationIntegrity(SharedPreferences preferences) {
        return database.verifyMigrationIntegrity(preferences);
    }

    void syncFromPreferences(SharedPreferences preferences) {
        database.syncFromPrefs(preferences);
    }

    List<TravelDb.TripRow> loadTrips() {
        return new ArrayList<>(database.loadTrips());
    }

    void upsertTrip(TravelDb.TripRow row) {
        database.upsertTrip(row);
    }

    JSONArray saveTrips(List<? extends TripValues> trips) throws JSONException {
        JSONArray snapshot = new JSONArray();
        for (TripValues trip : trips) {
            if (trip.id().isEmpty()) continue;
            database.upsertTrip(new TravelDb.TripRow(trip.id(), trip.title(), trip.destination(), trip.days(),
                    trip.people(), trip.budget(), trip.interests(), trip.startAt(), trip.stops(), trip.manual()));
            snapshot.put(new JSONObject().put("id", trip.id()).put("title", trip.title())
                    .put("destination", trip.destination()).put("days", trip.days()).put("people", trip.people())
                    .put("budget", trip.budget()).put("interests", trip.interests()).put("startAt", trip.startAt())
                    .put("stops", new JSONArray(trip.stops())).put("manual", trip.manual()));
        }
        return snapshot;
    }

    void deleteTrip(String tripId) {
        database.deleteTrip(tripId);
        database.deleteSyncMeta(tripId);
        database.deleteReminder(tripId);
        database.deleteSyncQueueForTrip(tripId);
    }

    // --- S4: Stable Member UUIDs ---

    List<MemberDirectory.Member> ensureTripMembers(String tripId, SharedPreferences storage, int count, String[] fallbackNames) {
        List<MemberDirectory.Member> stored = database.loadTripMembers(tripId);
        if (stored.isEmpty() && storage != null) {
            String rawIds = storage.getString("member_ids:" + tripId, "");
            if (!rawIds.isEmpty()) {
                try { stored = MemberDirectory.fromJson(new JSONArray(rawIds)); } catch (JSONException ignored) {}
            }
        }
        String[] legacyNames = new String[Math.max(1, count)];
        JSONArray customNames = new JSONArray();
        if (storage != null) {
            try { customNames = new JSONArray(storage.getString("members:" + tripId, "[]")); } catch (JSONException ignored) {}
        }
        for (int i = 0; i < legacyNames.length; i++) {
            String custom = customNames.optString(i, "").trim();
            if (!custom.isEmpty()) legacyNames[i] = custom;
            else if (fallbackNames != null && i < fallbackNames.length) legacyNames[i] = fallbackNames[i];
            else legacyNames[i] = i == 0 ? "Bạn" : "Thành viên " + (i + 1);
        }
        List<MemberDirectory.Member> ensured = MemberDirectory.ensureMembers(stored, legacyNames, count);
        if (stored.size() != ensured.size() || !stored.equals(ensured)) {
            saveTripMembers(tripId, storage, ensured);
        }
        return ensured;
    }

    void saveTripMembers(String tripId, SharedPreferences storage, List<MemberDirectory.Member> members) {
        database.saveTripMembers(tripId, members);
        if (storage != null) {
            try {
                JSONArray names = new JSONArray();
                for (MemberDirectory.Member m : members) names.put(m.name());
                storage.edit()
                        .putString("members:" + tripId, names.toString())
                        .putString("member_ids:" + tripId, MemberDirectory.toJson(members).toString())
                        .apply();
            } catch (JSONException ignored) {}
        }
    }

    List<MemberDirectory.Member> loadTripMembers(String tripId) {
        return database.loadTripMembers(tripId);
    }

    // --- Expenses ---

    List<TravelDb.ExpenseRow> loadExpenses(String tripId) {
        return database.loadExpenses(tripId);
    }

    void saveExpenses(String tripId, JSONArray array) {
        database.saveExpenses(tripId, array);
    }

    int minRequiredPeople(String tripId) {
        List<TravelDb.ExpenseRow> rows = database.loadExpenses(tripId);
        List<MemberDirectory.Member> members = database.loadTripMembers(tripId);
        return MemberDirectory.minRequiredPeople(rows, members);
    }

    // --- Itinerary ---

    boolean hasSavedActivities(String tripId, int dayIndex) {
        return database.hasSavedActivities(tripId, dayIndex);
    }

    List<String> loadActivities(String tripId, int dayIndex) {
        return database.loadActivities(tripId, dayIndex);
    }

    void saveActivities(String tripId, int dayIndex, List<String> items) {
        database.saveActivities(tripId, dayIndex, items);
    }

    Set<String> loadDoneStops(String tripId, int dayIndex) {
        return database.loadDoneStops(tripId, dayIndex);
    }

    void saveDoneStops(String tripId, int dayIndex, Set<String> doneSet) {
        database.saveDoneStops(tripId, dayIndex, doneSet);
    }

    // --- Aux tables & Diagnostics ---

    JSONArray loadAuxArray(String storageKey) {
        return database.loadAuxArray(storageKey);
    }

    void saveAuxArray(String storageKey, JSONArray array) {
        database.saveAuxArray(storageKey, array);
    }

    int countTable(String table) {
        return database.countTable(table);
    }

    // --- Sync Metadata ---

    TravelDb.SyncMetaRow loadSyncMeta(String tripId) {
        return database.loadSyncMeta(tripId);
    }

    void saveSyncMeta(TravelDb.SyncMetaRow meta) {
        database.saveSyncMeta(meta);
    }

    void deleteSyncMeta(String tripId) {
        database.deleteSyncMeta(tripId);
    }

    // --- S5: Offline Sync Queue ---

    long enqueueSyncChange(String tripId, String action, String summary, String payloadJson) {
        if (tripId == null || tripId.isEmpty()) return -1;
        return database.enqueueSyncChange(tripId, action, summary, payloadJson);
    }

    List<SyncQueueLogic.QueueItem> loadSyncQueue(boolean onlyRetryable) {
        return database.loadSyncQueue(onlyRetryable);
    }

    int countPendingSyncQueue() {
        return database.countPendingSyncQueue();
    }

    void updateSyncQueueStatus(long id, String status, int attempts, String lastError, long updatedAt) {
        database.updateSyncQueueStatus(id, status, attempts, lastError, updatedAt);
    }

    void markSyncQueueDoneForTrip(String tripId) {
        if (tripId == null || tripId.isEmpty()) return;
        database.markSyncQueueDoneForTrip(tripId);
    }

    void clearDoneSyncQueue() {
        database.clearDoneSyncQueue();
    }

    void clearAllSyncData() {
        database.clearAllSyncData();
    }

    SyncQueueLogic.Store asQueueStore() {
        return new SyncQueueLogic.Store() {
            @Override
            public List<SyncQueueLogic.QueueItem> loadRetryable() {
                return database.loadSyncQueue(true);
            }

            @Override
            public void updateStatus(long id, String status, int attempts, String lastError, long updatedAt) {
                database.updateSyncQueueStatus(id, status, attempts, lastError, updatedAt);
            }
        };
    }

    // --- Reminders ---

    TravelDb.ReminderRow loadReminder(String tripId) {
        return database.loadReminder(tripId);
    }

    List<TravelDb.ReminderRow> loadAllEnabledReminders() {
        return database.loadAllEnabledReminders();
    }

    void saveReminder(TravelDb.ReminderRow row) {
        database.saveReminder(row);
    }

    void deleteReminder(String tripId) {
        database.deleteReminder(tripId);
    }
}
