package vn.travelvn.app;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.net.Uri;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Five-step trip creation UI. MainActivity remains the navigation/data host. */
final class TripWizardSection {
    private final MainActivity host;

    TripWizardSection(MainActivity host) { this.host = host; }

    void showWizard() {
        host.root.removeAllViews();
        LinearLayout header = host.row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = host.action("‹", MainActivity.PAGE, MainActivity.NAVY, host::onBackPressed);
        back.setTextSize(24);
        back.setMinHeight(host.dp(40));
        back.setContentDescription("Quay lại");
        header.addView(back, new LinearLayout.LayoutParams(host.dp(42), host.dp(40)));
        for (int i = 0; i < TripWizardController.stepCount(); i++) {
            View bar = new View(host);
            bar.setBackground(host.rounded(i <= host.wizard.step ? MainActivity.BLUE : MainActivity.BORDER, 4));
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0, host.dp(3), 1);
            place.setMargins(host.dp(3), 0, host.dp(3), 0);
            header.addView(bar, place);
        }
        header.setPadding(host.dp(4), host.dp(2), host.dp(14), host.dp(2));
        host.root.addView(header);
        ScrollView scroll = new ScrollView(host);
        scroll.setScrollbarFadingEnabled(false);
        host.content = host.column();
        host.content.setPadding(host.dp(16), host.dp(6), host.dp(16), host.dp(18));
        scroll.addView(host.content);
        host.root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        View footerDivider = new View(host);
        footerDivider.setBackgroundColor(MainActivity.BORDER);
        host.root.addView(footerDivider, new LinearLayout.LayoutParams(-1, host.dp(1)));
        LinearLayout footer = host.column();
        footer.setBackgroundColor(MainActivity.WHITE);
        footer.setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(10));
        host.root.addView(footer);
        switch (host.wizard.step) {
            case 0 -> chooseDestination(footer);
            case 1 -> chooseDates(footer);
            case 2 -> chooseBudget(footer);
            case 3 -> chooseStops(footer);
            case 4 -> chooseFoodAndStay(footer);
        }
    }

    private void wizardTitle(String title, String detail) {
        host.line(host.content, title, 26, MainActivity.NAVY, true);
        host.line(host.content, detail, 14, MainActivity.MUTED, false);
        host.gap(host.content, 14);
    }

    private void chooseDestination(LinearLayout footer) {
        wizardTitle("Bạn muốn đi đâu?", "Chọn từ 63 tỉnh/thành hoặc nhập nơi bạn muốn khám phá.");
        EditText location = host.field(host.content, "Tìm tỉnh, thành phố hoặc điểm đến", InputType.TYPE_CLASS_TEXT, 60);
        location.setText(host.wizard.destination);
        LinearLayout listBox = host.column();
        host.content.addView(listBox);

        List<String> allAreas = new ArrayList<>();
        LinkedHashSet<String> seenAreaKeys = new LinkedHashSet<>();
        for (String d : MainActivity.DESTINATIONS) {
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
                for (int i = 0; i < MainActivity.DESTINATIONS.length; i += 2) {
                    LinearLayout gridRow = host.row();
                    listBox.addView(gridRow);
                    for (int j = i; j < Math.min(MainActivity.DESTINATIONS.length, i + 2); j++) {
                        String option = MainActivity.DESTINATIONS[j];
                        LinearLayout tile = host.column();
                        tile.setBackground(host.rounded(MainActivity.WHITE, 15));
                        tile.setClipToOutline(true);
                        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
                        size.setMargins(host.dp(3), 0, host.dp(3), host.dp(7));
                        gridRow.addView(tile, size);
                        host.addCoverPhoto(tile, host.destinationPhoto(option), option, 82);
                        tile.addView(host.action(option, MainActivity.TINT, MainActivity.NAVY, () -> {
                            location.setText(option);
                            location.setSelection(option.length());
                        }));
                    }
                }
                host.gap(listBox, 6);
                listBox.addView(host.action("Xem tất cả 63 tỉnh/thành", MainActivity.PAGE, MainActivity.BLUE, () -> {
                    showAllProvinces[0] = true;
                    renderAreas[0].run();
                }));
                return;
            }
            int shown = 0;
            for (String area : allAreas) {
                if (!q.isEmpty() && !TravelCatalog.fold(area).contains(q)) continue;
                shown++;
                TextView btn = host.action(area + "  ›", MainActivity.WHITE, MainActivity.NAVY, () -> {
                    location.setText(area);
                    location.setSelection(area.length());
                });
                btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                btn.setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(8));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.bottomMargin = host.dp(6);
                listBox.addView(btn, params);
            }
            if (shown == 0) {
                host.line(listBox, "Bạn vẫn có thể bấm Tiếp tục với \"" + location.getText().toString().trim() + "\".", 13, MainActivity.MUTED, false);
            }
        };
        renderAreas[0].run();
        location.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderAreas[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        footer.addView(host.action("Tiếp tục", MainActivity.NAVY, MainActivity.WHITE, () -> {
            String selected = location.getText().toString().trim();
            if (selected.isEmpty()) { location.setError("Chọn hoặc nhập điểm đến"); return; }
            if (!selected.equals(host.wizard.destination)) host.wizard.stops.clear();
            host.wizard.destination = selected;
            ((android.view.inputmethod.InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(location.getWindowToken(), 0);
            host.nextStep();
        }));
    }

    private void chooseDates(LinearLayout footer) {
        wizardTitle("Bạn đi khi nào?", "Chọn ngày bắt đầu và ngày kết thúc chuyến đi.");
        host.line(host.content, "CHỌN NGÀY ĐI VÀ NGÀY VỀ", 11, MainActivity.MUTED, true);
        host.gap(host.content, 6);
        host.content.addView(host.action(host.wizard.startAt == 0 ? "Chọn ngày bắt đầu" : "Ngày đi · " + host.dateText(host.wizard.startAt, "dd/MM/yyyy"),
                MainActivity.TINT, MainActivity.NAVY, () -> pickDate(true)));
        host.gap(host.content, 8);
        host.content.addView(host.action(host.wizard.endAt == 0 ? "Chọn ngày kết thúc" : "Ngày về · " + host.dateText(host.wizard.endAt, "dd/MM/yyyy"),
                MainActivity.TINT, MainActivity.NAVY, () -> pickDate(false)));
        if (host.wizard.startAt > 0 && host.wizard.endAt > 0) host.line(host.content, "Chuyến đi " + host.wizard.dayCount() + " ngày", 14, MainActivity.BLUE, true);
        footer.addView(host.action("Tiếp tục", MainActivity.NAVY, MainActivity.WHITE, () -> {
            if (host.wizard.startAt == 0 || host.wizard.endAt == 0) { host.notifyUser("Chọn đủ ngày đi và ngày về."); return; }
            if (host.wizard.dayCount() > 14) { host.notifyUser("Chọn chuyến đi tối đa 14 ngày."); return; }
            host.nextStep();
        }));
    }

    private void pickDate(boolean first) {
        Calendar initial = Calendar.getInstance();
        long existing = first ? host.wizard.startAt : host.wizard.endAt == 0 ? host.wizard.startAt : host.wizard.endAt;
        if (existing > 0) initial.setTimeInMillis(existing);
        DatePickerDialog picker = new DatePickerDialog(host, (view, year, month, dayOfMonth) -> {
            Calendar date = Calendar.getInstance();
            date.clear();
            date.set(year, month, dayOfMonth, 12, 0);
            if (first) {
                host.wizard.startAt = date.getTimeInMillis();
                if (host.wizard.endAt < host.wizard.startAt) host.wizard.endAt = 0;
            } else host.wizard.endAt = date.getTimeInMillis();
            showWizard();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
        if (!first && host.wizard.startAt > 0) {
            picker.getDatePicker().setMinDate(host.wizard.startAt);
            picker.getDatePicker().setMaxDate(host.addDays(host.wizard.startAt, 13));
        }
        picker.show();
    }

    private void chooseBudget(LinearLayout footer) {
        wizardTitle("Ngân sách & số người", "Lên kế hoạch vừa túi tiền cho cả nhóm.");
        EditText budget = host.field(host.content, "Tổng ngân sách (₫)", InputType.TYPE_CLASS_NUMBER, 12);
        budget.setText(host.wizard.budget == 0 ? "" : Long.toString(host.wizard.budget));
        host.chipRow(new String[]{"3 triệu", "5 triệu", "10 triệu"}, -1,
                index -> budget.setText(new String[]{"3000000", "5000000", "10000000"}[index]), false);
        host.gap(host.content, 12);

        // Live automatic cost estimator card for destination × days × travelers
        LinearLayout estCard = host.column();
        estCard.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
        GradientDrawable estBg = host.rounded(0xFFF3F8FF, 16);
        estBg.setStroke(host.dp(1), MainActivity.BORDER);
        estCard.setBackground(estBg);
        host.content.addView(estCard, new LinearLayout.LayoutParams(-1, -2));

        host.gap(host.content, 14);
        host.line(host.content, "Số người đi", 15, MainActivity.NAVY, true);
        NumberPicker people = new NumberPicker(host);
        people.setMinValue(1);
        people.setMaxValue(20);
        people.setValue(host.wizard.travelers);
        people.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        people.setContentDescription("Số người đi");
        host.content.addView(people);

        int estDays = (host.wizard.startAt > 0 && host.wizard.endAt >= host.wizard.startAt) ? host.wizard.dayCount() : 3;
        Runnable renderEstimate = () -> {
            estCard.removeAllViews();
            int pCount = people.getValue();
            RegionalGuide.TripCostEstimate est = RegionalGuide.estimateTripCost(host.wizard.destination, estDays, pCount);
            host.line(estCard, "💡 Dự toán tham khảo tại " + (host.wizard.destination.isEmpty() ? "điểm đến" : host.wizard.destination)
                    + " (" + estDays + " ngày · " + pCount + " người)", 13, MainActivity.BLUE, true);
            host.gap(estCard, 4);
            host.line(estCard, "Tổng dự kiến: " + host.money(est.total()) + "  (~" + host.money(est.perPerson()) + "/người)", 15, MainActivity.NAVY, true);
            String breakdown = (est.nights() > 0 ? "🏨 Phòng (" + est.nights() + " đêm × " + est.rooms() + " phòng): " + host.money(est.lodging()) + "\n" : "")
                    + "🍜 Ăn uống: " + host.money(est.food()) + "  ·  🎟️ Vé & đi lại: " + host.money(est.activities());
            host.line(estCard, breakdown, 12, MainActivity.MUTED, false);
            host.gap(estCard, 6);
            TextView applyEst = host.action("Áp dụng ngân sách " + host.money(est.total()), MainActivity.WHITE, MainActivity.BLUE,
                    () -> budget.setText(Long.toString(est.total())));
            applyEst.setMinHeight(host.dp(36));
            applyEst.setTextSize(12);
            estCard.addView(applyEst);
        };
        renderEstimate.run();
        people.setOnValueChangedListener((picker, oldVal, newVal) -> renderEstimate.run());

        footer.addView(host.action("Tiếp tục", MainActivity.NAVY, MainActivity.WHITE, () -> {
            String amount = budget.getText().toString().trim();
            if (!amount.isEmpty() && !amount.matches("[0-9]{1,12}")) {
                budget.setError("Nhập tổng ngân sách bằng số");
                return;
            }
            host.wizard.budget = amount.isEmpty() ? 0 : Long.parseLong(amount);
            host.wizard.travelers = people.getValue();
            ((android.view.inputmethod.InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(budget.getWindowToken(), 0);
            host.nextStep();
        }));
    }

    private void chooseStops(LinearLayout footer) {
        LinearLayout titleRow = host.row();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView headingView = host.line(titleRow, "Chọn điểm ở " + host.wizard.destination, 22, MainActivity.NAVY, true);
        headingView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView selectedCounter = new TextView(host);
        selectedCounter.setText("Đã chọn " + host.wizard.stops.size());
        selectedCounter.setTextSize(12);
        selectedCounter.setTextColor(MainActivity.BLUE);
        selectedCounter.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        selectedCounter.setBackground(host.rounded(MainActivity.TINT, 14));
        selectedCounter.setPadding(host.dp(10), host.dp(5), host.dp(10), host.dp(5));
        titleRow.addView(selectedCounter);
        host.content.addView(titleRow);
        host.gap(host.content, 8);

        ExplorePhoto cover = host.destinationPhoto(host.wizard.destination);
        if (cover != null) {
            FrameLayout banner = new FrameLayout(host);
            banner.setBackground(host.rounded(MainActivity.TINT, 16));
            banner.setClipToOutline(true);
            ImageView img = new ImageView(host);
            ExplorePhoto.bind(img, cover.image());
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            banner.addView(img, new FrameLayout.LayoutParams(-1, -1));
            host.content.addView(banner, new LinearLayout.LayoutParams(-1, host.dp(72)));
            host.gap(host.content, 8);
        }

        EditText searchInput = new EditText(host);
        searchInput.setHint("🔍 Tìm địa điểm tại " + host.wizard.destination + "…");
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setSingleLine();
        searchInput.setTextSize(14);
        GradientDrawable searchBg = host.rounded(MainActivity.WHITE, 16);
        searchBg.setStroke(host.dp(1), MainActivity.BORDER);
        searchInput.setBackground(searchBg);
        searchInput.setMinHeight(host.dp(42));
        searchInput.setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(6));
        searchInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        host.content.addView(searchInput, new LinearLayout.LayoutParams(-1, -2));
        host.gap(host.content, 8);

        String[] stopCats = {"Tất cả", "Tham quan", "Ăn uống", "Cà phê", "Thiên nhiên", "Biển", "Lịch sử", "Chỗ ở", "Mua sắm"};
        final String[] activeCat = {stopCats[0]};
        final int[] pageLimit = {20};
        HorizontalScrollView catStrip = new HorizontalScrollView(host);
        catStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout catChips = host.row();
        catStrip.addView(catChips);
        host.content.addView(catStrip);
        host.gap(host.content, 8);

        LinearLayout listPanel = host.column();
        host.content.addView(listPanel);

        record StopCandidate(String name, String category, String area, String description,
                             double lat, double lon, boolean hasLocation) {}

        final List<PlaceIndex.Entry> allAreaEntries = new ArrayList<>();
        final PlaceIndex.Coords[] areaCenter = {null};
        final RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(host.wizard.destination);
        final Locale vi = Locale.forLanguageTag("vi-VN");
        final Runnable[] renderList = new Runnable[1];
        renderList[0] = () -> {
            listPanel.removeAllViews();
            String q = TravelCatalog.fold(searchInput.getText().toString().trim());
            LinkedHashSet<String> shownNames = new LinkedHashSet<>();
            List<StopCandidate> rows = new ArrayList<>();

            // Inline local specialty & price card when viewing Ăn uống
            if ("Ăn uống".equals(activeCat[0]) && q.isEmpty()) {
                LinearLayout specCard = host.column();
                specCard.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
                GradientDrawable sbg = host.rounded(0xFFFFF8EE, 16);
                sbg.setStroke(host.dp(1), 0xFFF3DEC0);
                specCard.setBackground(sbg);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
                slp.bottomMargin = host.dp(10);
                listPanel.addView(specCard, slp);
                host.line(specCard, "🍜 Đặc sản " + host.wizard.destination + " & giá tham khảo", 14, MainActivity.NAVY, true);
                host.line(specCard, "Đánh dấu món muốn thử để đưa vào lịch trình", 12, MainActivity.MUTED, false);
                host.gap(specCard, 6);
                for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
                    String stopLabel = "Thử " + spec.name();
                    LinearLayout spRow = host.row();
                    spRow.setGravity(Gravity.CENTER_VERTICAL);
                    CheckBox spCheck = new CheckBox(host);
                    spCheck.setText(spec.name());
                    spCheck.setTextColor(MainActivity.NAVY);
                    spCheck.setTextSize(14);
                    spCheck.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    spCheck.setMinHeight(host.dp(34));
                    spCheck.setChecked(host.wizard.stops.contains(stopLabel));
                    spCheck.setOnCheckedChangeListener((v, checked) -> {
                        if (checked) host.wizard.stops.add(stopLabel);
                        else host.wizard.stops.remove(stopLabel);
                        selectedCounter.setText("Đã chọn " + host.wizard.stops.size());
                    });
                    spRow.addView(spCheck, new LinearLayout.LayoutParams(0, -2, 1));
                    TextView spPrice = new TextView(host);
                    spPrice.setText(RegionalGuide.compactPrice(spec.price()));
                    spPrice.setTextSize(11);
                    spPrice.setTextColor(MainActivity.GREEN);
                    spPrice.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    spPrice.setBackground(host.rounded(0xFFE7F6EC, 10));
                    spPrice.setPadding(host.dp(7), host.dp(3), host.dp(7), host.dp(3));
                    spRow.addView(spPrice);
                    specCard.addView(spRow);
                    TextView spNote = host.line(specCard, spec.note(), 12, MainActivity.MUTED, false);
                    spNote.setPadding(host.dp(32), 0, 0, host.dp(4));
                }
            } else if ("Chỗ ở".equals(activeCat[0]) && q.isEmpty()) {
                LinearLayout stayCard = host.column();
                stayCard.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
                GradientDrawable sbg = host.rounded(0xFFFFF4EC, 16);
                sbg.setStroke(host.dp(1), 0xFFF3D5C0);
                stayCard.setBackground(sbg);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
                slp.bottomMargin = host.dp(10);
                listPanel.addView(stayCard, slp);
                host.line(stayCard, "🏨 Giá chỗ ở tham khảo tại " + host.wizard.destination, 14, MainActivity.NAVY, true);
                host.gap(stayCard, 4);
                host.line(stayCard, "Nhà nghỉ / Homestay: " + areaGuide.stay().budgetRange(), 13, MainActivity.NAVY, true);
                host.line(stayCard, "Khách sạn 3–4★: " + areaGuide.stay().hotelRange(), 13, MainActivity.NAVY, true);
                host.line(stayCard, areaGuide.stay().areaTip(), 12, MainActivity.MUTED, false);
                host.gap(stayCard, 6);
                TextView hotelLink = host.action("Tra giá phòng theo ngày trên Google Hotels ↗", MainActivity.WHITE, MainActivity.BLUE,
                        () -> host.openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + host.wizard.destination + ", Việt Nam")));
                hotelLink.setMinHeight(host.dp(36));
                hotelLink.setTextSize(12);
                stayCard.addView(hotelLink);
            }

            // Always show already-chosen stops at top when filter is default & search empty
            if ("Tất cả".equals(activeCat[0]) && q.isEmpty()) {
                for (String picked : host.wizard.stops) {
                    if (shownNames.add(TravelCatalog.fold(picked))) {
                        rows.add(new StopCandidate(picked, "Đã chọn", host.wizard.destination, "", 0, 0, false));
                    }
                }
            }
            for (TravelCatalog.Place spot : TravelCatalog.PLACES) {
                if (!PlaceFeed.areaKey(spot.city()).equals(PlaceFeed.areaKey(host.wizard.destination))) continue;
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
                host.line(host.card(listPanel, MainActivity.WHITE), "Chưa tìm thấy địa điểm phù hợp tại " + host.wizard.destination + ". Bạn có thể tự thêm sau hoặc hỏi trợ lý AI.", 14, MainActivity.MUTED, false);
                return;
            }
            host.line(listPanel, "Có " + rows.size() + " địa điểm gợi ý · Cuộn xuống để xem thêm ↓", 12, MainActivity.MUTED, false);
            host.gap(listPanel, 6);
            int limit = Math.min(pageLimit[0], rows.size());
            float[] distBuf = new float[1];
            for (int i = 0; i < limit; i++) {
                StopCandidate c = rows.get(i);
                String stopName = c.name();
                String stopArea = c.area().isEmpty() ? host.wizard.destination : c.area();
                RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(stopName, c.category(), stopArea);

                LinearLayout entryCard = host.column();
                entryCard.setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(10));
                GradientDrawable bg = host.rounded(MainActivity.WHITE, 16);
                bg.setStroke(host.dp(1), MainActivity.BORDER);
                entryCard.setBackground(bg);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
                cardLp.bottomMargin = host.dp(8);
                listPanel.addView(entryCard, cardLp);

                LinearLayout topRow = host.row();
                topRow.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox item = new CheckBox(host);
                item.setText(stopName);
                item.setTextColor(MainActivity.NAVY);
                item.setTextSize(15);
                item.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                item.setMinHeight(host.dp(36));
                item.setChecked(host.wizard.stops.contains(stopName));
                item.setOnCheckedChangeListener((view, checked) -> {
                    if (checked) host.wizard.stops.add(stopName);
                    else host.wizard.stops.remove(stopName);
                    selectedCounter.setText("Đã chọn " + host.wizard.stops.size());
                });
                topRow.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
                entryCard.addView(topRow);

                String distText = "";
                if (c.hasLocation() && areaCenter[0] != null) {
                    Location.distanceBetween(areaCenter[0].lat(), areaCenter[0].lon(), c.lat(), c.lon(), distBuf);
                    double km = distBuf[0] / 1000.0;
                    if (km < 80) distText = String.format(vi, "Cách trung tâm %.1f km", km);
                }

                LinearLayout subRow = host.row();
                subRow.setGravity(Gravity.CENTER_VERTICAL);
                subRow.setPadding(host.dp(32), host.dp(1), 0, 0);
                String metaText = hint.subtitle() + (distText.isEmpty() ? "" : " · " + distText);
                TextView catLabel = host.line(subRow, metaText, 12, MainActivity.BLUE, false);
                catLabel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                if (!hint.priceRange().isEmpty()) {
                    TextView pricePill = new TextView(host);
                    pricePill.setText(hint.priceRange());
                    pricePill.setTextSize(11);
                    pricePill.setTextColor(MainActivity.GREEN);
                    pricePill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    pricePill.setBackground(host.rounded(0xFFE7F6EC, 10));
                    pricePill.setPadding(host.dp(7), host.dp(2), host.dp(7), host.dp(2));
                    subRow.addView(pricePill);
                }
                entryCard.addView(subRow);

                attachExpandablePlaceDetails(entryCard, topRow, stopName, c.category(), stopArea, c.description(), distText);
            }
            if (limit < rows.size()) {
                listPanel.addView(host.action("Xem thêm địa điểm (" + (rows.size() - limit) + " còn lại)", MainActivity.TINT, MainActivity.BLUE, () -> {
                    pageLimit[0] += 25;
                    renderList[0].run();
                }));
            }
        };

        for (int i = 0; i < stopCats.length; i++) {
            String cat = stopCats[i];
            boolean isFirst = i == 0;
            TextView chip = host.action(cat, isFirst ? MainActivity.NAVY : MainActivity.WHITE, isFirst ? MainActivity.WHITE : MainActivity.NAVY, () -> {
                activeCat[0] = cat;
                pageLimit[0] = 20;
                for (int c = 0; c < catChips.getChildCount(); c++) {
                    TextView b = (TextView) catChips.getChildAt(c);
                    boolean sel = b.getText().toString().equals(cat);
                    GradientDrawable bg = host.rounded(sel ? MainActivity.NAVY : MainActivity.WHITE, 18);
                    if (!sel) bg.setStroke(host.dp(1), MainActivity.BORDER);
                    b.setBackground(bg);
                    b.setTextColor(sel ? MainActivity.WHITE : MainActivity.NAVY);
                }
                renderList[0].run();
            });
            GradientDrawable initBg = host.rounded(isFirst ? MainActivity.NAVY : MainActivity.WHITE, 18);
            if (!isFirst) initBg.setStroke(host.dp(1), MainActivity.BORDER);
            chip.setBackground(initBg);
            chip.setTextSize(12);
            chip.setMinHeight(host.dp(34));
            chip.setPadding(host.dp(11), host.dp(4), host.dp(11), host.dp(4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginEnd(host.dp(6));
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

        host.line(listPanel, "Đang tải địa điểm tại " + host.wizard.destination + "…", 14, MainActivity.MUTED, false);
        String targetDest = host.wizard.destination;
        new Thread(() -> {
            List<PlaceIndex.Entry> loaded = new ArrayList<>();
            PlaceIndex.Coords center = null;
            try {
                loaded.addAll(PlaceIndex.search(host.getApplicationContext(), targetDest, "Tất cả", ""));
                center = PlaceIndex.areaCenter(host.getApplicationContext(), targetDest);
            } catch (Exception ignored) {
                // Fall back to curated catalog if index unavailable.
            }
            PlaceIndex.Coords finalCenter = center;
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || host.wizard.step != 3) return;
                allAreaEntries.clear();
                allAreaEntries.addAll(loaded);
                areaCenter[0] = finalCenter;
                renderList[0].run();
            });
        }, "travel-wizard-stops").start();

        LinearLayout footerRow = host.row();
        footerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView skipBtn = host.action("Bỏ qua", MainActivity.TINT, MainActivity.NAVY, () -> host.finishWizard(false, false));
        skipBtn.setMinHeight(host.dp(44));
        skipBtn.setPadding(host.dp(16), host.dp(6), host.dp(16), host.dp(6));
        footerRow.addView(skipBtn, new LinearLayout.LayoutParams(-2, -2));
        TextView nextBtn = host.action("Gợi ý ăn uống & chỗ ở  →", MainActivity.NAVY, MainActivity.WHITE, host::nextStep);
        nextBtn.setMinHeight(host.dp(44));
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, -2, 1);
        nextLp.setMarginStart(host.dp(8));
        footerRow.addView(nextBtn, nextLp);
        footer.addView(footerRow);
    }

    private void chooseFoodAndStay(LinearLayout footer) {
        wizardTitle("Ăn gì & ở đâu?", host.wizard.stops.isEmpty()
                ? "Đặc sản, giá tham khảo, quán ăn và chỗ ở gợi ý tại " + host.wizard.destination + "."
                : "Gợi ý đặc sản, quán ăn & khách sạn gần " + host.wizard.stops.size() + " điểm bạn đã chọn.");

        RegionalGuide.AreaGuide areaGuide = RegionalGuide.forArea(host.wizard.destination);
        Locale vi = Locale.forLanguageTag("vi-VN");

        // 1. Local specialties & price ranges
        host.line(host.content, "🍜 Đặc sản " + host.wizard.destination + " & giá tham khảo", 18, MainActivity.NAVY, true);
        host.line(host.content, "Đánh dấu món muốn thử để thêm vào lịch trình", 13, MainActivity.MUTED, false);
        host.gap(host.content, 8);
        for (RegionalGuide.Specialty spec : areaGuide.specialties()) {
            String stopLabel = "Thử " + spec.name();
            LinearLayout cardView = host.card(host.content, MainActivity.WHITE);
            LinearLayout top = host.row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox check = new CheckBox(host);
            check.setText(spec.name());
            check.setTextColor(MainActivity.NAVY);
            check.setTextSize(15);
            check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            check.setChecked(host.wizard.stops.contains(stopLabel));
            check.setOnCheckedChangeListener((v, checked) -> {
                if (checked) host.wizard.stops.add(stopLabel);
                else host.wizard.stops.remove(stopLabel);
            });
            top.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
            TextView priceBadge = new TextView(host);
            priceBadge.setText(spec.price());
            priceBadge.setTextSize(11);
            priceBadge.setTextColor(MainActivity.GREEN);
            priceBadge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            priceBadge.setBackground(host.rounded(0xFFE7F6EC, 12));
            priceBadge.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
            top.addView(priceBadge);
            cardView.addView(top);
            TextView noteView = host.line(cardView, spec.note(), 13, MainActivity.MUTED, false);
            noteView.setPadding(host.dp(32), host.dp(2), 0, 0);
        }

        // 2. Stay price estimate overview
        host.gap(host.content, 8);
        host.line(host.content, "🏨 Giá chỗ ở tham khảo", 18, MainActivity.NAVY, true);
        host.gap(host.content, 8);
        LinearLayout staySummary = host.card(host.content, 0xFFFFF0E4);
        host.line(staySummary, "Nhà nghỉ / Homestay:  " + areaGuide.stay().budgetRange(), 14, MainActivity.NAVY, true);
        host.line(staySummary, "Khách sạn 3–4★:  " + areaGuide.stay().hotelRange(), 14, MainActivity.NAVY, true);
        host.gap(staySummary, 4);
        host.line(staySummary, areaGuide.stay().areaTip(), 13, MainActivity.MUTED, false);
        host.gap(staySummary, 6);
        staySummary.addView(host.action("Tra giá phòng theo ngày trên Google Hotels", MainActivity.WHITE, MainActivity.BLUE,
                () -> host.openLink("https://www.google.com/travel/hotels?q=" + Uri.encode("khách sạn homestay " + host.wizard.destination + ", Việt Nam"))));

        // 3. Nearby restaurants/cafes & nearby hotels/homestays based on chosen stops
        LinearLayout nearbyBox = host.column();
        host.content.addView(nearbyBox);
        host.line(nearbyBox, "Đang tìm quán ăn & khách sạn gần điểm đã chọn…", 13, MainActivity.MUTED, false);

        String targetArea = host.wizard.destination;
        List<String> selectedSnapshot = new ArrayList<>(host.wizard.stops);
        new Thread(() -> {
            PlaceIndex.Coords center = PlaceIndex.centroid(host.getApplicationContext(), targetArea, selectedSnapshot);
            java.util.Set<String> exclude = new java.util.HashSet<>();
            for (String s : selectedSnapshot) exclude.add(TravelCatalog.fold(s));
            List<PlaceIndex.NearbyPlace> nearFood = new ArrayList<>();
            List<PlaceIndex.NearbyPlace> nearStays = new ArrayList<>();
            if (center != null) {
                nearFood.addAll(PlaceIndex.nearest(host.getApplicationContext(), targetArea, "Ăn uống",
                        center.lat(), center.lon(), 10_000, 5, exclude));
                List<PlaceIndex.NearbyPlace> nearCafe = PlaceIndex.nearest(host.getApplicationContext(), targetArea, "Cà phê",
                        center.lat(), center.lon(), 10_000, 3, exclude);
                for (PlaceIndex.NearbyPlace c : nearCafe) {
                    boolean dup = nearFood.stream().anyMatch(f -> f.entry().foldedTitle().equals(c.entry().foldedTitle()));
                    if (!dup) nearFood.add(c);
                }
                nearFood.sort(java.util.Comparator.comparingDouble(PlaceIndex.NearbyPlace::distanceMeters));
                nearStays.addAll(PlaceIndex.nearest(host.getApplicationContext(), targetArea, "Chỗ ở",
                        center.lat(), center.lon(), 12_000, 6, exclude));
            }
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || host.wizard.step != 4 || !nearbyBox.isAttachedToWindow()) return;
                nearbyBox.removeAllViews();

                if (!nearFood.isEmpty()) {
                    host.gap(nearbyBox, 10);
                    host.line(nearbyBox, "🍽️ Quán ăn & cà phê gần điểm đã chọn", 18, MainActivity.NAVY, true);
                    host.gap(nearbyBox, 8);
                    for (PlaceIndex.NearbyPlace item : nearFood.subList(0, Math.min(6, nearFood.size()))) {
                        PlaceIndex.Entry entry = item.entry();
                        RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(entry.title(), entry.category(), entry.area());
                        String distText = String.format(vi, "Cách %.1f km", item.distanceMeters() / 1000.0);
                        LinearLayout c = host.card(nearbyBox, MainActivity.WHITE);
                        LinearLayout top = host.row();
                        top.setGravity(Gravity.CENTER_VERTICAL);
                        CheckBox check = new CheckBox(host);
                        check.setText(entry.title());
                        check.setTextColor(MainActivity.NAVY);
                        check.setTextSize(15);
                        check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                        check.setChecked(host.wizard.stops.contains(entry.title()));
                        check.setOnCheckedChangeListener((v, checked) -> {
                            if (checked) host.wizard.stops.add(entry.title());
                            else host.wizard.stops.remove(entry.title());
                        });
                        top.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
                        c.addView(top);
                        LinearLayout sub = host.row();
                        sub.setGravity(Gravity.CENTER_VERTICAL);
                        sub.setPadding(host.dp(32), host.dp(1), 0, 0);
                        TextView distView = host.line(sub, distText + " · " + hint.subtitle(), 12, MainActivity.BLUE, false);
                        distView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        if (!hint.priceRange().isEmpty()) {
                            TextView price = new TextView(host);
                            price.setText(hint.priceRange());
                            price.setTextSize(11);
                            price.setTextColor(MainActivity.GREEN);
                            price.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                            price.setBackground(host.rounded(0xFFE7F6EC, 10));
                            price.setPadding(host.dp(7), host.dp(2), host.dp(7), host.dp(2));
                            sub.addView(price);
                        }
                        c.addView(sub);
                        attachExpandablePlaceDetails(c, top, entry.title(), entry.category(), entry.area(), entry.description(), distText);
                    }
                }

                if (!nearStays.isEmpty()) {
                    host.gap(nearbyBox, 10);
                    host.line(nearbyBox, "🛏️ Khách sạn & nhà nghỉ gần điểm đã chọn", 18, MainActivity.NAVY, true);
                    host.line(nearbyBox, "Chạm \"Chọn làm chỗ ở\" để lưu sẵn cho các đêm nghỉ", 13, MainActivity.MUTED, false);
                    host.gap(nearbyBox, 8);
                    List<TextView> stayButtons = new ArrayList<>();
                    for (PlaceIndex.NearbyPlace item : nearStays) {
                        PlaceIndex.Entry entry = item.entry();
                        RegionalGuide.PlaceHint hint = RegionalGuide.describePlace(entry.title(), entry.category(), entry.area());
                        String distText = String.format(vi, "Cách %.1f km", item.distanceMeters() / 1000.0);
                        LinearLayout c = host.card(nearbyBox, MainActivity.WHITE);
                        LinearLayout top = host.row();
                        top.setGravity(Gravity.CENTER_VERTICAL);
                        TextView stayTitle = host.line(top, entry.title(), 15, MainActivity.NAVY, true);
                        stayTitle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        c.addView(top);
                        host.line(c, distText + " · " + hint.subtitle() + (hint.priceRange().isEmpty() ? "" : " · " + hint.priceRange()),
                                12, MainActivity.MUTED, false);
                        attachExpandablePlaceDetails(c, top, entry.title(), entry.category(), entry.area(), entry.description(), distText);
                        host.gap(c, 6);
                        LinearLayout btns = host.row();
                        TextView priceBtn = host.action("Tra giá", MainActivity.PAGE, MainActivity.BLUE,
                                () -> host.openLink("https://www.google.com/travel/hotels?q=" + Uri.encode(entry.title() + " " + entry.area() + ", Việt Nam")));
                        btns.addView(priceBtn, new LinearLayout.LayoutParams(0, -2, 1));
                        boolean isChosen = entry.title().equals(host.wizard.lodging);
                        TextView pickBtn = host.action(isChosen ? "✓ Đã chọn chỗ ở" : "Chọn làm chỗ ở",
                                isChosen ? MainActivity.GREEN : MainActivity.TINT, isChosen ? MainActivity.WHITE : MainActivity.NAVY, () -> {});
                        pickBtn.setOnClickListener(v -> {
                            host.wizard.lodging = entry.title().equals(host.wizard.lodging) ? "" : entry.title();
                            for (int idx = 0; idx < stayButtons.size(); idx++) {
                                String titleName = nearStays.get(idx).entry().title();
                                boolean active = titleName.equals(host.wizard.lodging);
                                TextView b = stayButtons.get(idx);
                                b.setText(active ? "✓ Đã chọn chỗ ở" : "Chọn làm chỗ ở");
                                b.setBackground(host.rounded(active ? MainActivity.GREEN : MainActivity.TINT, 22));
                                b.setTextColor(active ? MainActivity.WHITE : MainActivity.NAVY);
                            }
                        });
                        stayButtons.add(pickBtn);
                        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(0, -2, 1);
                        pickLp.setMarginStart(host.dp(8));
                        btns.addView(pickBtn, pickLp);
                        c.addView(btns);
                    }
                }
            });
        }, "travel-wizard-food-stay").start();

        LinearLayout footerRow = host.row();
        footerRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView aiBtn = host.action("Hỏi AI", MainActivity.TINT, MainActivity.NAVY, () -> host.finishWizard(false, true));
        aiBtn.setMinHeight(host.dp(44));
        aiBtn.setPadding(host.dp(16), host.dp(6), host.dp(16), host.dp(6));
        footerRow.addView(aiBtn, new LinearLayout.LayoutParams(-2, -2));
        TextView doneBtn = host.action("Hoàn tất & tạo lịch", MainActivity.NAVY, MainActivity.WHITE, () -> host.finishWizard(false, false));
        doneBtn.setMinHeight(host.dp(44));
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(0, -2, 1);
        doneLp.setMarginStart(host.dp(8));
        footerRow.addView(doneBtn, doneLp);
        footer.addView(footerRow);
    }

    void attachExpandablePlaceDetails(LinearLayout card, LinearLayout headerRow,
                                              String title, String category, String area,
                                              String description, String distanceText) {
        TextView toggleBtn = new TextView(host);
        toggleBtn.setText("Chi tiết ▾");
        toggleBtn.setTextSize(11);
        toggleBtn.setTextColor(MainActivity.BLUE);
        toggleBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toggleBtn.setGravity(Gravity.CENTER);
        toggleBtn.setBackground(host.rounded(MainActivity.TINT, 14));
        toggleBtn.setMinHeight(host.dp(30));
        toggleBtn.setPadding(host.dp(10), host.dp(4), host.dp(10), host.dp(4));
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(-2, -2);
        toggleLp.setMarginStart(host.dp(6));
        headerRow.addView(toggleBtn, toggleLp);

        LinearLayout detailsBox = host.column();
        detailsBox.setVisibility(View.GONE);
        detailsBox.setPadding(host.dp(11), host.dp(10), host.dp(11), host.dp(10));
        GradientDrawable detailBg = host.rounded(0xFFF7FAFD, 12);
        detailBg.setStroke(host.dp(1), MainActivity.BORDER);
        detailsBox.setBackground(detailBg);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-1, -2);
        detailLp.topMargin = host.dp(8);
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
                host.line(detailsBox, "ℹ️ Thông tin", 12, MainActivity.NAVY, true);
                host.gap(detailsBox, 3);
                host.line(detailsBox, info.summary(), 13, MainActivity.NAVY, false);
                String metaInfo = "🕐 " + info.hoursHint() + (distanceText.isEmpty() ? "" : "  ·  📍 " + distanceText);
                TextView hoursView = host.line(detailsBox, metaInfo, 12, MainActivity.MUTED, false);
                hoursView.setPadding(0, host.dp(3), 0, 0);

                TextView liveAddressView = host.line(detailsBox, "", 12, MainActivity.MUTED, false);
                liveAddressView.setVisibility(View.GONE);

                // 2. Signature dishes / room types & reference prices
                if (!info.items().isEmpty()) {
                    View div1 = new View(host);
                    div1.setBackgroundColor(MainActivity.BORDER);
                    LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(-1, host.dp(1));
                    divLp.topMargin = host.dp(8);
                    divLp.bottomMargin = host.dp(8);
                    detailsBox.addView(div1, divLp);

                    String menuIcon = category != null && category.contains("Chỗ ở") ? "🛏️ " : "🍽️ ";
                    host.line(detailsBox, menuIcon + info.menuHeading(), 12, MainActivity.NAVY, true);
                    host.gap(detailsBox, 4);
                    for (int m = 0; m < info.items().size(); m++) {
                        RegionalGuide.MenuItem mi = info.items().get(m);
                        LinearLayout mRow = host.row();
                        mRow.setGravity(Gravity.CENTER_VERTICAL);
                        mRow.setPadding(0, host.dp(3), 0, host.dp(3));
                        TextView dishName = host.line(mRow, "• " + mi.name(), 13, MainActivity.NAVY, false);
                        dishName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                        TextView dishPrice = host.line(mRow, mi.price(), 12, MainActivity.GREEN, true);
                        dishPrice.setPadding(host.dp(8), 0, 0, 0);
                        detailsBox.addView(mRow);
                    }
                }

                // 3. Ratings & reviews (live Google rating when online + local in-app reviews)
                View div2 = new View(host);
                div2.setBackgroundColor(MainActivity.BORDER);
                LinearLayout.LayoutParams div2Lp = new LinearLayout.LayoutParams(-1, host.dp(1));
                div2Lp.topMargin = host.dp(8);
                div2Lp.bottomMargin = host.dp(8);
                detailsBox.addView(div2, div2Lp);

                host.line(detailsBox, "⭐ Đánh giá & lượt nhận xét", 12, MainActivity.NAVY, true);
                host.gap(detailsBox, 4);

                TextView liveRatingView = host.line(detailsBox, "", 13, 0xFFB26A00, true);
                liveRatingView.setVisibility(View.GONE);

                LinearLayout localReviewBox = host.column();
                detailsBox.addView(localReviewBox);
                updateLocalReviewsBox(localReviewBox, title, area);

                // 4. Quick actions inside expanded panel
                host.gap(detailsBox, 8);
                LinearLayout btnRow = host.row();
                TextView rateBtn = host.action("★ Viết đánh giá", MainActivity.TINT, MainActivity.BLUE, () ->
                        openQuickPlaceReviewDialog(title, area, () -> updateLocalReviewsBox(localReviewBox, title, area)));
                rateBtn.setMinHeight(host.dp(36));
                rateBtn.setTextSize(12);
                btnRow.addView(rateBtn, new LinearLayout.LayoutParams(0, -2, 1));

                boolean isStay = category != null && category.contains("Chỗ ở");
                TextView mapsBtn = host.action(isStay ? "Giá & đánh giá ↗" : "Đánh giá Maps ↗", MainActivity.WHITE, MainActivity.NAVY, () -> {
                    if (isStay) {
                        host.openLink("https://www.google.com/travel/hotels?q=" + Uri.encode(title + " " + area + ", Việt Nam"));
                    } else {
                        host.openMaps(title + " " + area);
                    }
                });
                GradientDrawable mapBg = host.rounded(MainActivity.WHITE, 18);
                mapBg.setStroke(host.dp(1), MainActivity.BORDER);
                mapsBtn.setBackground(mapBg);
                mapsBtn.setMinHeight(host.dp(36));
                mapsBtn.setTextSize(12);
                LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(0, -2, 1);
                mapLp.setMarginStart(host.dp(6));
                btnRow.addView(mapsBtn, mapLp);
                detailsBox.addView(btnRow);

                // Fetch live Google rating & review count if backend is configured
                if (!liveLoaded[0] && TravelCloud.available(host)) {
                    liveLoaded[0] = true;
                    liveRatingView.setText("Đang tải số sao & lượt đánh giá từ Google Maps…");
                    liveRatingView.setTextColor(MainActivity.MUTED);
                    liveRatingView.setVisibility(View.VISIBLE);
                    new Thread(() -> {
                        try {
                            JSONArray places = TravelCloud.backend(host, "/api/places", new JSONObject()
                                    .put("province", area)
                                    .put("category", category == null ? "Tất cả" : category.split("\\|", 2)[0])
                                    .put("query", title)).optJSONArray("places");
                            JSONObject best = (places != null && places.length() > 0) ? places.optJSONObject(0) : null;
                            host.runOnUiThread(() -> {
                                if (host.isFinishing() || host.isDestroyed() || !detailsBox.isAttachedToWindow()) return;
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
                                        liveAddressView.setPadding(0, host.dp(3), 0, 0);
                                        liveAddressView.setVisibility(View.VISIBLE);
                                    }
                                } else {
                                    liveRatingView.setVisibility(View.GONE);
                                }
                            });
                        } catch (Exception ignored) {
                            host.runOnUiThread(() -> {
                                if (!host.isFinishing() && !host.isDestroyed()) liveRatingView.setVisibility(View.GONE);
                            });
                        }
                    }, "travel-place-rating").start();
                }
            }
            detailsBox.setVisibility(opening ? View.VISIBLE : View.GONE);
            toggleBtn.setText(opening ? "Thu gọn ▴" : "Chi tiết ▾");
            toggleBtn.setBackground(host.rounded(opening ? MainActivity.NAVY : MainActivity.TINT, 14));
            toggleBtn.setTextColor(opening ? MainActivity.WHITE : MainActivity.BLUE);
        });
    }

    private String placeReviewKey(String title, String area) {
        return "place_reviews:" + PlaceFeed.areaKey(area == null ? "" : area) + ":" + TravelCatalog.fold(title == null ? "" : title);
    }

    private void updateLocalReviewsBox(LinearLayout box, String title, String area) {
        box.removeAllViews();
        JSONArray list = host.savedArray(placeReviewKey(title, area));
        if (list.length() == 0) {
            host.line(box, "Chưa có đánh giá trong app · Bấm \"Đánh giá Maps ↗\" để xem số sao, ảnh & nhận xét thực tế.", 12, MainActivity.MUTED, false);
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
        host.line(box, String.format(vi, "★ %.1f / 5  ·  %d lượt đánh giá trong app", avg, list.length()), 13, 0xFFB26A00, true);
        int shown = 0;
        for (int i = list.length() - 1; i >= 0 && shown < 2; i--) {
            JSONObject r = list.optJSONObject(i);
            if (r == null) continue;
            int s = Math.max(1, Math.min(5, r.optInt("stars", 5)));
            String note = r.optString("note", "").trim();
            StringBuilder starStr = new StringBuilder();
            for (int k = 0; k < s; k++) starStr.append("★");
            host.line(box, starStr + (note.isEmpty() ? "" : "  \"" + note + "\""), 12, MainActivity.MUTED, false);
            shown++;
        }
    }

    private void openQuickPlaceReviewDialog(String title, String area, Runnable onSaved) {
        LinearLayout form = host.column();
        form.setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(6));
        host.line(form, title + " · " + area, 14, MainActivity.NAVY, true);
        host.gap(form, 10);
        host.line(form, "Chọn số sao của bạn", 12, MainActivity.MUTED, false);
        host.gap(form, 6);

        final int[] chosenStars = {5};
        LinearLayout starRow = host.row();
        starRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView[] starButtons = new TextView[5];
        Runnable paintStars = () -> {
            for (int i = 0; i < 5; i++) {
                boolean active = i < chosenStars[0];
                starButtons[i].setText(active ? "★" : "☆");
                starButtons[i].setTextColor(active ? 0xFFE69500 : MainActivity.MUTED);
            }
        };
        for (int i = 0; i < 5; i++) {
            int val = i + 1;
            TextView star = new TextView(host);
            star.setTextSize(30);
            star.setGravity(Gravity.CENTER);
            star.setPadding(host.dp(6), host.dp(4), host.dp(6), host.dp(4));
            star.setOnClickListener(v -> {
                chosenStars[0] = val;
                paintStars.run();
            });
            starButtons[i] = star;
            starRow.addView(star, new LinearLayout.LayoutParams(0, -2, 1));
        }
        paintStars.run();
        form.addView(starRow);
        host.gap(form, 10);

        EditText noteInput = host.field(form, "Nhận xét về món ăn, giá cả, phục vụ…",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 300);
        noteInput.setSingleLine(false);
        noteInput.setMinLines(2);

        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle("Đánh giá địa điểm")
                .setView(form)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu đánh giá", null)
                .create();
        dialog.setOnShowListener(ev -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String note = noteInput.getText().toString().trim();
            try {
                String pKey = placeReviewKey(title, area);
                JSONArray arr = host.savedArray(pKey);
                arr.put(new JSONObject()
                        .put("stars", chosenStars[0])
                        .put("note", note)
                        .put("at", System.currentTimeMillis()));
                host.storage.edit().putString(pKey, arr.toString()).apply();

                String myKey = "reviews:" + TravelCloud.session(host).optString("uid");
                JSONArray mine = host.savedArray(myKey);
                mine.put(title + " · " + area + "\n★ " + chosenStars[0] + "/5" + (note.isEmpty() ? "" : " · " + note));
                host.storage.edit().putString(myKey, mine.toString()).apply();

                if (onSaved != null) onSaved.run();
                host.notifyUser("Đã lưu đánh giá " + chosenStars[0] + "★ cho " + title);
                dialog.dismiss();
            } catch (JSONException ignored) {
                host.notifyUser("Chưa lưu được đánh giá.");
            }
        }));
        dialog.show();
    }

}
