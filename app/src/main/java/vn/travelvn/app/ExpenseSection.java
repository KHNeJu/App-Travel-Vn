package vn.travelvn.app;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Trip expense list, editing flow and settlement presentation. */
final class ExpenseSection {
    private final MainActivity host;
    private final List<MainActivity.Expense> expenses = new ArrayList<>();
    private String expenseFilter = "Tất cả";

    ExpenseSection(MainActivity host) { this.host = host; }

    void resetFilter() { expenseFilter = "Tất cả"; }

    void show() {
        loadExpenses();
        String[] people = people();
        long total = 0;
        long share = 0;
        long paid = 0;
        long[] catTotals = new long[MainActivity.EXPENSE_CATEGORIES.length];
        for (MainActivity.Expense item : expenses) {
            total += item.amount();
            share += shareOf(item, 0);
            if (item.payer() == 0) paid += item.amount();
            int ci = expenseCategoryIndex(item.category());
            catTotals[ci] += item.amount();
        }
        long balance = paid - share;
        host.line(host.content, "Chi tiêu", 20, MainActivity.NAVY, true);
        host.gap(host.content, 10);
        LinearLayout summary = host.card(host.content, MainActivity.BLUE);
        host.line(summary, "TỔNG CHI TIÊU", 12, MainActivity.WHITE, true);
        host.line(summary, host.money(total), 27, MainActivity.WHITE, true);
        host.gap(summary, 9);
        host.line(summary, "Phần của bạn  ·  " + host.money(share), 13, MainActivity.WHITE, false);
        host.line(summary, balance == 0 ? "Bạn đã cân bằng chi phí" :
                (balance > 0 ? "Bạn được nhận  " : "Bạn cần trả  ") + host.money(Math.abs(balance)), 15, MainActivity.WHITE, true);

        LinearLayout budget = host.card(host.content, MainActivity.WHITE);
        host.line(budget, "Ngân sách nhóm", 17, MainActivity.NAVY, true);
        long limit = host.trip.budget();
        int pct = limit == 0 ? 0 : (int) Math.round(total * 100.0 / limit);
        host.line(budget, limit == 0 ? "Chưa đặt ngân sách"
                : host.money(total) + " / " + host.money(limit) + " (" + pct + "%)", 14, limit > 0 && total > limit ? MainActivity.RED : MainActivity.MUTED, false);
        RegionalGuide.TripCostEstimate autoEst = RegionalGuide.estimateTripCost(host.trip.destination(), host.trip.days(), host.trip.people());
        host.line(budget, "Dự toán tham khảo (" + host.trip.days() + "N · " + host.trip.people() + " người): "
                + host.money(autoEst.total()) + " (~" + host.money(autoEst.perPerson()) + "/người)", 12, MainActivity.BLUE, false);
        ProgressBar progress = new ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(limit > 0 && total > limit ? MainActivity.RED : MainActivity.BLUE));
        progress.setProgress(limit == 0 ? 0 : Math.min(100, pct));
        budget.addView(progress);
        host.chipRow(new String[]{"+ Thêm khoản chi", "Xem công nợ"}, 0, index -> {
            if (index == 0) editExpense(null);
            else showSettlement();
        }, false);

        if (total > 0) {
            host.gap(host.content, 6);
            LinearLayout breakdown = host.card(host.content, MainActivity.WHITE);
            host.line(breakdown, "Phân bổ theo danh mục", 16, MainActivity.NAVY, true);
            host.gap(breakdown, 8);
            for (int i = 0; i < MainActivity.EXPENSE_CATEGORIES.length; i++) {
                if (catTotals[i] <= 0) continue;
                int catPct = (int) Math.round(catTotals[i] * 100.0 / total);
                LinearLayout catHead = host.row();
                catHead.setGravity(Gravity.CENTER_VERTICAL);
                TextView catName = host.line(catHead, expenseCategoryEmoji(MainActivity.EXPENSE_CATEGORIES[i]) + " " + MainActivity.EXPENSE_CATEGORIES[i], 13, MainActivity.NAVY, true);
                catName.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                host.line(catHead, host.money(catTotals[i]) + " (" + catPct + "%)", 12, MainActivity.MUTED, true);
                breakdown.addView(catHead);
                ProgressBar bar = new ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
                bar.setProgressTintList(ColorStateList.valueOf(MainActivity.EXPENSE_CAT_COLORS[i]));
                bar.setProgress(Math.max(4, catPct));
                breakdown.addView(bar, new LinearLayout.LayoutParams(-1, host.dp(10)));
                host.gap(breakdown, 4);
            }
        }

