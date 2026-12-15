package vn.travelvn.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;

/** Renders the settlement result independently from the trip screen and its storage logic. */
final class ExpenseSettlementDialog {
    private static final int BLUE = 0xFF265FC4;
    private static final int NAVY = 0xFF102746;
    private static final int MUTED = 0xFF52647E;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF086644;
    private static final int RED = 0xFFAA3030;

    static void show(Activity activity, String tripTitle, String[] people, ExpenseSettlement.Result settlement,
                     LongFunction<String> formatMoney) {
        long[] paidBy = settlement.paidBy();
        long[] shareBy = settlement.shareBy();
        long[] balanceBy = settlement.balanceBy();
        List<String> transfers = new ArrayList<>();
        for (ExpenseSettlement.Transfer transfer : settlement.transfers()) {
            transfers.add(people[transfer.from()] + "  →  " + people[transfer.to()]
                    + "  ·  " + formatMoney.apply(transfer.amount()));
        }

        ScrollView scroll = new ScrollView(activity);
        LinearLayout sheet = column(activity);
        sheet.setPadding(dp(activity, 16), dp(activity, 4), dp(activity, 16), dp(activity, 4));
        scroll.addView(sheet);
        LinearLayout stats = card(activity, sheet, BLUE);
        line(activity, stats, "Kế hoạch thanh toán", 17, WHITE, true);
        line(activity, stats, transfers.size() + " giao dịch đề xuất  ·  " + people.length + " thành viên", 13, WHITE, false);

        LinearLayout ledger = card(activity, sheet, WHITE);
        line(activity, ledger, "Tổng hợp từng thành viên", 14, NAVY, true);
        gap(activity, ledger, 6);
        for (int i = 0; i < people.length; i++) {
            LinearLayout memberRow = new LinearLayout(activity);
            memberRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout left = column(activity);
            line(activity, left, people[i], 14, NAVY, true);
            line(activity, left, "Đã trả " + formatMoney.apply(paidBy[i]) + " · Phần chia "
                    + formatMoney.apply(shareBy[i]), 11, MUTED, false);
            memberRow.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            long net = balanceBy[i];
            String netText = net == 0 ? "Cân bằng" : (net > 0 ? "+" : "-") + formatMoney.apply(Math.abs(net));
            line(activity, memberRow, netText, 13, net > 0 ? GREEN : (net < 0 ? RED : MUTED), true);
            ledger.addView(memberRow);
            if (i < people.length - 1) gap(activity, ledger, 6);
        }

        if (transfers.isEmpty()) line(activity, card(activity, sheet, 0xFFF3F8FC), "Mọi người đã cân bằng chi phí.", 14, MUTED, false);
        else {
            line(activity, sheet, "Giao dịch tối ưu", 14, NAVY, true);
            gap(activity, sheet, 4);
            for (String transfer : transfers) line(activity, card(activity, sheet, 0xFFEAF7EF), transfer, 14, GREEN, true);
        }

        AlertDialog.Builder dialog = new AlertDialog.Builder(activity).setTitle("Tối ưu công nợ")
                .setView(scroll).setPositiveButton("Đóng", null);
        if (!transfers.isEmpty()) {
            dialog.setNeutralButton("Chia sẻ", (d, w) -> {
                String summary = "Công nợ · " + tripTitle + "\n" + String.join("\n", transfers);
                activity.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, summary), "Chia sẻ công nợ"));
            });
        }
        dialog.show();
    }

    private static LinearLayout column(Activity activity) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private static LinearLayout card(Activity activity, LinearLayout parent, int color) {
        LinearLayout layout = column(activity);
        layout.setBackgroundColor(color);
        layout.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));
        parent.addView(layout, new LinearLayout.LayoutParams(-1, -2));
        gap(activity, parent, 8);
        return layout;
    }

    private static TextView line(Activity activity, LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView text = new TextView(activity);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(text);
        return text;
    }

    private static void gap(Activity activity, LinearLayout parent, int height) {
        parent.addView(new android.view.View(activity), new LinearLayout.LayoutParams(1, dp(activity, height)));
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private ExpenseSettlementDialog() {}
}
