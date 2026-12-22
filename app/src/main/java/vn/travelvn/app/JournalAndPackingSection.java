package vn.travelvn.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputFilter;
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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.util.AtomicFile;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Packing, trip documents, journal entries and attached journal photos. */
final class JournalAndPackingSection {
    private final MainActivity host;
    private View activeJournalEditor;

    JournalAndPackingSection(MainActivity host) { this.host = host; }

    List<MainActivity.PackingItem> loadPacking(MainActivity.Trip item) {
        String key = "packing_items:" + item.id();
        List<MainActivity.PackingItem> result = new ArrayList<>();
        if (host.storage.contains(key)) {
            JSONArray saved = host.savedArray(key);
            for (int i = 0; i < saved.length(); i++) {
                JSONObject obj = saved.optJSONObject(i);
                if (obj == null) continue;
                String name = obj.optString("name").trim();
                if (!name.isEmpty()) result.add(new MainActivity.PackingItem(name, obj.optBoolean("checked")));
            }
            return result;
        }
        int mask = host.storage.getInt("packing:" + item.id(), 0);
        for (int i = 0; i < MainActivity.PACKING.length; i++) {
            result.add(new MainActivity.PackingItem(MainActivity.PACKING[i], (mask & (1 << i)) != 0));
        }
        return result;
    }

    boolean savePacking(MainActivity.Trip item, List<MainActivity.PackingItem> items) {
        try {
            JSONArray array = new JSONArray();
            for (MainActivity.PackingItem entry : items) {
                array.put(new JSONObject().put("name", entry.name()).put("checked", entry.checked()));
            }
            return host.writeArray("packing_items:" + item.id(), array);
        } catch (JSONException error) {
            host.notifyUser("Chưa lưu được danh sách hành lý.");
            return false;
        }
    }

    int packedCount(MainActivity.Trip item) {
        int count = 0;
        for (MainActivity.PackingItem entry : loadPacking(item)) if (entry.checked()) count++;
        return count;
    }

    int packingTotal(MainActivity.Trip item) {
        return loadPacking(item).size();
    }

    void packing(MainActivity.Trip item) { showPacking(item, false); }

    void packingPage(MainActivity.Trip item) { showPacking(item, true); }

