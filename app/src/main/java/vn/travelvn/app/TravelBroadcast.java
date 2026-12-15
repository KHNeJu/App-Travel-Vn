package vn.travelvn.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

public final class TravelBroadcast {
    public static final String ACTION_TRIP_UPDATED = "vn.travelvn.app.ACTION_TRIP_UPDATED";
    public static final String ACTION_LOCATION_UPDATED = "vn.travelvn.app.ACTION_LOCATION_UPDATED";
    public static final String ACTION_NETWORK_CHANGED = "vn.travelvn.app.ACTION_NETWORK_CHANGED";

    public static void sendTripUpdated(Context context, String tripId) {
        if (context == null) return;
        Intent intent = new Intent(ACTION_TRIP_UPDATED);
        intent.setPackage(context.getPackageName());
        if (tripId != null) intent.putExtra("tripId", tripId);
        context.sendBroadcast(intent);
    }

    public static void sendLocationUpdated(Context context, double lat, double lon) {
        if (context == null) return;
        Intent intent = new Intent(ACTION_LOCATION_UPDATED);
        intent.setPackage(context.getPackageName());
        intent.putExtra("lat", lat);
        intent.putExtra("lon", lon);
        context.sendBroadcast(intent);
    }

    public static void sendNetworkChanged(Context context, boolean connected) {
        if (context == null) return;
        Intent intent = new Intent(ACTION_NETWORK_CHANGED);
        intent.setPackage(context.getPackageName());
        intent.putExtra("connected", connected);
        context.sendBroadcast(intent);
    }

    public static void register(Context context, BroadcastReceiver receiver, String... actions) {
        if (context == null || receiver == null || actions == null || actions.length == 0) return;
        IntentFilter filter = new IntentFilter();
        for (String action : actions) filter.addAction(action);
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            context.registerReceiver(receiver, filter);
        }
    }

    public static void unregister(Context context, BroadcastReceiver receiver) {
        if (context == null || receiver == null) return;
        try {
            context.unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // Receiver was not registered.
        }
    }

    private TravelBroadcast() {}
}
