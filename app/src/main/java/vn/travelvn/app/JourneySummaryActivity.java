package vn.travelvn.app;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

public final class JourneySummaryActivity extends TravelScreen {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String title = getIntent().getStringExtra("title");
        String destination = getIntent().getStringExtra("destination");
        int days = Math.max(1, getIntent().getIntExtra("days", 1));
        int totalStops = getIntent().getIntExtra("totalStops", 0);
        int totalDone = getIntent().getIntExtra("totalDone", 0);
        String daysJson = getIntent().getStringExtra("daysJson");
        if (title == null) title = "Chuyến đi";
        if (destination == null) destination = "";
        int pct = totalStops == 0 ? 0 : Math.round(totalDone * 100f / totalStops);
        boolean finished = totalStops > 0 && totalDone == totalStops;

        screen(finished ? "🎉 Hoàn thành hành trình" : "Tổng kết hành trình",
                title + (destination.isEmpty() ? "" : " · " + destination));

        LinearLayout hero = card(body);
        label(hero, totalDone + "/" + totalStops + " điểm đã đi (" + pct + "%)", 22, finished ? MainActivity.GREEN : BLUE, true);
        label(hero, days + " ngày khám phá " + destination, 13, MUTED, false);
        space(hero, 10);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(pct);
        bar.setProgressTintList(ColorStateList.valueOf(finished ? MainActivity.GREEN : BLUE));
        hero.addView(bar, new LinearLayout.LayoutParams(-1, dp(10)));

        StringBuilder share = new StringBuilder("Tổng kết hành trình · " + title + "\n");
        share.append("Đã đi ").append(totalDone).append("/").append(totalStops).append(" điểm (").append(pct).append("%)\n");

        LinearLayout timeline = card(body);
        label(timeline, "Lộ trình đã đi qua", 16, INK, true);
        space(timeline, 12);
        try {
            JSONArray arr = new JSONArray(daysJson == null ? "[]" : daysJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject dayObj = arr.optJSONObject(i);
                if (dayObj == null) continue;
                int dayNum = dayObj.optInt("day", i + 1);
                int dayTotal = dayObj.optInt("total", 0);
                JSONArray visited = dayObj.optJSONArray("visited");
                int vCount = visited == null ? 0 : visited.length();
                boolean dayDone = dayTotal > 0 && vCount == dayTotal;

                share.append("\nNgày ").append(dayNum).append(" (").append(vCount).append("/").append(dayTotal).append("):\n");

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout rail = column();
                rail.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView dot = new TextView(this);
                dot.setText(Integer.toString(dayNum));
                dot.setTextSize(12);
                dot.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                dot.setGravity(Gravity.CENTER);
                dot.setTextColor(Color.WHITE);
                dot.setBackground(round(dayDone ? MainActivity.GREEN : (vCount == 0 ? MUTED : BLUE), 16));
                rail.addView(dot, new LinearLayout.LayoutParams(dp(30), dp(30)));
                if (i < arr.length() - 1) {
                    View line = new View(this);
                    line.setBackgroundColor(dayDone ? MainActivity.GREEN : BORDER);
                    rail.addView(line, new LinearLayout.LayoutParams(dp(2), dp(38)));
                }
                row.addView(rail, new LinearLayout.LayoutParams(dp(38), -2));

                LinearLayout info = column();
                info.setPadding(dp(10), 0, 0, dp(14));
                label(info, "Ngày " + dayNum + " · " + vCount + "/" + dayTotal + " điểm", 14, dayDone ? MainActivity.GREEN : INK, true);
                if (vCount == 0) {
                    label(info, "Chưa đánh dấu điểm nào", 13, MUTED, false);
                    share.append("• Chưa đánh dấu\n");
                } else {
                    for (int j = 0; j < vCount; j++) {
                        String stop = visited.optString(j);
                        label(info, "✓ " + stop, 13, INK, false);
                        share.append("✓ ").append(stop).append("\n");
                    }
                }
                row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
                timeline.addView(row);
            }
        } catch (Exception ignored) {}

        String shareBody = share.toString();
        body.addView(button("Chia sẻ tổng kết hành trình", BLUE, WHITE, () -> startActivity(
                Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, shareBody), "Chia sẻ hành trình"))));
    }
}
