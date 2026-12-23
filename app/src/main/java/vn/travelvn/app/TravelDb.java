package vn.travelvn.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cơ sở dữ liệu SQLite cục bộ của Travel VN (SQLiteOpenHelper chuẩn Android).
 * Tự động di chuyển dữ liệu từ SharedPreferences ở lần chạy đầu tiên để không mất dữ liệu cũ.
 */
final class TravelDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "travel_vn.db";
    private static final int DB_VERSION = 4;
    private static volatile TravelDb instance;

    record TripRow(String id, String title, String destination, int days, int people,
                   long budget, String interests, long startAt, List<String> stops, boolean manual) {}

    record ExpenseRow(int orderIndex, String name, int payer, long amount, int participants,
                      String category, String payerId, List<String> participantIds) {
        ExpenseRow(int orderIndex, String name, int payer, long amount, int participants, String category) {
            this(orderIndex, name, payer, amount, participants, category, "", java.util.Collections.emptyList());
        }
    }

    record MigrationReport(int tripsInPrefs, int tripsInDb, int expensesInDb, int membersMigrated, boolean consistent) {}

    record WeatherCacheRow(String payload, long fetchedAt) {}

    record SyncMetaRow(String tripId, String cloudId, int version, String role, String syncState,
                       String inviteCode, String membersJson, long lastSyncedAt) {}

    record ReminderRow(String tripId, int requestCode, long triggerAt, String title, String body, boolean enabled) {}

    static TravelDb get(Context context) {
        TravelDb current = instance;
        if (current != null) return current;
        synchronized (TravelDb.class) {
            if (instance == null) {
                instance = new TravelDb(context.getApplicationContext());
            }
            return instance;
        }
    }

    private TravelDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trips ("
                + "id TEXT PRIMARY KEY,"
                + "title TEXT NOT NULL,"
                + "destination TEXT NOT NULL,"
                + "days INTEGER NOT NULL,"
                + "people INTEGER NOT NULL,"
                + "budget INTEGER NOT NULL DEFAULT 0,"
                + "interests TEXT NOT NULL DEFAULT '',"
                + "start_at INTEGER NOT NULL DEFAULT 0,"
                + "stops_json TEXT NOT NULL DEFAULT '[]',"
                + "manual INTEGER NOT NULL DEFAULT 0,"
                + "updated_at INTEGER NOT NULL DEFAULT 0"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS activities ("
                + "trip_id TEXT NOT NULL,"
                + "day_index INTEGER NOT NULL,"
                + "item_order INTEGER NOT NULL,"
                + "entry TEXT NOT NULL,"
                + "PRIMARY KEY (trip_id, day_index, item_order)"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS done_stops ("
                + "trip_id TEXT NOT NULL,"
                + "day_index INTEGER NOT NULL,"
                + "folded_title TEXT NOT NULL,"
                + "PRIMARY KEY (trip_id, day_index, folded_title)"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS expenses ("
                + "trip_id TEXT NOT NULL,"
                + "item_order INTEGER NOT NULL,"
                + "name TEXT NOT NULL,"
                + "payer INTEGER NOT NULL,"
                + "amount INTEGER NOT NULL,"
                + "participants INTEGER NOT NULL,"
                + "category TEXT NOT NULL DEFAULT 'Khác',"
                + "payer_id TEXT NOT NULL DEFAULT '',"
                + "participant_ids_json TEXT NOT NULL DEFAULT '[]',"
                + "PRIMARY KEY (trip_id, item_order)"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS weather_cache ("
                + "cache_key TEXT PRIMARY KEY,"
                + "payload TEXT NOT NULL,"
                + "fetched_at INTEGER NOT NULL"
                + ")");

        createAuxiliaryTables(db);
        createSyncAndReminderTables(db);
        createMembersAndQueueTables(db);

        db.execSQL("CREATE TABLE IF NOT EXISTS kv_meta ("
                + "k TEXT PRIMARY KEY,"
                + "v TEXT NOT NULL"
                + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createAuxiliaryTables(db);
        if (oldVersion < 3) createSyncAndReminderTables(db);
        if (oldVersion < 4) {
            try { db.execSQL("ALTER TABLE expenses ADD COLUMN payer_id TEXT NOT NULL DEFAULT ''"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE expenses ADD COLUMN participant_ids_json TEXT NOT NULL DEFAULT '[]'"); } catch (Exception ignored) {}
            createMembersAndQueueTables(db);
        }
    }

    private static void createMembersAndQueueTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_members ("
                + "trip_id TEXT NOT NULL,"
                + "member_order INTEGER NOT NULL,"
                + "member_id TEXT NOT NULL,"
                + "name TEXT NOT NULL,"
                + "PRIMARY KEY (trip_id, member_id)"
                + ")");
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_queue ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "trip_id TEXT NOT NULL,"
                + "action TEXT NOT NULL,"
                + "summary TEXT NOT NULL DEFAULT '',"
                + "payload_json TEXT NOT NULL DEFAULT '{}',"
                + "status TEXT NOT NULL DEFAULT 'pending',"
                + "attempts INTEGER NOT NULL DEFAULT 0,"
                + "last_error TEXT NOT NULL DEFAULT '',"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL"
                + ")");
    }

    private static void createSyncAndReminderTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trip_sync ("
                + "trip_id TEXT PRIMARY KEY,"
                + "cloud_id TEXT NOT NULL DEFAULT '',"
                + "version INTEGER NOT NULL DEFAULT 0,"
                + "role TEXT NOT NULL DEFAULT 'owner',"
                + "sync_state TEXT NOT NULL DEFAULT 'local',"
                + "invite_code TEXT NOT NULL DEFAULT '',"
                + "members_json TEXT NOT NULL DEFAULT '[]',"
                + "last_synced_at INTEGER NOT NULL DEFAULT 0"
                + ")");
        db.execSQL("CREATE TABLE IF NOT EXISTS reminders ("
                + "trip_id TEXT PRIMARY KEY,"
                + "request_code INTEGER NOT NULL,"
                + "trigger_at INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "body TEXT NOT NULL,"
                + "enabled INTEGER NOT NULL DEFAULT 1"
                + ")");
    }

    private static void createAuxiliaryTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS packing_items ("
                + "trip_id TEXT PRIMARY KEY, payload TEXT NOT NULL, updated_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS journal_entries ("
                + "trip_id TEXT PRIMARY KEY, payload TEXT NOT NULL, updated_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS reviews ("
                + "storage_key TEXT PRIMARY KEY, payload TEXT NOT NULL, updated_at INTEGER NOT NULL DEFAULT 0)");
    }

    /** Di chuyển một lần dữ liệu cũ từ SharedPreferences sang SQLite (an toàn, không mất dữ liệu). */
    MigrationReport migrateFromPrefsIfNeeded(SharedPreferences prefs) {
        if (!"1".equals(getMeta("migrated_from_prefs_v1"))) {
            syncFromPrefs(prefs);
            putMeta("migrated_from_prefs_v1", "1");
            putMeta("migrated_aux_tables_v2", "1");
            putMeta("migrated_member_uuids_v4", "1");
        } else {
            if (!"1".equals(getMeta("migrated_aux_tables_v2"))) {
                syncAuxFromPrefs(prefs);
                putMeta("migrated_aux_tables_v2", "1");
            }
            if (!"1".equals(getMeta("migrated_member_uuids_v4"))) {
                migrateMembersAndExpensesToUuids(prefs);
                putMeta("migrated_member_uuids_v4", "1");
            }
        }
        return verifyMigrationIntegrity(prefs);
    }

    /** Kiểm tra tính nhất quán trước/sau migration và tự đồng bộ lại nếu DB thiếu chuyến so với prefs. */
    MigrationReport verifyMigrationIntegrity(SharedPreferences prefs) {
        JSONArray prefTrips = parseArray(prefs.getString("trips", "[]"));
        int validPrefTrips = 0;
        for (int i = 0; i < prefTrips.length(); i++) {
            JSONObject obj = prefTrips.optJSONObject(i);
            if (obj != null && !obj.optString("id").trim().isEmpty()) validPrefTrips++;
        }
        int dbTrips = countTable("trips");
        if (validPrefTrips > 0 && dbTrips == 0) {
            syncFromPrefs(prefs);
            dbTrips = countTable("trips");
        }
        int dbExpenses = countTable("expenses");
        int dbMembers = countTable("trip_members");
        return new MigrationReport(validPrefTrips, dbTrips, dbExpenses, dbMembers, dbTrips >= validPrefTrips);
    }

    private void migrateMembersAndExpensesToUuids(SharedPreferences prefs) {
        List<TripRow> trips = loadTrips();
        List<String> allIds = new ArrayList<>();
        allIds.add("");
        for (TripRow t : trips) allIds.add(t.id());
        SharedPreferences.Editor editor = prefs.edit();
        boolean prefsChanged = false;
        for (String tripId : allIds) {
            int count = 5;
            if (!tripId.isEmpty()) {
                for (TripRow t : trips) if (tripId.equals(t.id())) { count = Math.max(1, t.people()); break; }
            }
            JSONArray legacyNamesArr = parseArray(prefs.getString("members:" + tripId, "[]"));
            String[] legacyNames = new String[legacyNamesArr.length()];
            for (int i = 0; i < legacyNamesArr.length(); i++) legacyNames[i] = legacyNamesArr.optString(i);
            List<MemberDirectory.Member> existing = loadTripMembers(tripId);
            if (existing.isEmpty()) {
                existing = MemberDirectory.fromJson(parseArray(prefs.getString("member_ids:" + tripId, "[]")));
            }
            List<MemberDirectory.Member> ensured = MemberDirectory.ensureMembers(existing, legacyNames, count);
            saveTripMembers(tripId, ensured);
            try {
                editor.putString("member_ids:" + tripId, MemberDirectory.toJson(ensured).toString());
                prefsChanged = true;
            } catch (JSONException ignored) {}

            String expKey = tripId.isEmpty() ? "expenses" : "expenses:" + tripId;
            JSONArray rawExp = parseArray(prefs.getString(expKey, "[]"));
            if (rawExp.length() > 0) {
                try {
                    if (MemberDirectory.migrateLegacyExpenses(rawExp, ensured)) {
                        saveExpenses(tripId, rawExp);
                        editor.putString(expKey, rawExp.toString());
                        prefsChanged = true;
                    }
                } catch (JSONException ignored) {}
            }
        }
        if (prefsChanged) editor.apply();
    }

    private void syncAuxFromPrefs(SharedPreferences prefs) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("packing_items", null, null);
            db.delete("journal_entries", null, null);
            db.delete("reviews", null, null);
            for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                if (!(entry.getValue() instanceof String raw)) continue;
                String key = entry.getKey();
                if (key.startsWith("packing_items:") || key.startsWith("journal:")
                        || key.startsWith("reviews:") || key.startsWith("place_reviews:")) {
                    putAuxArrayTx(db, key, raw);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Đồng bộ toàn bộ dữ liệu chuyến đi, hoạt động, chi tiêu từ SharedPreferences vào SQLite (dùng khi khôi phục backup). */
    void syncFromPrefs(SharedPreferences prefs) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("trips", null, null);
            db.delete("activities", null, null);
            db.delete("done_stops", null, null);
            db.delete("expenses", null, null);
            db.delete("trip_members", null, null);
            db.delete("packing_items", null, null);
            db.delete("journal_entries", null, null);
            db.delete("reviews", null, null);

            JSONArray tripsArr = parseArray(prefs.getString("trips", "[]"));
            for (int i = 0; i < tripsArr.length(); i++) {
                JSONObject item = tripsArr.optJSONObject(i);
                if (item == null || item.optString("id").isEmpty()) continue;
                ContentValues cv = new ContentValues();
                cv.put("id", item.optString("id"));
                cv.put("title", item.optString("title"));
                cv.put("destination", item.optString("destination"));
                cv.put("days", Math.max(1, item.optInt("days", 1)));
                cv.put("people", Math.max(1, item.optInt("people", 1)));
                cv.put("budget", Math.max(0, item.optLong("budget", 0)));
                cv.put("interests", item.optString("interests", ""));
                cv.put("start_at", item.optLong("startAt", 0));
                JSONArray stops = item.optJSONArray("stops");
                cv.put("stops_json", stops != null ? stops.toString() : "[]");
                cv.put("manual", item.optBoolean("manual", false) ? 1 : 0);
                cv.put("updated_at", System.currentTimeMillis() + i);
                db.insertWithOnConflict("trips", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }

            for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                String key = entry.getKey();
                if (!(entry.getValue() instanceof String raw)) continue;
                if (key.startsWith("plan:")) {
                    String[] parts = key.split(":", 3);
                    if (parts.length == 3) {
                        try {
                            int dayIdx = Integer.parseInt(parts[2]);
                            insertActivitiesTx(db, parts[1], dayIdx, parseArray(raw));
                        } catch (NumberFormatException ignored) {}
                    }
                } else if (key.startsWith("done:")) {
                    String[] parts = key.split(":", 3);
                    if (parts.length == 3) {
                        try {
                            int dayIdx = Integer.parseInt(parts[2]);
                            insertDoneTx(db, parts[1], dayIdx, parseArray(raw));
                        } catch (NumberFormatException ignored) {}
                    }
                } else if ("expenses".equals(key)) {
                    insertExpensesTx(db, "", parseArray(raw));
                } else if (key.startsWith("expenses:")) {
                    insertExpensesTx(db, key.substring("expenses:".length()), parseArray(raw));
                } else if (key.startsWith("member_ids:")) {
                    insertTripMembersTx(db, key.substring("member_ids:".length()),
                            MemberDirectory.fromJson(parseArray(raw)));
                } else if (key.startsWith("packing_items:") || key.startsWith("journal:")
                        || key.startsWith("reviews:") || key.startsWith("place_reviews:")) {
                    putAuxArrayTx(db, key, raw);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        migrateMembersAndExpensesToUuids(prefs);
    }

    List<TripRow> loadTrips() {
        List<TripRow> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("trips", null, null, null, null, null, "updated_at ASC")) {
            while (c.moveToNext()) {
                String id = c.getString(c.getColumnIndexOrThrow("id"));
                String title = c.getString(c.getColumnIndexOrThrow("title"));
                String dest = c.getString(c.getColumnIndexOrThrow("destination"));
                int days = c.getInt(c.getColumnIndexOrThrow("days"));
                int people = c.getInt(c.getColumnIndexOrThrow("people"));
                long budget = c.getLong(c.getColumnIndexOrThrow("budget"));
                String interests = c.getString(c.getColumnIndexOrThrow("interests"));
                long startAt = c.getLong(c.getColumnIndexOrThrow("start_at"));
                JSONArray stopsArr = parseArray(c.getString(c.getColumnIndexOrThrow("stops_json")));
                List<String> stops = new ArrayList<>();
                for (int i = 0; i < stopsArr.length(); i++) {
                    String s = stopsArr.optString(i).trim();
                    if (!s.isEmpty()) stops.add(s);
                }
                boolean manual = c.getInt(c.getColumnIndexOrThrow("manual")) != 0;
                out.add(new TripRow(id, title, dest, days, people, budget, interests, startAt, stops, manual));
            }
        }
        return out;
    }

    void upsertTrip(TripRow row) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", row.id());
        cv.put("title", row.title());
        cv.put("destination", row.destination());
        cv.put("days", row.days());
        cv.put("people", row.people());
        cv.put("budget", row.budget());
        cv.put("interests", row.interests());
        cv.put("start_at", row.startAt());
        cv.put("stops_json", new JSONArray(row.stops()).toString());
        cv.put("manual", row.manual() ? 1 : 0);
        cv.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict("trips", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    void deleteTrip(String tripId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("trips", "id = ?", new String[]{tripId});
            db.delete("activities", "trip_id = ?", new String[]{tripId});
            db.delete("done_stops", "trip_id = ?", new String[]{tripId});
            db.delete("expenses", "trip_id = ?", new String[]{tripId});
            db.delete("trip_members", "trip_id = ?", new String[]{tripId});
            db.delete("packing_items", "trip_id = ?", new String[]{tripId});
            db.delete("journal_entries", "trip_id = ?", new String[]{tripId});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    boolean hasSavedActivities(String tripId, int dayIndex) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT 1 FROM activities WHERE trip_id = ? AND day_index = ? LIMIT 1",
                new String[]{tripId, Integer.toString(dayIndex)})) {
            return c.moveToFirst();
        }
    }

    List<String> loadActivities(String tripId, int dayIndex) {
        List<String> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("activities", new String[]{"entry"},
                "trip_id = ? AND day_index = ?",
                new String[]{tripId, Integer.toString(dayIndex)},
                null, null, "item_order ASC")) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    void saveActivities(String tripId, int dayIndex, List<String> items) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("activities", "trip_id = ? AND day_index = ?",
                    new String[]{tripId, Integer.toString(dayIndex)});
            for (int i = 0; i < items.size(); i++) {
                ContentValues cv = new ContentValues();
                cv.put("trip_id", tripId);
                cv.put("day_index", dayIndex);
                cv.put("item_order", i);
                cv.put("entry", items.get(i));
                db.insert("activities", null, cv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    Set<String> loadDoneStops(String tripId, int dayIndex) {
        Set<String> set = new HashSet<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("done_stops", new String[]{"folded_title"},
                "trip_id = ? AND day_index = ?",
                new String[]{tripId, Integer.toString(dayIndex)},
                null, null, null)) {
            while (c.moveToNext()) set.add(c.getString(0));
        }
        return set;
    }

    void saveDoneStops(String tripId, int dayIndex, Set<String> doneSet) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("done_stops", "trip_id = ? AND day_index = ?",
                    new String[]{tripId, Integer.toString(dayIndex)});
            for (String folded : doneSet) {
                ContentValues cv = new ContentValues();
                cv.put("trip_id", tripId);
                cv.put("day_index", dayIndex);
                cv.put("folded_title", folded);
                db.insertWithOnConflict("done_stops", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<ExpenseRow> loadExpenses(String tripId) {
        List<ExpenseRow> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("expenses", null, "trip_id = ?", new String[]{tripId},
                null, null, "item_order ASC")) {
            int payerIdCol = c.getColumnIndex("payer_id");
            int participantIdsCol = c.getColumnIndex("participant_ids_json");
            while (c.moveToNext()) {
                String payerId = payerIdCol >= 0 ? c.getString(payerIdCol) : "";
                List<String> participantIds = participantIdsCol >= 0
                        ? MemberDirectory.parseIdList(parseArray(c.getString(participantIdsCol)))
                        : java.util.Collections.emptyList();
                out.add(new ExpenseRow(
                        c.getInt(c.getColumnIndexOrThrow("item_order")),
                        c.getString(c.getColumnIndexOrThrow("name")),
                        c.getInt(c.getColumnIndexOrThrow("payer")),
                        c.getLong(c.getColumnIndexOrThrow("amount")),
                        c.getInt(c.getColumnIndexOrThrow("participants")),
                        c.getString(c.getColumnIndexOrThrow("category")),
                        payerId == null ? "" : payerId,
                        participantIds
                ));
            }
        }
        return out;
    }

    List<MemberDirectory.Member> loadTripMembers(String tripId) {
        List<MemberDirectory.Member> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("trip_members", new String[]{"member_id", "name"},
                "trip_id = ?", new String[]{tripId}, null, null, "member_order ASC")) {
            while (c.moveToNext()) {
                out.add(new MemberDirectory.Member(c.getString(0), c.getString(1)));
            }
        }
        return out;
    }

    void saveTripMembers(String tripId, List<MemberDirectory.Member> members) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("trip_members", "trip_id = ?", new String[]{tripId});
            insertTripMembersTx(db, tripId, members);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static void insertTripMembersTx(SQLiteDatabase db, String tripId, List<MemberDirectory.Member> members) {
        if (members == null) return;
        for (int i = 0; i < members.size(); i++) {
            MemberDirectory.Member m = members.get(i);
            ContentValues cv = new ContentValues();
            cv.put("trip_id", tripId);
            cv.put("member_order", i);
            cv.put("member_id", m.id());
            cv.put("name", m.name());
            db.insertWithOnConflict("trip_members", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
    }

    long enqueueSyncChange(String tripId, String action, String summary, String payloadJson) {
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            // Gộp các thay đổi đang chờ/lỗi của cùng một chuyến đi để tránh trùng lặp trong hàng đợi
            try (Cursor c = db.query("sync_queue", new String[]{"id"},
                    "trip_id = ? AND status IN ('pending', 'failed', 'conflict')",
                    new String[]{tripId}, null, null, "id DESC", "1")) {
                if (c.moveToFirst()) {
                    long existingId = c.getLong(0);
                    ContentValues cv = new ContentValues();
                    cv.put("action", action);
                    cv.put("summary", summary == null ? "" : summary);
                    cv.put("payload_json", payloadJson == null ? "{}" : payloadJson);
                    cv.put("status", SyncQueueLogic.STATUS_PENDING);
                    cv.put("last_error", "");
                    cv.put("updated_at", now);
                    db.update("sync_queue", cv, "id = ?", new String[]{Long.toString(existingId)});
                    db.setTransactionSuccessful();
                    return existingId;
                }
            }
            ContentValues cv = new ContentValues();
            cv.put("trip_id", tripId);
            cv.put("action", action);
            cv.put("summary", summary == null ? "" : summary);
            cv.put("payload_json", payloadJson == null ? "{}" : payloadJson);
            cv.put("status", SyncQueueLogic.STATUS_PENDING);
            cv.put("attempts", 0);
            cv.put("last_error", "");
            cv.put("created_at", now);
            cv.put("updated_at", now);
            long id = db.insert("sync_queue", null, cv);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    List<SyncQueueLogic.QueueItem> loadSyncQueue(boolean onlyRetryable) {
        List<SyncQueueLogic.QueueItem> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String where = onlyRetryable ? "status IN ('pending', 'failed')" : null;
        try (Cursor c = db.query("sync_queue", null, where, null, null, null, "updated_at DESC", "50")) {
            while (c.moveToNext()) {
                out.add(new SyncQueueLogic.QueueItem(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("trip_id")),
                        c.getString(c.getColumnIndexOrThrow("action")),
                        c.getString(c.getColumnIndexOrThrow("summary")),
                        c.getString(c.getColumnIndexOrThrow("payload_json")),
                        c.getString(c.getColumnIndexOrThrow("status")),
                        c.getInt(c.getColumnIndexOrThrow("attempts")),
                        c.getString(c.getColumnIndexOrThrow("last_error")),
                        c.getLong(c.getColumnIndexOrThrow("created_at")),
                        c.getLong(c.getColumnIndexOrThrow("updated_at"))
                ));
            }
        }
        return out;
    }

    int countPendingSyncQueue() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM sync_queue WHERE status IN ('pending', 'failed', 'conflict')", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    void updateSyncQueueStatus(long id, String status, int attempts, String lastError, long updatedAt) {
        ContentValues cv = new ContentValues();
        cv.put("status", status);
        cv.put("attempts", attempts);
        cv.put("last_error", lastError == null ? "" : lastError);
        cv.put("updated_at", updatedAt);
        getWritableDatabase().update("sync_queue", cv, "id = ?", new String[]{Long.toString(id)});
    }

    void markSyncQueueDoneForTrip(String tripId) {
        ContentValues cv = new ContentValues();
        cv.put("status", SyncQueueLogic.STATUS_DONE);
        cv.put("last_error", "");
        cv.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update("sync_queue", cv,
                "trip_id = ? AND status != 'done'", new String[]{tripId});
    }

    void clearDoneSyncQueue() {
        getWritableDatabase().delete("sync_queue", "status = 'done'", null);
    }

    void deleteSyncQueueForTrip(String tripId) {
        getWritableDatabase().delete("sync_queue", "trip_id = ?", new String[]{tripId});
    }

    void clearAllSyncData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("trip_sync", null, null);
            db.delete("sync_queue", null, null);
            db.delete("reminders", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void saveExpenses(String tripId, JSONArray array) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("expenses", "trip_id = ?", new String[]{tripId});
            insertExpensesTx(db, tripId, array);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Read JSON-backed user data from its normalized table; null means it has not been migrated. */
    JSONArray loadAuxArray(String storageKey) {
        AuxTable table = auxTable(storageKey);
        if (table == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(table.name(), new String[]{"payload"}, table.keyColumn() + " = ?",
                new String[]{table.rowKey(storageKey)}, null, null, null)) {
            return c.moveToFirst() ? parseArray(c.getString(0)) : null;
        }
    }

    void saveAuxArray(String storageKey, JSONArray array) {
        AuxTable table = auxTable(storageKey);
        if (table == null) return;
        ContentValues cv = new ContentValues();
        cv.put(table.keyColumn(), table.rowKey(storageKey));
        cv.put("payload", array == null ? "[]" : array.toString());
        cv.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(table.name(), null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    WeatherCacheRow getWeatherCache(String cacheKey) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("weather_cache", new String[]{"payload", "fetched_at"},
                "cache_key = ?", new String[]{cacheKey}, null, null, null)) {
            if (c.moveToFirst()) return new WeatherCacheRow(c.getString(0), c.getLong(1));
        }
        return null;
    }

    void putWeatherCache(String cacheKey, String payload, long fetchedAt) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("cache_key", cacheKey);
        cv.put("payload", payload);
        cv.put("fetched_at", fetchedAt);
        db.insertWithOnConflict("weather_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    SyncMetaRow loadSyncMeta(String tripId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("trip_sync", null, "trip_id = ?", new String[]{tripId}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            return new SyncMetaRow(
                    c.getString(c.getColumnIndexOrThrow("trip_id")),
                    c.getString(c.getColumnIndexOrThrow("cloud_id")),
                    c.getInt(c.getColumnIndexOrThrow("version")),
                    c.getString(c.getColumnIndexOrThrow("role")),
                    c.getString(c.getColumnIndexOrThrow("sync_state")),
                    c.getString(c.getColumnIndexOrThrow("invite_code")),
                    c.getString(c.getColumnIndexOrThrow("members_json")),
                    c.getLong(c.getColumnIndexOrThrow("last_synced_at"))
            );
        }
    }

    void saveSyncMeta(SyncMetaRow meta) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("trip_id", meta.tripId());
        cv.put("cloud_id", meta.cloudId() == null ? "" : meta.cloudId());
        cv.put("version", meta.version());
        cv.put("role", meta.role() == null ? "owner" : meta.role());
        cv.put("sync_state", meta.syncState() == null ? "local" : meta.syncState());
        cv.put("invite_code", meta.inviteCode() == null ? "" : meta.inviteCode());
        cv.put("members_json", meta.membersJson() == null ? "[]" : meta.membersJson());
        cv.put("last_synced_at", meta.lastSyncedAt());
        db.insertWithOnConflict("trip_sync", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    void deleteSyncMeta(String tripId) {
        getWritableDatabase().delete("trip_sync", "trip_id = ?", new String[]{tripId});
    }

    ReminderRow loadReminder(String tripId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("reminders", null, "trip_id = ?", new String[]{tripId}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            return new ReminderRow(
                    c.getString(c.getColumnIndexOrThrow("trip_id")),
                    c.getInt(c.getColumnIndexOrThrow("request_code")),
                    c.getLong(c.getColumnIndexOrThrow("trigger_at")),
                    c.getString(c.getColumnIndexOrThrow("title")),
                    c.getString(c.getColumnIndexOrThrow("body")),
                    c.getInt(c.getColumnIndexOrThrow("enabled")) != 0
            );
        }
    }

    List<ReminderRow> loadAllEnabledReminders() {
        List<ReminderRow> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("reminders", null, "enabled = 1", null, null, null, "trigger_at ASC")) {
            while (c.moveToNext()) {
                out.add(new ReminderRow(
                        c.getString(c.getColumnIndexOrThrow("trip_id")),
                        c.getInt(c.getColumnIndexOrThrow("request_code")),
                        c.getLong(c.getColumnIndexOrThrow("trigger_at")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("body")),
                        true
                ));
            }
        }
        return out;
    }

    void saveReminder(ReminderRow row) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("trip_id", row.tripId());
        cv.put("request_code", row.requestCode());
        cv.put("trigger_at", row.triggerAt());
        cv.put("title", row.title());
        cv.put("body", row.body());
        cv.put("enabled", row.enabled() ? 1 : 0);
        db.insertWithOnConflict("reminders", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    void deleteReminder(String tripId) {
        getWritableDatabase().delete("reminders", "trip_id = ?", new String[]{tripId});
    }

    int countTable(String table) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + table, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private String getMeta(String key) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query("kv_meta", new String[]{"v"}, "k = ?", new String[]{key}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }

    private void putMeta(String key, String value) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("k", key);
        cv.put("v", value);
        db.insertWithOnConflict("kv_meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static void insertActivitiesTx(SQLiteDatabase db, String tripId, int dayIdx, JSONArray arr) {
        for (int i = 0; i < arr.length(); i++) {
            ContentValues cv = new ContentValues();
            cv.put("trip_id", tripId);
            cv.put("day_index", dayIdx);
            cv.put("item_order", i);
            cv.put("entry", arr.optString(i));
            db.insertWithOnConflict("activities", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
    }

    private static void insertDoneTx(SQLiteDatabase db, String tripId, int dayIdx, JSONArray arr) {
        for (int i = 0; i < arr.length(); i++) {
            String folded = arr.optString(i).trim();
            if (folded.isEmpty()) continue;
            ContentValues cv = new ContentValues();
            cv.put("trip_id", tripId);
            cv.put("day_index", dayIdx);
            cv.put("folded_title", folded);
            db.insertWithOnConflict("done_stops", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    private static void insertExpensesTx(SQLiteDatabase db, String tripId, JSONArray arr) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj == null) continue;
            ContentValues cv = new ContentValues();
            cv.put("trip_id", tripId);
            cv.put("item_order", i);
            cv.put("name", obj.optString("name"));
            cv.put("payer", obj.optInt("payer", 0));
            cv.put("amount", obj.optLong("amount", 0));
            cv.put("participants", obj.optInt("participants", 1));
            String cat = obj.optString("category", "").trim();
            cv.put("category", cat.isEmpty() ? "Khác" : cat);
            cv.put("payer_id", obj.optString("payerId", ""));
            JSONArray pids = obj.optJSONArray("participantIds");
            cv.put("participant_ids_json", pids != null ? pids.toString() : "[]");
            db.insertWithOnConflict("expenses", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
    }

    private record AuxTable(String name, String keyColumn, String prefix) {
        String rowKey(String storageKey) { return storageKey.substring(prefix.length()); }
    }

    private static AuxTable auxTable(String storageKey) {
        if (storageKey == null) return null;
        if (storageKey.startsWith("packing_items:")) return new AuxTable("packing_items", "trip_id", "packing_items:");
        if (storageKey.startsWith("journal:")) return new AuxTable("journal_entries", "trip_id", "journal:");
        if (storageKey.startsWith("reviews:") || storageKey.startsWith("place_reviews:")) {
            return new AuxTable("reviews", "storage_key", "");
        }
        return null;
    }

    private static void putAuxArrayTx(SQLiteDatabase db, String storageKey, String raw) {
        AuxTable table = auxTable(storageKey);
        if (table == null) return;
        ContentValues cv = new ContentValues();
        cv.put(table.keyColumn(), table.rowKey(storageKey));
        cv.put("payload", raw);
        cv.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict(table.name(), null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private static JSONArray parseArray(String raw) {
        try { return new JSONArray(raw); }
        catch (JSONException error) { return new JSONArray(); }
    }
}
