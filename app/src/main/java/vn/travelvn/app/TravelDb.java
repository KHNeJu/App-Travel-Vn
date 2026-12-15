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
    private static final int DB_VERSION = 2;
    private static volatile TravelDb instance;

    record TripRow(String id, String title, String destination, int days, int people,
                   long budget, String interests, long startAt, List<String> stops, boolean manual) {}

    record ExpenseRow(int orderIndex, String name, int payer, long amount, int participants, String category) {}

    record WeatherCacheRow(String payload, long fetchedAt) {}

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
                + "PRIMARY KEY (trip_id, item_order)"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS weather_cache ("
                + "cache_key TEXT PRIMARY KEY,"
                + "payload TEXT NOT NULL,"
                + "fetched_at INTEGER NOT NULL"
                + ")");

        createAuxiliaryTables(db);

        db.execSQL("CREATE TABLE IF NOT EXISTS kv_meta ("
                + "k TEXT PRIMARY KEY,"
                + "v TEXT NOT NULL"
                + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createAuxiliaryTables(db);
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
    void migrateFromPrefsIfNeeded(SharedPreferences prefs) {
        if (!"1".equals(getMeta("migrated_from_prefs_v1"))) {
            syncFromPrefs(prefs);
            putMeta("migrated_from_prefs_v1", "1");
            putMeta("migrated_aux_tables_v2", "1");
            return;
        }
        if (!"1".equals(getMeta("migrated_aux_tables_v2"))) {
            syncAuxFromPrefs(prefs);
            putMeta("migrated_aux_tables_v2", "1");
        }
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
                } else if (key.startsWith("packing_items:") || key.startsWith("journal:")
                        || key.startsWith("reviews:") || key.startsWith("place_reviews:")) {
                    putAuxArrayTx(db, key, raw);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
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
            while (c.moveToNext()) {
                out.add(new ExpenseRow(
                        c.getInt(c.getColumnIndexOrThrow("item_order")),
                        c.getString(c.getColumnIndexOrThrow("name")),
                        c.getInt(c.getColumnIndexOrThrow("payer")),
                        c.getLong(c.getColumnIndexOrThrow("amount")),
                        c.getInt(c.getColumnIndexOrThrow("participants")),
                        c.getString(c.getColumnIndexOrThrow("category"))
                ));
            }
        }
        return out;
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
