package app.kohi;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends EinkActivity {

    private static final String[] ROASTS = {"All", "Light", "Medium", "Dark"};

    private String filter = "All";
    private boolean showFinished = false;
    private EditText search;
    private LinearLayout list;
    private ScrollView scroll;
    private TextView count;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = Ui.dp(this, 14);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.PAPER);

        // Title bar: the mark, "Beans" and how many, and + Add: the one black button here.
        LinearLayout top = Ui.row(this);
        top.setPadding(pad, Ui.dp(this, 10), pad, Ui.dp(this, 6));
        ImageView mark = new ImageView(this);   // the same two beans as the app icon
        mark.setImageResource(R.drawable.mark);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setContentDescription("Coffee");
        top.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        top.addView(Ui.bold(this, "Beans", 24), Ui.gapLeft(this, Ui.wrap(), 10));
        count = Ui.oneLine(Ui.text(this, "", 15));
        top.addView(count, Ui.gapLeft(this, Ui.weight(1), 8));
        TextView add = Ui.pill(this, "+ Add", true, 16);
        add.setOnClickListener(v -> startActivity(new Intent(this, EditActivity.class)));
        top.addView(add, Ui.gapLeft(this, Ui.wrap(), 8));
        root.addView(top, Ui.wide());

        LinearLayout controls = Ui.column(this);
        controls.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 2));
        search = Ui.field(this, "Search name, origin, taste");
        search.setBackground(Ui.box(this, false, 1.5f, 999, false));
        search.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { render(); }
        });
        controls.addView(search, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 44)));

        // Roast: square segments, so it reads as "this changes what's shown", not as a button.
        LinearLayout roast = Ui.segments(this, ROASTS, filter, ROASTS.length, false, v -> {
            filter = v;
            render();
            scroll.scrollTo(0, 0);
        });
        LinearLayout.LayoutParams segLp = Ui.wide();
        segLp.topMargin = Ui.dp(this, 10);
        controls.addView(roast, segLp);
        // Finished is about the bag, not the roast: its own checkbox.
        controls.addView(Ui.check(this, "Show finished bags", showFinished, on -> {
            showFinished = on;
            render();
        }), Ui.wide());
        root.addView(controls, Ui.wide());
        root.addView(Ui.rule(this));

        // The list.
        list = Ui.column(this);
        list.setPadding(pad, 0, pad, Ui.dp(this, 16));
        scroll = Ui.scroller(this, list);
        pager = scroll;
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        root.addView(tabBar(BEANS), Ui.wide());

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        TwoTone.sync(this, false, this::render);
    }

    private void render() {
        list.removeAllViews();
        List<Bean> all = Store.all(this);
        String q = search.getText().toString().trim();

        List<Bean> shown = new ArrayList<>();
        for (Bean b : all) if (q.isEmpty() || b.matches(q)) shown.add(b);
        shown.sort((a, b) -> Long.compare(b.added, a.added)); // newest bag first

        int sections = 0;
        for (String roast : new String[]{"Light", "Medium", "Dark", ""}) {
            if (!filter.equals("All") && !filter.equals(roast)) continue;
            List<Bean> in = new ArrayList<>();
            for (Bean b : shown) if (!b.finished && b.roast.equals(roast)) in.add(b);
            if (in.isEmpty()) continue;
            section(roast.isEmpty() ? "Other" : roast, in);
            sections++;
        }
        if (showFinished) {
            List<Bean> in = new ArrayList<>();
            for (Bean b : shown) if (b.finished && (filter.equals("All") || filter.equals(b.roast))) in.add(b);
            if (!in.isEmpty()) {
                section("Finished", in);
                sections++;
            }
        }

        if (all.isEmpty()) offerRestore();
        if (sections == 0) {
            String msg = all.isEmpty()
                    ? "No beans yet.\n\nPress + Add and paste the link to a coffee's page, "
                    + "or share the page here from your browser."
                    : !showFinished && filter.equals("All") && q.isEmpty() ? "No open bags. Tick Show finished bags to see the rest."
                    : "Nothing here matches.";
            TextView empty = Ui.text(this, msg, 17);
            empty.setPadding(0, Ui.dp(this, 24), 0, 0);
            list.addView(empty, Ui.wide());
        }

        int open = 0;
        for (Bean b : all) if (!b.finished) open++;
        count.setText(open + " open");
    }

    /**
     * The app is empty but the backup folder has coffees (after reinstalling, or if the app's own
     * file was damaged): offer to bring them all back in one tap.
     */
    private void offerRestore() {
        if (Backup.folder(this) == null) return;
        new Thread(() -> {
            String json = Backup.readCopy(getApplicationContext());
            int n = Backup.countIn(json);
            if (n == 0) return;
            runOnUiThread(() -> {
                if (isFinishing() || !Store.all(this).isEmpty()) return;
                TextView restore = Ui.pill(this, "Bring back " + n + (n == 1 ? " coffee" : " coffees") + " from the backup", true, 17);
                restore.setOnClickListener(v -> {
                    try {
                        Store.importJson(this, json);
                    } catch (Exception e) {
                        android.widget.Toast.makeText(this, "The backup couldn't be read.", android.widget.Toast.LENGTH_LONG).show();
                    }
                    render();
                });
                LinearLayout.LayoutParams lp = Ui.wide();
                lp.topMargin = Ui.dp(this, 16);
                list.addView(restore, 0, lp);
            });
        }, "restore").start();
    }

    private void section(String title, List<Bean> beans) {
        list.addView(Ui.header(this, title + " (" + beans.size() + ")"), Ui.wide());
        for (Bean b : beans) list.addView(card(b), Ui.gapBelow(this, Ui.wide(), 10));
    }

    /** One coffee, laid out like a tea card: name, origin line, notes; temperature and grind on the right. */
    private View card(Bean b) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.box(this, false, 1.5f, 14, false));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 11));
        card.setClickable(true);
        card.setOnClickListener(v -> {
            Intent i = new Intent(this, BeanActivity.class);
            i.putExtra("id", b.id);
            startActivity(i);
        });

        LinearLayout left = Ui.column(this);
        left.addView(Ui.oneLine(Ui.bold(this, b.name.isEmpty() ? "Unnamed" : b.name, 20)), Ui.wide());

        LinearLayout line2 = Ui.row(this);
        TextView sub = Ui.oneLine(Ui.text(this, b.subtitle(), 16));
        line2.addView(sub, Ui.weight(1));
        int badges = 0;
        if (b.untried()) {
            line2.addView(Ui.badge(this, "Untried", false, true), Ui.gapLeft(this, Ui.wrap(), 6));
            badges++;
        }
        String brewTag = !b.brewer.trim().isEmpty() ? b.brewer.trim() : b.method;
        if (!brewTag.isEmpty()) {
            line2.addView(Ui.badge(this, brewTag, false, false), Ui.gapLeft(this, Ui.wrap(), 6));
            badges++;
        }
        if (b.rating > 0 && badges < 2) {
            line2.addView(Ui.badge(this, "★ " + b.rating, true, false), Ui.gapLeft(this, Ui.wrap(), 6));
        } else if (!b.brews.isEmpty() && badges < 2) {
            line2.addView(Ui.badge(this, b.brews.size() + (b.brews.size() == 1 ? " brew" : " brews"), true, false),
                    Ui.gapLeft(this, Ui.wrap(), 6));
        }
        left.addView(line2, Ui.wide());

        if (!b.notes.isEmpty()) {
            left.addView(Ui.oneLine(Ui.italic(this, b.notes, 16)), Ui.wide());
        }
        card.addView(left, Ui.weight(1));

        // Top right: what matters most for the method. Espresso: in → out. No kettle: the ratio.
        Methods.Method m = Methods.get(b.method);
        double d = Bean.firstNumber(b.dose), w = Bean.firstNumber(b.water);
        String temp;
        if (m == Methods.ESPRESSO && d > 0 && w > 0) temp = Methods.number(d) + " → " + Methods.number(w) + " g";
        else if (!m.hasTemp && !b.method.isEmpty()) temp = b.ratio();
        else temp = b.tempLabel();
        if (!temp.isEmpty() || !b.grind.trim().isEmpty()) {
            LinearLayout right = Ui.column(this);
            right.setGravity(Gravity.END);
            if (!temp.isEmpty()) {
                TextView t = Ui.bold(this, temp, 19);
                t.setGravity(Gravity.END);
                right.addView(t, Ui.wrap());
            }
            if (!b.grind.trim().isEmpty()) {
                TextView g = Ui.oneLine(Ui.text(this, b.grind.trim(), 16));
                g.setMaxWidth(Ui.dp(this, 120));
                g.setGravity(Gravity.END);
                right.addView(g, Ui.wrap());
            }
            card.addView(right, Ui.gapLeft(this, Ui.wrap(), 10));
        }
        return card;
    }
}
