package vn.travelvn.app;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.app.TimePickerDialog;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Calendar, daily itinerary editing, weather and route preparation. */
final class ItinerarySection {
    private final MainActivity host;
    private boolean openingRoute;

    ItinerarySection(MainActivity host) { this.host = host; }

    void showItinerary() {
        MainActivity.Trip currentTrip = host.trip;
        int currentDay = host.day;
        host.line(host.content, "Lịch trình theo ngày", 20, MainActivity.NAVY, true);
        host.gap(host.content, 8);
        LinearLayout topActions = host.row();
        topActions.addView(host.action("⌖  Lộ trình", MainActivity.NAVY, MainActivity.WHITE, this::openRoute), new LinearLayout.LayoutParams(0, -2, 1));
        TextView autoBtn = host.action("⚡ Gợi ý ngày " + (currentDay + 1), MainActivity.TINT, MainActivity.BLUE, () -> autoFillDay(currentTrip, currentDay));
        LinearLayout.LayoutParams autoLp = new LinearLayout.LayoutParams(0, -2, 1);
        autoLp.setMarginStart(host.dp(8));
        topActions.addView(autoBtn, autoLp);
        host.content.addView(topActions);
        host.gap(host.content, 8);
        HorizontalScrollView dates = new HorizontalScrollView(host);
        dates.setHorizontalScrollBarEnabled(false);
        LinearLayout days = host.row();
        for (int i = 0; i < currentTrip.days(); i++) {
            int index = i;
            int stopCount = activities(currentTrip, i).size();
            String label = "Ngày " + (i + 1) + (stopCount > 0 ? " (" + stopCount + ")" : "");
            TextView item = host.action(label, i == currentDay ? MainActivity.BLUE : MainActivity.TINT, i == currentDay ? MainActivity.WHITE : MainActivity.BLUE, () -> {
                host.day = index;
                host.showTab(MainActivity.TRIPS);
            });
            item.setSelected(i == currentDay);
            item.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMarginEnd(host.dp(8));
            days.addView(item, params);
        }

        dates.addView(days);
        host.content.addView(dates);
        dates.post(() -> dates.scrollTo(Math.max(0, currentDay - 1) * host.dp(92), 0));
        host.gap(host.content, 14);
        String date = currentTrip.id().isEmpty() ? (12 + currentDay) + " Th12"
                : currentTrip.startAt() == 0 ? "" : host.dateText(host.addDays(currentTrip.startAt(), currentDay), "d MMM");

        List<String> items = activities(currentTrip, currentDay);
        java.util.Set<String> doneSet = loadDoneStops(currentTrip, currentDay);
        int completedCount = 0;
        for (String val : items) {
            if (doneSet.contains(TravelCatalog.fold(ItineraryPlanner.title(val)))) completedCount++;
        }

        LinearLayout dayHeaderRow = host.row();
        dayHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dayTitleCol = host.column();
        host.line(dayTitleCol, "NGÀY " + (currentDay + 1) + (date.isEmpty() ? "" : " · " + date), 11, MainActivity.BLUE, true);
        host.line(dayTitleCol, dayTitle(currentTrip, currentDay), 17, MainActivity.NAVY, true);
        dayHeaderRow.addView(dayTitleCol, new LinearLayout.LayoutParams(0, -2, 1));
        TextView donePill = new TextView(host);
        donePill.setText("✓ " + completedCount + "/" + items.size());
        donePill.setTextSize(12);
        donePill.setTextColor(completedCount == items.size() && !items.isEmpty() ? MainActivity.WHITE : MainActivity.GREEN);
        donePill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        donePill.setBackground(host.rounded(completedCount == items.size() && !items.isEmpty() ? MainActivity.GREEN : TravelAppearance.greenTint(host), 14));
        donePill.setPadding(host.dp(10), host.dp(4), host.dp(10), host.dp(4));
        if (!items.isEmpty()) dayHeaderRow.addView(donePill);
        host.content.addView(dayHeaderRow);
        host.gap(host.content, 8);

        // Live weather card for this trip day (Open-Meteo, SQLite cached 3h)
        LinearLayout weatherBanner = host.row();
        weatherBanner.setGravity(Gravity.CENTER_VERTICAL);
        weatherBanner.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        GradientDrawable wBg = host.rounded(MainActivity.TINT, 14);
        wBg.setStroke(host.dp(1), MainActivity.BORDER);
        weatherBanner.setBackground(wBg);
        weatherBanner.setVisibility(View.GONE);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(-1, -2);
        wLp.bottomMargin = host.dp(10);
        host.content.addView(weatherBanner, wLp);
        long dayDateMs = currentTrip.startAt() > 0 ? host.addDays(currentTrip.startAt(), currentDay) : System.currentTimeMillis();
        new Thread(() -> {
            PlaceIndex.Coords c = PlaceIndex.areaCenter(host.getApplicationContext(), currentTrip.destination());
            if (c == null) return;
            WeatherService.DayForecast fc = WeatherService.fetchForDate(
                    host.getApplicationContext(), currentTrip.destination(), c.lat(), c.lon(), dayDateMs);
            if (fc == null) return;
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || !weatherBanner.isAttachedToWindow()) return;
                weatherBanner.removeAllViews();
                LinearLayout wCol = host.column();
                String dateTag = fc.currentConditions() ? "Hiện tại tại " + currentTrip.destination()
                        : (fc.exactDate() ? "Dự báo ngày này" : "Dự báo hôm nay tại " + currentTrip.destination());
                host.line(wCol, fc.emoji() + " " + dateTag + ": " + fc.label() + " · " + fc.tempMin() + "–" + fc.tempMax() + "°C"
                        + (fc.rainChance() > 0 ? " · Mưa " + fc.rainChance() + "%" : ""), 13, MainActivity.NAVY, true);
                host.line(wCol, fc.tip(), 12, MainActivity.MUTED, false);
                weatherBanner.addView(wCol, new LinearLayout.LayoutParams(0, -2, 1));
                weatherBanner.setVisibility(View.VISIBLE);
            });
        }, "travel-day-weather").start();

        if (items.isEmpty()) {
            LinearLayout empty = host.card(host.content, MainActivity.WHITE);
            host.line(empty, "Chưa có hoạt động cho ngày này.", 14, MainActivity.MUTED, false);
            host.gap(empty, 6);
            empty.addView(host.action("⚡ Tự động gợi ý điểm tham quan & ăn uống", MainActivity.TINT, MainActivity.BLUE, () -> autoFillDay(currentTrip, currentDay)));
        }
        for (int i = 0; i < items.size(); i++) {
            int itemIndex = i;
            String value = items.get(i);
            String time = ItineraryPlanner.time(value);
            String title = ItineraryPlanner.title(value);
            String folded = TravelCatalog.fold(title);
            boolean isDone = doneSet.contains(folded);

            LinearLayout entry = host.card(host.content, isDone ? TravelAppearance.greenTint(host) : MainActivity.WHITE);
            LinearLayout topRow = host.row();
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView meta = host.line(topRow, (i + 1) + "  ·  " + time, 12, isDone ? MainActivity.GREEN : MainActivity.BLUE, true);
            meta.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView mapBtn = new TextView(host);
            mapBtn.setText("🗺️ Maps");
            mapBtn.setTextSize(11);
            mapBtn.setTextColor(MainActivity.BLUE);
            mapBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            mapBtn.setBackground(host.rounded(MainActivity.TINT, 12));
            mapBtn.setPadding(host.dp(8), host.dp(3), host.dp(8), host.dp(3));
            mapBtn.setOnClickListener(v -> host.openMaps(title + " " + currentTrip.destination()));
            topRow.addView(mapBtn);
            TextView editHint = new TextView(host);
            editHint.setText("Sửa ›");
            editHint.setTextSize(12);
            editHint.setTextColor(MainActivity.MUTED);
            editHint.setPadding(host.dp(10), host.dp(3), 0, host.dp(3));
            editHint.setOnClickListener(v -> editActivity(itemIndex));
            topRow.addView(editHint);
            entry.addView(topRow);

            CheckBox check = new CheckBox(host);
            check.setText(title);
            check.setTextSize(15);
            check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            check.setTextColor(isDone ? MainActivity.MUTED : MainActivity.NAVY);
            check.setChecked(isDone);
            if (isDone) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            check.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) doneSet.add(folded);
                else doneSet.remove(folded);
                saveDoneStops(currentTrip, currentDay, doneSet);
                check.setTextColor(checked ? MainActivity.MUTED : MainActivity.NAVY);
                if (checked) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                else check.setPaintFlags(check.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                int nowDone = 0;
                for (String s : items) if (doneSet.contains(TravelCatalog.fold(ItineraryPlanner.title(s)))) nowDone++;
                donePill.setText("✓ " + nowDone + "/" + items.size());
                boolean allDone = nowDone == items.size() && !items.isEmpty();
                donePill.setBackground(host.rounded(allDone ? MainActivity.GREEN : TravelAppearance.greenTint(host), 14));
                donePill.setTextColor(allDone ? MainActivity.WHITE : MainActivity.GREEN);
            });
            entry.addView(check);
            entry.setFocusable(true);
            entry.setOnClickListener(view -> editActivity(itemIndex));
        }
        host.content.addView(host.action("+  Thêm hoạt động", MainActivity.TINT, MainActivity.BLUE, () -> editActivity(-1)));
        host.gap(host.content, 12);
        addJourneyRecapCard(currentTrip);
    }

    private void addJourneyRecapCard(MainActivity.Trip currentTrip) {
        int totalStops = 0;
        int totalDone = 0;
        for (int d = 0; d < currentTrip.days(); d++) {
            List<String> dayItems = activities(currentTrip, d);
            java.util.Set<String> dayDone = loadDoneStops(currentTrip, d);
            totalStops += dayItems.size();
            for (String s : dayItems) {
                if (dayDone.contains(TravelCatalog.fold(ItineraryPlanner.title(s)))) totalDone++;
            }
        }
        boolean finished = totalStops > 0 && totalDone == totalStops;
        int pct = totalStops == 0 ? 0 : Math.round(totalDone * 100f / totalStops);
        LinearLayout recap = host.card(host.content, finished ? TravelAppearance.greenTint(host) : MainActivity.WHITE);
        host.line(recap, finished ? "🎉 Hoàn thành hành trình · " + currentTrip.title() : "🗺️ Tổng kết hành trình",
                16, finished ? MainActivity.GREEN : MainActivity.NAVY, true);
        host.line(recap, "Đã đi " + totalDone + "/" + totalStops + " điểm (" + pct + "%) · " + currentTrip.days() + " ngày",
                13, MainActivity.MUTED, false);
        host.gap(recap, 8);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(pct);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(finished ? MainActivity.GREEN : MainActivity.BLUE));
        recap.addView(bar, new LinearLayout.LayoutParams(-1, host.dp(8)));
        host.gap(recap, 10);
        recap.addView(host.action("Mở trang tổng kết hành trình", MainActivity.BLUE, MainActivity.WHITE,
                () -> openJourneySummaryPage(currentTrip)));
    }

    private void openJourneySummaryPage(MainActivity.Trip currentTrip) {
        int totalStops = 0;
        int totalDone = 0;
        JSONArray daysArr = new JSONArray();
        for (int d = 0; d < currentTrip.days(); d++) {
            List<String> dayItems = activities(currentTrip, d);
            java.util.Set<String> dayDone = loadDoneStops(currentTrip, d);
            totalStops += dayItems.size();
            JSONArray visited = new JSONArray();
            for (String s : dayItems) {
                String title = ItineraryPlanner.title(s);
                if (dayDone.contains(TravelCatalog.fold(title))) {
                    totalDone++;
                    visited.put(ItineraryPlanner.time(s) + "  " + title);
                }
            }
            try {
                daysArr.put(new JSONObject().put("day", d + 1).put("total", dayItems.size()).put("visited", visited));
            } catch (Exception ignored) {}
        }
        host.startActivity(new Intent(host, JourneySummaryActivity.class)
                .putExtra("title", currentTrip.title())
                .putExtra("destination", currentTrip.destination())
                .putExtra("days", currentTrip.days())
                .putExtra("totalStops", totalStops)
                .putExtra("totalDone", totalDone)
                .putExtra("daysJson", daysArr.toString()));
    }

    private String doneKey(MainActivity.Trip item, int dayIndex) {
        return "done:" + item.id() + ":" + dayIndex;
    }

    private java.util.Set<String> loadDoneStops(MainActivity.Trip item, int dayIndex) {
        return host.tripRepository.loadDoneStops(item.id(), dayIndex);
    }

    private void saveDoneStops(MainActivity.Trip item, int dayIndex, java.util.Set<String> doneSet) {
        host.tripRepository.saveDoneStops(item.id(), dayIndex, doneSet);
        JSONArray arr = new JSONArray();
        for (String v : doneSet) arr.put(v);
        host.writeArray(doneKey(item, dayIndex), arr);
        host.enqueuePendingSync(item, "Cập nhật tiến độ ngày " + (dayIndex + 1));
    }

    private void autoFillDay(MainActivity.Trip currentTrip, int targetDay) {
        if (currentTrip == null) return;
        java.util.Set<String> alreadyPlanned = new java.util.HashSet<>();
        for (int d = 0; d < currentTrip.days(); d++) {
            for (String act : activities(currentTrip, d)) {
                alreadyPlanned.add(TravelCatalog.fold(ItineraryPlanner.title(act)));
            }
        }
        host.notifyUser("Đang tạo gợi ý lịch trình cho Ngày " + (targetDay + 1) + "…");
        new Thread(() -> {
            List<PlaceIndex.Entry> sights = new ArrayList<>();
            List<PlaceIndex.Entry> foods = new ArrayList<>();
            List<PlaceIndex.Entry> cafes = new ArrayList<>();
            try {
                for (PlaceIndex.Entry e : PlaceIndex.search(host.getApplicationContext(), currentTrip.destination(), "Tham quan", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) sights.add(e);
                }
                for (PlaceIndex.Entry e : PlaceIndex.search(host.getApplicationContext(), currentTrip.destination(), "Ăn uống", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) foods.add(e);
                }
                for (PlaceIndex.Entry e : PlaceIndex.search(host.getApplicationContext(), currentTrip.destination(), "Cà phê", "")) {
                    if (!alreadyPlanned.contains(e.foldedTitle())) cafes.add(e);
                }
            } catch (Exception ignored) {
                // Fall back to RegionalGuide specialties below.
            }
            List<String> specialties = new ArrayList<>();
            for (RegionalGuide.Specialty specialty : RegionalGuide.forArea(currentTrip.destination()).specialties()) {
                specialties.add(specialty.name());
            }
            ItineraryPlanner.Plan plan = ItineraryPlanner.suggest(sights, foods, cafes, alreadyPlanned, specialties);
            List<String> proposed = plan.activities();
            List<PlaceIndex.Entry> coordsToSave = plan.coordinateEntries();
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || host.trip == null || !host.trip.id().equals(currentTrip.id())) return;
                if (proposed.isEmpty()) {
                    host.notifyUser("Chưa tìm thêm được điểm gợi ý mới tại " + currentTrip.destination() + ".");
                    return;
                }
                List<String> existing = activities(currentTrip, targetDay);
                ScrollView preview = new ScrollView(host);
                preview.setFillViewport(false);
                preview.setVerticalScrollBarEnabled(false);
                LinearLayout previewList = host.column();
                previewList.setPadding(host.dp(20), host.dp(4), host.dp(20), host.dp(6));
                TextView intro = host.line(previewList, "Lịch trình phù hợp với " + currentTrip.destination(), 13, MainActivity.MUTED, false);
                intro.setPadding(0, 0, 0, host.dp(10));
                for (int i = 0; i < proposed.size(); i++) {
                    String activity = proposed.get(i);
                    LinearLayout item = host.row();
                    item.setGravity(Gravity.CENTER_VERTICAL);
                    item.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
                    item.setBackground(host.rounded(MainActivity.PAGE, 16));
                    TextView number = host.action(Integer.toString(i + 1), MainActivity.TINT, MainActivity.BLUE, () -> {});
                    number.setClickable(false);
                    number.setFocusable(false);
                    number.setMinWidth(host.dp(34));
                    number.setMinHeight(host.dp(34));
                    item.addView(number);
                    LinearLayout detail = host.column();
                    detail.setPadding(host.dp(10), 0, 0, 0);
                    host.line(detail, ItineraryPlanner.time(activity), 12, MainActivity.BLUE, true);
                    host.gap(detail, 2);
                    host.line(detail, ItineraryPlanner.title(activity), 14, MainActivity.NAVY, true);
                    item.addView(detail, new LinearLayout.LayoutParams(0, -2, 1));
                    LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(-1, -2);
                    itemParams.bottomMargin = host.dp(7);
                    previewList.addView(item, itemParams);
                }
                preview.addView(previewList);
                new AlertDialog.Builder(host)
                        .setTitle("Gợi ý cho Ngày " + (targetDay + 1))
                        .setView(preview)
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton(existing.isEmpty() ? "Áp dụng lịch này" : "Thêm vào ngày " + (targetDay + 1), (d, w) -> {
                            List<String> merged = new ArrayList<>(existing);
                            for (String item : proposed) {
                                String t = TravelCatalog.fold(ItineraryPlanner.title(item));
                                boolean dup = merged.stream().anyMatch(x -> TravelCatalog.fold(ItineraryPlanner.title(x)).equals(t));
                                if (!dup) merged.add(item);
                            }
                            merged.sort(String::compareTo);
                            host.tripRepository.saveActivities(currentTrip.id(), targetDay, merged);
                            if (host.writeArray(activityKey(currentTrip, targetDay), new JSONArray(merged))) {
                                for (PlaceIndex.Entry e : coordsToSave) {
                                    if (e.hasLocation()) host.saveStopCoords(currentTrip.id(), e.title(), e.lat(), e.lon());
                                }
                                host.enqueuePendingSync(currentTrip, "Gợi ý lịch trình ngày " + (targetDay + 1));
                                host.notifyUser("Đã thêm " + proposed.size() + " gợi ý vào Ngày " + (targetDay + 1) + ".");
                                openTripDay();
                            }
                        }).show();
            });
        }, "travel-autofill-day").start();
    }

    void openRoute() {
        MainActivity.Trip selected = host.trip;
        if (selected == null || openingRoute) return;
        openingRoute = true;
        int selectedDay = host.day;
        List<List<String>> dayPlans = new ArrayList<>();
        for (int d = 0; d < selected.days(); d++) dayPlans.add(activities(selected, d));
        String[] memberNames = host.people();
        new Thread(() -> {
            try {
                JSONArray itinerary = new JSONArray();
                for (List<String> plan : dayPlans) {
                    JSONArray stops = new JSONArray();
                    for (String activity : plan) {
                        String title = ItineraryPlanner.title(activity);
                        JSONObject stop = new JSONObject().put("time", ItineraryPlanner.time(activity)).put("name", title);
                        PlaceIndex.Coords coords = host.customStopCoords(selected.id(), title);
                        if (coords == null) coords = PlaceIndex.lookup(host, selected.destination(), title);
                        if (coords != null) stop.put("lat", coords.lat()).put("lon", coords.lon());
                        stops.put(stop);
                    }
                    itinerary.put(stops);
                }
                PlaceIndex.Coords center = PlaceIndex.areaCenter(host, selected.destination());
                JSONArray memberList = new JSONArray();
                for (String m : memberNames) memberList.put(m);
                Intent intent = new Intent(host, RouteActivity.class)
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
                host.runOnUiThread(() -> {
                    openingRoute = false;
                    if (!host.isFinishing() && !host.isDestroyed()) host.startActivityForResult(intent, MainActivity.ROUTE_REQUEST);
                });
            } catch (JSONException error) {
                host.runOnUiThread(() -> {
                    openingRoute = false;
                    if (!host.isFinishing() && !host.isDestroyed()) host.notifyUser("Chưa mở được lộ trình.");
                });
            }
        }, "travel-open-route").start();
    }

    void showCalendar() {
        host.heading("DÒNG THỜI GIAN", "Lịch chuyến đi");
        long todayStart = startOfToday();
        TripTimeline.Groups<MainActivity.Trip> groups = TripTimeline.classify(host.trips, todayStart);
        List<MainActivity.Trip> ongoing = groups.ongoing();
        List<MainActivity.Trip> upcoming = groups.upcoming();
        List<MainActivity.Trip> unscheduled = groups.unscheduled();
        List<MainActivity.Trip> finished = groups.finished();

        if (!ongoing.isEmpty()) {
            host.line(host.content, "Đang diễn ra", 16, MainActivity.GREEN, true);
            host.gap(host.content, 6);
            for (MainActivity.Trip item : ongoing) {
                int curDay = TripTimeline.currentDay(item, todayStart);
                calendarTripCard(item, "Đang đi · Ngày " + (curDay + 1) + "/" + item.days(), MainActivity.GREEN, TravelAppearance.greenTint(host), curDay);
            }
        }
        if (!upcoming.isEmpty()) {
            host.line(host.content, "Sắp khởi hành", 16, MainActivity.BLUE, true);
            host.gap(host.content, 6);
            for (MainActivity.Trip item : upcoming) {
                long daysLeft = TripTimeline.daysUntil(item, todayStart);
                calendarTripCard(item, "Còn " + daysLeft + " ngày", MainActivity.BLUE, MainActivity.TINT, 0);
            }
        }
        if (!unscheduled.isEmpty()) {
            host.line(host.content, "Chưa chọn ngày", 16, MainActivity.NAVY, true);
            host.gap(host.content, 6);
            for (MainActivity.Trip item : unscheduled) calendarTripCard(item, "Chưa đặt ngày", MainActivity.MUTED, MainActivity.PAGE, 0);
        }
        if (!finished.isEmpty()) {
            host.line(host.content, "Đã hoàn thành", 16, MainActivity.MUTED, true);
            host.gap(host.content, 6);
            for (MainActivity.Trip item : finished) calendarTripCard(item, "Đã kết thúc", MainActivity.MUTED, MainActivity.PAGE, 0);
        }

        if (ongoing.isEmpty() && upcoming.isEmpty() && unscheduled.isEmpty() && finished.isEmpty()) {
            LinearLayout empty = host.card(host.content, MainActivity.WHITE);
            host.line(empty, "Bạn chưa có chuyến đi riêng nào.", 15, MainActivity.NAVY, true);
            host.line(empty, "Tạo chuyến mới để theo dõi lịch theo ngày, đếm ngược khởi hành và hành lý.", 13, MainActivity.MUTED, false);
            host.gap(empty, 8);
            empty.addView(host.action("+ Tạo chuyến đi mới", MainActivity.NAVY, MainActivity.WHITE, host::createTrip));
        }

        host.gap(host.content, 10);
        host.line(host.content, "Chuyến đi mẫu · " + MainActivity.SAMPLE.title(), 16, MainActivity.NAVY, true);
        host.gap(host.content, 6);
        for (int i = 0; i < MainActivity.SAMPLE.days(); i++) {
            int selected = i;
            LinearLayout entry = host.card(host.content, MainActivity.WHITE);
            host.line(entry, "NGÀY " + (i + 1) + "  ·  " + (12 + i) + " THG 12  ·  " + MainActivity.SAMPLE.destination(), 12, MainActivity.BLUE, true);
            host.line(entry, MainActivity.DAY_NAMES[i], 15, MainActivity.NAVY, true);
            entry.addView(host.action("Xem lịch ngày " + (i + 1), MainActivity.TINT, MainActivity.BLUE, () -> {
                host.trip = MainActivity.SAMPLE;
                host.day = selected;
                openTripDay();
            }));
        }
    }

    private void calendarTripCard(MainActivity.Trip item, String statusBadge, int badgeTextColor, int badgeBg, int focusDay) {
        LinearLayout entry = host.card(host.content, MainActivity.WHITE);
        LinearLayout top = host.row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        String dateInfo = host.tripDates(item).isEmpty() ? item.days() + " ngày" : host.tripDates(item) + " · " + item.days() + " ngày";
        TextView meta = host.line(top, dateInfo + " · " + item.destination(), 12, MainActivity.BLUE, true);
        meta.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = new TextView(host);
        badge.setText(statusBadge);
        badge.setTextSize(11);
        badge.setTextColor(badgeTextColor);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setBackground(host.rounded(badgeBg, 12));
        badge.setPadding(host.dp(8), host.dp(3), host.dp(8), host.dp(3));
        top.addView(badge);
        entry.addView(top);

        host.line(entry, item.title(), 16, MainActivity.NAVY, true);
        int totalStops = 0;
        for (int d = 0; d < item.days(); d++) totalStops += activities(item, d).size();
        JSONArray expArr = host.savedArray(item.id().isEmpty() ? "expenses" : "expenses:" + item.id());
        long spent = 0;
        for (int i = 0; i < expArr.length(); i++) {
            JSONObject obj = expArr.optJSONObject(i);
            if (obj != null) spent += obj.optLong("amount");
        }
        String statsLine = totalStops + " điểm lịch trình · Hành lý " + host.packedCount(item) + "/" + host.packingTotal(item)
                + (spent > 0 ? " · Đã chi " + host.money(spent) : "");
        host.line(entry, statsLine, 12, MainActivity.MUTED, false);
        host.gap(entry, 8);

        LinearLayout btns = host.row();
        btns.addView(host.action("Xem lịch ngày " + (focusDay + 1), MainActivity.TINT, MainActivity.BLUE, () -> host.openTrip(item, MainActivity.PLAN, focusDay)),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView packBtn = host.action("Hành lý", MainActivity.PAGE, MainActivity.NAVY, () -> host.packing(item));
        LinearLayout.LayoutParams packLp = new LinearLayout.LayoutParams(-2, -2);
        packLp.setMarginStart(host.dp(8));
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

    String dayTitle(MainActivity.Trip item, int index) {
        if (item.destination().equalsIgnoreCase("Ninh Bình") && index < MainActivity.DAY_NAMES.length) return MainActivity.DAY_NAMES[index];
        if (index == 0) return "Đến " + item.destination() + " và khám phá";
        if (index == item.days() - 1) return "Tận hưởng buổi cuối và trở về";
        return item.interests().isEmpty() ? "Khám phá địa phương" : item.interests();
    }

    String activityKey(MainActivity.Trip item, int index) {
        return "plan:" + item.id() + ":" + index;
    }

    List<String> activities(MainActivity.Trip item, int index) {
        List<String> result = new ArrayList<>();
        if (host.tripRepository.hasSavedActivities(item.id(), index)) {
            return host.tripRepository.loadActivities(item.id(), index);
        }
        String key = activityKey(item, index);
        if (host.storage.contains(key)) {
            JSONArray saved = host.savedArray(key);
            for (int i = 0; i < saved.length(); i++) result.add(saved.optString(i));
            return result;
        } else if (!item.stops().isEmpty()) {
            for (int i = index; i < item.stops().size(); i += item.days()) {
                result.add(String.format(Locale.ROOT, "%02d:00   %s", 9 + 2 * (i / item.days()), item.stops().get(i)));
            }
        } else if (item.manual()) {
            return result;
        } else if (item.destination().equalsIgnoreCase("Ninh Bình") && index < MainActivity.PLACES.length) {
            java.util.Collections.addAll(result, MainActivity.PLACES[index]);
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

    boolean saveActivities(List<String> list) {
        list.sort(String::compareTo);
        host.tripRepository.saveActivities(host.trip.id(), host.day, list);
        boolean ok = host.writeArray(activityKey(host.trip, host.day), new JSONArray(list));
        if (ok) host.enqueuePendingSync(host.trip, "Cập nhật lịch trình ngày " + (host.day + 1));
        return ok;
    }

    void openTripDay() {
        host.section = MainActivity.PLAN;
        host.showTab(MainActivity.TRIPS);
    }

    private void editActivity(int index) {
        MainActivity.Trip currentTrip = host.trip;
        int currentDay = host.day;
        List<String> list = activities(currentTrip, currentDay);
        LinearLayout fields = host.column();
        fields.setPadding(host.dp(22), host.dp(8), host.dp(22), 0);
        EditText title = host.field(fields, "Tên hoạt động", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        final double[] pickedLat = {Double.NaN};
        final double[] pickedLon = {Double.NaN};

        TextView pickSpotBtn = host.action("📍 Chọn từ địa điểm gợi ý tại " + currentTrip.destination(), MainActivity.TINT, MainActivity.BLUE, () -> {
            host.notifyUser("Đang tải địa điểm gợi ý…");
            new Thread(() -> {
                List<PlaceIndex.Entry> candidates = new ArrayList<>();
                try {
                    candidates.addAll(PlaceIndex.search(host.getApplicationContext(), currentTrip.destination(), "Tất cả", ""));
                } catch (Exception ignored) {}
                host.runOnUiThread(() -> {
                    if (host.isFinishing() || host.isDestroyed()) return;
                    if (candidates.isEmpty()) {
                        host.notifyUser("Chưa có dữ liệu địa điểm gợi ý.");
                        return;
                    }
                    int count = Math.min(30, candidates.size());
                    ScrollView placeScroll = new ScrollView(host);
                    placeScroll.setVerticalScrollBarEnabled(false);
                    LinearLayout placeList = host.column();
                    placeList.setPadding(host.dp(20), host.dp(4), host.dp(20), host.dp(8));
                    AlertDialog picker = new AlertDialog.Builder(host)
                            .setTitle("Chọn địa điểm tại " + currentTrip.destination())
                            .setView(placeScroll)
                            .setNegativeButton("Đóng", null)
                            .create();
                    for (int i = 0; i < count; i++) {
                        PlaceIndex.Entry candidate = candidates.get(i);
                        LinearLayout place = host.column();
                        place.setPadding(host.dp(14), host.dp(11), host.dp(14), host.dp(11));
                        place.setBackground(host.rounded(MainActivity.WHITE, 16));
                        host.line(place, candidate.title(), 14, MainActivity.NAVY, true);
                        host.gap(place, 3);
                        host.line(place, candidate.category().split("\\|", 2)[0]
                                + (candidate.hasLocation() ? "  ·  Có vị trí bản đồ" : ""), 12, MainActivity.MUTED, false);
                        place.setFocusable(true);
                        place.setOnClickListener(view -> {
                            title.setText(candidate.title());
                            if (candidate.hasLocation()) {
                                pickedLat[0] = candidate.lat();
                                pickedLon[0] = candidate.lon();
                            }
                            picker.dismiss();
                        });
                        LinearLayout.LayoutParams placeParams = new LinearLayout.LayoutParams(-1, -2);
                        placeParams.bottomMargin = host.dp(7);
                        placeList.addView(place, placeParams);
                    }
                    placeScroll.addView(placeList);
                    picker.show();
                });
            }, "travel-pick-activity-place").start();
        });
        pickSpotBtn.setMinHeight(host.dp(38));
        pickSpotBtn.setTextSize(12);
        fields.addView(pickSpotBtn);
        host.gap(fields, 10);

        host.line(fields, "Giờ (HH:mm)", 14, MainActivity.NAVY, true);
        LinearLayout timeRow = host.row();
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText time = new EditText(host);
        time.setHint("09:00");
        time.setInputType(InputType.TYPE_CLASS_TEXT);
        time.setSingleLine();
        time.setTextColor(MainActivity.NAVY);
        time.setHintTextColor(MainActivity.MUTED);
        GradientDrawable timeSurface = host.rounded(MainActivity.WHITE, 18);
        timeSurface.setStroke(host.dp(1), MainActivity.BORDER);
        time.setBackground(timeSurface);
        time.setMinHeight(host.dp(48));
        time.setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(8));
        time.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        time.setText(index < 0 ? "09:00" : ItineraryPlanner.time(list.get(index)));
        if (index >= 0) title.setText(ItineraryPlanner.title(list.get(index)));
        timeRow.addView(time, new LinearLayout.LayoutParams(0, -2, 1));
        TextView pickTime = host.action("Chọn giờ", MainActivity.TINT, MainActivity.BLUE, () -> {
            int h = 9, m = 0;
            String current = time.getText().toString().trim();
            if (current.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) {
                h = Integer.parseInt(current.substring(0, 2));
                m = Integer.parseInt(current.substring(3, 5));
            }
            new TimePickerDialog(host, (view, hourOfDay, minute) ->
                    time.setText(String.format(Locale.ROOT, "%02d:%02d", hourOfDay, minute)), h, m, true).show();
        });
        LinearLayout.LayoutParams pickParams = new LinearLayout.LayoutParams(-2, -2);
        pickParams.setMarginStart(host.dp(8));
        timeRow.addView(pickTime, pickParams);
        fields.addView(timeRow);
        host.gap(fields, 10);

        Spinner dayPicker = null;
        if (currentTrip.days() > 1) {
            host.line(fields, "Ngày thực hiện", 14, MainActivity.NAVY, true);
            String[] dayLabels = new String[currentTrip.days()];
            for (int d = 0; d < currentTrip.days(); d++) dayLabels[d] = "Ngày " + (d + 1);
            dayPicker = new Spinner(host);
            ArrayAdapter<String> dayAdapter = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item, dayLabels);
            dayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            dayPicker.setAdapter(dayAdapter);
            dayPicker.setSelection(Math.min(currentDay, currentTrip.days() - 1));
            fields.addView(dayPicker, new LinearLayout.LayoutParams(-1, host.dp(46)));
            host.gap(fields, 8);
        }
        Spinner finalDayPicker = dayPicker;

        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle(index < 0 ? "Thêm hoạt động" : "Chỉnh hoạt động")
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
                        host.tripRepository.saveActivities(currentTrip.id(), currentDay, list);
                        if (!host.writeArray(activityKey(currentTrip, currentDay), new JSONArray(list))) return;
                    }
                    List<String> targetList = activities(currentTrip, targetDay);
                    targetList.add(clock + "   " + name);
                    targetList.sort(String::compareTo);
                    host.tripRepository.saveActivities(currentTrip.id(), targetDay, targetList);
                    if (!host.writeArray(activityKey(currentTrip, targetDay), new JSONArray(targetList))) return;
                    host.enqueuePendingSync(currentTrip, "Chuyển hoạt động sang ngày " + (targetDay + 1));
                    host.day = targetDay;
                    host.notifyUser("Đã chuyển sang Ngày " + (targetDay + 1) + ".");
                }
                if (!Double.isNaN(pickedLat[0]) && !Double.isNaN(pickedLon[0])) {
                    host.saveStopCoords(currentTrip.id(), name, pickedLat[0], pickedLon[0]);
                }
                dialog.dismiss();
                openTripDay();
            });
            if (index >= 0) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(MainActivity.RED);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                    list.remove(index);
                    if (!saveActivities(list)) return;
                    dialog.dismiss();
                    host.notifyUser("Đã xóa hoạt động.");
                    openTripDay();
                });
            }
        });
        dialog.show();
    }

}
