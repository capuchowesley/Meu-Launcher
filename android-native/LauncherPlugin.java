package __PACKAGE__;

import android.Manifest;
import android.app.ActivityManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.IntentFilter;
import android.hardware.camera2.CameraManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.NetworkCapabilities;
import android.net.DhcpInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.telephony.SmsManager;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ponte entre o terminal (JavaScript) e o Android:
 * papel de iniciador padrão (tela inicial), apps instalados, acesso às notificações,
 * envio/leitura/recebimento de SMS e avisos próprios.
 *
 * Nenhuma dessas liberações pode ser concedida pelo app sozinho: o Android
 * exige a confirmação do usuário na tela do sistema. Este plugin abre a
 * tela certa de cada uma e informa o estado real depois.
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
        ),
        @Permission(
            alias = "notifications",
            strings = { Manifest.permission.POST_NOTIFICATIONS }
        ),
        @Permission(
            alias = "location",
            strings = {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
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

    @Override
    protected void handleOnResume() {
        // Voltou de uma tela de ajustes: avisa o terminal para reler o estado.
        try {
            notifyListeners("resume", statusObject());
        } catch (Exception ignored) {
        }
    }

    /* ---------- chamados pelo serviço e pelo receiver ---------- */

    void emitNotification(JSONObject o) {
        try {
            notifyListeners("notification", JSObject.fromJSONObject(o), true);
        } catch (Exception ignored) {
        }
    }

    void emitSms(JSONObject o) {
        try {
            notifyListeners("sms", JSObject.fromJSONObject(o), true);
        } catch (Exception ignored) {
        }
    }

    /* ---------- estado ---------- */

    private boolean granted(String permission) {
        return getContext().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean smsGranted() {
        return granted(Manifest.permission.SEND_SMS)
            && granted(Manifest.permission.READ_SMS)
            && granted(Manifest.permission.RECEIVE_SMS);
    }

    /** false na versão sem SMS (--no-sms, ex.: Play Store): nem adianta pedir. */
    private boolean smsDeclared() {
        try {
            PackageInfo info = getContext().getPackageManager()
                .getPackageInfo(getContext().getPackageName(), PackageManager.GET_PERMISSIONS);
            if (info.requestedPermissions == null) return false;
            for (String p : info.requestedPermissions) {
                if (Manifest.permission.SEND_SMS.equals(p)) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private boolean listenerEnabled() {
        String s = Settings.Secure.getString(
            getContext().getContentResolver(), "enabled_notification_listeners");
        if (s == null) return false;
        ComponentName mine = new ComponentName(getContext(), NotificationService.class);
        for (String flat : s.split(":")) {
            ComponentName cn = ComponentName.unflattenFromString(flat);
            if (mine.equals(cn)) return true;
        }
        return s.contains(getContext().getPackageName());
    }

    private boolean noticesEnabled() {
        NotificationManager nm = (NotificationManager)
            getContext().getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    private RoleManager roleManager() {
        if (Build.VERSION.SDK_INT < 29) return null;
        return (RoleManager) getContext().getSystemService(Context.ROLE_SERVICE);
    }

    private boolean homeRoleAvailable() {
        RoleManager rm = roleManager();
        return rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME);
    }

    private boolean isDefaultHome() {
        RoleManager rm = roleManager();
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
            return rm.isRoleHeld(RoleManager.ROLE_HOME);
        }
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = getContext().getPackageManager()
            .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null
            && getContext().getPackageName().equals(ri.activityInfo.packageName);
    }

    private JSObject statusObject() {
        JSObject r = new JSObject();
        r.put("home", isDefaultHome());
        r.put("homeAvailable", homeRoleAvailable());
        r.put("sms", smsGranted());
        r.put("smsDeclared", smsDeclared());
        r.put("smsSend", granted(Manifest.permission.SEND_SMS));
        r.put("smsRead", granted(Manifest.permission.READ_SMS));
        r.put("smsReceive", granted(Manifest.permission.RECEIVE_SMS));
        r.put("notifications", noticesEnabled());
        r.put("listener", listenerEnabled());
        return r;
    }

    @PluginMethod
    public void status(PluginCall call) {
        call.resolve(statusObject());
    }

    /* ---------- iniciador padrão (tela inicial) ---------- */

    @PluginMethod
    public void requestHome(PluginCall call) {
        if (isDefaultHome()) {
            call.resolve(statusObject());
            return;
        }
        RoleManager rm = roleManager();
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
            // Janela do sistema "Definir como app inicial padrão".
            startActivityForResult(call, rm.createRequestRoleIntent(RoleManager.ROLE_HOME), "homeResult");
            return;
        }
        openHomeSettings(call);
    }

    @PluginMethod
    public void openHomeSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
        try {
            startActivityForResult(call, i, "homeResult");
        } catch (Exception e) {
            try {
                startActivityForResult(call, new Intent(Settings.ACTION_SETTINGS), "homeResult");
            } catch (Exception e2) {
                call.reject("não foi possível abrir os ajustes de tela inicial");
            }
        }
    }

    @ActivityCallback
    private void homeResult(PluginCall call, ActivityResult result) {
        if (call != null) call.resolve(statusObject());
    }

    /* ---------- SMS ---------- */

    @PluginMethod
    public void requestSms(PluginCall call) {
        if (smsGranted() || !smsDeclared()) {
            call.resolve(statusObject());
            return;
        }
        requestPermissionForAlias("sms", call, "smsPermissionResult");
    }

    @PermissionCallback
    private void smsPermissionResult(PluginCall call) {
        call.resolve(statusObject());
    }

    /* ---------- notificações ---------- */

    @PluginMethod
    public void requestNotifications(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33 || noticesEnabled()) {
            call.resolve(statusObject());
            return;
        }
        requestPermissionForAlias("notifications", call, "notificationsPermissionResult");
    }

    @PermissionCallback
    private void notificationsPermissionResult(PluginCall call) {
        call.resolve(statusObject());
    }

    @PluginMethod
    public void openNotificationAccess(PluginCall call) {
        // Android 11+: abre direto a página deste app dentro de "Acesso a notificações".
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS");
                i.putExtra(
                    "android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME",
                    new ComponentName(getContext(), NotificationService.class).flattenToString());
                startActivityForResult(call, i, "settingsResult");
                return;
            } catch (Exception ignored) {
            }
        }
        try {
            startActivityForResult(
                call, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "settingsResult");
        } catch (Exception e) {
            call.reject("não foi possível abrir o acesso às notificações");
        }
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        Intent i = new Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + getContext().getPackageName()));
        try {
            startActivityForResult(call, i, "settingsResult");
        } catch (Exception e) {
            call.reject("não foi possível abrir os ajustes do app");
        }
    }

    @ActivityCallback
    private void settingsResult(PluginCall call, ActivityResult result) {
        if (call != null) call.resolve(statusObject());
    }

    /* ---------- apps instalados ---------- */

    /**
     * Apps que aparecem na tela inicial do aparelho (MAIN + LAUNCHER).
     * A visibilidade vem do <queries> do manifesto, sem permissão extra.
     */
    @PluginMethod
    public void listApps(PluginCall call) {
        PackageManager pm = getContext().getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(main, 0);
        JSArray arr = new JSArray();
        Set<String> seen = new HashSet<>();
        List<JSObject> items = new ArrayList<>();
        for (ResolveInfo ri : found) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || pkg.equals(getContext().getPackageName())) continue;
            if (!seen.add(pkg)) continue;
            CharSequence label = ri.loadLabel(pm);
            JSObject o = new JSObject();
            o.put("label", label == null ? pkg : label.toString());
            o.put("package", pkg);
            o.put("activity", ri.activityInfo.name);
            items.add(o);
        }
        Collections.sort(items, new Comparator<JSObject>() {
            @Override
            public int compare(JSObject a, JSObject b) {
                return String.CASE_INSENSITIVE_ORDER.compare(
                    a.optString("label", ""), b.optString("label", ""));
            }
        });
        for (JSObject o : items) arr.put(o);
        JSObject r = new JSObject();
        r.put("apps", arr);
        call.resolve(r);
    }

    @PluginMethod
    public void launchApp(PluginCall call) {
        String pkg = call.getString("package");
        String activity = call.getString("activity");
        if (pkg == null || pkg.isEmpty()) {
            call.reject("informe o pacote do app");
            return;
        }
        try {
            Intent i;
            if (activity != null && !activity.isEmpty()) {
                i = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(pkg, activity));
            } else {
                i = getContext().getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) {
                    call.reject("app não encontrado ou sem tela inicial");
                    return;
                }
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            getContext().startActivity(i);
            JSObject r = new JSObject();
            r.put("launched", true);
            r.put("package", pkg);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("não foi possível abrir o app: " + e.getMessage());
        }
    }

    /* ---------- aparelho: bateria, sistema, hardware ---------- */

    @PluginMethod
    public void batteryInfo(PluginCall call) {
        try {
            BatteryManager bm = (BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
            Intent i = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            JSObject r = new JSObject();
            r.put("level", bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY));
            int status = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            r.put("charging", status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
            r.put("full", status == BatteryManager.BATTERY_STATUS_FULL);
            int plugged = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            r.put("plugged", plugged == BatteryManager.BATTERY_PLUGGED_AC ? "tomada"
                : plugged == BatteryManager.BATTERY_PLUGGED_USB ? "USB"
                : plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ? "sem fio" : "");
            if (i != null) {
                r.put("tempC", i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0);
                r.put("voltageMv", i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));
                int health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                r.put("health", health == BatteryManager.BATTERY_HEALTH_GOOD ? "boa"
                    : health == BatteryManager.BATTERY_HEALTH_OVERHEAT ? "superaquecendo"
                    : health == BatteryManager.BATTERY_HEALTH_DEAD ? "morta"
                    : health == BatteryManager.BATTERY_HEALTH_COLD ? "fria" : "desconhecida");
                r.put("technology", i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY));
            }
            call.resolve(r);
        } catch (Exception e) {
            call.reject("bateria: " + e.getMessage());
        }
    }

    @PluginMethod
    public void sysInfo(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("model", Build.MODEL);
            r.put("manufacturer", Build.MANUFACTURER);
            r.put("device", Build.DEVICE);
            r.put("android", Build.VERSION.RELEASE);
            r.put("sdk", Build.VERSION.SDK_INT);
            r.put("uptimeMs", SystemClock.elapsedRealtime());
            ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                r.put("ramTotal", mi.totalMem);
                r.put("ramFree", mi.availMem);
            }
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            r.put("storageTotal", fs.getTotalBytes());
            r.put("storageFree", fs.getAvailableBytes());
            try {
                PackageInfo pi = getContext().getPackageManager()
                    .getPackageInfo(getContext().getPackageName(), 0);
                r.put("appVersion", pi.versionName);
                r.put("package", getContext().getPackageName());
            } catch (Exception ignored) {
            }
            call.resolve(r);
        } catch (Exception e) {
            call.reject("sistema: " + e.getMessage());
        }
    }

    private String flashCameraId;
    private boolean flashOn;

    @PluginMethod
    public void flash(PluginCall call) {
        String action = call.getString("action", "toggle");
        try {
            CameraManager cm = (CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) {
                call.reject("lanterna indisponível");
                return;
            }
            if (flashCameraId == null) {
                for (String id : cm.getCameraIdList()) {
                    Boolean hasFlash = cm.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (Boolean.TRUE.equals(hasFlash)) {
                        flashCameraId = id;
                        break;
                    }
                }
            }
            if (flashCameraId == null) {
                call.reject("este aparelho não tem lanterna");
                return;
            }
            boolean target = "on".equals(action) || ("toggle".equals(action) && !flashOn);
            cm.setTorchMode(flashCameraId, target);
            flashOn = target;
            JSObject r = new JSObject();
            r.put("on", flashOn);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("lanterna: " + e.getMessage());
        }
    }

    @PluginMethod
    public void vibrate(PluginCall call) {
        int ms = call.getInt("ms", 200);
        if (ms < 10) ms = 10;
        if (ms > 5000) ms = 5000;
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) {
                call.reject("sem vibrador");
                return;
            }
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            JSObject r = new JSObject();
            r.put("ms", ms);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("vibrar: " + e.getMessage());
        }
    }

    @PluginMethod
    public void volume(PluginCall call) {
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            String action = call.getString("action", "status");
            int stream = AudioManager.STREAM_MUSIC;
            String streamName = call.getString("stream", "music");
            if ("ring".equals(streamName)) stream = AudioManager.STREAM_RING;
            else if ("alarm".equals(streamName)) stream = AudioManager.STREAM_ALARM;
            else if ("notification".equals(streamName)) stream = AudioManager.STREAM_NOTIFICATION;
            int max = am.getStreamMaxVolume(stream);
            if ("set".equals(action)) {
                int pct = call.getInt("value", 50);
                if (pct < 0) pct = 0;
                if (pct > 100) pct = 100;
                am.setStreamVolume(stream, Math.round(max * pct / 100f), AudioManager.FLAG_SHOW_UI);
            } else if ("up".equals(action)) {
                am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
            } else if ("down".equals(action)) {
                am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
            } else if ("mute".equals(action)) {
                am.adjustStreamVolume(stream, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
            }
            JSObject r = new JSObject();
            r.put("music", pct(am, AudioManager.STREAM_MUSIC));
            r.put("ring", pct(am, AudioManager.STREAM_RING));
            r.put("alarm", pct(am, AudioManager.STREAM_ALARM));
            r.put("notification", pct(am, AudioManager.STREAM_NOTIFICATION));
            r.put("muted", am.isStreamMute(stream));
            call.resolve(r);
        } catch (Exception e) {
            call.reject("volume: " + e.getMessage());
        }
    }

    private int pct(AudioManager am, int stream) {
        int max = am.getStreamMaxVolume(stream);
        return max == 0 ? 0 : Math.round(100f * am.getStreamVolume(stream) / max);
    }

    @PluginMethod
    public void brightness(PluginCall call) {
        try {
            String action = call.getString("action", "status");
            boolean canWrite = Settings.System.canWrite(getContext());
            if ("set".equals(action) || "auto".equals(action)) {
                if (!canWrite) {
                    Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getContext().getPackageName()));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                    call.reject("libere \"Modificar configurações do sistema\" para o Terminal Launcher e tente de novo");
                    return;
                }
                if ("auto".equals(action)) {
                    Settings.System.putInt(getContext().getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
                } else {
                    int pct = call.getInt("value", 50);
                    if (pct < 1) pct = 1;
                    if (pct > 100) pct = 100;
                    Settings.System.putInt(getContext().getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                    Settings.System.putInt(getContext().getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, Math.round(255 * pct / 100f));
                }
            }
            int mode = Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
            int value = Settings.System.getInt(getContext().getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS, 128);
            JSObject r = new JSObject();
            r.put("percent", Math.round(100f * value / 255f));
            r.put("auto", mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
            r.put("canWrite", canWrite);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("brilho: " + e.getMessage());
        }
    }

    @PluginMethod
    public void openSettings(PluginCall call) {
        String section = call.getString("section", "");
        try {
            Intent i;
            switch (section) {
                case "wifi":
                    i = new Intent(Settings.Panel.ACTION_WIFI);
                    break;
                case "bluetooth":
                    i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
                    break;
                case "location":
                    i = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                    break;
                case "sound":
                    i = new Intent(Settings.ACTION_SOUND_SETTINGS);
                    break;
                case "display":
                    i = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                    break;
                case "apps":
                    i = new Intent(Settings.ACTION_APPLICATION_SETTINGS);
                    break;
                case "keyboard":
                    i = new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS);
                    break;
                case "developer":
                    i = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                    break;
                case "battery":
                    i = new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS);
                    break;
                case "rate":
                    try {
                        i = new Intent(Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=" + getContext().getPackageName()));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        getContext().startActivity(i);
                        call.resolve(new JSObject().put("opened", true));
                        return;
                    } catch (Exception e) {
                        i = new Intent(Intent.ACTION_VIEW, Uri.parse(
                            "https://play.google.com/store/apps/details?id=" + getContext().getPackageName()));
                    }
                    break;
                default:
                    i = new Intent(Settings.ACTION_SETTINGS);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve(new JSObject().put("opened", true));
        } catch (Exception e) {
            call.reject("ajustes: " + e.getMessage());
        }
    }

    @PluginMethod
    public void bluetoothInfo(PluginCall call) {
        JSObject r = new JSObject();
        try {
            BluetoothManager bm = (BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
            r.put("available", adapter != null);
            r.put("enabled", adapter != null && adapter.isEnabled());
        } catch (SecurityException e) {
            r.put("available", true);
            r.put("enabled", false);
            r.put("needsPermission", true);
        } catch (Exception e) {
            r.put("available", false);
            r.put("enabled", false);
        }
        call.resolve(r);
    }

    @PluginMethod
    public void networkInfo(PluginCall call) {
        JSObject r = new JSObject();
        try {
            ConnectivityManager cm = (ConnectivityManager) getContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network network = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
            String type = "sem rede";
            if (caps != null) {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) type = "wifi";
                else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) type = "dados móveis";
                else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) type = "cabo";
                else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) type = "VPN";
            }
            r.put("type", type);
            r.put("online", caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET));
            if (network != null) {
                LinkProperties lp = cm.getLinkProperties(network);
                if (lp != null) {
                    JSArray ips = new JSArray();
                    for (android.net.LinkAddress la : lp.getLinkAddresses()) {
                        ips.put(la.getAddress().getHostAddress());
                    }
                    r.put("ips", ips);
                    JSArray dns = new JSArray();
                    for (InetAddress d : lp.getDnsServers()) dns.put(d.getHostAddress());
                    r.put("dns", dns);
                    for (android.net.RouteInfo route : lp.getRoutes()) {
                        if (route.isDefaultRoute() && route.getGateway() != null) {
                            r.put("gateway", route.getGateway().getHostAddress());
                            break;
                        }
                    }
                }
            }
            WifiManager wm = (WifiManager) getContext().getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                r.put("wifiEnabled", wm.isWifiEnabled());
                WifiInfo info = wm.getConnectionInfo();
                if (info != null) {
                    String ssid = info.getSSID();
                    if (ssid != null) ssid = ssid.replace("\"", "");
                    r.put("ssid", ssid);
                    r.put("rssi", info.getRssi());
                    r.put("linkSpeedMbps", info.getLinkSpeed());
                    int ip = info.getIpAddress();
                    if (ip != 0) {
                        r.put("wifiIp", (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "."
                            + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff));
                    }
                }
                DhcpInfo dhcp = wm.getDhcpInfo();
                if (dhcp != null && dhcp.gateway != 0) {
                    int g = dhcp.gateway;
                    r.put("gateway", (g & 0xff) + "." + ((g >> 8) & 0xff) + "."
                        + ((g >> 16) & 0xff) + "." + ((g >> 24) & 0xff));
                }
            }
        } catch (Exception e) {
            r.put("error", e.getMessage());
        }
        call.resolve(r);
    }

    @PluginMethod
    public void locationInfo(PluginCall call) {
        boolean granted = getContext().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
            || getContext().checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            requestPermissionForAlias("location", call, "locationPermissionCallback");
            return;
        }
        resolveLocation(call);
    }

    @PermissionCallback
    private void locationPermissionCallback(PluginCall call) {
        boolean granted = getContext().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED
            || getContext().checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            call.reject("localização não liberada");
            return;
        }
        resolveLocation(call);
    }

    private void resolveLocation(final PluginCall call) {
        try {
            LocationManager lm = (LocationManager) getContext().getSystemService(Context.LOCATION_SERVICE);
            JSObject r = new JSObject();
            r.put("gps", lm.isProviderEnabled(LocationManager.GPS_PROVIDER));
            r.put("network", lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER));
            Location best = null;
            for (String provider : lm.getProviders(true)) {
                try {
                    Location loc = lm.getLastKnownLocation(provider);
                    if (loc != null && (best == null || loc.getTime() > best.getTime())) best = loc;
                } catch (SecurityException ignored) {
                }
            }
            if (best != null) {
                r.put("lat", best.getLatitude());
                r.put("lng", best.getLongitude());
                r.put("accuracyM", best.getAccuracy());
                r.put("time", best.getTime());
                r.put("provider", best.getProvider());
            }
            call.resolve(r);
        } catch (Exception e) {
            call.reject("localização: " + e.getMessage());
        }
    }

    @PluginMethod
    public void clearLocalData(PluginCall call) {
        // apaga históricos guardados no aparelho (notificações e SMS recebidos)
        for (String prefs : new String[] {"launcher_notifs", "launcher_sms"}) {
            getContext().getSharedPreferences(prefs, Context.MODE_PRIVATE)
                .edit().clear().apply();
        }
        JSObject ret = new JSObject();
        ret.put("cleared", true);
        call.resolve(ret);
    }

    @PluginMethod
    public void shareText(PluginCall call) {
        String text = call.getString("text", "");
        if (text.isEmpty()) {
            call.reject("informe o texto");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(i, "Compartilhar");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            call.resolve(new JSObject().put("shared", true));
        } catch (Exception e) {
            call.reject("compartilhar: " + e.getMessage());
        }
    }

    @PluginMethod
    public void uninstallApp(PluginCall call) {
        String pkg = call.getString("package");
        if (pkg == null || pkg.isEmpty()) {
            call.reject("informe o pacote");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve(new JSObject().put("opened", true));
        } catch (Exception e) {
            call.reject("desinstalar: " + e.getMessage());
        }
    }

    @PluginMethod
    public void mediaKey(PluginCall call) {
        String key = call.getString("key", "playpause");
        int code;
        switch (key) {
            case "next": code = KeyEvent.KEYCODE_MEDIA_NEXT; break;
            case "prev": code = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
            case "stop": code = KeyEvent.KEYCODE_MEDIA_STOP; break;
            case "play": code = KeyEvent.KEYCODE_MEDIA_PLAY; break;
            case "pause": code = KeyEvent.KEYCODE_MEDIA_PAUSE; break;
            default: code = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        }
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            long now = SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
            call.resolve(new JSObject().put("sent", key));
        } catch (Exception e) {
            call.reject("música: " + e.getMessage());
        }
    }

    @PluginMethod
    public void showKeyboard(PluginCall call) {
        try {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    InputMethodManager imm = (InputMethodManager) getContext()
                        .getSystemService(Context.INPUT_METHOD_SERVICE);
                    android.view.View view = getActivity().getCurrentFocus();
                    if (imm != null && view != null) {
                        imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
                    }
                });
            }
            call.resolve(new JSObject().put("shown", true));
        } catch (Exception e) {
            call.reject("teclado: " + e.getMessage());
        }
    }

    @PluginMethod
    public void exitApp(PluginCall call) {
        boolean restart = Boolean.TRUE.equals(call.getBoolean("restart", false));
        try {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (restart) getActivity().recreate();
                    else getActivity().moveTaskToBack(true);
                });
            }
            call.resolve(new JSObject().put("done", true));
        } catch (Exception e) {
            call.reject("sair: " + e.getMessage());
        }
    }

    /* ---------- rede real: http, tcp, portas, lan ---------- */

    @PluginMethod
    public void httpGet(final PluginCall call) {
        final String url = call.getString("url");
        final int maxBytes = call.getInt("maxBytes", 200000);
        if (url == null || url.isEmpty()) {
            call.reject("informe a URL");
            return;
        }
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                long t0 = System.currentTimeMillis();
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "TerminalLauncher/1.4");
                int status = conn.getResponseCode();
                InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                StringBuilder body = new StringBuilder();
                if (in != null) {
                    BufferedReader reader = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                    char[] buf = new char[4096];
                    int n;
                    while ((n = reader.read(buf)) > 0 && body.length() < maxBytes) {
                        body.append(buf, 0, Math.min(n, maxBytes - body.length()));
                    }
                    reader.close();
                }
                JSObject r = new JSObject();
                r.put("status", status);
                r.put("contentType", conn.getContentType());
                r.put("finalUrl", conn.getURL().toString());
                r.put("body", body.toString());
                r.put("timeMs", System.currentTimeMillis() - t0);
                call.resolve(r);
            } catch (Exception e) {
                call.reject("http: " + e.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    @PluginMethod
    public void tcpPing(final PluginCall call) {
        final String host = call.getString("host");
        final int port = call.getInt("port", 443);
        final int count = Math.min(10, Math.max(1, call.getInt("count", 4)));
        if (host == null || host.isEmpty()) {
            call.reject("informe o host");
            return;
        }
        new Thread(() -> {
            JSArray times = new JSArray();
            String ip = "";
            try {
                InetAddress addr = InetAddress.getByName(host);
                ip = addr.getHostAddress();
                for (int i = 0; i < count; i++) {
                    long t0 = System.nanoTime();
                    try (Socket socket = new Socket()) {
                        socket.connect(new InetSocketAddress(addr, port), 3000);
                        times.put((System.nanoTime() - t0) / 1000000.0);
                    } catch (Exception e) {
                        times.put(-1);
                    }
                }
            } catch (Exception e) {
                call.reject("tcping: " + e.getMessage());
                return;
            }
            JSObject r = new JSObject();
            r.put("host", host);
            r.put("ip", ip);
            r.put("port", port);
            r.put("times", times);
            call.resolve(r);
        }).start();
    }

    @PluginMethod
    public void portScan(final PluginCall call) {
        final String host = call.getString("host");
        if (host == null || host.isEmpty()) {
            call.reject("informe o host");
            return;
        }
        new Thread(() -> {
            try {
                InetAddress addr = InetAddress.getByName(host);
                int[] ports = {21, 22, 23, 25, 53, 80, 110, 143, 443, 445, 993, 995,
                    3306, 3389, 5432, 5900, 8080, 8443, 27017};
                JSArray open = new JSArray();
                for (int port : ports) {
                    try (Socket socket = new Socket()) {
                        socket.connect(new InetSocketAddress(addr, port), 700);
                        open.put(port);
                    } catch (Exception ignored) {
                    }
                }
                JSObject r = new JSObject();
                r.put("host", host);
                r.put("ip", addr.getHostAddress());
                r.put("open", open);
                call.resolve(r);
            } catch (Exception e) {
                call.reject("portscan: " + e.getMessage());
            }
        }).start();
    }

    @PluginMethod
    public void lanScan(final PluginCall call) {
        new Thread(() -> {
            try {
                WifiManager wm = (WifiManager) getContext().getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
                int ipInt = wm == null ? 0 : wm.getConnectionInfo().getIpAddress();
                if (ipInt == 0) {
                    call.reject("sem Wi-Fi conectado para varrer a rede local");
                    return;
                }
                String base = (ipInt & 0xff) + "." + ((ipInt >> 8) & 0xff) + "."
                    + ((ipInt >> 16) & 0xff) + ".";
                int self = (ipInt >> 24) & 0xff;
                final JSArray hosts = new JSArray();
                List<Thread> threads = new ArrayList<>();
                for (int i = 1; i < 255; i++) {
                    if (i == self) continue;
                    final String ip = base + i;
                    Thread t = new Thread(() -> {
                        try {
                            InetAddress addr = InetAddress.getByName(ip);
                            long t0 = System.nanoTime();
                            if (addr.isReachable(400)) {
                                JSObject o = new JSObject();
                                o.put("ip", ip);
                                o.put("ms", (System.nanoTime() - t0) / 1000000.0);
                                synchronized (hosts) {
                                    hosts.put(o);
                                }
                            }
                        } catch (Exception ignored) {
                        }
                    });
                    threads.add(t);
                    t.start();
                    if (threads.size() >= 64) {
                        for (Thread th : threads) th.join();
                        threads.clear();
                    }
                }
                for (Thread th : threads) th.join();
                JSObject r = new JSObject();
                r.put("self", base + self);
                r.put("hosts", hosts);
                call.resolve(r);
            } catch (Exception e) {
                call.reject("lanscan: " + e.getMessage());
            }
        }).start();
    }

    @PluginMethod
    public void netstat(PluginCall call) {
        JSObject r = new JSObject();
        try {
            int tcp = 0, udp = 0, established = 0, listen = 0;
            JSArray remotes = new JSArray();
            for (String path : new String[]{"/proc/net/tcp", "/proc/net/tcp6",
                    "/proc/net/udp", "/proc/net/udp6"}) {
                try {
                    BufferedReader reader = new BufferedReader(new FileReader(path));
                    String line;
                    boolean first = true;
                    while ((line = reader.readLine()) != null) {
                        if (first) {
                            first = false;
                            continue;
                        }
                        String[] parts = line.trim().split("\\s+");
                        if (parts.length < 4) continue;
                        boolean isTcp = path.contains("tcp");
                        if (isTcp) tcp++; else udp++;
                        String state = parts[3];
                        if ("01".equals(state)) established++;
                        if ("0A".equals(state)) listen++;
                        if (isTcp && "01".equals(state) && remotes.length() < 15) {
                            String remote = parts[2];
                            int colon = remote.lastIndexOf(':');
                            if (colon > 0 && remote.length() <= 13) {
                                long addr = Long.parseLong(remote.substring(0, colon), 16);
                                int port = Integer.parseInt(remote.substring(colon + 1), 16);
                                String ip = (addr & 0xff) + "." + ((addr >> 8) & 0xff) + "."
                                    + ((addr >> 16) & 0xff) + "." + ((addr >> 24) & 0xff);
                                if (!"0.0.0.0".equals(ip)) remotes.put(ip + ":" + port);
                            }
                        }
                    }
                    reader.close();
                } catch (Exception ignored) {
                }
            }
            r.put("tcp", tcp);
            r.put("udp", udp);
            r.put("established", established);
            r.put("listen", listen);
            r.put("remotes", remotes);
        } catch (Exception e) {
            r.put("error", e.getMessage());
        }
        call.resolve(r);
    }

    /* ---------- enviar e ler SMS ---------- */

    @PluginMethod
    public void sendSms(PluginCall call) {
        String to = call.getString("to");
        String body = call.getString("body");
        if (to == null || !to.matches("\\+?[0-9]{3,15}") || body == null || body.isEmpty()) {
            call.reject("informe um número válido e o texto");
            return;
        }
        if (!granted(Manifest.permission.SEND_SMS)) {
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
        if (!granted(Manifest.permission.READ_SMS)) {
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

    /** SMS que chegaram com o app fechado (guardados pelo SmsReceiver). */
    @PluginMethod
    public void getReceivedSms(PluginCall call) {
        Long afterBoxed = call.getLong("after", 0L);
        long after = afterBoxed == null ? 0L : afterBoxed;
        JSArray out = new JSArray();
        try {
            JSONArray all = SmsReceiver.readAll(getContext());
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

    /* ---------- avisos próprios e histórico espelhado ---------- */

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
        nm.createNotificationChannel(new NotificationChannel(
            CHANNEL, "Lembretes do launcher", NotificationManager.IMPORTANCE_DEFAULT));
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open != null) {
            b.setContentIntent(PendingIntent.getActivity(
                c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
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
