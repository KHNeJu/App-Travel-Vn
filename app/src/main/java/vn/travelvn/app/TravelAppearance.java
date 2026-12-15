package vn.travelvn.app;

import android.content.Context;
import android.content.res.Configuration;

final class TravelAppearance {
    static boolean isDark(Context context) {
        int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    private TravelAppearance() {}
}
