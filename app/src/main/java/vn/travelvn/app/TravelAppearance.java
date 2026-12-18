package vn.travelvn.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

final class TravelAppearance {
    private static final String PREFS = "travel-vn";
    private static final String MODE_KEY = "appearance_mode";
    private static final String SYSTEM = "system";
    private static final String LIGHT = "light";
    private static final String DARK = "dark";

    static void applyTheme(Activity activity) {
        activity.setTheme(isDark(activity) ? R.style.AppTheme_Dark : R.style.AppTheme);
    }

    static int warmTint(Context context) {
        return isDark(context) ? 0xFF2D251E : 0xFFFFF0E4;
    }

    static int greenTint(Context context) {
        return isDark(context) ? 0xFF1A3329 : 0xFFE7F6EC;
    }

    static boolean isDark(Context context) {
        String mode = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MODE_KEY, SYSTEM);
        if (DARK.equals(mode)) return true;
        if (LIGHT.equals(mode)) return false;
        int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    static String mode(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MODE_KEY, SYSTEM);
    }

    static String label(Context context) {
        return switch (mode(context)) {
            case LIGHT -> "Sáng";
            case DARK -> "Tối";
            default -> "Theo thiết bị";
        };
    }

    static void setMode(Context context, String mode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MODE_KEY,
                LIGHT.equals(mode) || DARK.equals(mode) ? mode : SYSTEM).apply();
    }

    /** Applies the app palette before each manually composed screen is built. */
    static void apply(Context context) {
        applyPalette(isDark(context));
    }

    static void applyPalette(boolean dark) {
        MainActivity.BLUE = dark ? 0xFF82AFFF : 0xFF265FC4;
        MainActivity.NAVY = dark ? 0xFFE5ECF5 : 0xFF102746;
        MainActivity.MUTED = dark ? 0xFFADB9C9 : 0xFF52647E;
        MainActivity.PAGE = dark ? 0xFF111821 : 0xFFF3F8FC;
        MainActivity.TINT = dark ? 0xFF253449 : 0xFFEAF1FF;
        MainActivity.BORDER = dark ? 0xFF344252 : 0xFFE8EDF5;
        MainActivity.WHITE = dark ? 0xFF1B2633 : 0xFFFFFFFF;
        MainActivity.GREEN = dark ? 0xFF70D6A8 : 0xFF086644;
        MainActivity.RED = dark ? 0xFFFF8E8E : 0xFFAA3030;

        RouteActivity.BLUE = MainActivity.BLUE;
        RouteActivity.INK = MainActivity.NAVY;
        RouteActivity.MUTED = MainActivity.MUTED;
        RouteActivity.PALE = MainActivity.TINT;
        RouteActivity.PAGE = MainActivity.PAGE;
        RouteActivity.BORDER = MainActivity.BORDER;
        RouteActivity.WHITE = MainActivity.WHITE;

        TravelScreen.INK = dark ? 0xFFE5ECF5 : 0xFF102447;
        TravelScreen.BLUE = dark ? 0xFF82AFFF : 0xFF245AC3;
        TravelScreen.PAGE = dark ? 0xFF111821 : 0xFFF4F7FD;
        TravelScreen.PALE = dark ? 0xFF253449 : 0xFFE8F0FF;
        TravelScreen.WHITE = dark ? 0xFF1B2633 : 0xFFFFFFFF;
        TravelScreen.MUTED = dark ? 0xFFADB9C9 : 0xFF52647D;
    }

    private TravelAppearance() {}
}
