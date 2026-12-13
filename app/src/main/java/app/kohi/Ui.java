package app.kohi;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Pure black on white, solid outlines, no shading: everything an e-ink screen draws crisply. */
final class Ui {

    static final int INK = Color.BLACK;
    static final int PAPER = Color.WHITE;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(INK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return t;
    }

    static TextView bold(Context c, String s, float sp) {
        TextView t = text(c, s, sp);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    static TextView italic(Context c, String s, float sp) {
        TextView t = text(c, s, sp);
        t.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        return t;
    }

    static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    static GradientDrawable box(Context c, boolean filled, float strokeDp, float radiusDp, boolean dashed) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(filled ? INK : PAPER);
        d.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0) {
            if (dashed) d.setStroke(dp(c, strokeDp), INK, dp(c, 3), dp(c, 2));
            else d.setStroke(dp(c, strokeDp), INK);
        }
        return d;
    }

    /** A rounded button or filter chip. Filled = black with white text. */
    static TextView pill(Context c, String s, boolean filled, float sp) {
        TextView t = text(c, s, sp);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setMinHeight(dp(c, 40));
        t.setPadding(dp(c, 15), dp(c, 6), dp(c, 15), dp(c, 6));
        setPill(c, t, filled);
        t.setClickable(true);
        return t;
    }

    static void setPill(Context c, TextView t, boolean filled) {
        t.setBackground(box(c, filled, 1.5f, 999, false));
        t.setTextColor(filled ? PAPER : INK);
        t.setTypeface(Typeface.DEFAULT, filled ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** A small tag on a card, like "Untried" or "V60". */
    static TextView badge(Context c, String s, boolean filled, boolean dashed) {
        TextView t = text(c, s, 13);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMaxWidth(dp(c, 110));
        t.setPadding(dp(c, 7), dp(c, 1), dp(c, 7), dp(c, 2));
        t.setBackground(box(c, filled, 1.2f, 999, dashed));
        t.setTextColor(filled ? PAPER : INK);
        return t;
    }

    static EditText field(Context c, String hint) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setTextColor(INK);
        e.setHintTextColor(0xFF555555);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setBackground(box(c, false, 1.5f, 10, false));
        e.setPadding(dp(c, 12), dp(c, 9), dp(c, 12), dp(c, 9));
        return e;
    }

    static EditText area(Context c, String hint, int lines) {
        EditText e = field(c, hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setSingleLine(false);
        e.setMinLines(lines);
        e.setGravity(Gravity.TOP | Gravity.START);
        return e;
    }

    /** A section title like "LIGHT (3)", as in the tea app. */
    static TextView header(Context c, String s) {
        TextView t = bold(c, s.toUpperCase(), 17);
        t.setLetterSpacing(0.06f);
        t.setPadding(0, dp(c, 18), 0, dp(c, 8));
        return t;
    }

    static View rule(Context c) {
        View v = new View(c);
        v.setBackgroundColor(INK);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(c, 1.5f))));
        return v;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static ScrollView scroller(Context c, View content) {
        ScrollView s = new ScrollView(c);
        s.setOverScrollMode(View.OVER_SCROLL_NEVER);
        s.setFillViewport(true);
        s.addView(content, new ScrollView.LayoutParams(MATCH, WRAP));
        return s;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, WRAP, w);
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(WRAP, WRAP);
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(MATCH, WRAP);
    }

    static LinearLayout.LayoutParams gapLeft(Context c, LinearLayout.LayoutParams lp, float dp) {
        lp.leftMargin = dp(c, dp);
        return lp;
    }

    static LinearLayout.LayoutParams gapBelow(Context c, LinearLayout.LayoutParams lp, float dp) {
        lp.bottomMargin = dp(c, dp);
        return lp;
    }

    /** The bar at the top of a screen: a button on the left, a title, a button on the right. */
    static LinearLayout topBar(Context c, View left, String title, View right) {
        LinearLayout bar = row(c);
        bar.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        bar.addView(left, wrap());
        TextView t = oneLine(bold(c, title, 19));
        t.setGravity(Gravity.CENTER);
        bar.addView(t, weight(1));
        if (right != null) bar.addView(right, wrap());
        return bar;
    }

    // ---- one look per job ------------------------------------------------------------------------
    // Go somewhere: a row ending in › (↗ when it leaves the app). Do something: a pill, at most one
    // black per screen. Choose one of several: square joined segments. On/off: a checkbox line.
    // Delete: dashed, last, ending in "…". Where am I: the tab bar.

    interface OnPick {
        void pick(String value);
    }

    /**
     * Square segments joined in rows of perRow; the selected one is filled. Tapping the selected
     * one again clears it when clearable. Returns the views, to re-mark with markSegments.
     */
    static LinearLayout segments(Context c, String[] options, String selected, int perRow, boolean clearable, OnPick pick) {
        LinearLayout box = column(c);
        java.util.List<TextView> cells = new java.util.ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < options.length; i++) {
            if (i % perRow == 0) {
                row = row(c);
                LinearLayout.LayoutParams lp = wide();
                if (i > 0) lp.topMargin = -dp(c, 1.5f);   // rows share their border
                box.addView(row, lp);
            }
            String o = options[i];
            TextView cell = text(c, o, 15);
            cell.setGravity(Gravity.CENTER);
            cell.setSingleLine(true);
            cell.setEllipsize(TextUtils.TruncateAt.END);
            cell.setMinHeight(dp(c, 44));
            cell.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            cell.setClickable(true);
            cell.setTag(o);
            cell.setOnClickListener(v -> {
                String now = (String) box.getTag();
                String next = clearable && o.equals(now) ? "" : o;
                markSegments(c, box, next);
                pick.pick(next);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            if (i % perRow > 0) lp.leftMargin = -dp(c, 1.5f);
            row.addView(cell, lp);
            cells.add(cell);
        }
        // Fill the last row with empty cells, so every cell in a column has the same width.
        int rest = options.length % perRow == 0 ? 0 : perRow - options.length % perRow;
        for (int i = 0; i < rest && row != null; i++) {
            View blank = new View(c);
            row.addView(blank, new LinearLayout.LayoutParams(0, 1, 1f));
        }
        box.setTag(selected);
        markSegments(c, box, selected);
        return box;
    }

    static void markSegments(Context c, LinearLayout box, String selected) {
        box.setTag(selected);
        for (int r = 0; r < box.getChildCount(); r++) {
            if (!(box.getChildAt(r) instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) box.getChildAt(r);
            for (int i = 0; i < row.getChildCount(); i++) {
                if (!(row.getChildAt(i) instanceof TextView)) continue;
                TextView cell = (TextView) row.getChildAt(i);
                boolean on = cell.getTag() != null && cell.getTag().equals(selected);
                cell.setBackground(box(c, on, 1.5f, 0, false));
                cell.setTextColor(on ? PAPER : INK);
                cell.setTypeface(Typeface.DEFAULT, on ? Typeface.BOLD : Typeface.NORMAL);
            }
        }
    }

    interface OnCheck {
        void checked(boolean on);
    }

    /** A checkbox line: a square (ticked when on) and its label. The whole line can be tapped. */
    static LinearLayout check(Context c, String label, boolean on, OnCheck listener) {
        LinearLayout line = row(c);
        line.setMinimumHeight(dp(c, 48));
        line.setClickable(true);
        TextView square = text(c, "", 16);
        square.setGravity(Gravity.CENTER);
        square.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        line.addView(square, new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24)));
        TextView t = text(c, label, 17);
        line.addView(t, gapLeft(c, weight(1), 12));
        boolean[] state = {on};
        Runnable show = () -> {
            square.setText(state[0] ? "✓" : "");
            square.setTextColor(PAPER);
            square.setBackground(box(c, state[0], 2f, 3, false));
        };
        show.run();
        line.setOnClickListener(v -> {
            state[0] = !state[0];
            show.run();
            listener.checked(state[0]);
        });
        return line;
    }

    /**
     * A full-width row that opens a page: label, an optional value, and › (or ↗ when it leaves the
     * app). A line under it separates it from the next row.
     */
    static LinearLayout navRow(Context c, String label, String value, boolean leaves, View.OnClickListener open) {
        LinearLayout box = column(c);
        LinearLayout line = row(c);
        line.setMinimumHeight(dp(c, 52));
        line.setClickable(true);
        line.setOnClickListener(open);
        line.addView(oneLine(bold(c, label, 17)), weight(1));
        if (value != null && !value.isEmpty()) {
            TextView v = oneLine(text(c, value, 15));
            v.setMaxWidth(dp(c, 170));
            line.addView(v, gapLeft(c, wrap(), 8));
        }
        line.addView(bold(c, leaves ? "↗" : "›", 22), gapLeft(c, wrap(), 10));
        box.addView(line, wide());
        View under = new View(c);
        under.setBackgroundColor(INK);
        box.addView(under, new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(c, 1))));
        return box;
    }

    /** Delete or stop something: dashed, full width, ending in "…" because it asks first. */
    static TextView danger(Context c, String label) {
        TextView t = text(c, label.endsWith("…") ? label : label + "…", 16);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 46));
        t.setBackground(box(c, false, 1.5f, 999, true));
        t.setClickable(true);
        return t;
    }

    interface OnRate {
        void rated(int stars);
    }

    /** Five stars to tap: ★ up to the rating, ☆ after. Tapping the current rating again clears it. */
    static LinearLayout stars(Context c, int rating, OnRate listener) {
        LinearLayout line = row(c);
        java.util.List<TextView> all = new java.util.ArrayList<>();
        int[] now = {rating};
        Runnable show = () -> {
            for (int i = 0; i < all.size(); i++) all.get(i).setText(i < now[0] ? "★" : "☆");
        };
        for (int i = 1; i <= 5; i++) {
            int value = i;
            TextView star = text(c, "☆", 32);
            star.setGravity(Gravity.CENTER);
            star.setMinWidth(dp(c, 48));
            star.setMinHeight(dp(c, 48));
            star.setClickable(true);
            star.setOnClickListener(v -> {
                now[0] = now[0] == value ? 0 : value;
                show.run();
                listener.rated(now[0]);
            });
            all.add(star);
            line.addView(star, wrap());
        }
        show.run();
        return line;
    }

    /** A section heading that opens and closes: title, a short summary while closed, and ▸ / ▾. */
    static LinearLayout fold(Context c, String title, String summary, boolean open, View.OnClickListener toggle) {
        LinearLayout box = column(c);
        box.setPadding(0, dp(c, 14), 0, dp(c, 6));
        box.setClickable(true);
        box.setOnClickListener(toggle);
        LinearLayout line = row(c);
        line.setMinimumHeight(dp(c, 36));
        TextView t = bold(c, title.toUpperCase(), 17);
        t.setLetterSpacing(0.06f);
        line.addView(t, weight(1));
        line.addView(bold(c, open ? "▾" : "▸", 20), gapLeft(c, wrap(), 8));
        box.addView(line, wide());
        if (!open && summary != null && !summary.isEmpty()) {
            TextView s = text(c, summary, 15);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(s, wide());
        }
        return box;
    }
}
