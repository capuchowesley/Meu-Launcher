package __PACKAGE__;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * SMS recebidos (exige a permissão RECEIVE_SMS).
 * Guarda os últimos 50 no aparelho — assim os que chegam com o terminal
 * fechado aparecem na próxima abertura — e avisa na hora se ele estiver aberto.
 */
public class SmsReceiver extends BroadcastReceiver {

    static final String PREFS = "launcher_sms";
    static final int KEEP = 50;

    static synchronized JSONObject append(Context ctx, String from, String body, long time) throws Exception {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long id = p.getLong("seq", 0) + 1;
        JSONArray arr = new JSONArray(p.getString("items", "[]"));
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("from", from);
        o.put("body", body);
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

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        SmsMessage[] msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (msgs == null || msgs.length == 0) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage m : msgs) {
            String part = m.getMessageBody();
            if (part != null) body.append(part);
        }
        try {
            JSONObject o = append(
                ctx,
                msgs[0].getOriginatingAddress() == null ? "?" : msgs[0].getOriginatingAddress(),
                body.toString(),
                System.currentTimeMillis());
            LauncherPlugin p = LauncherPlugin.instance;
            if (p != null) p.emitSms(o);
        } catch (Exception ignored) {
        }
    }
}
