package __PACKAGE__;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lê as notificações dos outros apps (depois que o usuário libera o acesso nos Ajustes),
 * guarda as últimas 100 no aparelho e avisa o terminal quando ele está aberto.
 */
public class NotificationService extends NotificationListenerService {

    static final String PREFS = "launcher_notifs";
    static final int KEEP = 100;

    static synchronized JSONObject append(Context ctx, String app, String pkg, String title, String text, long time) throws Exception {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long id = p.getLong("seq", 0) + 1;
        JSONArray arr = new JSONArray(p.getString("items", "[]"));
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("app", app);
        o.put("pkg", pkg);
        o.put("title", title);
        o.put("text", text);
        o.put("time", time);
        arr.put(o);
        JSONArray kept = new JSONArray();
        for (int i = Math.max(0, arr.length() - KEEP); i < arr.length(); i++) kept.put(arr.get(i));
        p.edit().putLong("seq", id).putString("items", kept.toString()).apply();
        return o;
    }

    static synchronized JSONArray readAll(Context ctx) throws Exception {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new JSONArray(p.getString("items", "[]"));
    }

    static synchronized void clear(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("items", "[]").apply();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            if (pkg == null || pkg.equals(getPackageName())) return;
            Notification n = sbn.getNotification();
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
            Bundle ex = n.extras;
            if (ex == null) return;
            CharSequence t = ex.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence x = ex.getCharSequence(Notification.EXTRA_TEXT);
            if (x == null) x = ex.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (x == null) x = ex.getCharSequence(Notification.EXTRA_SUB_TEXT);
            if (t == null && x == null) return;

            String app = pkg;
            try {
                PackageManager pm = getPackageManager();
                app = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
            } catch (Exception ignored) {
            }

            JSONObject o = append(this, app, pkg,
                t == null ? "" : t.toString(),
                x == null ? "" : x.toString(),
                sbn.getPostTime());
            LauncherPlugin p = LauncherPlugin.instance;
            if (p != null) p.emitNotification(o);
        } catch (Exception ignored) {
        }
    }
}
