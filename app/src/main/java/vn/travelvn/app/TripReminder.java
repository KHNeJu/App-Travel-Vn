package vn.travelvn.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.List;

/**
 * Lên lịch, lưu cấu hình vào SQLite, phục hồi sau khởi động lại (BOOT_COMPLETED),
 * cập nhật khi đổi ngày chuyến đi và hủy khi xóa chuyến.
 */
final class TripReminder {
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;
    private static final long NINE_HOURS_MS = 9L * 60 * 60 * 1000L;

    static boolean schedule(Context context, int requestCode, long triggerAtMs, String title, String body) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return false;
        Intent intent = new Intent(context, ReminderReceiver.class)
                .putExtra(ReminderReceiver.EXTRA_TITLE, title)
                .putExtra(ReminderReceiver.EXTRA_BODY, body)
                .putExtra(ReminderReceiver.EXTRA_NOTIF_ID, requestCode);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pending = PendingIntent.getBroadcast(context, requestCode, intent, flags);
        long safeTime = Math.max(System.currentTimeMillis() + 3_000L, triggerAtMs);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTime, pending);
        } else {
            alarm.set(AlarmManager.RTC_WAKEUP, safeTime, pending);
        }
        return true;
    }

    static boolean saveAndSchedule(Context context, String tripId, long triggerAtMs, String title, String body) {
        int code = codeForTrip(tripId);
        new TripRepository(context).saveReminder(new TravelDb.ReminderRow(tripId, code, triggerAtMs, title, body, true));
        return schedule(context, code, triggerAtMs, title, body);
    }

    static void cancelAndRemove(Context context, String tripId) {
        cancel(context, codeForTrip(tripId));
        new TripRepository(context).deleteReminder(tripId);
    }

    static void rescheduleOnDateChange(Context context, String tripId, String tripTitle,
                                       String destination, long newStartAt, int missingPack) {
        TripRepository repo = new TripRepository(context);
        TravelDb.ReminderRow existing = repo.loadReminder(tripId);
        if (existing == null || !existing.enabled()) return;
        if (newStartAt <= 0) {
            cancelAndRemove(context, tripId);
            return;
        }
        long triggerAt = computeDepartureTrigger(newStartAt, System.currentTimeMillis());
        String body = "Ngày mai khởi hành đi " + destination + "!"
                + (missingPack > 0 ? " Còn " + missingPack + " món hành lý chưa đánh dấu." : " Hành lý đã chuẩn bị đủ.");
        saveAndSchedule(context, tripId, triggerAt, "Sắp khởi hành · " + tripTitle, body);
    }

    static int restoreAllAfterBoot(Context context) {
        TripRepository repo = new TripRepository(context);
        List<TravelDb.ReminderRow> saved = repo.loadAllEnabledReminders();
        long now = System.currentTimeMillis();
        int restored = 0;
        for (TravelDb.ReminderRow row : saved) {
            if (row.triggerAt() <= now - 5 * 60_000L) {
                repo.deleteReminder(row.tripId());
                continue;
            }
            if (schedule(context, row.requestCode(), row.triggerAt(), row.title(), row.body())) {
                restored++;
            }
        }
        return restored;
    }

    /** Tính thời điểm nhắc 09:00 sáng ngày trước ngày khởi hành (an toàn khi gần giờ đi). */
    static long computeDepartureTrigger(long startAtMs, long nowMs) {
        if (startAtMs <= 0) return nowMs + 10_000L;
        long target = startAtMs - ONE_DAY_MS + NINE_HOURS_MS;
        return Math.max(nowMs + 10_000L, target);
    }

    static void cancel(Context context, int requestCode) {
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return;
        Intent intent = new Intent(context, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_NO_CREATE
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pending = PendingIntent.getBroadcast(context, requestCode, intent, flags);
        if (pending != null) {
            alarm.cancel(pending);
            pending.cancel();
        }
    }

    static int codeForTrip(String tripId) {
        return 2000 + Math.abs((tripId == null ? "sample" : tripId).hashCode() % 10_000);
    }

    private TripReminder() {}
}
