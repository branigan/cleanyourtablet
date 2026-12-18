import app.gestos.Gestures;
import app.gestos.Gestures.History;

/** Run by build.sh with java -ea before packaging; any failed assert stops the build. */
public class GesturesTest {
    public static void main(String[] args) {
        float min = 100;
        assert Gestures.classify(0, -150, min, 0, 100) == Gestures.HOME : "swipe up";
        assert Gestures.classify(40, -150, min, 0, 100) == Gestures.HOME : "slightly diagonal up";
        assert Gestures.classify(150, -20, min, 0, 100) == Gestures.PREV : "swipe right";
        assert Gestures.classify(-150, -20, min, 0, 100) == Gestures.NEXT : "swipe left";
        assert Gestures.classify(30, -30, min, 0, 100) == Gestures.NONE : "tap or short drag";
        assert Gestures.classify(0, 150, min, 0, 100) == Gestures.NONE : "swipe down";
        assert Gestures.classify(0, -150, min, 400, 100) == Gestures.RECENTS : "swipe up and hold";
        assert Gestures.classify(0, -150, min, 50, 100) == Gestures.HOME : "brief pause is still home";
        assert Gestures.classify(150, 0, min, 400, 100) == Gestures.PREV : "holding a side swipe still switches";
        assert Gestures.classify(150, 60, min, 0, 100) == Gestures.PREV : "sideways with a little drop";

        History h = new History();
        assert h.step(1, 0, false) == null : "empty history";
        h.visit("a");
        h.visit("b");
        h.visit("c"); // newest first: c, b, a; c is in front
        assert h.apps().equals(java.util.List.of("c", "b", "a")) : "recents list, newest first";

        assert "b".equals(h.step(1, 10_000, false)) : "right goes to previous app";
        h.visit("b"); // opening b must not reshuffle an ongoing session
        assert "a".equals(h.step(1, 10_500, false)) : "keep swiping goes further back";
        assert "c".equals(h.step(1, 11_000, false)) : "past the oldest wraps to the newest";
        assert "a".equals(h.step(-1, 11_500, false)) : "left comes back";

        // After a pause, a new session starts from the live order (b moved to front).
        assert "c".equals(h.step(1, 20_000, false)) : "toggle back to the last app";

        // A right-to-left swipe on its own wraps to the oldest app instead of doing nothing.
        assert "a".equals(h.step(-1, 30_000, false)) : "left from the newest wraps to the oldest";

        History one = new History();
        one.visit("s");
        assert one.step(1, 10_000, false) == null : "single app in front: nowhere to go";
        assert one.step(-1, 20_000, false) == null : "single app in front, other way";

        History closing = new History();
        closing.visit("a");
        closing.visit("b");
        closing.visit("c");
        closing.remove("b");
        assert closing.apps().equals(java.util.List.of("c", "a")) : "swiped-away app is forgotten";
        assert "a".equals(closing.step(1, 10_000, false)) : "side swipes skip a removed app";
        closing.remove("a");
        assert closing.step(1, 10_500, false) == null : "removing mid-session keeps the walk in range";

        History reloaded = new History();
        reloaded.restore(h.saved());
        assert reloaded.apps().equals(h.apps()) : "history survives a save and reload";
        History blank = new History();
        blank.restore("");
        assert blank.apps().isEmpty() : "nothing saved yet";

        // From the launcher the first right swipe opens the newest app.
        History quick = new History();
        quick.sessionMs = 500;
        quick.visit("a");
        quick.visit("b");
        quick.visit("c");
        assert "b".equals(quick.step(1, 10_000, false)) : "short session: first step";
        assert "b".equals(quick.step(1, 10_800, false)) : "short session: a new session restarts from the front";

        History fromHome = new History();
        fromHome.visit("x");
        fromHome.visit("y");
        assert "y".equals(fromHome.step(1, 10_000, true)) : "home: newest app first";

        History many = new History();
        for (int i = 0; i < 20; i++) many.visit("p" + i);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 30; i++) seen.add(many.step(1, 10_000 + i * 100L, false));
        assert seen.size() == 15 && !seen.contains("p4") && seen.contains("p5")
                : "history keeps only the 15 newest apps, got " + seen;

        System.out.println("GesturesTest OK");
    }
}
