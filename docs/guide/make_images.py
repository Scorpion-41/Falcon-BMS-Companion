"""Turns the app's headless screenshots into compressed pictures.

    python docs/guide/make_images.py <shots folder>                       # the guide's pictures -> docs/guide/images
    python docs/guide/make_images.py <shots folder> --readme              # the README's pictures -> docs/guide/readme-next/screenshots

A manifest lists each picture: "<name>.jpg = <source> [crop=l,t,r,b] [blur=l,t,r,b[,radius]] [width=px]".
<source> (or a+b+c, pictures side by side) is relative to the shots folder (see README.md for its layout). Crops and blurs are in fractions of the
source picture; a blur makes small print unreadable (a pilot's name on a kneeboard page, say). The guide's pictures
are JPEG quality 82, at most 1600 px wide; the README's quality 76, at most 960 px wide, so the page loads fast.
"""
import argparse
import os

from PIL import Image, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, "..", ".."))

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("shots")
    ap.add_argument("--readme", action="store_true")
    a = ap.parse_args()
    if a.readme:
        manifest, out, max_w, quality = "readme-images.txt", os.path.join(REPO, "docs", "guide", "readme-next", "screenshots"), 960, 76
    else:
        manifest, out, max_w, quality = "images.txt", os.path.join(HERE, "images"), 1600, 82
    os.makedirs(out, exist_ok=True)
    total = 0
    for raw in open(os.path.join(HERE, manifest), encoding="utf-8"):
        line = raw.split("#", 1)[0].strip()
        if not line:
            continue
        name, rest = [p.strip() for p in line.split("=", 1)]
        parts = rest.split()
        src, crop, blurs, width = parts[0], None, [], max_w
        for p in parts[1:]:
            if p.startswith("crop="):
                crop = [float(v) for v in p[5:].split(",")]
            elif p.startswith("blur="):
                blurs.append([float(v) for v in p[5:].split(",")])
            elif p.startswith("width="):
                width = int(p[6:])
        paths = [os.path.join(a.shots, s) for s in src.split("+")]  # a+b+c: side by side
        if not all(os.path.exists(p) for p in paths):
            print("missing source for %s: %s" % (name, src)); continue
        parts_img = [Image.open(p).convert("RGB") for p in paths]
        if len(parts_img) == 1:
            img = parts_img[0]
        else:
            h = max(i.height for i in parts_img)
            gap = 24
            img = Image.new("RGB", (sum(i.width for i in parts_img) + gap * (len(parts_img) - 1), h), (12, 16, 22))
            x = 0
            for i in parts_img:
                img.paste(i, (x, 0)); x += i.width + gap
        for b in blurs:
            w, h = img.size
            box = (int(b[0] * w), int(b[1] * h), int(b[2] * w), int(b[3] * h))
            img.paste(img.crop(box).filter(ImageFilter.GaussianBlur(b[4] if len(b) > 4 else 4)), box)
        if crop:
            w, h = img.size
            img = img.crop((int(crop[0] * w), int(crop[1] * h), int(crop[2] * w), int(crop[3] * h)))
        if img.width > width:
            img = img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)
        dest = os.path.join(out, name)
        img.save(dest, "JPEG", quality=quality, optimize=True, progressive=True)
        total += os.path.getsize(dest)
        print("%-40s %4dx%-4d %6.0f KB" % (name, img.width, img.height, os.path.getsize(dest) / 1024))
    print("total %.1f MB" % (total / 1e6))

if __name__ == "__main__":
    main()
