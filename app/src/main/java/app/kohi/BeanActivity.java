package app.kohi;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class BeanActivity extends EinkActivity {

    private String id;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        id = getIntent().getStringExtra("id");
    }

    @Override
    protected void onResume() {
        super.onResume();
        Bean b = Store.find(this, id);
        if (b == null) {
            finish();
            return;
        }
        build(b);
        TwoTone.sync(this, false, () -> {
            Bean now = Store.find(this, id);
            if (now != null) build(now);
        });
    }

    // Which sections are open is remembered across coffees: recipe and brews open, the rest closed.
    private boolean isOpen(String key, boolean dflt) {
        return getSharedPreferences("ui", MODE_PRIVATE).getBoolean("fold." + key, dflt);
    }

    private void toggle(Bean b, String key, boolean dflt) {
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("fold." + key, !isOpen(key, dflt)).apply();
        int y = pager == null ? 0 : pager.getScrollY();
        build(b);
        pager.post(() -> pager.scrollTo(0, y));
    }

    private void build(Bean b) {
        int pad = Ui.dp(this, 16);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.PAPER);

        TextView back = Ui.pill(this, "‹ Back", false, 16);
        back.setOnClickListener(v -> finish());
        TextView edit = Ui.pill(this, "Edit", false, 16);
        edit.setOnClickListener(v -> {
            Intent i = new Intent(this, EditActivity.class);
            i.putExtra("id", b.id);
            startActivity(i);
        });
        root.addView(Ui.topBar(this, back, b.name.isEmpty() ? "Unnamed" : b.name, edit), Ui.wide());
        root.addView(Ui.rule(this));

        LinearLayout body = Ui.column(this);
        body.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 24));

        // The full name again, unshortened, with the roaster under it.
        body.addView(Ui.bold(this, b.name.isEmpty() ? "Unnamed" : b.name, 24), Ui.wide());
        if (!b.roaster.isEmpty()) body.addView(Ui.text(this, b.roaster, 17), Ui.wide());

        LinearLayout tags = Ui.row(this);
        tags.setPadding(0, Ui.dp(this, 8), 0, 0);
        if (!b.roast.isEmpty()) tags.addView(Ui.badge(this, b.roast + " roast", false, false), Ui.wrap());
        if (b.untried()) tags.addView(Ui.badge(this, "Untried", false, true), gap());
        if (b.finished) tags.addView(Ui.badge(this, "Finished", true, false), gap());
        if (b.roastAge() >= 0 && !b.finished) {
            // The same "Day 12" badge as on the iPhone: solid while in its window.
            tags.addView(Ui.badge(this, "Day " + b.roastAge(), "in its window".equals(b.freshness()),
                    !"in its window".equals(b.freshness())), gap());
        }
        if (tags.getChildCount() > 0) body.addView(tags, Ui.wide());

        // The bag photo, when it came from the iPhone with its coffee-photos folder.
        if (!b.photo.isEmpty()) {
            android.graphics.Bitmap pic = Backup.photo(this, b.photo, getResources().getDisplayMetrics().widthPixels);
            if (pic != null) {
                android.widget.ImageView img = new android.widget.ImageView(this);
                img.setImageBitmap(pic);
                img.setAdjustViewBounds(true);
                img.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                img.setMaxHeight(Ui.dp(this, 220));
                LinearLayout.LayoutParams lp = Ui.wide();
                lp.topMargin = Ui.dp(this, 12);
                body.addView(img, lp);
            }
        }

        // My recipe: what you read at the kettle.
        Brew recipe = b.recipe();
        boolean recipeOpen = isOpen("recipe", true);
        String recipeSum = recipe.empty() ? "None yet"
                : Bean.joinDots(recipe.brewer.isEmpty() ? recipe.method : recipe.brewer, Methods.amounts(recipe));
        body.addView(Ui.fold(this, "My recipe", recipeSum, recipeOpen, v -> toggle(b, "recipe", true)), Ui.wide());
        if (recipeOpen) {
            if (recipe.empty()) {
                body.addView(Ui.italic(this, "No usual recipe yet. Write one down, or log a brew and "
                        + "tick Also make this my usual recipe.", 16), Ui.wide());
            } else {
                showBrew(body, recipe);
            }
            body.addView(Ui.navRow(this, recipe.empty() ? "Write down a recipe" : "Change the recipe", "", false, v -> {
                Intent i = new Intent(this, EditActivity.class);
                i.putExtra("id", b.id);
                i.putExtra("at", "recipe");
                startActivity(i);
            }), Ui.wide());
        }
        body.addView(Ui.rule(this));

        // Brews.
        boolean brewsOpen = isOpen("brews", true);
        String brewsSum;
        if (b.brews.isEmpty()) {
            brewsSum = "None yet";
        } else {
            double avg = b.averageRating();
            brewsSum = Bean.joinDots(b.brews.size() + (b.brews.size() == 1 ? " brew" : " brews"),
                    "last " + dayTitle(Bean.date(b.brews.get(0).at), java.time.LocalDate.now()).toLowerCase(),
                    avg > 0 ? "average " + String.format(java.util.Locale.getDefault(), "%.1f", avg) + " ★" : "");
        }
        body.addView(Ui.fold(this, "Brews (" + b.brews.size() + ")", brewsSum, brewsOpen,
                v -> toggle(b, "brews", true)), Ui.wide());
        if (brewsOpen) brews(body, b);
        body.addView(Ui.rule(this));

        // The bag: how much, when it was opened and finished, how long it lasted, and its buttons.
        boolean bagOpen = isOpen("bag", false);
        String bagSum = Bean.joinDots(Bean.grams(b.bag),
                b.finished ? "finished" : b.opened > 0 ? "opened " + Store.day(b.opened) : "not opened yet",
                b.lasted());
        body.addView(Ui.fold(this, "The bag", bagSum, bagOpen, v -> toggle(b, "bag", false)), Ui.wide());
        if (bagOpen) {
            int bagLines = 0;
            bagLines += line(body, "Bag", b.bagLabel());
            bagLines += line(body, "Roasted", b.roastedLabel());
            bagLines += line(body, "Opened", b.opened > 0 ? Store.day(b.opened) : "");
            bagLines += line(body, "Finished", b.finishedOn > 0 ? Store.day(b.finishedOn) : "");
            bagLines += line(body, b.finishedOn > 0 ? "Lasted" : "Open for", b.lasted());
            if (bagLines == 0) {
                body.addView(Ui.italic(this, "Press Opened the bag today when you start it, and Mark "
                        + "the bag as finished when it runs out.", 16), Ui.wide());
            }
            LinearLayout bagButtons = Ui.column(this);
            bagButtons.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
            if (b.opened <= 0 && !b.finished) {
                TextView open = Ui.pill(this, "Opened the bag today", false, 16);
                open.setOnClickListener(v -> {
                    b.opened = Bean.today();
                    Store.save(this, b);
                    build(b);
                });
                bagButtons.addView(open, Ui.gapBelow(this, Ui.wide(), 10));
            }
            TextView done = Ui.pill(this, b.finished ? "Not finished after all" : "Mark the bag as finished", false, 16);
            done.setOnClickListener(v -> {
                b.setFinished(b.finished ? 0 : Bean.today());
                Store.save(this, b);
                build(b);
            });
            bagButtons.addView(done, Ui.gapBelow(this, Ui.wide(), 10));
            TextView again = Ui.pill(this, "Add another bag of this coffee", false, 16);
            again.setOnClickListener(v -> {
                Bean next = b.anotherBag();
                Store.save(this, next);
                Toast.makeText(this, "Added a new bag. Its dates start empty.", Toast.LENGTH_LONG).show();
                Intent i = new Intent(this, BeanActivity.class);
                i.putExtra("id", next.id);
                startActivity(i);
                finish();
            });
            bagButtons.addView(again, Ui.wide());
            body.addView(bagButtons, Ui.wide());
        }
        body.addView(Ui.rule(this));

        // The bean.
        boolean beanOpen = isOpen("bean", false);
        String beanSum = Bean.joinDots(b.origin, b.process, b.altitude);
        body.addView(Ui.fold(this, "The bean", beanSum.isEmpty() ? "No details yet" : beanSum, beanOpen,
                v -> toggle(b, "bean", false)), Ui.wide());
        if (beanOpen) {
            int shown = 0;
            shown += line(body, "Origin", b.origin);
            shown += line(body, "Region", b.region);
            shown += line(body, "Altitude", b.altitude);
            shown += line(body, "Process", b.process);
            shown += line(body, "Variety", b.variety);
            shown += line(body, "Producer", b.producer);
            if (shown == 0) body.addView(Ui.italic(this, "No details yet.", 16), Ui.wide());
        }
        body.addView(Ui.rule(this));

        // Notes: short, so they stay open.
        if (!b.notes.isEmpty()) {
            body.addView(Ui.header(this, "Tasting notes"), Ui.wide());
            body.addView(Ui.italic(this, b.notes, 18), Ui.wide());
        }
        if (b.rating > 0 || !b.myNotes.isEmpty()) {
            body.addView(Ui.header(this, "My notes"), Ui.wide());
            if (b.rating > 0) body.addView(Ui.text(this, b.stars(), 22), Ui.wide());
            if (!b.myNotes.isEmpty()) body.addView(Ui.text(this, b.myNotes, 17), Ui.wide());
        }

        if (!b.url.isEmpty()) {
            View space = new View(this);
            body.addView(space, new LinearLayout.LayoutParams(1, Ui.dp(this, 12)));
            body.addView(Ui.navRow(this, "Roaster's page", PageReader.host(b.url), true, v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(b.url)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, "No browser on this phone.", Toast.LENGTH_LONG).show();
                }
            }), Ui.wide());
        }

        TextView saved = Ui.text(this, "Added " + Store.day(b.added)
                + (b.url.isEmpty() ? "" : " from " + PageReader.host(b.url)), 14);
        saved.setPadding(0, Ui.dp(this, 16), 0, 0);
        body.addView(saved, Ui.wide());

        // Delete: alone at the end, dashed, and it asks first.
        View apart = new View(this);
        body.addView(apart, new LinearLayout.LayoutParams(1, Ui.dp(this, 32)));
        TextView delete = Ui.danger(this, "Delete this coffee");
        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Delete " + (b.name.isEmpty() ? "this coffee" : b.name) + "?")
                .setMessage("It is removed from this phone. A backup file you saved keeps it.")
                .setPositiveButton("Delete", (d, w) -> {
                    Store.delete(this, b.id);
                    finish();
                })
                .setNegativeButton("Keep", null)
                .show());
        body.addView(delete, Ui.wide());

        pager = Ui.scroller(this, body);
        root.addView(pager, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        // The one black button, always in reach under the page.
        root.addView(Ui.rule(this));
        LinearLayout foot = Ui.column(this);
        foot.setPadding(pad, Ui.dp(this, 10), pad, Ui.dp(this, 10));
        TextView log = Ui.pill(this, "+ Log a brew", true, 17);
        log.setMinHeight(Ui.dp(this, 48));
        log.setOnClickListener(v -> openBrew(b, null));
        foot.addView(log, Ui.wide());
        root.addView(foot, Ui.wide());
        setContentView(root);
    }

    /** Every field of a brew that has a value, labelled the way its method names it. */
    private void showBrew(LinearLayout body, Brew r) {
        Methods.Method m = Methods.get(r.method);
        line(body, "Method", r.method);
        line(body, m.brewerLabel, r.brewer);
        if (m.hasTemp) line(body, "Temperature", r.tempLabel());
        line(body, "Grind", r.grind);
        line(body, "Coffee", Bean.grams(r.dose));
        line(body, Methods.plain(m.waterLabel), Bean.grams(r.water));
        line(body, "Ratio", r.ratio());
        line(body, Methods.plain(m.timeLabel), Methods.show(r.time, m.timeUnit));
        line(body, "Flow", Methods.flowLabel(r));
        double extracted = Methods.extraction(r);
        if (extracted > 0) line(body, "Extraction", Methods.number(extracted) + "%");
        for (Methods.Field f : m.extras) {
            String v = r.extras.get(f.id);
            if (v != null) line(body, Methods.plain(f.label), Methods.show(v, f.unit));
        }
    }

    // ---- the brew log ---------------------------------------------------------------------

    private static final int DAYS_SHOWN = 5;
    private boolean showAll = false;

    /** Brews grouped by day, newest first; each opens to show everything about it. */
    private void brews(LinearLayout body, Bean b) {
        if (b.brews.isEmpty()) {
            body.addView(Ui.italic(this, "Each time you make this coffee, press + Log a brew. "
                    + "Your brews show here by date, with how you rated each one.", 16), Ui.wide());
            return;
        }
        String next = Advice.next(b.brews.get(0), b);
        if (!next.isEmpty()) {
            TextView t = Ui.bold(this, "Next time: " + next, 16);
            t.setPadding(0, Ui.dp(this, 6), 0, 0);
            body.addView(t, Ui.wide());
        }
        // Where the last brews landed on the taste compass, the latest one filled in.
        java.util.List<Brew> recent = b.brews.subList(0, Math.min(10, b.brews.size()));
        int[][] counts = Taste.counts(recent);
        int noted = 0;
        for (int[] row : counts) for (int n : row) noted += n;
        if (noted >= 2) {
            TextView h = Ui.bold(this, "Where your last brews landed", 16);
            h.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            body.addView(h, Ui.wide());
            Compass.Grid grid = new Compass.Grid(this, null);
            Brew latest = b.brews.get(0);
            grid.show(latest.taste, latest.strength, counts);
            body.addView(grid.view, Ui.wide());
        }

        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate current = null;
        int days = 0;
        for (Brew r : b.brews) {
            java.time.LocalDate d = Bean.date(r.at);
            if (!d.equals(current)) {
                days++;
                if (!showAll && days > DAYS_SHOWN) break;
                current = d;
                TextView h = Ui.bold(this, dayTitle(d, today), 16);
                h.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
                body.addView(h, Ui.wide());
            }
            body.addView(brewCard(b, r), Ui.gapBelow(this, Ui.wide(), 8));
        }
        int allDays = 0;
        current = null;
        for (Brew r : b.brews) {
            java.time.LocalDate d = Bean.date(r.at);
            if (!d.equals(current)) {
                allDays++;
                current = d;
            }
        }
        if (allDays > DAYS_SHOWN) {
            TextView more = Ui.pill(this, showAll ? "Show fewer" : "Show all " + allDays + " days", false, 16);
            more.setOnClickListener(v -> {
                showAll = !showAll;
                build(b);
            });
            body.addView(more, Ui.wide());
        }
    }

    private static String dayTitle(java.time.LocalDate d, java.time.LocalDate today) {
        if (d.equals(today)) return "Today";
        if (d.equals(today.minusDays(1))) return "Yesterday";
        String pattern = d.getYear() == today.getYear() ? "EEEE d MMMM" : "EEEE d MMMM yyyy";
        return d.format(java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault()));
    }

    private LinearLayout brewCard(Bean b, Brew r) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.box(this, false, 1.5f, 12, false));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 9));
        card.setClickable(true);
        card.setOnClickListener(v -> openBrew(b, r.id));

        LinearLayout top = Ui.row(this);
        String clock = java.time.Instant.ofEpochMilli(r.at).atZone(java.time.ZoneId.systemDefault())
                .toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        String what = Bean.joinDots(clock, r.brewer.isEmpty() ? r.method : r.brewer, r.source);
        top.addView(Ui.oneLine(Ui.bold(this, what, 17)), Ui.weight(1));
        if (r.rating > 0) top.addView(Ui.text(this, r.stars(), 17), Ui.gapLeft(this, Ui.wrap(), 8));
        card.addView(top, Ui.wide());

        Methods.Method m = Methods.get(r.method);
        String how = Bean.joinDots(Methods.amounts(r), Methods.show(r.time, m.timeUnit), Methods.flowLabel(r),
                m.hasTemp ? r.tempLabel() : "", r.grind.isEmpty() ? "" : "grind " + r.grind);
        if (!how.isEmpty()) card.addView(Ui.oneLine(Ui.text(this, how, 15)), Ui.wide());
        String felt = Taste.describe(r.taste, r.strength);
        if (!felt.isEmpty()) card.addView(Ui.oneLine(Ui.bold(this, felt, 15)), Ui.wide());
        if (!r.notes.isEmpty()) card.addView(Ui.oneLine(Ui.italic(this, r.notes, 15)), Ui.wide());
        return card;
    }

    private void openBrew(Bean b, String brewId) {
        Intent i = new Intent(this, BrewActivity.class);
        i.putExtra("bean", b.id);
        if (brewId != null) i.putExtra("brew", brewId);
        startActivity(i);
    }

    /** "Altitude    1600–1900 m", left out when empty. Returns 1 if shown. */
    private int line(LinearLayout body, String label, String value) {
        if (value == null || value.trim().isEmpty()) return 0;
        LinearLayout row = Ui.row(this);
        row.setGravity(android.view.Gravity.TOP);
        TextView l = Ui.text(this, label, 16);
        row.addView(l, new LinearLayout.LayoutParams(Ui.dp(this, 118), Ui.WRAP));
        row.addView(Ui.bold(this, value.trim(), 17), Ui.weight(1));
        body.addView(row, Ui.gapBelow(this, Ui.wide(), 6));
        return 1;
    }

    private LinearLayout.LayoutParams gap() {
        return Ui.gapLeft(this, Ui.wrap(), 6);
    }
}
