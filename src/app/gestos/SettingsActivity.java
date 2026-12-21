package app.gestos;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Opened from the gear next to Gestures in Settings > Accessibility. Changes apply at once. */
public class SettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setTitle(R.string.app_name);
        // For the "Amazon launcher is on again" warning (Android 13+ asks first).
        requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 0);
        float d = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * d);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(pad, pad, pad, pad);
        SeekBar[] bars = new SeekBar[Tuning.ALL.length];
        for (int n = 0; n < Tuning.ALL.length; n++) {
            Tuning.Item item = Tuning.ALL[n];
            TextView label = new TextView(this);
            label.setTextSize(16);
            label.setPadding(0, pad, 0, 0);
            SeekBar bar = new SeekBar(this);
            bar.setMax((item.max() - item.min()) / item.step());
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar b, int p, boolean fromUser) {
                    int value = item.min() + p * item.step();
                    label.setText(getString(item.label()) + ": " + value + " " + item.unit());
                    if (fromUser) Tuning.prefs(SettingsActivity.this).edit().putInt(item.key(), value).apply();
                }

                @Override
                public void onStartTrackingTouch(SeekBar b) {}

                @Override
                public void onStopTrackingTouch(SeekBar b) {}
            });
            bar.setProgress((Tuning.get(this, item) - item.min()) / item.step());
            bar.setContentDescription(getString(item.label()));
            bars[n] = bar;
            list.addView(label);
            list.addView(bar);
        }

        Button reset = new Button(this);
        reset.setText(R.string.reset);
        reset.setOnClickListener(v -> {
            Tuning.prefs(this).edit().clear().apply();
            for (int n = 0; n < bars.length; n++) {
                Tuning.Item item = Tuning.ALL[n];
                bars[n].setProgress((item.def() - item.min()) / item.step());
            }
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        resetLp.topMargin = 2 * pad;
        list.addView(reset, resetLp);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setFitsSystemWindows(true); // keep clear of the status bar (apps draw edge to edge)
        setContentView(scroll);
    }
}