    private void showPacking(MainActivity.Trip item, boolean inline) {
        List<MainActivity.PackingItem> items = loadPacking(item);
        LinearLayout container = host.column();
        container.setPadding(host.dp(18), host.dp(8), host.dp(18), host.dp(4));

        // Live progress header
        TextView progressLabel = host.line(container, "", 13, MainActivity.NAVY, true);
        ProgressBar progressBar = new ProgressBar(host, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setProgressTintList(ColorStateList.valueOf(MainActivity.GREEN));
        container.addView(progressBar, new LinearLayout.LayoutParams(-1, host.dp(10)));
        host.gap(container, 8);

        LinearLayout addBar = host.row();
        addBar.setGravity(Gravity.CENTER_VERTICAL);
        EditText input = new EditText(host);
        input.setHint("Thêm món hành lý...");
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        GradientDrawable box = host.rounded(MainActivity.WHITE, 16);
        box.setStroke(host.dp(1), MainActivity.BORDER);
        input.setBackground(box);
        input.setMinHeight(host.dp(44));
        input.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        addBar.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        TextView addBtn = host.action("+ Thêm", MainActivity.BLUE, MainActivity.WHITE, () -> {});
        addBtn.setMinHeight(host.dp(44));
        addBtn.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-2, -2);
        addParams.setMarginStart(host.dp(8));
        addBar.addView(addBtn, addParams);
        container.addView(addBar);
        host.gap(container, 8);

        // Quick smart presets
        host.line(container, "Thêm nhanh theo chuyến đi", 11, MainActivity.MUTED, true);
        host.gap(container, 4);
        HorizontalScrollView presetStrip = new HorizontalScrollView(host);
        presetStrip.setHorizontalScrollBarEnabled(false);
        LinearLayout presetRow = host.row();
        presetStrip.addView(presetRow);
        container.addView(presetStrip);
        host.gap(container, 8);

        LinearLayout listLayout = host.column();
        if (inline) {
            // Let the trip page's parent ScrollView own vertical scrolling for the full packing tab.
            container.addView(listLayout);
        } else {
            ScrollView scroll = new ScrollView(host);
            scroll.addView(listLayout);
            container.addView(scroll, new LinearLayout.LayoutParams(-1, host.dp(250)));
        }

        Runnable updateProgress = () -> {
            int done = 0;
            for (MainActivity.PackingItem p : items) if (p.checked()) done++;
            int pct = items.isEmpty() ? 0 : (int) Math.round(done * 100.0 / items.size());
            progressLabel.setText("Đã chuẩn bị " + done + "/" + items.size() + " món (" + pct + "%)");
            progressBar.setProgress(pct);
        };

        final Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            updateProgress.run();
            listLayout.removeAllViews();
            if (items.isEmpty()) {
                host.line(listLayout, "Chưa có món hành lý nào. Thêm ở ô bên trên hoặc chọn bộ gợi ý.", 14, MainActivity.MUTED, false);
                return;
            }
            for (int i = 0; i < items.size(); i++) {
                int idx = i;
                MainActivity.PackingItem entry = items.get(i);
                LinearLayout rowView = host.row();
                rowView.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox check = new CheckBox(host);
                check.setText(entry.name());
                check.setTextColor(entry.checked() ? MainActivity.MUTED : MainActivity.NAVY);
                check.setChecked(entry.checked());
                if (entry.checked()) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                check.setMinHeight(host.dp(44));
                check.setOnCheckedChangeListener((btn, checked) -> {
                    items.set(idx, new MainActivity.PackingItem(entry.name(), checked));
                    savePacking(item, items);
                    check.setTextColor(checked ? MainActivity.MUTED : MainActivity.NAVY);
                    if (checked) check.setPaintFlags(check.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    else check.setPaintFlags(check.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    updateProgress.run();
                });
                rowView.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
                TextView removeBtn = host.action("×", MainActivity.WHITE, MainActivity.RED, () -> {
                    items.remove(idx);
                    savePacking(item, items);
                    renderRef[0].run();
                });
                removeBtn.setTextSize(18);
                removeBtn.setContentDescription("Xóa " + entry.name());
                rowView.addView(removeBtn, new LinearLayout.LayoutParams(host.dp(40), host.dp(40)));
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
            TextView chip = host.action(preset[0], MainActivity.TINT, MainActivity.BLUE, () -> {
                int addedCount = 0;
                for (int k = 1; k < preset.length; k++) {
                    String candidate = preset[k];
                    String folded = TravelCatalog.fold(candidate);
                    boolean exists = items.stream().anyMatch(p -> TravelCatalog.fold(p.name()).equals(folded));
                    if (!exists) {
                        items.add(new MainActivity.PackingItem(candidate, false));
                        addedCount++;
                    }
                }
                if (addedCount > 0 && savePacking(item, items)) {
                    renderRef[0].run();
                    host.notifyUser("Đã thêm " + addedCount + " món từ bộ " + preset[0] + ".");
                } else {
                    host.notifyUser("Các món trong bộ " + preset[0] + " đã có sẵn.");
                }
            });
            chip.setMinHeight(host.dp(34));
            chip.setTextSize(12);
            chip.setPadding(host.dp(10), host.dp(4), host.dp(10), host.dp(4));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.setMarginEnd(host.dp(6));
            presetRow.addView(chip, clp);
        }

        addBtn.setOnClickListener(view -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) { input.setError("Nhập tên món hành lý"); return; }
            items.add(new MainActivity.PackingItem(name, false));
            if (savePacking(item, items)) {
                input.setText("");
                renderRef[0].run();
            }
        });
        renderRef[0].run();

        if (inline) {
            host.line(host.content, "Hành lý · " + item.title(), 22, MainActivity.NAVY, true);
            host.line(host.content, "Đánh dấu món đã chuẩn bị hoặc thêm vật dụng riêng.", 14, MainActivity.MUTED, false);
            host.gap(host.content, 10);
            host.content.addView(container);
        } else {
            AlertDialog dialog = new AlertDialog.Builder(host).setTitle("Hành lý · " + item.title())
                    .setView(container).setPositiveButton("Xong", null).create();
            dialog.setOnDismissListener(d -> { if (!host.isFinishing() && !host.isDestroyed()) host.showTab(host.tab); });
            dialog.show();
        }
    }

    void documents(MainActivity.Trip item) { showDocuments(item, false); }

