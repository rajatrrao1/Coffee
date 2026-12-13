package app.kohi;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * What every screen shares: volume keys turn a whole page (instead of a scroll that smears on
 * e-ink), screens change without sliding, and the three main screens have the tab bar.
 */
public abstract class EinkActivity extends Activity {

    static final String BEANS = "Beans", PROFILE = "Profile", SETTINGS = "Settings";

    /** The screen's scrolling part, for the volume keys. Set it when the screen is built. */
    protected ScrollView pager;

    static boolean volumePages(Context c) {
        return c.getSharedPreferences("ui", MODE_PRIVATE).getBoolean("volumePages", true);
    }

    static void setVolumePages(Context c, boolean on) {
        c.getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("volumePages", on).apply();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode();
        if (pager != null && (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP)
                && volumePages(this)) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                // One page, keeping a line of the last page in view so you don't lose your place.
                int page = Math.max(1, pager.getHeight() - Ui.dp(this, 48));
                pager.scrollBy(0, key == KeyEvent.KEYCODE_VOLUME_DOWN ? page : -page);
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    public void startActivity(Intent intent) {
        super.startActivity(intent);
        overridePendingTransition(0, 0);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }

    // ---- the tab bar --------------------------------------------------------------------------

    /** Beans · Profile · Settings, the current one marked by a thick bar and bold text. */
    protected LinearLayout tabBar(String current) {
        LinearLayout bar = Ui.column(this);
        View line = new View(this);
        line.setBackgroundColor(Ui.INK);
        bar.addView(line, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 2)));
        LinearLayout tabs = Ui.row(this);
        for (String name : new String[]{BEANS, PROFILE, SETTINGS}) {
            boolean on = name.equals(current);
            LinearLayout tab = Ui.column(this);
            tab.setGravity(Gravity.CENTER_HORIZONTAL);
            View mark = new View(this);
            mark.setBackgroundColor(on ? Ui.INK : Ui.PAPER);
            tab.addView(mark, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 6)));
            TextView label = Ui.text(this, name, 16);
            label.setGravity(Gravity.CENTER);
            label.setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            label.setMinHeight(Ui.dp(this, 46));
            tab.addView(label, Ui.wide());
            tab.setClickable(true);
            tab.setContentDescription(name + (on ? ", this tab" : ""));
            tab.setOnClickListener(v -> go(current, name));
            tabs.addView(tab, Ui.weight(1));
        }
        bar.addView(tabs, Ui.wide());
        return bar;
    }

    /** Beans is the home screen; Profile and Settings open over it, so back always leads home. */
    private void go(String from, String to) {
        if (from.equals(to)) {
            if (pager != null) pager.scrollTo(0, 0);
            return;
        }
        if (to.equals(BEANS)) {
            finish();
            return;
        }
        Intent i = new Intent(this, to.equals(PROFILE) ? ProfileActivity.class : SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(i);
        if (!from.equals(BEANS)) finish();
    }
}
