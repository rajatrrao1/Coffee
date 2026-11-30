package app.kohi;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONObject;

/**
 * The direct link with the Two Tone launcher. Coffee keeps the beans and brews; Two Tone reads
 * them and saves its brews here, straight away, with no shared folder needed. Only apps
 * signed with your Coffee or Two Tone key may use it (app.kohi.permission.SHARE_COFFEE), so
 * nothing else on the phone can read or change your coffee.
 *
 * Calls (ContentResolver.call on content://app.kohi.share):
 *   "beans"            → "json": every bean with its brews, as in coffee-beans.json
 *   "putBrew"          ← "beanId", "json" (one brew); adds it, or replaces the one with its id
 *   "removeBrew"       ← "beanId", "brewId"
 *   "setBag"           ← "beanId", "opened" and/or "finishedOn" (day in ms, 0 = clear)
 *   "mergeTwoToneFile" ← "json": an old coffee-brews.json, to bring its brews in once
 * Each answers "ok" (true or false) and, when false, "error".
 */
public class CoffeeProvider extends ContentProvider {

    public static final String AUTHORITY = "app.kohi.share";
    static final String PERMISSION = "app.kohi.permission.SHARE_COFFEE";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context c = getContext();
        if (c == null) return null;
        if (c.checkCallingPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("Not allowed to read your coffee.");
        }
        Bundle out = new Bundle();
        Bundle in = extras == null ? new Bundle() : extras;
        try {
            switch (method) {
                case "beans":
                    out.putString("json", Store.exportJson(c));
                    break;
                case "putBrew": {
                    Bean bean = beanOf(c, in);
                    Brew brew = Brew.fromJson(new JSONObject(in.getString("json", "{}")));
                    brew.extras = new java.util.LinkedHashMap<>(brew.extras);
                    Methods.keepOnly(brew.extras, Methods.get(brew.method));
                    bean.putBrew(brew);
                    Store.save(c, bean);
                    out.putString("brewId", brew.id);
                    break;
                }
                case "removeBrew": {
                    Bean bean = beanOf(c, in);
                    Brew gone = bean.findBrew(in.getString("brewId"));
                    if (gone != null) {
                        TwoTone.deleted(c, gone);   // an old Two Tone brew must not come back from its file
                        bean.removeBrew(gone.id);
                        Store.save(c, bean);
                    }
                    break;
                }
                case "setBag": {
                    Bean bean = beanOf(c, in);
                    if (in.containsKey("opened")) bean.opened = in.getLong("opened");
                    if (in.containsKey("finishedOn")) bean.setFinished(in.getLong("finishedOn"));
                    Store.save(c, bean);
                    break;
                }
                case "mergeTwoToneFile": {
                    String json = in.getString("json", "");
                    out.putInt("changed", json.isEmpty() ? 0 : TwoTone.merge(c, json, ""));
                    break;
                }
                default:
                    throw new IllegalArgumentException("Unknown call: " + method);
            }
            out.putBoolean("ok", true);
        } catch (Exception e) {
            out.putBoolean("ok", false);
            out.putString("error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
        return out;
    }

    private static Bean beanOf(Context c, Bundle in) {
        Bean b = Store.find(c, in.getString("beanId"));
        if (b == null) throw new IllegalArgumentException("Those beans are no longer in Coffee.");
        return b;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
