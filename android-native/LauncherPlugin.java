package __PACKAGE__;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.telephony.SmsManager;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Ponte entre o terminal (JavaScript) e o Android:
 * envio e leitura de SMS, permissões, avisos próprios e histórico das notificações espelhadas.
 */
@CapacitorPlugin(
    name = "Launcher",
    permissions = {
        @Permission(
            alias = "sms",
            strings = {
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_SMS,
                Manifest.permission.RECEIVE_SMS
            }
        )
    }
)
public class LauncherPlugin extends Plugin {

    static LauncherPlugin instance;
    static final String CHANNEL = "launcher_local";

    @Override
    public void load() {
        instance = this;
    }

    @Override
    protected void handleOnDestroy() {
        if (instance == this) instance = null;
    }

    /* ---------- chamados pelo serviço e pelo receiver ---------- */

    void emitNotification(JSONObject o) {
        try {
            notifyListeners("notification", JSObject.fromJSONObject(o), true);
        } catch (Exception ignored) {
        }
    }

    void emitSms(JSObject o) {
        notifyListeners("sms", o);
    }

    /* ---------- estado e permissões ---------- */

    private boolean smsGranted() {
        return getPermissionState("sms") == PermissionState.GRANTED;
    }

    private boolean listenerEnabled() {
        String s = Settings.Secure.getString(getContext().getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getContext().getPackageName());
    }

    private boolean noticesEnabled() {
        NotificationManager nm = (NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    @PluginMethod
    public void status(PluginCall call) {
        JSObject r = new JSObject();
        r.put("sms", smsGranted());
        r.put("notifications", noticesEnabled());
        r.put("listener", listenerEnabled());
        call.resolve(r);
    }

    @PluginMethod
    public void requestSms(PluginCall call) {
        if (smsGranted()) {
            status(call);
            return;
        }
        requestPermissionForAlias("sms", call, "smsPermissionResult");
    }

    @PermissionCallback
    private void smsPermissionResult(PluginCall call) {
        status(call);
    }

    @PluginMethod
    public void requestNotifications(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33
            && getActivity().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            getActivity().requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 7001);
        }
        call.resolve();
    }

    @PluginMethod
    public void openNotificationAccess(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + getContext().getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    /* ---------- SMS ---------- */

    @PluginMethod
    public void sendSms(PluginCall call) {
        String to = call.getString("to");
        String body = call.getString("body");
        if (to == null || !to.matches("\\+?[0-9]{3,15}") || body == null || body.isEmpty()) {
            call.reject("informe um número válido e o texto");
            return;
        }
        if (!smsGranted()) {
            call.reject("sem permissão de SMS");
            return;
        }
        try {
            SmsManager sm = Build.VERSION.SDK_INT >= 31
                ? getContext().getSystemService(SmsManager.class)
                : SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(body);
            if (parts.size() > 1) {
                sm.sendMultipartTextMessage(to, null, parts, null, null);
            } else {
                sm.sendTextMessage(to, null, body, null, null);
            }
            JSObject r = new JSObject();
            r.put("parts", parts.size());
            call.resolve(r);
        } catch (Exception e) {
            call.reject("falha ao enviar: " + e.getMessage());
        }
    }

    @PluginMethod
    public void listSms(PluginCall call) {
        if (!smsGranted()) {
            call.reject("sem permissão de SMS");
            return;
        }
        String box = "sent".equals(call.getString("box")) ? "sent" : "inbox";
        Integer asked = call.getInt("limit", 10);
        int limit = Math.max(1, Math.min(asked == null ? 10 : asked, 50));
        JSArray arr = new JSArray();
        try (Cursor c = getContext().getContentResolver().query(
            Uri.parse("content://sms/" + box),
            new String[] { "address", "body", "date" },
            null, null, "date DESC")) {
            int n = 0;
            while (c != null && n < limit && c.moveToNext()) {
                JSObject o = new JSObject();
                o.put("address", c.getString(0));
                o.put("body", c.getString(1));
                o.put("date", c.getLong(2));
                arr.put(o);
                n++;
            }
        } catch (Exception e) {
            call.reject("falha ao ler: " + e.getMessage());
            return;
        }
        JSObject r = new JSObject();
        r.put("messages", arr);
        call.resolve(r);
    }

    /* ---------- notificações ---------- */

    @PluginMethod
    public void postNotification(PluginCall call) {
        Context c = getContext();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.areNotificationsEnabled()) {
            call.reject("avisos bloqueados");
            return;
        }
        String title = call.getString("title", "launcher");
        String body = call.getString("body", "");
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Lembretes do launcher", NotificationManager.IMPORTANCE_DEFAULT));
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open != null) {
            b.setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        nm.notify((int) (System.currentTimeMillis() & 0x7fffffff), b.build());
        call.resolve();
    }

    @PluginMethod
    public void getNotifications(PluginCall call) {
        Long afterBoxed = call.getLong("after", 0L);
        long after = afterBoxed == null ? 0L : afterBoxed;
        JSArray out = new JSArray();
        try {
            JSONArray all = NotificationService.readAll(getContext());
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                if (o.optLong("id", 0) > after) out.put(o);
            }
        } catch (Exception ignored) {
        }
        JSObject r = new JSObject();
        r.put("items", out);
        call.resolve(r);
    }

    @PluginMethod
    public void clearNotifications(PluginCall call) {
        NotificationService.clear(getContext());
        call.resolve();
    }
}