        host.gap(host.content, 12);
        String[] filterLabels = new String[MainActivity.EXPENSE_CATEGORIES.length + 1];
        filterLabels[0] = "Tất cả";
        System.arraycopy(MainActivity.EXPENSE_CATEGORIES, 0, filterLabels, 1, MainActivity.EXPENSE_CATEGORIES.length);
        int activeFilterIdx = Math.max(0, java.util.Arrays.asList(filterLabels).indexOf(expenseFilter));
        host.chipRow(filterLabels, activeFilterIdx, idx -> {
            expenseFilter = filterLabels[idx];
            host.showTab(MainActivity.TRIPS);
        }, true);
        host.gap(host.content, 10);

        List<MainActivity.Expense> visible = new ArrayList<>();
        for (MainActivity.Expense item : expenses) {
            if ("Tất cả".equals(expenseFilter) || item.category().equals(expenseFilter)) visible.add(item);
        }
        host.line(host.content, "Khoản chi  ·  " + visible.size() + ("Tất cả".equals(expenseFilter) ? "" : " (" + expenseFilter + ")"), 18, MainActivity.NAVY, true);
        host.gap(host.content, 8);
        if (visible.isEmpty()) {
            host.line(host.card(host.content, MainActivity.WHITE), expenses.isEmpty()
                    ? "Chưa có khoản chi nào. Bấm + Thêm khoản chi để bắt đầu."
                    : "Chưa có khoản chi thuộc mục " + expenseFilter + ".", 14, MainActivity.MUTED, false);
        }
        for (MainActivity.Expense item : visible) {
            LinearLayout entry = host.card(host.content, MainActivity.WHITE);
            LinearLayout top = host.row();
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView titleView = host.line(top, item.name(), 16, MainActivity.NAVY, true);
            titleView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView amountView = new TextView(host);
            amountView.setText(host.money(item.amount()));
            amountView.setTextSize(15);
            amountView.setTextColor(MainActivity.BLUE);
            amountView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            amountView.setPadding(host.dp(8), 0, 0, 0);
            top.addView(amountView);
            entry.addView(top);
            String catBadge = expenseCategoryEmoji(item.category()) + " " + item.category();
            host.line(entry, catBadge + "  ·  " + people[item.payer()] + " đã trả  ·  Chia "
                    + Integer.bitCount(item.participants()) + " người", 12, MainActivity.MUTED, false);
            entry.setFocusable(true);
            entry.setOnClickListener(view -> editExpense(item));
        }
    }

    private static int expenseCategoryIndex(String category) {
        if (category != null) {
            for (int i = 0; i < MainActivity.EXPENSE_CATEGORIES.length; i++) {
                if (MainActivity.EXPENSE_CATEGORIES[i].equalsIgnoreCase(category)) return i;
            }
        }
        return MainActivity.EXPENSE_CATEGORIES.length - 1;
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
        return host.trip.id().isEmpty() ? "expenses" : "expenses:" + host.trip.id();
    }

    private String[] people() { return host.people(); }

    private void seedSampleExpensesIfNeeded(int all) {
        if (!host.trip.id().isEmpty() || host.storage.getBoolean("sampleExpensesSeeded", false)) return;
        try {
            List<MemberDirectory.Member> members = host.tripMembers(host.trip);
            JSONArray existing = host.savedArray(expenseKey());
            JSONArray merged = new JSONArray();
            merged.put(new JSONObject().put("name", "Thuê xe 3 ngày").put("payer", 3).put("amount", 2_100_000).put("participants", all).put("category", "Di chuyển"));
            merged.put(new JSONObject().put("name", "Ăn tối dê núi").put("payer", 0).put("amount", 1_250_000).put("participants", all).put("category", "Ăn uống"));
            merged.put(new JSONObject().put("name", "Homestay 2 đêm").put("payer", 1).put("amount", 3_200_000).put("participants", all).put("category", "Chỗ ở"));
            for (int i = 0; i < existing.length(); i++) merged.put(existing.get(i));
            MemberDirectory.migrateLegacyExpenses(merged, members);
            host.tripRepository.saveExpenses("", merged);
            if (host.writeArray(expenseKey(), merged)) host.storage.edit().putBoolean("sampleExpensesSeeded", true).apply();
        } catch (JSONException ignored) {
            // Keep existing array if seeding fails.
        }
    }

    private void loadExpenses() {
        expenses.clear();
        List<MemberDirectory.Member> members = host.tripMembers(host.trip);
        int peopleCount = Math.max(1, members.size());
        int all = peopleCount == 31 ? Integer.MAX_VALUE : (1 << peopleCount) - 1;
        seedSampleExpensesIfNeeded(all);
        List<TravelDb.ExpenseRow> dbRows = host.tripRepository.loadExpenses(host.trip.id());
        for (TravelDb.ExpenseRow row : dbRows) {
            int payer = MemberDirectory.resolvePayerIndex(row.payerId(), row.payer(), members);
            if (payer < 0 || payer >= peopleCount || row.amount() <= 0) continue;
            int participants = MemberDirectory.resolveParticipantsMask(row.participantIds(), row.participants(), members, payer);
            String cat = row.category().isEmpty() ? inferExpenseCategory(row.name()) : row.category();
            if (participants != 0) {
                expenses.add(0, new MainActivity.Expense(row.orderIndex(), row.name(), payer, row.amount(), participants, cat));
            }
        }
    }

    private void editExpense(MainActivity.Expense existing) {
        LinearLayout fields = host.column();
        fields.setPadding(host.dp(24), host.dp(8), host.dp(24), host.dp(8));
        ScrollView scroll = new ScrollView(host);
        scroll.addView(fields);
        EditText name = host.field(fields, "Tên khoản chi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
        EditText amount = host.field(fields, "Số tiền (₫)", InputType.TYPE_CLASS_NUMBER, 12);
        if (existing != null) {
            name.setText(existing.name());
            amount.setText(Long.toString(existing.amount()));
        }

        // Quick amount chips
        LinearLayout quickAmounts = host.row();
        long[] presets = {50_000, 100_000, 200_000, 500_000};
        String[] presetLabels = {"+50k", "+100k", "+200k", "+500k"};
        for (int i = 0; i < presets.length; i++) {
            long delta = presets[i];
            TextView qBtn = host.action(presetLabels[i], MainActivity.TINT, MainActivity.BLUE, () -> {
                String raw = amount.getText().toString().replaceAll("[^0-9]", "");
                long cur = raw.isEmpty() ? 0 : Long.parseLong(raw);
                amount.setText(Long.toString(cur + delta));
                amount.setSelection(amount.getText().length());
            });
            qBtn.setMinHeight(host.dp(34));
            qBtn.setTextSize(12);
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i < presets.length - 1) qlp.setMarginEnd(host.dp(4));
            quickAmounts.addView(qBtn, qlp);
        }
        fields.addView(quickAmounts);
        host.gap(fields, 10);

        host.line(fields, "Danh mục", 14, MainActivity.NAVY, true);
        Spinner catSpinner = new Spinner(host);
        String[] catLabels = new String[MainActivity.EXPENSE_CATEGORIES.length];
        for (int i = 0; i < MainActivity.EXPENSE_CATEGORIES.length; i++) {
            catLabels[i] = expenseCategoryEmoji(MainActivity.EXPENSE_CATEGORIES[i]) + "  " + MainActivity.EXPENSE_CATEGORIES[i];
        }
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item, catLabels);
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        catSpinner.setAdapter(catAdapter);
        catSpinner.setSelection(existing != null ? expenseCategoryIndex(existing.category()) : 0);
        fields.addView(catSpinner, new LinearLayout.LayoutParams(-1, host.dp(46)));
        host.gap(fields, 6);

        String[] names = people();
        host.line(fields, "Người đã trả", 14, MainActivity.NAVY, true);
        Spinner payer = new Spinner(host);
        ArrayAdapter<String> options = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item, names);
        options.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        payer.setAdapter(options);
        if (existing != null && existing.payer() < names.length) payer.setSelection(existing.payer());
        fields.addView(payer, new LinearLayout.LayoutParams(-1, host.dp(46)));
        host.line(fields, "Chia đều cho những người đã chọn", 13, MainActivity.MUTED, false);
        CheckBox[] participants = new CheckBox[names.length];
        for (int i = 0; i < names.length; i++) {
            participants[i] = new CheckBox(host);
            participants[i].setText(names[i]);
            participants[i].setChecked(existing == null || (existing.participants() & (1 << i)) != 0);
            fields.addView(participants[i]);
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(host)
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
                long value = host.positiveAmount(amount);
                if (value == 0) return;
                int selected = 0;
                for (int i = 0; i < participants.length; i++) if (participants[i].isChecked()) selected |= 1 << i;
                if (selected == 0) {
                    host.notifyUser("Chọn ít nhất một người để chia.");
                    return;
                }
                try {
                    List<MemberDirectory.Member> members = host.tripMembers(host.trip);
                    JSONArray saved = host.savedArray(expenseKey());
                    String chosenCat = MainActivity.EXPENSE_CATEGORIES[catSpinner.getSelectedItemPosition()];
                    int payerIdx = payer.getSelectedItemPosition();
                    String payerId = payerIdx >= 0 && payerIdx < members.size() ? members.get(payerIdx).id() : "";
                    List<String> participantIds = MemberDirectory.idsFromMask(selected, members);
                    JSONObject obj = new JSONObject().put("name", title).put("payer", payerIdx)
                            .put("payerId", payerId)
                            .put("amount", value).put("participants", selected)
                            .put("participantIds", new JSONArray(participantIds))
                            .put("category", chosenCat);
                    if (existing != null && existing.storageIndex() < saved.length()) saved.put(existing.storageIndex(), obj);
                    else saved.put(obj);
                    MemberDirectory.migrateLegacyExpenses(saved, members);
                    host.tripRepository.saveExpenses(host.trip.id(), saved);
                    if (!host.writeArray(expenseKey(), saved)) return;
                    host.enqueuePendingSync(host.trip, (existing == null ? "Thêm khoản chi: " : "Sửa khoản chi: ") + title);
                    dialog.dismiss();
                    host.showTab(MainActivity.TRIPS);
                } catch (JSONException error) {
                    host.notifyUser("Chưa lưu được khoản chi.");
                }
            });
            if (existing != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(MainActivity.RED);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> new AlertDialog.Builder(host)
                        .setTitle("Xóa khoản chi?")
                        .setMessage("Xóa \"" + existing.name() + "\" (" + host.money(existing.amount()) + ")?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) -> {
                            JSONArray saved = host.savedArray(expenseKey());
                            if (existing.storageIndex() < saved.length()) {
                                saved.remove(existing.storageIndex());
                                host.tripRepository.saveExpenses(host.trip.id(), saved);
                                if (host.writeArray(expenseKey(), saved)) {
                                    host.enqueuePendingSync(host.trip, "Xóa khoản chi: " + existing.name());
                                    dialog.dismiss();
                                    host.notifyUser("Đã xóa khoản chi.");
                                    host.showTab(MainActivity.TRIPS);
                                }
                            }
                        }).show());
            }
        });
        dialog.show();
    }

    private long shareOf(MainActivity.Expense expense, int person) {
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
        for (MainActivity.Expense item : expenses) {
            ledgerRows.add(new ExpenseSettlement.Expense(item.amount(), item.payer(), item.participants()));
        }
        ExpenseSettlement.Result settlement = ExpenseSettlement.calculate(people.length, ledgerRows);
        ExpenseSettlementDialog.show(host, host.trip.title(), people, settlement, host::money);
    }

}
