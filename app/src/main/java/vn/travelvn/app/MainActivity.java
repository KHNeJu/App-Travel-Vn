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
    static int BLUE = 0xFF265FC4;
    static int NAVY = 0xFF102746;
    static int MUTED = 0xFF52647E;
    static int PAGE = 0xFFF3F8FC;
    static int TINT = 0xFFEAF1FF;
    static int BORDER = 0xFFE8EDF5;
    static int WHITE = Color.WHITE;
    static int GREEN = 0xFF086644;
    static int RED = 0xFFAA3030;
    private static final int[] TAB_LABELS = {R.string.tab_home, R.string.tab_explore, R.string.tab_memories, R.string.tab_menu};
    private static final String[] EXPLORE_FILTERS = {"Tất cả", "Cẩm nang", "Chỗ ở", "Tham quan", "Ăn uống",
            "Biển", "Thiên nhiên", "Cà phê", "Lịch sử", "Giải trí", "Mua sắm"};
    static final int HOME = 0, EXPLORE = 1, MEMORIES = 2, MENU = 3, TRIPS = 4, CALENDAR = 5;
    static final int PLAN = 0, TRIP_EXPLORE = 1, GUIDE = 2, MONEY = 3, JOURNAL = 4;
    private static final int ACCOUNT_REQUEST = 42;
    static final int ROUTE_REQUEST = 43;
    static final int JOURNAL_PHOTO_REQUEST = 44;
    private static final int EXPORT_BACKUP_REQUEST = 45;
    private static final int IMPORT_BACKUP_REQUEST = 46;
    private static final int EXPORT_PDF_REQUEST = 47;
    private static final int LOCATION_PERMISSION_REQUEST = 48;
    private static final int NOTIFICATION_PERMISSION_REQUEST = 49;
    static final LruCache<String, Bitmap> JOURNAL_PHOTOS = new LruCache<>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap photo) { return photo.getAllocationByteCount(); }
    };
    private static final int[] NAV_ICONS = {0, 2, 8, 9};
    private static final String[] SECTIONS = {"Kế hoạch", "Khám phá", "Cẩm nang", "Chi tiêu", "Nhật ký"};
    static final String[] DESTINATIONS = {"Phú Quốc", "Nha Trang", "Huế", "Sa Pa", "Quy Nhơn", "Đà Lạt", "Hội An", "Phú Yên", "Mũi Né", "Ninh Bình", "Đà Nẵng"};
    private static final String[] PEOPLE = {"Bạn", "Linh", "An", "Huy", "Mai"};
    static final String[] PACKING = {"Giấy tờ tùy thân", "Sạc điện thoại", "Đồ vệ sinh cá nhân", "Áo khoác nhẹ", "Giày đi bộ", "Thuốc cá nhân"};
    static final String[] DAY_NAMES = {"Cố đô & Tràng An", "Bái Đính & Thung Nham", "Tam Cốc thong thả"};
    static final String[][] PLACES = {
        {"08:00   Cố đô Hoa Lư", "10:30   Tràng An", "15:30   Hang Múa"},
        {"08:30   Chùa Bái Đính", "12:00   Cơm cháy dê núi", "14:00   Vườn chim Thung Nham"},
        {"07:30   Đạp xe Tam Cốc", "10:00   Bến thuyền Tam Cốc", "13:30   Cà phê ngắm núi"}
    };

    static final Trip SAMPLE = new Trip("", "Ninh Bình cuối tuần", "Ninh Bình", 3, 5, 10_000_000, "", 0,
            java.util.Collections.emptyList(), false);

    static final String[] EXPENSE_CATEGORIES = {"Ăn uống", "Chỗ ở", "Di chuyển", "Vé tham quan", "Mua sắm", "Khác"};
    static final int[] EXPENSE_CAT_COLORS = {0xFFE07A2F, 0xFF265FC4, 0xFF086644, 0xFF7B4EC2, 0xFFC23B6E, 0xFF52647E};
    record Trip(String id, String title, String destination, int days, int people, long budget,
                        String interests, long startAt, List<String> stops, boolean manual) implements TripRepository.TripValues {}
    record Expense(int storageIndex, String name, int payer, long amount, int participants, String category) {}
    record PackingItem(String name, boolean checked) {}
    record JournalEntry(int storageIndex, String text, long at, String photo) {}

    final List<Trip> trips = new ArrayList<>();
    private final NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
    SharedPreferences storage;
    TripRepository tripRepository;
    LinearLayout root;
    LinearLayout content;
    int tab;
    int day;
    int section;
    private int tripUtilityTab = -1;
    private boolean inMenuSubpage;
    Trip trip;
    private boolean openingRoute;
    private String discoverFilter = "Tất cả";
    private String exploreCity = "";
    private int exploreCategory;
    private String exploreQuery = "";
    String documentKey;
    private String pendingExportTripId = "";
    String pendingJournalKey = "";
    int pendingJournalIndex = -1;
    String pendingJournalText = "";
    String pendingJournalPhoto = "";
    String pendingJournalTempPhoto = "";
    final TripWizardController wizard = new TripWizardController();
    private final TripWizardSection wizardSection = new TripWizardSection(this);
    private final PlaceDetailExpander placeDetailExpander = new PlaceDetailExpander(this);
    private final ExpenseSection expenseSection = new ExpenseSection(this);
    private final ItinerarySection itinerarySection = new ItinerarySection(this);
    private final JournalAndPackingSection journalAndPackingSection = new JournalAndPackingSection(this);
    private Trip pendingPdfTrip;
    private Runnable pendingLocationAction;
    private Runnable pendingNotificationAction;

    @Override
    protected void onCreate(Bundle state) {
        TravelAppearance.applyTheme(this);
        super.onCreate(state);
        TravelAppearance.apply(this);
        storage = getSharedPreferences("travel-vn", MODE_PRIVATE);
        tripRepository = new TripRepository(this);
        tripRepository.migrateLegacyData(storage);
        PlaceIndex.warmUp(this);
        reloadTrips();
        if (state != null) {
            tab = state.getInt("navTab");
            day = state.getInt("day");
            section = state.getInt("tripSection");
            tripUtilityTab = state.getInt("tripUtilityTab", -1);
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
            wizard.restore(state);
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
        if (wizard.step >= 0) showWizard();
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
                    if (connected) {
                        int pending = tripRepository != null ? tripRepository.countPendingSyncQueue() : 0;
                        notifyUser(pending > 0
                                ? "🟢 Đã kết nối lại mạng · Có " + pending + " thay đổi chờ đồng bộ."
                                : "🟢 Đã kết nối mạng. Travel VN sẵn sàng.");
                        if (pending > 0 && wizard.step < 0) showTab(tab);
                    } else {
                        notifyUser("🌐 Bạn đang ngoại tuyến. Thay đổi sẽ được lưu vào hàng đợi SQLite.");
                    }
                }

                @Override
                public void onTripEventReceived(String action, Intent intent) {
                    reloadTrips();
                    if (wizard.step < 0) showTab(tab);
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

    void reloadTrips() {
        trips.clear();
        trips.add(SAMPLE);
        for (TravelDb.TripRow row : tripRepository.loadTrips()) {
            trips.add(new Trip(row.id(), row.title(), row.destination(), row.days(), row.people(),
                    row.budget(), row.interests(), row.startAt(), row.stops(), row.manual()));
        }
    }

    private Trip mostRecentlySelectedTrip() {
        if (storage.contains("lastSelectedTripId")) {
            String lastId = storage.getString("lastSelectedTripId", "");
            for (Trip candidate : trips) {
                if (candidate.id().equals(lastId)) return candidate;
            }
        }
        return trips.get(trips.size() - 1);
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
            if (plan.stream().anyMatch(entry -> ItineraryPlanner.title(entry).equals(place))) {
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

    void saveStopCoords(String tripId, String placeTitle, double lat, double lon) {
        String key = "coords:" + tripId;
        try {
            JSONObject map = new JSONObject(storage.getString(key, "{}"));
            map.put(TravelCatalog.fold(placeTitle), new JSONArray().put(lat).put(lon));
            storage.edit().putString(key, map.toString()).apply();
        } catch (JSONException ignored) {
            // Keep schedule saved even if optional custom coordinates cannot be persisted.
        }
    }

    PlaceIndex.Coords customStopCoords(String tripId, String placeTitle) {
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
        state.putInt("tripUtilityTab", tripUtilityTab);
        state.putString("documentKey", documentKey);
        state.putString("pendingExportTripId", pendingExportTripId);
        state.putString("pendingJournalKey", pendingJournalKey);
        state.putInt("pendingJournalIndex", pendingJournalIndex);
        state.putString("pendingJournalText", pendingJournalText);
        state.putString("pendingJournalPhoto", pendingJournalPhoto);
        state.putString("pendingJournalTempPhoto", pendingJournalTempPhoto);
        wizard.save(state);
        state.putString("exploreCity", exploreCity);
        state.putInt("exploreCategory", exploreCategory);
        state.putString("exploreQuery", exploreQuery);
        if (trip != null) state.putString("trip", trip.id());
    }

    @Override
    public void onBackPressed() {
        if (wizard.step == 0) {
            wizard.close();
            showTab(tab);
        } else if (wizard.step > 0) {
            wizard.back();
            showWizard();
        } else if (trip != null && tripUtilityTab >= 0) { tripUtilityTab = -1; showTab(TRIPS); }
        else if (trip != null) navigate(TRIPS);
        else if (inMenuSubpage) showTab(MENU);
        else if (tab != HOME) navigate(HOME);
        else super.onBackPressed();
    }

    private void navigate(int selected) {
        trip = null;
        tripUtilityTab = -1;
        inMenuSubpage = false;
        discoverFilter = "Tất cả";
        showTab(selected);
    }

    void openTrip(Trip selected, int selectedSection) {
        openTrip(selected, selectedSection, 0);
    }

    void openTrip(Trip selected, int selectedSection, int selectedDay) {
        trip = selected;
        storage.edit().putString("lastSelectedTripId", selected.id()).apply();
        tripUtilityTab = -1;
        section = selectedSection;
        day = Math.max(0, Math.min(selectedDay, Math.max(0, selected.days() - 1)));
        discoverFilter = "Tất cả";
        expenseSection.resetFilter();
        showTab(TRIPS);
    }

    void showTab(int selected) {
        tab = selected;
        inMenuSubpage = false;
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
        for (int i = 0; i < TAB_LABELS.length; i++) {
            int index = i;
            String tabTitle = getString(TAB_LABELS[i]);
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
            TextView label = line(item, tabTitle, 11, color, active);
            label.setGravity(Gravity.CENTER);
            item.setContentDescription(tabTitle);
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
        header.addView(accountAvatar(name, 44), new LinearLayout.LayoutParams(dp(44), dp(44)));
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
        weatherBadge.setBackground(rounded(TravelAppearance.isDark(this) ? 0xDD1B2633 : 0xEEFFFFFF, 16));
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
                : plan.isEmpty() ? "Bạn có thể thêm điểm dừng cho hôm nay." : "Trong lịch hôm nay · " + ItineraryPlanner.title(plan.get(0));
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
        LinearLayout stay = card(content, TravelAppearance.warmTint(this));
        line(stay, lodging.isEmpty() ? "Tìm chỗ ở tại " + item.destination() : lodging, 17, NAVY, true);
        stay.addView(action("Xem chỗ ở trên Google Maps", WHITE, BLUE,
                () -> openMaps(lodging.isEmpty() ? "khách sạn và homestay " + item.destination() : lodging + " " + item.destination())));
        stay.addView(action(lodging.isEmpty() ? "Đã đặt rồi? Thêm vào chuyến" : "Sửa chỗ ở",
                TravelAppearance.warmTint(this), BLUE, () -> editLodging(key, lodging)));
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
            LinearLayout panel = card(content, TravelAppearance.warmTint(this));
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
            panel.addView(action("Xem chuyến đi  ›", TravelAppearance.warmTint(this), BLUE, () -> openTrip(item, PLAN)));
        }
    }

    private void tripDetails() {
        Trip selectedTrip = trip;
        LinearLayout topBar = row();
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = action("‹  Chuyến đi", PAGE, BLUE, () -> {
            if (tripUtilityTab >= 0) { tripUtilityTab = -1; showTab(TRIPS); }
            else navigate(TRIPS);
        });
        back.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        back.setMaxLines(1);
        back.setEllipsize(TextUtils.TruncateAt.END);
        topBar.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        TextView shareBtn = action("Chia sẻ", PAGE, BLUE, () -> shareTrip(selectedTrip));
        shareBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
        shareBtn.setTextSize(12);
        topBar.addView(shareBtn, new LinearLayout.LayoutParams(-2, -2));
        if (!selectedTrip.id().isEmpty()) {
            TextView editBtn = action("Sửa", PAGE, NAVY, () -> editTrip(selectedTrip));
            editBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
            editBtn.setTextSize(12);
            topBar.addView(editBtn, new LinearLayout.LayoutParams(-2, -2));
            TextView deleteBtn = action("Xóa", PAGE, RED, () -> deleteTrip(selectedTrip));
            deleteBtn.setPadding(dp(8), dp(6), dp(8), dp(6));
            deleteBtn.setTextSize(12);
            topBar.addView(deleteBtn, new LinearLayout.LayoutParams(-2, -2));
        }
        content.addView(topBar);
        tripCard(selectedTrip);
        if (!selectedTrip.id().isEmpty()) {
            TravelDb.SyncMetaRow syncMeta = tripRepository.loadSyncMeta(selectedTrip.id());
            LinearLayout syncBar = row();
            syncBar.setGravity(Gravity.CENTER_VERTICAL);
            syncBar.setBackground(rounded(TINT, 14));
            syncBar.setPadding(dp(12), dp(8), dp(10), dp(8));
            String statusLabel;
            int statusColor = NAVY;
            if (syncMeta != null && "conflict".equals(syncMeta.syncState())) {
                statusLabel = "⚠️ Xung đột phiên bản · Cần đồng bộ";
                statusColor = RED;
            } else if (syncMeta != null && !syncMeta.cloudId().isEmpty()) {
                statusLabel = "☁️ Đã đồng bộ (v" + syncMeta.version() + ")"
                        + (syncMeta.inviteCode().isEmpty() ? "" : " · Mã: " + syncMeta.inviteCode());
                statusColor = GREEN;
            } else if (TravelCloud.available(this)) {
                statusLabel = "☁️ Chưa đồng bộ lên nhóm";
            } else {
                statusLabel = "📡 " + getString(R.string.status_offline_saved);
                statusColor = MUTED;
            }
            TextView statusText = line(syncBar, statusLabel, 12, statusColor, true);
            statusText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            int pendingQueue = tripRepository.countPendingSyncQueue();
            if (pendingQueue > 0) {
                TextView queueBtn = action("⏳ " + pendingQueue, WHITE, NAVY, () ->
                        TripGroupDialog.showSyncQueueDialog(this, () -> {
                            reloadTrips();
                            for (Trip t : trips) if (t.id().equals(selectedTrip.id())) trip = t;
                            showTab(TRIPS);
                        }));
                queueBtn.setMinHeight(dp(34));
                queueBtn.setTextSize(12);
                queueBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(-2, -2);
                qLp.setMarginEnd(dp(6));
                syncBar.addView(queueBtn, qLp);
            }
            TextView syncBtn = action(getString(R.string.action_sync_now), WHITE, BLUE, () ->
                    TripGroupDialog.syncTripNow(this, selectedTrip, 0, () -> {
                        reloadTrips();
                        for (Trip t : trips) if (t.id().equals(selectedTrip.id())) trip = t;
                        showTab(TRIPS);
                    }));
            syncBtn.setMinHeight(dp(34));
            syncBtn.setTextSize(12);
            syncBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            syncBar.addView(syncBtn, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams syncParams = new LinearLayout.LayoutParams(-1, -2);
            syncParams.bottomMargin = dp(10);
            content.addView(syncBar, syncParams);
        }
        chipRow(new String[]{"Hành lý " + packedCount(selectedTrip) + "/" + packingTotal(selectedTrip), "Tài liệu", "Thành viên", "🔔 Nhắc lịch"}, tripUtilityTab, index -> {
            tripUtilityTab = tripUtilityTab == index ? -1 : index;
            showTab(TRIPS);
        }, true);
        gap(content, 9);
        chipRow(SECTIONS, tripUtilityTab >= 0 ? -1 : section, index -> {
            tripUtilityTab = -1;
            section = index;
            discoverFilter = "Tất cả";
            showTab(TRIPS);
        }, true);
        gap(content, 15);
        if (tripUtilityTab >= 0) {
            showTripUtilityTab(selectedTrip, tripUtilityTab);
            gap(content, 44);
            return;
        }
        switch (section) {
            case PLAN -> itinerary();
            case TRIP_EXPLORE -> discover();
            case GUIDE -> guide();
            case MONEY -> expenses();
            case JOURNAL -> journal();
        }
        gap(content, 44);
    }

    private void showTripUtilityTab(Trip selectedTrip, int selected) {
        switch (selected) {
            case 0 -> journalAndPackingSection.packingPage(selectedTrip);
            case 1 -> journalAndPackingSection.documentsPage(selectedTrip);
            case 2 -> showMembersTab(selectedTrip);
            case 3 -> showReminderTab(selectedTrip);
        }
    }

    private void showMembersTab(Trip selectedTrip) {
        line(content, "Thành viên chuyến đi", 22, NAVY, true);
        line(content, "Quản lý danh sách người đi cùng và quyền truy cập nhóm.", 14, MUTED, false);
        gap(content, 12);
        String[] names = people(selectedTrip);
        LinearLayout panel = card(content, WHITE);
        line(panel, "Danh sách chia chi tiêu · " + names.length + " người", 15, NAVY, true);
        gap(panel, 6);
        for (int i = 0; i < names.length; i++) {
            int index = i;
            TextView member = action("●   " + names[i] + "     Đổi tên ›", PAGE, NAVY,
                    () -> renameMember(selectedTrip, index, names));
            member.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(5);
            panel.addView(member, params);
        }
        content.addView(action("Quản lý thành viên & nhóm", BLUE, WHITE, this::members));
    }

    private void showReminderTab(Trip selectedTrip) {
        line(content, "Nhắc lịch chuyến đi", 22, NAVY, true);
        line(content, "Nhận nhắc trước ngày khởi hành và theo dõi việc chuẩn bị.", 14, MUTED, false);
        gap(content, 12);
        LinearLayout panel = card(content, WHITE);
        TravelDb.ReminderRow reminder = selectedTrip.id().isEmpty() ? null
                : tripRepository.loadReminder(selectedTrip.id());
        if (reminder != null && reminder.enabled()) {
            line(panel, "🔔 Đang bật nhắc lịch", 16, GREEN, true);
            gap(panel, 4);
            line(panel, "Thời gian: " + new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.forLanguageTag("vi-VN"))
                    .format(new java.util.Date(reminder.triggerAt())), 14, NAVY, false);
            line(panel, reminder.body(), 13, MUTED, false);
        } else {
            line(panel, "Chưa đặt nhắc lịch", 16, NAVY, true);
            gap(panel, 4);
            line(panel, "Bạn có thể đặt lời nhắc trước ngày khởi hành hoặc gửi thông báo thử.", 14, MUTED, false);
        }
        gap(panel, 12);
        panel.addView(action("Nhắc trước ngày khởi hành 1 ngày", BLUE, WHITE,
                () -> configureTripReminder(selectedTrip, 0)));
        gap(panel, 6);
        panel.addView(action("Gửi thông báo thử sau 5 giây", TINT, BLUE,
                () -> configureTripReminder(selectedTrip, 1)));
        gap(panel, 6);
        panel.addView(action("Hủy nhắc lịch", WHITE, RED,
                () -> configureTripReminder(selectedTrip, 2)));
    }

    private void itinerary() { itinerarySection.showItinerary(); }

    private void openRoute() { itinerarySection.openRoute(); }

    void createTrip() {
        createTrip("");
    }

    private void createTrip(String suggestedDestination) {
        createTrip(suggestedDestination, "");
    }

    private void createTrip(String suggestedDestination, String firstStop) {
        wizard.begin(suggestedDestination, firstStop);
        showWizard();
    }

    void showWizard() {
        wizardSection.showWizard();
    }

    void nextStep() {
        wizard.next();
        showWizard();
    }

    void finishWizard(boolean manual, boolean assistant) {
        Trip draft = new Trip(UUID.randomUUID().toString(), wizard.destination, wizard.destination, wizard.dayCount(), wizard.travelers,
                wizard.budget, "", wizard.startAt, new ArrayList<>(wizard.stops), manual);
        if (!saveTrip(draft)) return;
        if (!wizard.lodging.isEmpty() && draft.startAt() > 0) {
            SharedPreferences.Editor editor = storage.edit();
            for (int d = 0; d < draft.days(); d++) {
                editor.putString("lodging:" + draft.id() + ":" + dateText(addDays(draft.startAt(), d), "yyyy-MM-dd"), wizard.lodging);
            }
            editor.apply();
        }
        wizard.reset();
        openTrip(draft, PLAN);
        if (assistant) openAssistant(draft, "Gợi ý lịch trình theo ngày cho chuyến " + draft.destination() + " của mình.");
    }

    long addDays(long date, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(date);
        calendar.add(Calendar.DAY_OF_YEAR, days);
        return calendar.getTimeInMillis();
    }

    String dateText(long date, String format) {
        return new SimpleDateFormat(format, Locale.forLanguageTag("vi-VN")).format(new java.util.Date(date));
    }

    private boolean saveTrip(Trip draft) {
        trips.add(draft);
        if (persistTrips()) {
            tripMembers(draft);
            enqueuePendingSync(draft, "Tạo chuyến đi: " + draft.title());
            return true;
        }
        trips.remove(trips.size() - 1);
        return false;
    }

    void enqueuePendingSync(Trip item, String summary) {
        if (item == null || item.id().isEmpty() || tripRepository == null) return;
        tripRepository.enqueueSyncChange(item.id(), "upsert_trip",
                summary == null || summary.isEmpty() ? item.title() : summary, "{}");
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
        return tripRepository.minRequiredPeople(item.id());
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
            if (updated.startAt() != item.startAt()) {
                int missingPack = Math.max(0, packingTotal(updated) - packedCount(updated));
                TripReminder.rescheduleOnDateChange(this, updated.id(), updated.title(),
                        updated.destination(), updated.startAt(), missingPack);
            }
            tripMembers(updated);
            enqueuePendingSync(updated, "Cập nhật chuyến đi: " + updated.title());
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
                    TravelDb.SyncMetaRow cloudMeta = tripRepository.loadSyncMeta(id);
                    String cloudIdToDelete = (cloudMeta != null && !cloudMeta.cloudId().isEmpty())
                            ? cloudMeta.cloudId() : "";
                    tripRepository.deleteTrip(id);
                    TripReminder.cancelAndRemove(this, id);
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
                            .remove("member_ids:" + id)
                            .remove("journal:" + id)
                            .remove("docs:" + id)
                            .remove("chat:" + id)
                            .remove("coords:" + id)
                            .apply();
                    if (!cloudIdToDelete.isEmpty()) {
                        String payloadJson = "{\"cloudId\":\"" + cloudIdToDelete.replace("\"", "") + "\"}";
                        long qId = tripRepository.enqueueSyncChange(id, "delete_trip",
                                "Xóa chuyến trên Cloud: " + item.title(), payloadJson);
                        if (TravelCloud.available(this) && qId > 0) {
                            new Thread(() -> {
                                GroupSyncClient.SyncOutcome out = GroupSyncClient.deleteCloudTrip(this, cloudIdToDelete);
                                tripRepository.updateSyncQueueStatus(qId,
                                        out.ok() ? SyncQueueLogic.STATUS_DONE : SyncQueueLogic.STATUS_FAILED,
                                        1, out.ok() ? "" : out.message(), System.currentTimeMillis());
                            }, "travel-cloud-delete-trip").start();
                        }
                    }
                    if (trip != null && trip.id().equals(item.id())) trip = null;
                    notifyUser(cloudIdToDelete.isEmpty() || TravelCloud.available(this)
                            ? "Đã xóa chuyến đi."
                            : "Đã xóa trên thiết bị và xếp hàng chờ xóa trên Cloud.");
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
        LinearLayout actions = row();
        actions.addView(action(getString(R.string.action_create_trip), NAVY, WHITE, this::createTrip),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView joinBtn = action(getString(R.string.action_join_code), TINT, BLUE, () ->
                TripGroupDialog.openJoinByCodeDialog(this, () -> {
                    reloadTrips();
                    showTab(TRIPS);
                }));
        LinearLayout.LayoutParams joinLp = new LinearLayout.LayoutParams(0, -2, 1);
        joinLp.setMarginStart(dp(8));
        actions.addView(joinBtn, joinLp);
        content.addView(actions);
        if (TravelCloud.available(this)) {
            gap(content, 8);
            TextView pullBtn = action("☁️ Tải chuyến đi từ Cloud", WHITE, BLUE, () ->
                    TripGroupDialog.pullAllTripsFromCloud(this, () -> {
                        reloadTrips();
                        showTab(TRIPS);
                    }));
            GradientDrawable pullBg = rounded(WHITE, 18);
            pullBg.setStroke(dp(1), BORDER);
            pullBtn.setBackground(pullBg);
            content.addView(pullBtn);
        }
        int pendingSync = tripRepository.countPendingSyncQueue();
        if (pendingSync > 0) {
            gap(content, 8);
            LinearLayout queueBanner = row();
            queueBanner.setGravity(Gravity.CENTER_VERTICAL);
            queueBanner.setBackground(rounded(TravelAppearance.warmTint(this), 14));
            queueBanner.setPadding(dp(12), dp(8), dp(10), dp(8));
            TextView qText = line(queueBanner, "⏳ " + pendingSync + " thay đổi đang chờ đồng bộ", 13, NAVY, true);
            qText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView qBtn = action("Xem / Gửi lại", WHITE, BLUE, () ->
                    TripGroupDialog.showSyncQueueDialog(this, () -> {
                        reloadTrips();
                        showTab(TRIPS);
                    }));
            qBtn.setMinHeight(dp(34));
            qBtn.setTextSize(12);
            qBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
            queueBanner.addView(qBtn, new LinearLayout.LayoutParams(-2, -2));
            content.addView(queueBanner);
        }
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

    void addCoverPhoto(LinearLayout parent, ExplorePhoto cover, String area, int height) {
        if (cover == null) return;
        ImageView photo = new ImageView(this);
        ExplorePhoto.bind(photo, cover.image());
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setContentDescription("Ảnh " + area + " của " + cover.author());
        parent.addView(photo, new LinearLayout.LayoutParams(-1, dp(height)));
    }

    ExplorePhoto destinationPhoto(String area) {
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

    String tripDates(Trip item) {
        if (item.id().isEmpty()) return "12–14 Th12";
        if (item.startAt() == 0) return "";
        return dateText(item.startAt(), "d/M") + "–" + dateText(addDays(item.startAt(), item.days() - 1), "d/M");
    }

    private void askAssistant() {
        Trip current = trip;
        if (current == null && tab == HOME) current = homeTrip();
        openAssistant(current != null ? current : mostRecentlySelectedTrip(), "");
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
        Trip selected = item == null ? mostRecentlySelectedTrip() : item;
        String[] names = item == null ? new String[]{"Tạo Trip", "Ghi chi tiêu", "Tài liệu", "Lịch trình"}
                : new String[]{"Lịch trình", "Ghi chi tiêu", "Hành lý", "Tài liệu"};
        int[] icons = item == null ? new int[]{6, 10, 7, 3} : new int[]{3, 10, 1, 7};
        Runnable schedule = () -> openTrip(selected, PLAN, Math.max(today, 0));
        Runnable money = () -> openTrip(selected, MONEY);
        Runnable docs = () -> documents(selected);
        Runnable[] actions = item == null ? new Runnable[]{this::createTrip, money, docs, () -> navigate(CALENDAR)}
                : new Runnable[]{schedule, money, () -> packing(selected), docs};
        int[] fills = {TINT, TravelAppearance.warmTint(this), TravelAppearance.greenTint(this), WHITE};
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

    void chipRow(String[] labels, int active, java.util.function.IntConsumer click, boolean scrollable) {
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
                LinearLayout specCard = card(listPanel, TravelAppearance.warmTint(this));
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
                    spPrice.setBackground(rounded(TravelAppearance.greenTint(this), 10));
                    spPrice.setPadding(dp(7), dp(3), dp(7), dp(3));
                    spRow.addView(spPrice);
                    specCard.addView(spRow);
                    gap(specCard, 6);
                }
            } else if ("Chỗ ở".equals(discoverFilter) && q.isEmpty()) {
                LinearLayout stayCard = card(listPanel, TravelAppearance.warmTint(this));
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
                    pricePill.setBackground(rounded(TravelAppearance.greenTint(this), 10));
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
                    if (list.stream().anyMatch(activity -> ItineraryPlanner.title(activity).equals(spot.title()))) {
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
            boolean overview = exploreCategory == 0 && exploreQuery.isEmpty() && exploreCity.isEmpty();
            if (overview) {
                exploreGuideStrip(section, false, true);
                gap(section, 28);
                exploreGuideStrip(section, true, true);
                gap(section, 28);
            }
            LinearLayout results = column();
            section.addView(results);
            new PlaceFeed(this, results, area, EXPLORE_FILTERS[exploreCategory], exploreQuery,
                    "", null);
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
                if (list.stream().anyMatch(activity -> ItineraryPlanner.title(activity).equals(spot.name()))) {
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

    void attachExpandablePlaceDetails(LinearLayout card, LinearLayout headerRow, String title,
                                     String category, String area, String description, String distanceText) {
        placeDetailExpander.attachExpandablePlaceDetails(card, headerRow, title, category, area, description, distanceText);
    }

    void openMaps(String query) {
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
            priceBadge.setBackground(rounded(TravelAppearance.greenTint(this), 12));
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
                if (list.stream().anyMatch(a -> ItineraryPlanner.title(a).equals(entryName))) {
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
        LinearLayout stayBox = card(content, TravelAppearance.warmTint(this));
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
            for (String act : activities(currentTrip, d)) plannedStops.add(ItineraryPlanner.title(act));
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
                            if (list.stream().anyMatch(a -> ItineraryPlanner.title(a).equals(e.title()))) {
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
        LinearLayout visited = card(content, TravelAppearance.greenTint(this));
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

    private void calendar() { itinerarySection.showCalendar(); }

    private String dayTitle(Trip item, int index) { return itinerarySection.dayTitle(item, index); }

    private List<String> activities(Trip item, int index) { return itinerarySection.activities(item, index); }

    private boolean saveActivities(List<String> list) { return itinerarySection.saveActivities(list); }

    private void openTripDay() { itinerarySection.openTripDay(); }

    private List<PackingItem> loadPacking(Trip item) { return journalAndPackingSection.loadPacking(item); }
    private boolean savePacking(Trip item, List<PackingItem> items) { return journalAndPackingSection.savePacking(item, items); }
    int packedCount(Trip item) { return journalAndPackingSection.packedCount(item); }
    int packingTotal(Trip item) { return journalAndPackingSection.packingTotal(item); }
    void packing(Trip item) { journalAndPackingSection.packing(item); }
    private void documents(Trip item) { journalAndPackingSection.documents(item); }

    private void members() {
        Trip selected = trip;
        if (selected == null) return;
        TripGroupDialog.showMembersSheet(this, selected, () -> {
            reloadTrips();
            for (Trip t : trips) {
                if (t.id().equals(selected.id())) {
                    trip = t;
                    break;
                }
            }
            showTab(TRIPS);
        });
    }

    void renameMember(Trip selected, int index, String[] currentNames) {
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
            List<MemberDirectory.Member> updatedMembers = MemberDirectory.renameAt(tripMembers(selected), index, next);
            tripRepository.saveTripMembers(selected.id(), storage, updatedMembers);
            enqueuePendingSync(selected, "Đổi tên thành viên: " + next);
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

        // 3. Expenses & settlement summary (unified with ExpenseSettlement + MemberDirectory UUIDs)
        List<MemberDirectory.Member> pdfMembers = tripMembers(target);
        String[] memberNames = MemberDirectory.namesOf(pdfMembers);
        List<TravelDb.ExpenseRow> expRows = tripRepository.loadExpenses(target.id());
        List<String> expLines = new ArrayList<>();
        List<ExpenseSettlement.Expense> calcRows = new ArrayList<>();
        long sum = 0;
        for (TravelDb.ExpenseRow r : expRows) {
            int payerIdx = MemberDirectory.resolvePayerIndex(r.payerId(), r.payer(), pdfMembers);
            if (payerIdx < 0 || payerIdx >= memberNames.length || r.amount() <= 0) continue;
            int participants = MemberDirectory.resolveParticipantsMask(r.participantIds(), r.participants(), pdfMembers, payerIdx);
            if (participants == 0) continue;
            sum += r.amount();
            expLines.add("• " + r.name() + " (" + r.category() + "): " + money(r.amount()) + " — " + memberNames[payerIdx] + " trả");
            calcRows.add(new ExpenseSettlement.Expense(r.amount(), payerIdx, participants));
        }
        if (expLines.isEmpty()) {
            expLines.add("Chưa ghi khoản chi nào.");
        } else {
            expLines.add(0, "Tổng chi tiêu: " + money(sum));
            ExpenseSettlement.Result settlement = ExpenseSettlement.calculate(memberNames.length, calcRows);
            long[] paidBy = settlement.paidBy();
            long[] shareBy = settlement.shareBy();
            long[] balanceBy = settlement.balanceBy();
            for (int m = 0; m < memberNames.length; m++) {
                long net = balanceBy[m];
                String netStr = net == 0 ? "Cân bằng" : (net > 0 ? "+" : "-") + money(Math.abs(net));
                expLines.add("  " + memberNames[m] + ": đã trả " + money(paidBy[m])
                        + " · phần chia " + money(shareBy[m]) + " (" + netStr + ")");
            }
            if (settlement.transfers().isEmpty()) {
                expLines.add("→ Mọi người đã cân bằng chi phí.");
            } else {
                for (ExpenseSettlement.Transfer t : settlement.transfers()) {
                    expLines.add("→ Đề xuất chuyển: " + memberNames[t.from()] + " -> " + memberNames[t.to()] + ": " + money(t.amount()));
                }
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

    private void configureTripReminder(Trip item, int action) {
        if (action == 2) {
            TripReminder.cancelAndRemove(this, item.id());
            notifyUser("Đã hủy nhắc lịch cho " + item.title() + ".");
            if (trip != null && trip.id().equals(item.id()) && tripUtilityTab == 3) showTab(TRIPS);
            return;
        }
        int code = TripReminder.codeForTrip(item.id());
        int missingPack = Math.max(0, packingTotal(item) - packedCount(item));
        Runnable execute = () -> {
            if (action == 0) {
                if (item.startAt() <= 0) {
                    notifyUser("Chuyến đi chưa đặt ngày khởi hành. Hãy bấm Sửa để chọn ngày trước.");
                    return;
                }
                long triggerAt = TripReminder.computeDepartureTrigger(item.startAt(), System.currentTimeMillis());
                String body = "Ngày mai khởi hành đi " + item.destination() + "!"
                        + (missingPack > 0 ? " Còn " + missingPack + " món hành lý chưa đánh dấu." : " Hành lý đã chuẩn bị đủ.");
                if (TripReminder.saveAndSchedule(this, item.id(), triggerAt,
                        "Sắp khởi hành · " + item.title(), body)) {
                    notifyUser("Đã lưu & đặt nhắc lịch trước ngày đi 1 ngày (tự phục hồi sau khởi động lại)!");
                }
            } else {
                String body = item.destination() + " (" + tripMeta(item) + ") · "
                        + (missingPack > 0 ? "Còn " + missingPack + " món hành lý cần chuẩn bị." : "Đã sẵn sàng lên đường!");
                if (TripReminder.schedule(this, code + 1, System.currentTimeMillis() + 5_000L,
                        "Travel VN · " + item.title(), body)) {
                    notifyUser("Sẽ gửi thông báo thử sau 5 giây…");
                }
            }
            if (trip != null && trip.id().equals(item.id()) && tripUtilityTab == 3) showTab(TRIPS);
        };
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingNotificationAction = execute;
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST);
        } else {
            execute.run();
        }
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

    private List<JournalEntry> loadJournal(String key) { return journalAndPackingSection.loadJournal(key); }
    private void deleteJournalPhoto(String filename) { journalAndPackingSection.deleteJournalPhoto(filename); }
    private void journal() { journalAndPackingSection.showJournal(); }
    private void handleJournalPhotoResult(int result, Intent data) { journalAndPackingSection.handleJournalPhotoResult(result, data); }

    JSONArray savedArray(String key) {
        JSONArray databaseValue = tripRepository.loadAuxArray(key);
        if (databaseValue != null) return databaseValue;
        try {
            return new JSONArray(storage.getString(key, "[]"));
        } catch (JSONException error) {
            notifyUser("Không đọc được dữ liệu đã lưu.");
            return new JSONArray();
        }
    }

    boolean writeArray(String key, JSONArray data) {
        if (storage.edit().putString(key, data.toString()).commit()) {
            tripRepository.saveAuxArray(key, data);
            return true;
        }
        notifyUser("Chưa lưu được dữ liệu. Vui lòng thử lại.");
        return false;
    }

    void notifyUser(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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
                tripRepository.syncFromPreferences(storage);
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
            if (writeArray(documentKey, docs)) {
                notifyUser("Đã lưu tài liệu");
                if (trip != null && tripUtilityTab == 1) showTab(TRIPS);
            }
        } catch (JSONException | SecurityException error) {
            notifyUser("Chưa lưu được tài liệu.");
        } finally {
            documentKey = null;
        }
    }


    private void expenses() { expenseSection.show(); }

    private String activityKey(Trip item, int index) { return itinerarySection.activityKey(item, index); }

    String[] people() {
        return people(trip);
    }

    List<MemberDirectory.Member> tripMembers(Trip item) {
        if (item == null) return java.util.Collections.emptyList();
        String[] fallback = item.id().isEmpty() ? PEOPLE : null;
        return tripRepository.ensureTripMembers(item.id(), storage, Math.max(1, item.people()), fallback);
    }

    String[] people(Trip item) {
        return MemberDirectory.namesOf(tripMembers(item));
    }

    private String accountName() {
        JSONObject session = TravelCloud.session(this);
        String name = session.optString("name").trim();
        if (name.isEmpty()) name = session.optString("email").trim();
        if (name.isEmpty()) name = storage.getString("displayName", "Khách").trim();
        return name.isEmpty() ? "Khách" : name;
    }

    private FrameLayout accountAvatar(String name, int size) {
        boolean loggedIn = signedIn();
        String[] words = name.trim().split("\\s+");
        String initials = loggedIn && words.length > 0 && !words[0].isEmpty()
                ? initials(words[0]) + (words.length > 1 ? initials(words[words.length - 1]) : "") : "KH";
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(rounded(TINT, 36));
        frame.setClipToOutline(true);
        frame.setContentDescription(loggedIn ? "Ảnh hồ sơ của " + name : "Đăng nhập Travel VN");
        TextView fallback = new TextView(this);
        fallback.setText(initials);
        fallback.setTextSize(size >= 60 ? 23 : 16);
        fallback.setTextColor(NAVY);
        fallback.setGravity(Gravity.CENTER);
        fallback.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        frame.addView(fallback, new FrameLayout.LayoutParams(-1, -1));
        if (loggedIn) {
            File image = TravelCloud.avatar(this, TravelCloud.session(this).optString("uid"));
            if (image.isFile()) {
                ImageView photo = new ImageView(this);
                photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photo.setImageURI(Uri.fromFile(image));
                photo.setContentDescription("Ảnh hồ sơ của " + name);
                frame.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            }
        }
        frame.setFocusable(true);
        frame.setOnClickListener(view -> openAccount());
        return frame;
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
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(accountAvatar(name, 65), new LinearLayout.LayoutParams(dp(65), dp(65)));
        LinearLayout identity = column();
        identity.setPadding(dp(14), 0, 0, 0);
        line(identity, name, 23, NAVY, true);
        line(identity, loggedIn ? TravelCloud.session(this).optString("email") : "Chưa đăng nhập", 14, MUTED, false);
        header.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(header);
        menuHeading("CHUYẾN ĐI");
        menuRow(1, "Chuyến đi của bạn", "", () -> navigate(TRIPS));
        menuRow(7, "Ví giấy tờ", "", () -> {
            Trip selected = mostRecentlySelectedTrip();
            openTrip(selected, PLAN);
            tripUtilityTab = 1;
            showTab(TRIPS);
        });
        menuRow(11, "Thống kê", "", () -> menuInfo("Thống kê", (trips.size() - 1) + " chuyến đi đã tạo\n"
                + visitedProvinces().size() + "/63 tỉnh/thành đã đánh dấu."));
        menuRow(12, "Công nợ", "", () -> openTrip(mostRecentlySelectedTrip(), MONEY));
        menuRow(13, "Đánh giá của tôi", "", this::myReviews);
        menuRow(3, "Lịch chuyến đi", "", () -> navigate(CALENDAR));
        menuRow(2, "Địa điểm đã lưu", "", this::bookmarks);
        menuRow(10, "Sao lưu & khôi phục", "", this::backupDialog);
        int pendingSyncCount = tripRepository.countPendingSyncQueue();
        menuRow(15, "Hàng đợi đồng bộ", pendingSyncCount > 0 ? pendingSyncCount + " chờ gửi" : "Trống",
                this::showSyncQueuePage);
        menuHeading("CÀI ĐẶT");
        menuRow(15, "Giao diện", TravelAppearance.label(this), this::chooseAppearance);
        if (loggedIn) menuRow(4, "Hồ sơ và tài khoản", "", this::openAccount);
        menuRow(17, getString(R.string.action_delete_account_data), "", this::confirmDeleteAccountData);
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
        menuRow(16, "Trợ giúp và góp ý", "", this::helpPage);
        menuRow(17, "Quyền riêng tư & điều khoản", "", this::showPrivacyTerms);
        menuRow(16, "Về ứng dụng", "", () -> {
            TravelDb.MigrationReport report = tripRepository.verifyMigrationIntegrity(storage);
            menuInfo("Travel VN", "Phiên bản " + BuildConfig.VERSION_NAME
                    + "\nỨng dụng lập kế hoạch và khám phá du lịch Việt Nam."
                    + "\n\nCơ sở dữ liệu SQLite (travel_vn.db v4):"
                    + "\n• Chuyến đi: " + report.tripsInDb() + " (Prefs: " + report.tripsInPrefs() + ")"
                    + "\n• Thành viên (UUID): " + report.membersMigrated()
                    + "\n• Hoạt động lịch trình: " + tripRepository.countTable("activities")
                    + "\n• Khoản chi tiêu: " + report.expensesInDb()
                    + "\n• Hàng đợi đồng bộ: " + tripRepository.countPendingSyncQueue() + " mục đang chờ"
                    + "\n• Đệm thời tiết Open-Meteo: " + tripRepository.countTable("weather_cache") + " khu vực"
                    + "\n• Toàn vẹn migration: " + (report.consistent() ? "OK" : "Cần kiểm tra"));
        });
        menuRow(8, "Nguồn ảnh điểm đến", "", this::photoCredit);
        if (BuildConfig.DEBUG && getString(R.string.travel_backend_url).isEmpty()) {
            menuRow(2, "Kết nối máy chủ thử nghiệm", "",
                    () -> startActivity(new Intent(this, AssistantActivity.class).putExtra("settings", true)));
        }
        gap(content, 12);
        if (loggedIn) {
            TextView signOut = action("Đăng xuất", WHITE, NAVY, this::signOutPage);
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
        LinearLayout page = menuPage("Quyền riêng tư & điều khoản", "Cách Travel VN lưu và sử dụng dữ liệu");
        LinearLayout card = card(page, WHITE);
        TextView body = line(card, text, 14, NAVY, false);
        body.setLineSpacing(dp(5), 1f);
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
        footer.addView(action("Tạo tài khoản miễn phí", 0xFF1267D8, Color.WHITE, () -> openAccount("signup")));
        footer.addView(action("Đã có tài khoản?  Đăng nhập", WHITE, BLUE, this::openAccount));
        root.addView(footer);
    }

    private LinearLayout menuPage(String title, String subtitle) {
        showTab(MENU);
        inMenuSubpage = true;
        content.removeAllViews();
        TextView back = action("‹  Menu", PAGE, BLUE, () -> showTab(MENU));
        back.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        content.addView(back);
        gap(content, 12);
        line(content, title, 25, NAVY, true);
        if (subtitle != null && !subtitle.isEmpty()) {
            gap(content, 4);
            line(content, subtitle, 14, MUTED, false);
        }
        gap(content, 14);
        return content;
    }

    private void menuInfo(String title, String message) {
        LinearLayout page = menuPage(title, "Thông tin Travel VN");
        LinearLayout info = card(page, WHITE);
        TextView text = line(info, message, 15, NAVY, false);
        text.setLineSpacing(dp(4), 1f);
    }

    private void helpPage() {
        LinearLayout page = menuPage("Trợ giúp và góp ý", "Bắt đầu nhanh với Travel VN");
        LinearLayout info = card(page, WHITE);
        line(info, "Khám phá", 16, NAVY, true);
        line(info, "Tìm địa điểm, xem cẩm nang và lưu nơi muốn ghé.", 14, MUTED, false);
        gap(info, 10);
        line(info, "Chuyến đi", 16, NAVY, true);
        line(info, "Tạo chuyến để quản lý lịch trình, chi tiêu, hành lý, tài liệu và nhật ký.", 14, MUTED, false);
        gap(page, 4);
        page.addView(action("Góp ý trên GitHub", BLUE, WHITE,
                () -> openLink("https://github.com/KHNeJu/App-Travel-Vn")));
    }

    private void signOutPage() {
        LinearLayout page = menuPage("Đăng xuất", "Chuyến đi đã lưu vẫn còn trên thiết bị này.");
        LinearLayout info = card(page, WHITE);
        line(info, "Bạn có thể đăng nhập lại sau bằng tài khoản email.", 14, MUTED, false);
        page.addView(action("Đăng xuất khỏi Travel VN", WHITE, RED, () -> {
            TravelCloud.signOut(this);
            showTab(MENU);
        }));
    }

    private void showSyncQueuePage() {
        List<SyncQueueLogic.QueueItem> items = tripRepository.loadSyncQueue(false);
        int pending = tripRepository.countPendingSyncQueue();
        LinearLayout page = menuPage("Hàng đợi đồng bộ", pending > 0
                ? pending + " thay đổi đang chờ hoặc cần gửi lại" : "Tất cả thay đổi đã được đồng bộ");
        if (!TravelCloud.available(this)) {
            LinearLayout offline = card(page, TINT);
            line(offline, "Đang ngoại tuyến. Thay đổi vẫn được lưu trên thiết bị.", 14, NAVY, false);
        }
        if (items.isEmpty()) {
            LinearLayout empty = card(page, WHITE);
            line(empty, "Hàng đợi đồng bộ đang trống.", 14, MUTED, false);
        }
        for (SyncQueueLogic.QueueItem item : items) {
            LinearLayout rowCard = card(page, WHITE);
            line(rowCard, item.summary().isEmpty() ? item.action() : item.summary(), 14, NAVY, true);
            String details = SyncQueueLogic.statusLabel(item.status());
            if (item.attempts() > 0) details += " · Số lần thử: " + item.attempts();
            if (!item.lastError().isEmpty()) details += " · " + item.lastError();
            line(rowCard, details, 12, MUTED, false);
            if (!SyncQueueLogic.STATUS_DONE.equals(item.status())) {
                gap(rowCard, 6);
                TextView retryOne = action("↻ Gửi lại mục này", TINT, BLUE, () ->
                        TripGroupDialog.retryQueueItem(this, item, () -> {
                            reloadTrips();
                            showSyncQueuePage();
                        }));
                retryOne.setMinHeight(dp(36));
                retryOne.setTextSize(12);
                rowCard.addView(retryOne);
            }
        }
        if (pending > 0) page.addView(action("↻ Gửi lại tất cả", BLUE, WHITE,
                () -> TripGroupDialog.retryAllPendingQueue(this, () -> {
                    reloadTrips();
                    showSyncQueuePage();
                })));
        if (TravelCloud.available(this)) {
            gap(page, 8);
            page.addView(action("☁️ Tải chuyến đi từ Cloud", TINT, BLUE,
                    () -> TripGroupDialog.pullAllTripsFromCloud(this, () -> {
                        reloadTrips();
                        showSyncQueuePage();
                    })));
        }
        if (items.stream().anyMatch(item -> SyncQueueLogic.STATUS_DONE.equals(item.status()))) {
            gap(page, 8);
            page.addView(action("Dọn mục đã gửi", WHITE, RED, () -> {
                tripRepository.clearDoneSyncQueue();
                showSyncQueuePage();
            }));
        }
    }

    private void chooseAppearance() {
        LinearLayout page = menuPage("Giao diện", "Chọn cách Travel VN hiển thị trên thiết bị này.");
        String current = TravelAppearance.mode(this);
        String[] modes = {"Theo thiết bị", "Sáng", "Tối"};
        String[] values = {"system", "light", "dark"};
        for (int i = 0; i < modes.length; i++) {
            int index = i;
            String mark = current.equals(values[i]) ? "✓  " : "";
            page.addView(action(mark + modes[i], current.equals(values[i]) ? BLUE : WHITE,
                    current.equals(values[i]) ? WHITE : NAVY, () -> {
                        TravelAppearance.setMode(this, values[index]);
                        recreate();
                    }));
            gap(page, 8);
        }
    }

    private void confirmDeleteAccountData() {
        LinearLayout page = menuPage("Xóa dữ liệu tài khoản", "Thao tác này không thể hoàn tác.");
        LinearLayout warning = card(page, TravelAppearance.warmTint(this));
        line(warning, "Toàn bộ chuyến đi, lịch trình, chi tiêu, nhật ký và nhắc lịch trên thiết bị sẽ bị xóa.", 14, NAVY, true);
        gap(warning, 6);
        line(warning, "Nếu có kết nối máy chủ, các chuyến đi riêng của bạn sẽ bị xóa; quyền chủ chuyến nhóm sẽ được chuyển cho thành viên khác.", 13, MUTED, false);
        page.addView(action("Xóa dữ liệu tài khoản", WHITE, RED, () -> {
            notifyUser("Đang xóa dữ liệu tài khoản…");
            new Thread(() -> {
                String cloudMsg = "";
                if (TravelCloud.available(this)) {
                    GroupSyncClient.SyncOutcome out = GroupSyncClient.deleteAccountData(this);
                    cloudMsg = out.message();
                }
                for (Trip t : new ArrayList<>(trips)) {
                    if (!t.id().isEmpty()) TripReminder.cancelAndRemove(this, t.id());
                }
                String uid = TravelCloud.session(this).optString("uid", "").trim();
                if (!uid.isEmpty()) {
                    File avatarFile = TravelCloud.avatar(this, uid);
                    if (avatarFile.isFile()) avatarFile.delete();
                    File coverFile = TravelCloud.cover(this, uid);
                    if (coverFile.isFile()) coverFile.delete();
                }
                storage.edit().clear().apply();
                tripRepository.syncFromPreferences(storage);
                tripRepository.clearAllSyncData();
                TravelCloud.signOut(this);
                String finalMsg = cloudMsg.isEmpty()
                        ? "Đã xóa toàn bộ dữ liệu trên thiết bị."
                        : cloudMsg + " Đã làm sạch dữ liệu trên thiết bị.";
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    trip = null;
                    reloadTrips();
                    notifyUser(finalMsg);
                    showTab(MENU);
                });
            }, "travel-delete-account-data").start();
        }));
    }

    private void backupDialog() {
        LinearLayout page = menuPage("Sao lưu & khôi phục", "Xuất hoặc nhập dữ liệu chuyến đi trên thiết bị này.");
        LinearLayout export = card(page, WHITE);
        line(export, "Xuất toàn bộ sao lưu", 16, NAVY, true);
        line(export, "Tạo tệp JSON gồm chuyến đi, hành lý, nhật ký, ảnh và tài liệu.", 13, MUTED, false);
        gap(export, 8);
        export.addView(action("Chọn nơi lưu tệp", BLUE, WHITE, this::startExportFull));
        LinearLayout restore = card(page, WHITE);
        line(restore, "Nhập hoặc khôi phục", 16, NAVY, true);
        line(restore, "Chọn tệp JSON để thêm chuyến đi hoặc khôi phục bản sao lưu.", 13, MUTED, false);
        gap(restore, 8);
        restore.addView(action("Chọn tệp sao lưu", TINT, BLUE, this::startImportBackup));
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
                        ? TripBackup.exportFull(this, storage)
                        : TripBackup.exportSingleTrip(this, storage, exportTripId);
                TripBackup.writeToUri(this, uri, payload);
                int omittedPhotos = payload.optInt("journalPhotosOmitted", 0);
                int omittedDocs = payload.optInt("documentsOmitted", 0);
                String summary = TripBackup.formatExportSummary(payload, exportTripId.isEmpty());
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        if (omittedPhotos > 0 || omittedDocs > 0) {
                            menuInfo("Hoàn tất sao lưu · Có mục bị bỏ qua", summary);
                        } else {
                            notifyUser(summary);
                        }
                    }
                });
            } catch (Exception error) {
                String msg = error.getMessage() != null && !error.getMessage().isEmpty()
                        ? error.getMessage() : "Chưa xuất được tệp sao lưu.";
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) notifyUser(msg);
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
                    LinearLayout page = menuPage(title, "Xem lại nội dung trước khi tiếp tục.");
                    LinearLayout summary = card(page, WHITE);
                    TextView details = line(summary, message, 14, NAVY, false);
                    details.setLineSpacing(dp(4), 1f);
                    page.addView(action(single ? "Nhập chuyến đi" : "Khôi phục bản sao lưu", BLUE, WHITE,
                            () -> applyImportPreview(preview)));
                });
            } catch (Exception error) {
                String detail = error.getMessage() != null && !error.getMessage().isEmpty()
                        ? error.getMessage() : "Tệp không hợp lệ hoặc không đọc được.";
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        notifyUser(detail);
                    }
                });
            }
        }, "travel-import-backup").start();
    }

    private void applyImportPreview(TripBackup.ImportPreview preview) {
        new Thread(() -> {
            try {
                TripBackup.ImportResult imported = TripBackup.applyImport(this, storage, preview);
                tripRepository.syncFromPreferences(storage);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    reloadTrips();
                    trip = null;
                    notifyUser(imported.message());
                    navigate(TRIPS);
                });
            } catch (JSONException error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) notifyUser("Không áp dụng được dữ liệu từ tệp này.");
                });
            }
        }, "travel-import-restore").start();
    }

    private void myReviews() {
        String key = "reviews:" + TravelCloud.session(this).optString("uid");
        JSONArray reviews = savedArray(key);
        LinearLayout page = menuPage("Đánh giá của tôi", reviews.length() + " đánh giá lưu trên thiết bị này");
        page.addView(action("+ Viết đánh giá", BLUE, WHITE, () -> reviewEditor(key)));
        gap(page, 10);
        if (reviews.length() == 0) {
            LinearLayout empty = card(page, WHITE);
            line(empty, "Đánh giá bạn viết ở đây chỉ lưu trên thiết bị này.", 14, MUTED, false);
            return;
        }
        for (int i = reviews.length() - 1; i >= 0; i--) {
            int index = i;
            LinearLayout item = card(page, WHITE);
            line(item, reviews.optString(i), 14, NAVY, false);
            gap(item, 5);
            item.addView(action("Xóa đánh giá", WHITE, RED, () -> {
                JSONArray latest = savedArray(key);
                if (index < latest.length()) latest.remove(index);
                if (writeArray(key, latest)) {
                    notifyUser("Đã xóa đánh giá.");
                    myReviews();
                }
            }));
        }
    }

    private void reviewEditor(String key) {
        LinearLayout page = menuPage("Viết đánh giá", "Đánh giá này chỉ được lưu trên thiết bị.");
        LinearLayout editor = card(page, WHITE);
        EditText name = field(editor, "Tên địa điểm / quán ăn",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 100);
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
            int value = i + 1;
            TextView star = new TextView(this);
            star.setTextSize(28);
            star.setGravity(Gravity.CENTER);
            star.setOnClickListener(view -> { chosenStars[0] = value; paint.run(); });
            starButtons[i] = star;
            starRow.addView(star, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        paint.run();
        editor.addView(starRow);
        EditText note = field(editor, "Cảm nhận của bạn",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 500);
        note.setSingleLine(false);
        page.addView(action("Lưu đánh giá", BLUE, WHITE, () -> {
            String place = name.getText().toString().trim();
            String review = note.getText().toString().trim();
            if (place.isEmpty()) { name.setError("Nhập tên địa điểm"); return; }
            if (review.isEmpty()) { note.setError("Nhập cảm nhận của bạn"); return; }
            JSONArray latest = savedArray(key);
            latest.put(place + "\n★ " + chosenStars[0] + "/5 · " + review);
            if (writeArray(key, latest)) myReviews();
        }));
    }

    private void bookmarks() {
        List<String> saved = new ArrayList<>();
        storage.getAll().forEach((key, value) -> {
            if (key.startsWith("bookmark:") && Boolean.TRUE.equals(value) && key.indexOf(':', 9) > 9) saved.add(key);
        });
        saved.sort(String::compareToIgnoreCase);
        LinearLayout page = menuPage("Địa điểm đã lưu", saved.size() + " địa điểm");
        if (saved.isEmpty()) {
            LinearLayout empty = card(page, WHITE);
            line(empty, "Bấm ☆ Lưu địa điểm trong tab Khám phá để xem lại tại đây.", 14, MUTED, false);
            page.addView(action("Mở Khám phá", BLUE, WHITE, () -> showTab(EXPLORE)));
            return;
        }
        for (String key : saved) {
            String[] fields = key.split(":", 3);
            if (fields.length < 3) continue;
            String areaName = fields[1];
            String placeName = fields[2];
            LinearLayout item = card(page, WHITE);
            line(item, placeName, 16, NAVY, true);
            line(item, areaName, 13, MUTED, false);
            gap(item, 7);
            item.addView(action("Mở trong Khám phá", TINT, BLUE, () -> {
                exploreCity = areaName;
                exploreCategory = 0;
                exploreQuery = placeName;
                showTab(EXPLORE);
            }));
            gap(item, 5);
            item.addView(action("Xem trên Google Maps", PAGE, NAVY, () -> openMaps(placeName + " " + areaName)));
            gap(item, 5);
            item.addView(action("Bỏ lưu địa điểm", WHITE, RED, () -> {
                storage.edit().remove(key).apply();
                notifyUser("Đã bỏ lưu " + placeName + ".");
                bookmarks();
            }));
        }
    }

    private void photoCredit() {
        LinearLayout page = menuPage("Nguồn ảnh điểm đến", "Ảnh từ Wikimedia Commons");
        for (TravelCatalog.Destination city : TravelCatalog.DESTINATIONS) {
            LinearLayout item = card(page, WHITE);
            line(item, city.name(), 16, NAVY, true);
            line(item, city.author() + " · " + city.license(), 13, MUTED, false);
            gap(item, 6);
            item.addView(action("Mở nguồn ảnh", TINT, BLUE,
                    () -> openLink("https://commons.wikimedia.org/wiki/File:" + Uri.encode(city.file()))));
        }
    }

    void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException error) {
            notifyUser("Thiết bị chưa có trình duyệt.");
        }
    }

    long positiveAmount(EditText input) {
        String value = input.getText().toString();
        if (value.matches("[0-9]{1,12}")) {
            long amount = Long.parseLong(value);
            if (amount > 0) return amount;
        }
        input.setError("Nhập số tiền lớn hơn 0 (tối đa 12 chữ số)");
        return 0;
    }

    String money(long value) {
        return numbers.format(value) + " ₫";
    }

    void heading(String label, String title) {
        line(content, label, 12, BLUE, true).setLetterSpacing(0.12f);
        gap(content, 4);
        line(content, title, 28, NAVY, true);
        gap(content, 17);
    }

    TextView line(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextColor(color);
        label.setTextSize(size);
        if (bold) label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(label, new LinearLayout.LayoutParams(-1, -2));
        return label;
    }

    TextView action(String value, int fill, int color, Runnable click) {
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

    EditText field(LinearLayout parent, String hint, int type, int limit) {
        TextView label = line(parent, hint, 14, NAVY, true);
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        input.setHint(hint);
        input.setTextColor(NAVY);
        input.setHintTextColor(MUTED);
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

    LinearLayout card(LinearLayout parent, int color) {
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

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

}
