package vn.travelvn.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * Xuất báo cáo lịch trình, hành lý & bảng chi tiêu/công nợ ra tệp PDF A4
 * dùng sẵn android.graphics.pdf.PdfDocument (không cần thư viện ngoài).
 */
final class TripPdfExporter {
    private static final int PAGE_W = 595; // A4 width in pt (72 dpi)
    private static final int PAGE_H = 842; // A4 height in pt
    private static final int MARGIN = 40;
    private static final int MAX_Y = PAGE_H - 48;

    record Section(String heading, List<String> lines) {}

    static void exportToUri(Context context, Uri uri, String title, String subtitle, List<Section> sections)
            throws IOException {
        PdfDocument doc = new PdfDocument();
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(0xFF102746);
        titlePaint.setTextSize(19);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subPaint.setColor(0xFF52647E);
        subPaint.setTextSize(11);

        Paint headingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headingPaint.setColor(0xFF265FC4);
        headingPaint.setTextSize(13);
        headingPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(0xFF1C2B3E);
        bodyPaint.setTextSize(11);

        Paint linePaint = new Paint();
        linePaint.setColor(0xFFDDE5F0);
        linePaint.setStrokeWidth(1f);

        int pageNum = 1;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
        Canvas canvas = page.getCanvas();
        float y = MARGIN + 10;

        canvas.drawText("TRAVEL VN · BÁO CÁO CHUYẾN ĐI", MARGIN, y, headingPaint);
        y += 22;
        canvas.drawText(title, MARGIN, y, titlePaint);
        y += 18;
        if (subtitle != null && !subtitle.isEmpty()) {
            canvas.drawText(subtitle, MARGIN, y, subPaint);
            y += 14;
        }
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint);
        y += 20;

        int maxChars = 76;
        for (Section sec : sections) {
            if (y > MAX_Y - 40) {
                doc.finishPage(page);
                pageNum++;
                page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                canvas = page.getCanvas();
                y = MARGIN + 10;
            }
            canvas.drawText(sec.heading(), MARGIN, y, headingPaint);
            y += 16;
            for (String raw : sec.lines()) {
                for (String wrapped : wrapLine(raw, maxChars)) {
                    if (y > MAX_Y) {
                        doc.finishPage(page);
                        pageNum++;
                        page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create());
                        canvas = page.getCanvas();
                        y = MARGIN + 10;
                    }
                    canvas.drawText(wrapped, MARGIN + 6, y, bodyPaint);
                    y += 15;
                }
            }
            y += 10;
        }
        doc.finishPage(page);

        try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Không mở được tệp đích.");
            doc.writeTo(out);
            out.flush();
        } finally {
            doc.close();
        }
    }

    private static List<String> wrapLine(String text, int maxChars) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String remaining = text.trim();
        while (remaining.length() > maxChars) {
            int split = remaining.lastIndexOf(' ', maxChars);
            if (split <= 10) split = maxChars;
            out.add(remaining.substring(0, split).trim());
            remaining = remaining.substring(split).trim();
        }
        if (!remaining.isEmpty()) out.add(remaining);
        return out;
    }

    private TripPdfExporter() {}
}
