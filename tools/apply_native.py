#!/usr/bin/env python3
"""Aplica o código nativo (SMS e notificações) no projeto Android gerado pelo Capacitor.

Rode depois de `npx cap add android`, na raiz do projeto:
    python3 tools/apply_native.py            # com SMS (APK instalado fora da loja)
    python3 tools/apply_native.py --no-sms   # sem as permissões de SMS (versão para a Play Store)

O script é seguro para rodar mais de uma vez.
"""
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NO_SMS = "--no-sms" in sys.argv

with open(os.path.join(ROOT, "capacitor.config.json"), encoding="utf-8") as f:
    APP_ID = json.load(f)["appId"]

MAIN = os.path.join(ROOT, "android", "app", "src", "main")
if not os.path.isdir(MAIN):
    sys.exit("android/app/src/main não existe. Rode `npx cap add android` antes.")

# 1. Java: troca o MainActivity do template pelo nosso e copia o plugin, o serviço e o receiver
for old in glob.glob(os.path.join(MAIN, "**", "MainActivity.*"), recursive=True):
    os.remove(old)
dest = os.path.join(MAIN, "java", *APP_ID.split("."))
os.makedirs(dest, exist_ok=True)
for src in sorted(glob.glob(os.path.join(ROOT, "android-native", "*.java"))):
    with open(src, encoding="utf-8") as f:
        code = f.read().replace("__PACKAGE__", APP_ID)
    with open(os.path.join(dest, os.path.basename(src)), "w", encoding="utf-8") as f:
        f.write(code)

# 2. AndroidManifest.xml
mpath = os.path.join(MAIN, "AndroidManifest.xml")
with open(mpath, encoding="utf-8") as f:
    xml = f.read()

if "NotificationService" not in xml:
    perms = ['<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />']
    if not NO_SMS:
        perms += [
            '<uses-permission android:name="android.permission.SEND_SMS" />',
            '<uses-permission android:name="android.permission.READ_SMS" />',
            '<uses-permission android:name="android.permission.RECEIVE_SMS" />',
        ]
    # permite ler o nome dos apps que mandam notificação (apps com ícone de abrir)
    queries = (
        "<queries>\n"
        "        <intent>\n"
        '            <action android:name="android.intent.action.MAIN" />\n'
        '            <category android:name="android.intent.category.LAUNCHER" />\n'
        "        </intent>\n"
        "    </queries>"
    )
    components = (
        '<service\n'
        f'            android:name="{APP_ID}.NotificationService"\n'
        '            android:exported="true"\n'
        '            android:label="Terminal Launcher"\n'
        '            android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">\n'
        "            <intent-filter>\n"
        '                <action android:name="android.service.notification.NotificationListenerService" />\n'
        "            </intent-filter>\n"
        "        </service>\n"
    )
    if not NO_SMS:
        components += (
            "        <receiver\n"
            f'            android:name="{APP_ID}.SmsReceiver"\n'
            '            android:exported="true"\n'
            '            android:permission="android.permission.BROADCAST_SMS">\n'
            "            <intent-filter>\n"
            '                <action android:name="android.provider.Telephony.SMS_RECEIVED" />\n'
            "            </intent-filter>\n"
            "        </receiver>\n"
        )
    i = xml.index("<application")
    xml = xml[:i] + "\n    ".join(perms + [queries]) + "\n\n    " + xml[i:]
    j = xml.rindex("</application>")
    xml = xml[:j] + "    " + components + "    " + xml[j:]
    with open(mpath, "w", encoding="utf-8") as f:
        f.write(xml)

print("código nativo aplicado em", dest, "(sem SMS)" if NO_SMS else "(com SMS)")
