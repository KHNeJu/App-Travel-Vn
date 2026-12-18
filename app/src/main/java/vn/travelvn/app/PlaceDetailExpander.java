package vn.travelvn.app;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Shared expandable place details used by trip planning and Explore. */
final class PlaceDetailExpander {
    private final MainActivity host;

    PlaceDetailExpander(MainActivity host) { this.host = host; }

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
        GradientDrawable detailBg = host.rounded(MainActivity.PAGE, 12);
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

                // Place cards use locally indexed text. Show a Commons photo here when cached,
                // and let the user request a license-checked reference image when online.
                host.gap(detailsBox, 8);
                host.line(detailsBox, "🖼 Ảnh tham khảo", 12, MainActivity.NAVY, true);
                FrameLayout photoFrame = new FrameLayout(host);
                photoFrame.setBackground(host.rounded(MainActivity.TINT, 12));
                photoFrame.setClipToOutline(true);
                ImageView photoView = new ImageView(host);
                photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photoView.setContentDescription("Ảnh tham khảo của " + title);
                photoView.setVisibility(View.GONE);
                photoFrame.addView(photoView, new FrameLayout.LayoutParams(-1, host.dp(168)));
                LinearLayout.LayoutParams photoFrameLp = new LinearLayout.LayoutParams(-1, host.dp(168));
                photoFrameLp.topMargin = host.dp(6);
                detailsBox.addView(photoFrame, photoFrameLp);
                TextView photoCredit = host.line(detailsBox, "", 11, MainActivity.MUTED, false);
                photoCredit.setVisibility(View.GONE);
                String localPhotoKey = TravelCatalog.fold(title).toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
                ExplorePhoto localPhoto = ExplorePhoto.lookup(localPhotoKey);
                if (localPhoto != null) {
                    ExplorePhoto.bind(photoView, localPhoto.image());
                    photoView.setVisibility(View.VISIBLE);
                    String localCredit = localPhoto.author().isEmpty() ? localPhoto.license()
                            : localPhoto.author() + " · " + localPhoto.license();
                    photoCredit.setText(localCredit.isEmpty() ? "Ảnh minh họa" : "Ảnh tham khảo · " + localCredit);
                    photoCredit.setVisibility(View.VISIBLE);
                }
                TextView photoAction = host.action("Tìm ảnh địa điểm miễn phí", MainActivity.WHITE,
                        MainActivity.BLUE, () -> {});
                photoAction.setMinHeight(host.dp(38));
                detailsBox.addView(photoAction);
                host.line(detailsBox, "Ảnh tham khảo từ Wikimedia Commons; cần có mạng để tìm ảnh mới.",
                        11, MainActivity.MUTED, false);
                CommonsPhotoService.Photo[] selectedPhoto = {null};
                Runnable showPhoto = () -> {
                    CommonsPhotoService.Photo found = selectedPhoto[0];
                    if (found == null) return;
                    photoView.setImageBitmap(found.bitmap());
                    photoView.setVisibility(View.VISIBLE);
                    String attribution = found.author().trim().isEmpty() ? found.license() : found.author() + " · " + found.license();
                    photoCredit.setText(attribution.trim().isEmpty() ? "Nguồn: Wikimedia Commons" : "Nguồn: " + attribution);
                    photoCredit.setVisibility(View.VISIBLE);
                    photoAction.setEnabled(true);
                    photoAction.setText("Xem ảnh gốc & giấy phép ↗");
                };
                photoAction.setOnClickListener(view -> {
                    CommonsPhotoService.Photo found = selectedPhoto[0];
                    if (found != null) {
                        String page = found.pageUrl().trim().isEmpty() ? found.licenseUrl() : found.pageUrl();
                        if (!page.trim().isEmpty()) host.openLink(page);
                        return;
                    }
                    photoAction.setEnabled(false);
                    photoAction.setText("Đang tìm ảnh phù hợp…");
                    CommonsPhotoService.find(host, title, area, result -> {
                        if (host.isFinishing() || host.isDestroyed() || !detailsBox.isAttachedToWindow()) return;
                        if (result == null) {
                            photoAction.setEnabled(true);
                            photoAction.setText("Chưa tìm thấy ảnh phù hợp · Thử lại");
                            return;
                        }
                        selectedPhoto[0] = result;
                        showPhoto.run();
                    });
                });
                CommonsPhotoService.loadCached(host, title, area, cached -> {
                    if (cached == null || host.isFinishing() || host.isDestroyed()
                            || !detailsBox.isAttachedToWindow()) return;
                    selectedPhoto[0] = cached;
                    showPhoto.run();
                });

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
