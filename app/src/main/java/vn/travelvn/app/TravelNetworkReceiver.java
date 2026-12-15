package vn.travelvn.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.widget.Toast;

public class TravelNetworkReceiver extends BroadcastReceiver {
    public interface Listener {
        void onNetworkStatusChanged(boolean connected);
        void onTripEventReceived(String action, Intent intent);
    }

    private final Listener listener;

    public TravelNetworkReceiver() {
        this(null);
    }

    public TravelNetworkReceiver(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();

        if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
            boolean connected = isConnected(context);
            if (listener != null) {
                listener.onNetworkStatusChanged(connected);
            } else {
                String message = connected ? "🟢 Đã kết nối mạng. Travel VN sẵn sàng."
                        : "🌐 Đã ngắt kết nối mạng. Ứng dụng chuyển sang chế độ ngoại tuyến.";
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        } else if (Intent.ACTION_BATTERY_LOW.equals(action)) {
            Toast.makeText(context, "🔋 Thiết bị pin yếu! Travel VN tối ưu hóa tiêu thụ pin cho chuyến đi.", Toast.LENGTH_LONG).show();
        } else if (TravelBroadcast.ACTION_TRIP_UPDATED.equals(action)
                || TravelBroadcast.ACTION_LOCATION_UPDATED.equals(action)
                || TravelBroadcast.ACTION_NETWORK_CHANGED.equals(action)) {
            if (listener != null) {
                listener.onTripEventReceived(action, intent);
            }
        }
    }

    @SuppressWarnings("deprecation")
    public static boolean isConnected(Context context) {
        if (context == null) return false;
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo active = cm.getActiveNetworkInfo();
        return active != null && active.isConnected();
    }
}
