package vn.travelvn.app;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.text.InputType;
import android.util.AtomicFile;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ArrayAdapter;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class MainActivity extends TravelScreen {
    private static final int BLUE = 0xFF265FC4;
    private static final int NAVY = 0xFF102746;
    private static final int MUTED = 0xFF52647E;
    private static final int PAGE = 0xFFF3F8FC;
    private static final int TINT = 0xFFEAF1FF;
    private static final int BORDER = 0xFFE8EDF5;
    private static final int WHITE = Color.WHITE;
    private static final int GREEN = 0xFF086644;
    private static final int RED = 0xFFAA3030;
    private static final String[] TABS = {"Trang chủ", "Khám phá", "Kỷ niệm", "Menu"};
    private static final String[] EXPLORE_FILTERS = {"Tất cả", "Cẩm nang", "Chỗ ở", "Tham quan", "Ăn uống",
            "Biển", "Thiên nhiên", "Cà phê", "Lịch sử", "Giải trí", "Mua sắm"};
    private static final int HOME = 0, EXPLORE = 1, MEMORIES = 2, MENU = 3, TRIPS = 4, CALENDAR = 5;
    private static final int PLAN = 0, TRIP_EXPLORE = 1, GUIDE = 2, MONEY = 3, JOURNAL = 4;
    private static final int ACCOUNT_REQUEST = 42;
    private static final int ROUTE_REQUEST = 43;
    private static final int JOURNAL_PHOTO_REQUEST = 44;
    private static final int EXPORT_BACKUP_REQUEST = 45;
    private static final int IMPORT_BACKUP_REQUEST = 46;
    private static final int EXPORT_PDF_REQUEST = 47;
    private static final int LOCATION_PERMISSION_REQUEST = 48;
    private static final int NOTIFICATION_PERMISSION_REQUEST = 49;
    private static final LruCache<String, Bitmap> JOURNAL_PHOTOS = new LruCache<>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap photo) { return photo.getAllocationByteCount(); }
    };
    private static final int[] NAV_ICONS = {0, 2, 8, 9};
    private static final String[] SECTIONS = {"Kế hoạch", "Khám phá", "Cẩm nang", "Chi tiêu", "Nhật ký"};
    private static final String[] DESTINATIONS = {"Phú Quốc", "Nha Trang", "Huế", "Sa Pa", "Quy Nhơn", "Đà Lạt", "Hội An", "Phú Yên", "Mũi Né", "Ninh Bình", "Đà Nẵng"};
    private static final String[] PEOPLE = {"Bạn", "Linh", "An", "Huy", "Mai"};
    private static final String[] PACKING = {"Giấy tờ tùy thân", "Sạc điện thoại", "Đồ vệ sinh cá nhân", "Áo khoác nhẹ", "Giày đi bộ", "Thuốc cá nhân"};
    private static final String[] DAY_NAMES = {"Cố đô & Tràng An", "Bái Đính & Thung Nham", "Tam Cốc thong thả"};
    private static final String[][] PLACES = {
        {"08:00   Cố đô Hoa Lư", "10:30   Tràng An", "15:30   Hang Múa"},
        {"08:30   Chùa Bái Đính", "12:00   Cơm cháy dê núi", "14:00   Vườn chim Thung Nham"},
        {"07:30   Đạp xe Tam Cốc", "10:00   Bến thuyền Tam Cốc", "13:30   Cà phê ngắm núi"}
    };

    private static final Trip SAMPLE = new Trip("", "Ninh Bình cuối tuần", "Ninh Bình", 3, 5, 10_000_000, "", 0,
            java.util.Collections.emptyList(), false);

    private static final String[] EXPENSE_CATEGORIES = {"Ăn uống", "Chỗ ở", "Di chuyển", "Vé tham quan", "Mua sắm", "Khác"};
    private static final int[] EXPENSE_CAT_COLORS = {0xFFE07A2F, 0xFF265FC4, 0xFF086644, 0xFF7B4EC2, 0xFFC23B6E, 0xFF52647E};
    private record Trip(String id, String title, String destination, int days, int people, long budget,
                        String interests, long startAt, List<String> stops, boolean manual) implements TripRepository.TripValues {}
    private record Expense(int storageIndex, String name, int payer, long amount, int participants, String category) {}
    private record PackingItem(String name, boolean checked) {}
    private record JournalEntry(int storageIndex, String text, long at, String photo) {}

    private final List<Expense> expenses = new ArrayList<>();
    private final List<Trip> trips = new ArrayList<>();
    private final NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
    private SharedPreferences storage;
    private TripRepository tripRepository;
    private LinearLayout root;
    private LinearLayout content;
    private int tab;
    private int day;
    private int section;
    private Trip trip;
    private boolean openingRoute;
    private String discoverFilter = "Tất cả";
    private String expenseFilter = "Tất cả";
    private String exploreCity = "";
    private int exploreCategory;
    private String exploreQuery = "";
    private String documentKey;
    private String pendingExportTripId = "";
    private String pendingJournalKey = "";
    private int pendingJournalIndex = -1;
    private String pendingJournalText = "";
    private String pendingJournalPhoto = "";
    private String pendingJournalTempPhoto = "";
    private int wizardStep = -1;
    private String destination = "";
    private long startAt;
    private long endAt;
    private long tripBudget;
    private int travelers = 1;
    private String chosenLodging = "";
    private final LinkedHashSet<String> chosenStops = new LinkedHashSet<>();
    private Trip pendingPdfTrip;
    private Runnable pendingLocationAction;
    private Runnable pendingNotificationAction;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        storage = getSharedPreferences("travel-vn", MODE_PRIVATE);
        tripRepository = new TripRepository(this);
        tripRepository.migrateLegacyData(storage);
        PlaceIndex.warmUp(this);
        reloadTrips();
        if (state != null) {
            tab = state.getInt("navTab");
            day = state.getInt("day");
            section = state.getInt("tripSection");
            documentKey = state.getString("documentKey");
            pendingExportTripId = state.getString("pendingExportTripId", "");
            pendingJournalKey = state.getString("pendingJournalKey", "");
            pendingJournalIndex = state.getInt("pendingJournalIndex", -1);
            pendingJournalText = state.getString("pendingJournalText", "");
            pendingJournalPhoto = state.getString("pendingJournalPhoto", "");
            pendingJournalTempPhoto = state.getString("pendingJournalTempPhoto", "");
            exploreCity = state.getString("exploreCity", "");
            exploreCategory = state.getInt("exploreCategory");
            exploreQuery = state.getString("exploreQuery", "");
            wizardStep = state.getInt("wizardStep", -1);
            destination = state.getString("destination", "");
            startAt = state.getLong("startAt");
            endAt = state.getLong("endAt");
            tripBudget = state.getLong("tripBudget");
            travelers = state.getInt("travelers", 1);
            chosenLodging = state.getString("chosenLodging", "");
            ArrayList<String> stops = state.getStringArrayList("chosenStops");
            if (stops != null) chosenStops.addAll(stops);
            String tripId = state.getString("trip");
            for (Trip savedTrip : trips) {
                if (savedTrip.id().equals(tripId)) trip = savedTrip;
            }
        }

        root = column();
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
        } else if (Build.VERSION.SDK_INT >= 26) {
            root.setSystemUiVisibility(TravelAppearance.isDark(this) ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            getWindow().setNavigationBarColor(NAVY);
        }
        if (wizardStep >= 0) showWizard();
        else showTab(tab);
        handlePlaceIntent(getIntent());
    }

    private TravelNetworkReceiver broadcastReceiver;

    @Override
    protected void onStart() {
        super.onStart();
        if (broadcastReceiver == null) {
            broadcastReceiver = new TravelNetworkReceiver(new TravelNetworkReceiver.Listener() {
                @Override
                public void onNetworkStatusChanged(boolean connected) {
                    notifyUser(connected ? "🟢 Đã kết nối mạng. Travel VN sẵn sàng."
                            : "🌐 Bạn đang ngoại tuyến. Dùng dữ liệu cẩm nang trên máy.");
                }

                @Override
                public void onTripEventReceived(String action, Intent intent) {
                    reloadTrips();
                    if (wizardStep < 0) showTab(tab);
                }
            });
        }
        TravelBroadcast.register(this, broadcastReceiver,
                ConnectivityManager.CONNECTIVITY_ACTION,
                TravelBroadcast.ACTION_TRIP_UPDATED,
                TravelBroadcast.ACTION_LOCATION_UPDATED,
                TravelBroadcast.ACTION_NETWORK_CHANGED);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (broadcastReceiver != null) {
            TravelBroadcast.unregister(this, broadcastReceiver);
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handlePlaceIntent(intent);
    }

    private void reloadTrips() {
        trips.clear();
        trips.add(SAMPLE);
        for (TravelDb.TripRow row : tripRepository.loadTrips()) {
            trips.add(new Trip(row.id(), row.title(), row.destination(), row.days(), row.people(),
                    row.budget(), row.interests(), row.startAt(), row.stops(), row.manual()));
        }
    }

    private void handlePlaceIntent(Intent intent) {
        String place = intent.getStringExtra("addPlace");
        if (place == null) return;
        intent.removeExtra("addPlace");
        String area = intent.getStringExtra("placeArea");
        String targetTripId = intent.getStringExtra("targetTripId");
        intent.removeExtra("targetTripId");
        double lat = intent.hasExtra("placeLat") ? intent.getDoubleExtra("placeLat", Double.NaN) : Double.NaN;
        double lon = intent.hasExtra("placeLon") ? intent.getDoubleExtra("placeLon", Double.NaN) : Double.NaN;
        intent.removeExtra("placeLat");
        intent.removeExtra("placeLon");
        if (place.trim().isEmpty() || place.length() > 180 || area == null || area.trim().isEmpty() || area.length() > 80) return;
        if (targetTripId != null) {
            for (Trip candidate : trips) {
                if (candidate.id().equals(targetTripId)) {
                    pickDayForPlace(candidate, place, lat, lon);
                    return;
                }
            }
        }
        addPlaceToTrip(place, area, lat, lon);
    }

    void addPlaceToTrip(String place, String area) {
        addPlaceToTrip(place, area, Double.NaN, Double.NaN);
    }

    void addPlaceToTrip(String place, String area, double lat, double lon) {
        if (trips.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Bạn chưa có chuyến đi")
                    .setMessage("Tạo chuyến đi để thêm " + place + " vào lịch trình.")
                    .setNegativeButton("Hủy", null).setPositiveButton("Tạo chuyến", (d, w) -> createTrip(area, place)).show();
            return;
        }
        String[] choices = trips.stream().map(item -> item.title() + " · " + item.destination()).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Thêm vào chuyến").setItems(choices, (dialog, index) ->
                pickDayForPlace(trips.get(index), place, lat, lon)).setNegativeButton("Hủy", null).show();
    }

    private void pickDayForPlace(Trip selected, String place, double lat, double lon) {
        String[] days = new String[selected.days()];
        for (int i = 0; i < days.length; i++) days[i] = "Ngày " + (i + 1);
        new AlertDialog.Builder(this).setTitle("Chọn ngày · " + selected.title()).setItems(days, (picker, dayIndex) -> {
            List<String> plan = activities(selected, dayIndex);
            if (plan.stream().anyMatch(entry -> activityTitle(entry).equals(place))) {
                notifyUser("Điểm này đã có trong lịch ngày " + (dayIndex + 1) + ".");
                return;
            }
            plan.add("09:00   " + place);
            plan.sort(String::compareTo);
            if (writeArray(activityKey(selected, dayIndex), new JSONArray(plan))) {
                if (!Double.isNaN(lat) && !Double.isNaN(lon)) saveStopCoords(selected.id(), place, lat, lon);
                notifyUser("Đã thêm \"" + place + "\" vào " + days[dayIndex]);
                if (trip != null && trip.id().equals(selected.id()) && section == PLAN && day == dayIndex) showTab(TRIPS);
            }
        }).setNegativeButton("Hủy", null).show();
    }

    private void saveStopCoords(String tripId, String placeTitle, double lat, double lon) {
        String key = "coords:" + tripId;
        try {
            JSONObject map = new JSONObject(storage.getString(key, "{}"));
            map.put(TravelCatalog.fold(placeTitle), new JSONArray().put(lat).put(lon));
            storage.edit().putString(key, map.toString()).apply();
        } catch (JSONException ignored) {
            // Keep schedule saved even if optional custom coordinates cannot be persisted.
        }
    }

    private PlaceIndex.Coords customStopCoords(String tripId, String placeTitle) {
        try {
            JSONObject map = new JSONObject(storage.getString("coords:" + tripId, "{}"));
            JSONArray pair = map.optJSONArray(TravelCatalog.fold(placeTitle));
            if (pair != null && pair.length() >= 2) {
                return new PlaceIndex.Coords(pair.getDouble(0), pair.getDouble(1));
            }
        } catch (JSONException ignored) {
            // Fall back to PlaceIndex lookup.
        }
        return null;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("navTab", tab);
        state.putInt("day", day);
        state.putInt("tripSection", section);
        state.putString("documentKey", documentKey);
        state.putString("pendingExportTripId", pendingExportTripId);
        state.putString("pendingJournalKey", pendingJournalKey);
        state.putInt("pendingJournalIndex", pendingJournalIndex);
        state.putString("pendingJournalText", pendingJournalText);
        state.putString("pendingJournalPhoto", pendingJournalPhoto);
        state.putString("pendingJournalTempPhoto", pendingJournalTempPhoto);
        state.putInt("wizardStep", wizardStep);
        state.putString("destination", destination);
        state.putLong("startAt", startAt);
        state.putLong("endAt", endAt);
        state.putString("exploreCity", exploreCity);
        state.putInt("exploreCategory", exploreCategory);
        state.putString("exploreQuery", exploreQuery);
        state.putLong("tripBudget", tripBudget);
        state.putInt("travelers", travelers);
        state.putString("chosenLodging", chosenLodging);
        state.putStringArrayList("chosenStops", new ArrayList<>(chosenStops));
        if (trip != null) state.putString("trip", trip.id());
    }

    @Override
    public void onBackPressed() {
        if (wizardStep == 0) {
            wizardStep = -1;
            showTab(tab);
        } else if (wizardStep > 0) {
            wizardStep--;
            showWizard();
        } else if (trip != null) navigate(TRIPS);
        else if (tab != HOME) navigate(HOME);
        else super.onBackPressed();
    }

    private void navigate(int selected) {
        trip = null;
        discoverFilter = "Tất cả";
        showTab(selected);
    }

    private void openTrip(Trip selected, int selectedSection) {
        openTrip(selected, selectedSection, 0);
    }

    private void openTrip(Trip selected, int selectedSection, int selectedDay) {
        trip = selected;
        section = selectedSection;
        day = Math.max(0, Math.min(selectedDay, Math.max(0, selected.days() - 1)));
        discoverFilter = "Tất cả";
        expenseFilter = "Tất cả";
        showTab(TRIPS);
    }

    private void showTab(int selected) {
        tab = selected;
        root.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout body = new FrameLayout(this);
        body.addView(scroll);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        content = column();
        content.setPadding(dp(16), dp(12), dp(16), dp(25));
        scroll.addView(content);
        if (trip != null) tripDetails();
        else switch (tab) {
            case HOME -> home();
            case EXPLORE -> discover();
            case MEMORIES -> memories();
            case MENU -> profile();
            case TRIPS -> trips();
            case CALENDAR -> calendar();
        }
        if (tab == HOME || trip != null) {
            TextView floating = action("Hỏi AI", NAVY, WHITE, this::askAssistant);
            floating.setTextSize(13);
            floating.setBackground(rounded(NAVY, 30));
            floating.setContentDescription("Hỏi AI");
            floating.setElevation(dp(5));
            FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(dp(80), dp(48), Gravity.BOTTOM | Gravity.END);
            pos.setMargins(dp(12), 0, dp(17), dp(14));
            body.addView(floating, pos);
        }

        LinearLayout nav = row();
        nav.setBackgroundColor(WHITE);
        nav.setElevation(dp(2));
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(TINT), rounded(WHITE, 8), null));
            boolean active = i == tab || i == HOME && (tab == TRIPS || tab == CALENDAR);
            int color = active ? NAVY : MUTED;
            FrameLayout badge = new FrameLayout(this);
            badge.setBackground(rounded(active ? TINT : WHITE, 19));
            badge.addView(new TravelIcon(this, NAV_ICONS[i], color),
                    new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
            item.addView(badge, new LinearLayout.LayoutParams(dp(51), dp(29)));
            TextView label = line(item, TABS[i], 11, color, active);
            label.setGravity(Gravity.CENTER);
            item.setContentDescription(TABS[i]);
            item.setSelected(active);
            item.setFocusable(true);
            item.setOnClickListener(view -> navigate(index));
            nav.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
        }
        if (trip == null && tab == MENU && !signedIn()) menuGuestFooter();
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(60)));
    }

    private void home() {
        boolean signedIn = signedIn();
        Trip active = homeTrip();
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        String name = signedIn ? accountName() : "Du khách";
        String[] words = name.split("\\s+");
        String initials = initials(words[0]) + (words.length > 1 ? initials(words[words.length - 1]) : "");
        TextView avatar = action(initials, TINT, NAVY, this::openAccount);
        avatar.setContentDescription(signedIn ? "Hồ sơ cá nhân" : "Đăng nhập Travel VN");
        header.addView(avatar, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout greeting = column();
        greeting.setPadding(dp(12), 0, dp(8), 0);
        header.addView(greeting, new LinearLayout.LayoutParams(0, -2, 1));
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        line(greeting, hour < 12 ? "Chào buổi sáng ☀" : hour < 18 ? "Chào buổi chiều ☀" : "Chào buổi tối ☾",
                13, MUTED, false);
        TextView displayName = line(greeting, name, 18, NAVY, true);
        displayName.setMaxLines(1);
        displayName.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(homeIcon(5, TINT, "Thông báo", () -> homeReminders(active)),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        content.addView(header);
        gap(content, 23);
        int today = active == null ? -1 : tripToday(active);
        homeHero(active, today);
        if (active == null) {
            if (!storage.getBoolean("hideHomeChecklist", false)) homeChecklist();
        } else if (today >= 0) {
            homeTripToday(active, today);
        }
        homeShortcuts(active, today);
        homeNearby(active);
        homeRecentTrips();
        visitedCard();
        gap(content, 64);
    }

    private String initials(String word) {
        return word.substring(0, word.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
    }

    private Trip homeTrip() {
        long today = dayStart(System.currentTimeMillis());
        Trip upcoming = null;
        for (int index = trips.size() - 1; index > 0; index--) {
            Trip item = trips.get(index);
            if (item.startAt() <= 0) continue;
            long start = dayStart(item.startAt());
            if (start <= today && addDays(start, item.days()) > today) return item;
            if (start > today && (upcoming == null || item.startAt() < upcoming.startAt())) upcoming = item;
        }
        return upcoming;
    }

    private long dayStart(long timestamp) {
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(timestamp);
        date.set(Calendar.HOUR_OF_DAY, 0);
        date.set(Calendar.MINUTE, 0);
        date.set(Calendar.SECOND, 0);
        date.set(Calendar.MILLISECOND, 0);
        return date.getTimeInMillis();
    }

    private int tripToday(Trip item) {
        long today = dayStart(System.currentTimeMillis());
        long start = dayStart(item.startAt());
        if (item.startAt() <= 0 || today < start) return -1;
        for (int day = 0; day < item.days(); day++) {
            if (today < addDays(start, day + 1)) return day;
        }
        return -1;
    }

    private void homeHero(Trip active, int today) {
        String heroArea = active == null ? "Nha Trang" : active.destination();
        TravelCatalog.Destination city = TravelCatalog.destination(heroArea);
        ExplorePhoto cover = destinationPhoto(heroArea);
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(rounded(TINT, 23));
        hero.setClipToOutline(true);
        if (cover != null) {
            ImageView image = new ImageView(this);
            ExplorePhoto.bind(image, cover.image());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setContentDescription("Ảnh " + heroArea + " của " + cover.author());
            hero.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else {
            hero.addView(new TravelIcon(this, 2, BLUE),
                    new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER));
        }
        if (active != null) {
            TextView state = new TextView(this);
            state.setText(today >= 0 ? "●  Đang diễn ra" : "●  Sắp khởi hành");
            state.setTextColor(NAVY);
            state.setTextSize(12);
            state.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            state.setPadding(dp(12), dp(7), dp(12), dp(7));
            state.setBackground(rounded(WHITE, 18));
            FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            position.setMargins(dp(12), dp(12), dp(12), 0);
            hero.addView(state, position);
        }
        TextView weatherBadge = new TextView(this);
        weatherBadge.setTextColor(NAVY);
        weatherBadge.setTextSize(12);
        weatherBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        weatherBadge.setPadding(dp(10), dp(6), dp(10), dp(6));
        weatherBadge.setBackground(rounded(0xEEFFFFFF, 16));
        weatherBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams weatherPos = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        weatherPos.setMargins(dp(12), dp(12), dp(12), 0);
        hero.addView(weatherBadge, weatherPos);
        long heroDate = (active != null && active.startAt() > 0)
                ? addDays(active.startAt(), Math.max(today, 0)) : System.currentTimeMillis();
        new Thread(() -> {
            PlaceIndex.Coords coords = PlaceIndex.areaCenter(getApplicationContext(), heroArea);
            if (coords == null) return;
            WeatherService.DayForecast fc = WeatherService.fetchForDate(
                    getApplicationContext(), heroArea, coords.lat(), coords.lon(), heroDate);
            if (fc == null) return;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !weatherBadge.isAttachedToWindow()) return;
                weatherBadge.setText(fc.emoji() + " " + fc.tempMin() + "–" + fc.tempMax() + "°C · " + fc.label());
                weatherBadge.setVisibility(View.VISIBLE);
            });
        }, "travel-home-weather").start();
        content.addView(hero, new LinearLayout.LayoutParams(-1, dp(210)));
        gap(content, 13);
        String tag = active == null ? "GỢI Ý CHO BẠN · 3 NGÀY" : today >= 0
                ? "NGÀY " + (today + 1) + "/" + active.days() + " · " + active.people() + " NGƯỜI"
                : tripDates(active) + " · " + tripMeta(active).toUpperCase(Locale.ROOT);
        line(content, tag, 12, BLUE, true).setLetterSpacing(0.08f);
        gap(content, 5);
        line(content, active == null ? "Khám phá Nha Trang" : active.destination(), 32, NAVY, true);
        gap(content, 4);
        List<String> plan = today >= 0 ? activities(active, today) : java.util.Collections.emptyList();
        String detail = active == null ? city.description() : today < 0 ? active.title()
                : plan.isEmpty() ? "Bạn có thể thêm điểm dừng cho hôm nay." : "Trong lịch hôm nay · " + activityTitle(plan.get(0));
        line(content, detail, 14, MUTED, false).setLineSpacing(dp(3), 1);
        gap(content, 13);
        TextView primary = action(active == null ? "Lên kế hoạch cho nhóm"
                        : today >= 0 ? "Xem lịch trình hôm nay" : "Xem lịch trình chuyến đi", NAVY, WHITE,
                () -> { if (active == null) createTrip("Nha Trang"); else openTrip(active, PLAN, Math.max(today, 0)); });
        primary.setTextSize(15);
        primary.setMinHeight(dp(49));
        content.addView(primary);
        gap(content, 22);
    }

    private void homeReminders(Trip active) {
        String detail = active == null ? "Bạn chưa có nhắc việc cho chuyến đi."
                : active.title() + " · " + tripDates(active) + "\nHành lý đã chuẩn bị " + packedCount(active) + "/" + packingTotal(active);
        new AlertDialog.Builder(this).setTitle("Nhắc việc chuyến đi").setMessage(detail)
                .setNegativeButton("Đóng", null).setPositiveButton("Chuyến đi của bạn", (d, w) -> navigate(TRIPS)).show();
    }

    private void homeChecklist() {
        Trip latest = trips.size() > 1 ? trips.get(trips.size() - 1) : null;
        String style = storage.getString("travelStyle", "");
        boolean[] done = {!style.isEmpty(), latest != null, storage.getBoolean("openedSharePlan", false),
                latest != null && savedArray("expenses:" + latest.id()).length() > 0};
        int count = 0;
        for (boolean value : done) if (value) count++;
        LinearLayout panel = card(content, WHITE);
        LinearLayout title = row();
        title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout text = column();
        line(text, "Bắt đầu với Travel VN", 19, NAVY, true);
        line(text, count + "/4 việc · khoảng 3 phút", 13, MUTED, false);
        title.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = action("×", WHITE, MUTED, () -> {
            storage.edit().putBoolean("hideHomeChecklist", true).apply();
            panel.setVisibility(View.GONE);
        });
        close.setTextSize(21);
        close.setContentDescription("Ẩn hướng dẫn bắt đầu");
        title.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        panel.addView(title);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(done.length);
        progress.setProgress(count);
        progress.setProgressTintList(ColorStateList.valueOf(BLUE));
        panel.addView(progress, new LinearLayout.LayoutParams(-1, dp(9)));
        gap(panel, 5);
        String[] tasks = {"Chọn phong cách du lịch", "Tạo chuyến đầu tiên", "Chia sẻ kế hoạch", "Ghi khoản chi đầu tiên"};
        for (int index = 0; index < tasks.length; index++) {
            int selected = index;
            LinearLayout step = row();
            step.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = line(step, (done[index] ? "✓  " : "○  ") + tasks[index], 14, NAVY, true);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView open = action(done[index] ? "Xem" : "Làm", WHITE, BLUE, () -> {
                if (selected == 0) chooseTravelStyle();
                else if (latest == null) createTrip();
                else if (selected == 1) openTrip(latest, PLAN);
                else if (selected == 2) shareTrip(latest);
                else openTrip(latest, MONEY);
            });
            open.setContentDescription(tasks[index]);
            step.addView(open, new LinearLayout.LayoutParams(dp(49), dp(48)));
            panel.addView(step);
            if (index < tasks.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(BORDER);
                panel.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
            }
        }
    }

    private void chooseTravelStyle() {
        String[] styles = {"Nghỉ dưỡng", "Ẩm thực", "Thiên nhiên", "Văn hóa"};
        new AlertDialog.Builder(this).setTitle("Phong cách du lịch").setItems(styles, (dialog, selected) -> {
            storage.edit().putString("travelStyle", styles[selected]).apply();
            showTab(HOME);
        }).setNegativeButton("Đóng", null).show();
    }

    private void homeTripToday(Trip item, int today) {
        LinearLayout weather = card(content, TINT);
        line(weather, "THỜI TIẾT", 11, BLUE, true).setLetterSpacing(0.09f);
        line(weather, "Dự báo tại " + item.destination(), 17, NAVY, true);
        line(weather, "Kiểm tra trước khi ra ngoài theo lịch hôm nay.", 13, MUTED, false);
        weather.addView(action("Xem dự báo hôm nay", WHITE, NAVY,
                () -> openLink("https://www.google.com/search?q=" + Uri.encode("thời tiết hôm nay " + item.destination()))));
        gap(content, 8);
        String key = "lodging:" + item.id() + ":" + dateText(addDays(item.startAt(), today), "yyyy-MM-dd");
        String lodging = storage.getString(key, "");
        line(content, lodging.isEmpty() ? "Đêm nay chưa lưu chỗ ở" : "Chỗ ở đêm nay", 21, NAVY, true);
        line(content, dateText(addDays(item.startAt(), today), "d/M") + " · " + item.people() + " người", 13, MUTED, false);
        gap(content, 8);
        LinearLayout stay = card(content, 0xFFFFF0E4);
        line(stay, lodging.isEmpty() ? "Tìm chỗ ở tại " + item.destination() : lodging, 17, NAVY, true);
        stay.addView(action("Xem chỗ ở trên Google Maps", WHITE, BLUE,
                () -> openMaps(lodging.isEmpty() ? "khách sạn và homestay " + item.destination() : lodging + " " + item.destination())));
        stay.addView(action(lodging.isEmpty() ? "Đã đặt rồi? Thêm vào chuyến" : "Sửa chỗ ở",
                0xFFFFF0E4, BLUE, () -> editLodging(key, lodging)));
    }

    private void editLodging(String key, String lodging) {
        LinearLayout fields = column();
        fields.setPadding(dp(20), 0, dp(20), 0);
        EditText name = field(fields, "Tên chỗ ở", InputType.TYPE_CLASS_TEXT, 120);
        name.setText(lodging);
        new AlertDialog.Builder(this).setTitle("Chỗ ở đêm nay").setView(fields)
                .setNegativeButton("Hủy", null).setPositiveButton("Lưu", (dialog, which) -> {
                    storage.edit().putString(key, name.getText().toString().trim()).apply();
                    showTab(HOME);
                }).show();
    }

    private View homeIcon(int icon, int fill, String description, Runnable click) {
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26809BD4), rounded(fill, 18), null));
        tile.addView(new TravelIcon(this, icon, NAVY),
                new FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER));
        tile.setContentDescription(description);
        tile.setFocusable(true);
        tile.setOnClickListener(view -> click.run());
        return tile;
    }

    private void homeNearby(Trip item) {
        String city = item == null ? "" : item.destination();
        LinearLayout heading = row();
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = line(heading, "Quanh bạn", 22, NAVY, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView gpsBtn = action("📍 Gần tôi", TINT, BLUE, this::openGpsNearbyDialog);
        gpsBtn.setMinHeight(dp(40));
        gpsBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        heading.addView(gpsBtn, new LinearLayout.LayoutParams(-2, -2));
        TextView mapBtn = action("Bản đồ", PAGE, BLUE, () -> nearbyMap("điểm tham quan", city));
        mapBtn.setMinHeight(dp(40));
        LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(-2, -2);
        mapLp.setMarginStart(dp(6));
        heading.addView(mapBtn, mapLp);
        content.addView(heading);
        line(content, item == null ? "Theo vị trí hiện tại" : city + " · Theo chuyến đi của bạn", 13, MUTED, false);
        gap(content, 10);
        if (item == null) {
            LinearLayout panel = card(content, TINT);
            line(panel, "Tìm nơi ăn chơi gần vị trí của bạn.", 16, NAVY, true);
            panel.addView(action("Xem quanh bạn trên bản đồ", WHITE, NAVY, () -> nearbyMap("điểm tham quan", "")));
            return;
        }
        String[] labels = {"Tất cả", "Ăn uống", "Cà phê", "Tham quan"};
        LinearLayout chips = row();
        LinearLayout results = column();
        for (int index = 0; index < labels.length; index++) {
            String category = labels[index];
            TextView chip = action(category, index == 0 ? NAVY : WHITE, index == 0 ? WHITE : NAVY, () -> {});
            chip.setSelected(index == 0);
            chip.setOnClickListener(view -> {
                for (int child = 0; child < chips.getChildCount(); child++) {
                    TextView button = (TextView) chips.getChildAt(child);
                    boolean selected = button == view;
                    button.setSelected(selected);
                    button.setBackground(rounded(selected ? NAVY : WHITE, 22));
                    button.setTextColor(selected ? WHITE : NAVY);
                }
                homePlaces(results, city, category);
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
            size.setMarginEnd(dp(4));
            chips.addView(chip, size);
        }
        content.addView(chips);
        gap(content, 10);
        content.addView(results);
        homePlaces(results, city, labels[0]);
        gap(content, 16);
    }

    private void homePlaces(LinearLayout results, String city, String category) {
        results.removeAllViews();
        line(results, "Đang tải địa điểm…", 13, MUTED, false);
        new Thread(() -> {
            List<PlaceIndex.Entry> found = new ArrayList<>();
            try {
                found.addAll(PlaceIndex.search(getApplicationContext(), city, category, ""));
            } catch (Exception ignored) {
                // Fallback to curated catalog below if needed.
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !results.isAttachedToWindow()) return;
                results.removeAllViews();
                HorizontalScrollView scroll = new HorizontalScrollView(this);
                scroll.setHorizontalScrollBarEnabled(false);
                LinearLayout tiles = row();
                int count = Math.min(12, found.size());
                for (int i = 0; i < count; i++) {
                    PlaceIndex.Entry spot = found.get(i);
                    LinearLayout tile = column();
                    tile.setBackground(rounded(WHITE, 18));
                    tile.setClipToOutline(true);
                    LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(168), -1);
                    size.setMarginEnd(dp(9));
                    tiles.addView(tile, size);
                    ExplorePhoto photo = ExplorePhoto.lookup(spot.illustration());
                    if (photo != null) {
                        ImageView img = new ImageView(this);
                        ExplorePhoto.bind(img, photo.image());
                        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        img.setContentDescription("Ảnh " + spot.title());
                        tile.addView(img, new LinearLayout.LayoutParams(-1, dp(104)));
                    }
                    LinearLayout details = column();
                    details.setPadding(dp(11), dp(9), dp(11), dp(6));
                    tile.addView(details);
                    String primaryCat = spot.category().split("\\|", 2)[0];
                    line(details, primaryCat.toUpperCase(Locale.ROOT), 11, BLUE, true);
                    TextView nameView = line(details, spot.title(), 15, NAVY, true);
                    nameView.setMaxLines(2);
                    nameView.setEllipsize(TextUtils.TruncateAt.END);
                    details.addView(action("Xem trên bản đồ", WHITE, BLUE, () -> openMaps(spot.title() + " " + spot.area())));
                }
                if (tiles.getChildCount() > 0) {
                    scroll.addView(tiles);
                    results.addView(scroll);
                } else {
                    results.addView(action("Tìm " + category.toLowerCase(Locale.ROOT) + " trên Google Maps", TINT, BLUE,
                            () -> nearbyMap(category.equals("Tất cả") ? "điểm tham quan" : category, city)));
                }
            });
        }, "travel-home-places").start();
    }

    private void nearbyMap(String query, String city) {
        if (!city.isEmpty()) {
            openMaps(query + " " + city);
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))));
        } catch (ActivityNotFoundException error) {
            openMaps(query + " gần tôi");
        }
    }

    private void homeRecentTrips() {
        if (trips.size() <= 1) return;
        LinearLayout title = row();
        title.setGravity(Gravity.CENTER_VERTICAL);
        line(title, "Chuyến đi gần đây", 21, NAVY, true).setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        title.addView(action("Tất cả", PAGE, BLUE, () -> navigate(TRIPS)));
        content.addView(title);
        for (int index = trips.size() - 1; index >= Math.max(1, trips.size() - 2); index--) {
            Trip item = trips.get(index);
            LinearLayout panel = card(content, 0xFFFFF0E4);
            LinearLayout entry = row();
            entry.setGravity(Gravity.CENTER_VERTICAL);
            ExplorePhoto cover = destinationPhoto(item.destination());
            if (cover != null) {
                LinearLayout thumb = column();
                thumb.setBackground(rounded(TINT, 14));
                thumb.setClipToOutline(true);
                addCoverPhoto(thumb, cover, item.destination(), 58);
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(58), dp(58));
                size.setMarginEnd(dp(12));
                entry.addView(thumb, size);
            }
            LinearLayout text = column();
            entry.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            line(text, item.title(), 16, NAVY, true);
            String dates = tripDates(item);
            line(text, (dates.isEmpty() ? item.days() + " ngày" : dates) + " · " + item.people() + " người", 13, MUTED, false);
            panel.addView(entry);
            panel.addView(action("Xem chuyến đi  ›", 0xFFFFF0E4, BLUE, () -> openTrip(item, PLAN)));
        }
    }

    private void tripDetails() {
        Trip selectedTrip = trip;
        LinearLayout topBar = row();
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = action("‹  Chuyến đi", PAGE, BLUE, () -> navigate(TRIPS));
        back.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        topBar.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        TextView shareBtn = action("Chia sẻ", PAGE, BLUE, () -> shareTrip(selectedTrip));
        shareBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        topBar.addView(shareBtn, new LinearLayout.LayoutParams(-2, -2));
        if (!selectedTrip.id().isEmpty()) {
            TextView editBtn = action("Sửa", PAGE, NAVY, () -> editTrip(selectedTrip));
            editBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
            topBar.addView(editBtn, new LinearLayout.LayoutParams(-2, -2));
            TextView deleteBtn = action("Xóa", PAGE, RED, () -> deleteTrip(selectedTrip));
            deleteBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
            topBar.addView(deleteBtn, new LinearLayout.LayoutParams(-2, -2));
        }
        content.addView(topBar);
        tripCard(selectedTrip);
        chipRow(new String[]{"Hành lý " + packedCount(selectedTrip) + "/" + packingTotal(selectedTrip), "Tài liệu", "Thành viên", "🔔 Nhắc lịch"}, -1, index -> {
            switch (index) {
                case 0 -> packing(selectedTrip);
                case 1 -> documents(selectedTrip);
                case 2 -> members();
                case 3 -> openReminderDialog(selectedTrip);
            }
        }, true);
        gap(content, 9);
        chipRow(SECTIONS, section, index -> {
            section = index;
            discoverFilter = "Tất cả";
            showTab(TRIPS);
        }, true);
        gap(content, 15);
        switch (section) {
            case PLAN -> itinerary();
            case TRIP_EXPLORE -> discover();
            case GUIDE -> guide();
            case MONEY -> expenses();
            case JOURNAL -> journal();
        }
        gap(content, 44);
    }

    private void itinerary() {
        Trip currentTrip = trip;
        int currentDay = day;
        line(content, "Lịch trình theo ngày", 20, NAVY, true);
        gap(content, 8);
        LinearLayout topActions = row();
        topActions.addView(action("⌖  Lộ trình", NAVY, WHITE, this::openRoute), new LinearLayout.LayoutParams(0, -2, 1));
        TextView autoBtn = action("⚡ Gợi ý ngày " + (currentDay + 1), TINT, BLUE, () -> autoFillDay(currentTrip, currentDay));
        LinearLayout.LayoutParams autoLp = new LinearLayout.LayoutParams(0, -2, 1);
        autoLp.setMarginStart(dp(8));
        topActions.addView(autoBtn, autoLp);
        content.addView(topActions);
        gap(content, 8);
        HorizontalScrollView dates = new HorizontalScrollView(this);
        dates.setHorizontalScrollBarEnabled(false);
        LinearLayout days = row();
        for (int i = 0; i < currentTrip.days(); i++) {
            int index = i;
            int stopCount = activities(currentTrip, i).size();
            String label = "Ngày " + (i + 1) + (stopCount > 0 ? " (" + stopCount + ")" : "");
            TextView item = action(label, i == currentDay ? BLUE : TINT, i == currentDay ? WHITE : BLUE, () -> {
                day = index;
                showTab(TRIPS);
            });
            item.setSelected(i == currentDay);
            item.setPadding(dp(12), dp(6), dp(12), dp(6));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMarginEnd(dp(8));
            days.addView(item, params);
        }
        dates.addView(days);
        content.addView(dates);
        dates.post(() -> dates.scrollTo(Math.max(0, currentDay - 1) * dp(92), 0));
        gap(content, 14);
        String date = currentTrip.id().isEmpty() ? (12 + currentDay) + " Th12"
                : currentTrip.startAt() == 0 ? "" : dateText(addDays(currentTrip.startAt(), currentDay), "d MMM");

        List<String> items = activities(currentTrip, currentDay);
        java.util.Set<String> doneSet = loadDoneStops(currentTrip, currentDay);
        int completedCount = 0;
        for (String val : items) {
            if (doneSet.contains(TravelCatalog.fold(activityTitle(val)))) completedCount++;
        }

        LinearLayout dayHeaderRow = row();
        dayHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dayTitleCol = column();
        line(dayTitleCol, "NGÀY " + (currentDay + 1) + (date.isEmpty() ? "" : " · " + date), 11, BLUE, true);
        line(dayTitleCol, dayTitle(currentTrip, currentDay), 17, NAVY, true);
        dayHeaderRow.addView(dayTitleCol, new LinearLayout.LayoutParams(0, -2, 1));
        TextView donePill = new TextView(this);
        donePill.setText("✓ " + completedCount + "/" + items.size());
        donePill.setTextSize(12);
        donePill.setTextColor(completedCount == items.size() && !items.isEmpty() ? WHITE : GREEN);
        donePill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        donePill.setBackground(rounded(completedCount == items.size() && !items.isEmpty() ? GREEN : 0xFFE7F6EC, 14));
        donePill.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (!items.isEmpty()) dayHeaderRow.addView(donePill);
        content.addView(dayHeaderRow);
        gap(content, 8);

        // Live weather card for this trip day (Open-Meteo, SQLite cached 3h)
        LinearLayout weatherBanner = row();
        weatherBanner.setGravity(Gravity.CENTER_VERTICAL);
        weatherBanner.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable wBg = rounded(0xFFEFF6FF, 14);
        wBg.setStroke(dp(1), BORDER);
        weatherBanner.setBackground(wBg);
        weatherBanner.setVisibility(View.GONE);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(-1, -2);
        wLp.bottomMargin = dp(10);
        content.addView(weatherBanner, wLp);
        long dayDateMs = currentTrip.startAt() > 0 ? addDays(currentTrip.startAt(), currentDay) : System.currentTimeMillis();
        new Thread(() -> {
            PlaceIndex.Coords c = PlaceIndex.areaCenter(getApplicationContext(), currentTrip.destination());
            if (c == null) return;
            WeatherService.DayForecast fc = WeatherService.fetchForDate(
                    getApplicationContext(), currentTrip.destination(), c.lat(), c.lon(), dayDateMs);
            if (fc == null) return;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !weatherBanner.isAttachedToWindow()) return;
                weatherBanner.removeAllViews();
                LinearLayout wCol = column();
                String dateTag = fc.currentConditions() ? "Hiện tại tại " + currentTrip.destination()
                        : (fc.exactDate() ? "Dự báo ngày này" : "Dự báo hôm nay tại " + currentTrip.destination());
                line(wCol, fc.emoji() + " " + dateTag + ": " + fc.label() + " · " + fc.tempMin() + "–" + fc.tempMax() + "°C"
                        + (fc.rainChance() > 0 ? " · Mưa " + fc.rainChance() + "%" : ""), 13, NAVY, true);
                line(wCol, fc.tip(), 12, MUTED, false);
                weatherBanner.addView(wCol, new LinearLayout.LayoutParams(0, -2, 1));
                weatherBanner.setVisibility(View.VISIBLE);
            });
        }, "travel-day-weather").start();

        if (items.isEmpty()) {
            LinearLayout empty = card(content, WHITE);
            line(empty, "Chưa có hoạt động cho ngày này.", 14, MUTED, false);
            gap(empty, 6);
            empty.addView(action("⚡ Tự động gợi ý điểm tham quan & ăn uống", TINT, BLUE, () -> autoFillDay(currentTrip, currentDay)));
        }
        for (int i = 0; i < items.size(); i++) {
            int itemIndex = i;
            String value = items.get(i);
            String time = activityTime(value);
            String title = activityTitle(value);
            String folded = TravelCatalog.fold(title);
            boolean isDone = doneSet.contains(folded);

            LinearLayout entry = card(content, isDone ? 0xFFF7FAF8 : WHITE);
            LinearLayout topRow = row();
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView meta = line(topRow, (i + 1) + "  ·  " + time, 12, isDone ? GREEN : BLUE, true);
            meta.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView mapBtn = new TextView(this);
            mapBtn.setText("🗺️ Maps");
            mapBtn.setTextSize(11);
            mapBtn.setTextColor(BLUE);
            mapBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            mapBtn.setBackground(rounded(TINT, 12));
            mapBtn.setPadding(dp(8), dp(3), dp(8), dp(3));
            mapBtn.setOnClickListener(v -> openMaps(title + " " + currentTrip.destination()));
            topRow.addView(mapBtn);
            TextView editHint = new TextView(this);
            editHint.setText("Sửa ›");
            editHint.setTextSize(12);
            editHint.setTextColor(MUTED);
            editHint.setPadding(dp(10), dp(3), 0, dp(3));
            editHint.setOnClickListener(v -> editActivity(itemIndex));
            topRow.addView(editHint);
            entry.addView(topRow);

            CheckBox check = new CheckBox(this);
            check.setText(title);
            check.setTextSize(15);
            check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            check.setTextColor(isDone ? MUTED : NAVY);
            check.setChecked(isDone);
            if (isDone) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            check.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) doneSet.add(folded);
                else doneSet.remove(folded);
                saveDoneStops(currentTrip, currentDay, doneSet);
                check.setTextColor(checked ? MUTED : NAVY);
                if (checked) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                else check.setPaintFlags(check.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                int nowDone = 0;
                for (String s : items) if (doneSet.contains(TravelCatalog.fold(activityTitle(s)))) nowDone++;
                donePill.setText("✓ " + nowDone + "/" + items.size());
                boolean allDone = nowDone == items.size() && !items.isEmpty();
                donePill.setBackground(rounded(allDone ? GREEN : 0xFFE7F6EC, 14));
                donePill.setTextColor(allDone ? WHITE : GREEN);
            });
            entry.addView(check);
            entry.setFocusable(true);
            entry.setOnClickListener(view -> editActivity(itemIndex));
        }
        content.addView(action("+  Thêm hoạt động", TINT, BLUE, () -> editActivity(-1)));
    }

    private String doneKey(Trip item, int dayIndex) {
        return "done:" + item.id() + ":" + dayIndex;
    }

    private java.util.Set<String> loadDoneStops(Trip item, int dayIndex) {
        return TravelDb.get(this).loadDoneStops(item.id(), dayIndex);
    }

    private void saveDoneStops(Trip item, int dayIndex, java.util.Set<String> doneSet) {
        TravelDb.get(this).saveDoneStops(item.id(), dayIndex, doneSet);
        JSONArray arr = new JSONArray();
        for (String v : doneSet) arr.put(v);
        writeArray(doneKey(item, dayIndex), arr);
    }

    private void autoFillDay(Trip currentTrip, int targetDay) {
        if (currentTrip == null) return;
        java.util.Set<String> alreadyPlanned = new java.util.HashSet<>();
        for (int d = 0; d < currentTrip.days(); d++) {
            for (String act : activities(currentTrip, d)) {
                alreadyPlanned.add(TravelCatalog.fold(activityTitle(act)));
            }
        }
        notifyUser("Đang tạo gợi ý lịch trình cho Ngày " + (targetDay + 1) + "…");
        new Thread(() -> {
            List<PlaceIndex.Entry> sights = new ArrayList<>();
            List<PlaceIndex.Entry> foods = new ArrayList<>();
            List<PlaceIndex.Entry> cafes = new ArrayList<>();
            try {
                for (PlaceIndex.Entry e : PlaceIndex.search(getApplicationContext(), currentTrip.destination(), "Tham quan", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) sights.add(e);
                }
                for (PlaceIndex.Entry e : PlaceIndex.search(getApplicationContext(), currentTrip.destination(), "Ăn uống", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) foods.add(e);
                }
                for (PlaceIndex.Entry e : PlaceIndex.search(getApplicationContext(), currentTrip.destination(), "Cà phê", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) cafes.add(e);
                }
            } catch (Exception ignored) {
                // Fall back to RegionalGuide specialties below.
            }
            List<String> proposed = new ArrayList<>();
            List<PlaceIndex.Entry> coordsToSave = new ArrayList<>();
            if (!sights.isEmpty()) {
                PlaceIndex.Entry s1 = sights.get(0);
                proposed.add("08:30   " + s1.title());
                coordsToSave.add(s1);
            }
            if (!foods.isEmpty()) {
                PlaceIndex.Entry f1 = foods.get(0);
                proposed.add("12:00   " + f1.title());
                coordsToSave.add(f1);
            } else {
                RegionalGuide.AreaGuide g = RegionalGuide.forArea(currentTrip.destination());
                if (!g.specialties().isEmpty()) proposed.add("12:00   Thử " + g.specialties().get(0).name());
            }
            if (sights.size() > 1) {
                PlaceIndex.Entry s2 = sights.get(1);
                proposed.add("14:30   " + s2.title());
                coordsToSave.add(s2);
            } else if (!cafes.isEmpty()) {
                PlaceIndex.Entry c1 = cafes.get(0);
                proposed.add("15:00   " + c1.title());
                coordsToSave.add(c1);
            }
            if (foods.size() > 1) {
                PlaceIndex.Entry f2 = foods.get(1);
                proposed.add("18:30   " + f2.title());
                coordsToSave.add(f2);
            } else if (!cafes.isEmpty() && sights.size() > 1) {
                PlaceIndex.Entry c1 = cafes.get(0);
                proposed.add("17:30   " + c1.title());
                coordsToSave.add(c1);
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || trip == null || !trip.id().equals(currentTrip.id())) return;
                if (proposed.isEmpty()) {
                    notifyUser("Chưa tìm thêm được điểm gợi ý mới tại " + currentTrip.destination() + ".");
                    return;
                }
                List<String> existing = activities(currentTrip, targetDay);
                String preview = TextUtils.join("\n", proposed);
                new AlertDialog.Builder(this)
                        .setTitle("Gợi ý cho Ngày " + (targetDay + 1))
                        .setMessage(preview)
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton(existing.isEmpty() ? "Áp dụng lịch này" : "Thêm vào ngày " + (targetDay + 1), (d, w) -> {
                            List<String> merged = new ArrayList<>(existing);
                            for (String item : proposed) {
                                String t = TravelCatalog.fold(activityTitle(item));
                                boolean dup = merged.stream().anyMatch(x -> TravelCatalog.fold(activityTitle(x)).equals(t));
                                if (!dup) merged.add(item);
                            }
                            merged.sort(String::compareTo);
                            TravelDb.get(this).saveActivities(currentTrip.id(), targetDay, merged);
                            if (writeArray(activityKey(currentTrip, targetDay), new JSONArray(merged))) {
                                for (PlaceIndex.Entry e : coordsToSave) {
                                    if (e.hasLocation()) saveStopCoords(currentTrip.id(), e.title(), e.lat(), e.lon());
                                }
                                notifyUser("Đã thêm " + proposed.size() + " gợi ý vào Ngày " + (targetDay + 1) + ".");
                                openTripDay();
                            }
                        }).show();
            });
        }, "travel-autofill-day").start();
    }

    private static String activityTime(String entry) {
        return entry != null && entry.length() >= 5 ? entry.substring(0, 5) : "09:00";
    }

    private static String activityTitle(String entry) {
        return entry != null && entry.length() >= 5 ? entry.substring(5).trim() : (entry == null ? "" : entry.trim());
    }

    private void openRoute() {
        Trip selected = trip;
        if (selected == null || openingRoute) return;
        openingRoute = true;
        int selectedDay = day;
        List<List<String>> dayPlans = new ArrayList<>();
        for (int d = 0; d < selected.days(); d++) dayPlans.add(activities(selected, d));
        String[] memberNames = people();
        new Thread(() -> {
            try {
                JSONArray itinerary = new JSONArray();
                for (List<String> plan : dayPlans) {
                    JSONArray stops = new JSONArray();
                    for (String activity : plan) {
                        String title = activityTitle(activity);
                        JSONObject stop = new JSONObject().put("time", activityTime(activity)).put("name", title);
                        PlaceIndex.Coords coords = customStopCoords(selected.id(), title);
                        if (coords == null) coords = PlaceIndex.lookup(this, selected.destination(), title);
                        if (coords != null) stop.put("lat", coords.lat()).put("lon", coords.lon());
                        stops.put(stop);
                    }
                    itinerary.put(stops);
                }
                PlaceIndex.Coords center = PlaceIndex.areaCenter(this, selected.destination());
                JSONArray memberList = new JSONArray();
                for (String m : memberNames) memberList.put(m);
                Intent intent = new Intent(this, RouteActivity.class)
                        .putExtra("title", selected.title())
                        .putExtra("destination", selected.destination())
                        .putExtra("day", selectedDay)
                        .putExtra("days", itinerary.toString())
                        .putExtra("people", selected.people())
                        .putExtra("tripId", selected.id())
                        .putExtra("members", memberList.toString());
                if (center != null) {
                    intent.putExtra("centerLat", center.lat()).putExtra("centerLon", center.lon());
                }
                runOnUiThread(() -> {
                    openingRoute = false;
                    if (!isFinishing() && !isDestroyed()) startActivityForResult(intent, ROUTE_REQUEST);
                });
            } catch (JSONException error) {
                runOnUiThread(() -> {
                    openingRoute = false;
                    if (!isFinishing() && !isDestroyed()) notifyUser("Chưa mở được lộ trình.");
                });
            }
        }, "travel-open-route").start();
    }

    private void createTrip() {
        createTrip("");
    }

    private void createTrip(String suggestedDestination) {
        createTrip(suggestedDestination, "");
    }

    private void createTrip(String suggestedDestination, String firstStop) {
        wizardStep = 0;
        destination = suggestedDestination;
        startAt = 0;
        endAt = 0;
        tripBudget = 0;
        travelers = 1;
        chosenLodging = "";
        chosenStops.clear();
        if (!firstStop.isEmpty()) chosenStops.add(firstStop);
        showWizard();
    }

    private void showWizard() {
        root.removeAllViews();
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = action("‹", PAGE, NAVY, this::onBackPressed);
        back.setTextSize(24);
        back.setMinHeight(dp(40));
        back.setContentDescription("Quay lại");
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(40)));
        for (int i = 0; i < 5; i++) {
            View bar = new View(this);
            bar.setBackground(rounded(i <= wizardStep ? BLUE : BORDER, 4));
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0, dp(3), 1);
            place.setMargins(dp(3), 0, dp(3), 0);
            header.addView(bar, place);
        }
        header.setPadding(dp(4), dp(2), dp(14), dp(2));
        root.addView(header);
        ScrollView scroll = new ScrollView(this);
        scroll.setScrollbarFadingEnabled(false);
        content = column();
        content.setPadding(dp(16), dp(6), dp(16), dp(18));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        View footerDivider = new View(this);
        footerDivider.setBackgroundColor(BORDER);
        root.addView(footerDivider, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout footer = column();
        footer.setBackgroundColor(WHITE);
        footer.setPadding(dp(14), dp(8), dp(14), dp(10));
        root.addView(footer);
        switch (wizardStep) {
            case 0 -> chooseDestination(footer);
            case 1 -> chooseDates(footer);
            case 2 -> chooseBudget(footer);
            case 3 -> chooseStops(footer);
            case 4 -> chooseFoodAndStay(footer);
        }
    }

    private void wizardTitle(String title, String detail) {
        line(content, title, 26, NAVY, true);
        line(content, detail, 14, MUTED, false);
        gap(content, 14);
    }

    private void chooseDestination(LinearLayout footer) {
        wizardTitle("Bạn muốn đi đâu?", "Chọn từ 63 tỉnh/thành hoặc nhập nơi bạn muốn khám phá.");
        EditText location = field(content, "Tìm tỉnh, thành phố hoặc điểm đến", InputType.TYPE_CLASS_TEXT, 60);
        location.setText(destination);
        LinearLayout listBox = column();
        content.addView(listBox);

        List<String> allAreas = new ArrayList<>();
        LinkedHashSet<String> seenAreaKeys = new LinkedHashSet<>();
        for (String d : DESTINATIONS) {
            if (seenAreaKeys.add(PlaceFeed.areaKey(d))) allAreas.add(d);
        }
        for (String p : ProvinceActivity.PROVINCES) {
            String display = p.equals("Thừa Thiên Huế") ? "Huế" : p;
            if (seenAreaKeys.add(PlaceFeed.areaKey(display))) allAreas.add(display);
        }

        final boolean[] showAllProvinces = {false};
        final Runnable[] renderAreas = new Runnable[1];
        renderAreas[0] = () -> {
            listBox.removeAllViews();
            String q = TravelCatalog.fold(location.getText().toString().trim());
            if (q.isEmpty() && !showAllProvinces[0]) {
                for (int i = 0; i < DESTINATIONS.length; i += 2) {
                    LinearLayout gridRow = row();
                    listBox.addView(gridRow);
                    for (int j = i; j < Math.min(DESTINATIONS.length, i + 2); j++) {
                        String option = DESTINATIONS[j];
                        LinearLayout tile = column();
                        tile.setBackground(rounded(WHITE, 15));
                        tile.setClipToOutline(true);
                        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
                        size.setMargins(dp(3), 0, dp(3), dp(7));
                        gridRow.addView(tile, size);
                        addCoverPhoto(tile, destinationPhoto(option), option, 82);
                        tile.addView(action(option, TINT, NAVY, () -> {
                            location.setText(option);
                            location.setSelection(option.length());
                        }));
                    }
                }
                gap(listBox, 6);
                listBox.addView(action("Xem tất cả 63 tỉnh/thành", PAGE, BLUE, () -> {
                    showAllProvinces[0] = true;
                    renderAreas[0].run();
                }));
                return;
            }
            int shown = 0;
            for (String area : allAreas) {
                if (!q.isEmpty() && !TravelCatalog.fold(area).contains(q)) continue;
                shown++;
                TextView btn = action(area + "  ›", WHITE, NAVY, () -> {
                    location.setText(area);
                    location.setSelection(area.length());
                });
                btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                btn.setPadding(dp(14), dp(8), dp(14), dp(8));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.bottomMargin = dp(6);
                listBox.addView(btn, params);
            }
            if (shown == 0) {
                line(listBox, "Bạn vẫn có thể bấm Tiếp tục với \"" + location.getText().toString().trim() + "\".", 13, MUTED, false);
            }
        };
        renderAreas[0].run();
        location.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderAreas[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        footer.addView(action("Tiếp tục", NAVY, WHITE, () -> {
            String selected = location.getText().toString().trim();
            if (selected.isEmpty()) { location.setError("Chọn hoặc nhập điểm đến"); return; }
            if (!selected.equals(destination)) chosenStops.clear();
            destination = selected;
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(location.getWindowToken(), 0);
            nextStep();
        }));
    }

    private void chooseDates(LinearLayout footer) {
        wizardTitle("Bạn đi khi nào?", "Chọn ngày bắt đầu và ngày kết thúc chuyến đi.");
        line(content, "CHỌN NGÀY ĐI VÀ NGÀY VỀ", 11, MUTED, true);
        gap(content, 6);
        content.addView(action(startAt == 0 ? "Chọn ngày bắt đầu" : "Ngày đi · " + dateText(startAt, "dd/MM/yyyy"),
                TINT, NAVY, () -> pickDate(true)));
        gap(content, 8);
        content.addView(action(endAt == 0 ? "Chọn ngày kết thúc" : "Ngày về · " + dateText(endAt, "dd/MM/yyyy"),
                TINT, NAVY, () -> pickDate(false)));
        if (startAt > 0 && endAt > 0) line(content, "Chuyến đi " + dayCount() + " ngày", 14, BLUE, true);
        footer.addView(action("Tiếp tục", NAVY, WHITE, () -> {
            if (startAt == 0 || endAt == 0) { notifyUser("Chọn đủ ngày đi và ngày về."); return; }
            if (dayCount() > 14) { notifyUser("Chọn chuyến đi tối đa 14 ngày."); return; }
            nextStep();
        }));
    }

    private void pickDate(boolean first) {
        Calendar initial = Calendar.getInstance();
        long existing = first ? startAt : endAt == 0 ? startAt : endAt;
        if (existing > 0) initial.setTimeInMillis(existing);
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar date = Calendar.getInstance();
            date.clear();
            date.set(year, month, dayOfMonth, 12, 0);
            if (first) {
                startAt = date.getTimeInMillis();
                if (endAt < startAt) endAt = 0;
            } else endAt = date.getTimeInMillis();
            showWizard();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
        if (!first && startAt > 0) {
            picker.getDatePicker().setMinDate(startAt);
            picker.getDatePicker().setMaxDate(addDays(startAt, 13));
        }
        picker.show();
    }

    private void chooseBudget(LinearLayout footer) {
        wizardTitle("Ngân sách & số người", "Lên kế hoạch vừa túi tiền cho cả nhóm.");
        EditText budget = field(content, "Tổng ngân sách (₫)", InputType.TYPE_CLASS_NUMBER, 12);
        budget.setText(tripBudget == 0 ? "" : Long.toString(tripBudget));
        chipRow(new String[]{"3 triệu", "5 triệu", "10 triệu"}, -1,
                index -> budget.setText(new String[]{"3000000", "5000000", "10000000"}[index]), false);
        gap(content, 12);

        // Live automatic cost estimator card for destination × days × travelers
        LinearLayout estCard = column();
        estCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable estBg = rounded(0xFFF3F8FF, 16);
        estBg.setStroke(dp(1), BORDER);
        estCard.setBackground(estBg);
        content.addView(estCard, new LinearLayout.LayoutParams(-1, -2));

        gap(content, 14);
        line(content, "Số người đi", 15, NAVY, true);
        NumberPicker people = new NumberPicker(this);
        people.setMinValue(1);
        people.setMaxValue(20);
        people.setValue(travelers);
        people.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        people.setContentDescription("Số người đi");
        content.addView(people);

        int estDays = (startAt > 0 && endAt >= startAt) ? dayCount() : 3;
        Runnable renderEstimate = () -> {
            estCard.removeAllViews();
            int pCount = people.getValue();
            RegionalGuide.TripCostEstimate est = RegionalGuide.estimateTripCost(destination, estDays, pCount);
            line(estCard, "💡 Dự toán tham khảo tại " + (destination.isEmpty() ? "điểm đến" : destination)
                    + " (" + estDays + " ngày · " + pCount + " người)", 13, BLUE, true);
            gap(estCard, 4);
            line(estCard, "Tổng dự kiến: " + money(est.total()) + "  (~" + money(est.perPerson()) + "/người)", 15, NAVY, true);
            String breakdown = (est.nights() > 0 ? "🏨 Phòng (" + est.nights() + " đêm × " + est.rooms() + " phòng): " + money(est.lodging()) + "\n" : "")
                    + "🍜 Ăn uống: " + money(est.food()) + "  ·  🎟️ Vé & đi lại: " + money(est.activities());
            line(estCard, breakdown, 12, MUTED, false);
            gap(estCard, 6);
            TextView applyEst = action("Áp dụng ngân sách " + money(est.total()), WHITE, BLUE,
                    () -> budget.setText(Long.toString(est.total())));
            applyEst.setMinHeight(dp(36));
            applyEst.setTextSize(12);
            estCard.addView(applyEst);
        };
        renderEstimate.run();
        people.setOnValueChangedListener((picker, oldVal, newVal) -> renderEstimate.run());

        footer.addView(action("Tiếp tục", NAVY, WHITE, () -> {
            String amount = budget.getText().toString().trim();
            if (!amount.isEmpty() && !amount.matches("[0-9]{1,12}")) {
                budget.setError("Nhập tổng ngân sách bằng số");
                return;
            }
            tripBudget = amount.isEmpty() ? 0 : Long.parseLong(amount);
            travelers = people.getValue();
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(budget.getWindowToken(), 0);
            nextStep();
        }));
    }

    private void chooseStops(LinearLayout footer) {
        LinearLayout titleRow = row();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView headingView = line(titleRow, "Chọn điểm ở " + destination, 22, NAVY, true);
        headingView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView selectedCounter = new TextView(this);
        selectedCounter.setText("Đã chọn " + chosenStops.size());
        selectedCounter.setTextSize(12);
        selectedCounter.setTextColor(BLUE);
        selectedCounter.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        selectedCounter.setBackground(rounded(TINT, 14));
        selectedCounter.setPadding(dp(10), dp(5), dp(10), dp(5));
        titleRow.addView(selectedCounter);
        content.addView(titleRow);
        gap(content, 8);

        ExplorePhoto cover = destinationPhoto(destination);
        if (cover != null) {
            FrameLayout banner = new FrameLayout(this);
            banner.setBackground(rounded(TINT, 16));
            banner.setClipToOutline(true);
            ImageView img = new ImageView(this);
            ExplorePhoto.bind(img, cover.image());
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            banner.addView(img, new FrameLayout.LayoutParams(-1, -1));
            content.addView(banner, new LinearLayout.LayoutParams(-1, dp(72)));
            gap(content, 8);
        }

        EditText searchInput = new EditText(this);
        searchInput.setHint("🔍 Tìm địa điểm tại " + destination + "…");
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setSingleLine();
        searchInput.setTextSize(14);
        GradientDrawable searchBg = rounded(WHITE, 16);
        searchBg.setStroke(dp(1), BORDER);
        searchInput.setBackground(searchBg);
        searchInput.setMinHeight(dp(42));
        searchInput.setPadding(dp(14), dp(6), dp(14), dp(6));
        searchInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        content.addView(searchInput, new LinearLayout.LayoutParams(-1, -2));
        gap(content, 8);

        String[] stopCats = {"Tất cả", "Tham quan", "Ăn uống", "Cà phê", "Thiên nhiên", "Biển", "Lịch sử", "Chỗ ở", "Mua sắm"};
        final String[] activeCat = {stopCats[0]};
        final int[] pageLimit = {20};
        HorizontalScrollView catStrip = new HorizontalScrollView(this);
        catStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout catChips = row();
        catStrip.addView(catChips);
        content.addView(catStrip);
        gap(content, 8);

        LinearLayout listPanel = column();
        content.addView(listPanel);

        record StopCandidate(String name, String category, String area, String description,
                             double lat, double lon, boolean hasLocation) {}

        final List<PlaceIndex.Entry> allAreaEntries = new ArrayList<>();
        final PlaceIndex.Coords[] areaCenter = {null};
        final RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(destination);
        final Locale vi = Locale.forLanguageTag("vi-VN");
        final Runnable[] renderList = new Runnable[1];
        renderList[0] = () -> {
            listPanel.removeAllViews();
            String q = TravelCatalog.fold(searchInput.getText().toString().trim());
            LinkedHashSet<String> shownNames = new LinkedHashSet<>();
            List<StopCandidate> rows = new ArrayList<>();

            // Inline local specialty & price card when viewing Ăn uống
            if ("Ăn uống".equals(activeCat[0]) && q.isEmpty()) {
                LinearLayout specCard = column();
                specCard.setPadding(dp(12), dp(10), dp(12), dp(10));
                GradientDrawable sbg = rounded(0xFFFFF8EE, 16);
                sbg.setStroke(dp(1), 0xFFF3DEC0);
                specCard.setBackground(sbg);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
                slp.bottomMargin = dp(10);
                listPanel.addView(specCard, slp);
                line(specCard, "🍜 Đặc sản " + destination + " & giá tham khảo", 14, NAVY, true);
                line(specCard, "Đánh dấu món muốn thử để đưa vào lịch trình", 12, MUTED, false);
                gap(specCard, 6);
                for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
                    String stopLabel = "Thử " + spec.name();
                    LinearLayout spRow = row();
                    spRow.setGravity(Gravity.CENTER_VERTICAL);
                    CheckBox spCheck = new CheckBox(this);
                    spCheck.setText(spec.name());
                    spCheck.setTextColor(NAVY);
                    spCheck.setTextSize(14);
                    spCheck.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    spCheck.setMinHeight(dp(34));
                    spCheck.setChecked(chosenStops.contains(stopLabel));
                    spCheck.setOnCheckedChangeListener((v, checked) -> {
                        if (checked) chosenStops.add(stopLabel);
                        else chosenStops.remove(stopLabel);
                        selectedCounter.setText("Đã chọn " + chosenStops.size());
                    });
                    spRow.addView(spCheck, new LinearLayout.LayoutParams(0, -2, 1));
                    TextView spPrice = new TextView(this);
                    spPrice.setText(RegionalGuide.compactPrice(spec.price()));
                    spPrice.setTextSize(11);
                    spPrice.setTextColor(GREEN);
                    spPrice.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    spPrice.setBackground(rounded(0xFFE7F6EC, 10));
                    spPrice.setPadding(dp(7), dp(3), dp(7), dp(3));
                    spRow.addView(spPrice);
                    specCard.addView(spRow);
                    TextView spNote = line(specCard, spec.note(), 12, MUTED, false);
                    spNote.setPadding(dp(32), 0, 0, dp(4));
                }
            } else if ("Chỗ ở".equals(activeCat[0]) && q.isEmpty()) {
                LinearLayout stayCard = column();
                stayCard.setPadding(dp(12), dp(10), dp(12), dp(10));
                GradientDrawable sbg = rounded(0xFFFFF4EC, 16);
                sbg.setStroke(dp(1), 0xFFF3D5C0);
                stayCard.setBackground(sbg);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
                slp.bottomMargin = dp(10);
                listPanel.addView(stayCard, slp);
                line(stayCard, "🏨 Giá chỗ ở tham khảo tại " + destination, 14, NAVY, true);
                gap(stayCard, 4);
                line(stayCard, "Nhà nghỉ / Homestay: " + areaGuide.stay().budgetRange(), 13, NAVY, true);
                line(stayCard, "Khách sạn 3–4★: " + areaGuide.stay().hotelRange(), 13, NAVY, true);
                line(stayCard, areaGuide.stay().areaTip(), 12, MUTED, false);
                gap(stayCard, 6);
                TextView hotelLink = action("Tra giá phòng theo ngày trên Google Hotels ↗", WHITE, BLUE,
                        () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + destination + ", Việt Nam")));
                hotelLink.setMinHeight(dp(36));
                hotelLink.setTextSize(12);
                stayCard.addView(hotelLink);
            }

            // Always show already-chosen stops at top when filter is default & search empty
            if ("Tất cả".equals(activeCat[0]) && q.isEmpty()) {
                for (String picked : chosenStops) {
                    if (shownNames.add(TravelCatalog.fold(picked))) {
                        rows.add(new StopCandidate(picked, "Đã chọn", destination, "", 0, 0, false));
                    }
                }
            }
            for (TravelCatalog.Place spot : TravelCatalog.PLACES) {
                if (!PlaceFeed.areaKey(spot.city()).equals(PlaceFeed.areaKey(destination))) continue;
                if (!PlaceFeed.matchesCategory(activeCat[0], spot.category())) continue;
                if (!q.isEmpty() && !TravelCatalog.fold(spot.name()).contains(q)) continue;
                if (shownNames.add(TravelCatalog.fold(spot.name()))) {
                    rows.add(new StopCandidate(spot.name(), spot.category(), spot.city(), spot.tip(),
                            spot.lat(), spot.lon(), true));
                }
            }
            for (PlaceIndex.Entry entry : allAreaEntries) {
                if (!PlaceFeed.matchesCategory(activeCat[0], entry.category())) continue;
                if (!q.isEmpty() && !entry.foldedTitle().contains(q)) continue;
                if (shownNames.add(entry.foldedTitle())) {
                    rows.add(new StopCandidate(entry.title(), entry.category().replace("|", " · "),
                            entry.area(), entry.description(), entry.lat(), entry.lon(), entry.hasLocation()));
                }
            }

            if (rows.isEmpty()) {
                line(card(listPanel, WHITE), "Chưa tìm thấy địa điểm phù hợp tại " + destination + ". Bạn có thể tự thêm sau hoặc hỏi trợ lý AI.", 14, MUTED, false);
                return;
            }
            line(listPanel, "Có " + rows.size() + " địa điểm gợi ý · Cuộn xuống để xem thêm ↓", 12, MUTED, false);
            gap(listPanel, 6);
            int limit = Math.min(pageLimit[0], rows.size());
            float[] distBuf = new float[1];
            for (int i = 0; i < limit; i++) {
                StopCandidate c = rows.get(i);
                String stopName = c.name();
                String stopArea = c.area().isEmpty() ? destination : c.area();
                RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(stopName, c.category(), stopArea);

                LinearLayout entryCard = column();
                entryCard.setPadding(dp(12), dp(8), dp(12), dp(10));
                GradientDrawable bg = rounded(WHITE, 16);
                bg.setStroke(dp(1), BORDER);
                entryCard.setBackground(bg);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
                cardLp.bottomMargin = dp(8);
                listPanel.addView(entryCard, cardLp);

                LinearLayout topRow = row();
                topRow.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox item = new CheckBox(this);
                item.setText(stopName);
                item.setTextColor(NAVY);
                item.setTextSize(15);
                item.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                item.setMinHeight(dp(36));
                item.setChecked(chosenStops.contains(stopName));
                item.setOnCheckedChangeListener((view, checked) -> {
                    if (checked) chosenStops.add(stopName);
                    else chosenStops.remove(stopName);
                    selectedCounter.setText("Đã chọn " + chosenStops.size());
                });
                topRow.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
                entryCard.addView(topRow);

                String distText = "";
                if (c.hasLocation() && areaCenter[0] != null) {
                    Location.distanceBetween(areaCenter[0].lat(), areaCenter[0].lon(), c.lat(), c.lon(), distBuf);
                    double km = distBuf[0] / 1000.0;
                    if (km < 80) distText = String.format(vi, "Cách trung tâm %.1f km", km);
                }

                LinearLayout subRow = row();
                subRow.setGravity(Gravity.CENTER_VERTICAL);
                subRow.setPadding(dp(32), dp(1), 0, 0);
                String metaText = hint.subtitle() + (distText.isEmpty() ? "" : " · " + distText);
                TextView catLabel = line(subRow, metaText, 12, BLUE, false);
                catLabel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                if (!hint.priceRange().isEmpty()) {
                    TextView pricePill = new TextView(this);
                    pricePill.setText(hint.priceRange());
                    pricePill.setTextSize(11);
                    pricePill.setTextColor(GREEN);
                    pricePill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    pricePill.setBackground(rounded(0xFFE7F6EC, 10));
                    pricePill.setPadding(dp(7), dp(2), dp(7), dp(2));
                    subRow.addView(pricePill);
                }
                entryCard.addView(subRow);

                attachExpandablePlaceDetails(entryCard, topRow, stopName, c.category(), stopArea, c.description(), distText);
            }
            if (limit < rows.size()) {
                listPanel.addView(action("Xem thêm địa điểm (" + (rows.size() - limit) + " còn lại)", TINT, BLUE, () -> {
                    pageLimit[0] += 25;
                    renderList[0].run();
                }));
            }
        };

        for (int i = 0; i < stopCats.length; i++) {
            String cat = stopCats[i];
            boolean isFirst = i == 0;
            TextView chip = action(cat, isFirst ? NAVY : WHITE, isFirst ? WHITE : NAVY, () -> {
                activeCat[0] = cat;
                pageLimit[0] = 20;
                for (int c = 0; c < catChips.getChildCount(); c++) {
                    TextView b = (TextView) catChips.getChildAt(c);
                    boolean sel = b.getText().toString().equals(cat);
                    GradientDrawable bg = rounded(sel ? NAVY : WHITE, 18);
                    if (!sel) bg.setStroke(dp(1), BORDER);
                    b.setBackground(bg);
                    b.setTextColor(sel ? WHITE : NAVY);
                }
                renderList[0].run();
            });
            GradientDrawable initBg = rounded(isFirst ? NAVY : WHITE, 18);
            if (!isFirst) initBg.setStroke(dp(1), BORDER);
            chip.setBackground(initBg);
            chip.setTextSize(12);
            chip.setMinHeight(dp(34));
            chip.setPadding(dp(11), dp(4), dp(11), dp(4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginEnd(dp(6));
            catChips.addView(chip, lp);
        }

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pageLimit[0] = 20;
                renderList[0].run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        line(listPanel, "Đang tải địa điểm tại " + destination + "…", 14, MUTED, false);
        String targetDest = destination;
        new Thread(() -> {
            List<PlaceIndex.Entry> loaded = new ArrayList<>();
            PlaceIndex.Coords center = null;
            try {
                loaded.addAll(PlaceIndex.search(getApplicationContext(), targetDest, "Tất cả", ""));
                center = PlaceIndex.areaCenter(getApplicationContext(), targetDest);
            } catch (Exception ignored) {
                // Fall back to curated catalog if index unavailable.
            }
            PlaceIndex.Coords finalCenter = center;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || wizardStep != 3) return;
                allAreaEntries.clear();
                allAreaEntries.addAll(loaded);
                areaCenter[0] = finalCenter;
                renderList[0].run();
            });
        }, "travel-wizard-stops").start();

        LinearLayout footerRow = row();
        footerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView skipBtn = action("Bỏ qua", TINT, NAVY, () -> finishWizard(false, false));
        skipBtn.setMinHeight(dp(44));
        skipBtn.setPadding(dp(16), dp(6), dp(16), dp(6));
        footerRow.addView(skipBtn, new LinearLayout.LayoutParams(-2, -2));
        TextView nextBtn = action("Gợi ý ăn uống & chỗ ở  →", NAVY, WHITE, this::nextStep);
        nextBtn.setMinHeight(dp(44));
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, -2, 1);
        nextLp.setMarginStart(dp(8));
        footerRow.addView(nextBtn, nextLp);
        footer.addView(footerRow);
    }

    private void chooseFoodAndStay(LinearLayout footer) {
        wizardTitle("Ăn gì & ở đâu?", chosenStops.isEmpty()
                ? "Đặc sản, giá tham khảo, quán ăn và chỗ ở gợi ý tại " + destination + "."
                : "Gợi ý đặc sản, quán ăn & khách sạn gần " + chosenStops.size() + " điểm bạn đã chọn.");

        RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(destination);
        Locale vi = Locale.forLanguageTag("vi-VN");

        // 1. Local specialties & price ranges
        line(content, "🍜 Đặc sản " + destination + " & giá tham khảo", 18, NAVY, true);
        line(content, "Đánh dấu món muốn thử để thêm vào lịch trình", 13, MUTED, false);
        gap(content, 8);
        for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
            String stopLabel = "Thử " + spec.name();
            LinearLayout cardView = card(content, WHITE);
            LinearLayout top = row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox check = new CheckBox(this);
            check.setText(spec.name());
            check.setTextColor(NAVY);
            check.setTextSize(15);
            check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            check.setChecked(chosenStops.contains(stopLabel));
            check.setOnCheckedChangeListener((v, checked) -> {
                if (checked) chosenStops.add(stopLabel);
                else chosenStops.remove(stopLabel);
            });
            top.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
            TextView priceBadge = new TextView(this);
            priceBadge.setText(spec.price());
            priceBadge.setTextSize(11);
            priceBadge.setTextColor(GREEN);
            priceBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            priceBadge.setBackground(rounded(0xFFE7F6EC, 12));
            priceBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
            top.addView(priceBadge);
            cardView.addView(top);
            TextView noteView = line(cardView, spec.note(), 13, MUTED, false);
            noteView.setPadding(dp(32), dp(2), 0, 0);
        }

        // 2. Stay price estimate overview
        gap(content, 8);
        line(content, "🏨 Giá chỗ ở tham khảo", 18, NAVY, true);
        gap(content, 8);
        LinearLayout staySummary = card(content, 0xFFFFF0E4);
        line(staySummary, "Nhà nghỉ / Homestay:  " + areaGuide.stay().budgetRange(), 14, NAVY, true);
        line(staySummary, "Khách sạn 3–4★:  " + areaGuide.stay().hotelRange(), 14, NAVY, true);
        gap(staySummary, 4);
        line(staySummary, areaGuide.stay().areaTip(), 13, MUTED, false);
        gap(staySummary, 6);
        staySummary.addView(action("Tra giá phòng theo ngày trên Google Hotels", WHITE, BLUE,
                () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + destination + ", Việt Nam"))));

        // 3. Nearby restaurants/cafes & nearby hotels/homestays based on chosen stops
        LinearLayout nearbyBox = column();
        content.addView(nearbyBox);
        line(nearbyBox, "Đang tìm quán ăn & khách sạn gần điểm đã chọn…", 13, MUTED, false);

        String targetArea = destination;
        List<String> selectedSnapshot = new ArrayList<>(chosenStops);
        new Thread(() -> {
            PlaceIndex.Coords center = PlaceIndex.centroid(getApplicationContext(), targetArea, selectedSnapshot);
            java.util.Set<String> exclude = new java.util.HashSet<>();
            for (String s : selectedSnapshot) exclude.add(TravelCatalog.fold(s));
            List<PlaceIndex.NearbyPlace> nearFood = new ArrayList<>();
            List<PlaceIndex.NearbyPlace> nearStays = new ArrayList<>();
            if (center != null) {
                nearFood.addAll(PlaceIndex.nearest(getApplicationContext(), targetArea, "Ăn uống",
                        center.lat(), center.lon(), 10_000, 5, exclude));
                List<PlaceIndex.NearbyPlace> nearCafe = PlaceIndex.nearest(getApplicationContext(), targetArea, "Cà phê",
                        center.lat(), center.lon(), 10_000, 3, exclude);
                for (PlaceIndex.NearbyPlace c : nearCafe) {
                    boolean dup = nearFood.stream().anyMatch(f -> f.entry().foldedTitle().equals(c.entry().foldedTitle()));
                    if (!dup) nearFood.add(c);
                }
                nearFood.sort(java.util.Comparator.comparingDouble(PlaceIndex.NearbyPlace::distanceMeters));
                nearStays.addAll(PlaceIndex.nearest(getApplicationContext(), targetArea, "Chỗ ở",
                        center.lat(), center.lon(), 12_000, 6, exclude));
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || wizardStep != 4 || !nearbyBox.isAttachedToWindow()) return;
                nearbyBox.removeAllViews();

                if (!nearFood.isEmpty()) {
                    gap(nearbyBox, 10);
                    line(nearbyBox, "🍽️ Quán ăn & cà phê gần điểm đã chọn", 18, NAVY, true);
                    gap(nearbyBox, 8);
                    for (PlaceIndex.NearbyPlace item : nearFood.subList(0, Math.min(6, nearFood.size()))) {
                        PlaceIndex.Entry entry = item.entry();
                        RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(entry.title(), entry.category(), entry.area());
                        String distText = String.format(vi, "Cách %.1f km", item.distanceMeters() / 1000.0);
                        LinearLayout c = card(nearbyBox, WHITE);
                        LinearLayout top = row();
                        top.setGravity(Gravity.CENTER_VERTICAL);
                        CheckBox check = new CheckBox(this);
                        check.setText(entry.title());
                        check.setTextColor(NAVY);
                        check.setTextSize(15);
                        check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                        check.setChecked(chosenStops.contains(entry.title()));
                        check.setOnCheckedChangeListener((v, checked) -> {
                            if (checked) chosenStops.add(entry.title());
                            else chosenStops.remove(entry.title());
                        });
                        top.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
                        c.addView(top);
                        LinearLayout sub = row();
                        sub.setGravity(Gravity.CENTER_VERTICAL);
                        sub.setPadding(dp(32), dp(1), 0, 0);
                        TextView distView = line(sub, distText + " · " + hint.subtitle(), 12, BLUE, false);
                        distView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        if (!hint.priceRange().isEmpty()) {
                            TextView price = new TextView(this);
                            price.setText(hint.priceRange());
                            price.setTextSize(11);
                            price.setTextColor(GREEN);
                            price.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                            price.setBackground(rounded(0xFFE7F6EC, 10));
                            price.setPadding(dp(7), dp(2), dp(7), dp(2));
                            sub.addView(price);
                        }
                        c.addView(sub);
                        attachExpandablePlaceDetails(c, top, entry.title(), entry.category(), entry.area(), entry.description(), distText);
                    }
                }

                if (!nearStays.isEmpty()) {
                    gap(nearbyBox, 10);
                    line(nearbyBox, "🛏️ Khách sạn & nhà nghỉ gần điểm đã chọn", 18, NAVY, true);
                    line(nearbyBox, "Chạm \"Chọn làm chỗ ở\" để lưu sẵn cho các đêm nghỉ", 13, MUTED, false);
                    gap(nearbyBox, 8);
                    List<TextView> stayButtons = new ArrayList<>();
                    for (PlaceIndex.NearbyPlace item : nearStays) {
                        PlaceIndex.Entry entry = item.entry();
                        RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(entry.title(), entry.category(), entry.area());
                        String distText = String.format(vi, "Cách %.1f km", item.distanceMeters() / 1000.0);
                        LinearLayout c = card(nearbyBox, WHITE);
                        LinearLayout top = row();
                        top.setGravity(Gravity.CENTER_VERTICAL);
                        TextView stayTitle = line(top, entry.title(), 15, NAVY, true);
                        stayTitle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        c.addView(top);
                        line(c, distText + " · " + hint.subtitle() + (hint.priceRange().isEmpty() ? "" : " · " + hint.priceRange()),
                                12, MUTED, false);
                        attachExpandablePlaceDetails(c, top, entry.title(), entry.category(), entry.area(), entry.description(), distText);
                        gap(c, 6);
                        LinearLayout btns = row();
                        TextView priceBtn = action("Tra giá", PAGE, BLUE,
                                () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode(entry.title() + " " + entry.area() + ", Việt Nam")));
                        btns.addView(priceBtn, new LinearLayout.LayoutParams(0, -2, 1));
                        boolean isChosen = entry.title().equals(chosenLodging);
                        TextView pickBtn = action(isChosen ? "✓ Đã chọn chỗ ở" : "Chọn làm chỗ ở",
                                isChosen ? GREEN : TINT, isChosen ? WHITE : NAVY, () -> {});
                        pickBtn.setOnClickListener(v -> {
                            chosenLodging = entry.title().equals(chosenLodging) ? "" : entry.title();
                            for (int idx = 0; idx < stayButtons.size(); idx++) {
                                String titleName = nearStays.get(idx).entry().title();
                                boolean active = titleName.equals(chosenLodging);
                                TextView b = stayButtons.get(idx);
                                b.setText(active ? "✓ Đã chọn chỗ ở" : "Chọn làm chỗ ở");
                                b.setBackground(rounded(active ? GREEN : TINT, 22));
                                b.setTextColor(active ? WHITE : NAVY);
                            }
                        });
                        stayButtons.add(pickBtn);
                        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(0, -2, 1);
                        pickLp.setMarginStart(dp(8));
                        btns.addView(pickBtn, pickLp);
                        c.addView(btns);
                    }
                }
            });
        }, "travel-wizard-food-stay").start();

        LinearLayout footerRow = row();
        footerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView aiBtn = action("Hỏi AI", TINT, NAVY, () -> finishWizard(false, true));
        aiBtn.setMinHeight(dp(44));
        aiBtn.setPadding(dp(16), dp(6), dp(16), dp(6));
        footerRow.addView(aiBtn, new LinearLayout.LayoutParams(-2, -2));
        TextView doneBtn = action("Hoàn tất & tạo lịch", NAVY, WHITE, () -> finishWizard(false, false));
        doneBtn.setMinHeight(dp(44));
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(0, -2, 1);
        doneLp.setMarginStart(dp(8));
        footerRow.addView(doneBtn, doneLp);
        footer.addView(footerRow);
    }

    private void attachExpandablePlaceDetails(LinearLayout card, LinearLayout headerRow,
                                              String title, String category, String area,
                                              String description, String distanceText) {
        TextView toggleBtn = new TextView(this);
        toggleBtn.setText("Chi tiết ▾");
        toggleBtn.setTextSize(11);
        toggleBtn.setTextColor(BLUE);
        toggleBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toggleBtn.setGravity(Gravity.CENTER);
        toggleBtn.setBackground(rounded(TINT, 14));
        toggleBtn.setMinHeight(dp(30));
        toggleBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(-2, -2);
        toggleLp.setMarginStart(dp(6));
        headerRow.addView(toggleBtn, toggleLp);

        LinearLayout detailsBox = column();
        detailsBox.setVisibility(View.GONE);
        detailsBox.setPadding(dp(11), dp(10), dp(11), dp(10));
        GradientDrawable detailBg = rounded(0xFFF7FAFD, 12);
        detailBg.setStroke(dp(1), BORDER);
        detailsBox.setBackground(detailBg);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-1, -2);
        detailLp.topMargin = dp(8);
        card.addView(detailsBox, detailLp);

        final boolean[] built = {false};
        final boolean[] liveLoaded = {false};

        toggleBtn.setOnClickListener(v -> {
            boolean opening = detailsBox.getVisibility() != View.VISIBLE;
            if (opening && !built[0]) {
                built[0] = true;
                RegionalGuide.PlaceDetail info = RegionalGuide.placeDetails(title, category, area, description);
                Locale vi = Locale.forLanguageTag("vi-VN");

                // 1. Info & hours
                line(detailsBox, "ℹ️ Thông tin", 12, NAVY, true);
                gap(detailsBox, 3);
                line(detailsBox, info.summary(), 13, NAVY, false);
                String metaInfo = "🕐 " + info.hoursHint() + (distanceText.isEmpty() ? "" : "  ·  📍 " + distanceText);
                TextView hoursView = line(detailsBox, metaInfo, 12, MUTED, false);
                hoursView.setPadding(0, dp(3), 0, 0);

                TextView liveAddressView = line(detailsBox, "", 12, MUTED, false);
                liveAddressView.setVisibility(View.GONE);

                // 2. Signature dishes / room types & reference prices
                if (!info.items().isEmpty()) {
                    View div1 = new View(this);
                    div1.setBackgroundColor(BORDER);
                    LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(-1, dp(1));
                    divLp.topMargin = dp(8);
                    divLp.bottomMargin = dp(8);
                    detailsBox.addView(div1, divLp);

                    String menuIcon = category != null && category.contains("Chỗ ở") ? "🛏️ " : "🍽️ ";
                    line(detailsBox, menuIcon + info.menuHeading(), 12, NAVY, true);
                    gap(detailsBox, 4);
                    for (int m = 0; m < info.items().size(); m++) {
                        RegionalGuide.MenuItem mi = info.items().get(m);
                        LinearLayout mRow = row();
                        mRow.setGravity(Gravity.CENTER_VERTICAL);
                        mRow.setPadding(0, dp(3), 0, dp(3));
                        TextView dishName = line(mRow, "• " + mi.name(), 13, NAVY, false);
                        dishName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        TextView dishPrice = line(mRow, mi.price(), 12, GREEN, true);
                        dishPrice.setPadding(dp(8), 0, 0, 0);
                        detailsBox.addView(mRow);
                    }
                }

                // 3. Ratings & reviews (live Google rating when online + local in-app reviews)
                View div2 = new View(this);
                div2.setBackgroundColor(BORDER);
                LinearLayout.LayoutParams div2Lp = new LinearLayout.LayoutParams(-1, dp(1));
                div2Lp.topMargin = dp(8);
                div2Lp.bottomMargin = dp(8);
                detailsBox.addView(div2, div2Lp);

                line(detailsBox, "⭐ Đánh giá & lượt nhận xét", 12, NAVY, true);
                gap(detailsBox, 4);

                TextView liveRatingView = line(detailsBox, "", 13, 0xFFB26A00, true);
                liveRatingView.setVisibility(View.GONE);

                LinearLayout localReviewBox = column();
                detailsBox.addView(localReviewBox);
                updateLocalReviewsBox(localReviewBox, title, area);

                // 4. Quick actions inside expanded panel
                gap(detailsBox, 8);
                LinearLayout btnRow = row();
                TextView rateBtn = action("★ Viết đánh giá", TINT, BLUE, () ->
                        openQuickPlaceReviewDialog(title, area, () -> updateLocalReviewsBox(localReviewBox, title, area)));
                rateBtn.setMinHeight(dp(36));
                rateBtn.setTextSize(12);
                btnRow.addView(rateBtn, new LinearLayout.LayoutParams(0, -2, 1));

                boolean isStay = category != null && category.contains("Chỗ ở");
                TextView mapsBtn = action(isStay ? "Giá & đánh giá ↗" : "Đánh giá Maps ↗", WHITE, NAVY, () -> {
                    if (isStay) {
                        openLink("https://www.google.com/travel/hotels?q=" + Uri.encode(title + " " + area + ", Việt Nam"));
                    } else {
                        openMaps(title + " " + area);
                    }
                });
                GradientDrawable mapBg = rounded(WHITE, 18);
                mapBg.setStroke(dp(1), BORDER);
                mapsBtn.setBackground(mapBg);
                mapsBtn.setMinHeight(dp(36));
                mapsBtn.setTextSize(12);
                LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(0, -2, 1);
                mapLp.setMarginStart(dp(6));
                btnRow.addView(mapsBtn, mapLp);
                detailsBox.addView(btnRow);

                // Fetch live Google rating & review count if backend is configured
                if (!liveLoaded[0] && TravelCloud.available(this)) {
                    liveLoaded[0] = true;
                    liveRatingView.setText("Đang tải số sao & lượt đánh giá từ Google Maps…");
                    liveRatingView.setTextColor(MUTED);
                    liveRatingView.setVisibility(View.VISIBLE);
                    new Thread(() -> {
                        try {
                            JSONArray places = TravelCloud.backend(this, "/api/places", new JSONObject()
                                    .put("province", area)
                                    .put("category", category == null ? "Tất cả" : category.split("\\|", 2)[0])
                                    .put("query", title)).optJSONArray("places");
                            JSONObject best = (places != null && places.length() > 0) ? places.optJSONObject(0) : null;
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed() || !detailsBox.isAttachedToWindow()) return;
                                if (best != null && best.optDouble("rating", 0) > 0) {
                                    double rating = best.optDouble("rating", 0);
                                    int count = best.optInt("reviewCount", 0);
                                    liveRatingView.setTextColor(0xFFB26A00);
                                    liveRatingView.setText(count > 0
                                            ? String.format(vi, "Google Maps: ★ %.1f · %,d lượt đánh giá", rating, count)
                                            : String.format(vi, "Google Maps: ★ %.1f", rating));
                                    String addr = best.optString("address", "").trim();
                                    if (!addr.isEmpty()) {
                                        liveAddressView.setText("📍 " + addr);
                                        liveAddressView.setPadding(0, dp(3), 0, 0);
                                        liveAddressView.setVisibility(View.VISIBLE);
                                    }
                                } else {
                                    liveRatingView.setVisibility(View.GONE);
                                }
                            });
                        } catch (Exception ignored) {
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) liveRatingView.setVisibility(View.GONE);
                            });
                        }
                    }, "travel-place-rating").start();
                }
            }
            detailsBox.setVisibility(opening ? View.VISIBLE : View.GONE);
            toggleBtn.setText(opening ? "Thu gọn ▴" : "Chi tiết ▾");
            toggleBtn.setBackground(rounded(opening ? NAVY : TINT, 14));
            toggleBtn.setTextColor(opening ? WHITE : BLUE);
        });
    }

    private String placeReviewKey(String title, String area) {
        return "place_reviews:" + PlaceFeed.areaKey(area == null ? "" : area) + ":" + TravelCatalog.fold(title == null ? "" : title);
    }

    private void updateLocalReviewsBox(LinearLayout box, String title, String area) {
        box.removeAllViews();
        JSONArray list = savedArray(placeReviewKey(title, area));
        if (list.length() == 0) {
            line(box, "Chưa có đánh giá trong app · Bấm \"Đánh giá Maps ↗\" để xem số sao, ảnh & nhận xét thực tế.", 12, MUTED, false);
            return;
        }
        int sum = 0;
        int valid = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject r = list.optJSONObject(i);
            if (r == null) continue;
            int stars = r.optInt("stars", 0);
            if (stars > 0) {
                sum += stars;
                valid++;
            }
        }
        double avg = valid > 0 ? (double) sum / valid : 0;
        Locale vi = Locale.forLanguageTag("vi-VN");
        line(box, String.format(vi, "★ %.1f / 5  ·  %d lượt đánh giá trong app", avg, list.length()), 13, 0xFFB26A00, true);
        int shown = 0;
        for (int i = list.length() - 1; i >= 0 && shown < 2; i--) {
            JSONObject r = list.optJSONObject(i);
            if (r == null) continue;
            int s = Math.max(1, Math.min(5, r.optInt("stars", 5)));
            String note = r.optString("note", "").trim();
            StringBuilder starStr = new StringBuilder();
            for (int k = 0; k < s; k++) starStr.append("★");
            line(box, starStr + (note.isEmpty() ? "" : "  \"" + note + "\""), 12, MUTED, false);
            shown++;
        }
    }

    private void openQuickPlaceReviewDialog(String title, String area, Runnable onSaved) {
        LinearLayout form = column();
        form.setPadding(dp(20), dp(10), dp(20), dp(6));
        line(form, title + " · " + area, 14, NAVY, true);
        gap(form, 10);
        line(form, "Chọn số sao của bạn", 12, MUTED, false);
        gap(form, 6);

        final int[] chosenStars = {5};
        LinearLayout starRow = row();
        starRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView[] starButtons = new TextView[5];
        Runnable paintStars = () -> {
            for (int i = 0; i < 5; i++) {
                boolean active = i < chosenStars[0];
                starButtons[i].setText(active ? "★" : "☆");
                starButtons[i].setTextColor(active ? 0xFFE69500 : MUTED);
            }
        };
        for (int i = 0; i < 5; i++) {
            int val = i + 1;
            TextView star = new TextView(this);
            star.setTextSize(30);
            star.setGravity(Gravity.CENTER);
            star.setPadding(dp(6), dp(4), dp(6), dp(4));
            star.setOnClickListener(v -> {
                chosenStars[0] = val;
                paintStars.run();
            });
            starButtons[i] = star;
            starRow.addView(star, new LinearLayout.LayoutParams(0, -2, 1));
        }
        paintStars.run();
        form.addView(starRow);
        gap(form, 10);

        EditText noteInput = field(form, "Nhận xét về món ăn, giá cả, phục vụ…",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 300);
        noteInput.setSingleLine(false);
        noteInput.setMinLines(2);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Đánh giá địa điểm")
                .setView(form)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu đánh giá", null)
                .create();
        dialog.setOnShowListener(ev -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String note = noteInput.getText().toString().trim();
            try {
                String pKey = placeReviewKey(title, area);
                JSONArray arr = savedArray(pKey);
                arr.put(new JSONObject()
                        .put("stars", chosenStars[0])
                        .put("note", note)
                        .put("at", System.currentTimeMillis()));
                storage.edit().putString(pKey, arr.toString()).apply();

                String myKey = "reviews:" + TravelCloud.session(this).optString("uid");
                JSONArray mine = savedArray(myKey);
                mine.put(title + " · " + area + "\n★ " + chosenStars[0] + "/5" + (note.isEmpty() ? "" : " · " + note));
                storage.edit().putString(myKey, mine.toString()).apply();

                if (onSaved != null) onSaved.run();
                notifyUser("Đã lưu đánh giá " + chosenStars[0] + "★ cho " + title);
                dialog.dismiss();
            } catch (JSONException ignored) {
                notifyUser("Chưa lưu được đánh giá.");
            }
        }));
        dialog.show();
    }

    private void nextStep() {
        wizardStep++;
        showWizard();
    }

    private void finishWizard(boolean manual, boolean assistant) {
        Trip draft = new Trip(UUID.randomUUID().toString(), destination, destination, dayCount(), travelers,
                tripBudget, "", startAt, new ArrayList<>(chosenStops), manual);
        if (!saveTrip(draft)) return;
        if (!chosenLodging.isEmpty() && draft.startAt() > 0) {
            SharedPreferences.Editor editor = storage.edit();
            for (int d = 0; d < draft.days(); d++) {
                editor.putString("lodging:" + draft.id() + ":" + dateText(addDays(draft.startAt(), d), "yyyy-MM-dd"), chosenLodging);
            }
            editor.apply();
        }
        chosenLodging = "";
        wizardStep = -1;
        openTrip(draft, PLAN);
        if (assistant) openAssistant(draft, "Gợi ý lịch trình theo ngày cho chuyến " + draft.destination() + " của mình.");
    }

    private int dayCount() {
        for (int days = 1; days <= 14; days++) if (addDays(startAt, days - 1) >= endAt) return days;
        return 15;
    }

    private long addDays(long date, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(date);
        calendar.add(Calendar.DAY_OF_YEAR, days);
        return calendar.getTimeInMillis();
    }

    private String dateText(long date, String format) {
        return new SimpleDateFormat(format, Locale.forLanguageTag("vi-VN")).format(new java.util.Date(date));
    }

    private boolean saveTrip(Trip draft) {
        trips.add(draft);
        if (persistTrips()) return true;
        trips.remove(trips.size() - 1);
        return false;
    }

    private boolean persistTrips() {
        try {
            JSONArray saved = tripRepository.saveTrips(trips);
            boolean success = writeArray("trips", saved);
            if (success) TravelBroadcast.sendTripUpdated(this, "");
            return success;
        } catch (JSONException error) {
            notifyUser("Chưa lưu được chuyến đi.");
            return false;
        }
    }

    private int minRequiredPeople(Trip item) {
        int min = 1;
        JSONArray saved = savedArray(item.id().isEmpty() ? "expenses" : "expenses:" + item.id());
        for (int i = 0; i < saved.length(); i++) {
            JSONObject obj = saved.optJSONObject(i);
            if (obj == null) continue;
            int payer = obj.optInt("payer", -1);
            if (payer + 1 > min) min = payer + 1;
        }
        return min;
    }

    private void editTrip(Trip item) {
        if (item == null || item.id().isEmpty()) return;
        ScrollView scroll = new ScrollView(this);
        LinearLayout fields = column();
        fields.setPadding(dp(22), dp(8), dp(22), dp(8));
        scroll.addView(fields);

        EditText titleInput = field(fields, "Tên chuyến đi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        titleInput.setText(item.title());
        EditText destInput = field(fields, "Điểm đến", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 60);
        destInput.setText(item.destination());

        final long[] editedStart = {item.startAt()};
        line(fields, "Ngày bắt đầu", 14, NAVY, true);
        TextView startBtn = action(editedStart[0] == 0 ? "Chọn ngày bắt đầu" : "Ngày đi · " + dateText(editedStart[0], "dd/MM/yyyy"),
                TINT, NAVY, () -> {});
        startBtn.setOnClickListener(v -> {
            Calendar initial = Calendar.getInstance();
            if (editedStart[0] > 0) initial.setTimeInMillis(editedStart[0]);
            new DatePickerDialog(this, (view, y, m, d) -> {
                Calendar date = Calendar.getInstance();
                date.clear();
                date.set(y, m, d, 12, 0);
                editedStart[0] = date.getTimeInMillis();
                startBtn.setText("Ngày đi · " + dateText(editedStart[0], "dd/MM/yyyy"));
            }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH)).show();
        });
        fields.addView(startBtn);
        gap(fields, 12);

        LinearLayout pickers = row();
        LinearLayout daysCol = column();
        line(daysCol, "Số ngày", 14, NAVY, true);
        NumberPicker daysPicker = new NumberPicker(this);
        daysPicker.setMinValue(1);
        daysPicker.setMaxValue(14);
        daysPicker.setValue(Math.max(1, Math.min(14, item.days())));
        daysPicker.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        daysCol.addView(daysPicker);
        pickers.addView(daysCol, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout peopleCol = column();
        int minPeople = minRequiredPeople(item);
        line(peopleCol, "Số người", 14, NAVY, true);
        NumberPicker peoplePicker = new NumberPicker(this);
        peoplePicker.setMinValue(Math.min(minPeople, 20));
        peoplePicker.setMaxValue(20);
        peoplePicker.setValue(Math.max(minPeople, Math.min(20, item.people())));
        peoplePicker.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        peopleCol.addView(peoplePicker);
        pickers.addView(peopleCol, new LinearLayout.LayoutParams(0, -2, 1));
        fields.addView(pickers);
        gap(fields, 10);

        EditText budgetInput = field(fields, "Tổng ngân sách (₫)", InputType.TYPE_CLASS_NUMBER, 12);
        budgetInput.setText(item.budget() == 0 ? "" : Long.toString(item.budget()));

        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Chỉnh sửa chuyến đi").setView(scroll)
                .setNegativeButton("Hủy", null).setPositiveButton("Lưu", null).create();
        dialog.setOnShowListener(event -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String newTitle = titleInput.getText().toString().trim();
            String newDest = destInput.getText().toString().trim();
            String budgetText = budgetInput.getText().toString().trim();
            if (newTitle.isEmpty()) { titleInput.setError("Nhập tên chuyến đi"); return; }
            if (newDest.isEmpty()) { destInput.setError("Nhập điểm đến"); return; }
            if (!budgetText.isEmpty() && !budgetText.matches("[0-9]{1,12}")) {
                budgetInput.setError("Nhập ngân sách bằng số");
                return;
            }
            long newBudget = budgetText.isEmpty() ? 0 : Long.parseLong(budgetText);
            Trip updated = new Trip(item.id(), newTitle, newDest, daysPicker.getValue(), peoplePicker.getValue(),
                    newBudget, item.interests(), editedStart[0], item.stops(), item.manual());
            int index = trips.indexOf(item);
            if (index < 0) { dialog.dismiss(); return; }
            trips.set(index, updated);
            if (!persistTrips()) {
                trips.set(index, item);
                return;
            }
            if (trip != null && trip.id().equals(item.id())) {
                trip = updated;
                day = Math.min(day, updated.days() - 1);
            }
            dialog.dismiss();
            notifyUser("Đã cập nhật chuyến đi.");
            showTab(tab);
        }));
        dialog.show();
    }

    private void deleteTrip(Trip item) {
        if (item == null || item.id().isEmpty()) return;
        new AlertDialog.Builder(this).setTitle("Xóa chuyến đi?")
                .setMessage("Xóa \"" + item.title() + "\" cùng toàn bộ lịch trình, chi tiêu, hành lý, nhật ký và tài liệu của chuyến này?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (dialog, which) -> {
                    int index = trips.indexOf(item);
                    if (index < 0) return;
                    trips.remove(index);
                    if (!persistTrips()) {
                        trips.add(index, item);
                        return;
                    }
                    String id = item.id();
                    tripRepository.deleteTrip(id);
                    TripReminder.cancel(this, TripReminder.codeForTrip(id));
                    for (JournalEntry note : loadJournal("journal:" + id)) deleteJournalPhoto(note.photo());
                    SharedPreferences.Editor editor = storage.edit();
                    String planPrefix = "plan:" + id + ":";
                    String lodgingPrefix = "lodging:" + id + ":";
                    for (String key : new ArrayList<>(storage.getAll().keySet())) {
                        if (key.startsWith(planPrefix) || key.startsWith(lodgingPrefix)) editor.remove(key);
                    }
                    editor.remove("expenses:" + id)
                            .remove("packing:" + id)
                            .remove("packing_items:" + id)
                            .remove("members:" + id)
                            .remove("journal:" + id)
                            .remove("docs:" + id)
                            .remove("chat:" + id)
                            .remove("coords:" + id)
                            .apply();
                    if (trip != null && trip.id().equals(item.id())) trip = null;
                    notifyUser("Đã xóa chuyến đi.");
                    showTab(trip == null ? TRIPS : tab);
                }).show();
    }

    private void tripOptions(Trip item) {
        String[] options = item.id().isEmpty()
                ? new String[]{"Xem chuyến đi", "Chia sẻ kế hoạch"}
                : new String[]{"Xem chuyến đi", "Sửa chuyến đi", "Chia sẻ kế hoạch", "Xuất tệp chuyến đi (.json)", "Xóa chuyến đi"};
        new AlertDialog.Builder(this).setTitle(item.title()).setItems(options, (dialog, which) -> {
            if (which == 0) openTrip(item, PLAN);
            else if (item.id().isEmpty()) shareTrip(item);
            else if (which == 1) editTrip(item);
            else if (which == 2) shareTrip(item);
            else if (which == 3) startExportTrip(item);
            else deleteTrip(item);
        }).setNegativeButton("Đóng", null).show();
    }

    private void trips() {
        heading("KẾ HOẠCH DU LỊCH", "Chuyến đi của bạn");
        content.addView(action("Tạo chuyến đi", NAVY, WHITE, this::createTrip));
        gap(content, 12);
        for (int i = trips.size() - 1; i >= 0; i--) tripCard(trips.get(i));
        gap(content, 48);
    }

    private void tripCard(Trip item) {
        LinearLayout surface = column();
        surface.setBackground(rounded(WHITE, 19));
        surface.setClipToOutline(true);
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(-1, -2);
        placement.bottomMargin = dp(12);
        content.addView(surface, placement);
        addCoverPhoto(surface, destinationPhoto(item.destination()), item.destination(), 126);
        LinearLayout details = column();
        details.setPadding(dp(13), dp(10), dp(13), dp(10));
        surface.addView(details);
        line(details, item.title(), 18, NAVY, true);
        String period = tripDates(item);
        line(details, (period.isEmpty() ? "" : period + "  ·  ") + tripMeta(item), 13, MUTED, false);
        if (trip == null) {
            LinearLayout footer = row();
            footer.setGravity(Gravity.CENTER_VERTICAL);
            if (!item.id().isEmpty()) {
                TextView manage = action("Sửa · Xóa", WHITE, MUTED, () -> tripOptions(item));
                manage.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                footer.addView(manage, new LinearLayout.LayoutParams(-2, -2));
            }
            TextView open = action("Xem chuyến đi  ›", WHITE, BLUE, () -> openTrip(item, PLAN));
            open.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            footer.addView(open, new LinearLayout.LayoutParams(0, -2, 1));
            details.addView(footer);
        }
    }

    private void addPhoto(LinearLayout parent, TravelCatalog.Destination city, int height) {
        if (city == null) return;
        ImageView photo = new ImageView(this);
        ExplorePhoto.bind(photo, city.image());
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription("Ảnh " + city.name() + " của " + city.author());
        parent.addView(photo, new LinearLayout.LayoutParams(-1, dp(height)));
    }

    private void addCoverPhoto(LinearLayout parent, ExplorePhoto cover, String area, int height) {
        if (cover == null) return;
        ImageView photo = new ImageView(this);
        ExplorePhoto.bind(photo, cover.image());
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription("Ảnh " + area + " của " + cover.author());
        parent.addView(photo, new LinearLayout.LayoutParams(-1, dp(height)));
    }

    private ExplorePhoto destinationPhoto(String area) {
        if (area == null || area.trim().isEmpty()) return null;
        ExplorePhoto direct = ExplorePhoto.lookup(area);
        if (direct != null) return direct;
        String key = switch (PlaceFeed.areaKey(area)) {
            case "ha giang" -> "ha_giang";
            case "cao bang" -> "cao_bang";
            case "ha noi" -> "ho_hoan_kiem";
            case "quang ninh" -> "vinh_ha_long";
            case "ba ria - vung tau" -> "bai_sau";
            case "tp. ho chi minh" -> "dinh_doc_lap";
            case "can tho" -> "cai_rang";
            case "quang binh" -> "phong_nha";
            case "phu yen" -> "ganh_da_dia";
            case "mui ne", "binh thuan" -> "doi_cat_mui_ne";
            case "ninh thuan" -> "vinh_vinh_hy";
            case "an giang" -> "tra_su";
            case "ca mau" -> "mui_ca_mau";
            case "dong thap" -> "tram_chim";
            case "tra vinh" -> "ao_ba_om";
            case "soc trang" -> "chua_doi";
            case "hoa binh" -> "ho_hoa_binh";
            case "bac ninh" -> "den_do";
            case "dong nai" -> "cat_tien";
            case "nam dinh" -> "xuan_thuy";
            case "yen bai" -> "mu_cang_chai";
            case "quang tri" -> "thanh_co_quang_tri";
            case "lam dong" -> "Đà Lạt";
            case "khanh hoa" -> "Nha Trang";
            case "kien giang" -> "Phú Quốc";
            case "quang nam" -> "Hội An";
            case "lao cai" -> "Sa Pa";
            case "hue" -> "Huế";
            default -> "";
        };
        return key.isEmpty() ? null : ExplorePhoto.lookup(key);
    }

    private void destinationGallery() {
        destinationGallery(content);
    }

    private void destinationGallery(LinearLayout parent) {
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout row = row();
        for (TravelCatalog.Destination city : TravelCatalog.DESTINATIONS) {
            LinearLayout tile = column();
            tile.setBackground(rounded(WHITE, 16));
            tile.setClipToOutline(true);
            LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(dp(148), -2);
            layout.rightMargin = dp(10);
            row.addView(tile, layout);
            addPhoto(tile, city, 91);
            tile.addView(action(city.name(), WHITE, NAVY, () -> {
                if (trip != null) openAssistant(trip, "Gợi ý những điểm tham quan ở " + city.name() + ".");
                else {
                    exploreCity = city.name();
                    exploreCategory = 0;
                    exploreQuery = "";
                    showTab(EXPLORE);
                }
            }));
        }
        scroller.addView(row);
        parent.addView(scroller);
    }

    private String tripMeta(Trip item) {
        return item.days() + " ngày  ·  " + item.people() + " người";
    }

    private String tripDates(Trip item) {
        if (item.id().isEmpty()) return "12–14 Th12";
        if (item.startAt() == 0) return "";
        return dateText(item.startAt(), "d/M") + "–" + dateText(addDays(item.startAt(), item.days() - 1), "d/M");
    }

    private void askAssistant() {
        Trip current = trip;
        if (current == null && tab == HOME) current = homeTrip();
        openAssistant(current != null ? current : trips.get(trips.size() - 1), "");
    }

    private void openAssistant(Trip item, String prompt) {
        Intent intent = new Intent(this, AssistantActivity.class);
        StringBuilder data = new StringBuilder();
        if (item != null) {
            intent.putExtra("trip", item.destination());
            intent.putExtra("tripId", item.id());
            String summary = (item.id().isEmpty() ? "Chuyến mẫu " : "Chuyến ")
                    + item.destination() + ", " + tripMeta(item)
                    + (tripDates(item).isEmpty() ? "" : ", " + tripDates(item))
                    + (item.budget() == 0 ? "" : ", ngân sách nhóm " + money(item.budget()));
            data.append(summary);
            ArrayList<String> days = new ArrayList<>();
            for (int index = 0; index < item.days(); index++) {
                List<String> stops = activities(item, index);
                String plan = stops.isEmpty() ? "Chưa có hoạt động." : TextUtils.join("\n", stops);
                days.add(plan);
                data.append("\nNgày ").append(index + 1).append(": ").append(plan);
            }
            intent.putStringArrayListExtra("days", days);
            List<String> todo = new ArrayList<>();
            for (PackingItem packingItem : loadPacking(item)) {
                if (!packingItem.checked()) todo.add(packingItem.name());
            }
            data.append("\nHành lý còn thiếu: ").append(todo.isEmpty() ? "Đã đủ" : TextUtils.join(", ", todo));
            JSONArray expenses = savedArray(item.id().isEmpty() ? "expenses" : "expenses:" + item.id());
            long recorded = 0;
            for (int index = 0; index < expenses.length(); index++) {
                JSONObject expense = expenses.optJSONObject(index);
                if (expense != null) recorded += expense.optLong("amount");
            }
            if (expenses.length() > 0) data.append("\nChi phí đã ghi: ").append(money(recorded));
        }
        for (TravelCatalog.Place place : TravelCatalog.PLACES) {
            if (storage.getBoolean("bookmark:" + place.city() + ":" + place.name(), false)) {
                data.append("\nĐiểm đã lưu: ").append(place.name()).append(" · ").append(place.city());
            }
        }
        intent.putExtra("appData", data.substring(0, Math.min(8000, data.length())));
        intent.putExtra("prompt", prompt);
        startActivity(intent);
    }

    private void homeShortcuts(Trip item, int today) {
        LinearLayout tiles = row();
        Trip selected = item == null ? trips.get(trips.size() - 1) : item;
        String[] names = item == null ? new String[]{"Tạo Trip", "Ghi chi tiêu", "Tài liệu", "Lịch trình"}
                : new String[]{"Lịch trình", "Ghi chi tiêu", "Hành lý", "Tài liệu"};
        int[] icons = item == null ? new int[]{6, 10, 7, 3} : new int[]{3, 10, 1, 7};
        Runnable schedule = () -> openTrip(selected, PLAN, Math.max(today, 0));
        Runnable money = () -> openTrip(selected, MONEY);
        Runnable docs = () -> documents(selected);
        Runnable[] actions = item == null ? new Runnable[]{this::createTrip, money, docs, () -> navigate(CALENDAR)}
                : new Runnable[]{schedule, money, () -> packing(selected), docs};
        int[] fills = {TINT, 0xFFFFF0E4, 0xFFE7F6EC, WHITE};
        for (int i = 0; i < names.length; i++) {
            LinearLayout tile = column();
            tile.setGravity(Gravity.CENTER);
            Runnable click = actions[i];
            tile.addView(homeIcon(icons[i], fills[i], names[i], click), new LinearLayout.LayoutParams(dp(53), dp(53)));
            TextView name = line(tile, names[i], 12, NAVY, true);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, dp(6), 0, dp(8));
            name.setOnClickListener(view -> click.run());
            tiles.addView(tile, new LinearLayout.LayoutParams(0, -2, 1));
        }
        content.addView(tiles);
        gap(content, 12);
    }

    private void chipRow(String[] labels, int active, java.util.function.IntConsumer click, boolean scrollable) {
        LinearLayout chips = row();
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView chip = action(labels[i], i == active ? BLUE : WHITE, i == active ? WHITE : MUTED,
                    () -> click.accept(index));
            chip.setSelected(i == active);
            chip.setTextSize(12);
            LinearLayout.LayoutParams layout = scrollable ? new LinearLayout.LayoutParams(-2, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1);
            layout.setMarginEnd(dp(4));
            chips.addView(chip, layout);
        }
        if (scrollable) {
            HorizontalScrollView strip = new HorizontalScrollView(this);
            strip.setHorizontalScrollBarEnabled(false);
            strip.addView(chips);
            content.addView(strip);
        } else content.addView(chips);
    }

    private void filters() {
        String[] labels = {"Tất cả", "Tham quan", "Ăn uống", "Cà phê", "Chỗ ở", "Thiên nhiên", "Biển", "Lịch sử", "Mua sắm", "Giải trí"};
        int active = java.util.Arrays.asList(labels).indexOf(discoverFilter);
        chipRow(labels, Math.max(0, active), index -> {
            discoverFilter = labels[index];
            showTab(tab);
        }, true);
        gap(content, 8);
    }

    private void discover() {
        if (trip == null) {
            explore();
            return;
        }
        Trip currentTrip = trip;
        String area = currentTrip.destination();
        line(content, "Khám phá quanh " + area, 19, NAVY, true);
        gap(content, 8);
        EditText filterInput = field(content, "Tìm địa điểm tại " + area, InputType.TYPE_CLASS_TEXT, 80);
        filters();
        LinearLayout listPanel = column();
        content.addView(listPanel);

        final List<PlaceIndex.Entry> loadedEntries = new ArrayList<>();
        final PlaceIndex.Coords[] areaCenter = {null};
        final RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(area);
        final Locale vi = Locale.forLanguageTag("vi-VN");
        final int[] pageLimit = {20};
        final Runnable[] renderList = new Runnable[1];
        renderList[0] = () -> {
            listPanel.removeAllViews();
            String q = TravelCatalog.fold(filterInput.getText().toString().trim());

            if ("Ăn uống".equals(discoverFilter) && q.isEmpty()) {
                LinearLayout specCard = card(listPanel, 0xFFFFF8EE);
                line(specCard, "🍜 Đặc sản " + area + " & giá tham khảo", 15, NAVY, true);
                gap(specCard, 4);
                for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
                    LinearLayout spRow = row();
                    spRow.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout left = column();
                    line(left, spec.name(), 14, NAVY, true);
                    line(left, spec.note(), 12, MUTED, false);
                    spRow.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
                    TextView spPrice = new TextView(this);
                    spPrice.setText(RegionalGuide.compactPrice(spec.price()));
                    spPrice.setTextSize(11);
                    spPrice.setTextColor(GREEN);
                    spPrice.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    spPrice.setBackground(rounded(0xFFE7F6EC, 10));
                    spPrice.setPadding(dp(7), dp(3), dp(7), dp(3));
                    spRow.addView(spPrice);
                    specCard.addView(spRow);
                    gap(specCard, 6);
                }
            } else if ("Chỗ ở".equals(discoverFilter) && q.isEmpty()) {
                LinearLayout stayCard = card(listPanel, 0xFFFFF4EC);
                line(stayCard, "🏨 Giá chỗ ở tham khảo tại " + area, 15, NAVY, true);
                gap(stayCard, 4);
                line(stayCard, "Nhà nghỉ / Homestay: " + areaGuide.stay().budgetRange(), 13, NAVY, true);
                line(stayCard, "Khách sạn 3–4★: " + areaGuide.stay().hotelRange(), 13, NAVY, true);
                line(stayCard, areaGuide.stay().areaTip(), 12, MUTED, false);
                gap(stayCard, 6);
                stayCard.addView(action("Tra giá phòng theo ngày trên Google Hotels ↗", WHITE, BLUE,
                        () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + area + ", Việt Nam"))));
            }

            List<PlaceIndex.Entry> filtered = new ArrayList<>();
            for (PlaceIndex.Entry entry : loadedEntries) {
                if (!q.isEmpty() && !entry.foldedTitle().contains(q)) continue;
                filtered.add(entry);
            }
            if (filtered.isEmpty()) {
                LinearLayout empty = card(listPanel, WHITE);
                line(empty, "Chưa có địa điểm khớp trong mục " + discoverFilter + " tại " + area + ".", 14, MUTED, false);
                empty.addView(action("Tìm trên Google Maps", TINT, NAVY, () -> openMaps(discoverFilter + " " + area)));
                empty.addView(action("Hỏi AI về " + area, NAVY, WHITE, () -> openAssistant(currentTrip, "Ở " + area + " nên đi đâu?")));
                return;
            }
            line(listPanel, filtered.size() + " địa điểm tại " + area, 12, MUTED, false);
            gap(listPanel, 6);
            int limit = Math.min(pageLimit[0], filtered.size());
            float[] distBuf = new float[1];
            for (int i = 0; i < limit; i++) {
                PlaceIndex.Entry spot = filtered.get(i);
                RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(spot.title(), spot.category(), spot.area());
                LinearLayout entry = card(listPanel, WHITE);
                String distText = "";
                if (spot.hasLocation() && areaCenter[0] != null) {
                    Location.distanceBetween(areaCenter[0].lat(), areaCenter[0].lon(), spot.lat(), spot.lon(), distBuf);
                    double km = distBuf[0] / 1000.0;
                    if (km < 80) distText = String.format(vi, "Cách %.1f km", km);
                }
                LinearLayout titleRow = row();
                titleRow.setGravity(Gravity.CENTER_VERTICAL);
                TextView titleView = line(titleRow, spot.title(), 16, NAVY, true);
                titleView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                entry.addView(titleRow);

                LinearLayout headRow = row();
                headRow.setGravity(Gravity.CENTER_VERTICAL);
                String metaText = hint.subtitle() + " · " + spot.area() + (distText.isEmpty() ? "" : " · " + distText);
                TextView metaLabel = line(headRow, metaText, 12, BLUE, false);
                metaLabel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                if (!hint.priceRange().isEmpty()) {
                    TextView pricePill = new TextView(this);
                    pricePill.setText(hint.priceRange());
                    pricePill.setTextSize(11);
                    pricePill.setTextColor(GREEN);
                    pricePill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    pricePill.setBackground(rounded(0xFFE7F6EC, 10));
                    pricePill.setPadding(dp(7), dp(2), dp(7), dp(2));
                    headRow.addView(pricePill);
                }
                entry.addView(headRow);
                attachExpandablePlaceDetails(entry, titleRow, spot.title(), spot.category(), spot.area(), spot.description(), distText);
                gap(entry, 6);
                LinearLayout actions = row();
                actions.addView(action("Xem bản đồ", WHITE, BLUE, () -> openMaps(spot.title() + " " + spot.area())),
                        new LinearLayout.LayoutParams(0, -2, 1));
                TextView addBtn = action("+ Ngày " + (day + 1), TINT, BLUE, () -> {
                    List<String> list = activities(currentTrip, day);
                    if (list.stream().anyMatch(activity -> activityTitle(activity).equals(spot.title()))) {
                        notifyUser("Điểm này đã có trong lịch ngày " + (day + 1) + ".");
                        return;
                    }
                    list.add("09:00   " + spot.title());
                    if (saveActivities(list)) {
                        if (spot.hasLocation()) saveStopCoords(currentTrip.id(), spot.title(), spot.lat(), spot.lon());
                        openTripDay();
                    }
                });
                LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, -2, 1);
                addLp.setMarginStart(dp(8));
                actions.addView(addBtn, addLp);
                entry.addView(actions);
            }
            if (limit < filtered.size()) {
                listPanel.addView(action("Xem thêm địa điểm (" + (filtered.size() - limit) + " còn lại)", TINT, BLUE, () -> {
                    pageLimit[0] += 25;
                    renderList[0].run();
                }));
            }
        };

        filterInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pageLimit[0] = 20;
                renderList[0].run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        line(listPanel, "Đang tải địa điểm…", 14, MUTED, false);
        String selectedFilter = discoverFilter;
        new Thread(() -> {
            List<PlaceIndex.Entry> found = new ArrayList<>();
            PlaceIndex.Coords center = null;
            try {
                found.addAll(PlaceIndex.search(getApplicationContext(), area, selectedFilter, ""));
                center = PlaceIndex.areaCenter(getApplicationContext(), area);
            } catch (Exception ignored) {
                // Empty list will fall back to Google Maps / AI actions.
            }
            PlaceIndex.Coords finalCenter = center;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !listPanel.isAttachedToWindow()) return;
                loadedEntries.clear();
                loadedEntries.addAll(found);
                areaCenter[0] = finalCenter;
                renderList[0].run();
            });
        }, "travel-trip-discover").start();
    }

    private void explore() {
        line(content, "Khám Phá", 32, NAVY, true);
        gap(content, 13);
        LinearLayout searchBar = row();
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable outline = rounded(PAGE, 21);
        outline.setStroke(dp(1), MUTED);
        searchBar.setBackground(outline);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        search.setTextSize(15);
        search.setPadding(dp(15), 0, dp(4), 0);
        search.setBackground(null);
        search.setText(exploreQuery);
        searchBar.addView(search, new LinearLayout.LayoutParams(0, dp(50), 1));
        content.addView(searchBar);
        gap(content, 12);
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = row();
        strip.addView(chips);
        content.addView(strip);
        gap(content, 13);
        LinearLayout section = column();
        content.addView(section);
        Runnable refresh = () -> {
            boolean guide = exploreCategory == 1;
            search.setHint(guide ? "Tìm theo điểm đến, vd. Đà Lạt" : "Tìm địa điểm, món ăn hoặc tỉnh thành");
            section.removeAllViews();
            for (int i = 0; i < chips.getChildCount(); i++) {
                TextView chip = (TextView) chips.getChildAt(i);
                boolean active = i == exploreCategory;
                chip.setSelected(active);
                GradientDrawable fill = rounded(active ? NAVY : WHITE, 24);
                if (!active) fill.setStroke(dp(1), BORDER);
                chip.setBackground(fill);
                chip.setTextColor(active ? WHITE : NAVY);
            }
            if (guide) {
                if (exploreQuery.isEmpty()) {
                    exploreGuideStrip(section, false, false);
                    gap(section, 27);
                    exploreGuideStrip(section, true, false);
                    gap(section, 25);
                }
                exploreGuides(section);
                return;
            }
            Trip upcoming = homeTrip();
            String area = exploreCity.isEmpty() ? (upcoming != null ? upcoming.destination() : "Hà Nội") : exploreCity;
            boolean overview = exploreCategory == 0 && exploreQuery.isEmpty();
            if (overview) {
                exploreGuideStrip(section, false, true);
                gap(section, 28);
                exploreGuideStrip(section, true, true);
                gap(section, 28);
            }
            LinearLayout results = column();
            section.addView(results);
            new PlaceFeed(this, results, area, EXPLORE_FILTERS[exploreCategory], exploreQuery,
                    overview ? "Gần bạn" : "", null);
            if (overview) {
                gap(section, 28);
                exploreHighlights(section);
                gap(section, 27);
                LinearLayout lodging = column();
                section.addView(lodging);
                new PlaceFeed(this, lodging, area, "Chỗ ở", "", "Chỗ ở gợi ý", () -> selectExplore(area, 2));
            }
        };
        Runnable submit = () -> {
            exploreQuery = search.getText().toString().trim();
            if (exploreCategory != 1 && !exploreQuery.isEmpty()) {
                String destination = exploreAreaNamed(exploreQuery);
                if (destination != null) {
                    exploreCity = destination;
                    exploreQuery = "";
                    search.setText("");
                }
            }
            InputMethodManager keyboard = getSystemService(InputMethodManager.class);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
            search.clearFocus();
            refresh.run();
        };
        search.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            submit.run();
            return true;
        });
        TextView searchButton = action("Tìm", TINT, NAVY, submit);
        searchButton.setContentDescription("Tìm kiếm");
        searchBar.addView(searchButton, new LinearLayout.LayoutParams(dp(58), dp(46)));
        for (int i = 0; i < EXPLORE_FILTERS.length; i++) {
            int index = i;
            TextView chip = action(EXPLORE_FILTERS[i], WHITE, NAVY, () -> {
                exploreCategory = index;
                submit.run();
            });
            chip.setMinHeight(dp(42));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, -2);
            size.setMarginEnd(dp(7));
            chips.addView(chip, size);
        }
        strip.post(() -> strip.scrollTo(chips.getChildAt(exploreCategory).getLeft() - dp(12), 0));
        refresh.run();
    }

    private record ExploreStory(String area, String image, String title, String subtitle, String summary) {}

    private static final ExploreStory[] EXPLORE_ITINERARIES = {
        new ExploreStory("Hà Giang", "ha_giang", "4 ngày khám phá vòng cung Hà Giang", "4 ngày · Nhóm bạn",
                "Ngày 1: Hà Giang – Quản Bạ – Yên Minh.\nNgày 2: Phố Cáo – Sủng Là – Đồng Văn.\nNgày 3: Mã Pí Lèng – sông Nho Quế – Mèo Vạc.\nNgày 4: Trở về trung tâm Hà Giang."),
        new ExploreStory("Đà Lạt", "Đà Lạt", "3 ngày Đà Lạt thong thả", "3 ngày · Cặp đôi",
                "Ngày 1: Hồ Xuân Hương và chợ Đà Lạt.\nNgày 2: Ga Đà Lạt, chùa Linh Phước và một quán cà phê.\nNgày 3: Hồ Tuyền Lâm và Thiền viện Trúc Lâm."),
        new ExploreStory("Ninh Bình", "Ninh Bình", "Ninh Bình cuối tuần", "3 ngày · Nhóm bạn",
                "Đi thuyền ở Tràng An, ghé cố đô Hoa Lư rồi dành một buổi sáng cho Tam Cốc.")
    };

    private static final ExploreStory[] EXPLORE_TIPS = {
        new ExploreStory("Hà Giang", "ha_giang", "Đi Hà Giang bằng xe máy hay xe tour?", "Đi lại · Hà Giang",
                "Xe tour thuận tiện khi nhóm muốn nghỉ ngơi giữa các chặng. Nếu tự đi xe máy, hãy kiểm tra phanh, lốp và dự báo thời tiết trước khi lên đèo. Chia chặng vừa sức và ưu tiên di chuyển ban ngày."),
        new ExploreStory("Đà Lạt", "Đà Lạt", "Chuẩn bị gì cho chuyến Đà Lạt?", "Chuẩn bị · Đà Lạt",
                "Mang áo khoác nhẹ để đi sớm hoặc về muộn. Xếp các điểm trung tâm trong cùng một buổi và giữ một phương án trong nhà nếu trời mưa."),
        new ExploreStory("Hà Nội", "ho_hoan_kiem", "Dạo Hồ Gươm và phố cổ", "Tham quan · Hà Nội",
                "Bắt đầu ở Hồ Hoàn Kiếm, ghé đền Ngọc Sơn rồi đi bộ qua các phố quanh chợ Đồng Xuân. Chọn một điểm nghỉ giữa buổi để có thời gian thưởng thức cà phê.")
    };

    private void selectExplore(String area, int category) {
        exploreCity = area;
        exploreCategory = category;
        exploreQuery = "";
        showTab(EXPLORE);
    }

    private void exploreGuideStrip(LinearLayout parent, boolean tips, boolean link) {
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        line(header, tips ? "Hướng dẫn du lịch" : "Cẩm nang du lịch", 22, NAVY, true)
                .setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        if (link) header.addView(action("Tất cả", PAGE, BLUE, () -> selectExplore(exploreCity, 1)));
        parent.addView(header);
        line(parent, tips ? "Mẹo đi lại, ăn uống và chuẩn bị hành lý" : "Lịch trình gợi ý từ Travel VN", 14, MUTED, false);
        gap(parent, 12);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout cards = row();
        for (ExploreStory story : tips ? EXPLORE_TIPS : EXPLORE_ITINERARIES) {
            LinearLayout card = column();
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(224), -2);
            size.rightMargin = dp(12);
            cards.addView(card, size);
            FrameLayout cover = exploreCover(story.image(), 150);
            TextView badge = new TextView(this);
            badge.setText("Nổi bật");
            badge.setTextColor(NAVY);
            badge.setTextSize(12);
            badge.setPadding(dp(11), dp(5), dp(11), dp(5));
            badge.setBackground(rounded(WHITE, 20));
            FrameLayout.LayoutParams badgeSize = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            badgeSize.setMargins(dp(9), dp(9), 0, 0);
            cover.addView(badge, badgeSize);
            card.addView(cover, new LinearLayout.LayoutParams(-1, dp(150)));
            gap(card, 8);
            line(card, story.title(), 16, NAVY, true).setMinLines(2);
            line(card, story.subtitle(), 13, MUTED, false);
            gap(card, 4);
            line(card, "✈  Travel VN", 12, BLUE, true);
            card.setFocusable(true);
            card.setOnClickListener(view -> openExploreStory(story));
        }
        scroll.addView(cards);
        parent.addView(scroll);
    }

    private FrameLayout exploreCover(String key, int height) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(rounded(TINT, height < 80 ? 14 : 20));
        frame.setClipToOutline(true);
        ExplorePhoto photo = ExplorePhoto.lookup(key);
        if (photo != null) {
            ImageView image = new ImageView(this);
            ExplorePhoto.bind(image, photo.image());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else frame.addView(new TravelIcon(this, 2, BLUE), new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        return frame;
    }

    private void openExploreStory(ExploreStory story) {
        LinearLayout panel = column();
        panel.setPadding(dp(18), 0, dp(18), dp(12));
        panel.addView(exploreCover(story.image(), 170), new LinearLayout.LayoutParams(-1, dp(170)));
        ExplorePhoto photo = ExplorePhoto.lookup(story.image());
        if (photo != null) panel.addView(action(photo.author() + " · " + photo.license(), WHITE, BLUE,
                () -> openLink(photo.url())));
        line(panel, story.summary(), 15, NAVY, false);
        new AlertDialog.Builder(this).setTitle(story.title()).setView(panel).setNegativeButton("Đóng", null)
                .setPositiveButton("Xem khu vực", (dialog, which) -> selectExplore(story.area(), 0)).show();
    }

    private void exploreHighlights(LinearLayout parent) {
        line(parent, "Điểm đến nổi bật", 22, NAVY, true);
        gap(parent, 10);
        String[][] picks = {
            {"Đà Lạt", "Đà Lạt", "Dạo hồ Xuân Hương và ghé những quán cà phê bên sườn đồi."},
            {"Hà Giang", "ha_giang", "Qua cao nguyên đá Đồng Văn, theo đường đèo xuống sông Nho Quế."},
            {"Hà Nội", "ho_hoan_kiem", "Dạo phố cổ, ghé Hồ Gươm và các di tích giữa lòng thủ đô."},
            {"Cao Bằng", "cao_bang", "Khám phá thác Bản Giốc và những thung lũng núi đá vôi."},
            {"Đà Nẵng", "Đà Nẵng", "Dạo biển Mỹ Khê, ngắm sông Hàn và khám phá bán đảo Sơn Trà."}
        };
        for (int i = 0; i < picks.length; i++) {
            String[] pick = picks[i];
            LinearLayout entry = row();
            entry.setGravity(Gravity.CENTER_VERTICAL);
            entry.setPadding(0, dp(10), 0, dp(10));
            line(entry, Integer.toString(i + 1), 26, BLUE, true).setWidth(dp(36));
            entry.addView(exploreCover(pick[1], 65), new LinearLayout.LayoutParams(dp(65), dp(65)));
            LinearLayout copy = column();
            copy.setPadding(dp(12), 0, 0, 0);
            line(copy, pick[0], 17, NAVY, true);
            TextView description = line(copy, pick[2], 14, MUTED, false);
            description.setMaxLines(2);
            description.setEllipsize(TextUtils.TruncateAt.END);
            entry.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            entry.setFocusable(true);
            entry.setOnClickListener(view -> selectExplore(pick[0], 0));
            parent.addView(entry);
            View divider = new View(this);
            divider.setBackgroundColor(BORDER);
            parent.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        parent.addView(action("Xem thêm điểm đến", PAGE, BLUE,
                () -> startActivity(new Intent(this, ProvinceActivity.class))));
    }

    private static String exploreAreaNamed(String name) {
        String keyword = PlaceFeed.areaKey(name);
        for (String area : DESTINATIONS) if (PlaceFeed.areaKey(area).equals(keyword)) return area;
        for (String area : ProvinceActivity.PROVINCES) if (PlaceFeed.areaKey(area).equals(keyword)) return area;
        return null;
    }

    private void exploreGuides(LinearLayout panel) {
        line(panel, "Cẩm nang", 24, NAVY, true);
        line(panel, "Gợi ý lịch trình và kinh nghiệm từ Travel VN", 14, MUTED, false);
        gap(panel, 13);
        String filter = TravelCatalog.fold(exploreQuery);
        int count = 0;
        for (TravelCatalog.Destination city : TravelCatalog.DESTINATIONS) {
            if (!TravelCatalog.fold(city.name()).contains(filter)) continue;
            count++;
            LinearLayout item = row();
            item.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout thumbnail = column();
            thumbnail.setBackground(rounded(TINT, 16));
            thumbnail.setClipToOutline(true);
            addPhoto(thumbnail, city, 78);
            item.addView(thumbnail, new LinearLayout.LayoutParams(dp(84), dp(78)));
            LinearLayout description = column();
            description.setPadding(dp(12), 0, 0, 0);
            line(description, "Cẩm nang " + city.name(), 17, NAVY, true);
            line(description, city.description(), 13, MUTED, false);
            item.addView(description, new LinearLayout.LayoutParams(0, -2, 1));
            item.setFocusable(true);
            item.setOnClickListener(view -> {
                if (city.name().equals("Ninh Bình")) { openTrip(SAMPLE, GUIDE); return; }
                new AlertDialog.Builder(this).setTitle("Cẩm nang " + city.name())
                        .setMessage(city.description() + "\n\nĂn uống\n" + city.food() + "\n\nChỗ ở\n" + city.stay())
                        .setNegativeButton("Đóng", null)
                        .setPositiveButton("Lên kế hoạch", (dialog, which) -> createTrip(city.name())).show();
            });
            panel.addView(item);
            gap(panel, 14);
        }
        if (count == 0) line(panel, "Chưa có cẩm nang cho từ khóa này.", 14, MUTED, false);
    }

    private void places(boolean showAll) {
        places(content, showAll);
    }

    private void places(LinearLayout parent, boolean showAll) {
        int shown = 0;
        String city = trip != null ? trip.destination() : tab == HOME ? "Ninh Bình" : exploreCity;
        for (TravelCatalog.Place spot : TravelCatalog.PLACES) {
            if (!city.isEmpty() && !TravelCatalog.fold(city).equals(TravelCatalog.fold(spot.city()))) continue;
            if (!discoverFilter.equals("Tất cả") && !discoverFilter.equals(spot.category())) continue;
            LinearLayout entry = card(parent, WHITE);
            line(entry, spot.category() + " · " + spot.city(), 11, GREEN, true);
            line(entry, spot.name(), 16, NAVY, true);
            if (showAll) line(entry, spot.tip(), 14, MUTED, false);
            if (showAll) entry.addView(action("Xem trên Google Maps", WHITE, BLUE, () -> openMaps(spot.name() + " " + spot.city())));
            if (trip != null) entry.addView(action("+  Thêm vào ngày " + (day + 1), TINT, BLUE, () -> {
                List<String> list = activities(trip, day);
                if (list.stream().anyMatch(activity -> activityTitle(activity).equals(spot.name()))) {
                    notifyUser("Điểm này đã có trong lịch ngày " + (day + 1) + ".");
                    return;
                }
                list.add("09:00   " + spot.name());
                if (saveActivities(list)) openTripDay();
            }));
            else if (showAll) {
                String key = "bookmark:" + spot.city() + ":" + spot.name();
                TextView bookmark = action(storage.getBoolean(key, false) ? "★ Đã lưu" : "☆ Lưu địa điểm", TINT, BLUE, () -> {});
                bookmark.setOnClickListener(view -> {
                    boolean saved = !storage.getBoolean(key, false);
                    storage.edit().putBoolean(key, saved).apply();
                    bookmark.setText(saved ? "★ Đã lưu" : "☆ Lưu địa điểm");
                });
                entry.addView(bookmark);
            }
            if (++shown >= 2 && !showAll) break;
        }
        if (shown == 0) line(card(parent, WHITE), "Chưa có địa điểm thuộc mục này.", 14, MUTED, false);
    }

    private void openMaps(String query) {
        openLink("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query));
    }

    private void guide() {
        Trip currentTrip = trip;
        String area = currentTrip.destination();
        RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(area);
        Locale vi = Locale.forLanguageTag("vi-VN");

        line(content, "Cẩm nang " + area, 20, NAVY, true);
        line(content, "Đặc sản, giá tham khảo, quán ăn & chỗ ở gần lịch trình", 14, MUTED, false);
        gap(content, 12);

        // Specialties & prices
        line(content, "🍜 Đặc sản nên thử & giá tham khảo", 18, NAVY, true);
        gap(content, 8);
        for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
            LinearLayout c = card(content, WHITE);
            LinearLayout top = row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView nameView = line(top, spec.name(), 15, NAVY, true);
            nameView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView priceBadge = new TextView(this);
            priceBadge.setText(spec.price());
            priceBadge.setTextSize(11);
            priceBadge.setTextColor(GREEN);
            priceBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            priceBadge.setBackground(rounded(0xFFE7F6EC, 12));
            priceBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
            top.addView(priceBadge);
            c.addView(top);
            line(c, spec.note(), 13, MUTED, false);
            gap(c, 4);
            LinearLayout btns = row();
            btns.addView(action("Tìm quán ngon", PAGE, BLUE, () -> openMaps(spec.name() + " ngon " + area)),
                    new LinearLayout.LayoutParams(0, -2, 1));
            TextView addDish = action("+ Ngày " + (day + 1), TINT, NAVY, () -> {
                List<String> list = activities(currentTrip, day);
                String entryName = "Thử " + spec.name();
                if (list.stream().anyMatch(a -> activityTitle(a).equals(entryName))) {
                    notifyUser("Món này đã có trong lịch ngày " + (day + 1) + ".");
                    return;
                }
                list.add("12:00   " + entryName);
                if (saveActivities(list)) notifyUser("Đã thêm \"" + entryName + "\" vào Ngày " + (day + 1));
            });
            LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, -2, 1);
            addLp.setMarginStart(dp(8));
            btns.addView(addDish, addLp);
            c.addView(btns);
        }

        // Stay estimate
        gap(content, 8);
        line(content, "🏨 Chỗ ở & giá phòng tham khảo", 18, NAVY, true);
        gap(content, 8);
        LinearLayout stayBox = card(content, 0xFFFFF0E4);
        line(stayBox, "Nhà nghỉ / Homestay:  " + areaGuide.stay().budgetRange(), 14, NAVY, true);
        line(stayBox, "Khách sạn 3–4★:  " + areaGuide.stay().hotelRange(), 14, NAVY, true);
        gap(stayBox, 4);
        line(stayBox, areaGuide.stay().areaTip(), 13, MUTED, false);
        gap(stayBox, 6);
        stayBox.addView(action("Tra giá phòng theo ngày trên Google Hotels", WHITE, BLUE,
                () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + area + ", Việt Nam"))));

        // Nearby food & stays around the trip's actual stops
        LinearLayout nearbyBox = column();
        content.addView(nearbyBox);
        List<String> plannedStops = new ArrayList<>();
        for (int d = 0; d < currentTrip.days(); d++) {
            for (String act : activities(currentTrip, d)) plannedStops.add(activityTitle(act));
        }
        new Thread(() -> {
            PlaceIndex.Coords center = PlaceIndex.centroid(getApplicationContext(), area, plannedStops);
            if (center == null) return;
            java.util.Set<String> exclude = new java.util.HashSet<>();
            for (String s : plannedStops) exclude.add(TravelCatalog.fold(s));
            List<PlaceIndex.NearbyPlace> nearFood = PlaceIndex.nearest(getApplicationContext(), area, "Ăn uống",
                    center.lat(), center.lon(), 10_000, 4, exclude);
            List<PlaceIndex.NearbyPlace> nearStays = PlaceIndex.nearest(getApplicationContext(), area, "Chỗ ở",
                    center.lat(), center.lon(), 12_000, 4, exclude);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !nearbyBox.isAttachedToWindow()) return;
                if (!nearFood.isEmpty()) {
                    gap(nearbyBox, 8);
                    line(nearbyBox, "🍽️ Quán ăn gần lịch trình của bạn", 18, NAVY, true);
                    gap(nearbyBox, 8);
                    for (PlaceIndex.NearbyPlace item : nearFood) {
                        PlaceIndex.Entry e = item.entry();
                        LinearLayout c = card(nearbyBox, WHITE);
                        line(c, e.title(), 15, NAVY, true);
                        line(c, String.format(vi, "Cách %.1f km · %s", item.distanceMeters() / 1000.0, e.category().replace("|", " · ")),
                                12, BLUE, false);
                        LinearLayout btns = row();
                        btns.addView(action("Bản đồ", PAGE, BLUE, () -> openMaps(e.title() + " " + e.area())),
                                new LinearLayout.LayoutParams(0, -2, 1));
                        TextView addBtn = action("+ Ngày " + (day + 1), TINT, NAVY, () -> {
                            List<String> list = activities(currentTrip, day);
                            if (list.stream().anyMatch(a -> activityTitle(a).equals(e.title()))) {
                                notifyUser("Điểm này đã có trong lịch ngày " + (day + 1) + ".");
                                return;
                            }
                            list.add("12:00   " + e.title());
                            if (saveActivities(list)) {
                                if (e.hasLocation()) saveStopCoords(currentTrip.id(), e.title(), e.lat(), e.lon());
                                notifyUser("Đã thêm \"" + e.title() + "\" vào Ngày " + (day + 1));
                            }
                        });
                        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, -2, 1);
                        addLp.setMarginStart(dp(8));
                        btns.addView(addBtn, addLp);
                        c.addView(btns);
                    }
                }
                if (!nearStays.isEmpty()) {
                    gap(nearbyBox, 8);
                    line(nearbyBox, "🛏️ Khách sạn & nhà nghỉ gần lịch trình", 18, NAVY, true);
                    gap(nearbyBox, 8);
                    for (PlaceIndex.NearbyPlace item : nearStays) {
                        PlaceIndex.Entry e = item.entry();
                        LinearLayout c = card(nearbyBox, WHITE);
                        line(c, e.title(), 15, NAVY, true);
                        line(c, String.format(vi, "Cách %.1f km · %s", item.distanceMeters() / 1000.0, areaGuide.stay().budgetRange()),
                                12, MUTED, false);
                        LinearLayout btns = row();
                        btns.addView(action("Tra giá", PAGE, BLUE,
                                () -> openLink("https://www.google.com/travel/hotels?q=" + Uri.encode(e.title() + " " + e.area() + ", Việt Nam"))),
                                new LinearLayout.LayoutParams(0, -2, 1));
                        TextView saveStay = action("Lưu làm chỗ ở", TINT, NAVY, () -> {
                            if (currentTrip.startAt() > 0) {
                                SharedPreferences.Editor ed = storage.edit();
                                for (int d = 0; d < currentTrip.days(); d++) {
                                    ed.putString("lodging:" + currentTrip.id() + ":" + dateText(addDays(currentTrip.startAt(), d), "yyyy-MM-dd"), e.title());
                                }
                                ed.apply();
                                notifyUser("Đã lưu \"" + e.title() + "\" làm chỗ ở cho chuyến đi.");
                            } else {
                                notifyUser("Đặt ngày khởi hành trong mục Sửa chuyến đi để lưu chỗ ở theo đêm.");
                            }
                        });
                        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, -2, 1);
                        saveLp.setMarginStart(dp(8));
                        btns.addView(saveStay, saveLp);
                        c.addView(btns);
                    }
                }
            });
        }, "travel-guide-nearby").start();

        gap(content, 12);
        line(content, "💬 Hỏi nhanh trợ lý", 18, NAVY, true);
        gap(content, 8);
        for (String[] item : new String[][]{
                {"Di chuyển", "Gợi ý phương tiện và cách đi lại ở " + area},
                {"Ăn uống", "Món địa phương và quán ăn ngon ở " + area},
                {"Chỗ ở", "Nên ở khu vực nào tại " + area + " để tiện di chuyển?"},
                {"Mẹo đi chơi", "Cần lưu ý gì trước khi đi " + area + "?"}
        }) {
            LinearLayout row = card(content, WHITE);
            line(row, item[0], 16, NAVY, true);
            row.addView(action("Hỏi trợ lý  ›", TINT, BLUE, () -> openAssistant(currentTrip, item[1])));
        }
    }

    private void memories() {
        heading("NHẬT KÝ & KỶ NIỆM", "Kỷ niệm");
        visitedCard();
        line(content, "Nhật ký", 19, NAVY, true);
        gap(content, 8);
        for (int i = trips.size() - 1; i >= 0; i--) {
            Trip item = trips.get(i);
            int notes = savedArray("journal:" + item.id()).length();
            LinearLayout entry = card(content, WHITE);
            line(entry, item.title(), 16, NAVY, true);
            line(entry, notes + " ghi chép", 13, MUTED, false);
            entry.addView(action("Viết nhật ký", TINT, NAVY, () -> openTrip(item, JOURNAL)));
        }
        content.addView(action("Tạo chuyến đi", NAVY, WHITE, this::createTrip));
    }

    private void visitedCard() {
        LinkedHashSet<String> locations = visitedProvinces();
        LinearLayout visited = card(content, 0xFFE7F6EC);
        line(visited, "Nơi bạn đã đi", 17, NAVY, true);
        gap(visited, 5);
        line(visited, locations.size() + "/" + ProvinceActivity.PROVINCES.length + " tỉnh thành", 27, NAVY, true);
        line(visited, locations.isEmpty() ? "Đánh dấu những nơi bạn từng đến, kể cả trước khi dùng Travel VN."
                : TextUtils.join(" · ", locations), 14, MUTED, false);
        gap(visited, 10);
        visited.addView(action("Đánh dấu nơi đã đi", WHITE, NAVY, this::markVisited));
    }

    private LinkedHashSet<String> visitedProvinces() {
        LinkedHashSet<String> provinces = new LinkedHashSet<>();
        for (String place : storage.getStringSet("visited", java.util.Collections.emptySet())) {
            provinces.add(switch (place) {
                case "Phú Quốc" -> "Kiên Giang";
                case "Huế" -> "Thừa Thiên Huế";
                case "Sa Pa" -> "Lào Cai";
                case "Đà Lạt" -> "Lâm Đồng";
                case "Hội An" -> "Quảng Nam";
                default -> place;
            });
        }
        return provinces;
    }

    private void markVisited() {
        String[] names = ProvinceActivity.PROVINCES;
        LinkedHashSet<String> selected = visitedProvinces();
        boolean[] checked = new boolean[names.length];
        for (int i = 0; i < names.length; i++) checked[i] = selected.contains(names[i]);
        new AlertDialog.Builder(this).setTitle("Nơi bạn đã đi")
                .setMultiChoiceItems(names, checked, (dialog, index, value) -> {
                    if (value) selected.add(names[index]); else selected.remove(names[index]);
                }).setNegativeButton("Hủy", null).setPositiveButton("Lưu", (dialog, which) -> {
                    storage.edit().putStringSet("visited", selected).apply();
                    showTab(tab);
                }).show();
    }

    private void calendar() {
        heading("DÒNG THỜI GIAN", "Lịch chuyến đi");
        long todayStart = startOfToday();
        List<Trip> ongoing = new ArrayList<>();
        List<Trip> upcoming = new ArrayList<>();
        List<Trip> unscheduled = new ArrayList<>();
        List<Trip> finished = new ArrayList<>();
        for (Trip item : trips) {
            if (item.id().isEmpty()) continue;
            if (item.startAt() == 0) {
                unscheduled.add(item);
                continue;
            }
            long endDay = addDays(item.startAt(), Math.max(0, item.days() - 1));
            if (todayStart >= item.startAt() && todayStart <= endDay) ongoing.add(item);
            else if (item.startAt() > todayStart) upcoming.add(item);
            else finished.add(item);
        }
        upcoming.sort(java.util.Comparator.comparingLong(Trip::startAt));
        finished.sort(java.util.Comparator.comparingLong(Trip::startAt).reversed());

        if (!ongoing.isEmpty()) {
            line(content, "Đang diễn ra", 16, GREEN, true);
            gap(content, 6);
            for (Trip item : ongoing) {
                int curDay = (int) Math.max(0, Math.min(item.days() - 1, (todayStart - item.startAt()) / 86_400_000L));
                calendarTripCard(item, "Đang đi · Ngày " + (curDay + 1) + "/" + item.days(), GREEN, 0xFFE7F6EC, curDay);
            }
        }
        if (!upcoming.isEmpty()) {
            line(content, "Sắp khởi hành", 16, BLUE, true);
            gap(content, 6);
            for (Trip item : upcoming) {
                long daysLeft = Math.max(1, (item.startAt() - todayStart + 86_399_999L) / 86_400_000L);
                calendarTripCard(item, "Còn " + daysLeft + " ngày", BLUE, TINT, 0);
            }
        }
        if (!unscheduled.isEmpty()) {
            line(content, "Chưa chọn ngày", 16, NAVY, true);
            gap(content, 6);
            for (Trip item : unscheduled) calendarTripCard(item, "Chưa đặt ngày", MUTED, PAGE, 0);
        }
        if (!finished.isEmpty()) {
            line(content, "Đã hoàn thành", 16, MUTED, true);
            gap(content, 6);
            for (Trip item : finished) calendarTripCard(item, "Đã kết thúc", MUTED, PAGE, 0);
        }

        if (ongoing.isEmpty() && upcoming.isEmpty() && unscheduled.isEmpty() && finished.isEmpty()) {
            LinearLayout empty = card(content, WHITE);
            line(empty, "Bạn chưa có chuyến đi riêng nào.", 15, NAVY, true);
            line(empty, "Tạo chuyến mới để theo dõi lịch theo ngày, đếm ngược khởi hành và hành lý.", 13, MUTED, false);
            gap(empty, 8);
            empty.addView(action("+ Tạo chuyến đi mới", NAVY, WHITE, this::createTrip));
        }

        gap(content, 10);
        line(content, "Chuyến đi mẫu · " + SAMPLE.title(), 16, NAVY, true);
        gap(content, 6);
        for (int i = 0; i < SAMPLE.days(); i++) {
            int selected = i;
            LinearLayout entry = card(content, WHITE);
            line(entry, "NGÀY " + (i + 1) + "  ·  " + (12 + i) + " THG 12  ·  " + SAMPLE.destination(), 12, BLUE, true);
            line(entry, DAY_NAMES[i], 15, NAVY, true);
            entry.addView(action("Xem lịch ngày " + (i + 1), TINT, BLUE, () -> {
                trip = SAMPLE;
                day = selected;
                openTripDay();
            }));
        }
    }

    private void calendarTripCard(Trip item, String statusBadge, int badgeTextColor, int badgeBg, int focusDay) {
        LinearLayout entry = card(content, WHITE);
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        String dateInfo = tripDates(item).isEmpty() ? item.days() + " ngày" : tripDates(item) + " · " + item.days() + " ngày";
        TextView meta = line(top, dateInfo + " · " + item.destination(), 12, BLUE, true);
        meta.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = new TextView(this);
        badge.setText(statusBadge);
        badge.setTextSize(11);
        badge.setTextColor(badgeTextColor);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setBackground(rounded(badgeBg, 12));
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        top.addView(badge);
        entry.addView(top);

        line(entry, item.title(), 16, NAVY, true);
        int totalStops = 0;
        for (int d = 0; d < item.days(); d++) totalStops += activities(item, d).size();
        JSONArray expArr = savedArray(item.id().isEmpty() ? "expenses" : "expenses:" + item.id());
        long spent = 0;
        for (int i = 0; i < expArr.length(); i++) {
            JSONObject obj = expArr.optJSONObject(i);
            if (obj != null) spent += obj.optLong("amount");
        }
        String statsLine = totalStops + " điểm lịch trình · Hành lý " + packedCount(item) + "/" + packingTotal(item)
                + (spent > 0 ? " · Đã chi " + money(spent) : "");
        line(entry, statsLine, 12, MUTED, false);
        gap(entry, 8);

        LinearLayout btns = row();
        btns.addView(action("Xem lịch ngày " + (focusDay + 1), TINT, BLUE, () -> openTrip(item, PLAN, focusDay)),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView packBtn = action("Hành lý", PAGE, NAVY, () -> packing(item));
        LinearLayout.LayoutParams packLp = new LinearLayout.LayoutParams(-2, -2);
        packLp.setMarginStart(dp(8));
        btns.addView(packBtn, packLp);
        entry.addView(btns);
    }

    private long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private String dayTitle(Trip item, int index) {
        if (item.destination().equalsIgnoreCase("Ninh Bình") && index < DAY_NAMES.length) return DAY_NAMES[index];
        if (index == 0) return "Đến " + item.destination() + " và khám phá";
        if (index == item.days() - 1) return "Tận hưởng buổi cuối và trở về";
        return item.interests().isEmpty() ? "Khám phá địa phương" : item.interests();
    }

    private String activityKey(Trip item, int index) {
        return "plan:" + item.id() + ":" + index;
    }

    private List<String> activities(Trip item, int index) {
        List<String> result = new ArrayList<>();
        TravelDb db = TravelDb.get(this);
        if (db.hasSavedActivities(item.id(), index)) {
            return db.loadActivities(item.id(), index);
        }
        String key = activityKey(item, index);
        if (storage.contains(key)) {
            JSONArray saved = savedArray(key);
            for (int i = 0; i < saved.length(); i++) result.add(saved.optString(i));
            return result;
        } else if (!item.stops().isEmpty()) {
            for (int i = index; i < item.stops().size(); i += item.days()) {
                result.add(String.format(Locale.ROOT, "%02d:00   %s", 9 + 2 * (i / item.days()), item.stops().get(i)));
            }
        } else if (item.manual()) {
            return result;
        } else if (item.destination().equalsIgnoreCase("Ninh Bình") && index < PLACES.length) {
            java.util.Collections.addAll(result, PLACES[index]);
        } else if (TravelCatalog.destination(item.destination()) != null) {
            List<TravelCatalog.Place> suggestions = new ArrayList<>();
            for (TravelCatalog.Place stop : TravelCatalog.PLACES) {
                if (TravelCatalog.fold(stop.city()).equals(TravelCatalog.fold(item.destination()))) suggestions.add(stop);
            }
            for (int i = index; i < suggestions.size(); i += item.days()) {
                result.add(String.format(Locale.ROOT, "%02d:00   %s", 9 + 2 * (i / item.days()), suggestions.get(i).name()));
            }
        } else {
            result.add("09:00   " + (index == 0 ? "Đến nơi và gửi hành lý" : "Khám phá " + item.destination()));
            result.add("12:00   Thưởng thức món địa phương");
            result.add(index == item.days() - 1 ? "15:00   Chuẩn bị về" : "15:00   Tự do tham quan");
        }
        return result;
    }

    private boolean saveActivities(List<String> list) {
        list.sort(String::compareTo);
        TravelDb.get(this).saveActivities(trip.id(), day, list);
        return writeArray(activityKey(trip, day), new JSONArray(list));
    }

    private void openTripDay() {
        section = PLAN;
        showTab(TRIPS);
    }

    private void editActivity(int index) {
        Trip currentTrip = trip;
        int currentDay = day;
        List<String> list = activities(currentTrip, currentDay);
        LinearLayout fields = column();
        fields.setPadding(dp(22), dp(8), dp(22), 0);
        EditText title = field(fields, "Tên hoạt động", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        final double[] pickedLat = {Double.NaN};
        final double[] pickedLon = {Double.NaN};

        TextView pickSpotBtn = action("📍 Chọn từ địa điểm gợi ý tại " + currentTrip.destination(), TINT, BLUE, () -> {
            notifyUser("Đang tải địa điểm gợi ý…");
            new Thread(() -> {
                List<PlaceIndex.Entry> candidates = new ArrayList<>();
                try {
                    candidates.addAll(PlaceIndex.search(getApplicationContext(), currentTrip.destination(), "Tất cả", ""));
                } catch (Exception ignored) {}
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (candidates.isEmpty()) {
                        notifyUser("Chưa có dữ liệu địa điểm gợi ý.");
                        return;
                    }
                    int count = Math.min(30, candidates.size());
                    String[] labels = new String[count];
                    for (int i = 0; i < count; i++) {
                        PlaceIndex.Entry e = candidates.get(i);
                        labels[i] = e.title() + "  ·  " + e.category().split("\\|", 2)[0];
                    }
                    new AlertDialog.Builder(this)
                            .setTitle("Chọn địa điểm tại " + currentTrip.destination())
                            .setItems(labels, (d, which) -> {
                                PlaceIndex.Entry chosen = candidates.get(which);
                                title.setText(chosen.title());
                                if (chosen.hasLocation()) {
                                    pickedLat[0] = chosen.lat();
                                    pickedLon[0] = chosen.lon();
                                }
                            })
                            .setNegativeButton("Đóng", null)
                            .show();
                });
            }, "travel-pick-activity-place").start();
        });
        pickSpotBtn.setMinHeight(dp(38));
        pickSpotBtn.setTextSize(12);
        fields.addView(pickSpotBtn);
        gap(fields, 10);

        line(fields, "Giờ (HH:mm)", 14, NAVY, true);
        LinearLayout timeRow = row();
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText time = new EditText(this);
        time.setHint("09:00");
        time.setInputType(InputType.TYPE_CLASS_TEXT);
        time.setSingleLine();
        GradientDrawable timeSurface = rounded(WHITE, 18);
        timeSurface.setStroke(dp(1), BORDER);
        time.setBackground(timeSurface);
        time.setMinHeight(dp(48));
        time.setPadding(dp(14), dp(8), dp(14), dp(8));
        time.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        time.setText(index < 0 ? "09:00" : activityTime(list.get(index)));
        if (index >= 0) title.setText(activityTitle(list.get(index)));
        timeRow.addView(time, new LinearLayout.LayoutParams(0, -2, 1));
        TextView pickTime = action("Chọn giờ", TINT, BLUE, () -> {
            int h = 9, m = 0;
            String current = time.getText().toString().trim();
            if (current.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) {
                h = Integer.parseInt(current.substring(0, 2));
                m = Integer.parseInt(current.substring(3, 5));
            }
            new TimePickerDialog(this, (view, hourOfDay, minute) ->
                    time.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute)), h, m, true).show();
        });
        LinearLayout.LayoutParams pickParams = new LinearLayout.LayoutParams(-2, -2);
        pickParams.setMarginStart(dp(8));
        timeRow.addView(pickTime, pickParams);
        fields.addView(timeRow);
        gap(fields, 10);

        Spinner dayPicker = null;
        if (currentTrip.days() > 1) {
            line(fields, "Ngày thực hiện", 14, NAVY, true);
            String[] dayLabels = new String[currentTrip.days()];
            for (int d = 0; d < currentTrip.days(); d++) dayLabels[d] = "Ngày " + (d + 1);
            dayPicker = new Spinner(this);
            ArrayAdapter<String> dayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, dayLabels);
            dayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            dayPicker.setAdapter(dayAdapter);
            dayPicker.setSelection(Math.min(currentDay, currentTrip.days() - 1));
            fields.addView(dayPicker, new LinearLayout.LayoutParams(-1, dp(46)));
            gap(fields, 8);
        }
        Spinner finalDayPicker = dayPicker;

        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(index < 0 ? "Thêm hoạt động" : "Chỉnh hoạt động")
                .setView(fields).setNegativeButton("Hủy", null).setPositiveButton("Lưu", null);
        if (index >= 0) builder.setNeutralButton("Xóa", null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(event -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String name = title.getText().toString().trim();
                String clock = time.getText().toString().trim();
                if (name.isEmpty()) { title.setError("Nhập tên hoạt động"); return; }
                if (!clock.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) { time.setError("Nhập giờ theo dạng 09:30"); return; }
                int targetDay = finalDayPicker != null ? finalDayPicker.getSelectedItemPosition() : currentDay;
                if (targetDay == currentDay) {
                    if (index >= 0) list.set(index, clock + "   " + name);
                    else list.add(clock + "   " + name);
                    if (!saveActivities(list)) return;
                } else {
                    if (index >= 0) {
                        list.remove(index);
                        TravelDb.get(this).saveActivities(currentTrip.id(), currentDay, list);
                        if (!writeArray(activityKey(currentTrip, currentDay), new JSONArray(list))) return;
                    }
                    List<String> targetList = activities(currentTrip, targetDay);
                    targetList.add(clock + "   " + name);
                    targetList.sort(String::compareTo);
                    TravelDb.get(this).saveActivities(currentTrip.id(), targetDay, targetList);
                    if (!writeArray(activityKey(currentTrip, targetDay), new JSONArray(targetList))) return;
                    day = targetDay;
                    notifyUser("Đã chuyển sang Ngày " + (targetDay + 1) + ".");
                }
                if (!Double.isNaN(pickedLat[0]) && !Double.isNaN(pickedLon[0])) {
                    saveStopCoords(currentTrip.id(), name, pickedLat[0], pickedLon[0]);
                }
                dialog.dismiss();
                openTripDay();
            });
            if (index >= 0) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(RED);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                    list.remove(index);
                    if (!saveActivities(list)) return;
                    dialog.dismiss();
                    notifyUser("Đã xóa hoạt động.");
                    openTripDay();
                });
            }
        });
        dialog.show();
    }

    private List<PackingItem> loadPacking(Trip item) {
        String key = "packing_items:" + item.id();
        List<PackingItem> result = new ArrayList<>();
        if (storage.contains(key)) {
            JSONArray saved = savedArray(key);
            for (int i = 0; i < saved.length(); i++) {
                JSONObject obj = saved.optJSONObject(i);
                if (obj == null) continue;
                String name = obj.optString("name").trim();
                if (!name.isEmpty()) result.add(new PackingItem(name, obj.optBoolean("checked")));
            }
            return result;
        }
        int mask = storage.getInt("packing:" + item.id(), 0);
        for (int i = 0; i < PACKING.length; i++) {
            result.add(new PackingItem(PACKING[i], (mask & (1 << i)) != 0));
        }
        return result;
    }

    private boolean savePacking(Trip item, List<PackingItem> items) {
        try {
            JSONArray array = new JSONArray();
            for (PackingItem entry : items) {
                array.put(new JSONObject().put("name", entry.name()).put("checked", entry.checked()));
            }
            return writeArray("packing_items:" + item.id(), array);
        } catch (JSONException error) {
            notifyUser("Chưa lưu được danh sách hành lý.");
            return false;
        }
    }

    private int packedCount(Trip item) {
        int count = 0;
        for (PackingItem entry : loadPacking(item)) if (entry.checked()) count++;
        return count;
    }

    private int packingTotal(Trip item) {
        return loadPacking(item).size();
    }

    private void packing(Trip item) {
        List<PackingItem> items = loadPacking(item);
        LinearLayout container = column();
        container.setPadding(dp(18), dp(8), dp(18), dp(4));

        // Live progress header
        TextView progressLabel = line(container, "", 13, NAVY, true);
        ProgressBar progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setProgressTintList(ColorStateList.valueOf(GREEN));
        container.addView(progressBar, new LinearLayout.LayoutParams(-1, dp(10)));
        gap(container, 8);

        LinearLayout addBar = row();
        addBar.setGravity(Gravity.CENTER_VERTICAL);
        EditText input = new EditText(this);
        input.setHint("Thêm món hành lý...");
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        GradientDrawable box = rounded(WHITE, 16);
        box.setStroke(dp(1), BORDER);
        input.setBackground(box);
        input.setMinHeight(dp(44));
        input.setPadding(dp(12), dp(6), dp(12), dp(6));
        addBar.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        TextView addBtn = action("+ Thêm", BLUE, WHITE, () -> {});
        addBtn.setMinHeight(dp(44));
        addBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-2, -2);
        addParams.setMarginStart(dp(8));
        addBar.addView(addBtn, addParams);
        container.addView(addBar);
        gap(container, 8);

        // Quick smart presets
        line(container, "Thêm nhanh theo chuyến đi", 11, MUTED, true);
        gap(container, 4);
        HorizontalScrollView presetStrip = new HorizontalScrollView(this);
        presetStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout presetRow = row();
        presetStrip.addView(presetRow);
        container.addView(presetStrip);
        gap(container, 8);

        ScrollView scroll = new ScrollView(this);
        LinearLayout listLayout = column();
        scroll.addView(listLayout);
        container.addView(scroll, new LinearLayout.LayoutParams(-1, dp(250)));

        Runnable updateProgress = () -> {
            int done = 0;
            for (PackingItem p : items) if (p.checked()) done++;
            int pct = items.isEmpty() ? 0 : (int) Math.round(done * 100.0 / items.size());
            progressLabel.setText("Đã chuẩn bị " + done + "/" + items.size() + " món (" + pct + "%)");
            progressBar.setProgress(pct);
        };

        final Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            updateProgress.run();
            listLayout.removeAllViews();
            if (items.isEmpty()) {
                line(listLayout, "Chưa có món hành lý nào. Thêm ở ô bên trên hoặc chọn bộ gợi ý.", 14, MUTED, false);
                return;
            }
            for (int i = 0; i < items.size(); i++) {
                int idx = i;
                PackingItem entry = items.get(i);
                LinearLayout rowView = row();
                rowView.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox check = new CheckBox(this);
                check.setText(entry.name());
                check.setTextColor(entry.checked() ? MUTED : NAVY);
                check.setChecked(entry.checked());
                if (entry.checked()) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                check.setMinHeight(dp(44));
                check.setOnCheckedChangeListener((btn, checked) -> {
                    items.set(idx, new PackingItem(entry.name(), checked));
                    savePacking(item, items);
                    check.setTextColor(checked ? MUTED : NAVY);
                    if (checked) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    else check.setPaintFlags(check.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    updateProgress.run();
                });
                rowView.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
                TextView removeBtn = action("×", WHITE, RED, () -> {
                    items.remove(idx);
                    savePacking(item, items);
                    renderRef[0].run();
                });
                removeBtn.setTextSize(18);
                removeBtn.setContentDescription("Xóa " + entry.name());
                rowView.addView(removeBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
                listLayout.addView(rowView);
            }
        };

        String[][] presets = {
                {"🏖️ Đi biển", "Đồ bơi", "Kem chống nắng", "Kính râm & mũ rộng vành", "Dép đi biển", "Túi chống nước điện thoại"},
                {"🏔️ Lên núi / lạnh", "Áo khoác ấm", "Giày thể thao chống trượt", "Khăn choàng & tất dày", "Son dưỡng / kem giữ ẩm"},
                {"🌧️ Mùa mưa", "Áo mưa gọn nhẹ / ô gấp", "Túi bọc giày chống ướt", "Túi zip bảo vệ đồ điện tử"},
                {"🔌 Công nghệ", "Sạc dự phòng", "Ổ cắm chia nhiều cổng", "Tai nghe", "Cáp sạc dự phòng"}
        };
        for (String[] preset : presets) {
            TextView chip = action(preset[0], TINT, BLUE, () -> {
                int addedCount = 0;
                for (int k = 1; k < preset.length; k++) {
                    String candidate = preset[k];
                    String folded = TravelCatalog.fold(candidate);
                    boolean exists = items.stream().anyMatch(p -> TravelCatalog.fold(p.name()).equals(folded));
                    if (!exists) {
                        items.add(new PackingItem(candidate, false));
                        addedCount++;
                    }
                }
                if (addedCount > 0 && savePacking(item, items)) {
                    renderRef[0].run();
                    notifyUser("Đã thêm " + addedCount + " món từ bộ " + preset[0] + ".");
                } else {
                    notifyUser("Các món trong bộ " + preset[0] + " đã có sẵn.");
                }
            });
            chip.setMinHeight(dp(34));
            chip.setTextSize(12);
            chip.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.setMarginEnd(dp(6));
            presetRow.addView(chip, clp);
        }

        addBtn.setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) { input.setError("Nhập tên món hành lý"); return; }
            items.add(new PackingItem(name, false));
            if (savePacking(item, items)) {
                input.setText("");
                renderRef[0].run();
            }
        });
        renderRef[0].run();

        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Hành lý · " + item.title())
                .setView(container).setPositiveButton("Xong", null).create();
        dialog.setOnDismissListener(d -> { if (!isFinishing() && !isDestroyed()) showTab(tab); });
        dialog.show();
    }

    private void documents(Trip item) {
        String key = "docs:" + item.id();
        LinearLayout container = column();
        container.setPadding(dp(18), dp(8), dp(18), dp(4));
        ScrollView scroll = new ScrollView(this);
        LinearLayout listLayout = column();
        scroll.addView(listLayout);
        container.addView(scroll);

        final Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            listLayout.removeAllViews();
            JSONArray docs = savedArray(key);
            if (docs.length() == 0) {
                line(listLayout, "Lưu vé, xác nhận đặt phòng và tài liệu của chuyến đi.", 14, MUTED, false);
                return;
            }
            for (int i = 0; i < docs.length(); i++) {
                int idx = i;
                JSONObject doc = docs.optJSONObject(i);
                if (doc == null) continue;
                String docTitle = doc.optString("title", "Tài liệu");
                String docUri = doc.optString("uri");
                LinearLayout rowView = row();
                rowView.setGravity(Gravity.CENTER_VERTICAL);
                rowView.setPadding(dp(4), dp(2), dp(4), dp(2));
                TextView openBtn = action("📄  " + docTitle, PAGE, NAVY, () -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(docUri))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (ActivityNotFoundException | SecurityException error) {
                        notifyUser("Không mở được tài liệu này.");
                    }
                });
                openBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                openBtn.setPadding(dp(12), dp(8), dp(8), dp(8));
                rowView.addView(openBtn, new LinearLayout.LayoutParams(0, -2, 1));
                TextView deleteBtn = action("×", WHITE, RED, () -> new AlertDialog.Builder(this)
                        .setTitle("Xóa tài liệu?")
                        .setMessage("Xóa \"" + docTitle + "\" khỏi chuyến đi này?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) -> {
                            JSONArray current = savedArray(key);
                            if (idx < current.length()) {
                                current.remove(idx);
                                if (writeArray(key, current)) {
                                    notifyUser("Đã xóa tài liệu.");
                                    renderRef[0].run();
                                }
                            }
                        }).show());
                deleteBtn.setTextSize(18);
                deleteBtn.setContentDescription("Xóa " + docTitle);
                LinearLayout.LayoutParams delParams = new LinearLayout.LayoutParams(dp(44), dp(44));
                delParams.setMarginStart(dp(6));
                rowView.addView(deleteBtn, delParams);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                rowParams.bottomMargin = dp(6);
                listLayout.addView(rowView, rowParams);
            }
        };
        renderRef[0].run();

        new AlertDialog.Builder(this).setTitle("Tài liệu · " + item.title())
                .setView(container)
                .setNegativeButton("Đóng", null)
                .setPositiveButton("Thêm tài liệu", (popup, which) -> {
                    documentKey = key;
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                                .addCategory(Intent.CATEGORY_OPENABLE), 8);
                    } catch (ActivityNotFoundException error) {
                        notifyUser("Thiết bị chưa có trình chọn tài liệu.");
                    }
                }).show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ACCOUNT_REQUEST) {
            showTab(tab);
            return;
        }
        if (request == ROUTE_REQUEST) {
            if (result == RESULT_OK) {
                TravelDb.get(this).syncFromPrefs(storage);
                showTab(tab);
            }
            return;
        }
        if (request == JOURNAL_PHOTO_REQUEST) {
            handleJournalPhotoResult(result, data);
            return;
        }
        if (request == EXPORT_BACKUP_REQUEST) {
            handleExportBackup(result, data);
            return;
        }
        if (request == IMPORT_BACKUP_REQUEST) {
            handleImportBackup(result, data);
            return;
        }
        if (request == EXPORT_PDF_REQUEST) {
            handleExportPdf(result, data);
            return;
        }
        if (request != 8 || result != RESULT_OK || data == null || data.getData() == null || documentKey == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String name = "Tài liệu";
            try (android.database.Cursor cursor = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
            }
            JSONArray docs = savedArray(documentKey);
            docs.put(new JSONObject().put("uri", uri.toString()).put("title", name));
            if (writeArray(documentKey, docs)) notifyUser("Đã lưu tài liệu");
        } catch (JSONException | SecurityException error) {
            notifyUser("Chưa lưu được tài liệu.");
        } finally {
            documentKey = null;
        }
    }

    private void members() {
        Trip selected = trip;
        String[] current = people(selected);
        String[] labels = new String[current.length];
        for (int i = 0; i < current.length; i++) labels[i] = current[i] + "  (chạm để đổi tên)";
        new AlertDialog.Builder(this).setTitle("Thành viên · " + selected.people() + " người")
                .setItems(labels, (dialog, index) -> renameMember(selected, index, current))
                .setNegativeButton("Đóng", null)
                .setPositiveButton("Chia sẻ kế hoạch", (dialog, which) -> shareTrip(selected)).show();
    }

    private void renameMember(Trip selected, int index, String[] currentNames) {
        LinearLayout fields = column();
        fields.setPadding(dp(22), dp(8), dp(22), 0);
        EditText input = field(fields, "Tên thành viên", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 40);
        input.setText(currentNames[index]);
        input.setSelection(currentNames[index].length());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Đổi tên thành viên")
                .setView(fields).setNegativeButton("Hủy", null).setPositiveButton("Lưu", null).create();
        dialog.setOnShowListener(event -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String next = input.getText().toString().trim();
            if (next.isEmpty()) { input.setError("Nhập tên thành viên"); return; }
            currentNames[index] = next;
            JSONArray updated = new JSONArray();
            for (String memberName : currentNames) updated.put(memberName);
            if (!writeArray("members:" + selected.id(), updated)) return;
            dialog.dismiss();
            notifyUser("Đã cập nhật tên thành viên.");
            showTab(tab);
            members();
        }));
        dialog.show();
    }

    private void shareTrip(Trip item) {
        String[] choices = {"Chia sẻ văn bản nhanh (Zalo, tin nhắn…)", "Xuất báo cáo PDF (.pdf) gồm lịch & công nợ"};
        new AlertDialog.Builder(this)
                .setTitle("Chia sẻ · " + item.title())
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        StringBuilder plan = new StringBuilder(item.title() + "\n" + tripMeta(item));
                        for (int i = 0; i < item.days(); i++) plan.append("\n\nNgày ").append(i + 1).append("\n")
                                .append(TextUtils.join("\n", activities(item, i)));
                        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, plan.toString()), "Chia sẻ kế hoạch"));
                        storage.edit().putBoolean("openedSharePlan", true).apply();
                        if (tab == HOME) showTab(HOME);
                    } else {
                        startExportPdf(item);
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void startExportPdf(Trip item) {
        pendingPdfTrip = item;
        String slug = TravelCatalog.fold(item.title()).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) slug = "chuyen-di";
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/pdf")
                    .putExtra(Intent.EXTRA_TITLE, "travel-vn-" + slug + ".pdf"), EXPORT_PDF_REQUEST);
        } catch (ActivityNotFoundException error) {
            pendingPdfTrip = null;
            notifyUser("Thiết bị chưa có trình lưu tệp PDF.");
        }
    }

    private void handleExportPdf(int result, Intent data) {
        Trip target = pendingPdfTrip;
        pendingPdfTrip = null;
        if (result != RESULT_OK || data == null || data.getData() == null || target == null) return;
        Uri uri = data.getData();
        String subtitle = target.destination() + "  ·  " + tripMeta(target)
                + (tripDates(target).isEmpty() ? "" : "  ·  " + tripDates(target))
                + (target.budget() > 0 ? "  ·  Ngân sách " + money(target.budget()) : "");
        List<TripPdfExporter.Section> sections = new ArrayList<>();

        // 1. Itinerary days
        for (int d = 0; d < target.days(); d++) {
            List<String> dayItems = activities(target, d);
            List<String> lines = new ArrayList<>();
            if (dayItems.isEmpty()) lines.add("Chưa có hoạt động.");
            else for (String s : dayItems) lines.add("• " + s);
            sections.add(new TripPdfExporter.Section("NGÀY " + (d + 1) + " · " + dayTitle(target, d), lines));
        }

        // 2. Packing summary
        List<PackingItem> pack = loadPacking(target);
        List<String> packLines = new ArrayList<>();
        for (PackingItem p : pack) packLines.add((p.checked() ? "[x] " : "[ ] ") + p.name());
        sections.add(new TripPdfExporter.Section("HÀNH LÝ (" + packedCount(target) + "/" + pack.size() + ")", packLines));

        // 3. Expenses & settlement summary
        String[] memberNames = people(target);
        List<TravelDb.ExpenseRow> expRows = TravelDb.get(this).loadExpenses(target.id());
        List<String> expLines = new ArrayList<>();
        long sum = 0;
        long[] balances = new long[memberNames.length];
        for (TravelDb.ExpenseRow r : expRows) {
            if (r.payer() < 0 || r.payer() >= memberNames.length || r.amount() <= 0 || r.participants() == 0) continue;
            sum += r.amount();
            expLines.add("• " + r.name() + " (" + r.category() + "): " + money(r.amount()) + " — " + memberNames[r.payer()] + " trả");
            balances[r.payer()] += r.amount();
            int size = Integer.bitCount(r.participants());
            for (int m = 0; m < memberNames.length; m++) {
                int bit = 1 << m;
                if ((r.participants() & bit) == 0) continue;
                int pos = Integer.bitCount(r.participants() & (bit - 1));
                balances[m] -= r.amount() / size + (pos < r.amount() % size ? 1 : 0);
            }
        }
        if (expLines.isEmpty()) expLines.add("Chưa ghi khoản chi nào.");
        else {
            expLines.add(0, "Tổng chi tiêu: " + money(sum));
            while (true) {
                int s = 0, rv = 0;
                for (int i = 1; i < balances.length; i++) {
                    if (balances[i] < balances[s]) s = i;
                    if (balances[i] > balances[rv]) rv = i;
                }
                if (balances[s] >= 0) break;
                long val = Math.min(-balances[s], balances[rv]);
                expLines.add("→ Đề xuất chuyển: " + memberNames[s] + " -> " + memberNames[rv] + ": " + money(val));
                balances[s] += val;
                balances[rv] -= val;
            }
        }
        sections.add(new TripPdfExporter.Section("CHI TIÊU & CÔNG NỢ", expLines));

        new Thread(() -> {
            try {
                TripPdfExporter.exportToUri(this, uri, target.title(), subtitle, sections);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) notifyUser("Đã xuất báo cáo PDF thành công!");
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) notifyUser("Chưa xuất được tệp PDF.");
                });
            }
        }, "travel-export-pdf").start();
    }

    private void openReminderDialog(Trip item) {
        int code = TripReminder.codeForTrip(item.id());
        int missingPack = Math.max(0, packingTotal(item) - packedCount(item));
        String[] options = {
                "Nhắc trước ngày khởi hành 1 ngày",
                "Thử thông báo ngay (sau 5 giây)",
                "Hủy nhắc lịch chuyến này"
        };
        new AlertDialog.Builder(this)
                .setTitle("🔔 Nhắc lịch · " + item.title())
                .setItems(options, (d, which) -> {
                    if (which == 2) {
                        TripReminder.cancel(this, code);
                        notifyUser("Đã hủy nhắc lịch cho " + item.title() + ".");
                        return;
                    }
                    Runnable execute = () -> {
                        if (which == 0) {
                            if (item.startAt() <= 0) {
                                notifyUser("Chuyến đi chưa đặt ngày khởi hành. Hãy bấm Sửa để chọn ngày trước.");
                                return;
                            }
                            long triggerAt = item.startAt() - 24L * 60 * 60 * 1000L + 9L * 60 * 60 * 1000L;
                            if (triggerAt <= System.currentTimeMillis()) triggerAt = System.currentTimeMillis() + 10_000L;
                            String body = "Ngày mai khởi hành đi " + item.destination() + "!"
                                    + (missingPack > 0 ? " Còn " + missingPack + " món hành lý chưa đánh dấu." : " Hành lý đã chuẩn bị đủ.");
                            if (TripReminder.schedule(this, code, triggerAt, "Sắp khởi hành · " + item.title(), body)) {
                                notifyUser("Đã đặt nhắc lịch trước ngày đi 1 ngày!");
                            }
                        } else {
                            String body = item.destination() + " (" + tripMeta(item) + ") · "
                                    + (missingPack > 0 ? "Còn " + missingPack + " món hành lý cần chuẩn bị." : "Đã sẵn sàng lên đường!");
                            if (TripReminder.schedule(this, code + 1, System.currentTimeMillis() + 5_000L,
                                    "Travel VN · " + item.title(), body)) {
                                notifyUser("Sẽ gửi thông báo thử sau 5 giây…");
                            }
                        }
                    };
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        pendingNotificationAction = execute;
                        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST);
                    } else {
                        execute.run();
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void openGpsNearbyDialog() {
        Runnable fetch = () -> {
            notifyUser("Đang lấy vị trí GPS của bạn…");
            LocationHelper.requestSingleFix(this, coords -> {
                if (isFinishing() || isDestroyed()) return;
                if (coords == null) {
                    notifyUser("Chưa lấy được vị trí GPS. Hãy bật Vị trí trên thiết bị rồi thử lại.");
                    return;
                }
                new Thread(() -> {
                    List<PlaceIndex.NearbyPlace> near = PlaceIndex.nearestGlobal(
                            getApplicationContext(), "Tất cả", coords.lat(), coords.lon(), 15);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (near.isEmpty()) {
                            notifyUser("Chưa tìm thấy địa điểm gần vị trí hiện tại.");
                            return;
                        }
                        Locale vi = Locale.forLanguageTag("vi-VN");
                        String[] rows = new String[near.size()];
                        for (int i = 0; i < near.size(); i++) {
                            PlaceIndex.NearbyPlace np = near.get(i);
                            String dist = np.distanceMeters() < 1000
                                    ? String.format(vi, "%.0f m", np.distanceMeters())
                                    : String.format(vi, "%.1f km", np.distanceMeters() / 1000.0);
                            rows[i] = np.entry().title() + "\n" + np.entry().category().split("\\|", 2)[0]
                                    + " · " + np.entry().area() + " · Cách bạn " + dist;
                        }
                        new AlertDialog.Builder(this)
                                .setTitle(String.format(vi, "📍 Gần vị trí của bạn (%.4f, %.4f)", coords.lat(), coords.lon()))
                                .setItems(rows, (d, which) -> {
                                    PlaceIndex.Entry picked = near.get(which).entry();
                                    String[] acts = {"+ Thêm vào chuyến đi", "Xem chỉ đường trên Google Maps", "Mở trong Khám phá"};
                                    new AlertDialog.Builder(this)
                                            .setTitle(picked.title())
                                            .setItems(acts, (d2, act) -> {
                                                if (act == 0) addPlaceToTrip(picked.title(), picked.area(), picked.lat(), picked.lon());
                                                else if (act == 1) openMaps(picked.title() + " " + picked.area());
                                                else {
                                                    exploreCity = picked.area();
                                                    exploreCategory = 0;
                                                    exploreQuery = picked.title();
                                                    showTab(EXPLORE);
                                                }
                                            })
                                            .setNegativeButton("Đóng", null)
                                            .show();
                                })
                                .setNegativeButton("Đóng", null)
                                .show();
                    });
                }, "travel-gps-nearby").start();
            });
        };
        if (!LocationHelper.hasPermission(this)) {
            pendingLocationAction = fetch;
            requestPermissions(new String[]{
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
            }, LOCATION_PERMISSION_REQUEST);
        } else {
            fetch.run();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            Runnable action = pendingLocationAction;
            pendingLocationAction = null;
            if (LocationHelper.hasPermission(this) && action != null) action.run();
            else notifyUser("Cần cấp quyền Vị trí để tìm địa điểm gần bạn.");
        } else if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            Runnable action = pendingNotificationAction;
            pendingNotificationAction = null;
            boolean granted = grantResults.length > 0
                    && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (granted && action != null) action.run();
            else notifyUser("Cần cấp quyền Thông báo để nhận nhắc lịch chuyến đi.");
        }
    }

    private List<JournalEntry> loadJournal(String key) {
        JSONArray notes = savedArray(key);
        List<JournalEntry> entries = new ArrayList<>();
        for (int i = 0; i < notes.length(); i++) {
            JSONObject obj = notes.optJSONObject(i);
            if (obj != null) {
                String text = obj.optString("text").trim();
                String photo = obj.optString("photo").trim();
                if (!text.isEmpty() || !photo.isEmpty()) {
                    entries.add(new JournalEntry(i, text, obj.optLong("at"), photo));
                }
            } else {
                String text = notes.optString(i).trim();
                if (!text.isEmpty()) entries.add(new JournalEntry(i, text, 0, ""));
            }
        }
        return entries;
    }

    private File journalPhotoFile(String filename) {
        if (filename == null || !filename.matches("journal-[A-Za-z0-9-]+\\.jpg")) return null;
        return new File(getFilesDir(), filename);
    }

    private void deleteJournalPhoto(String filename) {
        File file = journalPhotoFile(filename);
        if (file != null && file.isFile()) {
            file.delete();
            JOURNAL_PHOTOS.remove(filename);
        }
    }

    private void bindJournalPhoto(ImageView view, String filename) {
        File file = journalPhotoFile(filename);
        if (file == null || !file.isFile()) return;
        Bitmap cached = JOURNAL_PHOTOS.get(filename);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        new Thread(() -> {
            BitmapFactory.Options info = new BitmapFactory.Options();
            info.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), info);
            if (info.outWidth <= 0 || info.outHeight <= 0) return;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 1;
            while (Math.max(info.outWidth, info.outHeight) / opts.inSampleSize > 1080) opts.inSampleSize *= 2;
            Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            if (decoded == null) return;
            JOURNAL_PHOTOS.put(filename, decoded);
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) view.setImageBitmap(decoded);
            });
        }, "travel-journal-photo").start();
    }

    private void openPhotoPreview(String filename) {
        File file = journalPhotoFile(filename);
        if (file == null || !file.isFile()) return;
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF0A1424);
        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bindJournalPhoto(preview, filename);
        frame.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        TextView close = action("×", 0x99102746, WHITE, dialog::dismiss);
        close.setTextSize(24);
        close.setContentDescription("Đóng ảnh");
        FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.END);
        pos.setMargins(0, dp(24), dp(16), 0);
        frame.addView(close, pos);
        dialog.setContentView(frame);
        dialog.show();
    }

    private void journal() {
        String key = "journal:" + trip.id();
        List<JournalEntry> entries = loadJournal(key);
        line(content, "Nhật ký chuyến đi", 19, NAVY, true);
        gap(content, 8);
        if (entries.isEmpty()) line(card(content, WHITE), "Ghi lại kỷ niệm đầu tiên của bạn (có thể đính kèm ảnh).", 14, MUTED, false);
        for (int i = entries.size() - 1; i >= 0; i--) {
            JournalEntry entry = entries.get(i);
            LinearLayout noteCard = card(content, WHITE);
            LinearLayout metaRow = row();
            metaRow.setGravity(Gravity.CENTER_VERTICAL);
            String stamp = entry.at() > 0 ? dateText(entry.at(), "dd/MM/yyyy · HH:mm") : "Ghi chép";
            TextView dateLabel = line(metaRow, stamp, 12, BLUE, true);
            dateLabel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView hint = new TextView(this);
            hint.setText("Sửa / Xóa ›");
            hint.setTextSize(12);
            hint.setTextColor(MUTED);
            metaRow.addView(hint);
            noteCard.addView(metaRow);
            if (!entry.text().isEmpty()) {
                gap(noteCard, 4);
                line(noteCard, entry.text(), 15, NAVY, false);
            }
            File photoFile = journalPhotoFile(entry.photo());
            if (photoFile != null && photoFile.isFile()) {
                gap(noteCard, 10);
                FrameLayout photoFrame = new FrameLayout(this);
                photoFrame.setBackground(rounded(TINT, 16));
                photoFrame.setClipToOutline(true);
                ImageView photoView = new ImageView(this);
                photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photoView.setContentDescription("Ảnh nhật ký");
                bindJournalPhoto(photoView, entry.photo());
                photoFrame.addView(photoView, new FrameLayout.LayoutParams(-1, -1));
                photoFrame.setOnClickListener(v -> openPhotoPreview(entry.photo()));
                noteCard.addView(photoFrame, new LinearLayout.LayoutParams(-1, dp(186)));
            }
            noteCard.setFocusable(true);
            noteCard.setOnClickListener(view -> editJournalNote(key, entry.storageIndex(), entry.text(), entry.photo(), ""));
        }
        content.addView(action("+  Viết nhật ký", TINT, BLUE, () -> editJournalNote(key, -1, "", "", "")));
    }

    private void editJournalNote(String key, int storageIndex, String initialText, String originalPhoto, String draftTempPhoto) {
        boolean editing = storageIndex >= 0;
        final String[] currentPhoto = {draftTempPhoto.isEmpty() ? originalPhoto : draftTempPhoto};
        final String[] tempPhoto = {draftTempPhoto};
        final boolean[] pickingPhoto = {false};
        final boolean[] saved = {false};

        ScrollView scroll = new ScrollView(this);
        LinearLayout fields = column();
        fields.setPadding(dp(22), dp(8), dp(22), dp(8));
        scroll.addView(fields);

        EditText note = field(fields, "Kỷ niệm của bạn", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 500);
        note.setSingleLine(false);
        note.setMinLines(3);
        note.setGravity(Gravity.TOP | Gravity.START);
        if (initialText != null && !initialText.isEmpty()) note.setText(initialText);

        LinearLayout photoBox = column();
        fields.addView(photoBox);
        final AlertDialog[] dialogRef = new AlertDialog[1];
        final Runnable[] renderPhotoBox = new Runnable[1];
        renderPhotoBox[0] = () -> {
            photoBox.removeAllViews();
            File photoFile = journalPhotoFile(currentPhoto[0]);
            if (photoFile != null && photoFile.isFile()) {
                FrameLayout previewWrap = new FrameLayout(this);
                previewWrap.setBackground(rounded(TINT, 14));
                previewWrap.setClipToOutline(true);
                ImageView preview = new ImageView(this);
                preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                bindJournalPhoto(preview, currentPhoto[0]);
                previewWrap.addView(preview, new FrameLayout.LayoutParams(-1, -1));
                photoBox.addView(previewWrap, new LinearLayout.LayoutParams(-1, dp(146)));
                gap(photoBox, 8);
            }
            LinearLayout controls = row();
            TextView pickBtn = action(photoFile != null && photoFile.isFile() ? "📷 Đổi ảnh" : "📷 Đính kèm ảnh",
                    TINT, BLUE, () -> {
                        pickingPhoto[0] = true;
                        pendingJournalKey = key;
                        pendingJournalIndex = storageIndex;
                        pendingJournalText = note.getText().toString();
                        pendingJournalPhoto = originalPhoto;
                        pendingJournalTempPhoto = tempPhoto[0];
                        if (dialogRef[0] != null) dialogRef[0].dismiss();
                        try {
                            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT)
                                    .setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), JOURNAL_PHOTO_REQUEST);
                        } catch (ActivityNotFoundException error) {
                            pickingPhoto[0] = false;
                            notifyUser("Thiết bị chưa có trình chọn ảnh.");
                        }
                    });
            controls.addView(pickBtn, new LinearLayout.LayoutParams(0, -2, 1));
            if (photoFile != null && photoFile.isFile()) {
                TextView removePhotoBtn = action("Bỏ ảnh", WHITE, RED, () -> {
                    if (!tempPhoto[0].isEmpty() && tempPhoto[0].equals(currentPhoto[0])) {
                        deleteJournalPhoto(tempPhoto[0]);
                        tempPhoto[0] = "";
                    }
                    currentPhoto[0] = "";
                    renderPhotoBox[0].run();
                });
                LinearLayout.LayoutParams remParams = new LinearLayout.LayoutParams(-2, -2);
                remParams.setMarginStart(dp(8));
                controls.addView(removePhotoBtn, remParams);
            }
            photoBox.addView(controls);
        };
        renderPhotoBox[0].run();

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(editing ? "Chỉnh sửa nhật ký" : "Viết nhật ký")
                .setView(scroll).setNegativeButton("Hủy", null).setPositiveButton("Lưu", null);
        if (editing) builder.setNeutralButton("Xóa", null);
        AlertDialog dialog = builder.create();
        dialogRef[0] = dialog;
        dialog.setOnDismissListener(d -> {
            if (!saved[0] && !pickingPhoto[0] && !tempPhoto[0].isEmpty()) {
                deleteJournalPhoto(tempPhoto[0]);
            }
        });
        dialog.setOnShowListener(event -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String text = note.getText().toString().trim();
                if (text.isEmpty() && currentPhoto[0].isEmpty()) {
                    note.setError("Nhập nội dung hoặc đính kèm ảnh");
                    return;
                }
                try {
                    JSONArray notes = savedArray(key);
                    long existingAt = 0;
                    if (editing && storageIndex < notes.length()) {
                        JSONObject prev = notes.optJSONObject(storageIndex);
                        if (prev != null) existingAt = prev.optLong("at");
                    }
                    long timestamp = existingAt > 0 ? existingAt : System.currentTimeMillis();
                    JSONObject obj = new JSONObject().put("text", text).put("at", timestamp);
                    if (!currentPhoto[0].isEmpty()) obj.put("photo", currentPhoto[0]);
                    if (editing && storageIndex < notes.length()) notes.put(storageIndex, obj);
                    else notes.put(obj);
                    if (!writeArray(key, notes)) return;
                    saved[0] = true;
                    if (!originalPhoto.isEmpty() && !originalPhoto.equals(currentPhoto[0])) {
                        deleteJournalPhoto(originalPhoto);
                    }
                    dialog.dismiss();
                    showTab(TRIPS);
                } catch (JSONException error) {
                    notifyUser("Chưa lưu được nhật ký.");
                }
            });
            if (editing) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(RED);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> new AlertDialog.Builder(this)
                        .setTitle("Xóa ghi chép?")
                        .setMessage("Bạn có chắc muốn xóa ghi chép nhật ký này?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) -> {
                            JSONArray notes = savedArray(key);
                            if (storageIndex < notes.length()) {
                                notes.remove(storageIndex);
                                if (writeArray(key, notes)) {
                                    saved[0] = true;
                                    deleteJournalPhoto(originalPhoto);
                                    if (!tempPhoto[0].isEmpty()) deleteJournalPhoto(tempPhoto[0]);
                                    dialog.dismiss();
                                    notifyUser("Đã xóa ghi chép.");
                                    showTab(TRIPS);
                                }
                            }
                        }).show());
            }
        });
        dialog.show();
    }

    private void handleJournalPhotoResult(int result, Intent data) {
        String key = pendingJournalKey;
        int idx = pendingJournalIndex;
        String text = pendingJournalText;
        String origPhoto = pendingJournalPhoto;
        String prevTemp = pendingJournalTempPhoto;
        pendingJournalKey = "";
        pendingJournalIndex = -1;
        pendingJournalText = "";
        pendingJournalPhoto = "";
        pendingJournalTempPhoto = "";
        if (key.isEmpty()) return;
        if (result != RESULT_OK || data == null || data.getData() == null) {
            editJournalNote(key, idx, text, origPhoto, prevTemp);
            return;
        }
        Uri uri = data.getData();
        notifyUser("Đang xử lý ảnh…");
        new Thread(() -> {
            String newFilename = "";
            try {
                BitmapFactory.Options info = new BitmapFactory.Options();
                info.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, info);
                }
                if (info.outWidth > 0 && info.outHeight > 0) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 1;
                    while (Math.max(info.outWidth, info.outHeight) / opts.inSampleSize > 1440) opts.inSampleSize *= 2;
                    Bitmap photo;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        photo = BitmapFactory.decodeStream(in, null, opts);
                    }
                    if (photo != null) {
                        String candidate = "journal-" + UUID.randomUUID() + ".jpg";
                        File outFile = new File(getFilesDir(), candidate);
                        AtomicFile atomic = new AtomicFile(outFile);
                        FileOutputStream out = atomic.startWrite();
                        try {
                            if (photo.compress(Bitmap.CompressFormat.JPEG, 85, out)) {
                                atomic.finishWrite(out);
                                newFilename = candidate;
                            } else {
                                atomic.failWrite(out);
                            }
                        } catch (Exception error) {
                            atomic.failWrite(out);
                        } finally {
                            photo.recycle();
                        }
                    }
                }
            } catch (Exception ignored) {
                // Keep empty newFilename to notify user below.
            }
            String finalPhoto = newFilename;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (finalPhoto.isEmpty()) {
                    notifyUser("Không đọc được ảnh đã chọn.");
                    editJournalNote(key, idx, text, origPhoto, prevTemp);
                } else {
                    if (!prevTemp.isEmpty()) deleteJournalPhoto(prevTemp);
                    editJournalNote(key, idx, text, origPhoto, finalPhoto);
                }
            });
        }, "travel-save-journal-photo").start();
    }

    private JSONArray savedArray(String key) {
        JSONArray databaseValue = TravelDb.get(this).loadAuxArray(key);
        if (databaseValue != null) return databaseValue;
        try {
            return new JSONArray(storage.getString(key, "[]"));
        } catch (JSONException error) {
            notifyUser("Không đọc được dữ liệu đã lưu.");
            return new JSONArray();
        }
    }

    private boolean writeArray(String key, JSONArray data) {
        if (storage.edit().putString(key, data.toString()).commit()) {
            TravelDb.get(this).saveAuxArray(key, data);
            return true;
        }
        notifyUser("Chưa lưu được dữ liệu. Vui lòng thử lại.");
        return false;
    }

    private void notifyUser(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void expenses() {
        loadExpenses();
        String[] people = people();
        long total = 0;
        long share = 0;
        long paid = 0;
        long[] catTotals = new long[EXPENSE_CATEGORIES.length];
        for (Expense item : expenses) {
            total += item.amount();
            share += shareOf(item, 0);
            if (item.payer() == 0) paid += item.amount();
            int ci = expenseCategoryIndex(item.category());
            catTotals[ci] += item.amount();
        }
        long balance = paid - share;
        line(content, "Chi tiêu", 20, NAVY, true);
        gap(content, 10);
        LinearLayout summary = card(content, BLUE);
        line(summary, "TỔNG CHI TIÊU", 12, WHITE, true);
        line(summary, money(total), 27, WHITE, true);
        gap(summary, 9);
        line(summary, "Phần của bạn  ·  " + money(share), 13, WHITE, false);
        line(summary, balance == 0 ? "Bạn đã cân bằng chi phí" :
                (balance > 0 ? "Bạn được nhận  " : "Bạn cần trả  ") + money(Math.abs(balance)), 15, WHITE, true);

        LinearLayout budget = card(content, WHITE);
        line(budget, "Ngân sách nhóm", 17, NAVY, true);
        long limit = trip.budget();
        int pct = limit == 0 ? 0 : (int) Math.round(total * 100.0 / limit);
        line(budget, limit == 0 ? "Chưa đặt ngân sách"
                : money(total) + " / " + money(limit) + " (" + pct + "%)", 14, limit > 0 && total > limit ? RED : MUTED, false);
        RegionalGuide.TripCostEstimate autoEst = RegionalGuide.estimateTripCost(trip.destination(), trip.days(), trip.people());
        line(budget, "Dự toán tham khảo (" + trip.days() + "N · " + trip.people() + " người): "
                + money(autoEst.total()) + " (~" + money(autoEst.perPerson()) + "/người)", 12, BLUE, false);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(limit > 0 && total > limit ? RED : BLUE));
        progress.setProgress(limit == 0 ? 0 : Math.min(100, pct));
        budget.addView(progress);
        chipRow(new String[]{"+ Thêm khoản chi", "Xem công nợ"}, 0, index -> {
            if (index == 0) editExpense(null);
            else showSettlement();
        }, false);

        if (total > 0) {
            gap(content, 6);
            LinearLayout breakdown = card(content, WHITE);
            line(breakdown, "Phân bổ theo danh mục", 16, NAVY, true);
            gap(breakdown, 8);
            for (int i = 0; i < EXPENSE_CATEGORIES.length; i++) {
                if (catTotals[i] <= 0) continue;
                int catPct = (int) Math.round(catTotals[i] * 100.0 / total);
                LinearLayout catHead = row();
                catHead.setGravity(Gravity.CENTER_VERTICAL);
                TextView catName = line(catHead, expenseCategoryEmoji(EXPENSE_CATEGORIES[i]) + " " + EXPENSE_CATEGORIES[i], 13, NAVY, true);
                catName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                line(catHead, money(catTotals[i]) + " (" + catPct + "%)", 12, MUTED, true);
                breakdown.addView(catHead);
                ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                bar.setProgressTintList(ColorStateList.valueOf(EXPENSE_CAT_COLORS[i]));
                bar.setProgress(Math.max(4, catPct));
                breakdown.addView(bar, new LinearLayout.LayoutParams(-1, dp(10)));
                gap(breakdown, 4);
            }
        }

        gap(content, 12);
        String[] filterLabels = new String[EXPENSE_CATEGORIES.length + 1];
        filterLabels[0] = "Tất cả";
        System.arraycopy(EXPENSE_CATEGORIES, 0, filterLabels, 1, EXPENSE_CATEGORIES.length);
        int activeFilterIdx = Math.max(0, java.util.Arrays.asList(filterLabels).indexOf(expenseFilter));
        chipRow(filterLabels, activeFilterIdx, idx -> {
            expenseFilter = filterLabels[idx];
            showTab(TRIPS);
        }, true);
        gap(content, 10);

        List<Expense> visible = new ArrayList<>();
        for (Expense item : expenses) {
            if ("Tất cả".equals(expenseFilter) || item.category().equals(expenseFilter)) visible.add(item);
        }
        line(content, "Khoản chi  ·  " + visible.size() + ("Tất cả".equals(expenseFilter) ? "" : " (" + expenseFilter + ")"), 18, NAVY, true);
        gap(content, 8);
        if (visible.isEmpty()) {
            line(card(content, WHITE), expenses.isEmpty()
                    ? "Chưa có khoản chi nào. Bấm + Thêm khoản chi để bắt đầu."
                    : "Chưa có khoản chi thuộc mục " + expenseFilter + ".", 14, MUTED, false);
        }
        for (Expense item : visible) {
            LinearLayout entry = card(content, WHITE);
            LinearLayout top = row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView titleView = line(top, item.name(), 16, NAVY, true);
            titleView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView amountView = new TextView(this);
            amountView.setText(money(item.amount()));
            amountView.setTextSize(15);
            amountView.setTextColor(BLUE);
            amountView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            amountView.setPadding(dp(8), 0, 0, 0);
            top.addView(amountView);
            entry.addView(top);
            String catBadge = expenseCategoryEmoji(item.category()) + " " + item.category();
            line(entry, catBadge + "  ·  " + people[item.payer()] + " đã trả  ·  Chia "
                    + Integer.bitCount(item.participants()) + " người", 12, MUTED, false);
            entry.setFocusable(true);
            entry.setOnClickListener(view -> editExpense(item));
        }
    }

    private static int expenseCategoryIndex(String category) {
        if (category != null) {
            for (int i = 0; i < EXPENSE_CATEGORIES.length; i++) {
                if (EXPENSE_CATEGORIES[i].equalsIgnoreCase(category)) return i;
            }
        }
        return EXPENSE_CATEGORIES.length - 1;
    }

    private static String expenseCategoryEmoji(String category) {
        return switch (category == null ? "" : category) {
            case "Ăn uống" -> "🍜";
            case "Chỗ ở" -> "🏨";
            case "Di chuyển" -> "🚗";
            case "Vé tham quan" -> "🎟️";
            case "Mua sắm" -> "🛍️";
            default -> "📦";
        };
    }

    private static String inferExpenseCategory(String name) {
        String f = TravelCatalog.fold(name == null ? "" : name);
        if (f.contains("an ") || f.contains("com") || f.contains("pho") || f.contains("bun") || f.contains("lau")
                || f.contains("cafe") || f.contains("ca phe") || f.contains("hai san") || f.contains("nuoc") || f.contains("de nui")) {
            return "Ăn uống";
        }
        if (f.contains("hotel") || f.contains("homestay") || f.contains("khach san") || f.contains("resort")
                || f.contains("nha nghi") || f.contains("phong")) {
            return "Chỗ ở";
        }
        if (f.contains("xe") || f.contains("ve may bay") || f.contains("tau") || f.contains("xang")
                || f.contains("grab") || f.contains("taxi")) {
            return "Di chuyển";
        }
        if (f.contains("ve ") || f.contains("cap treo") || f.contains("thuyen") || f.contains("tour") || f.contains("tham quan")) {
            return "Vé tham quan";
        }
        if (f.contains("mua") || f.contains("qua") || f.contains("cho ")) return "Mua sắm";
        return "Khác";
    }

    private String expenseKey() {
        return trip.id().isEmpty() ? "expenses" : "expenses:" + trip.id();
    }

    private String[] people() {
        return people(trip);
    }

    private String[] people(Trip item) {
        int count = Math.max(1, item.people());
        JSONArray custom = savedArray("members:" + item.id());
        String[] names = new String[count];
        for (int i = 0; i < count; i++) {
            String saved = custom.optString(i).trim();
            if (!saved.isEmpty()) names[i] = saved;
            else if (item.id().isEmpty() && i < PEOPLE.length) names[i] = PEOPLE[i];
            else names[i] = i == 0 ? "Bạn" : "Thành viên " + (i + 1);
        }
        return names;
    }

    private void seedSampleExpensesIfNeeded(int all) {
        if (!trip.id().isEmpty() || storage.getBoolean("sampleExpensesSeeded", false)) return;
        try {
            JSONArray existing = savedArray(expenseKey());
            JSONArray merged = new JSONArray();
            merged.put(new JSONObject().put("name", "Thuê xe 3 ngày").put("payer", 3).put("amount", 2_100_000).put("participants", all).put("category", "Di chuyển"));
            merged.put(new JSONObject().put("name", "Ăn tối dê núi").put("payer", 0).put("amount", 1_250_000).put("participants", all).put("category", "Ăn uống"));
            merged.put(new JSONObject().put("name", "Homestay 2 đêm").put("payer", 1).put("amount", 3_200_000).put("participants", all).put("category", "Chỗ ở"));
            for (int i = 0; i < existing.length(); i++) merged.put(existing.get(i));
            TravelDb.get(this).saveExpenses("", merged);
            if (writeArray(expenseKey(), merged)) storage.edit().putBoolean("sampleExpensesSeeded", true).apply();
        } catch (JSONException ignored) {
            // Keep existing array if seeding fails.
        }
    }

    private void loadExpenses() {
        expenses.clear();
        int all = (1 << trip.people()) - 1;
        seedSampleExpensesIfNeeded(all);
        List<TravelDb.ExpenseRow> dbRows = TravelDb.get(this).loadExpenses(trip.id());
        for (TravelDb.ExpenseRow row : dbRows) {
            int participants = row.participants() & all;
            String cat = row.category().isEmpty() ? inferExpenseCategory(row.name()) : row.category();
            if (row.payer() >= 0 && row.payer() < trip.people() && row.amount() > 0 && participants != 0) {
                expenses.add(0, new Expense(row.orderIndex(), row.name(), row.payer(), row.amount(), participants, cat));
            }
        }
    }

    private void editExpense(Expense existing) {
        LinearLayout fields = column();
        fields.setPadding(dp(24), dp(8), dp(24), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(fields);
        EditText name = field(fields, "Tên khoản chi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        EditText amount = field(fields, "Số tiền (₫)", InputType.TYPE_CLASS_NUMBER, 12);
        if (existing != null) {
            name.setText(existing.name());
            amount.setText(Long.toString(existing.amount()));
        }

        // Quick amount chips
        LinearLayout quickAmounts = row();
        long[] presets = {50_000, 100_000, 200_000, 500_000};
        String[] presetLabels = {"+50k", "+100k", "+200k", "+500k"};
        for (int i = 0; i < presets.length; i++) {
            long delta = presets[i];
            TextView qBtn = action(presetLabels[i], TINT, BLUE, () -> {
                String raw = amount.getText().toString().replaceAll("[^0-9]", "");
                long cur = raw.isEmpty() ? 0 : Long.parseLong(raw);
                amount.setText(Long.toString(cur + delta));
                amount.setSelection(amount.getText().length());
            });
            qBtn.setMinHeight(dp(34));
            qBtn.setTextSize(12);
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i < presets.length - 1) qlp.setMarginEnd(dp(4));
            quickAmounts.addView(qBtn, qlp);
        }
        fields.addView(quickAmounts);
        gap(fields, 10);

        line(fields, "Danh mục", 14, NAVY, true);
        Spinner catSpinner = new Spinner(this);
        String[] catLabels = new String[EXPENSE_CATEGORIES.length];
        for (int i = 0; i < EXPENSE_CATEGORIES.length; i++) {
            catLabels[i] = expenseCategoryEmoji(EXPENSE_CATEGORIES[i]) + "  " + EXPENSE_CATEGORIES[i];
        }
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, catLabels);
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        catSpinner.setAdapter(catAdapter);
        catSpinner.setSelection(existing != null ? expenseCategoryIndex(existing.category()) : 0);
        fields.addView(catSpinner, new LinearLayout.LayoutParams(-1, dp(46)));
        gap(fields, 6);

        String[] names = people();
        line(fields, "Người đã trả", 14, NAVY, true);
        Spinner payer = new Spinner(this);
        ArrayAdapter<String> options = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        options.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        payer.setAdapter(options);
        if (existing != null && existing.payer() < names.length) payer.setSelection(existing.payer());
        fields.addView(payer, new LinearLayout.LayoutParams(-1, dp(46)));
        line(fields, "Chia đều cho những người đã chọn", 13, MUTED, false);
        CheckBox[] participants = new CheckBox[names.length];
        for (int i = 0; i < names.length; i++) {
            participants[i] = new CheckBox(this);
            participants[i].setText(names[i]);
            participants[i].setChecked(existing == null || (existing.participants() & (1 << i)) != 0);
            fields.addView(participants[i]);
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Thêm khoản chi" : "Chỉnh khoản chi")
                .setView(scroll).setNegativeButton("Hủy", null).setPositiveButton("Lưu", null);
        if (existing != null) builder.setNeutralButton("Xóa", null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(event -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String title = name.getText().toString().trim();
                if (title.isEmpty()) {
                    name.setError("Nhập tên khoản chi");
                    return;
                }
                long value = positiveAmount(amount);
                if (value == 0) return;
                int selected = 0;
                for (int i = 0; i < participants.length; i++) if (participants[i].isChecked()) selected |= 1 << i;
                if (selected == 0) {
                    notifyUser("Chọn ít nhất một người để chia.");
                    return;
                }
                try {
                    JSONArray saved = savedArray(expenseKey());
                    String chosenCat = EXPENSE_CATEGORIES[catSpinner.getSelectedItemPosition()];
                    JSONObject obj = new JSONObject().put("name", title).put("payer", payer.getSelectedItemPosition())
                            .put("amount", value).put("participants", selected).put("category", chosenCat);
                    if (existing != null && existing.storageIndex() < saved.length()) saved.put(existing.storageIndex(), obj);
                    else saved.put(obj);
                    TravelDb.get(this).saveExpenses(trip.id(), saved);
                    if (!writeArray(expenseKey(), saved)) return;
                    dialog.dismiss();
                    showTab(TRIPS);
                } catch (JSONException error) {
                    notifyUser("Chưa lưu được khoản chi.");
                }
            });
            if (existing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(RED);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> new AlertDialog.Builder(this)
                        .setTitle("Xóa khoản chi?")
                        .setMessage("Xóa \"" + existing.name() + "\" (" + money(existing.amount()) + ")?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) -> {
                            JSONArray saved = savedArray(expenseKey());
                            if (existing.storageIndex() < saved.length()) {
                                saved.remove(existing.storageIndex());
                                TravelDb.get(this).saveExpenses(trip.id(), saved);
                                if (writeArray(expenseKey(), saved)) {
                                    dialog.dismiss();
                                    notifyUser("Đã xóa khoản chi.");
                                    showTab(TRIPS);
                                }
                            }
                        }).show());
            }
        });
        dialog.show();
    }

    private long shareOf(Expense expense, int person) {
        int bit = 1 << person;
        int selected = expense.participants();
        if ((selected & bit) == 0) return 0;
        int size = Integer.bitCount(selected);
        int position = Integer.bitCount(selected & (bit - 1));
        return expense.amount() / size + (position < expense.amount() % size ? 1 : 0);
    }

    private void showSettlement() {
        String[] people = people();
        List<ExpenseSettlement.Expense> ledgerRows = new ArrayList<>();
        for (Expense item : expenses) {
            ledgerRows.add(new ExpenseSettlement.Expense(item.amount(), item.payer(), item.participants()));
        }
        ExpenseSettlement.Result settlement = ExpenseSettlement.calculate(people.length, ledgerRows);
        long[] paidBy = settlement.paidBy();
        long[] shareBy = settlement.shareBy();
        long[] netSnapshot = settlement.balanceBy();
        List<String> transfers = new ArrayList<>();
        for (ExpenseSettlement.Transfer transfer : settlement.transfers()) {
            transfers.add(people[transfer.from()] + "  →  " + people[transfer.to()]
                    + "  ·  " + money(transfer.amount()));
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout sheet = column();
        sheet.setPadding(dp(16), dp(4), dp(16), dp(4));
        scroll.addView(sheet);
        LinearLayout stats = card(sheet, BLUE);
        line(stats, "Kế hoạch thanh toán", 17, WHITE, true);
        line(stats, transfers.size() + " giao dịch đề xuất  ·  " + people.length + " thành viên", 13, WHITE, false);

        // Per-member summary
        LinearLayout ledger = card(sheet, WHITE);
        line(ledger, "Tổng hợp từng thành viên", 14, NAVY, true);
        gap(ledger, 6);
        for (int i = 0; i < people.length; i++) {
            LinearLayout mRow = row();
            mRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout left = column();
            line(left, people[i], 14, NAVY, true);
            line(left, "Đã trả " + money(paidBy[i]) + " · Phần chia " + money(shareBy[i]), 11, MUTED, false);
            mRow.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            long net = netSnapshot[i];
            String netText = net == 0 ? "Cân bằng" : (net > 0 ? "+" : "-") + money(Math.abs(net));
            line(mRow, netText, 13, net > 0 ? GREEN : (net < 0 ? RED : MUTED), true);
            ledger.addView(mRow);
            if (i < people.length - 1) gap(ledger, 6);
        }

        if (transfers.isEmpty()) line(card(sheet, PAGE), "Mọi người đã cân bằng chi phí.", 14, MUTED, false);
        else {
            line(sheet, "Giao dịch tối ưu", 14, NAVY, true);
            gap(sheet, 4);
            for (String transfer : transfers) line(card(sheet, 0xFFEAF7EF), transfer, 14, GREEN, true);
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Tối ưu công nợ")
                .setView(scroll)
                .setPositiveButton("Đóng", null);
        if (!transfers.isEmpty()) {
            dialog.setNeutralButton("Chia sẻ", (d, w) -> {
                String summaryText = "Công nợ · " + trip.title() + "\n" + TextUtils.join("\n", transfers);
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, summaryText), "Chia sẻ công nợ"));
            });
        }
        dialog.show();
    }

    private String accountName() {
        JSONObject session = TravelCloud.session(this);
        String name = session.optString("name").trim();
        if (name.isEmpty()) name = session.optString("email").trim();
        if (name.isEmpty()) name = storage.getString("displayName", "Khách").trim();
        return name.isEmpty() ? "Khách" : name;
    }

    private void openAccount() {
        openAccount("welcome");
    }

    private void openAccount(String mode) {
        startActivityForResult(new Intent(this, AccountActivity.class).putExtra("mode", mode), ACCOUNT_REQUEST);
    }

    private boolean signedIn() {
        return !TravelCloud.session(this).optString("uid").isEmpty();
    }

    private void profile() {
        content.setBackgroundColor(WHITE);
        gap(content, 14);
        boolean loggedIn = signedIn();
        String name = loggedIn ? accountName() : "Khách";
        String[] words = name.split("\\s+");
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar = action(loggedIn ? initials(words[0]) + (words.length > 1 ? initials(words[words.length - 1]) : "")
                : "KH", TINT, NAVY, this::openAccount);
        avatar.setTextSize(23);
        avatar.setBackground(rounded(TINT, 36));
        avatar.setContentDescription(loggedIn ? "Mở hồ sơ" : "Đăng nhập");
        header.addView(avatar, new LinearLayout.LayoutParams(dp(65), dp(65)));
        LinearLayout identity = column();
        identity.setPadding(dp(14), 0, 0, 0);
        line(identity, name, 23, NAVY, true);
        line(identity, loggedIn ? TravelCloud.session(this).optString("email") : "Chưa đăng nhập", 14, MUTED, false);
        header.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(header);
        menuHeading("CHUYẾN ĐI");
        menuRow(1, "Chuyến đi của bạn", "", () -> navigate(TRIPS));
        menuRow(7, "Ví giấy tờ", "", () -> documents(trips.get(trips.size() - 1)));
        menuRow(11, "Thống kê", "", () -> menuInfo("Thống kê", (trips.size() - 1) + " chuyến đi đã tạo\n"
                + visitedProvinces().size() + "/63 tỉnh/thành đã đánh dấu."));
        menuRow(12, "Công nợ", "", () -> openTrip(trips.get(trips.size() - 1), MONEY));
        menuRow(13, "Đánh giá của tôi", "", this::myReviews);
        menuRow(3, "Lịch chuyến đi", "", () -> navigate(CALENDAR));
        menuRow(2, "Địa điểm đã lưu", "", this::bookmarks);
        menuRow(10, "Sao lưu & khôi phục", "", this::backupDialog);
        menuHeading("CÀI ĐẶT");
        menuRow(15, "Giao diện", "Theo thiết bị", () -> menuInfo("Giao diện",
                "Travel VN tự theo chế độ sáng/tối của Android. Đổi chế độ trong Cài đặt → Màn hình → Giao diện tối."));
        if (loggedIn) menuRow(4, "Hồ sơ và tài khoản", "", this::openAccount);
        menuRow(5, "Thông báo", "", () -> {
            Intent intent = Build.VERSION.SDK_INT >= 26
                    ? new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                    : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
            try { startActivity(intent); } catch (ActivityNotFoundException error) {
                menuInfo("Thông báo", "Mở Cài đặt Android → Ứng dụng → Travel VN để quản lý thông báo.");
            }
        });
        menuRow(14, "Ngôn ngữ", "Tiếng Việt", () -> menuInfo("Ngôn ngữ", "Travel VN hiện hỗ trợ tiếng Việt."));
        menuRow(12, "Tiền tệ", "VND", () -> menuInfo("Tiền tệ", "Ngân sách chuyến đi dùng VND. Mức giá địa điểm hiển thị theo dữ liệu Google."));
        menuHeading("HỖ TRỢ");
        menuRow(16, "Trợ giúp và góp ý", "", () -> new AlertDialog.Builder(this).setTitle("Trợ giúp và góp ý")
                .setMessage("Vào Khám phá để tìm địa điểm, hoặc Chuyến đi của bạn để quản lý lịch và chi tiêu.")
                .setNegativeButton("Đóng", null)
                .setPositiveButton("Mở GitHub", (dialog, which) -> openLink("https://github.com/KHNeJu/App-Travel-Vn")).show());
        menuRow(17, "Quyền riêng tư & điều khoản", "", this::showPrivacyTerms);
        menuRow(16, "Về ứng dụng", "", () -> {
            TravelDb db = TravelDb.get(this);
            menuInfo("Travel VN", "Phiên bản " + BuildConfig.VERSION_NAME
                    + "\nỨng dụng lập kế hoạch và khám phá du lịch Việt Nam."
                    + "\n\nCơ sở dữ liệu SQLite (travel_vn.db):"
                    + "\n• Chuyến đi: " + db.countTable("trips")
                    + "\n• Hoạt động lịch trình: " + db.countTable("activities")
                    + "\n• Khoản chi tiêu: " + db.countTable("expenses")
                    + "\n• Đệm thời tiết Open-Meteo: " + db.countTable("weather_cache") + " khu vực");
        });
        menuRow(8, "Nguồn ảnh điểm đến", "", this::photoCredit);
        if (BuildConfig.DEBUG && getString(R.string.travel_backend_url).isEmpty()) {
            menuRow(2, "Kết nối máy chủ thử nghiệm", "",
                    () -> startActivity(new Intent(this, AssistantActivity.class).putExtra("settings", true)));
        }
        gap(content, 12);
        if (loggedIn) {
            TextView signOut = action("Đăng xuất", WHITE, NAVY, () -> new AlertDialog.Builder(this)
                    .setTitle("Đăng xuất Travel VN?").setMessage("Chuyến đi đã lưu vẫn còn trên thiết bị này.")
                    .setNegativeButton("Hủy", null).setPositiveButton("Đăng xuất", (d, w) -> {
                        TravelCloud.signOut(this);
                        showTab(MENU);
                    }).show());
            GradientDrawable outline = rounded(WHITE, 20);
            outline.setStroke(dp(1), BORDER);
            signOut.setBackground(outline);
            content.addView(signOut);
            gap(content, 12);
        }
        line(content, "Travel VN " + BuildConfig.VERSION_NAME, 12, MUTED, false).setGravity(Gravity.CENTER);
    }

    private void showPrivacyTerms() {
        String text = "DỮ LIỆU TRÊN THIẾT BỊ\n"
                + "Chuyến đi, lịch trình, chi tiêu, hành lý, nhật ký, đánh giá và tùy chọn được lưu cục bộ bằng SQLite/SharedPreferences. Ảnh nhật ký nằm trong bộ nhớ ứng dụng; ảnh bìa tài khoản lưu trên thiết bị. Xuất bản sao lưu JSON có thể đưa nội dung chuyến đi ra tệp do bạn chọn.\n\n"
                + "DỊCH VỤ BÊN NGOÀI (KHI BẠN DÙNG)\n"
                + "Đăng nhập email gửi thông tin xác thực đến Firebase Authentication. Tìm kiếm/tra cứu địa điểm có thể gọi Google Places hoặc Google Maps. Khi bạn bấm tìm ảnh, tên địa điểm và khu vực được gửi tới Wikimedia Commons để tìm ảnh; ảnh, tác giả và giấy phép được tải về và lưu bộ nhớ đệm trên thiết bị. Trợ lý AI gửi câu hỏi và ngữ cảnh liên quan đến chuyến đi tới máy chủ Travel VN/Gemini nếu dịch vụ được cấu hình. Thời tiết gọi Open-Meteo; bản đồ và tính đường có thể gọi OpenStreetMap/OSRM. Các dịch vụ này chịu chính sách riêng của nhà cung cấp.\n\n"
                + "QUYỀN VỊ TRÍ\n"
                + "Vị trí chỉ được đọc khi bạn dùng tính năng gần tôi và cấp quyền Android. Tính năng có thể dùng vị trí trên thiết bị để xếp hạng khoảng cách.\n\n"
                + "ĐIỀU KHOẢN SỬ DỤNG\n"
                + "Giá, thời tiết, tọa độ, lịch mở cửa và gợi ý chỉ mang tính tham khảo; hãy xác minh với đơn vị cung cấp trước khi đặt dịch vụ hoặc khởi hành. Bạn chịu trách nhiệm về nội dung mình nhập và tệp sao lưu. Bạn có thể ngừng dùng dịch vụ trực tuyến bằng cách không mở tính năng tương ứng hoặc đăng xuất.\n\n"
                + "Đây là thông tin quyền riêng tư trong ứng dụng, chưa thay thế chính sách phát hành chính thức. Trước khi phát hành, chủ dự án cần bổ sung tên đơn vị, email hỗ trợ, địa chỉ chính sách công khai, thời hạn lưu trữ và quy trình yêu cầu xóa dữ liệu tài khoản.";
        new AlertDialog.Builder(this).setTitle("Quyền riêng tư & điều khoản")
                .setMessage(text).setPositiveButton("Đã hiểu", null).show();
    }

    private void menuHeading(String title) {
        gap(content, 21);
        line(content, title, 12, MUTED, true).setLetterSpacing(.08f);
        gap(content, 5);
    }

    private void menuRow(int icon, String title, String value, Runnable click) {
        LinearLayout item = row();
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setMinimumHeight(dp(53));
        item.setBackground(new RippleDrawable(ColorStateList.valueOf(TINT), rounded(WHITE, 10), null));
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(rounded(PAGE, 12));
        badge.addView(new TravelIcon(this, icon, NAVY), new FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER));
        item.addView(badge, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(16);
        label.setTextColor(NAVY);
        label.setPadding(dp(11), dp(8), dp(4), dp(8));
        item.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        if (!value.isEmpty()) label(item, value, 13, MUTED, false);
        TextView arrow = label(item, "›", 23, MUTED, false);
        arrow.setPadding(dp(9), 0, dp(5), 0);
        item.setContentDescription(value.isEmpty() ? title : title + ", " + value);
        item.setFocusable(true);
        item.setOnClickListener(v -> click.run());
        content.addView(item);
        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        content.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private void menuGuestFooter() {
        LinearLayout footer = column();
        footer.setBackgroundColor(WHITE);
        footer.setElevation(dp(4));
        footer.setPadding(dp(16), dp(10), dp(16), dp(3));
        footer.addView(action("Tạo tài khoản miễn phí", 0xFF1267D8, WHITE, () -> openAccount("signup")));
        footer.addView(action("Đã có tài khoản?  Đăng nhập", WHITE, BLUE, this::openAccount));
        root.addView(footer);
    }

    private void menuInfo(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("Đóng", null).show();
    }

    private void backupDialog() {
        String[] options = {"Xuất toàn bộ sao lưu (.json)", "Nhập sao lưu hoặc chuyến đi (.json)"};
        new AlertDialog.Builder(this).setTitle("Sao lưu & khôi phục")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) startExportFull();
                    else startImportBackup();
                }).setNegativeButton("Đóng", null).show();
    }

    private void startExportFull() {
        pendingExportTripId = "";
        String fileName = "travel-vn-backup-" + dateText(System.currentTimeMillis(), "yyyyMMdd") + ".json";
        launchCreateJson(fileName);
    }

    private void startExportTrip(Trip item) {
        if (item == null || item.id().isEmpty()) return;
        pendingExportTripId = item.id();
        String slug = TravelCatalog.fold(item.title()).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) slug = "chuyen-di";
        launchCreateJson("travel-vn-" + slug + ".json");
    }

    private void launchCreateJson(String fileName) {
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, fileName), EXPORT_BACKUP_REQUEST);
        } catch (ActivityNotFoundException error) {
            pendingExportTripId = "";
            notifyUser("Thiết bị chưa có trình lưu tệp.");
        }
    }

    private void startImportBackup() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"}),
                    IMPORT_BACKUP_REQUEST);
        } catch (ActivityNotFoundException error) {
            notifyUser("Thiết bị chưa có trình chọn tệp.");
        }
    }

    private void handleExportBackup(int result, Intent data) {
        String exportTripId = pendingExportTripId;
        pendingExportTripId = "";
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        new Thread(() -> {
            try {
                JSONObject payload = exportTripId.isEmpty()
                        ? TripBackup.exportFull(storage)
                        : TripBackup.exportSingleTrip(storage, exportTripId);
                TripBackup.writeToUri(this, uri, payload);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        notifyUser(exportTripId.isEmpty() ? "Đã xuất bản sao lưu." : "Đã xuất tệp chuyến đi.");
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) notifyUser("Chưa xuất được tệp sao lưu.");
                });
            }
        }, "travel-export-backup").start();
    }

    private void handleImportBackup(int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        new Thread(() -> {
            try {
                TripBackup.ImportPreview preview = TripBackup.readPreview(this, uri);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    boolean single = "single-trip".equals(preview.kind());
                    String title = single ? "Nhập chuyến đi" : "Khôi phục bản sao lưu";
                    String message = single
                            ? "Nhập chuyến \"" + preview.tripTitle() + "\" vào danh sách chuyến đi của bạn?"
                            : "Khôi phục " + preview.tripCount() + " chuyến đi cùng lịch trình, chi tiêu, hành lý, nhật ký và địa điểm đã lưu?\n\nDữ liệu hiện tại trên thiết bị sẽ được thay thế.";
                    new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                            .setNegativeButton("Hủy", null)
                            .setPositiveButton(single ? "Nhập chuyến" : "Khôi phục", (d, w) -> {
                                try {
                                    TripBackup.ImportResult imported = TripBackup.applyImport(storage, preview);
                                    TravelDb.get(this).syncFromPrefs(storage);
                                    reloadTrips();
                                    trip = null;
                                    notifyUser(imported.message());
                                    navigate(TRIPS);
                                } catch (JSONException error) {
                                    notifyUser("Không áp dụng được dữ liệu từ tệp này.");
                                }
                            }).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        notifyUser("Tệp không hợp lệ hoặc không đọc được.");
                    }
                });
            }
        }, "travel-import-backup").start();
    }

    private void myReviews() {
        String key = "reviews:" + TravelCloud.session(this).optString("uid");
        JSONArray saved = savedArray(key);
        String[] values = new String[saved.length()];
        for (int i = 0; i < values.length; i++) values[i] = saved.optString(i);
        AlertDialog.Builder list = new AlertDialog.Builder(this).setTitle("Đánh giá của tôi (" + values.length + ")")
                .setNegativeButton("Đóng", null).setPositiveButton("★ Viết đánh giá", (d, w) -> {
                    LinearLayout editor = column();
                    editor.setPadding(dp(20), dp(10), dp(20), dp(4));
                    EditText name = field(editor, "Tên địa điểm / quán ăn", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 100);
                    line(editor, "Chọn số sao", 12, MUTED, false);
                    final int[] chosenStars = {5};
                    LinearLayout starRow = row();
                    TextView[] starButtons = new TextView[5];
                    Runnable paint = () -> {
                        for (int i = 0; i < 5; i++) {
                            boolean active = i < chosenStars[0];
                            starButtons[i].setText(active ? "★" : "☆");
                            starButtons[i].setTextColor(active ? 0xFFE69500 : MUTED);
                        }
                    };
                    for (int i = 0; i < 5; i++) {
                        int val = i + 1;
                        TextView star = new TextView(this);
                        star.setTextSize(28);
                        star.setGravity(Gravity.CENTER);
                        star.setOnClickListener(v -> { chosenStars[0] = val; paint.run(); });
                        starButtons[i] = star;
                        starRow.addView(star, new LinearLayout.LayoutParams(0, -2, 1));
                    }
                    paint.run();
                    editor.addView(starRow);
                    gap(editor, 8);
                    EditText note = field(editor, "Cảm nhận của bạn", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 500);
                    note.setSingleLine(false);
                    AlertDialog write = new AlertDialog.Builder(this).setTitle("Đánh giá riêng tư")
                            .setView(editor).setNegativeButton("Hủy", null).setPositiveButton("Lưu", null).create();
                    write.setOnShowListener(event -> write.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                        String place = name.getText().toString().trim();
                        String review = note.getText().toString().trim();
                        if (place.isEmpty()) { name.setError("Nhập tên địa điểm"); return; }
                        if (review.isEmpty()) { note.setError("Nhập cảm nhận của bạn"); return; }
                        if (writeArray(key, saved.put(place + "\n★ " + chosenStars[0] + "/5 · " + review))) {
                            write.dismiss();
                            myReviews();
                        }
                    }));
                    write.show();
                });
        if (values.length == 0) list.setMessage("Đánh giá bạn viết ở đây chỉ lưu trên thiết bị này.");
        else list.setItems(values, (d, which) -> new AlertDialog.Builder(this)
                .setTitle("Đánh giá của tôi")
                .setMessage(values[which])
                .setPositiveButton("Đóng", null)
                .setNeutralButton("Xóa", (d2, w2) -> {
                    saved.remove(which);
                    if (writeArray(key, saved)) {
                        notifyUser("Đã xóa đánh giá.");
                        myReviews();
                    }
                }).show());
        list.show();
    }

    private void bookmarks() {
        List<String> saved = new ArrayList<>();
        storage.getAll().forEach((key, value) -> {
            if (key.startsWith("bookmark:") && Boolean.TRUE.equals(value) && key.indexOf(':', 9) > 9) saved.add(key);
        });
        saved.sort(String::compareToIgnoreCase);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Địa điểm đã lưu (" + saved.size() + ")").setNegativeButton("Đóng", null);
        if (saved.isEmpty()) dialog.setMessage("Bấm ☆ Lưu địa điểm trong tab Khám phá để xem lại tại đây.");
        else dialog.setItems(saved.stream().map(key -> {
            String[] fields = key.split(":", 3);
            return fields[2] + " · " + fields[1];
        }).toArray(String[]::new), (popup, index) -> {
            String key = saved.get(index);
            String[] fields = key.split(":", 3);
            String areaName = fields[1];
            String placeName = fields[2];
            String[] opts = {"Mở trong Khám phá", "+ Thêm vào chuyến đi", "Xem trên Google Maps", "Bỏ lưu địa điểm này"};
            new AlertDialog.Builder(this)
                    .setTitle(placeName + " · " + areaName)
                    .setItems(opts, (d2, which) -> {
                        switch (which) {
                            case 0 -> {
                                exploreCity = areaName;
                                exploreCategory = 0;
                                exploreQuery = placeName;
                                showTab(EXPLORE);
                            }
                            case 1 -> addPlaceToTrip(placeName, areaName, Double.NaN, Double.NaN);
                            case 2 -> openMaps(placeName + " " + areaName);
                            case 3 -> {
                                storage.edit().remove(key).apply();
                                notifyUser("Đã bỏ lưu " + placeName + ".");
                                bookmarks();
                            }
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });
        dialog.show();
    }

    private void photoCredit() {
        String[] credits = java.util.Arrays.stream(TravelCatalog.DESTINATIONS)
                .map(city -> city.name() + " · " + city.author() + " · " + city.license()).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Ảnh Wikimedia Commons")
                .setItems(credits, (dialog, index) -> {
                    TravelCatalog.Destination city = TravelCatalog.DESTINATIONS[index];
                    openLink("https://commons.wikimedia.org/wiki/File:" + Uri.encode(city.file()));
                }).setNegativeButton("Đóng", null).show();
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException error) {
            notifyUser("Thiết bị chưa có trình duyệt.");
        }
    }

    private long positiveAmount(EditText input) {
        String value = input.getText().toString();
        if (value.matches("[0-9]{1,12}")) {
            long amount = Long.parseLong(value);
            if (amount > 0) return amount;
        }
        input.setError("Nhập số tiền lớn hơn 0 (tối đa 12 chữ số)");
        return 0;
    }

    private String money(long value) {
        return numbers.format(value) + " ₫";
    }

    private void heading(String label, String title) {
        line(content, label, 12, BLUE, true).setLetterSpacing(0.12f);
        gap(content, 4);
        line(content, title, 28, NAVY, true);
        gap(content, 17);
    }

    private TextView line(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextColor(color);
        label.setTextSize(size);
        if (bold) label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(label, new LinearLayout.LayoutParams(-1, -2));
        return label;
    }

    private TextView action(String value, int fill, int color, Runnable click) {
        TextView button = new TextView(this);
        button.setText(value);
        button.setTextSize(13);
        button.setTextColor(color);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setPadding(dp(6), dp(6), dp(6), dp(6));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26809BD4), rounded(fill, 22), null));
        button.setOnClickListener(view -> click.run());
        button.setFocusable(true);
        button.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        return button;
    }

    private EditText field(LinearLayout parent, String hint, int type, int limit) {
        TextView label = line(parent, hint, 14, NAVY, true);
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        input.setHint(hint);
        input.setInputType(type);
        input.setSingleLine();
        GradientDrawable surface = rounded(WHITE, 18);
        surface.setStroke(dp(1), BORDER);
        input.setBackground(surface);
        input.setMinHeight(dp(48));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        parent.addView(input, new LinearLayout.LayoutParams(-1, -2));
        gap(parent, 10);
        return input;
    }

    private LinearLayout card(LinearLayout parent, int color) {
        LinearLayout card = column();
        card.setPadding(dp(17), dp(15), dp(17), dp(15));
        GradientDrawable background = rounded(color, 24);
        if (color == WHITE) background.setStroke(dp(1), BORDER);
        card.setBackground(background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(card, params);
        return card;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    private void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

}
