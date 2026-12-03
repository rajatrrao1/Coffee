package app.kohi;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A copy of every bean, kept as coffee-beans.json in a folder you choose (Documents, an SD
 * card, a synced folder…). It is rewritten after every change, so it survives uninstalling
 * the app, and Bring beans in from a file reads it back.
 */
public final class Backup {

    public static final String FILE_NAME = "coffee-beans.json";

    private static final String PREFS = "backup";
    private static final String KEY_FOLDER = "folder";
    private static final String KEY_AUTO = "auto";
    private static final String KEY_LAST = "last";
    private static final String KEY_ERROR = "error";

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();

    private Backup() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static Uri folder(Context c) {
        String s = prefs(c).getString(KEY_FOLDER, null);
        return s == null ? null : Uri.parse(s);
    }

    /** Remembers the folder picked in the system's folder chooser, and keeps the right to write there. */
    public static void setFolder(Context c, Uri tree) {
        int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        c.getContentResolver().takePersistableUriPermission(tree, flags);
        Uri old = folder(c);
        if (old != null && !old.equals(tree)) {
            try {
                c.getContentResolver().releasePersistableUriPermission(old, flags);
            } catch (SecurityException ignored) {
                // it had already gone
            }
        }
        prefs(c).edit().putString(KEY_FOLDER, tree.toString()).putBoolean(KEY_AUTO, true)
                .remove(KEY_ERROR).apply();
    }

    public static void forgetFolder(Context c) {
        prefs(c).edit().remove(KEY_FOLDER).remove(KEY_ERROR).apply();
    }

    /** The folder's name as the phone shows it, e.g. "Documents". */
    /** The iPhone app keeps bag photos in coffee-photos/ beside its backup. */
    public static final String PHOTOS = "coffee-photos";

