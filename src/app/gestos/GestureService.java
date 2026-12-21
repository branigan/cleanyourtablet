package app.gestos;

import android.accessibilityservice.AccessibilityService;
import android.animation.LayoutTransition;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.hardware.HardwareBuffer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A thin strip along the bottom edge: swipe up for home, swipe up and hold for the recent apps,
 * sideways to switch apps, with a slide that follows the finger.
 * Replaces the Fire launcher's gestures so that launcher can stay disabled.
 */
public class GestureService extends AccessibilityService {
    private static final int GREY = 0xAA9E9E9E; // the pill: visible on light and dark apps alike
    private final Gestures.History history = new Gestures.History();
    private boolean onHome;
    private String front; // the app last in front (ignore while onHome)
    // Small screenshots of the remembered apps for the switcher, in memory only.
    private final Map<String, Bitmap> thumbs = new HashMap<>();
    private View strip, recents;
    private View slide; // screenshot of the app being left, until it starts sliding away
    private int slideDir;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;

    @Override
    protected void onServiceConnected() {
        // Kept on disk so a reboot or an update does not empty the app history.
        prefs = getSharedPreferences("history", MODE_PRIVATE);
        history.restore(prefs.getString("apps", ""));
        addStrip();
        Tuning.prefs(this).registerOnSharedPreferenceChangeListener(onTuning);

        // Hide the strip on the lock screen, or it would swallow the swipe-up to unlock.
        // USER_PRESENT does not reliably reach us on this tablet, so unlocking is detected in
        // onAccessibilityEvent instead; SCREEN_OFF only hides the strip early.
        registerReceiver(lockWatcher, new IntentFilter(Intent.ACTION_SCREEN_OFF),
                Context.RECEIVER_NOT_EXPORTED);
        syncWithLock();

        // A Fire OS update can switch the Amazon launcher back on; no app can switch it off
        // without adb, so tell the user. Checked now (covers reboots) and on every package change.
        IntentFilter pkgs = new IntentFilter(Intent.ACTION_PACKAGE_CHANGED);
        pkgs.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgs.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgs.addDataScheme("package");
        registerReceiver(launcherWatcher, pkgs, Context.RECEIVER_NOT_EXPORTED);
        checkAmazonLauncher();
    }

    private static final String AMAZON_LAUNCHER = "com.amazon.firelauncher";

