package vn.travelvn.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Lên lịch và hủy thông báo nhắc chuyến đi bằng AlarmManager.
 */
final class TripReminder {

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
