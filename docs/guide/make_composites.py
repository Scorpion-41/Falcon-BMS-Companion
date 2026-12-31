"""Puts several of the app's pictures into one: the briefing pages' five designs, light and dark paper, the four looks.

    python docs/guide/make_composites.py <shots folder>      # -> <shots folder>/made/*.png, read by images.txt

Reads designs/<design>-<L|R>-<0|1>.png (from /api/pages/preview, the last figure 1 for dark paper) and home.png of
docshots/ (dark), olive/, sand/ and light/. README.md says how each is taken.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFont

REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
FONT = os.path.join(REPO, "app/src/main/assets/fonts/BarlowCondensed-SemiBold.ttf")
BG, INK = (24, 28, 27), (214, 205, 180)


def open_at(path, w, h=None):
    i = Image.open(path).convert("RGB")
    return i.resize((w, h or round(i.height * w / i.width)), Image.LANCZOS)


def columns(out, cols, w):
    """cols: (title, [page pictures]) side by side, the pages 2:3."""
    h, g, top = w * 3 // 2, 12, 40
    rows = max(len(p) for _, p in cols)
    im = Image.new("RGB", (len(cols) * (w + g) + g, top + rows * (h + g)), BG)
    d, f = ImageDraw.Draw(im), ImageFont.truetype(FONT, 24)
    for i, (title, pages) in enumerate(cols):
        x = g + i * (w + g)
        d.text((x + w / 2, top / 2 + 2), title, font=f, fill=INK, anchor="mm")
        for r, p in enumerate(pages):
            im.paste(open_at(p, w, h), (x, top + r * (h + g)))
    im.save(out)


def looks(out, srcs, w=790):
    ims = [(n, open_at(p, w)) for n, p in srcs]
    h, g, top = ims[0][1].height, 12, 36
    im = Image.new("RGB", (2 * w + 3 * g, 2 * (h + top) + g), BG)
    d, f = ImageDraw.Draw(im), ImageFont.truetype(FONT, 24)
    for k, (n, i) in enumerate(ims):
        x, y = g + (k % 2) * (w + g), (k // 2) * (h + top)
        d.text((x + 4, y + top / 2 + 2), n, font=f, fill=INK, anchor="lm")
        im.paste(i, (x, y + top))
    im.save(out)


def main():
    s = sys.argv[1]
    page = lambda k, side, dark=0: os.path.join(s, "designs", "%s-%s-%d.png" % (k, side, dark))
    made = os.path.join(s, "made")
    os.makedirs(made, exist_ok=True)
    names = [("classic", "CLASSIC"), ("lineup", "LINE-UP CARD"), ("airfield", "BY AIRFIELD"), ("route", "ROUTE LINE"), ("plain", "PLAIN")]
    columns(os.path.join(made, "brief-designs.png"), [(n, [page(k, "L"), page(k, "R")]) for k, n in names], 310)
    columns(os.path.join(made, "brief-pages.png"), [("PACKAGE & COMMS", [page("classic", "L")]), ("STEERPOINTS & WEATHER", [page("classic", "R")]), ("DARK PAPER", [page("classic", "L", 1)])], 520)
    looks(os.path.join(made, "looks.png"), [("DARK", os.path.join(s, "docshots", "home.png"))] + [(n.upper(), os.path.join(s, n, "home.png")) for n in ("olive", "sand", "light")])


if __name__ == "__main__":
    main()
