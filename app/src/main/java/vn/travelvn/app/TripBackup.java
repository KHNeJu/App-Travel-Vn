package vn.travelvn.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class TripBackup {
    private static final String APP = "Travel VN";
    private static final int VERSION = 1;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    record ImportPreview(String kind, int tripCount, String tripTitle, JSONObject payload) {}
    record ImportResult(int importedTrips, boolean fullRestore, String message) {}

    static JSONObject exportFull(SharedPreferences storage) throws JSONException {
        JSONObject root = new JSONObject()
                .put("app", APP)
                .put("version", VERSION)
                .put("kind", "full-backup")
                .put("exportedAt", System.currentTimeMillis());
        JSONObject data = new JSONObject();
        for (Map.Entry<String, ?> entry : storage.getAll().entrySet()) {
            String key = entry.getKey();
            if (!isBackupKey(key)) continue;
            Object value = entry.getValue();
            if (value instanceof String || value instanceof Boolean || value instanceof Integer || value instanceof Long) {
                Object exported = key.startsWith("journal:") && value instanceof String raw
                        ? stripJournalPhotos(raw) : value;
                data.put(key, exported);
            } else if (value instanceof Set<?> set) {
                JSONArray array = new JSONArray();
                for (Object item : set) if (item instanceof String s) array.put(s);
                data.put(key, array);
            }
        }
        root.put("data", data);
        return root;
    }

    static JSONObject exportSingleTrip(SharedPreferences storage, String tripId) throws JSONException {
        JSONArray trips = parseArray(storage.getString("trips", "[]"));
        JSONObject found = null;
        for (int i = 0; i < trips.length(); i++) {
            JSONObject item = trips.optJSONObject(i);
            if (item != null && tripId.equals(item.optString("id"))) {
                found = item;
                break;
            }
        }
        if (found == null) throw new JSONException("Trip not found");
        JSONObject tripData = new JSONObject();
        String planPrefix = "plan:" + tripId + ":";
        String donePrefix = "done:" + tripId + ":";
        String lodgingPrefix = "lodging:" + tripId + ":";
        for (Map.Entry<String, ?> entry : storage.getAll().entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(planPrefix) || key.startsWith(donePrefix) || key.startsWith(lodgingPrefix)
                    || key.equals("expenses:" + tripId)
                    || key.equals("packing:" + tripId)
                    || key.equals("packing_items:" + tripId)
                    || key.equals("members:" + tripId)
                    || key.equals("coords:" + tripId)) {
                tripData.put(key, entry.getValue());
            } else if (key.equals("journal:" + tripId) && entry.getValue() instanceof String raw) {
                tripData.put(key, stripJournalPhotos(raw));
            }
        }
        return new JSONObject()
                .put("app", APP)
                .put("version", VERSION)
                .put("kind", "single-trip")
                .put("exportedAt", System.currentTimeMillis())
                .put("trip", found)
                .put("data", tripData);
    }

    static void writeToUri(Context context, Uri uri, JSONObject payload) throws IOException, JSONException {
        byte[] bytes = payload.toString(2).getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Cannot open output stream");
            out.write(bytes);
            out.flush();
        }
    }

    static ImportPreview readPreview(Context context, Uri uri) throws IOException, JSONException {
        byte[] bytes;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open input stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int count;
            while ((count = in.read(buf)) >= 0) {
                if (out.size() + count > MAX_BYTES) throw new IOException("Tệp quá lớn (tối đa 2 MB).");
                out.write(buf, 0, count);
            }
            bytes = out.toByteArray();
        }
        JSONObject json = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        if (!APP.equals(json.optString("app")) || json.optInt("version") != VERSION) {
            throw new JSONException("Tệp không phải định dạng sao lưu của Travel VN.");
        }
        String kind = json.optString("kind");
        if ("single-trip".equals(kind)) {
            JSONObject trip = json.optJSONObject("trip");
            if (trip == null || trip.optString("title").trim().isEmpty()) {
                throw new JSONException("Tệp chuyến đi không hợp lệ.");
            }
            return new ImportPreview(kind, 1, trip.optString("title"), json);
        }
        if ("full-backup".equals(kind)) {
            JSONObject data = json.optJSONObject("data");
            if (data == null) throw new JSONException("Tệp sao lưu không có dữ liệu.");
            JSONArray trips = parseArray(data.optString("trips", "[]"));
            return new ImportPreview(kind, trips.length(), "", json);
        }
        throw new JSONException("Không nhận diện được loại tệp sao lưu.");
    }

    static ImportResult applyImport(SharedPreferences storage, ImportPreview preview) throws JSONException {
        if ("single-trip".equals(preview.kind())) {
            return importSingleTrip(storage, preview.payload());
        }
        return restoreFullBackup(storage, preview.payload());
    }

    private static ImportResult importSingleTrip(SharedPreferences storage, JSONObject payload) throws JSONException {
        JSONObject incoming = new JSONObject(payload.getJSONObject("trip").toString());
        String oldId = incoming.optString("id");
        if (oldId.isEmpty()) throw new JSONException("Thiếu mã chuyến đi.");
        String newId = UUID.randomUUID().toString();
        incoming.put("id", newId);

        JSONArray trips = parseArray(storage.getString("trips", "[]"));
        trips.put(incoming);

        SharedPreferences.Editor editor = storage.edit();
        editor.putString("trips", trips.toString());
        JSONObject data = payload.optJSONObject("data");
        if (data != null) {
            Iterator<String> keys = data.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                String remapped = remapTripKey(key, oldId, newId);
                if (remapped == null) continue;
                putTypedValue(editor, remapped, data.get(key));
            }
        }
        if (!editor.commit()) throw new JSONException("Không ghi được dữ liệu.");
        return new ImportResult(1, false, "Đã nhập chuyến \"" + incoming.optString("title") + "\".");
    }

    private static ImportResult restoreFullBackup(SharedPreferences storage, JSONObject payload) throws JSONException {
        JSONObject data = payload.getJSONObject("data");
        SharedPreferences.Editor editor = storage.edit();
        for (String existingKey : new HashSet<>(storage.getAll().keySet())) {
            if (isBackupKey(existingKey)) editor.remove(existingKey);
        }
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!isBackupKey(key)) continue;
            putTypedValue(editor, key, data.get(key));
        }
        if (!editor.commit()) throw new JSONException("Không ghi được dữ liệu khôi phục.");
        JSONArray trips = parseArray(storage.getString("trips", "[]"));
        return new ImportResult(trips.length(), true,
                "Đã khôi phục sao lưu (" + trips.length() + " chuyến đi).");
    }

    private static String remapTripKey(String key, String oldId, String newId) {
        String planPrefix = "plan:" + oldId + ":";
        if (key.startsWith(planPrefix)) return "plan:" + newId + ":" + key.substring(planPrefix.length());
        String donePrefix = "done:" + oldId + ":";
        if (key.startsWith(donePrefix)) return "done:" + newId + ":" + key.substring(donePrefix.length());
        String lodgingPrefix = "lodging:" + oldId + ":";
        if (key.startsWith(lodgingPrefix)) return "lodging:" + newId + ":" + key.substring(lodgingPrefix.length());
        if (key.equals("expenses:" + oldId)) return "expenses:" + newId;
        if (key.equals("packing:" + oldId)) return "packing:" + newId;
        if (key.equals("packing_items:" + oldId)) return "packing_items:" + newId;
        if (key.equals("members:" + oldId)) return "members:" + newId;
        if (key.equals("journal:" + oldId)) return "journal:" + newId;
        if (key.equals("coords:" + oldId)) return "coords:" + newId;
        return null;
    }

    private static void putTypedValue(SharedPreferences.Editor editor, String key, Object value) {
        if ("visited".equals(key) && value instanceof JSONArray arr) {
            Set<String> set = new HashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i).trim();
                if (!s.isEmpty()) set.add(s);
            }
            editor.putStringSet(key, set);
        } else if (value instanceof String s) {
            editor.putString(key, s);
        } else if (value instanceof Boolean b) {
            editor.putBoolean(key, b);
        } else if (value instanceof Integer n) {
            editor.putInt(key, n);
        } else if (value instanceof Long l) {
            editor.putLong(key, l);
        }
    }

    private static String stripJournalPhotos(String raw) {
        try {
            JSONArray notes = new JSONArray(raw);
            JSONArray clean = new JSONArray();
            for (int i = 0; i < notes.length(); i++) {
                JSONObject obj = notes.optJSONObject(i);
                if (obj != null) {
                    JSONObject copy = new JSONObject(obj.toString());
                    copy.remove("photo");
                    clean.put(copy);
                } else {
                    clean.put(notes.optString(i));
                }
            }
            return clean.toString();
        } catch (JSONException error) {
            return raw;
        }
    }

    private static boolean isBackupKey(String key) {
        return "trips".equals(key)
                || "expenses".equals(key)
                || "sampleExpensesSeeded".equals(key)
                || "visited".equals(key)
                || "travelStyle".equals(key)
                || "hideHomeChecklist".equals(key)
                || "openedSharePlan".equals(key)
                || key.startsWith("plan:")
                || key.startsWith("done:")
                || key.startsWith("expenses:")
                || key.startsWith("packing:")
                || key.startsWith("packing_items:")
                || key.startsWith("members:")
                || key.startsWith("journal:")
                || key.startsWith("lodging:")
                || key.startsWith("bookmark:")
                || key.startsWith("reviews:")
                || key.startsWith("place_reviews:")
                || key.startsWith("chat:")
                || key.startsWith("coords:");
    }

    private static JSONArray parseArray(String raw) {
        try { return new JSONArray(raw); }
        catch (JSONException error) { return new JSONArray(); }
    }

    private TripBackup() {}
}
