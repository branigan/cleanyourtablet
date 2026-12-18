package app.gestos;

import java.util.ArrayList;
import java.util.List;

/** Pure gesture logic with no Android imports, so build.sh can test it on the Mac. */
public final class Gestures {
    public static final int NONE = 0, HOME = 1, PREV = 2, NEXT = 3, RECENTS = 4;

    private Gestures() {}

    /**
     * dx, dy: px from finger down to up (dy < 0 is upwards). min: shortest swipe that counts, in px.
     * stillMs: how long the finger rested before lifting. A swipe up that rested holdMs or more
     * opens recents instead of home.
     */
    public static int classify(float dx, float dy, float min, long stillMs, long holdMs) {
        float up = -dy, side = Math.abs(dx);
        if (up > min && up > side) return stillMs >= holdMs ? RECENTS : HOME;
        if (side > min && side > up) return dx > 0 ? PREV : NEXT;
        return NONE;
    }

    /**
     * Recently used apps, newest first. Swipes within sessionMs of each other walk a frozen
     * snapshot, so opening an app mid-session does not reshuffle the order under the finger.
     */
    public static final class History {
        public long sessionMs = 3000;
        static final int MAX = 15;

        private final List<String> live = new ArrayList<>();
        private List<String> snapshot = new ArrayList<>();
        private int idx;
        private long lastStep = Long.MIN_VALUE / 2;

        public void visit(String pkg) {
            live.remove(pkg);
            live.add(0, pkg);
            if (live.size() > MAX) live.remove(MAX);
        }

        /**
         * dir +1 goes to an older app, -1 to a newer one, wrapping around at both ends so either
         * swipe always goes somewhere. onHome: the launcher is in front, so the first step opens
         * the newest app rather than skipping it. Returns the package to open, or null when no
         * other app is remembered.
         */
        /** The history as stored on disk: one package per line, newest first. */
        public String saved() {
            return String.join("\n", live);
        }

        /** Loads what saved() returned, e.g. after a reboot. */
        public void restore(String saved) {
            String[] pkgs = saved.split("\n");
            for (int i = pkgs.length - 1; i >= 0; i--) { // oldest first, so the newest ends up on top
                if (!pkgs[i].isEmpty()) visit(pkgs[i]);
            }
        }

        /** Forgets an app, as when it is swiped away in recent apps. */
        public void remove(String pkg) {
            live.remove(pkg);
            snapshot.remove(pkg);
            idx = Math.min(idx, snapshot.size() - 1);
        }

        /** Every remembered app, newest first. */
        public List<String> apps() {
            return new ArrayList<>(live);
        }

        public String step(int dir, long now, boolean onHome) {
            if (now - lastStep > sessionMs) {
                snapshot = new ArrayList<>(live);
                idx = onHome ? -1 : 0;
            }
            lastStep = now;
            if (snapshot.isEmpty()) return null;
            int next = Math.floorMod(idx + dir, snapshot.size());
            if (next == idx) return null; // the only app, already in front
            idx = next;
            return snapshot.get(idx);
        }
    }
}
