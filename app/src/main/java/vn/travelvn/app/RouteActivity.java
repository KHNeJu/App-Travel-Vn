package vn.travelvn.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RouteActivity extends Activity {
    private static final int LOCATION_PERMISSION_REQUEST = 71;
    static int INK = 0xFF102746;
    static int BLUE = 0xFF265FC4;
    static int MUTED = 0xFF52647E;
    static int PALE = 0xFFEAF1FF;
    static int PAGE = 0xFFF5F7FC;
    static int BORDER = 0xFFE2E8F2;
    static int WHITE = Color.WHITE;
    private static final String LOCAL = "travelvn.local";
    private static final String MAP_PAGE = "https://" + LOCAL + "/route/index.html";
    private JSONArray days;
    private String destination;
    private String tripId = "";
    private double centerLat = Double.NaN;
    private double centerLon = Double.NaN;
    private int day;
    private int selectedStop = -1;
    private boolean loaded;
    private boolean compact;
    private WebView map;
    private LinearLayout tabs;
    private LinearLayout stops;
    private ScrollView stopList;
    private TextView optimizeBtn;
    private TextView detailedMode;
    private TextView compactMode;
    private TextView locationButton;
    private TextView summary;
    private TextView directions;
    private final List<LinearLayout> stopCards = new ArrayList<>();
    private final List<Integer> stopNumbers = new ArrayList<>();
    private double userLat = Double.NaN;
    private double userLon = Double.NaN;
    private boolean pendingLocationPermission;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TravelAppearance.apply(this);
        destination = getIntent().getStringExtra("destination");
        String title = getIntent().getStringExtra("title");
        String rawTripId = getIntent().getStringExtra("tripId");
        tripId = rawTripId == null ? "" : rawTripId;
        if (getIntent().hasExtra("centerLat") && getIntent().hasExtra("centerLon")) {
            centerLat = getIntent().getDoubleExtra("centerLat", Double.NaN);
            centerLon = getIntent().getDoubleExtra("centerLon", Double.NaN);
        }
        try {
            days = new JSONArray(getIntent().getStringExtra("days"));
            if (days.length() == 0) { finish(); return; }
        } catch (JSONException | NullPointerException error) {
            finish();
            return;
        }
        day = Math.max(0, Math.min(days.length() - 1, state == null ? getIntent().getIntExtra("day", 0) : state.getInt("day")));
        compact = state != null && state.getBoolean("compact");
        LinearLayout root = column();
        root.setBackgroundColor(PAGE);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(TravelAppearance.isDark(this) ? 0 : lightBars, lightBars);
            }
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = button("‹", WHITE, INK, this::finish);
        back.setContentDescription("Quay lại");
        back.setTextSize(26);
        header.addView(back, new LinearLayout.LayoutParams(dp(47), dp(48)));
        LinearLayout heading = column();
        heading.addView(text("Lộ trình chuyến đi", 19, INK, true));
        heading.addView(text(title == null ? destination : title, 12, MUTED, false));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        locationButton = button("📍 Gần tôi", PALE, BLUE, this::showUserLocation);
        locationButton.setContentDescription("Hiện vị trí hiện tại trên bản đồ");
        header.addView(locationButton);
        root.addView(header);
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        tabs = new LinearLayout(this);
        tabs.setPadding(dp(9), dp(5), dp(9), dp(7));
        strip.addView(tabs);
        root.addView(strip);
        LinearLayout modes = new LinearLayout(this);
        modes.setGravity(Gravity.CENTER_VERTICAL);
        modes.setPadding(dp(12), 0, dp(12), dp(6));
        optimizeBtn = button("⚡ Tối ưu thứ tự", PALE, BLUE, this::optimizeCurrentDay);
        optimizeBtn.setVisibility(View.GONE);
        modes.addView(optimizeBtn);
        modes.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        detailedMode = button("Chi tiết", PALE, INK, () -> selectMode(false));
        compactMode = button("Đơn giản", WHITE, INK, () -> selectMode(true));
        modes.addView(detailedMode);
        modes.addView(compactMode);
        root.addView(modes);

        map = new WebView(this);
        map.getSettings().setJavaScriptEnabled(true);
        map.getSettings().setAllowFileAccess(false);
        map.getSettings().setAllowContentAccess(false);
        map.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        map.getSettings().setUserAgentString("TravelVN/1.3 Android (" + getPackageName() + ")");
        map.setContentDescription("Bản đồ lộ trình");
        map.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String host = url.getHost();
                if (!"https".equals(url.getScheme())) return blocked();
                if (LOCAL.equals(host)) {
                    String path = url.getPath();
                    String type = switch (path == null ? "" : path) {
                        case "/route/index.html" -> "text/html";
                        case "/route/leaflet.js" -> "text/javascript";
                        case "/route/leaflet.css" -> "text/css";
                        default -> null;
                    };
                    if (type == null) return blocked();
                    try { return new WebResourceResponse(type, "UTF-8", getAssets().open(path.substring(1))); }
                    catch (IOException error) { return blocked(); }
                }
                if ("tile.openstreetmap.org".equals(host) || "routing.openstreetmap.de".equals(host)) return null;
                return blocked();
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (request.hasGesture() && "https".equals(uri.getScheme()) && "www.openstreetmap.org".equals(uri.getHost())) open(uri);
                return true;
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (MAP_PAGE.equals(url)) {
                    loaded = true;
                    renderMap();
                    renderUserLocation();
                }
            }
        });
        root.addView(map, new LinearLayout.LayoutParams(-1, 0, 5));
        summary = text("", 15, INK, true);
        summary.setPadding(dp(15), dp(11), dp(15), dp(4));
        root.addView(summary);
        stopList = new ScrollView(this);
        stops = column();
        stops.setPadding(dp(12), dp(3), dp(12), dp(3));
        stopList.addView(stops);
        root.addView(stopList, new LinearLayout.LayoutParams(-1, 0, 3));
        directions = button("Mở chỉ đường trên Google Maps", INK, WHITE, this::openDirections);
        LinearLayout.LayoutParams buttonPlace = new LinearLayout.LayoutParams(-1, -2);
        buttonPlace.setMargins(dp(13), dp(4), dp(13), dp(8));
        root.addView(directions, buttonPlace);
        select(day);
        selectMode(compact);
        strip.post(() -> strip.scrollTo(Math.max(0, day - 1) * dp(79), 0));
        map.loadUrl(MAP_PAGE);
    }

    private void selectMode(boolean simple) {
        compact = simple;
        stopList.setVisibility(simple ? android.view.View.GONE : android.view.View.VISIBLE);
        detailedMode.setSelected(!simple);
        compactMode.setSelected(simple);
        detailedMode.setBackgroundTintList(android.content.res.ColorStateList.valueOf(simple ? WHITE : PALE));
        compactMode.setBackgroundTintList(android.content.res.ColorStateList.valueOf(simple ? PALE : WHITE));
    }

    private WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
    }

    private JSONArray current() {
        JSONArray selected = days.optJSONArray(day);
        return selected == null ? new JSONArray() : selected;
    }

    private void select(int index) {
        day = index;
        selectedStop = -1;
        stopCards.clear();
        stopNumbers.clear();
        tabs.removeAllViews();
        for (int i = 0; i < days.length(); i++) {
            int option = i;
            TextView tab = button("Ngày " + (i + 1), i == day ? BLUE : WHITE, i == day ? WHITE : INK, () -> select(option));
            tab.setSelected(i == day);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(dp(74), -2);
            place.rightMargin = dp(5);
            tabs.addView(tab, place);
        }
        stops.removeAllViews();
        JSONArray items = current();
        int pins = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject stop = items.optJSONObject(i);
            if (stop == null) continue;
            int stopNumber = i + 1;
            boolean mapped = stop.has("lat");
            if (mapped) pins++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(8), dp(8));
            row.setBackground(cardShape(WHITE, BORDER));
            row.setFocusable(true);

            TextView badge = text(Integer.toString(stopNumber), 12, mapped ? WHITE : MUTED, true);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(mapped ? INK : BORDER);
            badge.setBackground(circle);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(28), dp(28));
            badgeParams.setMarginEnd(dp(10));
            row.addView(badge, badgeParams);

            LinearLayout info = column();
            String time = stop.optString("time").trim();
            String name = stop.optString("name").trim();
            info.addView(text((time.isEmpty() ? "" : time + "  ·  ") + name, 14, INK, true));
            info.addView(text(mapped ? "Đã ghim · Chạm để phóng to trên bản đồ" : "Chưa có tọa độ · Chạm để tìm vị trí",
                    11, mapped ? BLUE : MUTED, false));
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

            TextView mapsBtn = button("Maps", PALE, BLUE,
                    () -> open(Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query(stop)))));
            mapsBtn.setTextSize(12);
            mapsBtn.setMinHeight(dp(40));
            mapsBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            mapsBtn.setContentDescription("Mở " + name + " trên Google Maps");
            LinearLayout.LayoutParams mapsParams = new LinearLayout.LayoutParams(-2, -2);
            mapsParams.setMarginStart(dp(6));
            row.addView(mapsBtn, mapsParams);

            row.setOnClickListener(view -> {
                if (mapped) focusStop(stopNumber);
                else open(Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query(stop))));
            });

            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-1, -2);
            place.bottomMargin = dp(6);
            stops.addView(row, place);
            stopCards.add(row);
            stopNumbers.add(stopNumber);
        }
        if (items.length() == 0) stops.addView(text("Chưa có hoạt động trong ngày này. Thêm điểm từ tab Kế hoạch.", 14, INK, false));
        summary.setText(items.length() + " điểm dừng  ·  " + pins + " ghim bản đồ");
        optimizeBtn.setVisibility(pins >= 3 ? View.VISIBLE : View.GONE);
        directions.setEnabled(items.length() > 0);
        directions.setAlpha(items.length() > 0 ? 1f : .5f);
        renderMap();
    }

    private void optimizeCurrentDay() {
        JSONArray items = current();
        List<Integer> mappedSlots = new ArrayList<>();
        List<JSONObject> mappedStops = new ArrayList<>();
        List<RouteOptimizer.Stop> routeStops = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject stop = items.optJSONObject(i);
            if (stop != null && stop.has("lat") && stop.has("lon")) {
                double lat = stop.optDouble("lat", Double.NaN);
                double lon = stop.optDouble("lon", Double.NaN);
                if (!Double.isFinite(lat) || !Double.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) continue;
                mappedSlots.add(i);
                mappedStops.add(stop);
                routeStops.add(new RouteOptimizer.Stop(lat, lon));
            }
        }
        int n = mappedStops.size();
        if (n < 3) return;

        RouteOptimizer.Result optimized = RouteOptimizer.optimize(routeStops);
        double beforeMeters = optimized.beforeMeters();
        double afterMeters = optimized.afterMeters();
        List<JSONObject> ordered = new ArrayList<>(n);
        for (int index : optimized.order()) ordered.add(mappedStops.get(index));
        Locale vi = Locale.forLanguageTag("vi-VN");
        if (beforeMeters - afterMeters < 50.0) {
            new AlertDialog.Builder(this)
                    .setTitle("Lộ trình Ngày " + (day + 1))
                    .setMessage(String.format(vi, "Thứ tự hiện tại đã là ngắn nhất (ước tính %.1f km theo đường chim bay giữa các ghim).", beforeMeters / 1000.0))
                    .setPositiveButton("Đóng", null).show();
            return;
        }

        JSONArray updatedStops = new JSONArray();
        try {
            int mappedCursor = 0;
            StringBuilder preview = new StringBuilder(String.format(vi,
                    "Giảm khoảng cách ước tính giữa các ghim từ %.1f km xuống %.1f km (tiết kiệm %.1f km).\n\nThứ tự đề xuất:",
                    beforeMeters / 1000.0, afterMeters / 1000.0, (beforeMeters - afterMeters) / 1000.0));
            for (int i = 0; i < items.length(); i++) {
                JSONObject original = items.optJSONObject(i);
                if (original == null) continue;
                String slotTime = original.optString("time", "09:00");
                JSONObject chosen = mappedCursor < mappedSlots.size() && mappedSlots.get(mappedCursor) == i
                        ? ordered.get(mappedCursor++) : original;
                JSONObject copy = new JSONObject(chosen.toString()).put("time", slotTime);
                updatedStops.put(copy);
                preview.append("\n").append(i + 1).append(". ").append(slotTime).append(" · ").append(copy.optString("name"));
            }
            new AlertDialog.Builder(this)
                    .setTitle("Tối ưu lộ trình Ngày " + (day + 1))
                    .setMessage(preview.toString())
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Áp dụng & lưu", (dialog, which) -> applyOptimizedDay(updatedStops))
                    .show();
        } catch (JSONException error) {
            Toast.makeText(this, "Chưa thể tối ưu lộ trình lúc này.", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyOptimizedDay(JSONArray updatedStops) {
        try {
            days.put(day, updatedStops);
            JSONArray persisted = new JSONArray();
            for (int i = 0; i < updatedStops.length(); i++) {
                JSONObject stop = updatedStops.optJSONObject(i);
                if (stop == null) continue;
                String time = stop.optString("time", "09:00");
                String name = stop.optString("name").trim();
                persisted.put(time + "   " + name);
            }
            getSharedPreferences("travel-vn", MODE_PRIVATE)
                    .edit().putString("plan:" + tripId + ":" + day, persisted.toString()).apply();
            setResult(RESULT_OK);
            select(day);
            Toast.makeText(this, "Đã tối ưu và lưu lịch ngày " + (day + 1) + ".", Toast.LENGTH_SHORT).show();
        } catch (JSONException error) {
            Toast.makeText(this, "Chưa lưu được thứ tự mới.", Toast.LENGTH_SHORT).show();
        }
    }

    private void focusStop(int stopNumber) {
        selectedStop = stopNumber;
        for (int i = 0; i < stopCards.size(); i++) {
            boolean active = stopNumbers.get(i) == stopNumber;
            stopCards.get(i).setBackground(cardShape(active ? PALE : WHITE, active ? BLUE : BORDER));
        }
        if (loaded) map.evaluateJavascript("if (window.focusStop) window.focusStop(" + stopNumber + ");", null);
    }

    private GradientDrawable cardShape(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(15));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private void renderMap() {
        if (!loaded) return;
        try {
            JSONArray points = new JSONArray();
            JSONArray items = current();
            for (int i = 0; i < items.length(); i++) {
                JSONObject stop = items.optJSONObject(i);
                if (stop != null && stop.has("lat")) points.put(new JSONObject().put("name", stop.optString("name"))
                        .put("time", stop.optString("time"))
                        .put("number", i + 1).put("lat", stop.getDouble("lat")).put("lon", stop.getDouble("lon")));
            }
            JSONObject data = new JSONObject().put("points", points);
            if (!Double.isNaN(centerLat) && !Double.isNaN(centerLon)) {
                data.put("center", new JSONArray().put(centerLat).put(centerLon));
            } else {
                TravelCatalog.Destination center = TravelCatalog.destination(destination);
                if (center != null) data.put("center", new JSONArray().put(center.lat()).put(center.lon()));
                else {
                    PlaceIndex.Coords fallback = PlaceIndex.areaCenter(this, destination);
                    if (fallback != null) data.put("center", new JSONArray().put(fallback.lat()).put(fallback.lon()));
                }
            }
            map.evaluateJavascript("if (window.setRoute) window.setRoute(" + data + ");", null);
        } catch (JSONException error) {
            summary.setText("Chưa đọc được dữ liệu bản đồ.");
        }
    }

    private void showUserLocation() {
        if (!LocationHelper.hasPermission(this)) {
            pendingLocationPermission = true;
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION_REQUEST);
            return;
        }
        locationButton.setEnabled(false);
        locationButton.setText("Đang lấy vị trí…");
        LocationHelper.requestSingleFix(this, coords -> {
            if (isFinishing() || isDestroyed()) return;
            locationButton.setEnabled(true);
            locationButton.setText("📍 Gần tôi");
            if (coords == null) {
                Toast.makeText(this, "Chưa lấy được vị trí. Hãy bật GPS rồi thử lại.", Toast.LENGTH_SHORT).show();
                return;
            }
            userLat = coords.lat();
            userLon = coords.lon();
            renderUserLocation();
        });
    }

    private void renderUserLocation() {
        if (!loaded || map == null || !Double.isFinite(userLat) || !Double.isFinite(userLon)) return;
        map.evaluateJavascript(String.format(Locale.US,
                "if (window.setUserLocation) window.setUserLocation(%.7f,%.7f);", userLat, userLon), null);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LOCATION_PERMISSION_REQUEST || !pendingLocationPermission) return;
        pendingLocationPermission = false;
        if (LocationHelper.hasPermission(this)) showUserLocation();
        else Toast.makeText(this, "Cần cấp quyền vị trí để hiện chấm GPS trên bản đồ.", Toast.LENGTH_SHORT).show();
    }

    private String query(JSONObject stop) {
        if (stop.has("lat")) return stop.optDouble("lat") + "," + stop.optDouble("lon");
        return stop.optString("name") + " " + destination;
    }

    private void openDirections() {
        JSONArray items = current();
        if (items.length() == 0) return;
        if (items.length() == 1) {
            open(Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query(items.optJSONObject(0)))));
            return;
        }
        List<String> via = new ArrayList<>();
        for (int i = 1; i < items.length() - 1; i++) via.add(query(items.optJSONObject(i)));
        Uri.Builder uri = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
                .appendQueryParameter("api", "1")
                .appendQueryParameter("origin", query(items.optJSONObject(0)))
                .appendQueryParameter("destination", query(items.optJSONObject(items.length() - 1)))
                .appendQueryParameter("travelmode", "driving");
        if (!via.isEmpty()) uri.appendQueryParameter("waypoints", android.text.TextUtils.join("|", via.subList(0, Math.min(9, via.size()))));
        open(uri.build());
    }

    private void open(Uri uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (ActivityNotFoundException error) { summary.setText("Thiết bị chưa có ứng dụng để mở bản đồ ngoài."); }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("day", day);
        state.putBoolean("compact", compact);
    }

    @Override protected void onDestroy() {
        if (map != null) {
            if (map.getParent() instanceof ViewGroup parent) parent.removeView(map);
            map.destroy();
        }
        super.onDestroy();
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private TextView button(String value, int fill, int ink, Runnable click) {
        TextView button = text(value, 13, ink, true);
        button.setMinHeight(dp(45));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        button.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(15));
        button.setBackground(shape);
        button.setFocusable(true);
        button.setOnClickListener(view -> click.run());
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
