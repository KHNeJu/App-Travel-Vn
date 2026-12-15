package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class TripBackupTest {
    @Test
    public void exportsOnlyTravelDataAndOmitsJournalPhotoPaths() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"trip-a\",\"title\":\"Huế\"}]")
                .putString("plan:trip-a:0", "[\"09:00 Đại Nội\"]")
                .putString("journal:trip-a", "[{\"text\":\"Ngày đầu\",\"photo\":\"private-file.jpg\"}]")
                .putString("unrelated-secret", "do-not-export")
                .commit();

        JSONObject backup = TripBackup.exportFull(prefs);
        JSONObject data = backup.getJSONObject("data");

        assertEquals("full-backup", backup.getString("kind"));
        assertTrue(data.has("trips"));
        assertTrue(data.has("plan:trip-a:0"));
        assertFalse(data.has("unrelated-secret"));
        assertFalse(data.getString("journal:trip-a").contains("private-file.jpg"));
        assertTrue(data.getString("journal:trip-a").contains("Ngày đầu"));
    }

    @Test
    public void importingOneTripRemapsItsKeysAndPreservesExistingTrips() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"existing\",\"title\":\"Đà Nẵng\"}]")
                .putString("plan:old-id:0", "[\"09:00 Điểm cũ\"]")
                .commit();
        JSONObject trip = new JSONObject().put("id", "old-id").put("title", "Hội An")
                .put("destination", "Hội An").put("days", 2).put("people", 2);
        JSONObject data = new JSONObject().put("plan:old-id:0", "[\"08:00 Chùa Cầu\"]")
                .put("members:old-id", "[\"An\",\"Bình\"]");
        JSONObject payload = new JSONObject().put("trip", trip).put("data", data);

        TripBackup.ImportResult result = TripBackup.applyImport(prefs,
                new TripBackup.ImportPreview("single-trip", 1, "Hội An", payload));
        JSONArray trips = new JSONArray(prefs.getString("trips", "[]"));
        String newId = trips.getJSONObject(1).getString("id");

        assertEquals(1, result.importedTrips());
        assertNotEquals("old-id", newId);
        assertEquals(2, trips.length());
        assertEquals("[\"08:00 Chùa Cầu\"]", prefs.getString("plan:" + newId + ":0", ""));
        assertEquals("[\"09:00 Điểm cũ\"]", prefs.getString("plan:old-id:0", ""));
        assertEquals("[\"An\",\"Bình\"]", prefs.getString("members:" + newId, ""));
        assertFalse(prefs.contains("members:old-id"));
    }

    private static final class MemoryPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<>();

        @Override public Map<String, ?> getAll() { return new HashMap<>(values); }
        @Override public String getString(String key, String defValue) { Object v = values.get(key); return v instanceof String s ? s : defValue; }
        @Override public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = values.get(key);
            if (!(v instanceof Set<?> set)) return defValues;
            Set<String> copy = new HashSet<>();
            for (Object item : set) if (item instanceof String s) copy.add(s);
            return copy;
        }
        @Override public int getInt(String key, int defValue) { Object v = values.get(key); return v instanceof Integer i ? i : defValue; }
        @Override public long getLong(String key, long defValue) { Object v = values.get(key); return v instanceof Long l ? l : defValue; }
        @Override public float getFloat(String key, float defValue) { Object v = values.get(key); return v instanceof Float f ? f : defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { Object v = values.get(key); return v instanceof Boolean b ? b : defValue; }
        @Override public boolean contains(String key) { return values.containsKey(key); }
        @Override public Editor edit() { return new MemoryEditor(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        private final class MemoryEditor implements Editor {
            private final Map<String, Object> pending = new HashMap<>();
            private final Set<String> removed = new HashSet<>();
            private boolean clear;
            @Override public Editor putString(String key, String value) { pending.put(key, value); removed.remove(key); return this; }
            @Override public Editor putStringSet(String key, Set<String> value) { pending.put(key, value == null ? null : new HashSet<>(value)); removed.remove(key); return this; }
            @Override public Editor putInt(String key, int value) { pending.put(key, value); removed.remove(key); return this; }
            @Override public Editor putLong(String key, long value) { pending.put(key, value); removed.remove(key); return this; }
            @Override public Editor putFloat(String key, float value) { pending.put(key, value); removed.remove(key); return this; }
            @Override public Editor putBoolean(String key, boolean value) { pending.put(key, value); removed.remove(key); return this; }
            @Override public Editor remove(String key) { pending.remove(key); removed.add(key); return this; }
            @Override public Editor clear() { clear = true; return this; }
            @Override public boolean commit() {
                if (clear) values.clear();
                for (String key : removed) values.remove(key);
                pending.forEach((key, value) -> { if (value == null) values.remove(key); else values.put(key, value); });
                return true;
            }
            @Override public void apply() { commit(); }
        }
    }
}
