#!/usr/bin/env python3
"""Gera os ícones do PWA, os ícones Android (mipmap), o splash e os gráficos da Play Store.

Uso (na raiz do projeto):
    pip install pillow
    python3 tools/make_icons.py

Para mudar as cores ou o desenho, edite BG, FG e a função glyph().
"""
import os
from PIL import Image, ImageDraw, ImageFont

BG = (18, 21, 26)       # #12151a
FG = (127, 184, 164)    # #7fb8a4
DIM = (123, 132, 148)   # #7b8494
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SS = 4  # supersampling para bordas suaves


def out(*parts):
    p = os.path.join(ROOT, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def glyph(d, cx, cy, box, color):
    """Desenha o símbolo ❯_ centralizado em (cx, cy) dentro de um quadrado de lado `box`."""
    def P(x, y):
        return (cx + (x - 0.5) * box, cy + (y - 0.5) * box)

    w = box * 0.11
    pts = [P(0.18, 0.24), P(0.46, 0.50), P(0.18, 0.76)]
    d.line(pts, fill=color, width=int(w), joint="curve")
    for x, y in (pts[0], pts[2]):
        d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=color)
    x0, y0 = P(0.54, 0.76)
    x1, _ = P(0.86, 0.76)
    d.rounded_rectangle([x0, y0 - w / 2, x1, y0 + w / 2], radius=w / 2, fill=color)


def make(size, kind):
    """kind: rounded | full | circle | fg"""
    s = size * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    box = {"rounded": 0.66, "full": 0.50, "circle": 0.58, "fg": 0.56}[kind] * s
    if kind == "rounded":
        d.rounded_rectangle([0, 0, s - 1, s - 1], radius=int(s * 0.22), fill=BG + (255,))
    elif kind == "full":
        d.rectangle([0, 0, s, s], fill=BG + (255,))
    elif kind == "circle":
        d.ellipse([0, 0, s - 1, s - 1], fill=BG + (255,))
    glyph(d, s / 2, s / 2, box, FG + (255,))
    return img.resize((size, size), Image.LANCZOS)


def font(size):
    for f in (
        "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationMono-Regular.ttf",
        "/System/Library/Fonts/Menlo.ttc",
        "C:/Windows/Fonts/consola.ttf",
    ):
        if os.path.exists(f):
            return ImageFont.truetype(f, size)
    return ImageFont.load_default()


# PWA
make(192, "rounded").save(out("www", "icons", "icon-192.png"))
make(512, "rounded").save(out("www", "icons", "icon-512.png"))
make(512, "full").save(out("www", "icons", "icon-maskable-512.png"))
make(180, "full").convert("RGB").save(out("www", "icons", "apple-touch-icon.png"))
make(32, "rounded").save(out("www", "icons", "favicon-32.png"))

# Android (legado, redondo e primeiro plano do ícone adaptativo)
densities = {"mdpi": (48, 108), "hdpi": (72, 162), "xhdpi": (96, 216), "xxhdpi": (144, 324), "xxxhdpi": (192, 432)}
for name, (legacy, fg) in densities.items():
    d = "mipmap-" + name
    make(legacy, "rounded").save(out("android-res", d, "ic_launcher.png"))
    make(legacy, "circle").save(out("android-res", d, "ic_launcher_round.png"))
    make(fg, "fg").save(out("android-res", d, "ic_launcher_foreground.png"))

ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
</adaptive-icon>
"""
for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
    with open(out("android-res", "mipmap-anydpi-v26", n), "w", encoding="utf-8") as f:
        f.write(ADAPTIVE)
with open(out("android-res", "values", "ic_launcher_background.xml"), "w", encoding="utf-8") as f:
    f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#12151A</color>\n</resources>\n')

# Splash de cor sólida (substitui o splash padrão do Capacitor)
Image.new("RGB", (16, 16), BG).save(out("branding", "splash.png"))

# Play Store: ícone 512 e gráfico de destaque 1024x500
make(512, "full").convert("RGB").save(out("branding", "play-icon-512.png"))
W, H = 1024 * 2, 500 * 2
fg = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(fg)
glyph(d, 300, H / 2, 420, FG)
d.text((560, 340), "Terminal Launcher", font=font(96), fill=(207, 213, 223))
d.text((564, 480), "atalhos, rede e comandos em um prompt", font=font(44), fill=DIM)
fg.resize((1024, 500), Image.LANCZOS).save(out("branding", "play-feature-graphic-1024x500.png"))

print("ícones gerados em", ROOT)
