package vn.travelvn.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * BroadcastReceiver nhận báo thức từ AlarmManager và phục hồi nhắc lịch sau khi khởi động lại thiết bị.
 */
public final class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL_ID = "travel_vn_reminders";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_BODY = "body";
    static final String EXTRA_NOTIF_ID = "notif_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            TripReminder.restoreAllAfterBoot(context.getApplicationContext());
            return;
        }
        String title = intent.getStringExtra(EXTRA_TITLE);
        String body = intent.getStringExtra(EXTRA_BODY);
        int notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001);
        if (title == null || title.trim().isEmpty()) title = "Travel VN · Nhắc lịch chuyến đi";
        if (body == null || body.trim().isEmpty()) body = "Mở ứng dụng để kiểm tra lịch trình hôm nay.";
        showNotification(context, notifId, title, body);
    }

    static void showNotification(Context context, int id, String title, String body) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Nhắc lịch chuyến đi", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Thông báo nhắc ngày khởi hành, hành lý còn thiếu và giờ hoạt động.");
            manager.createNotificationChannel(channel);
        }
        Intent openIntent = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent contentIntent = PendingIntent.getActivity(context, id, openIntent, flags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(R.drawable.ic_travel)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        try {
            manager.notify(id, builder.build());
        } catch (SecurityException ignored) {
            // POST_NOTIFICATIONS permission not granted on Android 13+.
        }
    }
}
