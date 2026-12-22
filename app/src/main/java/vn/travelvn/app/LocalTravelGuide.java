package vn.travelvn.app;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class LocalTravelGuide {
    private static final Pattern DAYS = Pattern.compile("\\b([1-7]) ngay\\b");
    private static final String[] EXTRA_AREAS = {
            "Phú Quốc", "Nha Trang", "Huế", "Sa Pa", "Quy Nhơn", "Đà Lạt", "Hội An", "Mũi Né",
            "Sài Gòn", "TP. Hồ Chí Minh", "TP Hồ Chí Minh", "Hồ Chí Minh"
    };

    static TravelCatalog.Destination mentioned(String message) {
        String area = mentionedArea(message);
        return area == null ? null : TravelCatalog.destination(area);
    }

    static String mentionedArea(String message) {
        if (message == null || message.trim().isEmpty()) return null;
        String words = " " + TravelCatalog.fold(message).replaceAll("[^a-z0-9 ]", " ") + " ";
        String best = null;
        int bestLen = 0;
        for (TravelCatalog.Destination item : TravelCatalog.DESTINATIONS) {
            String key = TravelCatalog.fold(item.name()).replaceAll("[^a-z0-9 ]", " ");
            if (words.contains(" " + key + " ") && key.length() > bestLen) {
                best = item.name();
                bestLen = key.length();
            }
        }
        for (String extra : EXTRA_AREAS) {
            String key = TravelCatalog.fold(extra).replaceAll("[^a-z0-9 ]", " ");
            if (words.contains(" " + key + " ") && key.length() > bestLen) {
                best = extra.equals("Sài Gòn") || extra.contains("Hồ Chí Minh") ? "TP. Hồ Chí Minh" : extra;
                bestLen = key.length();
            }
        }
        for (String province : ProvinceActivity.PROVINCES) {
            String key = TravelCatalog.fold(province).replaceAll("[^a-z0-9 ]", " ");
            if (words.contains(" " + key + " ") && key.length() > bestLen) {
                best = province.equals("Thừa Thiên Huế") ? "Huế" : province;
                bestLen = key.length();
            }
        }
        return best;
    }

    static boolean supports(String question) {
        String words = TravelCatalog.fold(question);
        return mentionedArea(question) != null || has(words,
                "chia tien", "chia chi", "ung tien", "cong no", "hanh ly", "dong goi", "mang gi", "chuan bi",
                "du lich", "di choi", "di dau", "tham quan", "choi gi", "lo trinh", "lich trinh", "ke hoach",
                "khach san", "homestay", "cho o", "dat phong", "o dau", "luu tru", "resort",
                "ca phe", "cafe", "tra sua", "quan nuoc",
                "an gi", "quan an", "mon an", "dac san", "an uong", "nha hang",
                "bien", "thien nhien", "lich su", "bao tang", "chua", "mua sam", "cho", "giai tri", "buoi toi",
                "thoi tiet", "gio mo cua", "meo", "kinh nghiem", "di chuyen");
    }

    static JSONObject answer(Context appContext, String question, String context, String recentArea) throws JSONException {
        String words = TravelCatalog.fold(question);
        String area = mentionedArea(question);
        if (area == null && recentArea != null && !recentArea.isEmpty()) area = recentArea;
        if (area == null) area = mentionedArea(context);
        if (area == null && context != null && !context.trim().isEmpty()) area = context.trim();

        TravelCatalog.Destination city = area == null ? null : TravelCatalog.destination(area);
        String text;
        JSONArray links = new JSONArray();
        JSONArray placesOut = new JSONArray();

        if (has(words, "chia tien", "chia chi", "ung tien", "cong no")) {
            text = "Mở chuyến đi → Chi tiêu → + Thêm khoản chi. Chọn người đã trả và đánh dấu những người chia chung. "
                    + "Bấm vào khoản chi để sửa hoặc xóa, rồi chọn Xem công nợ để biết ai cần chuyển cho ai.";
        } else if (has(words, "hanh ly", "mang gi", "chuan bi", "dong goi")) {
            text = "Bắt đầu với giấy tờ tùy thân, vé/xác nhận đặt phòng, sạc dự phòng, thuốc cá nhân và giày đi bộ. "
                    + "Thêm áo khoác hoặc áo mưa tùy thời tiết. Mở mục Hành lý trong chuyến đi để tự thêm món riêng và đánh dấu.";
        } else if (area == null) {
            text = "Bạn định đi tỉnh hoặc thành phố nào? Mình có dữ liệu hơn 10.500 địa điểm khắp 63 tỉnh/thành Việt Nam. "
                    + "Bạn có thể hỏi “Quán cà phê ở Đà Lạt”, “Ăn gì ở Cần Thơ” hoặc “Lên lịch Hà Giang 3 ngày”.";
            links.put(link("Tìm câu hỏi trên Google Maps", question.substring(0, Math.min(question.length(), 140))));
        } else if (has(words, "thoi tiet", "du bao", "gia hom nay", "gio mo cua", "con phong", "hien tai")) {
            text = "Cẩm nang trên máy không có dữ liệu trực tiếp về thời tiết, giá, giờ mở cửa hoặc phòng còn trống tại " + area + ". "
                    + "Bạn có thể mở tìm kiếm bên dưới để kiểm tra trước khi đi.";
            links.put(link("Kiểm tra thông tin tại " + area, question + " " + area));
        } else if (has(words, "di chuyen", "lo trinh", "chi duong")) {
            text = "Trong chuyến " + area + ", mở Kế hoạch → Lộ trình và chọn ngày để xem ghim bản đồ. "
                    + "Bạn có thể bấm Tối ưu thứ tự để rút ngắn quãng đường, Tính đường giữa ghim bằng OSRM hoặc mở chỉ đường trên Google Maps.";
            links.put(link("Xem bản đồ " + area, area));
        } else if (has(words, "lich trinh", "ke hoach", " ngay", "ngay 2", "ngay 3")) {
            Matcher duration = DAYS.matcher(words);
            int days = duration.find() ? Integer.parseInt(duration.group(1)) : 3;
            List<PlaceSuggestion> picks = pickPlaces(appContext, area, "Tất cả", Math.max(days * 2, 6));
            StringBuilder plan = new StringBuilder("Gợi ý lịch " + days + " ngày tại " + area + ":");
            for (int d = 0; d < days; d++) {
                plan.append("\n\nNgày ").append(d + 1).append(":");
                int first = d * 2;
                if (first < picks.size()) {
                    PlaceSuggestion s1 = picks.get(first);
                    plan.append("\n• Sáng: ").append(s1.name());
                    if (!s1.note().isEmpty()) plan.append(" — ").append(s1.note());
                    addSuggestion(placesOut, links, s1, area);
                    if (first + 1 < picks.size()) {
                        PlaceSuggestion s2 = picks.get(first + 1);
                        plan.append("\n• Chiều: ").append(s2.name());
                        if (!s2.note().isEmpty()) plan.append(" — ").append(s2.note());
                        addSuggestion(placesOut, links, s2, area);
                    }
                } else {
                    plan.append("\n• Dạo quanh trung tâm, thưởng thức món địa phương và mua quà.");
                }
            }
            text = plan.toString();
        } else {
            String category = detectCategory(words);
            List<PlaceSuggestion> picks = pickPlaces(appContext, area, category, 5);
            StringBuilder answer = new StringBuilder();
            if ("Chỗ ở".equals(category)) {
                answer.append(city != null ? city.stay()
                        : "Gợi ý chỗ ở tại " + area + " từ danh mục Travel VN (kiểm tra giá và chính sách hủy trước khi đặt):");
            } else if ("Ăn uống".equals(category)) {
                answer.append(city != null ? city.food()
                        : "Gợi ý quán ăn và địa điểm ẩm thực tại " + area + ":");
            } else if ("Cà phê".equals(category)) {
                answer.append("Một vài quán cà phê tại ").append(area).append(" để bạn dừng chân nghỉ giữa các chặng:");
            } else if (!"Tất cả".equals(category)) {
                answer.append("Gợi ý mục ").append(category).append(" tại ").append(area).append(":");
            } else {
                answer.append(city != null ? city.description() : "Các điểm nổi bật tại " + area + " từ danh mục Travel VN:");
            }

            if (!picks.isEmpty()) {
                answer.append("\n");
                for (PlaceSuggestion pick : picks) {
                    answer.append("\n• ").append(pick.name());
                    if (!pick.note().isEmpty()) answer.append(" · ").append(pick.note());
                    addSuggestion(placesOut, links, pick, area);
                }
            } else {
                answer.append("\n\nChưa có nhiều địa điểm khớp mục này trong dữ liệu offline. Bạn có thể mở Google Maps bên dưới.");
                links.put(link("Tìm " + ("Tất cả".equals(category) ? "địa điểm" : category) + " tại " + area,
                        ("Tất cả".equals(category) ? "địa điểm du lịch" : category) + " " + area));
            }
            text = answer.toString();
        }

        JSONObject result = new JSONObject().put("text", text).put("sources", links).put("local", true);
        if (placesOut.length() > 0) result.put("places", placesOut);
        if (area != null) result.put("resolvedArea", area);
        return result;
    }

    private record PlaceSuggestion(String name, String area, String note) {}

    private static String detectCategory(String words) {
        if (has(words, "ca phe", "cafe", "tra sua", "quan nuoc")) return "Cà phê";
        if (has(words, "khach san", "homestay", "o dau", "cho o", "dat phong", "luu tru", "resort")) return "Chỗ ở";
        if (has(words, "an gi", "quan an", "mon an", "dac san", "an uong", "nha hang")) return "Ăn uống";
        if (has(words, "bai bien", "tam bien", "bien ")) return "Biển";
        if (has(words, "thien nhien", "vuon quoc gia", "thac", "nui ", "rung ")) return "Thiên nhiên";
        if (has(words, "lich su", "bao tang", "di tich", "chua ", "den ")) return "Lịch sử";
        if (has(words, "mua sam", "cho dem", "trung tam thuong mai", "mua qua")) return "Mua sắm";
        if (has(words, "giai tri", "vui choi", "buoi toi", "choi gi")) return "Giải trí";
        if (has(words, "tham quan", "di dau", "dia danh")) return "Tham quan";
        return "Tất cả";
    }

    private static List<PlaceSuggestion> pickPlaces(Context appContext, String area, String category, int limit) {
        List<PlaceSuggestion> results = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (TravelCatalog.Place spot : TravelCatalog.PLACES) {
            if (!PlaceFeed.areaKey(spot.city()).equals(PlaceFeed.areaKey(area))) continue;
            if (!"Tất cả".equals(category) && !PlaceFeed.matchesCategory(category, spot.category())) continue;
            if (seen.add(TravelCatalog.fold(spot.name()))) {
                results.add(new PlaceSuggestion(spot.name(), spot.city(), spot.tip()));
                if (results.size() >= limit) return results;
            }
        }

        if (appContext != null) {
            try {
                List<PlaceIndex.Entry> offline = new ArrayList<>(PlaceIndex.search(appContext, area, category, ""));
                offline.sort(Comparator
                        .comparing((PlaceIndex.Entry e) -> e.illustration().isEmpty())
                        .thenComparing(e -> e.description().isEmpty())
                        .thenComparing(e -> !e.hasLocation()));
                for (PlaceIndex.Entry entry : offline) {
                    if (seen.add(entry.foldedTitle())) {
                        String note = entry.description().isEmpty()
                                ? entry.category().replace("|", " · ")
                                : trimSummary(entry.description());
                        results.add(new PlaceSuggestion(entry.title(), entry.area(), note));
                        if (results.size() >= limit) break;
                    }
                }
            } catch (IOException ignored) {
                // Fall back to curated TravelCatalog places only.
            }
        }
        return results;
    }

    private static String trimSummary(String text) {
        String clean = text.trim();
        int dot = clean.indexOf('.');
        if (dot > 20 && dot < 120) return clean.substring(0, dot + 1);
        return clean.length() <= 110 ? clean : clean.substring(0, 107) + "…";
    }

    private static void addSuggestion(JSONArray placesOut, JSONArray links, PlaceSuggestion pick, String fallbackArea)
            throws JSONException {
        String area = pick.area().isEmpty() ? fallbackArea : pick.area();
        placesOut.put(new JSONObject().put("name", pick.name()).put("area", area));
        links.put(link(pick.name(), pick.name() + " " + area));
    }

    private static boolean has(String words, String... matches) {
        for (String match : matches) if (words.contains(match)) return true;
        return false;
    }

    private static JSONObject link(String title, String query) throws JSONException {
        return new JSONObject().put("title", title).put("kind", "maps")
                .put("url", "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query));
    }

    private LocalTravelGuide() {}
}
