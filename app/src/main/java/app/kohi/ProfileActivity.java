package app.kohi;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Your coffee profile: what you drink and what you like, worked out from your own coffees,
 * brews and ratings (see Profile). Black bars on white, for e-ink.
 */
public class ProfileActivity extends Activity {

    private static final int BARS = 6;   // at most this many bars per part

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        int pad = Ui.dp(this, 16);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.PAPER);
        TextView back = Ui.pill(this, "‹ Back", false, 16);
        back.setOnClickListener(v -> finish());
        root.addView(Ui.topBar(this, back, "Profile", null), Ui.wide());
        root.addView(Ui.rule(this));

        LinearLayout body = Ui.column(this);
        body.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 28));
        Profile p = Profile.of(Store.all(this));
        if (p.ready()) profile(body, p);
        else waiting(body, p);
        root.addView(Ui.scroller(this, body), new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        setContentView(root);
    }

    // ---- not yet five coffees ------------------------------------------------------------------

    private void waiting(LinearLayout body, Profile p) {
        body.addView(Ui.header(this, "Not yet"), Ui.wide());
        body.addView(Ui.text(this, "Your profile appears once you have had " + Profile.NEEDED
                + " different coffees. More bags of the same coffee count once.", 17), Ui.wide());

        // Five boxes, one filled per coffee.
        LinearLayout boxes = Ui.row(this);
        boxes.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        for (int i = 0; i < Profile.NEEDED; i++) {
            View box = new View(this);
            box.setBackground(Ui.box(this, i < p.coffees, 1.5f, 6, false));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 26), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 6);
            boxes.addView(box, lp);
        }
        body.addView(boxes, Ui.wide());
        body.addView(Ui.bold(this, p.coffees + " of " + Profile.NEEDED + " coffees", 17), Ui.wide());

        body.addView(Ui.header(this, "What it will show"), Ui.wide());
        for (String s : new String[]{
                "Where your coffee grows: countries, regions and altitude.",
                "Your flavours, from the roasters' tasting notes: fruity, floral, sweet, nutty and more.",
                "What you drink against what you like, from your ratings.",
                "Process, roast and variety.",
                "How you brew, and where your cups usually land on the taste compass.",
                "A one-line summary of your taste.",
                "Something to try next."}) {
            TextView t = Ui.text(this, "·  " + s, 16);
            t.setPadding(0, 0, 0, Ui.dp(this, 6));
            body.addView(t, Ui.wide());
        }
        TextView tip = Ui.italic(this, "The more brews you rate and the more coffees have tasting notes, "
                + "the sharper it gets.", 15);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        body.addView(tip, Ui.wide());
    }

    // ---- the profile ---------------------------------------------------------------------------

    private void profile(LinearLayout body, Profile p) {
        // The summary first: a name for your taste and one sentence.
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.box(this, true, 0, 14, false));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        TextView type = Ui.bold(this, p.type, 24);
        type.setTextColor(Ui.PAPER);
        card.addView(type, Ui.wide());
        TextView summary = Ui.text(this, p.summary, 17);
        summary.setTextColor(Ui.PAPER);
        summary.setPadding(0, Ui.dp(this, 6), 0, 0);
        card.addView(summary, Ui.wide());
        TextView basis = Ui.text(this, "From " + p.coffees + " coffees, " + p.rated + " of them rated.", 14);
        basis.setTextColor(Ui.PAPER);
        basis.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(basis, Ui.wide());
        LinearLayout.LayoutParams cardLp = Ui.wide();
        cardLp.topMargin = Ui.dp(this, 14);
        body.addView(card, cardLp);

        for (Profile.Section s : p.sections) section(body, s);

        body.addView(Ui.header(this, "Try next"), Ui.wide());
        for (String t : p.tryNext) {
            TextView line = Ui.text(this, "→  " + t, 17);
            line.setPadding(0, 0, 0, Ui.dp(this, 10));
            body.addView(line, Ui.wide());
        }

        TextView note = Ui.italic(this, "Worked out on this phone from your own coffees. Flavours come from "
                + "the roasters' tasting notes; \"like\" comes from your ratings (each brew's stars, or the coffee's own).", 14);
        note.setPadding(0, Ui.dp(this, 16), 0, 0);
        body.addView(note, Ui.wide());
    }

    private void section(LinearLayout body, Profile.Section s) {
        body.addView(Ui.header(this, s.title), Ui.wide());
        int shown = Math.min(BARS, s.parts.size());
        int max = 1;
        for (int i = 0; i < shown; i++) max = Math.max(max, s.parts.get(i).count);
        for (int i = 0; i < shown; i++) bar(body, s.parts.get(i), max, s.total);
        if (s.parts.size() > shown) {
            int rest = s.parts.size() - shown;
            TextView more = Ui.italic(this, "and " + rest + " more", 14);
            more.setPadding(0, 0, 0, Ui.dp(this, 6));
            body.addView(more, Ui.wide());
        }
        for (String line : s.lines) {
            TextView t = Ui.text(this, line, 16);
            t.setPadding(0, Ui.dp(this, shown > 0 ? 4 : 0), 0, Ui.dp(this, 4));
            body.addView(t, Ui.wide());
        }
    }

    /** Label, a black bar as long as its share, and "3 · ★ 4.3". Detail (e.g. citrus, berry) below. */
    private void bar(LinearLayout body, Profile.Part part, int max, int total) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = Ui.oneLine(Ui.text(this, part.label, 16));
        row.addView(label, new LinearLayout.LayoutParams(Ui.dp(this, 104), Ui.WRAP));

        LinearLayout track = Ui.row(this);
        View fill = new View(this);
        fill.setBackground(Ui.box(this, true, 0, 3, false));
        float share = part.count / (float) max;
        track.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(this, 14), share));
        View empty = new View(this);
        track.addView(empty, new LinearLayout.LayoutParams(0, Ui.dp(this, 14), 1f - share + 0.0001f));
        row.addView(track, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        String value = String.valueOf(part.count);
        if (part.rated > 0) value += String.format(Locale.getDefault(), " · ★ %.1f", part.score);
        TextView v = Ui.text(this, value, 15);
        v.setGravity(Gravity.END);
        row.addView(v, Ui.gapLeft(this, new LinearLayout.LayoutParams(Ui.dp(this, 74), Ui.WRAP), 8));
        LinearLayout.LayoutParams lp = Ui.wide();
        lp.topMargin = Ui.dp(this, 6);
        body.addView(row, lp);

        if (!part.detail.isEmpty() && !(part.detail.size() == 1 && part.detail.get(0).equalsIgnoreCase(part.label))) {
            TextView d = Ui.italic(this, String.join(", ", part.detail), 14);
            d.setPadding(Ui.dp(this, 104), 0, 0, 0);
            body.addView(d, Ui.wide());
        }
    }
}
