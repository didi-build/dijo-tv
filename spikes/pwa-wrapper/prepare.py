#!/usr/bin/env python3
"""Converter prototype: fill the TV wrapper template with one PWA's values.

    python3 prepare.py <url> [--name NAME] [--package ID] [--no-adblock] [--version-code N]

Writes build/pwa/ (config.properties, icon, TV banner, ad blocklist), then build with:

    ANDROID_HOME=... ../../gradlew -p . assembleRelease

Steps: follow redirects from the URL (the final domain joins the allowlist), read the web
app manifest for name and icon, draw a 320x180 TV banner, download the ad/tracker list.
"""
import argparse
import html.parser
import io
import json
import re
import shutil
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
OUT = HERE / "build" / "pwa"
UA = ("Mozilla/5.0 (Linux; Android 14; BRAVIA 4K AE2) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
BLOCKLIST_URL = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "*/*"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.geturl(), r.read(), r.headers.get_content_charset() or "utf-8"


class HeadParser(html.parser.HTMLParser):
    def __init__(self):
        super().__init__()
        self.manifest = None
        self.icons = []  # (size, href)
        self.title = None
        self._in_title = False

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        rel = (a.get("rel") or "").lower().split()
        if tag == "link" and a.get("href"):
            if "manifest" in rel:
                self.manifest = a["href"]
            elif "apple-touch-icon" in rel or "icon" in rel:
                size = 180 if "apple-touch-icon" in rel else 32
                m = re.match(r"(\d+)x\d+", a.get("sizes") or "")
                self.icons.append((int(m.group(1)) if m else size, a["href"]))
        elif tag == "title":
            self._in_title = True

    def handle_endtag(self, tag):
        if tag == "title":
            self._in_title = False

    def handle_data(self, data):
        if self._in_title and data.strip() and not self.title:
            self.title = data.strip()


def registrable(host):
    """Close enough for an allowlist: drop 'www.' only. Subdomains are matched by suffix at runtime."""
    return host.lower().removeprefix("www.")


def load_image(url):
    try:
        _, data, _ = fetch(url)
        img = Image.open(io.BytesIO(data))
        img.load()
        return img.convert("RGBA")
    except Exception as e:  # SVG, 404, ...
        print(f"  icon skipped ({url}): {e}")
        return None


def letter_icon(name, color):
    img = Image.new("RGBA", (512, 512), color)
    d = ImageDraw.Draw(img)
    f = ImageFont.truetype(FONT, 300)
    d.text((256, 270), (name[:1] or "?").upper(), font=f, fill="white", anchor="mm")
    return img


def banner(icon, name, color):
    w, h = 320, 180
    img = Image.new("RGBA", (w, h), color)
    ic = icon.copy()
    ic.thumbnail((112, 112), Image.LANCZOS)
    img.alpha_composite(ic, (24, (h - ic.height) // 2))
    d = ImageDraw.Draw(img)
    size = 30
    while size > 14:
        f = ImageFont.truetype(FONT, size)
        if d.textlength(name, font=f) <= w - 160 - 16:
            break
        size -= 2
    text = name
    while d.textlength(text, font=f) > w - 160 - 16 and len(text) > 1:
        text = text[:-2] + "…"
    lum = sum(Image.new("RGB", (1, 1), color).getpixel((0, 0))) / 3
    d.text((160, h // 2), text, font=f, fill="black" if lum > 160 else "white", anchor="lm")
    return img.convert("RGB")


def android_string(s):
    return (s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
            .replace("&", "&amp;").replace("<", "&lt;").replace("@", "\\@").replace("?", "\\?"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("url")
    ap.add_argument("--name")
    ap.add_argument("--package")
    ap.add_argument("--no-adblock", action="store_true")
    ap.add_argument("--version-code", type=int, default=1)
    ap.add_argument("--icon", help="local image file to use as the icon")
    args = ap.parse_args()

    print(f"Fetching {args.url}")
    head = HeadParser()
    try:
        final_url, body, charset = fetch(args.url)
        head.feed(body.decode(charset, errors="replace"))
        if final_url != args.url:
            print(f"  redirected to {final_url}")
    except Exception as e:
        # Not fatal: the TV loads the site itself. We just lose the manifest/icon lookup and redirect check.
        print(f"  could not reach the site from here ({e}); continuing with the URL alone")
        final_url = args.url
    hosts = {registrable(urllib.parse.urlsplit(args.url).hostname),
             registrable(urllib.parse.urlsplit(final_url).hostname)}

    manifest, manifest_url = {}, None
    if head.manifest:
        manifest_url = urllib.parse.urljoin(final_url, head.manifest)
        try:
            _, mdata, _ = fetch(manifest_url)
            manifest = json.loads(mdata.decode("utf-8-sig"))
            print(f"  manifest: {manifest_url}")
        except Exception as e:
            print(f"  manifest unreadable ({manifest_url}): {e}")
    else:
        print("  no web app manifest; using page title and favicon")

    domain_name = registrable(urllib.parse.urlsplit(final_url).hostname).split(".")[0].capitalize()
    name = args.name or manifest.get("short_name") or manifest.get("name") or head.title or domain_name
    name = name.strip()
    color = manifest.get("theme_color") or manifest.get("background_color") or "#1f2933"
    try:
        Image.new("RGB", (1, 1), color)
    except ValueError:
        color = "#1f2933"

    # The start URL stays what the user gave (their stable/bookmark address); redirects are followed at runtime.
    start_url = args.url

    icon_candidates = []
    for ic in manifest.get("icons", []):
        sizes = [int(m) for m in re.findall(r"(\d+)x\d+", ic.get("sizes", ""))] or [0]
        if "svg" not in (ic.get("type") or "") and not ic.get("src", "").endswith(".svg"):
            icon_candidates.append((max(sizes), urllib.parse.urljoin(manifest_url, ic["src"])))
    icon_candidates += [(s, urllib.parse.urljoin(final_url, h)) for s, h in head.icons]
    if head.title or manifest:  # the site was reachable
        icon_candidates.append((16, urllib.parse.urljoin(final_url, "/favicon.ico")))
    icon = Image.open(args.icon).convert("RGBA") if args.icon else None
    for _, u in ([] if icon else sorted(icon_candidates, reverse=True)):
        icon = load_image(u)
        if icon:
            print(f"  icon: {u} ({icon.width}x{icon.height})")
            break
    if icon is None or icon.width < 48:
        print("  using a letter icon")
        icon = letter_icon(name, color)

    package = args.package or "com.dijo.web." + (re.sub(r"[^a-z0-9]", "", name.lower()) or "app")
    if package.split(".")[-1][0].isdigit():
        package = package.rsplit(".", 1)[0] + ".app" + package.split(".")[-1]

    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "res" / "values").mkdir(parents=True)
    (OUT / "res" / "drawable-xhdpi").mkdir(parents=True)
    (OUT / "assets").mkdir(parents=True)

    for folder, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        d = OUT / "res" / f"mipmap-{folder}"
        d.mkdir()
        sq = Image.new("RGBA", (max(icon.size),) * 2, (0, 0, 0, 0))
        sq.alpha_composite(icon, ((sq.width - icon.width) // 2, (sq.height - icon.height) // 2))
        sq.resize((px, px), Image.LANCZOS).save(d / "ic_launcher.png")
    banner(icon, name, color).save(OUT / "res" / "drawable-xhdpi" / "banner.png")
    (OUT / "res" / "values" / "strings.xml").write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <string name="app_name">{android_string(name)}</string>\n</resources>\n', encoding="utf-8")

    blocked = 0
    if not args.no_adblock:
        print(f"Fetching ad/tracker list {BLOCKLIST_URL}")
        _, data, _ = fetch(BLOCKLIST_URL)
        out = []
        for line in data.decode("utf-8", errors="replace").splitlines():
            parts = line.split("#", 1)[0].split()
            if len(parts) >= 2 and parts[0] in ("0.0.0.0", "127.0.0.1"):
                h = parts[1].lower()
                if h in ("localhost", "0.0.0.0", "local") or any(h == a or h.endswith("." + a) for a in hosts):
                    continue  # never block the PWA's own domains
                out.append(h)
        (OUT / "assets" / "blocklist.txt").write_text("\n".join(sorted(set(out))) + "\n")
        blocked = len(set(out))

    (OUT / "config.properties").write_text(
        "# Written by prepare.py\n"
        f"packageId={package}\n"
        f"startUrl={start_url}\n"
        f"allowedHosts={','.join(sorted(hosts))}\n"
        f"blockAds={'false' if args.no_adblock else 'true'}\n"
        f"versionCode={args.version_code}\n", encoding="utf-8")

    print("\nReady:")
    print(f"  name        {name}")
    print(f"  package     {package}")
    print(f"  start URL   {start_url}")
    print(f"  allowlist   {', '.join(sorted(hosts))}")
    print(f"  ad blocking {'off' if args.no_adblock else f'{blocked} hosts'}")


if __name__ == "__main__":
    main()
