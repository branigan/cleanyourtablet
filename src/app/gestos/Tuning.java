package app.gestos;

import android.content.Context;
import android.content.SharedPreferences;

/** The values the settings screen lets the user change, read by the service at use time. */
final class Tuning {
    record Item(String key, String label, String unit, int min, int max, int step, int def) {}

    static final Item STRIP = new Item("strip_dp", "Bottom strip height", "dp", 10, 40, 1, 18);
    static final Item SWIPE = new Item("swipe_dp", "Shortest swipe that counts", "dp", 20, 120, 5, 40);
    static final Item HOLD = new Item("hold_ms", "Rest before lifting to open recent apps", "ms", 50, 600, 10, 100);
    static final Item SESSION = new Item("session_ms", "Time to keep walking back through apps", "ms", 1000, 6000, 250, 3000);
    static final Item SLIDE = new Item("slide_ms", "App switch slide duration", "ms", 100, 600, 10, 250);
    static final Item[] ALL = {STRIP, SWIPE, HOLD, SESSION, SLIDE};

    private Tuning() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static int get(Context c, Item i) {
        return Math.max(i.min(), Math.min(i.max(), prefs(c).getInt(i.key(), i.def())));
    }
}
