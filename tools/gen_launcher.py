#!/usr/bin/env python3
"""Generates the HisabBook adaptive launcher icon (vector drawables + manifest-ready mipmap XML) and a preview.

The mark is an original "HB" monogram: an H whose right stem is shared with a B. The H crossbar is the burnt-orange
accent (it reads as a ledger line). 108x108 adaptive viewport; everything important sits inside the 66x66 safe zone
(x and y from 21 to 87) so no launcher mask can crop it.

  python3 tools/gen_launcher.py   -> writes res/drawable + res/mipmap-anydpi-v26, and /tmp/launcher_preview.html
"""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app/src/main/res")

STEM_W = 2 * 4.5
SHIFT_X = -1.5
# (name, path data, colour key)
WHITE_PATHS = [
    # left stem and shared middle stem
    "M32 29V79",
    "M56 29V79",
    # B: upper and lower bowls hang off the shared stem
    "M56 29H64a10.5 10.5 0 0 1 0 21H56",
    "M56 50H65.5a14.5 14.5 0 0 1 0 29H56",
]
ACCENT_PATHS = [
    # H crossbar = ledger line
    "M32 50H56",
]
CREAM = "#FFF5EEE8"
ORANGE = "#FFF07832"
BG_TOP = "#FF2B1A12"
BG_BOTTOM = "#FF0B0706"


def stroke_path(d, color, width=STEM_W):
    return (f'    <path\n        android:pathData="{d}"\n        android:strokeColor="{color}"\n'
            f'        android:strokeWidth="{width}"\n        android:strokeLineCap="round"\n'
            f'        android:strokeLineJoin="round" />\n')


def vector(body, extra_ns=""):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{extra_ns}\n'
            '    android:width="108dp"\n    android:height="108dp"\n    android:viewportWidth="108"\n'
            '    android:viewportHeight="108">\n' + body + '</vector>\n')


def write(rel, text):
    p = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        f.write(text)


def main():
    # Background: deep coffee-black diagonal gradient, plus a faint warm glow so the surface is not flat.
    bg = ('    <path android:pathData="M0,0h108v108h-108z">\n'
          '        <aapt:attr name="android:fillColor">\n'
          '            <gradient\n                android:startX="0" android:startY="0"\n'
          '                android:endX="108" android:endY="108"\n                android:type="linear">\n'
          f'                <item android:offset="0" android:color="{BG_TOP}" />\n'
          f'                <item android:offset="1" android:color="{BG_BOTTOM}" />\n'
          '            </gradient>\n        </aapt:attr>\n    </path>\n'
          '    <path\n        android:pathData="M54,54m-40,0a40,40 0 1,0 80,0a40,40 0 1,0 -80,0"\n'
          '        android:fillColor="#14F07832" />\n')
    write("drawable/ic_launcher_background.xml", vector(bg, '\n    xmlns:aapt="http://schemas.android.com/aapt"'))

    def grouped(body):
        # Optical centring: the glyph spans x 27.5..84.5, so move it 1.5 left of the 108 viewport centre line.
        inner = "".join("    " + line + "\n" for line in body.rstrip("\n").split("\n"))
        return f'    <group android:translateX="{SHIFT_X}">\n{inner}    </group>\n'

    fg = "".join(stroke_path(d, CREAM) for d in WHITE_PATHS) + "".join(stroke_path(d, ORANGE) for d in ACCENT_PATHS)
    write("drawable/ic_launcher_foreground.xml", vector(grouped(fg)))

    # Themed (monochrome) icon for Android 13+: one colour, the system tints it.
    mono = "".join(stroke_path(d, "#FF000000") for d in WHITE_PATHS + ACCENT_PATHS)
    write("drawable/ic_launcher_monochrome.xml", vector(grouped(mono)))

    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@drawable/ic_launcher_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
                '</adaptive-icon>\n')
    write("mipmap-anydpi-v26/ic_launcher.xml", adaptive)
    write("mipmap-anydpi-v26/ic_launcher_round.xml", adaptive)

    # ---- preview ----
    def svg_icon(mask, size=160, mono=False):
        def col(c): return c.replace("#FF", "#")
        paths = "".join(
            f'<path d="{d}" fill="none" stroke="{"#222" if mono else col(CREAM)}" stroke-width="{STEM_W}" stroke-linecap="round" stroke-linejoin="round"/>'
            for d in WHITE_PATHS)
        paths += "".join(
            f'<path d="{d}" fill="none" stroke="{"#222" if mono else col(ORANGE)}" stroke-width="{STEM_W}" stroke-linecap="round"/>'
            for d in ACCENT_PATHS)
        bgfill = "#E9E1DA" if mono else "url(#g)"
        glow = "" if mono else '<circle cx="54" cy="54" r="40" fill="#F07832" fill-opacity="0.08"/>'
        clip = {"circle": '<circle cx="54" cy="54" r="54"/>',
                "squircle": '<rect width="108" height="108" rx="34"/>',
                "square": '<rect width="108" height="108" rx="6"/>'}[mask]
        safe = ('<rect x="21" y="21" width="66" height="66" fill="none" stroke="#0af" stroke-width=".6" stroke-dasharray="2 2"/>'
                if mask == "square" and not mono else "")
        return (f'<svg width="{size}" height="{size}" viewBox="0 0 108 108"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">'
                f'<stop offset="0" stop-color="{col(BG_TOP)}"/><stop offset="1" stop-color="{col(BG_BOTTOM)}"/></linearGradient>'
                f'<clipPath id="c{mask}{int(mono)}">{clip}</clipPath></defs>'
                f'<g clip-path="url(#c{mask}{int(mono)})"><rect width="108" height="108" fill="{bgfill}"/>{glow}<g transform="translate({SHIFT_X} 0)">{paths}</g>{safe}</g></svg>')

    cells = "".join(f"<div style='text-align:center;color:#ccc;font:12px sans-serif'>{svg_icon(m, 180)}<br>{m}</div>"
                    for m in ("circle", "squircle", "square"))
    cells += f"<div style='text-align:center;color:#ccc;font:12px sans-serif'>{svg_icon('circle', 180, True)}<br>themed (monochrome)</div>"
    small = "".join(svg_icon("circle", s) + "&nbsp;" for s in (48, 36, 24))
    page = (f"<body style='background:#555;margin:0;padding:16px'><div style='display:flex;gap:20px'>{cells}</div>"
            f"<div style='margin-top:16px'>{small}</div></body>")
    with open("/tmp/launcher_preview.html", "w") as f:
        f.write(page)
    print("launcher resources written")


if __name__ == "__main__":
    main()
