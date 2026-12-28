"""Generates every derived asset (icons, vector drawables, web icon sprite) from brand/ sources.
Run:  python tools/make_assets.py      (needs: pip install cairosvg pillow)
"""
from __future__ import annotations
import io, json, re, sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ICONS = ROOT / "brand" / "icons"
LOGO = ROOT / "brand" / "logo"
RES = ROOT / "android" / "app" / "src" / "main" / "res"
WEB = ROOT / "server" / "astroplay" / "web"
STROKE = 1.75                      # brand: Lucide stroke 1.75
APP_BG, APP_FG = "#9E6752", "#FBF8F3"
NS = "{http://www.w3.org/2000/svg}"


def f(v) -> str:
    return ("%.3f" % float(v)).rstrip("0").rstrip(".")


def element_paths(root: ET.Element) -> list[str]:
    out = []
    for el in root.iter():
        tag = el.tag.replace(NS, "")
        a = el.attrib
        if tag == "path":
            out.append(a["d"])
        elif tag == "circle":
            cx, cy, r = float(a["cx"]), float(a["cy"]), float(a["r"])
            out.append(f"M{f(cx - r)},{f(cy)}a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0")
        elif tag == "line":
            out.append(f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}")
        elif tag in ("polyline", "polygon"):
            pts = re.findall(r"-?[\d.]+", a["points"])
            pairs = list(zip(pts[0::2], pts[1::2]))
            d = "M" + "L".join(f"{x},{y}" for x, y in pairs)
            out.append(d + ("Z" if tag == "polygon" else ""))
        elif tag == "rect":
            x, y = float(a.get("x", 0)), float(a.get("y", 0))
            w, h = float(a["width"]), float(a["height"])
            rx = float(a.get("rx", a.get("ry", 0)))
            if rx:
                out.append(f"M{f(x + rx)},{f(y)}h{f(w - 2 * rx)}a{f(rx)},{f(rx)} 0 0 1 {f(rx)},{f(rx)}v{f(h - 2 * rx)}"
                           f"a{f(rx)},{f(rx)} 0 0 1 {f(-rx)},{f(rx)}h{f(-(w - 2 * rx))}a{f(rx)},{f(rx)} 0 0 1 {f(-rx)},{f(-rx)}"
                           f"v{f(-(h - 2 * rx))}a{f(rx)},{f(rx)} 0 0 1 {f(rx)},{f(-rx)}Z")
            else:
                out.append(f"M{f(x)},{f(y)}h{f(w)}v{f(h)}h{f(-w)}Z")
    return out


def vector_xml(paths: list[str], size=24, viewport=24, group: str = "") -> str:
    body = "".join(
        f'    <path android:pathData="{d}" android:strokeColor="#FF000000" android:strokeWidth="{STROKE}" '
        f'android:strokeLineCap="round" android:strokeLineJoin="round"/>\n' for d in paths)
    if group:
        body = f"    <group {group}>\n" + body.replace("    <path", "      <path") + "    </group>\n"
    return (f'<?xml version="1.0" encoding="utf-8"?>\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{viewport}" android:viewportHeight="{viewport}">\n'
            f'{body}</vector>\n')


def main() -> None:
    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    WEB.mkdir(parents=True, exist_ok=True)
    sprite = {}
    for svg in sorted(ICONS.glob("*.svg")):
        name = svg.stem
        root = ET.parse(svg).getroot()
        paths = element_paths(root)
        (RES / "drawable" / f"ic_{name.replace('-', '_')}.xml").write_text(vector_xml(paths), encoding="utf-8")
        inner = "".join(ET.tostring(c, encoding="unicode").replace(' xmlns="http://www.w3.org/2000/svg"', "") for c in root)
        sprite[name] = re.sub(r"\s+", " ", inner).strip()
    (WEB / "icons.js").write_text("window.ICONS=" + json.dumps(sprite, ensure_ascii=False) + ";\n", encoding="utf-8")

    # ---- app icon: Lucide gamepad-2 on a clay rounded square
    pad = element_paths(ET.parse(ICONS / "gamepad-2.svg").getroot())
    # Android adaptive foreground (108dp canvas, glyph 40dp centred -> well inside the 66dp safe zone)
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(
        vector_xml(pad, size=108, viewport=108,
                   group='android:translateX="31" android:translateY="31" android:scaleX="1.9166" android:scaleY="1.9166"'),
        encoding="utf-8")
    for d in ("mipmap-anydpi-v26",):
        (RES / d).mkdir(parents=True, exist_ok=True)
        for n in ("ic_launcher", "ic_launcher_round"):
            (RES / d / f"{n}.xml").write_text(
                '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background"/>\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_foreground"/>\n</adaptive-icon>\n', encoding="utf-8")

    glyph = "".join(f'<path d="{d}"/>' for d in pad)
    icon_svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024">'
                f'<rect width="1024" height="1024" rx="228" fill="{APP_BG}"/>'
                f'<g transform="translate(192 192) scale(26.67)" fill="none" stroke="{APP_FG}" stroke-width="{STROKE * 1.15}" '
                f'stroke-linecap="round" stroke-linejoin="round">{glyph}</g></svg>')
    LOGO.mkdir(parents=True, exist_ok=True)
    (LOGO / "astroplay-icon.svg").write_text(icon_svg, encoding="utf-8")
    (WEB / "favicon.svg").write_text(icon_svg, encoding="utf-8")

    import cairosvg
    from PIL import Image
    sizes = [16, 24, 32, 48, 64, 128, 256, 512]
    imgs = {}
    for s in sizes:
        png = cairosvg.svg2png(bytestring=icon_svg.encode(), output_width=s, output_height=s)
        imgs[s] = Image.open(io.BytesIO(png)).convert("RGBA")
        if s in (256, 512):
            (LOGO / f"astroplay-icon-{s}.png").write_bytes(png)
    ico_dir = ROOT / "server" / "assets"
    ico_dir.mkdir(parents=True, exist_ok=True)
    imgs[256].save(ico_dir / "astroplay.ico", sizes=[(s, s) for s in (16, 24, 32, 48, 64, 128, 256)],
                   append_images=[imgs[s] for s in (16, 24, 32, 48, 64, 128)])
    colors = RES / "values"
    colors.mkdir(parents=True, exist_ok=True)
    (colors / "ic_launcher_background.xml").write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{APP_BG}</color>\n</resources>\n')
    import shutil
    for w in (ROOT / "brand" / "fonts").glob("*.woff2"):
        shutil.copy(w, WEB / w.name)
    shutil.copy(ROOT / "brand" / "web" / "tokens.css", WEB / "tokens.css")
    for t in (ROOT / "brand" / "fonts").glob("*.ttf"):
        (RES / "font").mkdir(parents=True, exist_ok=True)
        shutil.copy(t, RES / "font" / t.name)
    print("assets ok:", len(sprite), "icons")


if __name__ == "__main__":
    sys.exit(main())
