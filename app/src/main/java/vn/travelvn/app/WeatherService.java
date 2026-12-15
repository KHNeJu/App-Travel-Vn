package vn.travelvn.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Tra cứu dự báo thời tiết thực tế miễn phí từ Open-Meteo (không cần API key),
 * tự động lưu đệm (cache 3 giờ) vào SQLite để hiển thị tức thì và an toàn khi ngoại tuyến.
 */
final class WeatherService {
    private static final long CACHE_TTL_MS = 3 * 60 * 60 * 1000L;

    record DayForecast(String dateIso, String emoji, String label, int tempMin, int tempMax,
                       int rainChance, String tip, boolean exactDate, boolean currentConditions) {}

    static DayForecast fetchForDate(Context context, String area, double lat, double lon, long targetDateMs) {
        String cacheKey = PlaceFeed.areaKey(area == null ? "" : area);
        if (cacheKey.isEmpty()) cacheKey = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon);

        JSONObject payload = loadPayload(context, cacheKey, lat, lon);
        if (payload == null) return null;

        String targetIso = targetDateMs > 0
                ? new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(targetDateMs))
                : "";

        JSONObject daily = payload.optJSONObject("daily");
        if (daily != null) {
            JSONArray times = daily.optJSONArray("time");
            JSONArray codes = daily.optJSONArray("weather_code");
            JSONArray tMax = daily.optJSONArray("temperature_2m_max");
            JSONArray tMin = daily.optJSONArray("temperature_2m_min");
            JSONArray rain = daily.optJSONArray("precipitation_probability_max");
            if (times != null && codes != null && tMax != null && tMin != null && times.length() > 0) {
                int idx = forecastIndex(times, targetIso);
                if (idx >= 0 && idx < codes.length() && idx < tMax.length() && idx < tMin.length()) {
                    boolean exact = !targetIso.isEmpty() && targetIso.equals(times.optString(idx));
                    int code = codes.optInt(idx, 0);
                    int min = (int) Math.round(tMin.optDouble(idx, 22));
                    int max = (int) Math.round(tMax.optDouble(idx, 30));
                    int rainPct = rain != null ? rain.optInt(idx, 0) : 0;
                    String[] desc = describeCode(code, rainPct);
                    return new DayForecast(times.optString(idx), desc[0], desc[1], min, max, rainPct, desc[2], exact, false);
                }
            }
        }

        JSONObject current = payload.optJSONObject("current");
        if (current != null) {
            int code = current.optInt("weather_code", 0);
            int temp = (int) Math.round(current.optDouble("temperature_2m", 27));
            String[] desc = describeCode(code, 0);
            String tip = targetIso.isEmpty() ? desc[2]
                    : "Chưa có dự báo cho ngày " + targetIso + ". Đây là điều kiện hiện tại; hãy kiểm tra lại gần ngày đi.";
            return new DayForecast(targetIso, desc[0], desc[1], temp, temp, 0, tip, false, true);
        }
        return null;
    }

    static int forecastIndex(JSONArray times, String targetIso) {
        if (times == null || times.length() == 0) return -1;
        if (targetIso == null || targetIso.isEmpty()) return 0;
        for (int i = 0; i < times.length(); i++) {
            if (targetIso.equals(times.optString(i))) return i;
        }
        return -1;
    }

    private static JSONObject loadPayload(Context context, String cacheKey, double lat, double lon) {
        TravelDb db = TravelDb.get(context);
        TravelDb.WeatherCacheRow cached = db.getWeatherCache(cacheKey);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.fetchedAt() < CACHE_TTL_MS) {
            try { return new JSONObject(cached.payload()); }
            catch (JSONException ignored) {}
        }

        HttpURLConnection conn = null;
        try {
            String endpoint = String.format(Locale.ROOT,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                            + "&current=temperature_2m,weather_code"
                            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                            + "&timezone=Asia%%2FBangkok&forecast_days=16", lat, lon);
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "TravelVN-Android/1.9");
            if (conn.getResponseCode() == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                }
                JSONObject json = new JSONObject(sb.toString());
                db.putWeatherCache(cacheKey, json.toString(), now);
                return json;
            }
        } catch (IOException | JSONException ignored) {
            // Fall back to stale cache if offline
        } finally {
            if (conn != null) conn.disconnect();
        }
        if (cached != null) {
            try { return new JSONObject(cached.payload()); }
            catch (JSONException ignored) {}
        }
        return null;
    }

    private static String[] describeCode(int wmoCode, int rainPct) {
        if (wmoCode == 0) {
            return new String[]{"☀️", "Trời quang", "Thời tiết rất đẹp cho tham quan ngoài trời, nhớ mang kem chống nắng."};
        }
        if (wmoCode == 1 || wmoCode == 2) {
            return new String[]{"⛅", "Ít mây", "Khá dễ chịu để dạo phố và chụp ảnh ngoài trời."};
        }
        if (wmoCode == 3) {
            return new String[]{"☁️", "Nhiều mây", "Trời râm mát, thuận tiện di chuyển cả ngày."};
        }
        if (wmoCode == 45 || wmoCode == 48) {
            return new String[]{"🌫️", "Có sương mù", "Nên di chuyển cẩn thận vào sáng sớm và mang áo khoác nhẹ."};
        }
        if (wmoCode >= 51 && wmoCode <= 57) {
            return new String[]{"🌦️", "Mưa phùn nhẹ", "Nên mang theo ô gấp gọn và ưu tiên điểm có mái che khi cần."};
        }
        if ((wmoCode >= 61 && wmoCode <= 67) || (wmoCode >= 80 && wmoCode <= 82)) {
            return new String[]{"🌧️", "Có mưa", "Khả năng mưa " + Math.max(rainPct, 50) + "% · Chuẩn bị áo mưa/ô và linh hoạt lịch trình trong nhà."};
        }
        if (wmoCode >= 95) {
            return new String[]{"⛈️", "Mưa dông", "Hạn chế hoạt động ngoài biển/đồi núi khi có sấm sét."};
        }
        return new String[]{"🌤️", "Thời tiết ổn định", "Kiểm tra lại dự báo trước giờ khởi hành."};
    }

    private WeatherService() {}
}
