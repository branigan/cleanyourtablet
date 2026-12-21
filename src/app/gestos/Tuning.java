package app.gestos;

import android.content.Context;
import android.content.SharedPreferences;

/** The values the settings screen lets the user change, read by the service at use time. */
final class Tuning {
    record Item(String key, int label, String unit, int min, int max, int step, int def) {}

    static final Item STRIP = new Item("strip_dp", R.string.tune_strip, "dp", 10, 40, 1, 18);
    static final Item SWIPE = new Item("swipe_dp", R.string.tune_swipe, "dp", 20, 120, 5, 40);
    static final Item HOLD = new Item("hold_ms", R.string.tune_hold, "ms", 50, 600, 10, 100);
    static final Item SESSION = new Item("session_ms", R.string.tune_session, "ms", 1000, 6000, 250, 3000);
    static final Item SLIDE = new Item("slide_ms", R.string.tune_slide, "ms", 100, 600, 10, 250);
    static final Item[] ALL = {STRIP, SWIPE, HOLD, SESSION, SLIDE};

    private Tuning() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int get(Context c, Item i) {
        return Math.max(i.min(), Math.min(i.max(), prefs(c).getInt(i.key(), i.def())));
    }
}