    /**
     * A bag photo from the iPhone, if its coffee-photos folder was copied into the backup folder.
     * Returns null when there is no folder, no such photo, or it can't be read.
     */
    public static android.graphics.Bitmap photo(Context c, String name, int maxWidth) {
        Uri tree = folder(c);
        if (tree == null || name == null || name.isEmpty() || name.contains("/")) return null;
        try {
            String root = android.provider.DocumentsContract.getTreeDocumentId(tree);
            Uri doc = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, root + "/" + PHOTOS + "/" + name);
            android.graphics.BitmapFactory.Options size = new android.graphics.BitmapFactory.Options();
            size.inJustDecodeBounds = true;
            try (java.io.InputStream in = c.getContentResolver().openInputStream(doc)) {
                android.graphics.BitmapFactory.decodeStream(in, null, size);
            }
            if (size.outWidth <= 0) return null;
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = 1;
            while (size.outWidth / (opts.inSampleSize * 2) >= maxWidth) opts.inSampleSize *= 2;
            try (java.io.InputStream in = c.getContentResolver().openInputStream(doc)) {
                return android.graphics.BitmapFactory.decodeStream(in, null, opts);
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static String folderName(Context c) {
        Uri tree = folder(c);
        if (tree == null) return "";
        try {
            String id = DocumentsContract.getTreeDocumentId(tree);
            Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            try (Cursor cur = c.getContentResolver().query(doc,
                    new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (cur != null && cur.moveToFirst()) return cur.getString(0);
            }
            int colon = id.indexOf(':');
            return colon >= 0 ? id.substring(colon + 1) : id;
        } catch (Exception e) {
            return "the chosen folder";
        }
    }

    public static boolean auto(Context c) {
        return prefs(c).getBoolean(KEY_AUTO, true);
    }

    public static void setAuto(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_AUTO, on).apply();
        if (on) changed(c);
    }

    public static long lastSaved(Context c) {
        return prefs(c).getLong(KEY_LAST, 0);
    }

    public static String lastError(Context c) {
        return prefs(c).getString(KEY_ERROR, "");
    }

    /** Called after every change to the beans: refreshes the copy in the background. */
    public static void changed(Context c) {
        Context app = c.getApplicationContext();
        if (folder(app) == null || !auto(app)) return;
        WRITER.execute(() -> {
            try {
                saveNow(app);
            } catch (Exception ignored) {
                // saveNow has already noted what went wrong
            }
        });
    }

    /** Writes the copy straight away. Throws with a readable reason if it cannot. */
    public static synchronized void saveNow(Context c) throws Exception {
        Uri tree = folder(c);
        if (tree == null) throw new IllegalStateException("No folder is chosen yet.");
        // Never replace a copy that has coffees with an empty list: an empty app (after
        // reinstalling, say) would otherwise wipe the very backup it should be restored from.
        if (Store.all(c).isEmpty()) {
            note(c, "Nothing to save yet, so the copy in the folder was left as it is.");
            return;
        }
        try {
            byte[] data = Store.exportJson(c).getBytes(StandardCharsets.UTF_8);
            ContentResolver cr = c.getContentResolver();
            Uri file = findOrCreate(cr, tree);
            try {
                write(cr, file, "wt", data);
            } catch (Exception truncateNotSupported) {
                // Some storage apps cannot overwrite in place: replace the file instead.
                DocumentsContract.deleteDocument(cr, file);
                file = findOrCreate(cr, tree);
                write(cr, file, "w", data);
            }
            prefs(c).edit().putLong(KEY_LAST, System.currentTimeMillis()).remove(KEY_ERROR).apply();
        } catch (SecurityException e) {
            note(c, "The app may no longer write to that folder. Choose it again.");
            throw new Exception("The app may no longer write to that folder. Choose it again.", e);
        } catch (Exception e) {
            String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            note(c, why);
            throw new Exception(why, e);
        }
    }

    private static void note(Context c, String error) {
        prefs(c).edit().putString(KEY_ERROR, error).apply();
    }

    /** The coffees in the folder's copy, as text, or null if there is no readable copy. */
    public static String readCopy(Context c) {
        Uri tree = folder(c);
        if (tree == null) return null;
        try {
            Uri file = find(c.getContentResolver(), tree, FILE_NAME);
            if (file == null) return null;
            try (java.io.InputStream in = c.getContentResolver().openInputStream(file)) {
                return in == null ? null : Store.readAll(in);
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** How many coffees the folder's copy holds (0 if none or unreadable). */
    public static int countIn(String json) {
        if (json == null) return 0;
        try {
            String t = json.trim();
            org.json.JSONArray arr = t.startsWith("[") ? new org.json.JSONArray(t) : new org.json.JSONObject(t).getJSONArray("beans");
            return arr.length();
        } catch (Exception e) {
            return 0;
        }
    }

    /** The file with this name directly in the chosen folder, or null. */
    static Uri find(ContentResolver cr, Uri tree, String name) {
        String dirId = DocumentsContract.getTreeDocumentId(tree);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirId);
        try (Cursor cur = cr.query(children, new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            while (cur != null && cur.moveToNext()) {
                if (name.equals(cur.getString(1))) {
                    return DocumentsContract.buildDocumentUriUsingTree(tree, cur.getString(0));
                }
            }
        }
        return null;
    }

    private static Uri findOrCreate(ContentResolver cr, Uri tree) throws Exception {
        Uri found = find(cr, tree, FILE_NAME);
        if (found != null) return found;
        String dirId = DocumentsContract.getTreeDocumentId(tree);
        Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, dirId);
        Uri made = DocumentsContract.createDocument(cr, dir, "application/json", FILE_NAME);
        if (made == null) throw new Exception("Could not make " + FILE_NAME + " in that folder.");
        return made;
    }

    private static void write(ContentResolver cr, Uri file, String mode, byte[] data) throws Exception {
        try (OutputStream out = cr.openOutputStream(file, mode)) {
            if (out == null) throw new Exception("Could not open " + FILE_NAME + ".");
            out.write(data);
        }
    }
}