    void documentsPage(MainActivity.Trip item) { showDocuments(item, true); }

    private void showDocuments(MainActivity.Trip item, boolean inline) {
        String key = "docs:" + item.id();
        LinearLayout container = host.column();
        container.setPadding(host.dp(18), host.dp(8), host.dp(18), host.dp(4));
        ScrollView scroll = new ScrollView(host);
        LinearLayout listLayout = host.column();
        scroll.addView(listLayout);
        container.addView(scroll);

        final Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            listLayout.removeAllViews();
            JSONArray docs = host.savedArray(key);
            if (docs.length() == 0) {
                host.line(listLayout, "Lưu vé, xác nhận đặt phòng và tài liệu của chuyến đi.", 14, MainActivity.MUTED, false);
                return;
            }
            for (int i = 0; i < docs.length(); i++) {
                int idx = i;
                JSONObject doc = docs.optJSONObject(i);
                if (doc == null) continue;
                String docTitle = doc.optString("title", "Tài liệu");
                String docUri = doc.optString("uri");
                LinearLayout rowView = host.row();
                rowView.setGravity(Gravity.CENTER_VERTICAL);
                rowView.setPadding(host.dp(4), host.dp(2), host.dp(4), host.dp(2));
                TextView openBtn = host.action("📄  " + docTitle, MainActivity.PAGE, MainActivity.NAVY, () -> {
                    try {
                    host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(docUri))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (ActivityNotFoundException | SecurityException error) {
                        host.notifyUser("Không mở được tài liệu này.");
                    }
                });
                openBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                openBtn.setPadding(host.dp(12), host.dp(8), host.dp(8), host.dp(8));
                rowView.addView(openBtn, new LinearLayout.LayoutParams(0, -2, 1));
                TextView deleteBtn = host.action("×", MainActivity.WHITE, MainActivity.RED, () -> new AlertDialog.Builder(host)
                        .setTitle("Xóa tài liệu?")
                        .setMessage("Xóa \"" + docTitle + "\" khỏi chuyến đi này?")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa", (d, w) -> {
                            JSONArray current = host.savedArray(key);
                            if (idx < current.length()) {
                                current.remove(idx);
                                if (host.writeArray(key, current)) {
                                    host.notifyUser("Đã xóa tài liệu.");
                                    renderRef[0].run();
                                }
                            }
                        }).show());
                deleteBtn.setTextSize(18);
                deleteBtn.setContentDescription("Xóa " + docTitle);
                LinearLayout.LayoutParams delParams = new LinearLayout.LayoutParams(host.dp(44), host.dp(44));
                delParams.setMarginStart(host.dp(6));
                rowView.addView(deleteBtn, delParams);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                rowParams.bottomMargin = host.dp(6);
                listLayout.addView(rowView, rowParams);
            }
        };
        renderRef[0].run();

        if (inline) {
            host.line(host.content, "Tài liệu · " + item.title(), 22, MainActivity.NAVY, true);
            host.line(host.content, "Lưu vé, xác nhận đặt phòng và giấy tờ cần cho chuyến đi.", 14, MainActivity.MUTED, false);
            host.gap(host.content, 10);
            host.content.addView(container);
            host.content.addView(host.action("+ Thêm tài liệu", MainActivity.BLUE, MainActivity.WHITE,
                    () -> chooseDocument(key)));
        } else {
            new AlertDialog.Builder(host).setTitle("Tài liệu · " + item.title())
                    .setView(container)
                    .setNegativeButton("Đóng", null)
                    .setPositiveButton("Thêm tài liệu", (popup, which) -> chooseDocument(key)).show();
        }
    }

    private void chooseDocument(String key) {
        host.documentKey = key;
        try {
            host.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE), 8);
        } catch (ActivityNotFoundException error) {
            host.notifyUser("Thiết bị chưa có trình chọn tài liệu.");
        }
    }

    List<MainActivity.JournalEntry> loadJournal(String key) {
        JSONArray notes = host.savedArray(key);
        List<MainActivity.JournalEntry> entries = new ArrayList<>();
        for (int i = 0; i < notes.length(); i++) {
            JSONObject obj = notes.optJSONObject(i);
            if (obj != null) {
                String text = obj.optString("text").trim();
                String photo = obj.optString("photo").trim();
                if (!text.isEmpty() || !photo.isEmpty()) {
                    entries.add(new MainActivity.JournalEntry(i, text, obj.optLong("at"), photo));
                }
            } else {
                String text = notes.optString(i).trim();
                if (!text.isEmpty()) entries.add(new MainActivity.JournalEntry(i, text, 0, ""));
            }
        }
        return entries;
    }

    private File journalPhotoFile(String filename) {
        if (filename == null || !filename.matches("journal-[A-Za-z0-9-]+\\.jpg")) return null;
        return new File(host.getFilesDir(), filename);
    }

    void deleteJournalPhoto(String filename) {
        File file = journalPhotoFile(filename);
        if (file != null && file.isFile()) {
            file.delete();
            MainActivity.JOURNAL_PHOTOS.remove(filename);
        }
    }

    private void bindJournalPhoto(ImageView view, String filename) {
        File file = journalPhotoFile(filename);
        if (file == null || !file.isFile()) return;
        Bitmap cached = MainActivity.JOURNAL_PHOTOS.get(filename);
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
            MainActivity.JOURNAL_PHOTOS.put(filename, decoded);
            host.runOnUiThread(() -> {
                if (!host.isFinishing() && !host.isDestroyed()) view.setImageBitmap(decoded);
            });
        }, "travel-journal-photo").start();
    }

    private void openPhotoPreview(String filename) {
        File file = journalPhotoFile(filename);
        if (file == null || !file.isFile()) return;
        Dialog dialog = new Dialog(host, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame = new FrameLayout(host);
        frame.setBackgroundColor(0xFF0A1424);
        ImageView preview = new ImageView(host);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bindJournalPhoto(preview, filename);
        frame.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        TextView close = host.action("×", 0x99102746, MainActivity.WHITE, dialog::dismiss);
        close.setTextSize(24);
        close.setContentDescription("Đóng ảnh");
        FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(host.dp(48), host.dp(48), Gravity.TOP | Gravity.END);
        pos.setMargins(0, host.dp(24), host.dp(16), 0);
        frame.addView(close, pos);
        dialog.setContentView(frame);
        dialog.show();
    }

    void showJournal() {
        activeJournalEditor = null;
        String key = "journal:" + host.trip.id();
        List<MainActivity.JournalEntry> entries = loadJournal(key);
        host.line(host.content, "Nhật ký chuyến đi", 19, MainActivity.NAVY, true);
        host.gap(host.content, 8);
        if (entries.isEmpty()) host.line(host.card(host.content, MainActivity.WHITE), "Ghi lại kỷ niệm đầu tiên của bạn (có thể đính kèm ảnh).", 14, MainActivity.MUTED, false);
        for (int i = entries.size() - 1; i >= 0; i--) {
            MainActivity.JournalEntry entry = entries.get(i);
            LinearLayout noteCard = host.card(host.content, MainActivity.WHITE);
            LinearLayout metaRow = host.row();
            metaRow.setGravity(Gravity.CENTER_VERTICAL);
            String stamp = entry.at() > 0 ? host.dateText(entry.at(), "dd/MM/yyyy · HH:mm") : "Ghi chép";
            TextView dateLabel = host.line(metaRow, stamp, 12, MainActivity.BLUE, true);
            dateLabel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView hint = new TextView(host);
            hint.setText("Sửa / Xóa ›");
            hint.setTextSize(12);
            hint.setTextColor(MainActivity.MUTED);
            metaRow.addView(hint);
            noteCard.addView(metaRow);
            if (!entry.text().isEmpty()) {
                host.gap(noteCard, 4);
                host.line(noteCard, entry.text(), 15, MainActivity.NAVY, false);
            }
            File photoFile = journalPhotoFile(entry.photo());
            if (photoFile != null && photoFile.isFile()) {
                host.gap(noteCard, 10);
                FrameLayout photoFrame = new FrameLayout(host);
                photoFrame.setBackground(host.rounded(MainActivity.TINT, 16));
                photoFrame.setClipToOutline(true);
                ImageView photoView = new ImageView(host);
                photoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                photoView.setContentDescription("Ảnh nhật ký");
                bindJournalPhoto(photoView, entry.photo());
                photoFrame.addView(photoView, new FrameLayout.LayoutParams(-1, -1));
                photoFrame.setOnClickListener(v -> openPhotoPreview(entry.photo()));
                noteCard.addView(photoFrame, new LinearLayout.LayoutParams(-1, host.dp(186)));
            }
            noteCard.setFocusable(true);
            noteCard.setOnClickListener(view -> editJournalNote(key, entry.storageIndex(), entry.text(), entry.photo(), ""));
        }
        host.content.addView(host.action("+  Viết nhật ký", MainActivity.TINT, MainActivity.BLUE, () -> editJournalNote(key, -1, "", "", "")));
    }

    private void editJournalNote(String key, int storageIndex, String initialText, String originalPhoto, String draftTempPhoto) {
        boolean editing = storageIndex >= 0;
        if (activeJournalEditor != null && activeJournalEditor.getParent() == host.content) {
            host.content.removeView(activeJournalEditor);
        }
        final String[] currentPhoto = {draftTempPhoto.isEmpty() ? originalPhoto : draftTempPhoto};
        final String[] tempPhoto = {draftTempPhoto};
        final boolean[] saved = {false};

        LinearLayout editor = host.card(host.content, MainActivity.WHITE);
        activeJournalEditor = editor;
        host.line(editor, editing ? "Chỉnh sửa nhật ký" : "Viết nhật ký", 18, MainActivity.NAVY, true);
        host.gap(editor, 8);
        EditText note = host.field(editor, "Kỷ niệm của bạn", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 500);
        note.setSingleLine(false);
        note.setMinLines(3);
        note.setGravity(Gravity.TOP | Gravity.START);
        if (initialText != null && !initialText.isEmpty()) note.setText(initialText);

        LinearLayout photoBox = host.column();
        editor.addView(photoBox);
        final Runnable[] renderPhotoBox = new Runnable[1];
        renderPhotoBox[0] = () -> {
            photoBox.removeAllViews();
            File photoFile = journalPhotoFile(currentPhoto[0]);
            if (photoFile != null && photoFile.isFile()) {
                FrameLayout previewWrap = new FrameLayout(host);
                previewWrap.setBackground(host.rounded(MainActivity.TINT, 14));
                previewWrap.setClipToOutline(true);
                ImageView preview = new ImageView(host);
                preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                bindJournalPhoto(preview, currentPhoto[0]);
                previewWrap.addView(preview, new FrameLayout.LayoutParams(-1, -1));
                photoBox.addView(previewWrap, new LinearLayout.LayoutParams(-1, host.dp(146)));
                host.gap(photoBox, 8);
            }
            LinearLayout controls = host.row();
            TextView pickBtn = host.action(photoFile != null && photoFile.isFile() ? "📷 Đổi ảnh" : "📷 Đính kèm ảnh",
                    MainActivity.TINT, MainActivity.BLUE, () -> {
                        host.pendingJournalKey = key;
                        host.pendingJournalIndex = storageIndex;
                        host.pendingJournalText = note.getText().toString();
                        host.pendingJournalPhoto = originalPhoto;
                        host.pendingJournalTempPhoto = tempPhoto[0];
                        try {
                            host.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT)
                                    .setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), MainActivity.JOURNAL_PHOTO_REQUEST);
                        } catch (ActivityNotFoundException error) {
                            host.notifyUser("Thiết bị chưa có trình chọn ảnh.");
                        }
                    });
            controls.addView(pickBtn, new LinearLayout.LayoutParams(0, -2, 1));
            if (photoFile != null && photoFile.isFile()) {
                TextView removePhotoBtn = host.action("Bỏ ảnh", MainActivity.WHITE, MainActivity.RED, () -> {
                    if (!tempPhoto[0].isEmpty() && tempPhoto[0].equals(currentPhoto[0])) {
                        deleteJournalPhoto(tempPhoto[0]);
                        tempPhoto[0] = "";
                    }
                    currentPhoto[0] = "";
                    renderPhotoBox[0].run();
                });
                LinearLayout.LayoutParams remParams = new LinearLayout.LayoutParams(-2, -2);
                remParams.setMarginStart(host.dp(8));
                controls.addView(removePhotoBtn, remParams);
            }
            photoBox.addView(controls);
        };
        renderPhotoBox[0].run();

        LinearLayout actions = host.row();
        TextView cancel = host.action("Hủy", MainActivity.WHITE, MainActivity.MUTED, () -> {
            if (!tempPhoto[0].isEmpty() && !saved[0]) deleteJournalPhoto(tempPhoto[0]);
            if (editor.getParent() == host.content) host.content.removeView(editor);
            activeJournalEditor = null;
        });
        actions.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1));
        TextView save = host.action("Lưu nhật ký", MainActivity.BLUE, MainActivity.WHITE, () -> {
                String text = note.getText().toString().trim();
                if (text.isEmpty() && currentPhoto[0].isEmpty()) {
                    note.setError("Nhập nội dung hoặc đính kèm ảnh");
                    return;
                }
                try {
                    JSONArray notes = host.savedArray(key);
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
                    if (!host.writeArray(key, notes)) return;
                    saved[0] = true;
                    if (!originalPhoto.isEmpty() && !originalPhoto.equals(currentPhoto[0])) {
                        deleteJournalPhoto(originalPhoto);
                    }
                    activeJournalEditor = null;
                    host.showTab(MainActivity.TRIPS);
                } catch (JSONException error) {
                    host.notifyUser("Chưa lưu được nhật ký.");
                }
        });
        actions.addView(save, new LinearLayout.LayoutParams(0, -2, 1));
        if (editing) {
            TextView delete = host.action("Xóa ghi chép", MainActivity.WHITE, MainActivity.RED, () ->
                    new AlertDialog.Builder(host).setTitle("Xóa ghi chép?")
                            .setMessage("Bạn có chắc muốn xóa ghi chép nhật ký này?")
                            .setNegativeButton("Hủy", null)
                            .setPositiveButton("Xóa", (d, w) -> {
                                JSONArray notes = host.savedArray(key);
                                if (storageIndex < notes.length()) {
                                    notes.remove(storageIndex);
                                    if (host.writeArray(key, notes)) {
                                        saved[0] = true;
                                        deleteJournalPhoto(originalPhoto);
                                        if (!tempPhoto[0].isEmpty()) deleteJournalPhoto(tempPhoto[0]);
                                        activeJournalEditor = null;
                                        host.notifyUser("Đã xóa ghi chép.");
                                        host.showTab(MainActivity.TRIPS);
                                    }
                                }
                            }).show());
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-1, -2);
            deleteParams.topMargin = host.dp(6);
            editor.addView(delete, deleteParams);
        }
        editor.addView(actions);
        note.requestFocus();
    }

    void handleJournalPhotoResult(int result, Intent data) {
        String key = host.pendingJournalKey;
        int idx = host.pendingJournalIndex;
        String text = host.pendingJournalText;
        String origPhoto = host.pendingJournalPhoto;
        String prevTemp = host.pendingJournalTempPhoto;
        host.pendingJournalKey = "";
        host.pendingJournalIndex = -1;
        host.pendingJournalText = "";
        host.pendingJournalPhoto = "";
        host.pendingJournalTempPhoto = "";
        if (key.isEmpty()) return;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) {
            editJournalNote(key, idx, text, origPhoto, prevTemp);
            return;
        }
        Uri uri = data.getData();
        host.notifyUser("Đang xử lý ảnh…");
        new Thread(() -> {
            String newFilename = "";
            try {
                BitmapFactory.Options info = new BitmapFactory.Options();
                info.inJustDecodeBounds = true;
                try (InputStream in = host.getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, info);
                }
                if (info.outWidth > 0 && info.outHeight > 0) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 1;
                    while (Math.max(info.outWidth, info.outHeight) / opts.inSampleSize > 1440) opts.inSampleSize *= 2;
                    Bitmap photo;
                    try (InputStream in = host.getContentResolver().openInputStream(uri)) {
                        photo = BitmapFactory.decodeStream(in, null, opts);
                    }
                    if (photo != null) {
                        String candidate = "journal-" + UUID.randomUUID() + ".jpg";
                        File outFile = new File(host.getFilesDir(), candidate);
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
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                if (finalPhoto.isEmpty()) {
                    host.notifyUser("Không đọc được ảnh đã chọn.");
                    editJournalNote(key, idx, text, origPhoto, prevTemp);
                } else {
                    if (!prevTemp.isEmpty()) deleteJournalPhoto(prevTemp);
                    editJournalNote(key, idx, text, origPhoto, finalPhoto);
                }
            });
        }, "travel-save-journal-photo").start();
    }

}
