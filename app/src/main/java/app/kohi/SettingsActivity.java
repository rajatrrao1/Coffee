package app.kohi;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Settings (was More). The top page lists Backup › and Two Tone › and has the volume-key switch;
 * each of those opens its own page. Your numbers moved to Profile.
 */
public class SettingsActivity extends EinkActivity {

    private String page = "";   // "", "backup" or "twotone"

    private static final int REQ_FOLDER = 1;
    private static final int REQ_OPEN = 2;

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String p = getIntent() == null ? null : getIntent().getStringExtra("page");
        page = p == null ? "" : p;
    }

    private void build() {
        int pad = Ui.dp(this, 16);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.PAPER);
        boolean top = page.isEmpty();
        String title = top ? "Settings" : page.equals("backup") ? "Backup" : "Two Tone";
        TextView back = Ui.pill(this, "‹ Settings", false, 16);
        back.setOnClickListener(v -> finish());
        if (top) {
            LinearLayout bar = Ui.row(this);
            bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 10));
            bar.addView(Ui.bold(this, title, 24), Ui.weight(1));
            root.addView(bar, Ui.wide());
        } else {
            root.addView(Ui.topBar(this, back, title, null), Ui.wide());
        }
        root.addView(Ui.rule(this));

        LinearLayout body = Ui.column(this);
        body.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 28));
        if (top) settings(body);
        else if (page.equals("backup")) backup(body);
        else twoTone(body);
        pager = Ui.scroller(this, body);
        root.addView(pager, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        if (top) root.addView(tabBar(SETTINGS), Ui.wide());
        setContentView(root);
    }

    // ---- the top page -----------------------------------------------------------------------

    private void settings(LinearLayout body) {
        Uri folder = Backup.folder(this);
        String backupState = folder == null ? "Off" : Backup.folderName(this);
        body.addView(Ui.navRow(this, "Backup", backupState, false, v -> open("backup")), Ui.wide());
        body.addView(Ui.navRow(this, "Two Tone", "", false, v -> open("twotone")), Ui.wide());
        LinearLayout.LayoutParams lp = Ui.wide();
        lp.topMargin = Ui.dp(this, 10);
        body.addView(Ui.check(this, "Volume keys turn pages", volumePages(this), on -> setVolumePages(this, on)), lp);
        TextView hint = Ui.italic(this, "On long screens the volume keys jump a whole page, which looks "
                + "cleaner on e-ink than scrolling.", 15);
        body.addView(hint, Ui.wide());
        TextView where = Ui.italic(this, "Your numbers (bags, cost, grams a day) are under Profile.", 15);
        where.setPadding(0, Ui.dp(this, 18), 0, 0);
        body.addView(where, Ui.wide());
    }

    private void open(String which) {
        Intent i = new Intent(this, SettingsActivity.class);
        i.putExtra("page", which);
        startActivity(i);
    }

    // ---- backup ---------------------------------------------------------------------------

    private void backup(LinearLayout body) {
        Uri folder = Backup.folder(this);
        LinearLayout box = Ui.column(this);
        box.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        line(box, "Folder", folder == null ? "Not chosen yet" : Backup.folderName(this));
        if (folder != null) {
            long last = Backup.lastSaved(this);
            String error = Backup.lastError(this);
            if (!error.isEmpty()) line(box, "Last try", "Failed: " + error);
            else if (last > 0) line(box, "Last saved", new SimpleDateFormat("d MMM yyyy, HH:mm",
                    Locale.getDefault()).format(new Date(last)));
        }
        body.addView(box, Ui.wide());

        if (folder == null) {
            TextView choose = Ui.pill(this, "Choose a folder", true, 16);
            choose.setOnClickListener(v -> chooseFolder());
            body.addView(choose, Ui.gapBelow(this, Ui.wide(), 6));
        } else {
            body.addView(Ui.check(this, "Update the copy after every change", Backup.auto(this),
                    on -> { Backup.setAuto(this, on); build(); }), Ui.wide());
            TextView save = Ui.pill(this, "Save the copy now", false, 16);
            save.setOnClickListener(v -> saveNow());
            body.addView(save, Ui.gapBelow(this, Ui.wide(), 6));
            body.addView(Ui.navRow(this, "Choose another folder", "", true, v -> chooseFolder()), Ui.wide());
        }
        body.addView(Ui.navRow(this, "Bring beans in from a file", "", true, v -> openFile()), Ui.wide());
        body.addView(Ui.navRow(this, "Send the list as text", "", true, v -> sendText()), Ui.wide());

        TextView about = Ui.text(this, "Coffee keeps a copy of all your beans as "
                + Backup.FILE_NAME + " in a folder you choose. The copy stays there even if "
                + "the app is removed, and Bring beans in from a file reads it back.", 15);
        about.setPadding(0, Ui.dp(this, 16), 0, 0);
        body.addView(about, Ui.wide());
        TextView iphone = Ui.text(this, "From the iPhone: copy its " + Backup.FILE_NAME + " to this phone and "
                + "choose Bring beans in from a file. Coffees on both phones keep the copy changed last, "
                + "with the brews from both. To see the bag photos too, copy the iPhone's "
                + Backup.PHOTOS + " folder into the folder above.", 15);
        iphone.setPadding(0, Ui.dp(this, 8), 0, 0);
        body.addView(iphone, Ui.wide());

        if (folder != null) {
            TextView stop = Ui.danger(this, "Stop saving a copy");
            stop.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setTitle("Stop saving a copy?")
                    .setMessage("The copy already in " + Backup.folderName(this) + " stays there; it just stops being updated.")
                    .setPositiveButton("Stop", (d, w) -> { Backup.forgetFolder(this); build(); })
                    .setNegativeButton("Keep saving", null)
                    .show());
            LinearLayout.LayoutParams lp = Ui.wide();
            lp.topMargin = Ui.dp(this, 28);
            body.addView(stop, lp);
        }
    }

    // ---- Two Tone -------------------------------------------------------------------------

    private void twoTone(LinearLayout body) {
        TextView intro = Ui.text(this, "Brews you log in the Two Tone launcher are read from "
                + TwoTone.FILE_NAME + " in the backup folder, and join the brew log of their "
                + "coffee. Coffee only reads that file; it never changes it. With the newest Two Tone "
                + "there is nothing to do here: it shares your coffee with Coffee directly.", 16);
        intro.setPadding(0, Ui.dp(this, 12), 0, 0);
        body.addView(intro, Ui.wide());
        if (Backup.folder(this) == null) {
            TextView t = Ui.italic(this, "For an older Two Tone: choose a backup folder first (Settings › Backup), the same one Two Tone uses.", 15);
            t.setPadding(0, Ui.dp(this, 8), 0, 0);
            body.addView(t, Ui.wide());
            return;
        }
        LinearLayout box = Ui.column(this);
        box.setPadding(0, Ui.dp(this, 12), 0, 0);
        String status = TwoTone.status(this);
        long when = TwoTone.lastRead(this);
        if (!status.isEmpty()) line(box, "Last read", new SimpleDateFormat("d MMM, HH:mm",
                Locale.getDefault()).format(new Date(when)));
        if (!status.isEmpty()) line(box, "Result", status);
        body.addView(box, Ui.wide());
        LinearLayout actions = Ui.column(this);
        actions.setPadding(0, Ui.dp(this, 10), 0, 0);
        button(actions, "Read Two Tone's brews now", false, () -> TwoTone.sync(this, true, this::build));
        body.addView(actions, Ui.wide());
    }

    private void button(LinearLayout parent, String label, boolean filled, Runnable action) {
        TextView t = Ui.pill(this, label, filled, 16);
        t.setOnClickListener(v -> action.run());
        parent.addView(t, Ui.gapBelow(this, Ui.wide(), 10));
    }

    private void chooseFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_FOLDER);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no folder chooser.");
        }
    }

    private void saveNow() {
        toast("Saving…");
        new Thread(() -> {
            String msg;
            try {
                Backup.saveNow(this);
                msg = "Saved " + Backup.FILE_NAME + " in " + Backup.folderName(this) + ".";
            } catch (Exception e) {
                msg = "Could not save: " + e.getMessage();
            }
            final String m = msg;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                toast(m);
                build();
            });
        }, "backup").start();
    }

    private void openFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_OPEN);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no app for opening files.");
        }
    }

    private void sendText() {
        if (Store.all(this).isEmpty()) {
            toast("There are no beans to send yet.");
            return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "My coffee beans");
        i.putExtra(Intent.EXTRA_TEXT, Store.asText(this));
        startActivity(Intent.createChooser(i, "Send the list"));
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == REQ_FOLDER) {
            try {
                Backup.setFolder(this, uri);
                saveNow();
            } catch (SecurityException e) {
                toast("The app was not allowed to use that folder. Try another one.");
            }
        } else if (request == REQ_OPEN) {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("no file");
                int n = Store.importJson(this, Store.readAll(in));
                toast("Brought in " + n + (n == 1 ? " coffee." : " coffees."));
            } catch (Exception e) {
                toast("That file is not a Coffee backup.");
            }
        }
        build();
    }

    private void line(LinearLayout body, String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);
        row.addView(Ui.text(this, label, 16), new LinearLayout.LayoutParams(Ui.dp(this, 118), Ui.WRAP));
        row.addView(Ui.bold(this, value, 17), Ui.weight(1));
        body.addView(row, Ui.gapBelow(this, Ui.wide(), 6));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
