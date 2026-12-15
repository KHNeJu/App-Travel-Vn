package vn.travelvn.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.function.Consumer;

/**
 * Định vị GPS / mạng thuần Android SDK (LocationManager) không cần Google Play Services.
 */
final class LocationHelper {

    static boolean hasPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static PlaceIndex.Coords lastKnown(Context context) {
        if (!hasPermission(context)) return null;
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        Location best = null;
        List<String> providers = lm.getProviders(true);
        for (String provider : providers) {
            try {
                Location loc = lm.getLastKnownLocation(provider);
                if (loc == null) continue;
                if (best == null || loc.getTime() > best.getTime()
                        || (loc.getAccuracy() < best.getAccuracy() && loc.getTime() >= best.getTime() - 120_000L)) {
                    best = loc;
                }
            } catch (SecurityException ignored) {}
        }
        return best == null ? null : new PlaceIndex.Coords(best.getLatitude(), best.getLongitude());
    }

    static void requestSingleFix(Context context, Consumer<PlaceIndex.Coords> onResult) {
        if (!hasPermission(context)) {
            onResult.accept(null);
            return;
        }
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            onResult.accept(null);
            return;
        }
        PlaceIndex.Coords cached = lastKnown(context);
        String provider = null;
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) provider = LocationManager.GPS_PROVIDER;
        else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) provider = LocationManager.NETWORK_PROVIDER;

        if (provider == null) {
            onResult.accept(cached);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                lm.getCurrentLocation(provider, null, context.getMainExecutor(), loc -> {
                    if (loc != null) onResult.accept(new PlaceIndex.Coords(loc.getLatitude(), loc.getLongitude()));
                    else onResult.accept(cached);
                });
                return;
            } catch (SecurityException | IllegalArgumentException ignored) {
                onResult.accept(cached);
                return;
            }
        }

        final boolean[] delivered = {false};
        Handler main = new Handler(Looper.getMainLooper());
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (delivered[0]) return;
                delivered[0] = true;
                try { lm.removeUpdates(this); } catch (SecurityException ignored) {}
                onResult.accept(new PlaceIndex.Coords(location.getLatitude(), location.getLongitude()));
            }
        };
        try {
            lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
            main.postDelayed(() -> {
                if (delivered[0]) return;
                delivered[0] = true;
                try { lm.removeUpdates(listener); } catch (SecurityException ignored) {}
                onResult.accept(cached);
            }, 6000);
        } catch (SecurityException | IllegalArgumentException ignored) {
            onResult.accept(cached);
        }
    }

    private LocationHelper() {}
}