    private final BroadcastReceiver launcherWatcher = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            Uri data = i.getData();
            if (data != null && AMAZON_LAUNCHER.equals(data.getSchemeSpecificPart())) checkAmazonLauncher();
        }
    };

    private void checkAmazonLauncher() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        int state;
        try {
            state = getPackageManager().getApplicationEnabledSetting(AMAZON_LAUNCHER);
        } catch (IllegalArgumentException notInstalled) {
            nm.cancel(1);
            return;
        }
        boolean off = state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                || state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        if (off) {
            nm.cancel(1);
            return;
        }
        nm.createNotificationChannel(new NotificationChannel("launcher", getString(R.string.launcher_channel),
                NotificationManager.IMPORTANCE_DEFAULT));
        String cmd = "adb shell pm disable-user --user " + Process.myUid() / 100000 + " " + AMAZON_LAUNCHER;
        Intent info = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", AMAZON_LAUNCHER, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        nm.notify(1, new Notification.Builder(this, "launcher")
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle(getString(R.string.launcher_title))
                .setContentText(getString(R.string.launcher_text))
                .setStyle(new Notification.BigTextStyle().bigText(
                        getString(R.string.launcher_long, cmd)))
                .setContentIntent(PendingIntent.getActivity(this, 0, info, PendingIntent.FLAG_IMMUTABLE))
                .build());
    }

    // Held in a field: SharedPreferences keeps listeners only weakly.
    private final SharedPreferences.OnSharedPreferenceChangeListener onTuning = (p, key) -> {
        if (strip == null) return;
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) strip.getLayoutParams();
        lp.height = (int) (Tuning.get(this, Tuning.STRIP) * getResources().getDisplayMetrics().density);
        getSystemService(WindowManager.class).updateViewLayout(strip, lp);
    };

    private final BroadcastReceiver lockWatcher = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            strip.setVisibility(View.GONE);
            hideRecents();
            endSlide();
        }
    };

    /**
     * The launcher in use right now. Not every package with a HOME activity: Settings has one
     * (the fallback home used while booting) and must still count as an ordinary app.
     */
    private String currentHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo r = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return r == null ? null : r.activityInfo.packageName;
    }

    private void syncWithLock() {
        boolean locked = getSystemService(KeyguardManager.class).isKeyguardLocked();
        strip.setVisibility(locked ? View.GONE : View.VISIBLE);
    }

    private void addStrip() {
        float d = getResources().getDisplayMetrics().density;

        FrameLayout bar = new FrameLayout(this);
        View pill = new View(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(GREY);
        shape.setCornerRadius(3 * d);
        pill.setBackground(shape);
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                (int) (110 * d), (int) (5 * d), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        pillLp.bottomMargin = (int) (3 * d); // low, to leave room above for it to grow
        bar.addView(pill, pillLp);
        // Grow upwards from its bottom edge, and sideways from its centre (once a pivot is set,
        // the other axis no longer defaults to the centre).
        pill.setPivotX(55 * d);
        pill.setPivotY(5 * d);

        int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        bar.setOnTouchListener(new View.OnTouchListener() {
            float x, y, restX, restY, dx, dy, min, tallest;
            long restSince, hold;

            // Feedback: the pill follows a side swipe, widens on a swipe up, and turns blue once
            // the finger has rested long enough that lifting it will open the recent apps.
            final Runnable holdReady = () -> {
                if (Gestures.classify(dx, dy, min, hold, hold) == Gestures.RECENTS) {
                    shape.setColor(0xFF2196F3); // blue reads on light and dark apps alike
                    pill.animate().scaleX(2.2f).scaleY(tallest).setDuration(120);
                }
            };

            void unready() {
                pill.removeCallbacks(holdReady);
                shape.setColor(GREY);
            }

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                // The window keeps receiving the gesture after the finger leaves the strip.
                float rx = e.getRawX(), ry = e.getRawY();
                dx = rx - x;
                dy = ry - y;
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    x = restX = rx;
                    y = restY = ry;
                    dx = dy = 0;
                    restSince = e.getEventTime();
                    min = Tuning.get(GestureService.this, Tuning.SWIPE) * d;
                    hold = Tuning.get(GestureService.this, Tuning.HOLD);
                    // Tallest the 5 dp pill can grow, 3 dp off the bottom, without being clipped.
                    tallest = Math.min(2.8f, (Tuning.get(GestureService.this, Tuning.STRIP) - 4) / 5f);
                    pill.animate().cancel();
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    if (Math.hypot(rx - restX, ry - restY) > slop) { // still moving: restart the rest
                        restX = rx;
                        restY = ry;
                        restSince = e.getEventTime();
                        unready();
                        pill.postDelayed(holdReady, hold);
                        pill.animate().cancel();
                        float up = Math.max(0, Math.min(1, -dy / (min * 3)));
                        float side = Math.min(1, Math.abs(dx) / (min * 3));
                        pill.setTranslationX(dx * 0.8f);
                        pill.setScaleX(1 + 0.8f * up + 0.3f * side);
                        pill.setScaleY(1 + (tallest - 1) * 0.6f * up);
                    }
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                        || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    unready();
                    pill.animate().translationX(0).scaleX(1).scaleY(1).setDuration(200);
                    if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                        act(Gestures.classify(dx, dy, min, e.getEventTime() - restSince, hold));
                    }
                }
                return true;
            }
        });

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, (int) (Tuning.get(this, Tuning.STRIP) * d),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM;
        lp.setFitInsetsTypes(0); // sit on the very edge, not above the system bar inset
        lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getSystemService(WindowManager.class).addView(bar, lp);
        strip = bar;
    }

    private void act(int gesture) {
        // Capture the app being left first: it becomes its picture in the switcher.
        if (gesture == Gestures.HOME) {
            capture((app, shot) -> {
                performGlobalAction(GLOBAL_ACTION_HOME);
                keepThumb(app, shot);
            });
        } else if (gesture == Gestures.RECENTS) {
            capture((app, shot) -> {
                keepThumb(app, shot); // first, so the card of the app being left is current
                showRecents();
            });
        } else if (gesture == Gestures.PREV || gesture == Gestures.NEXT) {
            int dir = gesture == Gestures.PREV ? 1 : -1;
            long now = SystemClock.uptimeMillis();
            String pkg;
            Intent open = null;
            history.sessionMs = Tuning.get(this, Tuning.SESSION);
            // Keep stepping past apps uninstalled since they were visited, instead of a dead swipe;
            // bounded, since the list wraps around.
            for (int i = 0; open == null && i < Gestures.History.MAX
                    && (pkg = history.step(dir, now, onHome)) != null; i++) {
                open = getPackageManager().getLaunchIntentForPackage(pkg);
            }
            if (open != null) switchTo(open, dir);
        }
    }

    /**
     * Opens an app with a slide in the finger's direction (dir +1: finger went left to right).
     * Android ignores custom animations between apps unless the caller is a system app, so the
     * slide is ours: a screenshot of the app being left covers the screen while the new app opens
     * without animation underneath, then slides off. The screenshot lives in memory only.
     */
    private void switchTo(Intent open, int dir) {
        endSlide();
        // Same intent as tapping the icon: brings the app's existing task back as it was.
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        capture((app, bmp) -> {
            if (bmp == null) {
                // e.g. a second capture within ~1/3 s, or a secure window: switch without the slide.
                startActivity(open);
                return;
            }
            ImageView cover = new ImageView(GestureService.this);
            cover.setImageBitmap(bmp);
            cover.setScaleType(ImageView.ScaleType.FIT_XY);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.setFitInsetsTypes(0);
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getSystemService(WindowManager.class).addView(cover, lp);
            cover.setTag(app); // its thumbnail is kept once the slide is over
            slide = cover;
            slideDir = dir;
            // Open the app only once the cover is on screen, or the app flashes in first; then
            // slide straight away rather than wait ~100-250 ms for the app's window event.
            cover.getViewTreeObserver().registerFrameCommitCallback(() -> {
                startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
                startSlide();
            });
        });
    }

    /**
     * Screenshots the display and hands it to then (null if Android refused), with the app it
     * shows (null for the launcher). The caller passes it on to keepThumb when done with it.
     */
    private void capture(BiConsumer<String, Bitmap> then) {
        String app = onHome ? null : front;
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult shot) {
                HardwareBuffer buf = shot.getHardwareBuffer();
                Bitmap bmp = Bitmap.wrapHardwareBuffer(buf, shot.getColorSpace());
                buf.close(); // the bitmap holds its own reference
                then.accept(app, bmp);
            }

            @Override
            public void onFailure(int error) {
                then.accept(app, null);
            }
        });
    }

    /**
     * Keeps a small copy of shot as app's picture for the switcher, then frees shot. The copy takes
     * ~20 ms, so callers run it after anything the user is waiting for.
     */
    private void keepThumb(String app, Bitmap shot) {
        if (shot == null) return;
        if (app != null) {
            // A third of the size, 2 bytes a pixel (no alpha needed): ~0.25 MB a picture instead of
            // ~4 MB, and the RAM here is tight. Smaller than 1/3 looks blurry on the ~340 px cards.
            Bitmap full = shot.copy(Bitmap.Config.RGB_565, false);
            thumbs.put(app, Bitmap.createScaledBitmap(full, full.getWidth() / 3, full.getHeight() / 3, true));
            full.recycle();
            thumbs.keySet().retainAll(history.apps()); // forget apps that fell out of the history
        }
        shot.recycle();
    }

    private void startSlide() {
        View cover = slide;
        if (cover == null) return;
        slide = null; // from here it removes itself when the slide ends
        cover.animate().translationX(slideDir * cover.getWidth())
                .setDuration(Tuning.get(this, Tuning.SLIDE))
                .setInterpolator(new DecelerateInterpolator()).withEndAction(() -> removeCover(cover));
    }

    private void endSlide() {
        if (slide != null) removeCover(slide);
        slide = null;
    }

    private void removeCover(View cover) {
        if (cover.isAttachedToWindow()) getSystemService(WindowManager.class).removeView(cover);
        keepThumb((String) cover.getTag(), ((BitmapDrawable) ((ImageView) cover).getDrawable()).getBitmap());
    }

    /**
     * Our own app switcher, since the system one lives in the disabled Fire launcher: a row of
     * cards, newest first, each with the app's last screenshot or, lacking one, its icon. Tap opens,
     * swipe up removes the app from the list, a long press opens its App info (Force stop): only
     * the system may close another app for real.
     */
    private void showRecents() {
        if (recents != null) return;
        float d = getResources().getDisplayMetrics().density;
        PackageManager pm = getPackageManager();
        DisplayMetrics screen = getResources().getDisplayMetrics();
        int cardW = (int) (Math.min(screen.widthPixels, screen.heightPixels) * 0.42f);
        int cardH = cardW * screen.heightPixels / screen.widthPixels;
        int slop = ViewConfiguration.get(this).getScaledTouchSlop();

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        row.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
        row.setLayoutTransition(new LayoutTransition()); // the others slide over when one goes
        for (String pkg : history.apps()) {
            Intent open = pm.getLaunchIntentForPackage(pkg);
            if (open == null) continue; // uninstalled or disabled since
            CharSequence name;
            Drawable icon;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                name = pm.getApplicationLabel(ai);
                icon = pm.getApplicationIcon(ai);
            } catch (PackageManager.NameNotFoundException gone) {
                continue;
            }

            ImageView pic = new ImageView(this);
            GradientDrawable card = new GradientDrawable();
            card.setColor(0xFF303030);
            card.setCornerRadius(12 * d);
            pic.setBackground(card);
            pic.setClipToOutline(true); // round the screenshot's corners too
            Bitmap thumb = thumbs.get(pkg);
            if (thumb != null) {
                pic.setImageBitmap(thumb);
                pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            } else {
                pic.setImageDrawable(icon);
                pic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                int padX = (cardW - (int) (72 * d)) / 2, padY = (cardH - (int) (72 * d)) / 2;
                pic.setPadding(padX, padY, padX, padY);
            }

            TextView label = new TextView(this);
            label.setText(name);
            label.setTextColor(Color.WHITE);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            icon = icon.getConstantState().newDrawable().mutate(); // the card may already show it
            icon.setBounds(0, 0, (int) (20 * d), (int) (20 * d));
            label.setCompoundDrawables(icon, null, null, null);
            label.setCompoundDrawablePadding((int) (6 * d));

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding((int) (12 * d), (int) (12 * d), (int) (12 * d), (int) (12 * d));
            cell.addView(pic, new LinearLayout.LayoutParams(cardW, cardH));
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    cardW, LinearLayout.LayoutParams.WRAP_CONTENT);
            labelLp.topMargin = (int) (8 * d);
            cell.addView(label, labelLp);
            cell.setContentDescription(name);
            cell.setOnClickListener(v -> {
                hideRecents();
                startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            });
            cell.setOnLongClickListener(v -> {
                hideRecents();
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return true;
            });
            cell.setOnTouchListener(new View.OnTouchListener() {
                float downX, downY;
                boolean dragging;

                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX = e.getRawX();
                            downY = e.getRawY();
                            dragging = false;
                            break;
                        case MotionEvent.ACTION_MOVE:
                            if (!dragging && -dy > slop && -dy > Math.abs(dx)) {
                                dragging = true; // a swipe up: not a tap, a long press or a scroll
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                                MotionEvent cancel = MotionEvent.obtain(e);
                                cancel.setAction(MotionEvent.ACTION_CANCEL);
                                v.onTouchEvent(cancel);
                                cancel.recycle();
                            }
                            if (dragging) {
                                v.setTranslationY(Math.min(0, dy));
                                v.setAlpha(1 + Math.min(0, dy) / (2f * cardH));
                                return true;
                            }
                            break;
                        case MotionEvent.ACTION_UP:
                            if (!dragging) break;
                            if (-dy > cardH / 3f) {
                                v.animate().translationY(-screen.heightPixels).alpha(0).setDuration(200)
                                        .withEndAction(() -> {
                                            row.removeView(v);
                                            forget(pkg);
                                            if (row.getChildCount() == 0) hideRecents();
                                        });
                            } else {
                                v.animate().translationY(0).alpha(1).setDuration(200);
                            }
                            return true;
                        case MotionEvent.ACTION_CANCEL:
                            v.animate().translationY(0).alpha(1).setDuration(200);
                            break;
                    }
                    return v.onTouchEvent(e); // taps and long presses as usual
                }
            });
            row.addView(cell);
        }

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        // Only the total: Android hides other apps' memory from apps (zeros since Android 10).
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(mem);
        long freeMb = mem.availMem >> 20;
        column.addView(text(getString(R.string.free_ram,
                freeMb, mem.totalMem / (double) (1L << 30)), freeMb < 400 ? 0xFFFF6B6B : 0x99FFFFFF));
        if (row.getChildCount() == 0) {
            column.addView(text(getString(R.string.no_recents), 0xFFFFFFFF));
        } else {
            HorizontalScrollView scroll = new HorizontalScrollView(this);
            scroll.setFillViewport(true); // centres the row when the cards fit
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(row);
            column.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            column.addView(text(getString(R.string.recents_hint), 0x99FFFFFF));
            TextView clear = text(getString(R.string.clear_all), 0xFFFFFFFF);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(0x33FFFFFF);
            pill.setCornerRadius(20 * d);
            clear.setBackground(pill);
            clear.setPadding((int) (20 * d), (int) (10 * d), (int) (20 * d), (int) (10 * d));
            clear.setOnClickListener(v -> {
                for (String p : history.apps()) forget(p);
                hideRecents();
            });
            LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clearLp.topMargin = (int) (24 * d);
            column.addView(clear, clearLp);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xE6000000);
        root.setOnClickListener(v -> hideRecents()); // tap outside the cards to close
        root.addView(column, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        // Focusable so the back gesture closes it instead of acting on the app underneath.
        root.setFocusableInTouchMode(true);
        root.setOnKeyListener((v, key, e) -> {
            if (key != KeyEvent.KEYCODE_BACK) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) hideRecents();
            return true;
        });

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.setFitInsetsTypes(0);
        root.setAlpha(0);
        getSystemService(WindowManager.class).addView(root, lp);
        root.requestFocus();
        root.animate().alpha(1).setDuration(150);
        recents = root;
    }

    private TextView text(String s, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, (int) (12 * getResources().getDisplayMetrics().density), 0, 0);
        return t;
    }

    /** Removes an app from the history, its picture and the side swipes; the app keeps running. */
    private void forget(String pkg) {
        history.remove(pkg);
        thumbs.remove(pkg);
        prefs.edit().putString("apps", history.saved()).apply();
    }

    private void hideRecents() {
        if (recents == null) return;
        getSystemService(WindowManager.class).removeView(recents);
        recents = null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (strip != null) syncWithLock(); // unlocking always brings a new window to the front
        if (e.getPackageName() == null || e.getClassName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals(currentHome())) {
            onHome = true;
            return;
        }
        PackageManager pm = getPackageManager();
        if (pkg.equals(getPackageName()) || pm.getLaunchIntentForPackage(pkg) == null) return;
        try {
            pm.getActivityInfo(new ComponentName(pkg, e.getClassName().toString()), 0);
        } catch (PackageManager.NameNotFoundException notAnActivity) {
            return; // a dialog, toast or keyboard window, not an app screen
        }
        onHome = false;
        front = pkg;
        String before = history.saved();
        history.visit(pkg);
        String after = history.saved();
        if (!after.equals(before)) prefs.edit().putString("apps", after).apply();
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        hideRecents();
        endSlide();
        Tuning.prefs(this).unregisterOnSharedPreferenceChangeListener(onTuning);
        if (strip != null) {
            unregisterReceiver(lockWatcher);
            unregisterReceiver(launcherWatcher);
            getSystemService(WindowManager.class).removeView(strip);
        }
        super.onDestroy();
    }
}
