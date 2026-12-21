package __PACKAGE__;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import com.getcapacitor.JSObject;

/** Mostra no terminal os SMS que chegam enquanto o app está aberto (exige a permissão de receber SMS). */
public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        SmsMessage[] msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (msgs == null || msgs.length == 0) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage m : msgs) body.append(m.getMessageBody());
        LauncherPlugin p = LauncherPlugin.instance;
        if (p == null) return;
        JSObject o = new JSObject();
        o.put("from", msgs[0].getOriginatingAddress());
        o.put("body", body.toString());
        o.put("time", System.currentTimeMillis());
        p.emitSms(o);
    }
}
