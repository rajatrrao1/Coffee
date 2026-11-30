package app.kohi;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The taste compass: where a cup landed on two axes. Left to right is extraction (sour and
 * under-extracted, balanced, bitter and over-extracted); top to bottom is strength (strong,
 * just right, weak). The middle is the goal, and the advice says which way to move.
 * The idea follows Barista Hustle's Coffee Compass.
 *
 * It fills in a brew's taste ("Sour", "Balanced", "Bitter") and strength ("Strong",
 * "Just right", "Weak"): the same values the iPhone app keeps.
 */
final class Compass {

    private Compass() {}

    // ---- the grid ---------------------------------------------------------------------------

    interface OnPick {
        void pick(String taste, String strength);
    }

    /**
     * A 3 × 3 grid of outlined cells. With onPick it can be tapped; with counts it shows how many
     * brews landed in each cell. The cell of (taste, strength) is drawn filled.
     */
    static final class Grid {
        final LinearLayout view;
        private final Context c;
        private final List<TextView> cells = new ArrayList<>();

        Grid(Context c, OnPick onPick) {
            this.c = c;
            view = Ui.column(c);
            TextView top = Ui.text(c, "↑ stronger", 14);
            top.setGravity(Gravity.CENTER);
            view.addView(top, Ui.wide());
            for (int r = 0; r < 3; r++) {
                LinearLayout row = Ui.row(c);
                for (int col = 0; col < 3; col++) {
                    TextView cell = Ui.text(c, "", 13);
                    cell.setGravity(Gravity.CENTER);
                    cell.setPadding(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
                    cell.setMinHeight(Ui.dp(c, 58));
                    final int fr = r, fc = col;
                    if (onPick != null) {
                        cell.setClickable(true);
                        cell.setOnClickListener(v -> onPick.pick(Taste.TASTES[fc], Taste.STRENGTHS[fr]));
                    }
                    cells.add(cell);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
                    lp.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
                    row.addView(cell, lp);
                }
                view.addView(row, Ui.wide());
            }
            LinearLayout bottom = Ui.row(c);
            TextView left = Ui.text(c, "← sour: extract more", 13);
            TextView weak = Ui.text(c, "↓ weaker", 14);
            weak.setGravity(Gravity.CENTER);
            TextView right = Ui.text(c, "extract less: bitter →", 13);
            right.setGravity(Gravity.END);
            bottom.addView(left, Ui.weight(1));
            bottom.addView(weak, Ui.weight(1));
            bottom.addView(right, Ui.weight(1));
            view.addView(bottom, Ui.wide());
            show("", "", null);
        }

        /** Marks the chosen cell; counts (by row then column), if given, are shown under the words. */
        void show(String taste, String strength, int[][] counts) {
            int sr = Taste.index(Taste.STRENGTHS, strength), sc = Taste.index(Taste.TASTES, taste);
            for (int r = 0; r < 3; r++) {
                for (int col = 0; col < 3; col++) {
                    TextView cell = cells.get(r * 3 + col);
                    // Only one axis noted: mark the whole row or column lightly (dashed).
                    boolean exact = r == sr && col == sc;
                    boolean partial = !exact && ((sr < 0 && col == sc) || (sc < 0 && r == sr));
                    String text = Taste.WORDS[r][col];
                    if (counts != null && counts[r][col] > 0) {
                        text += "\n" + counts[r][col] + (counts[r][col] == 1 ? " brew" : " brews");
                    }
                    cell.setText(text);
                    cell.setBackground(Ui.box(c, exact, r == 1 && col == 1 ? 2.5f : 1.5f, 10, partial));
                    cell.setTextColor(exact ? Ui.PAPER : Ui.INK);
                    cell.setTypeface(android.graphics.Typeface.DEFAULT,
                            exact || (r == 1 && col == 1) ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                }
            }
        }
    }
}
