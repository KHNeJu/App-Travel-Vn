package vn.travelvn.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.Html;
import android.text.TextUtils;
import android.util.AtomicFile;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** On-demand, license-checked Wikimedia Commons image lookup for places without a local photo. */
final class CommonsPhotoService {
    record Photo(Bitmap bitmap, String title, String author, String license, String licenseUrl, String pageUrl) {}

    private static final ExecutorService WORKER = Executors.newFixedThreadPool(2);
    private static final int MAX_RESPONSE_BYTES = 2_500_000;

    static void find(Context context, String title, String area, Consumer<Photo> callback) {
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            Photo result = null;
            try { result = findNow(app, title, area); } catch (Exception ignored) {}
            Photo delivered = result;
            new android.os.Handler(app.getMainLooper()).post(() -> callback.accept(delivered));
        });
    }

    /** Tìm tối đa maxPhotos ảnh thực tế có giấy phép mở từ Wikimedia Commons (có lưu cache trên máy). */
    static void findGallery(Context context, String title, String area, int maxPhotos, Consumer<List<Photo>> callback) {
        Context app = context.getApplicationContext();
        int limit = Math.max(1, Math.min(6, maxPhotos));
        WORKER.execute(() -> {
            List<Photo> results = new ArrayList<>();
            try { results = findGalleryNow(app, title, area, limit); } catch (Exception ignored) {}
            List<Photo> delivered = results;
            new android.os.Handler(app.getMainLooper()).post(() -> callback.accept(delivered));
        });
    }

    private static List<Photo> findGalleryNow(Context context, String title, String area, int maxPhotos) throws Exception {
        String baseKey = key(title, area);
        List<Photo> cached = new ArrayList<>();
        for (int i = 0; i < maxPhotos; i++) {
            String suffix = i == 0 ? "" : ("-" + i);
            File pf = new File(context.getCacheDir(), "commons-" + baseKey + suffix + ".jpg");
            File inf = new File(context.getCacheDir(), "commons-" + baseKey + suffix + ".json");
            if (pf.isFile() && inf.isFile()) {
                try {
                    JSONObject info = new JSONObject(new String(readFile(inf, 16_000), StandardCharsets.UTF_8));
                    Bitmap bmp = decode(pf);
                    if (bmp != null) cached.add(fromInfo(bmp, info));
                } catch (Exception ignored) {}
            }
        }
        if (cached.size() >= Math.min(2, maxPhotos)) return cached;

        String query = title + " " + area + " Vietnam";
        String api = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6"
                + "&gsrlimit=12&gsrsearch=" + URLEncoder.encode(query, "UTF-8")
                + "&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=900&format=json";
        JSONObject response = requestJson(api, 12_000);
        JSONObject pages = response.optJSONObject("query") == null ? null : response.optJSONObject("query").optJSONObject("pages");
        record Scored(double score, JSONObject image) {}
        List<Scored> ranked = new ArrayList<>();
        if (pages != null) {
            for (java.util.Iterator<String> it = pages.keys(); it.hasNext();) {
                JSONObject page = pages.optJSONObject(it.next());
                if (page == null) continue;
                JSONObject image = page.optJSONArray("imageinfo") == null ? null : page.optJSONArray("imageinfo").optJSONObject(0);
                if (image == null) continue;
                JSONObject meta = image.optJSONObject("extmetadata");
                if (meta == null || !reusable(meta.optJSONObject("LicenseShortName"))) continue;
                String searchable = TravelCatalog.fold(page.optString("title") + " " + plain(meta, "ImageDescription"))
                        .toLowerCase(Locale.ROOT);
                double score = candidateScore(title, area, searchable);
                if (score >= 0.34) ranked.add(new Scored(score, image));
            }
        }
        ranked.sort(Comparator.comparingDouble(Scored::score).reversed());

        List<Photo> out = new ArrayList<>();
        java.util.Set<String> seenUrls = new java.util.HashSet<>();
        for (Scored item : ranked) {
            if (out.size() >= maxPhotos) break;
            JSONObject img = item.image();
            String imageUrl = img.optString("thumburl");
            if (imageUrl.isEmpty()) imageUrl = img.optString("url");
            if (imageUrl.isEmpty() || !seenUrls.add(imageUrl)) continue;
            try {
                byte[] bytes = requestBytes(imageUrl, 12_000, 1_600_000);
                Bitmap bmp = decode(bytes);
                if (bmp == null) continue;
                JSONObject meta = img.getJSONObject("extmetadata");
                JSONObject info = new JSONObject()
                        .put("title", img.optString("canonicaltitle", img.optString("title")))
                        .put("author", plain(meta, "Artist"))
                        .put("license", plain(meta, "LicenseShortName"))
                        .put("licenseUrl", plain(meta, "LicenseUrl"))
                        .put("pageUrl", img.optString("descriptionurl"));
                String suffix = out.isEmpty() ? "" : ("-" + out.size());
                writeAtomic(new File(context.getCacheDir(), "commons-" + baseKey + suffix + ".jpg"), bytes);
                writeAtomic(new File(context.getCacheDir(), "commons-" + baseKey + suffix + ".json"),
                        info.toString().getBytes(StandardCharsets.UTF_8));
                out.add(fromInfo(bmp, info));
            } catch (Exception ignored) {}
        }
        if (out.isEmpty()) {
            Photo fallback = findNow(context, title, area);
            if (fallback != null) out.add(fallback);
        }
        return out.isEmpty() ? cached : out;
    }

    static void loadCached(Context context, String title, String area, Consumer<Photo> callback) {
        Context app = context.getApplicationContext();
        WORKER.execute(() -> {
            Photo result = null;
            try {
                String key = key(title, area);
                File photoFile = new File(app.getCacheDir(), "commons-" + key + ".jpg");
                File infoFile = new File(app.getCacheDir(), "commons-" + key + ".json");
                if (photoFile.isFile() && infoFile.isFile()) {
                    JSONObject info = new JSONObject(new String(readFile(infoFile, 16_000), StandardCharsets.UTF_8));
                    Bitmap bitmap = decode(photoFile);
                    if (bitmap != null) result = fromInfo(bitmap, info);
                }
            } catch (Exception ignored) {}
            Photo delivered = result;
            new android.os.Handler(app.getMainLooper()).post(() -> callback.accept(delivered));
        });
    }

    private static Photo findNow(Context context, String title, String area) throws Exception {
        String key = key(title, area);
        File photoFile = new File(context.getCacheDir(), "commons-" + key + ".jpg");
        File infoFile = new File(context.getCacheDir(), "commons-" + key + ".json");
        if (photoFile.isFile() && infoFile.isFile()) {
            try {
                JSONObject info = new JSONObject(new String(readFile(infoFile, 16_000), StandardCharsets.UTF_8));
                Bitmap bitmap = decode(photoFile);
                if (bitmap != null) return fromInfo(bitmap, info);
            } catch (Exception ignored) {}
        }

        String query = title + " " + area + " Vietnam";
        String api = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6"
                + "&gsrlimit=8&gsrsearch=" + URLEncoder.encode(query, "UTF-8")
                + "&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=900&format=json";
        JSONObject response = requestJson(api, 12_000);
        JSONObject pages = response.optJSONObject("query") == null ? null : response.optJSONObject("query").optJSONObject("pages");
        if (pages == null) return null;
        JSONObject best = null;
        double bestScore = 0;
        for (java.util.Iterator<String> it = pages.keys(); it.hasNext();) {
            JSONObject page = pages.optJSONObject(it.next());
            if (page == null) continue;
            JSONObject image = page.optJSONArray("imageinfo") == null ? null : page.optJSONArray("imageinfo").optJSONObject(0);
            if (image == null) continue;
            JSONObject meta = image.optJSONObject("extmetadata");
            if (meta == null || !reusable(meta.optJSONObject("LicenseShortName"))) continue;
            String searchable = TravelCatalog.fold(page.optString("title") + " " + plain(meta, "ImageDescription"))
                    .toLowerCase(Locale.ROOT);
            double score = candidateScore(title, area, searchable);
            if (score < 0) continue;
            if (score > bestScore) { best = image; bestScore = score; }
        }
        // Avoid attaching a weakly related image to a place just because Commons returned a result.
        if (best == null || bestScore < 0.34) {
            try {
                String wikiApi = "https://vi.wikipedia.org/w/api.php?action=query&titles="
                        + URLEncoder.encode(title, "UTF-8")
                        + "&prop=pageimages&pithumbsize=900&format=json";
                JSONObject wikiRes = requestJson(wikiApi, 10_000);
                JSONObject wikiPages = wikiRes.optJSONObject("query") == null ? null : wikiRes.optJSONObject("query").optJSONObject("pages");
                if (wikiPages != null) {
                    for (java.util.Iterator<String> it = wikiPages.keys(); it.hasNext();) {
                        JSONObject p = wikiPages.optJSONObject(it.next());
                        if (p == null || p.optInt("pageid", -1) <= 0) continue;
                        JSONObject thumbnail = p.optJSONObject("thumbnail");
                        if (thumbnail != null && !thumbnail.optString("source").isEmpty()) {
                            String imageUrl = thumbnail.optString("source");
                            byte[] bytes = requestBytes(imageUrl, 15_000, 2_000_000);
                            Bitmap bitmap = decode(bytes);
                            if (bitmap != null) {
                                JSONObject info = new JSONObject()
                                        .put("title", p.optString("title"))
                                        .put("author", "Wikipedia / Wikimedia Commons")
                                        .put("license", "CC BY-SA 4.0")
                                        .put("licenseUrl", "https://creativecommons.org/licenses/by-sa/4.0/")
                                        .put("pageUrl", "https://vi.wikipedia.org/wiki/" + URLEncoder.encode(p.optString("title"), "UTF-8"));
                                writeAtomic(photoFile, bytes);
                                writeAtomic(infoFile, info.toString().getBytes(StandardCharsets.UTF_8));
                                return fromInfo(bitmap, info);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
            return null;
        }
        JSONObject meta = best.getJSONObject("extmetadata");
        String imageUrl = best.optString("thumburl");
        if (imageUrl.isEmpty()) imageUrl = best.optString("url");
        byte[] bytes = requestBytes(imageUrl, 15_000, 2_000_000);
        Bitmap bitmap = decode(bytes);
        if (bitmap == null) return null;
        JSONObject info = new JSONObject()
                .put("title", best.optString("canonicaltitle", best.optString("title")))
                .put("author", plain(meta, "Artist"))
                .put("license", plain(meta, "LicenseShortName"))
                .put("licenseUrl", plain(meta, "LicenseUrl"))
                .put("pageUrl", best.optString("descriptionurl"));
        writeAtomic(photoFile, bytes);
        writeAtomic(infoFile, info.toString().getBytes(StandardCharsets.UTF_8));
        return fromInfo(bitmap, info);
    }

    private static boolean isGeneric(String word) {
        return java.util.Set.of("di", "tich", "khu", "du", "lich", "tham", "quan", "viet", "nam", "city", "vietnam",
                "ho", "den", "chua", "mui", "doi", "bai", "con", "dao", "nha", "thap", "vuon", "thanh", "pho", "lang")
                .contains(word);
    }

    private static boolean containsTerm(String text, String word) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])")
                .matcher(text).find();
    }

    static double candidateScore(String title, String area, String searchable) {
        String[] titleWords = TravelCatalog.fold(title).toLowerCase(Locale.ROOT).split("\\s+");
        String[] areaWords = TravelCatalog.fold(area).toLowerCase(Locale.ROOT).split("\\s+");
        int titleRelevant = 0, titleMeaningful = 0;
        for (String word : titleWords) {
            if (word.length() < 2 || isGeneric(word)) continue;
            titleMeaningful++;
            if (containsTerm(searchable, word)) titleRelevant++;
        }
        if (titleMeaningful == 0 || titleRelevant == 0) return -1;
        int areaRelevant = 0, areaMeaningful = 0;
        for (String word : areaWords) {
            if (word.length() < 2 || isGeneric(word)) continue;
            areaMeaningful++;
            if (containsTerm(searchable, word)) areaRelevant++;
        }
        double titleScore = (double) titleRelevant / titleMeaningful;
        double areaScore = areaMeaningful == 0 ? 0 : (double) areaRelevant / areaMeaningful;
        return titleScore * 0.85 + areaScore * 0.15;
    }

    private static boolean reusable(JSONObject license) {
        if (license == null) return false;
        String value = license.optString("value", "").toUpperCase(Locale.ROOT);
        if (value.contains("NC") || value.contains("ND") || value.contains("UNKNOWN")) return false;
        return value.contains("CC BY") || value.contains("CC0") || value.contains("PUBLIC DOMAIN");
    }

    private static String plain(JSONObject meta, String field) {
        JSONObject value = meta.optJSONObject(field);
        if (value == null) return "";
        CharSequence text = Html.fromHtml(value.optString("value", ""), Html.FROM_HTML_MODE_LEGACY);
        return TextUtils.join(" ", text.toString().replace('\u00a0', ' ').trim().split("\\s+"));
    }

    private static JSONObject requestJson(String address, int timeout) throws Exception {
        byte[] bytes = requestBytes(address, timeout, MAX_RESPONSE_BYTES);
        return new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    }

    private static byte[] requestBytes(String address, int timeout, int max) throws Exception {
        URI uri = URI.create(address);
        for (int hop = 0; hop <= 2; hop++) {
            if (!isAllowedUri(uri)) return new byte[0];
            HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "TravelVN/1.9 (Android place photo lookup; https://github.com/KHNeJu/App-Travel-Vn)");
            try {
                int status = connection.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = connection.getHeaderField("Location");
                    uri = redirectTarget(uri, location, hop);
                    if (uri == null) return new byte[0];
                    continue;
                }
                if (status != 200) return new byte[0];
                try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    for (int count; (count = input.read(buffer)) >= 0;) {
                        if (output.size() + count > max) return new byte[0];
                        output.write(buffer, 0, count);
                    }
                    return output.toByteArray();
                }
            } finally {
                connection.disconnect();
            }
        }
        return new byte[0];
    }

    static URI redirectTarget(URI current, String location, int hop) {
        if (location == null || hop >= 2) return null;
        try {
            URI target = current.resolve(location);
            return isAllowedUri(target) ? target : null;
        } catch (IllegalArgumentException ignored) { return null; }
    }

    private static boolean isAllowedUri(URI uri) {
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null) return false;
        if (uri.getPort() != -1 && uri.getPort() != 443) return false;
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        return h.endsWith("wikimedia.org") || h.endsWith("wikipedia.org");
    }

    private static Bitmap decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 1200) options.inSampleSize *= 2;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }

    private static Bitmap decode(File file) throws Exception { return decode(readFile(file, 2_000_000)); }

    private static byte[] readFile(File file, int max) throws Exception {
        try (InputStream input = new java.io.FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) >= 0;) {
                if (output.size() + count > max) throw new java.io.IOException("Cached Commons photo too large");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static void writeAtomic(File file, byte[] bytes) throws Exception {
        AtomicFile atomic = new AtomicFile(file);
        FileOutputStream output = atomic.startWrite();
        try { output.write(bytes); atomic.finishWrite(output); }
        catch (Exception error) { atomic.failWrite(output); throw error; }
    }

    private static String key(String title, String area) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest((area + "\n" + title).getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 12; i++) out.append(String.format(Locale.ROOT, "%02x", hash[i]));
        return out.toString();
    }

    private static Photo fromInfo(Bitmap bitmap, JSONObject info) {
        return new Photo(bitmap, info.optString("title"), info.optString("author"), info.optString("license"),
                info.optString("licenseUrl"), info.optString("pageUrl"));
    }

    private CommonsPhotoService() {}
}
