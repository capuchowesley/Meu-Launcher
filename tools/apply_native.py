#!/usr/bin/env python3
"""Aplica o código nativo no projeto Android gerado pelo Capacitor.

Rode depois de `npx cap add android`, na raiz do projeto:
    python3 tools/apply_native.py            # com SMS (APK instalado fora da loja)
    python3 tools/apply_native.py --no-sms   # sem as permissões de SMS (versão para a Play Store)

O que o script garante no AndroidManifest.xml (é seguro rodar mais de uma vez,
inclusive alternando entre com/sem SMS):

- MainActivity como tela inicial: intent-filter MAIN + LAUNCHER + HOME + DEFAULT.
  Sem HOME/DEFAULT o Android nem oferece o app na lista de iniciadores padrão.
- launchMode singleTask + clearTaskOnLaunch + stateNotNeeded, o comportamento
  esperado de um launcher ao apertar o botão Início.
- Permissões: POST_NOTIFICATIONS, VIBRATE, Wi-Fi/rede, localização (runtime, só no comando location), lanterna; SEND/READ/RECEIVE_SMS (exceto --no-sms).
- NotificationService (acesso às notificações) e SmsReceiver (SMS recebidos).
- <queries> para enxergar os apps lançáveis e o iniciador padrão atual.
"""
import glob
import json
import os
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLAY = "--play" in sys.argv  # edição Google Play: sem SMS, sem tráfego http
NO_SMS = PLAY or "--no-sms" in sys.argv
ANDROID = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", ANDROID)
ET.register_namespace("tools", "http://schemas.android.com/tools")


def a(name):
    return "{%s}%s" % (ANDROID, name)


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
tree = ET.parse(mpath)
root = tree.getroot()
app = root.find("application")
if app is None:
    sys.exit("AndroidManifest.xml sem <application>; template inesperado.")


def ensure_permission(name):
    for el in root.findall("uses-permission"):
        if el.get(a("name")) == name:
            return
    el = ET.Element("uses-permission", {a("name"): name})
    root.insert(list(root).index(app), el)


def remove_permission(name):
    for el in root.findall("uses-permission"):
        if el.get(a("name")) == name:
            root.remove(el)


# privacidade: dados locais fora de backup; na edição Play, só https
app.set(a("allowBackup"), "false")
app.set(a("usesCleartextTraffic"), "false" if PLAY else "true")
ensure_permission("android.permission.POST_NOTIFICATIONS")
for perm in ("VIBRATE", "ACCESS_WIFI_STATE", "ACCESS_NETWORK_STATE",
             "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "FLASHLIGHT"):
    ensure_permission("android.permission." + perm)


def ensure_feature(name):
    for el in root.findall("uses-feature"):
        if el.get(a("name")) == name:
            el.set(a("required"), "false")
            return
    el = ET.Element("uses-feature", {a("name"): name, a("required"): "false"})
    root.insert(list(root).index(app), el)


for feature in ("android.hardware.camera.flash", "android.hardware.wifi",
                "android.hardware.bluetooth", "android.hardware.location"):
    ensure_feature(feature)
for perm in ("SEND_SMS", "READ_SMS", "RECEIVE_SMS"):
    full = "android.permission." + perm
    if NO_SMS:
        remove_permission(full)
    else:
        ensure_permission(full)

# <queries>: nomes dos apps que mandam notificação + quem é o iniciador padrão
queries = root.find("queries")
if queries is None:
    queries = ET.Element("queries")
    root.insert(list(root).index(app), queries)


def ensure_query(category):
    for intent in queries.findall("intent"):
        cats = [c.get(a("name")) for c in intent.findall("category")]
        if category in cats:
            return
    intent = ET.SubElement(queries, "intent")
    ET.SubElement(intent, "action", {a("name"): "android.intent.action.MAIN"})
    ET.SubElement(intent, "category", {a("name"): category})


ensure_query("android.intent.category.LAUNCHER")
ensure_query("android.intent.category.HOME")

# MainActivity: tela inicial de verdade
activity = None
for el in app.findall("activity"):
    if (el.get(a("name")) or "").endswith("MainActivity"):
        activity = el
        break
if activity is None:
    sys.exit("MainActivity não encontrada no AndroidManifest.xml.")

activity.set(a("exported"), "true")
activity.set(a("launchMode"), "singleTask")
activity.set(a("clearTaskOnLaunch"), "true")
activity.set(a("stateNotNeeded"), "true")
activity.set(a("resizeableActivity"), "true")
activity.set(a("windowSoftInputMode"), "adjustResize")

main_filter = None
for f in activity.findall("intent-filter"):
    actions = [x.get(a("name")) for x in f.findall("action")]
    if "android.intent.action.MAIN" in actions:
        main_filter = f
        break
if main_filter is None:
    main_filter = ET.SubElement(activity, "intent-filter")
    ET.SubElement(main_filter, "action", {a("name"): "android.intent.action.MAIN"})

have_cats = [c.get(a("name")) for c in main_filter.findall("category")]
for cat in (
    "android.intent.category.LAUNCHER",
    "android.intent.category.HOME",
    "android.intent.category.DEFAULT",
):
    if cat not in have_cats:
        ET.SubElement(main_filter, "category", {a("name"): cat})


def ensure_component(tag, class_name, attrs, action):
    for el in app.findall(tag):
        if (el.get(a("name")) or "").endswith(class_name):
            comp = el
            break
    else:
        comp = ET.SubElement(app, tag)
    comp.set(a("name"), "%s.%s" % (APP_ID, class_name))
    for k, v in attrs.items():
        comp.set(a(k), v)
    for f in comp.findall("intent-filter"):
        if action in [x.get(a("name")) for x in f.findall("action")]:
            return comp
    f = ET.SubElement(comp, "intent-filter")
    ET.SubElement(f, "action", {a("name"): action})
    return comp


def remove_component(tag, class_name):
    for el in app.findall(tag):
        if (el.get(a("name")) or "").endswith(class_name):
            app.remove(el)


ensure_component(
    "service",
    "NotificationService",
    {
        "exported": "true",
        "label": "Terminal Launcher",
        "permission": "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
    },
    "android.service.notification.NotificationListenerService",
)

if NO_SMS:
    remove_component("receiver", "SmsReceiver")
else:
    ensure_component(
        "receiver",
        "SmsReceiver",
        {"exported": "true", "permission": "android.permission.BROADCAST_SMS"},
        "android.provider.Telephony.SMS_RECEIVED",
    )

ET.indent(tree, space="    ")
tree.write(mpath, encoding="utf-8", xml_declaration=True)

print(
    "código nativo aplicado em",
    dest,
    "(sem SMS)" if NO_SMS else "(com SMS)",
    "+ tela inicial (HOME)",
)
