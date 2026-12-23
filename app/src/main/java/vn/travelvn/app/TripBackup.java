package vn.travelvn.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.util.AtomicFile;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class TripBackup {
    private static final String APP = "Travel VN";
    private static final int VERSION = 1;
    static final int MAX_BYTES = 32 * 1024 * 1024;
    /** Tổng dung lượng JSON xuất (sau mã hóa Base64 + thụt lề) luôn nằm trong giới hạn nhập MAX_BYTES. */
    static final int MAX_EXPORT_JSON_BYTES = 28 * 1024 * 1024;
    static final int MAX_PHOTO_BYTES = 1_500_000;
    static final int MAX_TOTAL_PHOTO_BYTES = 14_000_000;
    static final int MAX_DOC_BYTES = 2_000_000;
    static final int MAX_TOTAL_DOC_BYTES = 6_000_000;

    record ImportPreview(String kind, int tripCount, String tripTitle, JSONObject payload) {}
    record ImportResult(int importedTrips, boolean fullRestore, String message) {}

    /** Nguồn đọc byte trừu tượng để unit test có thể kiểm thử đóng gói ảnh/tài liệu & giới hạn dung lượng. */
    interface MediaReader {
        byte[] readPhoto(String filename, int maxBytes) throws IOException;
        byte[] readDocument(String uriStr, int maxBytes) throws IOException;
    }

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
        if (!data.has("trips")) data.put("trips", "[]");
        root.put("data", data);
        return root;
    }

    static JSONObject exportFull(Context context, SharedPreferences storage) throws JSONException {
        return exportFullWithBudget(storage, androidMediaReader(context), MAX_EXPORT_JSON_BYTES);
    }

    static JSONObject exportFullWithBudget(SharedPreferences storage, MediaReader reader,
                                           int maxExportJsonBytes) throws JSONException {
        JSONObject root = exportFull(storage);
        JSONObject data = root.getJSONObject("data");
        int baseBytes = utf8Length(root.toString(2));
        int[] projectedJsonBytes = {baseBytes};
        int[] totalPhotoBytes = {0};
        int[] totalDocBytes = {0};
        JSONArray omittedPhotoNames = new JSONArray();
        JSONArray omittedDocNames = new JSONArray();

        for (Map.Entry<String, ?> entry : storage.getAll().entrySet()) {
            if (entry.getKey().startsWith("journal:") && entry.getValue() instanceof String raw) {
                data.put(entry.getKey(), includeJournalPhotos(reader, raw, totalPhotoBytes,
                        projectedJsonBytes, maxExportJsonBytes, omittedPhotoNames));
            } else if (entry.getKey().startsWith("docs:") && entry.getValue() instanceof String raw) {
                data.put(entry.getKey(), includeDocuments(reader, raw, totalDocBytes,
                        projectedJsonBytes, maxExportJsonBytes, omittedDocNames));
            }
        }

        root.put("journalPhotoBytes", totalPhotoBytes[0]);
        root.put("journalPhotosOmitted", omittedPhotoNames.length());
        root.put("journalPhotosOmittedNames", omittedPhotoNames);
        root.put("documentBytes", totalDocBytes[0]);
        root.put("documentsOmitted", omittedDocNames.length());
        root.put("documentsOmittedNames", omittedDocNames);
        root.put("encodedJsonBytes", utf8Length(root.toString(2)));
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
                    || key.equals("member_ids:" + tripId)
                    || key.equals("docs:" + tripId)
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

    static JSONObject exportSingleTrip(Context context, SharedPreferences storage, String tripId) throws JSONException {
        return exportSingleTripWithBudget(storage, tripId, androidMediaReader(context), MAX_EXPORT_JSON_BYTES);
    }

    static JSONObject exportSingleTripWithBudget(SharedPreferences storage, String tripId, MediaReader reader,
                                                 int maxExportJsonBytes) throws JSONException {
        JSONObject root = exportSingleTrip(storage, tripId);
        int[] projectedJsonBytes = {utf8Length(root.toString(2))};
        int[] totalPhotoBytes = {0};
        int[] totalDocBytes = {0};
        JSONArray omittedPhotoNames = new JSONArray();
        JSONArray omittedDocNames = new JSONArray();

        String key = "journal:" + tripId;
        if (storage.contains(key)) {
            root.getJSONObject("data").put(key,
                    includeJournalPhotos(reader, storage.getString(key, "[]"), totalPhotoBytes,
                            projectedJsonBytes, maxExportJsonBytes, omittedPhotoNames));
        }
        String docKey = "docs:" + tripId;
        if (storage.contains(docKey)) {
            root.getJSONObject("data").put(docKey,
                    includeDocuments(reader, storage.getString(docKey, "[]"), totalDocBytes,
                            projectedJsonBytes, maxExportJsonBytes, omittedDocNames));
        }
        root.put("journalPhotoBytes", totalPhotoBytes[0]);
        root.put("journalPhotosOmitted", omittedPhotoNames.length());
        root.put("journalPhotosOmittedNames", omittedPhotoNames);
        root.put("documentBytes", totalDocBytes[0]);
        root.put("documentsOmitted", omittedDocNames.length());
        root.put("documentsOmittedNames", omittedDocNames);
        root.put("encodedJsonBytes", utf8Length(root.toString(2)));
        return root;
    }

    static void writeToUri(Context context, Uri uri, JSONObject payload) throws IOException, JSONException {
        byte[] bytes = payload.toString(2).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) {
            throw new IOException("Tệp sao lưu sau mã hóa vượt giới hạn tối đa " + (MAX_BYTES / (1024 * 1024)) + " MB.");
        }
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
                if (out.size() + count > MAX_BYTES) {
                    throw new IOException("Tệp quá lớn (tối đa " + (MAX_BYTES / (1024 * 1024)) + " MB).");
                }
                out.write(buf, 0, count);
            }
            bytes = out.toByteArray();
        }
        JSONObject json = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        return parseAndValidatePreview(json);
    }

    /** Kiểm tra toàn vẹn cấu trúc backup trước khi xem trước hoặc ghi đè dữ liệu hiện có. */
    static ImportPreview parseAndValidatePreview(JSONObject json) throws JSONException {
        if (json == null || !APP.equals(json.optString("app")) || json.optInt("version") != VERSION) {
            throw new JSONException("Tệp không phải định dạng sao lưu của Travel VN.");
        }
        String kind = json.optString("kind");
        if ("single-trip".equals(kind)) {
            JSONObject trip = json.optJSONObject("trip");
            validateTripObject(trip, "Tệp chuyến đi không hợp lệ hoặc thiếu thông tin cơ bản.");
            JSONObject data = json.optJSONObject("data");
            if (data != null) validateDataEntries(data);
            return new ImportPreview(kind, 1, trip.optString("title"), json);
        }
        if ("full-backup".equals(kind)) {
            JSONObject data = json.optJSONObject("data");
            if (data == null) throw new JSONException("Tệp sao lưu không có dữ liệu.");
            JSONArray trips = validateFullBackupData(data);
            return new ImportPreview(kind, trips.length(), "", json);
        }
        throw new JSONException("Không nhận diện được loại tệp sao lưu.");
    }

    private static JSONArray validateFullBackupData(JSONObject data) throws JSONException {
        if (!data.has("trips") || !(data.get("trips") instanceof String tripsRaw)) {
            throw new JSONException("Tệp sao lưu thiếu danh sách chuyến đi (trips) hợp lệ.");
        }
        validateDataEntries(data);
        JSONArray trips = new JSONArray(tripsRaw);
        for (int i = 0; i < trips.length(); i++) {
            JSONObject item = trips.optJSONObject(i);
            validateTripObject(item, "Danh sách chuyến đi trong tệp sao lưu bị hỏng.");
        }
        return trips;
    }

    private static void validateTripObject(JSONObject trip, String errorMsg) throws JSONException {
        if (trip == null || trip.optString("id").trim().isEmpty() || trip.optString("title").trim().isEmpty()) {
            throw new JSONException(errorMsg);
        }
        if (trip.has("days") && trip.optInt("days", 1) < 1) {
            throw new JSONException("Số ngày của chuyến đi không hợp lệ.");
        }
        if (trip.has("people") && (trip.optInt("people", 1) < 1 || trip.optInt("people", 1) > 31)) {
            throw new JSONException("Số thành viên của chuyến đi không hợp lệ.");
        }
    }

    private static void validateDataEntries(JSONObject data) throws JSONException {
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = data.get(key);
            if ("visited".equals(key)) {
                if (!(value instanceof JSONArray)) {
                    throw new JSONException("Dữ liệu \"visited\" phải là danh sách.");
                }
                continue;
            }
            boolean mustBeJsonArrayString = "trips".equals(key)
                    || "expenses".equals(key)
                    || key.startsWith("expenses:")
                    || key.startsWith("plan:")
                    || key.startsWith("done:")
                    || key.startsWith("packing_items:")
                    || key.startsWith("members:")
                    || key.startsWith("member_ids:")
                    || key.startsWith("journal:")
                    || key.startsWith("docs:")
                    || key.startsWith("reviews:")
                    || key.startsWith("place_reviews:");
            if (mustBeJsonArrayString) {
                if (!(value instanceof String raw)) {
                    throw new JSONException("Dữ liệu \"" + key + "\" sai kiểu định dạng.");
                }
                JSONArray arr = new JSONArray(raw);
                if ("expenses".equals(key) || key.startsWith("expenses:")) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject exp = arr.optJSONObject(i);
                        if (exp == null || exp.optLong("amount", -1) < 0) {
                            throw new JSONException("Khoản chi trong \"" + key + "\" bị hỏng.");
                        }
                    }
                }
            }
        }
    }

    static ImportResult applyImport(SharedPreferences storage, ImportPreview preview) throws JSONException {
        return applyImport(null, storage, preview);
    }

    static ImportResult applyImport(Context context, SharedPreferences storage, ImportPreview preview) throws JSONException {
        if (preview == null || preview.payload() == null) {
            throw new JSONException("Không có dữ liệu sao lưu để khôi phục.");
        }
        JSONObject payload = preview.payload();
        // Kiểm tra toàn bộ bản sao lưu trước khi đụng vào bất kỳ dữ liệu hiện có nào.
        if ("single-trip".equals(preview.kind())) {
            JSONObject trip = payload.optJSONObject("trip");
            validateTripObject(trip, "Tệp chuyến đi không hợp lệ hoặc thiếu thông tin cơ bản.");
            JSONObject data = payload.optJSONObject("data");
            if (data != null) validateDataEntries(data);
            return importSingleTrip(context, storage, payload);
        }
        if (!"full-backup".equals(preview.kind())) {
            throw new JSONException("Không nhận diện được loại tệp sao lưu.");
        }
        JSONObject data = payload.optJSONObject("data");
        if (data == null) throw new JSONException("Tệp sao lưu không có dữ liệu.");
        validateFullBackupData(data);
        return restoreFullBackup(context, storage, payload);
    }

    private static ImportResult importSingleTrip(Context context, SharedPreferences storage, JSONObject payload) throws JSONException {
        JSONObject incoming = new JSONObject(payload.getJSONObject("trip").toString());
        String oldId = incoming.optString("id");
        if (oldId.isEmpty()) throw new JSONException("Thiếu mã chuyến đi.");
        String newId = UUID.randomUUID().toString();
        incoming.put("id", newId);

        JSONArray trips = parseArray(storage.getString("trips", "[]"));
        trips.put(incoming);

        int[] restoredPhotos = {0};
        int[] restoredDocs = {0};
        List<File> writtenFiles = new ArrayList<>();
        Map<String, Object> staged = new LinkedHashMap<>();
        staged.put("trips", trips.toString());

        try {
            JSONObject data = payload.optJSONObject("data");
            if (data != null) {
                Iterator<String> keys = data.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    String remapped = remapTripKey(key, oldId, newId);
                    if (remapped == null) continue;
                    Object value = data.get(key);
                    if (context != null && remapped.equals("journal:" + newId) && value instanceof String raw) {
                        value = restoreJournalPhotos(context, raw, restoredPhotos, writtenFiles);
                    } else if (context != null && remapped.equals("docs:" + newId) && value instanceof String raw) {
                        value = restoreDocuments(context, raw, restoredDocs, writtenFiles);
                    }
                    staged.put(remapped, value);
                }
            }
            SharedPreferences.Editor editor = storage.edit();
            for (Map.Entry<String, Object> entry : staged.entrySet()) {
                putTypedValue(editor, entry.getKey(), entry.getValue());
            }
            if (!editor.commit()) throw new JSONException("Không ghi được dữ liệu.");
        } catch (JSONException | RuntimeException error) {
            cleanupFiles(writtenFiles);
            throw error;
        }

        String message = "Đã nhập chuyến \"" + incoming.optString("title") + "\".";
        if (restoredPhotos[0] > 0) message += " Đã khôi phục " + restoredPhotos[0] + " ảnh nhật ký.";
        if (restoredDocs[0] > 0) message += " Đã khôi phục " + restoredDocs[0] + " tài liệu.";
        return new ImportResult(1, false, message);
    }

    private static ImportResult restoreFullBackup(Context context, SharedPreferences storage, JSONObject payload) throws JSONException {
        JSONObject data = payload.getJSONObject("data");
        int[] restoredPhotos = {0};
        int[] restoredDocs = {0};
        List<File> writtenFiles = new ArrayList<>();
        Map<String, Object> staged = new LinkedHashMap<>();

        // Bước 1: Chuẩn bị và giải mã toàn bộ dữ liệu + ảnh/tài liệu trước khi xóa bất kỳ khóa cũ nào.
        try {
            Iterator<String> keys = data.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!isBackupKey(key)) continue;
                Object value = data.get(key);
                if (context != null && key.startsWith("journal:") && value instanceof String raw) {
                    value = restoreJournalPhotos(context, raw, restoredPhotos, writtenFiles);
                } else if (context != null && key.startsWith("docs:") && value instanceof String raw) {
                    value = restoreDocuments(context, raw, restoredDocs, writtenFiles);
                }
                staged.put(key, value);
            }
            if (!staged.containsKey("trips")) {
                throw new JSONException("Tệp sao lưu thiếu danh sách chuyến đi.");
            }

            // Bước 2: Áp dụng nguyên tử vào SharedPreferences. Nếu commit thất bại, dữ liệu cũ vẫn nguyên vẹn.
            SharedPreferences.Editor editor = storage.edit();
            for (String existingKey : new HashSet<>(storage.getAll().keySet())) {
                if (isBackupKey(existingKey)) editor.remove(existingKey);
            }
            for (Map.Entry<String, Object> entry : staged.entrySet()) {
                putTypedValue(editor, entry.getKey(), entry.getValue());
            }
            if (!editor.commit()) {
                throw new JSONException("Không ghi được dữ liệu khôi phục; dữ liệu hiện tại vẫn được giữ nguyên.");
            }
        } catch (JSONException | RuntimeException error) {
            cleanupFiles(writtenFiles);
            throw error;
        }

        JSONArray trips = parseArray(storage.getString("trips", "[]"));
        String message = "Đã khôi phục sao lưu (" + trips.length() + " chuyến đi).";
        if (restoredPhotos[0] > 0) message += " Đã khôi phục " + restoredPhotos[0] + " ảnh nhật ký.";
        if (restoredDocs[0] > 0) message += " Đã khôi phục " + restoredDocs[0] + " tài liệu.";
        return new ImportResult(trips.length(), true, message);
    }

    private static void cleanupFiles(List<File> files) {
        for (File f : files) {
            try { if (f != null && f.exists()) f.delete(); } catch (Exception ignored) {}
        }
    }

    static String formatExportSummary(JSONObject payload, boolean fullExport) {
        StringBuilder sb = new StringBuilder(fullExport ? "Đã xuất bản sao lưu." : "Đã xuất tệp chuyến đi.");
        JSONArray omittedPhotos = payload.optJSONArray("journalPhotosOmittedNames");
        JSONArray omittedDocs = payload.optJSONArray("documentsOmittedNames");
        int photoCount = omittedPhotos != null ? omittedPhotos.length() : payload.optInt("journalPhotosOmitted", 0);
        int docCount = omittedDocs != null ? omittedDocs.length() : payload.optInt("documentsOmitted", 0);
        if (photoCount > 0 || docCount > 0) {
            sb.append("\n\nCác mục vượt giới hạn nên bị bỏ qua:");
            if (omittedPhotos != null) {
                for (int i = 0; i < Math.min(omittedPhotos.length(), 5); i++) {
                    sb.append("\n• Ảnh: ").append(omittedPhotos.optString(i));
                }
                if (omittedPhotos.length() > 5) sb.append("\n• ... và ").append(omittedPhotos.length() - 5).append(" ảnh khác");
            } else if (photoCount > 0) {
                sb.append("\n• ").append(photoCount).append(" ảnh nhật ký");
            }
            if (omittedDocs != null) {
                for (int i = 0; i < Math.min(omittedDocs.length(), 5); i++) {
                    sb.append("\n• Tài liệu: ").append(omittedDocs.optString(i));
                }
                if (omittedDocs.length() > 5) sb.append("\n• ... và ").append(omittedDocs.length() - 5).append(" tài liệu khác");
            } else if (docCount > 0) {
                sb.append("\n• ").append(docCount).append(" tài liệu");
            }
        }
        return sb.toString();
    }

    private static String includeJournalPhotos(MediaReader reader, String raw, int[] totalPhotoBytes,
                                               int[] projectedJsonBytes, int maxExportJsonBytes,
                                               JSONArray omittedNames) throws JSONException {
        JSONArray notes = new JSONArray(raw);
        for (int i = 0; i < notes.length(); i++) {
            JSONObject note = notes.optJSONObject(i);
            if (note == null) continue;
            String filename = note.optString("photo", "");
            if (filename.isEmpty() || !filename.matches("journal-[A-Za-z0-9-]+\\.jpg")) continue;
            String label = buildJournalLabel(note, filename);
            try {
                byte[] bytes = reader.readPhoto(filename, MAX_PHOTO_BYTES);
                if (bytes == null || bytes.length < 3 || bytes.length > MAX_PHOTO_BYTES) {
                    note.remove("photo");
                    note.put("photoOmitted", true);
                    omittedNames.put(label + " (quá " + (MAX_PHOTO_BYTES / 1000) + " KB)");
                    continue;
                }
                String encoded = encodeBase64(bytes);
                int jsonDelta = encoded.length() + 48;
                if (totalPhotoBytes[0] + bytes.length > MAX_TOTAL_PHOTO_BYTES
                        || projectedJsonBytes[0] + jsonDelta > maxExportJsonBytes) {
                    note.remove("photo");
                    note.put("photoOmitted", true);
                    omittedNames.put(label + " (vượt giới hạn dung lượng sao lưu)");
                    continue;
                }
                note.put("photoData", encoded);
                totalPhotoBytes[0] += bytes.length;
                projectedJsonBytes[0] += jsonDelta;
            } catch (IOException error) {
                note.remove("photo");
                note.put("photoOmitted", true);
                omittedNames.put(label + " (không đọc được / quá lớn)");
            }
        }
        return notes.toString();
    }

    private static String buildJournalLabel(JSONObject note, String filename) {
        String text = note.optString("text", "").trim();
        if (!text.isEmpty()) {
            return text.length() > 28 ? text.substring(0, 28) + "…" : text;
        }
        return filename;
    }

    private static String restoreJournalPhotos(Context context, String raw, int[] restoredPhotos,
                                               List<File> writtenFiles) throws JSONException {
        JSONArray notes = new JSONArray(raw);
        for (int i = 0; i < notes.length(); i++) {
            JSONObject note = notes.optJSONObject(i);
            if (note == null) continue;
            String encoded = note.optString("photoData", "");
            note.remove("photoData");
            note.remove("photoOmitted");
            note.remove("photo");
            if (encoded.isEmpty() || encoded.length() > ((MAX_PHOTO_BYTES + 2) / 3) * 4 + 8) continue;
            try {
                byte[] bytes = decodeBase64(encoded);
                if (bytes.length < 3 || bytes.length > MAX_PHOTO_BYTES
                        || bytes[0] != (byte) 0xFF || bytes[1] != (byte) 0xD8) continue;
                String filename = "journal-" + UUID.randomUUID() + ".jpg";
                File out = new File(context.getFilesDir(), filename);
                writePhotoAtomically(out, bytes);
                writtenFiles.add(out);
                note.put("photo", filename);
                restoredPhotos[0]++;
            } catch (IllegalArgumentException | IOException ignored) {
                // Keep the journal text while skipping an invalid or unwritable image.
            }
        }
        return notes.toString();
    }

    private static String includeDocuments(MediaReader reader, String raw, int[] totalDocBytes,
                                           int[] projectedJsonBytes, int maxExportJsonBytes,
                                           JSONArray omittedNames) throws JSONException {
        JSONArray docs = new JSONArray(raw);
        for (int i = 0; i < docs.length(); i++) {
            JSONObject doc = docs.optJSONObject(i);
            if (doc == null) continue;
            String uriStr = doc.optString("uri", "");
            if (uriStr.isEmpty()) continue;
            String label = doc.optString("title", "Tài liệu #" + (i + 1));
            try {
                byte[] bytes = reader.readDocument(uriStr, MAX_DOC_BYTES);
                if (bytes == null || bytes.length == 0 || bytes.length > MAX_DOC_BYTES) {
                    doc.put("docOmitted", true);
                    omittedNames.put(label + " (quá " + (MAX_DOC_BYTES / (1000 * 1000)) + " MB)");
                    continue;
                }
                String encoded = encodeBase64(bytes);
                int jsonDelta = encoded.length() + 48;
                if (totalDocBytes[0] + bytes.length > MAX_TOTAL_DOC_BYTES
                        || projectedJsonBytes[0] + jsonDelta > maxExportJsonBytes) {
                    doc.put("docOmitted", true);
                    omittedNames.put(label + " (vượt giới hạn dung lượng sao lưu)");
                    continue;
                }
                doc.put("docData", encoded);
                totalDocBytes[0] += bytes.length;
                projectedJsonBytes[0] += jsonDelta;
            } catch (Exception ignored) {
                doc.put("docOmitted", true);
                omittedNames.put(label + " (không đọc được / quá lớn)");
            }
        }
        return docs.toString();
    }

    private static String restoreDocuments(Context context, String raw, int[] restoredDocs,
                                           List<File> writtenFiles) throws JSONException {
        JSONArray docs = new JSONArray(raw);
        File docsDir = new File(context.getFilesDir(), "docs");
        for (int i = 0; i < docs.length(); i++) {
            JSONObject doc = docs.optJSONObject(i);
            if (doc == null) continue;
            String encoded = doc.optString("docData", "");
            doc.remove("docData");
            doc.remove("docOmitted");
            if (encoded.isEmpty() || encoded.length() > ((MAX_DOC_BYTES + 2) / 3) * 4 + 8) continue;
            try {
                byte[] bytes = decodeBase64(encoded);
                if (bytes.length == 0 || bytes.length > MAX_DOC_BYTES) continue;
                if (!docsDir.exists()) docsDir.mkdirs();
                String title = doc.optString("title", "document");
                String ext = title.contains(".") ? title.substring(title.lastIndexOf('.')).replaceAll("[^A-Za-z0-9.]", "") : ".bin";
                if (ext.length() > 10 || ext.equals(".")) ext = ".bin";
                File out = new File(docsDir, "doc-" + UUID.randomUUID() + ext);
                writePhotoAtomically(out, bytes);
                writtenFiles.add(out);
                doc.put("uri", Uri.fromFile(out).toString());
                restoredDocs[0]++;
            } catch (IllegalArgumentException | IOException ignored) {
                // Keep document metadata if restoring file fails.
            }
        }
        return docs.toString();
    }

    private static MediaReader androidMediaReader(Context context) {
        return new MediaReader() {
            @Override
            public byte[] readPhoto(String filename, int maxBytes) throws IOException {
                File photo = new File(context.getFilesDir(), filename);
                if (!photo.isFile() || photo.length() < 3) {
                    throw new IOException("Journal photo missing");
                }
                if (photo.length() <= Math.min(maxBytes, 900_000)) {
                    return readBoundedFile(photo, maxBytes);
                }
                byte[] compressed = compressPhotoToBudget(photo, maxBytes);
                if (compressed != null && compressed.length >= 3 && compressed.length <= maxBytes) {
                    return compressed;
                }
                if (photo.length() <= maxBytes) return readBoundedFile(photo, maxBytes);
                throw new IOException("Journal photo too large after compression");
            }

            @Override
            public byte[] readDocument(String uriStr, int maxBytes) throws IOException {
                return readBoundedUri(context, Uri.parse(uriStr), maxBytes);
            }
        };
    }

    /** Tính hệ số thu nhỏ lũy thừa 2 để ảnh độ phân giải cao nằm gọn trong giới hạn backup. */
    static int computeSampleSize(int width, int height, int maxDim) {
        if (width <= 0 || height <= 0 || maxDim <= 0) return 1;
        int sample = 1;
        int largest = Math.max(width, height);
        while ((largest / sample) > maxDim * 2) {
            sample *= 2;
        }
        if ((largest / sample) > maxDim) sample *= 2;
        return Math.max(1, sample);
    }

    private static byte[] compressPhotoToBudget(File photo, int maxBytes) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(photo.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1600);
        Bitmap bitmap = BitmapFactory.decodeFile(photo.getAbsolutePath(), decodeOpts);
        if (bitmap == null) return null;
        try {
            int[] qualities = {80, 68, 55};
            for (int q : qualities) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)) {
                    byte[] bytes = out.toByteArray();
                    if (bytes.length >= 3 && bytes.length <= maxBytes) return bytes;
                }
            }
            return null;
        } finally {
            bitmap.recycle();
        }
    }

    @SuppressLint("NewApi")
    private static String encodeBase64(byte[] bytes) {
        try {
            String encoded = Base64.encodeToString(bytes, Base64.NO_WRAP);
            if (encoded != null) return encoded;
        } catch (Throwable ignored) {
            // Fall back to standard JDK Base64 in local JVM unit tests (Build.VERSION.SDK_INT == 0).
        }
        if (Build.VERSION.SDK_INT == 0 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return java.util.Base64.getEncoder().encodeToString(bytes);
        }
        throw new IllegalStateException("Base64 encoder unavailable");
    }

    @SuppressLint("NewApi")
    private static byte[] decodeBase64(String encoded) {
        try {
            byte[] decoded = Base64.decode(encoded, Base64.DEFAULT);
            if (decoded != null) return decoded;
        } catch (Throwable ignored) {
            // Fall back to standard JDK Base64 in local JVM unit tests (Build.VERSION.SDK_INT == 0).
        }
        if (Build.VERSION.SDK_INT == 0 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return java.util.Base64.getDecoder().decode(encoded);
        }
        throw new IllegalStateException("Base64 decoder unavailable");
    }

    private static int utf8Length(String s) {
        return s.getBytes(StandardCharsets.UTF_8).length;
    }

    private static byte[] readBoundedUri(Context context, Uri uri, int limit) throws IOException {
        if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
            return readBoundedFile(new File(uri.getPath()), limit);
        }
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IOException("Cannot open document");
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) >= 0;) {
                if (output.size() + count > limit) throw new IOException("Document too large");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static byte[] readBoundedFile(File file, int limit) throws IOException {
        try (InputStream input = new java.io.FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) >= 0;) {
                if (output.size() + count > limit) throw new IOException("Journal photo too large");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static void writePhotoAtomically(File file, byte[] bytes) throws IOException {
        AtomicFile atomic = new AtomicFile(file);
        FileOutputStream output = atomic.startWrite();
        try {
            output.write(bytes);
            atomic.finishWrite(output);
        } catch (IOException error) {
            atomic.failWrite(output);
            throw error;
        }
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
        if (key.equals("member_ids:" + oldId)) return "member_ids:" + newId;
        if (key.equals("journal:" + oldId)) return "journal:" + newId;
        if (key.equals("docs:" + oldId)) return "docs:" + newId;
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
                || key.startsWith("member_ids:")
                || key.startsWith("journal:")
                || key.startsWith("docs:")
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
