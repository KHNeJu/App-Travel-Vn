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

    @Test
    public void rejectsMalformedBackupBeforeTouchingExistingData() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"keep-me\",\"title\":\"Đà Lạt\"}]")
                .putString("plan:keep-me:0", "[\"08:00 Hồ Xuân Hương\"]")
                .commit();

        JSONObject badFull = new JSONObject()
                .put("app", "Travel VN")
                .put("version", 1)
                .put("kind", "full-backup")
                .put("data", new JSONObject().put("trips", "not-a-json-array"));

        boolean rejected = false;
        try {
            TripBackup.parseAndValidatePreview(badFull);
        } catch (Exception expected) {
            rejected = true;
        }
        assertTrue("Malformed trips JSON must be rejected before import", rejected);
        assertEquals("[{\"id\":\"keep-me\",\"title\":\"Đà Lạt\"}]", prefs.getString("trips", ""));
        assertEquals("[\"08:00 Hồ Xuân Hương\"]", prefs.getString("plan:keep-me:0", ""));
    }

    @Test
    public void acceptsLegacyV1JsonWithoutPhotoOrDocumentBlocks() throws Exception {
        JSONObject legacyV1 = new JSONObject()
                .put("app", "Travel VN")
                .put("version", 1)
                .put("kind", "full-backup")
                .put("data", new JSONObject()
                        .put("trips", "[{\"id\":\"legacy-1\",\"title\":\"Sa Pa\",\"destination\":\"Sa Pa\",\"days\":2,\"people\":2}]")
                        .put("docs:legacy-1", "[\"Vé tàu::content://doc/1\"]"));

        TripBackup.ImportPreview preview = TripBackup.parseAndValidatePreview(legacyV1);
        assertEquals("full-backup", preview.kind());
        assertEquals(1, preview.tripCount());

        MemoryPreferences prefs = new MemoryPreferences();
        TripBackup.ImportResult imported = TripBackup.applyImport(prefs, preview);
        assertEquals(1, imported.importedTrips());
        assertTrue(prefs.getString("docs:legacy-1", "").contains("Vé tàu"));
    }

    @Test
    public void rejectsFullBackupMissingTripsWithoutTouchingExistingData() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"t-keep\",\"title\":\"Phú Quốc\",\"destination\":\"Phú Quốc\",\"days\":3,\"people\":2}]")
                .putString("plan:t-keep:0", "[\"09:00 Bãi Sao\"]")
                .commit();

        JSONObject missingTrips = new JSONObject()
                .put("app", "Travel VN")
                .put("version", 1)
                .put("kind", "full-backup")
                .put("data", new JSONObject().put("plan:other:0", "[\"10:00 Điểm khác\"]"));

        boolean rejected = false;
        try {
            TripBackup.parseAndValidatePreview(missingTrips);
        } catch (Exception expected) {
            rejected = true;
        }
        assertTrue("Full backup missing trips must be rejected", rejected);

        boolean applyRejected = false;
        try {
            TripBackup.applyImport(prefs, new TripBackup.ImportPreview("full-backup", 0, "", missingTrips));
        } catch (Exception expected) {
            applyRejected = true;
        }
        assertTrue("applyImport must also reject full backup missing trips", applyRejected);
        assertEquals("[{\"id\":\"t-keep\",\"title\":\"Phú Quốc\",\"destination\":\"Phú Quốc\",\"days\":3,\"people\":2}]",
                prefs.getString("trips", ""));
        assertEquals("[\"09:00 Bãi Sao\"]", prefs.getString("plan:t-keep:0", ""));
    }

    @Test
    public void preservesExistingDataWhenCommitFailsDuringRestore() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"orig\",\"title\":\"Đà Lạt\",\"destination\":\"Đà Lạt\",\"days\":2,\"people\":2}]")
                .commit();
        prefs.failCommit = true;

        JSONObject validIncoming = new JSONObject()
                .put("app", "Travel VN")
                .put("version", 1)
                .put("kind", "full-backup")
                .put("data", new JSONObject()
                        .put("trips", "[{\"id\":\"new-1\",\"title\":\"Huế\",\"destination\":\"Huế\",\"days\":2,\"people\":2}]"));

        TripBackup.ImportPreview preview = TripBackup.parseAndValidatePreview(validIncoming);
        boolean failed = false;
        try {
            TripBackup.applyImport(prefs, preview);
        } catch (Exception expected) {
            failed = true;
        }
        assertTrue("Failed commit must throw", failed);
        assertEquals("[{\"id\":\"orig\",\"title\":\"Đà Lạt\",\"destination\":\"Đà Lạt\",\"days\":2,\"people\":2}]",
                prefs.getString("trips", ""));
    }

    @Test
    public void enforcesBase64JsonBudgetAndReportsExactSkippedMediaNames() throws Exception {
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.edit()
                .putString("trips", "[{\"id\":\"t1\",\"title\":\"Đà Nẵng\",\"destination\":\"Đà Nẵng\",\"days\":2,\"people\":2}]")
                .putString("journal:t1", "["
                        + "{\"text\":\"Hoàng hôn Mỹ Khê\",\"photo\":\"journal-ok1.jpg\"},"
                        + "{\"text\":\"Cầu Rồng phun lửa\",\"photo\":\"journal-big2.jpg\"}"
                        + "]")
                .putString("docs:t1", "["
                        + "{\"title\":\"Ve_may_bay.pdf\",\"uri\":\"file:///tmp/small.pdf\"},"
                        + "{\"title\":\"Hop_dong_tour_lon.pdf\",\"uri\":\"file:///tmp/big.pdf\"}"
                        + "]")
                .commit();

        byte[] jpegSmall = new byte[400];
        jpegSmall[0] = (byte) 0xFF;
        jpegSmall[1] = (byte) 0xD8;
        byte[] jpegLarge = new byte[5_000];
        jpegLarge[0] = (byte) 0xFF;
        jpegLarge[1] = (byte) 0xD8;

        TripBackup.MediaReader reader = new TripBackup.MediaReader() {
            @Override
            public byte[] readPhoto(String filename, int maxBytes) {
                return "journal-ok1.jpg".equals(filename) ? jpegSmall : jpegLarge;
            }

            @Override
            public byte[] readDocument(String uriStr, int maxBytes) {
                return uriStr.contains("small") ? new byte[300] : new byte[5_000];
            }
        };

        // Total budget 4 KB -> small photo + small doc fit; large photo & large doc must be omitted by name
        int budgetBytes = 4_000;
        JSONObject exported = TripBackup.exportFullWithBudget(prefs, reader, budgetBytes);

        assertTrue("Encoded JSON size must stay under MAX_BYTES", exported.getInt("encodedJsonBytes") <= TripBackup.MAX_BYTES);
        assertEquals(1, exported.getInt("journalPhotosOmitted"));
        assertEquals(1, exported.getInt("documentsOmitted"));
        String summary = TripBackup.formatExportSummary(exported, true);
        assertTrue("Summary must name skipped photo", summary.contains("Cầu Rồng phun lửa"));
        assertTrue("Summary must name skipped document", summary.contains("Hop_dong_tour_lon.pdf"));
    }

    @Test
    public void fullExportAndImportRoundTripPreservesTripsExpensesAndMemberUuids() throws Exception {
        MemoryPreferences source = new MemoryPreferences();
        source.edit()
                .putString("trips", "[{\"id\":\"t-hue\",\"title\":\"Huế 3N2Đ\",\"destination\":\"Huế\",\"days\":3,\"people\":3}]")
                .putString("member_ids:t-hue", "[{\"id\":\"u-1\",\"name\":\"An\"},{\"id\":\"u-2\",\"name\":\"Bình\"},{\"id\":\"u-3\",\"name\":\"Chi\"}]")
                .putString("expenses:t-hue", "[{\"name\":\"Bún bò\",\"payer\":0,\"payerId\":\"u-1\",\"amount\":300000,\"participants\":7,\"participantIds\":[\"u-1\",\"u-2\",\"u-3\"],\"category\":\"Ăn uống\"}]")
                .putString("plan:t-hue:0", "[\"08:30 Đại Nội\"]")
                .commit();

        JSONObject exported = TripBackup.exportFull(source);
        TripBackup.ImportPreview preview = TripBackup.parseAndValidatePreview(exported);

        MemoryPreferences cleanInstall = new MemoryPreferences();
        TripBackup.ImportResult result = TripBackup.applyImport(cleanInstall, preview);

        assertEquals(1, result.importedTrips());
        assertEquals(source.getString("trips", ""), cleanInstall.getString("trips", ""));
        assertEquals(source.getString("member_ids:t-hue", ""), cleanInstall.getString("member_ids:t-hue", ""));
        assertEquals(source.getString("expenses:t-hue", ""), cleanInstall.getString("expenses:t-hue", ""));
        assertEquals(source.getString("plan:t-hue:0", ""), cleanInstall.getString("plan:t-hue:0", ""));
    }

    @Test
    public void computesPowerOfTwoSampleSizeForLargeCameraPhotos() {
        assertEquals(1, TripBackup.computeSampleSize(1200, 900, 1600));
        assertEquals(2, TripBackup.computeSampleSize(3200, 2400, 1600));
        assertEquals(4, TripBackup.computeSampleSize(4032, 3024, 1600));
        assertEquals(1, TripBackup.computeSampleSize(0, 0, 1600));
    }

    private static final class MemoryPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<>();
        boolean failCommit;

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
                if (failCommit) return false;
                if (clear) values.clear();
                for (String key : removed) values.remove(key);
                pending.forEach((key, value) -> { if (value == null) values.remove(key); else values.put(key, value); });
                return true;
            }
            @Override public void apply() { commit(); }
        }
    }
}
