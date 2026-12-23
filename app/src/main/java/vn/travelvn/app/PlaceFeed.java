package vn.travelvn.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

final class PlaceFeed {
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final String OSM_CREDIT = "© OpenStreetMap contributors";
    private static final String OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright";
    private static final int INK = TravelScreen.INK, BLUE = TravelScreen.BLUE, WHITE = TravelScreen.WHITE,
            PALE = TravelScreen.PALE, MUTED = TravelScreen.MUTED;
    private final TravelScreen host;
    private final LinearLayout panel;
    private final String area;
    private final String category;
    private final String query;
    private final boolean hotel;
    private final String previewTitle;
    private final Runnable openAll;
    private final List<Place> places = new ArrayList<>();
    private volatile boolean detached;
    private boolean offline;
    private boolean topRated;
    private boolean showAll;
    private boolean expanded;
    private int pageSize = 18;

    private static final class Place {
        final JSONObject data;
        final List<Consumer<Bitmap>> images = new ArrayList<>();
        Bitmap photo;
        Place(JSONObject data) { this.data = data; }
        String title() { return data.optString("title"); }
        ExplorePhoto illustration() { return ExplorePhoto.lookup(data.optString("illustration")); }
        String area() { return data.optString("area"); }
        boolean hasLocation() { return data.has("lat") && data.has("lon"); }
        boolean osm() { return data.optBoolean("osm"); }
        double rating() { return data.optDouble("rating", 0); }
        int reviews() { return data.optInt("reviewCount"); }
    }

    private record CategoryContent(String cover, String type, String tip) {}

    private CategoryContent categoryContent(Place place) {
        return switch (categoryLabel(place)) {
            case "Ăn uống" -> new CategoryContent("food", "một điểm ăn uống",
                    "Bạn có thể thêm nơi này làm điểm dừng cho bữa ăn. Hãy kiểm tra thực đơn, giá và giờ phục vụ trước khi ghé.");
            case "Cà phê" -> new CategoryContent("coffee", "một điểm dừng thuộc nhóm cà phê và đồ uống",
                    "Nếu định ghé để nghỉ giữa các chặng, bạn có thể kiểm tra trước giờ mở cửa và vị trí trên tuyến đường của mình.");
            case "Chỗ ở" -> new CategoryContent("hotel_room", "một cơ sở lưu trú",
                    "Hãy tra giá theo đúng ngày lưu trú và kiểm tra giờ nhận phòng, điều kiện hủy trước khi đặt.");
            case "Mua sắm" -> new CategoryContent("ben_thanh", "một địa điểm mua sắm",
                    "Bạn có thể dành một khoảng trống trong lịch trình để ghé. Hãy kiểm tra giờ hoạt động và giá tại nơi bán.");
            case "Lịch sử" -> new CategoryContent("van_mieu", "một điểm tìm hiểu lịch sử và văn hóa",
                    "Bạn có thể tìm hiểu thông tin tại điểm tham quan và kiểm tra giờ đón khách trước khi đi.");
            case "Biển" -> new CategoryContent("my_khe", "một điểm đến ven biển hoặc trên đảo",
                    "Hãy xem dự báo thời tiết và điều kiện đi biển trước khi xếp nơi này vào lịch trình.");
            case "Thiên nhiên", "Thắng cảnh" -> new CategoryContent("tra_su", "một điểm khám phá thiên nhiên",
                    "Hãy kiểm tra thời tiết và đường vào để dự tính thời gian di chuyển.");
            case "Giải trí" -> new CategoryContent("suoi_tien", "một địa điểm vui chơi hoặc giải trí",
                    "Nếu dự định ghé vào cuối tuần, bạn có thể kiểm tra lịch hoạt động và giá vé nếu có.");
            case "Tham quan", "Địa danh", "Du lịch" -> new CategoryContent("chua_cau", "một điểm tham quan",
                    "Bạn có thể xem vị trí trên bản đồ để xếp địa điểm này cùng các điểm dừng lân cận.");
            default -> new CategoryContent("Hội An", "một địa điểm",
                    "Bạn có thể xem địa chỉ và đường đi trên bản đồ để chuẩn bị trước khi ghé.");
        };
    }

    private String categoryLabel(Place place) {
        String primary = place.data.optString("category", category).split("\\|", 2)[0];
        return "Tất cả".equals(primary) ? "Địa điểm" : primary;
    }

    PlaceFeed(TravelScreen host, LinearLayout panel, String area, String category, String query) {
        this(host, panel, area, category, query, "", null);
    }

    PlaceFeed(TravelScreen host, LinearLayout panel, String area, String category, String query,
              String previewTitle, Runnable openAll) {
        this.host = host;
        this.panel = panel;
        this.area = area;
        this.category = category;
        this.query = query;
        this.previewTitle = previewTitle;
        this.openAll = openAll;
        hotel = "Chỗ ở".equals(category);
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) { detached = false; }
            @Override public void onViewDetachedFromWindow(View view) { detached = true; }
        });
        load();
    }

    private void load() {
        panel.removeAllViews();
        places.clear();
        offline = false;
        if (!TravelCloud.available(host)) {
            loadOffline();
            return;
        }
        List<Place> batch = new ArrayList<>();
        TextView status = host.label(panel, "Đang tìm địa điểm…", 14, MUTED, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        new Thread(() -> {
            try {
                JSONArray results = TravelCloud.backend(host, "/api/places", new JSONObject()
                        .put("province", area).put("category", category).put("query", query)).getJSONArray("places");
                for (int i = 0; i < results.length(); i++) {
                    JSONObject place = results.optJSONObject(i);
                    if (place != null) batch.add(new Place(place.put("area", area)));
                }
                host.runOnUiThread(() -> {
                    if (!current()) return;
                    if (batch.isEmpty()) {
                        unavailable("Chưa tìm thấy địa điểm. Bạn thử đổi từ khóa hoặc khu vực nhé.", false);
                        return;
                    }
                    places.addAll(batch);
                    render();
                });
                for (Place place : batch) {
                    if (detached) break;
                    Bitmap photo = ProvinceActivity.image(place.data.optString("photoUrl"));
                    if (photo == null) continue;
                    host.runOnUiThread(() -> {
                        if (!current()) { photo.recycle(); return; }
                        place.photo = photo;
                        for (Consumer<Bitmap> bind : place.images) bind.accept(photo);
                        place.images.clear();
                    });
                }
            } catch (Exception error) {
                host.runOnUiThread(() -> {
                    if (current()) loadOffline();
                });
            }
        }, "travel-places").start();
    }

    private void loadOffline() {
        offline = true;
        places.clear();
        panel.removeAllViews();
        host.label(panel, "Đang tìm địa điểm…", 14, MUTED, false)
                .setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        new Thread(() -> {
            try {
                List<Place> results = readOffline(area, category, query);
                host.runOnUiThread(() -> {
                    if (!current()) return;
                    places.addAll(results);
                    if (places.isEmpty()) unavailable("Chưa có địa điểm phù hợp. Hãy thử danh mục Tất cả hoặc một tên khác.", false);
                    else render();
                });
            } catch (IOException | JSONException | NumberFormatException error) {
                host.runOnUiThread(() -> {
                    if (current()) unavailable("Chưa đọc được danh mục địa điểm. Bạn có thể thử lại.", true);
                });
            }
        }, "travel-local-places").start();
    }

    private List<Place> readOffline(String area, String category, String query) throws IOException, JSONException {
        List<PlaceIndex.Entry> entries = PlaceIndex.search(host, area, category, query);
        List<Place> result = new ArrayList<>(entries.size());
        for (PlaceIndex.Entry entry : entries) {
            JSONObject data = new JSONObject().put("title", entry.title()).put("category", entry.category())
                    .put("area", entry.area())
                    .put("url", "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(entry.title() + ", " + entry.area() + ", Việt Nam"));
            if (!entry.description().isEmpty()) data.put("description", entry.description());
            if (!entry.illustration().isEmpty()) data.put("illustration", entry.illustration());
            if (entry.osm()) data.put("osm", true);
            if (entry.hasLocation()) data.put("lat", entry.lat()).put("lon", entry.lon());
            result.add(new Place(data));
        }
        return result;
    }

    static String areaKey(String name) {
        String key = TravelCatalog.fold(name);
        return switch (key) {
            case "thua thien hue" -> "hue";
            case "ho chi minh", "thanh pho ho chi minh", "tp ho chi minh", "sai gon" -> "tp. ho chi minh";
            default -> key;
        };
    }

    static boolean matchesCategory(String category, String tags) {
        return switch (category) {
            case "Tất cả" -> true;
            case "Thắng cảnh" -> tags.contains("Thiên nhiên") || tags.contains("Biển");
            case "Địa danh", "Du lịch" -> tags.contains("Tham quan") || tags.contains("Lịch sử")
                    || tags.contains("Thiên nhiên") || tags.contains("Biển");
            default -> tags.contains(category);
        };
    }

    private boolean current() {
        return panel.isAttachedToWindow() && !host.isFinishing() && !host.isDestroyed();
    }

    private void unavailable(String message, boolean retry) {
        panel.removeAllViews();
        LinearLayout notice = host.card(panel);
        host.label(notice, message, 14, MUTED, false);
        notice.addView(host.button("Tìm trên Google Maps", PALE, BLUE, this::openSearch));
        if (retry) notice.addView(host.button("Thử lại", WHITE, BLUE, this::load));
    }

    private void openSearch() {
        String term = query.isEmpty() ? ("Tất cả".equals(category) ? "địa điểm du lịch" : category) : query;
        open("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(term + " tại " + area + ", Việt Nam"));
    }

    private void render() {
        panel.removeAllViews();
        for (Place place : places) place.images.clear();
        LinearLayout headline = new LinearLayout(host);
        headline.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout heading = host.column();
        boolean preview = !previewTitle.isEmpty() && !expanded;
        host.label(heading, preview ? previewTitle : hotel ? "Khách sạn tại " + area
                        : query.isEmpty() ? "Khám phá quanh " + area : "Kết quả tìm kiếm",
                22, INK, true);
        String caption = places.stream().noneMatch(place -> areaKey(place.area()).equals(areaKey(area)))
                ? "Kết quả ở khu vực khác" : area;
        host.label(heading, caption, 14, MUTED, false);
        headline.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        headline.addView(host.button(preview && hotel ? "Tất cả" : "Bản đồ", TravelScreen.PAGE, BLUE,
                preview && hotel ? this::allPlaces : this::openSearch));
        panel.addView(headline);
        host.space(panel, 12);
        if (preview || (offline && query.isEmpty() && !expanded)) {
            List<Place> featured = new ArrayList<>(places);
            if (offline) featured.sort(Comparator.comparing(place -> place.illustration() == null));
            carousel(panel, featured.subList(0, Math.min(8, featured.size())), hotel ? 218 : 152, hotel ? 147 : 185);
            if (preview) {
                if (!hotel) panel.addView(host.button("Xem tất cả địa điểm", TravelScreen.PAGE, BLUE, this::allPlaces));
                sourceCredit(panel);
                return;
            }
            host.space(panel, 20);
            host.label(panel, "Tất cả địa điểm", 20, INK, true);
        }
        List<Place> rated = new ArrayList<>(places);
        rated.sort(Comparator.comparingDouble(Place::rating).thenComparingInt(Place::reviews).reversed());
        if (offline) {
            LinearLayout list = host.column();
            panel.addView(list);
            TextView more = host.button("Xem thêm địa điểm", TravelScreen.PAGE, BLUE, () -> {});
            more.setOnClickListener(view -> {
                int start = pageSize;
                pageSize += 18;
                for (int i = start; i < Math.min(pageSize, places.size()); i++) offlineRow(list, places.get(i));
                view.setVisibility(pageSize < places.size() ? View.VISIBLE : View.GONE);
            });
            for (int i = 0; i < Math.min(pageSize, places.size()); i++) offlineRow(list, places.get(i));
            panel.addView(more);
            more.setVisibility(pageSize < places.size() ? View.VISIBLE : View.GONE);
            sourceCredit(panel);
            return;
        }
        if (hotel) {
            LinearLayout sort = new LinearLayout(host);
            addSort(sort, "Phù hợp nhất", false);
            addSort(sort, "Đánh giá cao", true);
            panel.addView(sort);
            host.space(panel, 16);
            for (Place place : topRated ? rated : places) {
                panel.addView(tile(place, true));
                host.space(panel, 21);
            }
            return;
        }
        carousel(panel, places, 156, 185);
        rated.removeIf(place -> place.rating() <= 0);
        if (!rated.isEmpty()) {
            host.space(panel, 23);
            LinearLayout header = new LinearLayout(host);
            header.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout title = host.column();
            host.label(title, "Được đánh giá cao", 21, INK, true);
            header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            if (rated.size() > 4) header.addView(host.button(showAll ? "Thu gọn" : "Tất cả", WHITE, BLUE,
                    () -> { showAll = !showAll; render(); }));
            panel.addView(header);
            for (int i = 0; i < Math.min(rated.size(), showAll ? rated.size() : 4); i++) rank(rated.get(i), i + 1);
        }
    }

    private void allPlaces() {
        if (openAll != null) openAll.run();
        else {
            expanded = true;
            render();
        }
    }

    private void sourceCredit(LinearLayout parent) {
        if (offline && places.stream().anyMatch(Place::osm)) osmCredit(parent);
        if (!offline) host.label(parent, "Google Maps", 12, MUTED, true);
    }

    private void carousel(LinearLayout parent, List<Place> entries, int width, int height) {
        HorizontalScrollView strip = new HorizontalScrollView(host);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout tiles = new LinearLayout(host);
        for (Place place : entries) {
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(host.dp(width), -2);
            size.setMarginEnd(host.dp(12));
            tiles.addView(tile(place, height, false), size);
        }
        strip.addView(tiles);
        parent.addView(strip);
    }

    private void osmCredit(LinearLayout parent) {
        TextView credit = host.label(parent, OSM_CREDIT, 11, MUTED, false);
        credit.setPaintFlags(credit.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        credit.setOnClickListener(view -> open(OSM_COPYRIGHT));
        credit.setFocusable(true);
    }

    private void offlineRow(LinearLayout parent, Place place) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
        row.setBackground(host.round(WHITE, 18));
        row.addView(photo(place, 60), new LinearLayout.LayoutParams(host.dp(60), host.dp(60)));
        LinearLayout copy = host.column();
        copy.setPadding(host.dp(12), 0, host.dp(8), 0);
        host.label(copy, place.title(), 16, INK, true);
        RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(place.title(),
                place.data.optString("category", category), place.area());
        String sub = hint.subtitle() + (hint.priceRange().isEmpty() ? " · " + place.area() : " · " + hint.priceRange());
        host.label(copy, sub, 13, hint.priceRange().isEmpty() ? MUTED : BLUE, !hint.priceRange().isEmpty());
        String desc = place.data.optString("description").trim();
        if (!desc.isEmpty()) {
            TextView preview = host.label(copy, desc, 12, MUTED, false);
            preview.setMaxLines(2);
            preview.setEllipsize(TextUtils.TruncateAt.END);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        host.label(row, "›", 20, BLUE, true);
        row.setFocusable(true);
        row.setOnClickListener(v -> details(place));
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        host.space(parent, 8);
    }

    private void addSort(LinearLayout row, String name, boolean rated) {
        TextView button = host.button(name, topRated == rated ? INK : WHITE, topRated == rated ? WHITE : INK,
                () -> { topRated = rated; render(); });
        button.setSelected(topRated == rated);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, -2);
        size.setMarginEnd(host.dp(8));
        row.addView(button, size);
    }

    private LinearLayout tile(Place place, boolean wide) {
        return tile(place, wide ? 173 : 185, wide);
    }

    private LinearLayout tile(Place place, int height, boolean wide) {
        LinearLayout tile = host.column();
        tile.addView(photo(place, height), new LinearLayout.LayoutParams(-1, host.dp(height)));
        credits(tile, place.data.optJSONArray("authors"), "displayName", "uri");
        host.space(tile, 6);
        TextView title = host.label(tile, place.title(), wide ? 20 : 16, INK, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        host.label(tile, offline ? place.area() : metadata(place), 13, MUTED, false);
        credits(tile, place.data.optJSONArray("attributions"), "provider", "providerUri");
        tile.setFocusable(true);
        tile.setOnClickListener(v -> details(place));
        if (wide) tile.addView(host.button("Xem giá theo ngày", WHITE, BLUE, () -> hotelPrices(place)));
        return tile;
    }

    private void rank(Place place, int position) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, host.dp(9), 0, host.dp(9));
        TextView number = host.label(row, Integer.toString(position), 22, BLUE, true);
        number.setWidth(host.dp(30));
        LinearLayout thumbnail = host.column();
        thumbnail.addView(photo(place, 61), new LinearLayout.LayoutParams(host.dp(61), host.dp(61)));
        credits(thumbnail, place.data.optJSONArray("authors"), "displayName", "uri");
        row.addView(thumbnail, new LinearLayout.LayoutParams(host.dp(67), -2));
        LinearLayout text = host.column();
        text.setPadding(host.dp(10), 0, 0, 0);
        host.label(text, place.title(), 16, INK, true);
        host.label(text, metadata(place), 13, MUTED, false);
        credits(text, place.data.optJSONArray("attributions"), "provider", "providerUri");
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        row.setFocusable(true);
        row.setOnClickListener(v -> details(place));
        panel.addView(row);
        View divider = new View(host);
        divider.setBackgroundColor(MainActivity.BORDER);
        panel.addView(divider, new LinearLayout.LayoutParams(-1, host.dp(1)));
    }

    /**
     * Chọn ảnh minh họa phù hợp theo đúng địa danh hoặc loại hình + từ khóa
     * (không gán trùng 1 ảnh tỉnh cho toàn bộ quán ăn, đền chùa, hồ nước, khách sạn).
     */
    static String resolveIllustrationKey(String title, String area, String category, String explicitIllustration) {
        if (explicitIllustration != null && !explicitIllustration.trim().isEmpty()) {
            return explicitIllustration.trim();
        }
        String t = TravelCatalog.fold(title == null ? "" : title).toLowerCase(Locale.ROOT);
        String cat = category == null ? "" : category.split("\\|", 2)[0].trim();

        // 1. Khớp chính xác theo tên địa danh nổi tiếng (chỉ khớp tên, không áp blanket theo tên tỉnh)
        if (t.contains("tra su")) return "tra_su";
        if (t.contains("chua cau")) return "chua_cau";
        if (t.contains("chua doi")) return "chua_doi";
        if (t.contains("den do")) return "den_do";
        if (t.contains("van mieu")) return "van_mieu";
        if (t.contains("ba dinh") || t.contains("lang bac") || t.contains("lang chu tich")) return "ba_dinh";
        if (t.contains("hoan kiem")) return "ho_hoan_kiem";
        if (t.contains("ho tay")) return "ho_tay";
        if (t.contains("thang long")) return "thang_long";
        if (t.contains("nha hat lon")) return "nha_hat_lon";
        if (t.contains("dinh doc lap")) return "dinh_doc_lap";
        if (t.contains("ben thanh")) return "ben_thanh";
        if (t.contains("dong xuan")) return "dong_xuan";
        if (t.contains("dong ba")) return "dong_ba";
        if (t.contains("cho da lat")) return "cho_da_lat";
        if (t.contains("ga da lat")) return "ga_da_lat";
        if (t.contains("cai rang")) return "cai_rang";
        if (t.contains("ao ba om")) return "ao_ba_om";
        if (t.contains("bai sau")) return "bai_sau";
        if (t.contains("my khe")) return "my_khe";
        if (t.contains("ha long")) return "vinh_ha_long";
        if (t.contains("vinh hy")) return "vinh_vinh_hy";
        if (t.contains("ganh da dia")) return "ganh_da_dia";
        if (t.contains("doi cat")) return "doi_cat_mui_ne";
        if (t.contains("ban gioc")) return "cao_bang";
        if (t.contains("ma pi leng")) return "ha_giang";
        if (t.contains("mu cang chai")) return "mu_cang_chai";
        if (t.contains("phong nha") || t.contains("ke bang")) return "phong_nha";
        if (t.contains("cat tien")) return "cat_tien";
        if (t.contains("tram chim")) return "tram_chim";
        if (t.contains("u minh")) return "u_minh_thuong";
        if (t.contains("xuan thuy")) return "xuan_thuy";
        if (t.contains("mui ca mau")) return "mui_ca_mau";
        if (t.contains("suoi tien")) return "suoi_tien";
        if (t.contains("ca phe giang")) return "ca_phe_giang";
        if (t.contains("metropole")) return "metropole";

        // 2. Chọn theo đúng loại hình & từ khóa theo ranh giới từ (tránh khớp nhầm như "mộc" -> "ốc")
        String padded = " " + t + " ";
        int hash = Math.abs((title == null ? "" : title).hashCode());
        if ("Cà phê".equals(cat) || containsAny(padded, " cafe ", " ca phe ", " coffee ", " tra sua ", " tea ", " bakery ", " tiem banh ")) {
            String[] cafePool = {"coffee", "ca_phe_giang"};
            return cafePool[hash % cafePool.length];
        }
        if ("Chỗ ở".equals(cat) || containsAny(padded, " hotel ", " khach san ", " homestay ", " resort ", " nha nghi ", " villa ", " hostel ")) {
            String[] stayPool = {"hotel_room", "metropole", "intercontinental_nha_trang", "intercontinental_hanoi"};
            return stayPool[hash % stayPool.length];
        }
        if ("Ăn uống".equals(cat) || containsAny(padded, " bun ", " pho ", " com ", " mi ", " hu tieu ", " banh ", " lau ", " nuong ", " hai san ", " quan an ", " nha hang ", " oc ")) {
            return "food";
        }
        if (containsAny(padded, " mieu ", " chua ", " den ", " dinh ", " nha tho ", " thap ", " thanh co ", " bao tang ", " di tich ") || "Lịch sử".equals(cat)) {
            String[] heritagePool = {"chua_doi", "den_do", "van_mieu", "chua_cau", "thang_long", "thanh_co_quang_tri"};
            return heritagePool[hash % heritagePool.length];
        }
        if (containsAny(padded, " ho ", " ao ", " dam ", " thac ", " suoi ", " song ")) {
            String[] waterPool = {"ho_hoa_binh", "ao_ba_om", "ho_hoan_kiem", "ho_tay", "cao_bang"};
            return waterPool[hash % waterPool.length];
        }
        if (containsAny(padded, " bien ", " bai ", " dao ", " vinh ", " mui ", " ganh ") || "Biển".equals(cat)) {
            String[] beachPool = {"my_khe", "bai_sau", "vinh_vinh_hy", "vinh_ha_long", "ganh_da_dia"};
            return beachPool[hash % beachPool.length];
        }
        if (containsAny(padded, " cho ", " sieu thi ", " trung tam thuong mai ", " plaza ", " mall ", " mart ") || "Mua sắm".equals(cat)) {
            String[] marketPool = {"ben_thanh", "dong_xuan", "dong_ba", "cho_da_lat", "cai_rang"};
            return marketPool[hash % marketPool.length];
        }
        if (containsAny(padded, " rung ", " vuon ", " nui ", " doi ", " canh dong ", " cong vien ", " hang ", " dong ") || "Thiên nhiên".equals(cat) || "Thắng cảnh".equals(cat)) {
            String[] naturePool = {"cat_tien", "tram_chim", "mu_cang_chai", "xuan_thuy", "u_minh_thuong", "phong_nha"};
            return naturePool[hash % naturePool.length];
        }
        if ("Giải trí".equals(cat)) {
            String[] funPool = {"suoi_tien", "nha_hat_lon", "ho_hoan_kiem"};
            return funPool[hash % funPool.length];
        }
        String[] generalPool = {"chua_cau", "nha_hat_lon", "ho_hoan_kiem", "dinh_doc_lap", "ga_da_lat", "cai_rang"};
        return generalPool[hash % generalPool.length];
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }

    private ExplorePhoto lookupSmartIllustration(Place place) {
        String key = resolveIllustrationKey(place.title(), place.area(),
                place.data.optString("category", category), place.data.optString("illustration"));
        return ExplorePhoto.lookup(key);
    }

    private View photo(Place place, int height) {
        FrameLayout frame = new FrameLayout(host);
        frame.setBackground(host.round(PALE, height < 70 ? 14 : 21));
        frame.setClipToOutline(true);
        ImageView photo = new ImageView(host);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        if (place.photo != null) {
            photo.setImageBitmap(place.photo);
            return frame;
        }
        ExplorePhoto exact = place.illustration();
        ExplorePhoto cover = exact != null ? exact : lookupSmartIllustration(place);
        if (cover == null) cover = ExplorePhoto.lookup(categoryContent(place).cover());
        if (cover != null) ExplorePhoto.bind(photo, cover.image());
        TextView note = new TextView(host);
        if (exact == null) {
            note.setText(height < 70 ? "Minh họa" : "Ảnh minh họa");
            note.setContentDescription("Ảnh minh họa theo hạng mục");
            note.setTextSize(height < 70 ? 9 : 11);
            note.setTextColor(android.graphics.Color.WHITE);
            note.setBackground(host.round(0xD9102746, 8));
            note.setPadding(host.dp(4), host.dp(2), host.dp(4), host.dp(2));
            FrameLayout.LayoutParams badge = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
            badge.setMargins(host.dp(3), 0, host.dp(3), host.dp(3));
            frame.addView(note, badge);
        }
        if (!place.data.optString("photoUrl").isEmpty()) place.images.add(bitmap -> {
            photo.setImageBitmap(bitmap);
            note.setVisibility(View.GONE);
        });

        CommonsPhotoService.loadCached(host, place.title(), place.area(), cached -> {
            if (cached != null) {
                place.photo = cached.bitmap();
                photo.setImageBitmap(cached.bitmap());
                note.setVisibility(View.GONE);
            } else if (exact == null && (!place.osm() || TravelCloud.available(host))) {
                CommonsPhotoService.find(host, place.title(), place.area(), found -> {
                    if (found != null && found.bitmap() != null) {
                        place.photo = found.bitmap();
                        photo.setImageBitmap(found.bitmap());
                        note.setVisibility(View.GONE);
                    }
                });
            }
        });
        return frame;
    }

    private String metadata(Place place) {
        if (offline || !place.data.optString("category").isEmpty()) return place.data.optString("category").replace("|", " · ");
        List<String> parts = new ArrayList<>();
        if (place.rating() > 0) parts.add(String.format(VI, "★ %.1f/5", place.rating()));
        if (place.reviews() > 0) parts.add(NumberFormat.getIntegerInstance(VI).format(place.reviews()) + " đánh giá");
        String price = price(place.data);
        if (!price.isEmpty() && !hotel) parts.add(price);
        return parts.isEmpty() ? area : String.join(" · ", parts);
    }

    private static String price(JSONObject place) {
        JSONObject range = place.optJSONObject("priceRange");
        if (range != null) {
            String low = money(range.optJSONObject("startPrice"));
            String high = money(range.optJSONObject("endPrice"));
            if (!low.isEmpty() && !high.isEmpty()) return low.equals(high) ? low : low + " – " + high;
            if (!low.isEmpty()) return "Từ " + low;
            if (!high.isEmpty()) return "Đến " + high;
        }
        return switch (place.optString("priceLevel")) {
            case "PRICE_LEVEL_FREE" -> "Miễn phí";
            case "PRICE_LEVEL_INEXPENSIVE" -> "Giá thấp";
            case "PRICE_LEVEL_MODERATE" -> "Giá vừa";
            case "PRICE_LEVEL_EXPENSIVE" -> "Giá cao";
            case "PRICE_LEVEL_VERY_EXPENSIVE" -> "Giá rất cao";
            default -> "";
        };
    }

    private static String money(JSONObject amount) {
        if (amount == null) return "";
        try {
            NumberFormat format = NumberFormat.getCurrencyInstance(VI);
            Currency currency = Currency.getInstance(amount.getString("currencyCode"));
            format.setCurrency(currency);
            int fraction = Math.max(0, currency.getDefaultFractionDigits());
            format.setMinimumFractionDigits(fraction);
            format.setMaximumFractionDigits(fraction);
            return format.format(new BigDecimal(amount.optString("units", "0"))
                    .add(BigDecimal.valueOf(amount.optLong("nanos"), 9)));
        } catch (Exception ignored) { return ""; }
    }

    private void details(Place place) {
        Dialog dialog = new Dialog(host, TravelAppearance.isDark(host) ? R.style.AppTheme_Dark : R.style.AppTheme);
        LinearLayout root = host.column();
        root.setBackgroundColor(TravelScreen.WHITE);
        ScrollView scroll = new ScrollView(host);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout story = host.column();
        scroll.addView(story);

        FrameLayout cover = new FrameLayout(host);
        View image = photo(place, 272);
        image.setClipToOutline(false);
        cover.addView(image, new FrameLayout.LayoutParams(-1, -1));
        story.addView(cover, new LinearLayout.LayoutParams(-1, host.dp(272)));
        TextView back = host.button("←", WHITE, INK, dialog::dismiss);
        back.setContentDescription("Quay lại");
        placeControl(cover, back, Gravity.START);
        SharedPreferences store = host.getSharedPreferences("travel-vn", Context.MODE_PRIVATE);
        String bookmarkKey = "bookmark:" + place.area() + ":" + place.title();
        TextView bookmark = host.button("☆", WHITE, INK, () -> {});
        bookmark.setOnClickListener(view -> {
            store.edit().putBoolean(bookmarkKey, !store.getBoolean(bookmarkKey, false)).apply();
            updateBookmark(bookmark, store.getBoolean(bookmarkKey, false));
        });
        updateBookmark(bookmark, store.getBoolean(bookmarkKey, false));
        placeControl(cover, bookmark, Gravity.END);

        LinearLayout detail = host.column();
        detail.setPadding(host.dp(18), host.dp(18), host.dp(18), host.dp(24));
        story.addView(detail);
        TextView eyebrow = host.label(detail, categoryLabel(place).toUpperCase(VI)
                + " · " + place.area().toUpperCase(VI), 12, BLUE, true);
        eyebrow.setLetterSpacing(.08f);
        host.space(detail, 5);
        host.label(detail, place.title(), 29, INK, true);
        String address = place.data.optString("address");
        if (!address.isEmpty()) host.label(detail, address, 14, MUTED, false);
        if (place.rating() > 0) host.label(detail, metadata(place), 14, INK, true);
        RegionalGuide.PlaceHint placeHint = RegionalGuide.describePlace(place.title(),
                place.data.optString("category", category), place.area());
        if (offline && !placeHint.priceRange().isEmpty()) {
            host.space(detail, 6);
            host.label(detail, placeHint.subtitle() + " · Giá tham khảo: " + placeHint.priceRange(), 14, BLUE, true);
        }
        String description = place.data.optString("description").trim();
        CategoryContent categoryInfo = categoryContent(place);
        if (description.isEmpty()) {
            String typeText = offline ? placeHint.subtitle() : categoryInfo.type();
            description = place.title() + " là " + typeText.toLowerCase(VI)
                    + " tại " + place.area()
                    + (placeHint.priceRange().isEmpty() ? "" : " (giá tham khảo " + placeHint.priceRange() + ")")
                    + ". " + categoryInfo.tip();
        }
        host.space(detail, 23);
        host.label(detail, "Giới thiệu", 20, INK, true);
        host.space(detail, 7);
        TextView intro = host.label(detail, description, 15, INK, false);
        intro.setLineSpacing(host.dp(3), 1);

        // Thẻ thông tin nhanh (giờ mở cửa, giá tham khảo, thời lượng, khoảng cách, mẹo tham quan)
        addQuickFactsCard(detail, place, placeHint, description, categoryInfo);

        // Khu vực thư viện ảnh thực tế (nạp nhiều ảnh Wikimedia Commons theo địa điểm)
        LinearLayout galleryBox = host.column();
        galleryBox.setVisibility(View.GONE);
        detail.addView(galleryBox);

        ExplorePhoto illustration = place.illustration();
        ExplorePhoto resolvedCredit = illustration != null ? illustration : lookupSmartIllustration(place);
        ExplorePhoto credit = resolvedCredit != null ? resolvedCredit : ExplorePhoto.lookup(categoryInfo.cover());
        TextView[] illustrativeCredit = {null};
        TextView[] commonsAction = {null};
        if (place.photo == null && credit != null) {
            TextView source = host.button((illustration == null ? "Ảnh minh họa" : "Ảnh")
                    + " · " + credit.author() + " · " + credit.license(), WHITE, BLUE, () -> open(credit.url()));
            illustrativeCredit[0] = source;
            detail.addView(source);
            if (!place.data.optString("photoUrl").isEmpty()) place.images.add(bitmap -> source.setVisibility(View.GONE));
        }
        if (place.photo == null && place.data.optString("photoUrl").isEmpty()) {
            TextView commons = host.button("Đang kiểm tra ảnh đã lưu…", PALE, BLUE, () -> {});
            commons.setEnabled(false);
            commonsAction[0] = commons;
            commons.setOnClickListener(v -> {
                commons.setEnabled(false);
                commons.setText("Đang tìm ảnh…");
                CommonsPhotoService.find(host, place.title(), place.area(), found -> {
                    if (!dialog.isShowing()) return;
                    if (found == null) {
                        commons.setEnabled(true);
                        commons.setText("Chưa tìm thấy ảnh phù hợp · Thử lại");
                    } else showCommonsPhoto(place, cover, commons, illustrativeCredit[0], found);
                });
            });
            detail.addView(commons);
            host.label(detail, "Ảnh được tìm khi có mạng, kiểm tra giấy phép mở và lưu bộ nhớ đệm trên thiết bị để xem lại.",
                    12, MUTED, false);
        }
        credits(detail, place.data.optJSONArray("authors"), "displayName", "uri");
        if (place.osm()) osmCredit(detail);
        else if (!offline) host.label(detail, "Google Maps", 12, MUTED, true);
        String phone = place.data.optString("phone");
        if (!phone.isEmpty()) host.label(detail, "Điện thoại: " + phone, 14, INK, false);
        JSONArray hours = place.data.optJSONArray("hours");
        if (hours != null && hours.length() > 0) {
            host.space(detail, 10);
            host.label(detail, "Giờ mở cửa thường lệ", 14, INK, true);
            for (int i = 0; i < hours.length(); i++) host.label(detail, hours.optString(i), 13, MUTED, false);
        }
        credits(detail, place.data.optJSONArray("attributions"), "provider", "providerUri");
        String website = place.data.optString("website");
        if (!website.isEmpty()) detail.addView(host.button("Trang web", WHITE, BLUE, () -> open(website)));
        if (hotel || place.data.optString("category").contains("Chỗ ở")) detail.addView(host.button(offline ? "Tra giá phòng trên Google" : "Xem giá theo ngày",
                PALE, BLUE, () -> hotelPrices(place)));
        detail.addView(host.button("Mở bản đồ", WHITE, BLUE, () -> open(place.data.optString("url"))));
        host.space(detail, 22);
        host.label(detail, "Đánh giá", 20, INK, true);
        host.space(detail, 5);
        TextView review = host.label(detail, "", 14, MUTED, false);
        String reviewKey = "reviews:" + TravelCloud.session(host).optString("uid");
        String reviewPlace = place.title() + " · " + place.area();
        updateReview(review, store, reviewKey, reviewPlace);
        detail.addView(host.button("Viết đánh giá", PALE, INK, () -> writeReview(review, store, reviewKey, reviewPlace)));
        LinearLayout footer = host.column();
        footer.setBackgroundColor(WHITE);
        footer.setElevation(host.dp(4));
        footer.setPadding(host.dp(18), host.dp(9), host.dp(18), host.dp(10));
        footer.addView(host.button("Thêm vào chuyến", INK, WHITE, () -> {
            dialog.dismiss();
            double lat = place.hasLocation() ? place.data.optDouble("lat", Double.NaN) : Double.NaN;
            double lon = place.hasLocation() ? place.data.optDouble("lon", Double.NaN) : Double.NaN;
            if (host instanceof MainActivity main) {
                main.addPlaceToTrip(place.title(), place.area(), lat, lon);
            } else {
                Intent add = new Intent(host, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra("addPlace", place.title())
                        .putExtra("placeArea", place.area());
                if (!Double.isNaN(lat) && !Double.isNaN(lon)) add.putExtra("placeLat", lat).putExtra("placeLon", lon);
                host.startActivity(add);
            }
        }));
        root.addView(footer);
        dialog.setContentView(root);
        dialog.show();
        if (Build.VERSION.SDK_INT >= 30) {
            dialog.getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
            root.requestApplyInsets();
        }
        if (commonsAction[0] != null) {
            CommonsPhotoService.loadCached(host, place.title(), place.area(), cached -> {
                if (!dialog.isShowing()) return;
                TextView action = commonsAction[0];
                if (cached != null) showCommonsPhoto(place, cover, action, illustrativeCredit[0], cached);
                else {
                    action.setEnabled(true);
                    action.setText("Tìm ảnh địa điểm miễn phí");
                }
            });
        }
        // Tự động nạp bộ sưu tập ảnh thực tế (tối đa 4 ảnh) để xem nhiều góc của địa điểm
        CommonsPhotoService.findGallery(host, place.title(), place.area(), 4, photos -> {
            if (!dialog.isShowing() || photos == null || photos.isEmpty()) return;
            CommonsPhotoService.Photo primary = photos.get(0);
            if (primary != null && primary.bitmap() != null) {
                if (commonsAction[0] != null) {
                    showCommonsPhoto(place, cover, commonsAction[0], illustrativeCredit[0], primary);
                } else {
                    place.photo = primary.bitmap();
                    ImageView hero = new ImageView(host);
                    hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    hero.setImageBitmap(primary.bitmap());
                    cover.removeViewAt(0);
                    cover.addView(hero, 0, new FrameLayout.LayoutParams(-1, -1));
                    if (illustrativeCredit[0] != null) illustrativeCredit[0].setVisibility(View.GONE);
                }
            }
            if (photos.size() >= 1) {
                renderPhotoGallery(galleryBox, place.title(), photos);
            }
        });
        new Thread(() -> {
            try {
                List<Place> allNearby = readOffline(place.area(), "Tất cả", "");
                allNearby.removeIf(other -> TravelCatalog.fold(other.title()).equals(TravelCatalog.fold(place.title())));
                if (place.hasLocation()) {
                    allNearby.removeIf(other -> !other.hasLocation());
                    allNearby.sort(Comparator.comparingDouble(other -> distance(place, other)));
                }
                List<Place> nearFood = new ArrayList<>();
                List<Place> nearStays = new ArrayList<>();
                List<Place> nearSpots = new ArrayList<>();
                for (Place other : allNearby) {
                    String cat = other.data.optString("category");
                    boolean close = !place.hasLocation() || distance(place, other) <= 8000;
                    if (cat.contains("Ăn uống") || cat.contains("Cà phê")) {
                        if (nearFood.size() < 6 && (close || nearFood.size() < 3)) nearFood.add(other);
                    } else if (cat.contains("Chỗ ở")) {
                        if (nearStays.size() < 6 && (close || nearStays.size() < 3)) nearStays.add(other);
                    } else {
                        if (nearSpots.size() < 6 && (close || nearSpots.size() < 3)) nearSpots.add(other);
                    }
                }
                RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(place.area());
                host.runOnUiThread(() -> {
                    if (!dialog.isShowing()) return;
                    addRegionalSpecialties(detail, place.area(), areaGuide);
                    if (!nearFood.isEmpty()) addNearbyStrip(detail, "🍽️ Quán ăn & cà phê gần đây", place, dialog, nearFood, "");
                    addNearbyStays(detail, place, dialog, nearStays, areaGuide.stay());
                    if (!nearSpots.isEmpty()) addNearbyStrip(detail,
                            place.hasLocation() ? "📍 Điểm tham quan gần đây" : "📍 Cùng khu vực", place, dialog, nearSpots, "");
                });
            } catch (IOException | JSONException | NumberFormatException ignored) {
                // The main place remains available if the local suggestions cannot be loaded.
            }
        }, "travel-nearby-places").start();
    }

    private void addQuickFactsCard(LinearLayout detail, Place place, RegionalGuide.PlaceHint hint,
                                   String description, CategoryContent categoryInfo) {
        String cat = categoryLabel(place);
        String t = TravelCatalog.fold(place.title()).toLowerCase(Locale.ROOT);

        String openHours = switch (cat) {
            case "Ăn uống" -> t.contains("dem") ? "17:00 – 23:30 (tham khảo)" : "06:30 – 21:30 (tham khảo)";
            case "Cà phê" -> "07:00 – 22:00 (tham khảo)";
            case "Chỗ ở" -> "Nhận phòng 14:00 · Trả phòng 12:00";
            case "Mua sắm" -> t.contains("dem") ? "17:30 – 23:00 (tham khảo)" : "07:30 – 21:00 (tham khảo)";
            case "Biển" -> "Mở tự do cả ngày (đẹp nhất 06:00–09:00 & 15:30–18:00)";
            default -> "07:00 – 17:30 (tham khảo)";
        };
        JSONArray realHours = place.data.optJSONArray("hours");
        if (realHours != null && realHours.length() > 0) {
            openHours = realHours.optString(0, openHours);
        }

        String duration = switch (cat) {
            case "Ăn uống", "Cà phê" -> "45 phút – 1,5 giờ";
            case "Chỗ ở" -> "1 – 3 đêm";
            case "Mua sắm" -> "1 – 2 giờ";
            case "Biển", "Thiên nhiên", "Thắng cảnh", "Giải trí" -> "2 – 4 giờ";
            default -> "1,5 – 3 giờ";
        };

        String cost = hint != null ? hint.priceRange() : "";
        if (cost.isEmpty() && description != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((~?[^()]{3,32}(?:k|đ|₫|VND|miễn phí)[^()]*)\\)",
                    java.util.regex.Pattern.CASE_INSENSITIVE).matcher(description);
            if (m.find()) cost = m.group(1).trim();
        }
        if (cost.isEmpty()) {
            cost = switch (cat) {
                case "Ăn uống" -> "~35k – 120k ₫ / người";
                case "Cà phê" -> "~25k – 65k ₫ / đồ uống";
                case "Chỗ ở" -> "~350k – 1.500k ₫ / đêm";
                case "Biển" -> "Miễn phí tham quan (gửi xe/dịch vụ riêng)";
                default -> "Miễn phí hoặc ~30k – 150k ₫ / vé";
            };
        }

        String locationLine = place.area() + ", Việt Nam";
        if (place.hasLocation()) {
            double lat = place.data.optDouble("lat", Double.NaN);
            double lon = place.data.optDouble("lon", Double.NaN);
            PlaceIndex.Coords center = PlaceIndex.areaCenter(host.getApplicationContext(), place.area());
            if (center != null && !Double.isNaN(lat) && !Double.isNaN(lon)) {
                double distKm = haversineKm(lat, lon, center.lat(), center.lon());
                if (distKm < 0.2) locationLine = "Ngay trung tâm " + place.area();
                else locationLine = String.format(VI, "Cách trung tâm %s khoảng %.1f km", place.area(), distKm);
            }
        }

        String tip = switch (cat) {
            case "Thiên nhiên", "Thắng cảnh" -> "Nên đi sáng sớm hoặc chiều mát để có ánh sáng đẹp, mang giày đi bộ và kiểm tra thời tiết trước.";
            case "Lịch sử" -> "Nên mặc trang phục lịch sự khi vào đền/chùa/di tích và kiểm tra giờ nghỉ trưa.";
            case "Biển" -> "Mang kem chống nắng, kính mát và xem trước dự báo gió/mưa.";
            case "Ăn uống" -> "Nên hỏi giá trước với món hải sản/đặc sản theo thời giá và đi sớm tránh giờ cao điểm.";
            case "Cà phê" -> "Phù hợp nghỉ chân giữa các chặng tham quan trong ngày.";
            default -> categoryInfo.tip();
        };

        host.space(detail, 16);
        LinearLayout card = host.column();
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        android.graphics.drawable.GradientDrawable bg = host.round(TravelScreen.PAGE, 18);
        bg.setStroke(host.dp(1), TravelScreen.BORDER);
        card.setBackground(bg);

        host.label(card, "ℹ️ Thông tin tham khảo", 15, TravelScreen.INK, true);
        host.space(card, 8);
        addFactRow(card, "🕒 Giờ mở cửa", openHours);
        addFactRow(card, "💰 Chi phí / Vé", cost);
        addFactRow(card, "⏱️ Thời lượng", duration);
        addFactRow(card, "📍 Vị trí", locationLine);
        host.space(card, 4);
        TextView tipView = host.label(card, "💡 Mẹo: " + tip, 13, TravelScreen.MUTED, false);
        tipView.setLineSpacing(host.dp(2), 1f);
        detail.addView(card, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addFactRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, host.dp(3), 0, host.dp(3));
        TextView k = host.label(row, label, 13, TravelScreen.MUTED, true);
        k.setLayoutParams(new LinearLayout.LayoutParams(host.dp(116), -2));
        TextView v = host.label(row, value, 13, TravelScreen.INK, false);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row);
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private void renderPhotoGallery(LinearLayout galleryBox, String placeTitle, List<CommonsPhotoService.Photo> photos) {
        galleryBox.removeAllViews();
        host.space(galleryBox, 18);
        host.label(galleryBox, "📸 Hình ảnh thực tế (" + photos.size() + ")", 18, TravelScreen.INK, true);
        host.label(galleryBox, "Chạm vào ảnh để xem lớn kèm nguồn Wikimedia Commons", 12, TravelScreen.MUTED, false);
        host.space(galleryBox, 8);

        HorizontalScrollView scroll = new HorizontalScrollView(host);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(host);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < photos.size(); i++) {
            CommonsPhotoService.Photo item = photos.get(i);
            if (item == null || item.bitmap() == null) continue;
            FrameLayout card = new FrameLayout(host);
            card.setBackground(host.round(TravelScreen.PALE, 16));
            card.setClipToOutline(true);
            ImageView iv = new ImageView(host);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(item.bitmap());
            iv.setContentDescription("Ảnh " + (i + 1) + " của " + placeTitle);
            card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            card.setOnClickListener(v -> showPhotoFullscreen(placeTitle, item));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(host.dp(186), host.dp(126));
            if (i < photos.size() - 1) lp.setMarginEnd(host.dp(10));
            strip.addView(card, lp);
        }
        scroll.addView(strip);
        galleryBox.addView(scroll);
        galleryBox.setVisibility(View.VISIBLE);
    }

    private void showPhotoFullscreen(String placeTitle, CommonsPhotoService.Photo item) {
        LinearLayout box = host.column();
        box.setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(8));
        ImageView preview = new ImageView(host);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setImageBitmap(item.bitmap());
        box.addView(preview, new LinearLayout.LayoutParams(-1, host.dp(300)));
        host.space(box, 8);
        String author = item.author().isEmpty() ? "Wikimedia Commons" : item.author();
        String license = item.license().isEmpty() ? "Giấy phép mở" : item.license();
        host.label(box, "Tác giả: " + author + " · " + license, 12, TravelScreen.MUTED, false);
        AlertDialog.Builder dlg = new AlertDialog.Builder(host)
                .setTitle(placeTitle)
                .setView(box)
                .setNegativeButton("Đóng", null);
        if (!item.pageUrl().isEmpty()) {
            dlg.setPositiveButton("Xem nguồn ảnh ↗", (d, w) -> open(item.pageUrl()));
        }
        dlg.show();
    }

    private void showCommonsPhoto(Place place, FrameLayout cover, TextView action, TextView illustrativeCredit,
                                  CommonsPhotoService.Photo result) {
        place.photo = result.bitmap();
        if (illustrativeCredit != null) illustrativeCredit.setVisibility(View.GONE);
        for (int i = 0; i < cover.getChildCount(); i++) {
            View child = cover.getChildAt(i);
            if (child instanceof FrameLayout frame) {
                for (int j = 0; j < frame.getChildCount(); j++) {
                    View image = frame.getChildAt(j);
                    if (image instanceof ImageView imageView) {
                        imageView.setImageBitmap(result.bitmap());
                    } else if (image instanceof TextView badge
                            && ("Ảnh minh họa".contentEquals(badge.getText()) || "Minh họa".contentEquals(badge.getText()))) {
                        badge.setVisibility(View.GONE);
                    }
                }
                break;
            }
        }
        String attribution = "Ảnh: " + (result.title().isEmpty() ? place.title() : result.title())
                + " · " + (result.author().isEmpty() ? "tác giả Wikimedia Commons" : result.author())
                + " · " + result.license();
        action.setText(attribution);
        action.setEnabled(true);
        action.setOnClickListener(v -> open(result.pageUrl()));
        action.setBackground(host.round(WHITE, 12));
    }

    private void placeControl(FrameLayout cover, TextView button, int gravity) {
        button.setTextSize(22);
        FrameLayout.LayoutParams size = new FrameLayout.LayoutParams(host.dp(48), host.dp(48), Gravity.TOP | gravity);
        size.setMargins(host.dp(12), host.dp(11), host.dp(12), 0);
        cover.addView(button, size);
    }

    private void updateBookmark(TextView button, boolean saved) {
        button.setText(saved ? "★" : "☆");
        button.setContentDescription(saved ? "Bỏ lưu địa điểm" : "Lưu địa điểm");
        button.setSelected(saved);
    }

    private JSONArray reviews(SharedPreferences store, String key) {
        JSONArray databaseValue = new TripRepository(host).loadAuxArray(key);
        if (databaseValue != null) return databaseValue;
        try { return new JSONArray(store.getString(key, "[]")); }
        catch (JSONException error) { return new JSONArray(); }
    }

    private void updateReview(TextView review, SharedPreferences store, String key, String name) {
        JSONArray values = reviews(store, key);
        String prefix = name + "\n";
        for (int i = values.length() - 1; i >= 0; i--) {
            String value = values.optString(i);
            if (!value.startsWith(prefix)) continue;
            review.setText("Đánh giá của bạn · Lưu trên thiết bị\n" + value.substring(prefix.length()));
            return;
        }
        review.setText("Bạn chưa viết đánh giá cho địa điểm này.");
    }

    private void writeReview(TextView review, SharedPreferences store, String key, String name) {
        LinearLayout editor = host.column();
        editor.setPadding(host.dp(18), 0, host.dp(18), 0);
        EditText input = host.field(editor, "Cảm nhận của bạn", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setSingleLine(false);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("Đánh giá riêng tư").setView(editor)
                .setNegativeButton("Hủy", null).setPositiveButton("Lưu", null).create();
        dialog.setOnShowListener(event -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) { input.setError("Nhập cảm nhận của bạn"); return; }
            JSONArray updated = reviews(store, key).put(name + "\n" + text);
            if (!store.edit().putString(key, updated.toString()).commit()) {
                input.setError("Chưa lưu được đánh giá");
                return;
            }
            new TripRepository(host).saveAuxArray(key, updated);
            updateReview(review, store, key, name);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void addRegionalSpecialties(LinearLayout detail, String areaName, RegionalGuide.AreaGuide guide) {
        if (guide == null || guide.specialties().isEmpty()) return;
        host.space(detail, 23);
        host.label(detail, "🍜 Đặc sản " + areaName + " & giá tham khảo", 19, INK, true);
        host.space(detail, 8);
        for (RegionalGuide.Specialty spec : guide.specialties()) {
            LinearLayout card = host.column();
            card.setPadding(host.dp(13), host.dp(10), host.dp(13), host.dp(10));
            card.setBackground(host.round(TravelScreen.PAGE, 16));
            LinearLayout top = new LinearLayout(host);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView titleView = host.label(top, spec.name(), 15, INK, true);
            titleView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView priceBadge = new TextView(host);
            priceBadge.setText(spec.price());
            priceBadge.setTextSize(11);
            priceBadge.setTextColor(0xFF086644);
            priceBadge.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            priceBadge.setBackground(host.round(TravelAppearance.greenTint(host), 10));
            priceBadge.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
            top.addView(priceBadge);
            card.addView(top);
            host.label(card, spec.note(), 13, MUTED, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = host.dp(8);
            detail.addView(card, lp);
        }
    }

    private void addNearbyStays(LinearLayout detail, Place current, Dialog dialog,
                                List<Place> stays, RegionalGuide.StayEstimate estimate) {
        host.space(detail, 22);
        host.label(detail, "🏨 Khách sạn & nhà nghỉ gần đây", 19, INK, true);
        host.space(detail, 6);
        LinearLayout priceInfo = host.column();
        priceInfo.setPadding(host.dp(13), host.dp(10), host.dp(13), host.dp(10));
        priceInfo.setBackground(host.round(TravelAppearance.warmTint(host), 16));
        host.label(priceInfo, "Nhà nghỉ / Homestay:  " + estimate.budgetRange(), 13, INK, true);
        host.label(priceInfo, "Khách sạn 3–4★:  " + estimate.hotelRange(), 13, INK, true);
        host.label(priceInfo, estimate.areaTip(), 12, MUTED, false);
        detail.addView(priceInfo, new LinearLayout.LayoutParams(-1, -2));
        if (!stays.isEmpty()) {
            host.space(detail, 10);
            addNearbyStrip(detail, "", current, dialog, stays, estimate.budgetRange());
        }
    }

    private void addNearbyStrip(LinearLayout detail, String heading, Place current, Dialog dialog,
                                List<Place> nearby, String priceHint) {
        if (!heading.isEmpty()) {
            host.space(detail, 22);
            host.label(detail, heading, 19, INK, true);
            host.space(detail, 9);
        }
        HorizontalScrollView strip = new HorizontalScrollView(host);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout cards = new LinearLayout(host);
        for (Place place : nearby.subList(0, Math.min(6, nearby.size()))) {
            LinearLayout tile = tile(place, 106, false);
            if (current.hasLocation() && place.hasLocation()) {
                host.label(tile, String.format(VI, "Cách %.1f km", distance(current, place) / 1000), 12, BLUE, true);
            }
            if (!priceHint.isEmpty()) host.label(tile, priceHint, 11, MUTED, false);
            tile.setOnClickListener(view -> { dialog.dismiss(); details(place); });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(host.dp(152), -2);
            size.setMarginEnd(host.dp(10));
            cards.addView(tile, size);
        }
        strip.addView(cards);
        detail.addView(strip);
    }

    private static double distance(Place a, Place b) {
        float[] distance = new float[1];
        Location.distanceBetween(a.data.optDouble("lat"), a.data.optDouble("lon"),
                b.data.optDouble("lat"), b.data.optDouble("lon"), distance);
        return distance[0];
    }

    private void credits(LinearLayout parent, JSONArray items, String name, String uri) {
        if (items == null) return;
        for (int i = 0; i < items.length(); i++) {
            JSONObject credit = items.optJSONObject(i);
            if (credit == null || credit.optString(name).trim().isEmpty()) continue;
            String url = credit.optString(uri);
            TextView text = host.label(parent, credit.optString(name), 11, MUTED, false);
            if (url.startsWith("https://")) {
                text.setPaintFlags(text.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                text.setFocusable(true);
                text.setOnClickListener(v -> open(url));
            }
        }
    }

    private void hotelPrices(Place place) {
        open("https://www.google.com/travel/hotels?q=" + Uri.encode(place.title() + " " + place.area() + ", Việt Nam"));
    }

    private void open(String address) {
        if (!address.startsWith("https://")) return;
        try { host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address))); }
        catch (ActivityNotFoundException error) {
            Toast.makeText(host, "Thiết bị chưa có ứng dụng để mở liên kết.", Toast.LENGTH_SHORT).show();
        }
    }
}

