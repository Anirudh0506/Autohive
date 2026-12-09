#!/usr/bin/env python3
"""Builds a contact sheet of wide, high-resolution, openly licensed car photos for choosing the home-page hero image.
Usage: hero_candidates.py OUT.jpg   (needs Pillow). Writes OUT.jpg and OUT.jpg.json"""
import io
import json
import re
import sys
import urllib.request

import fetch_images as F
from PIL import Image, ImageDraw

titles = []
for cat in ["Featured pictures of automobiles", "Quality images of automobiles", "Valued images of automobiles"]:
    try:
        titles += F.category_files(cat)[:150]
    except Exception as e:  # noqa: BLE001
        print("category failed", cat, e)
titles = list(dict.fromkeys(titles))[:240]
infos = [i for i in F.imageinfo(titles)
         if i["width"] >= 3200 and 1.55 <= i["width"] / i["height"] <= 2.2
         and not F.BAD_TITLE.search(i["title"]) and not F.INTERIOR.search(i["title"])]
print(len(titles), "->", len(infos))
infos = infos[:24]
W, H, cols = 400, 230, 6
rows = (len(infos) + cols - 1) // cols
sheet = Image.new("RGB", (cols * W, rows * (H + 16)), "white")
dr = ImageDraw.Draw(sheet)
for n, i in enumerate(infos):
    u = re.sub(r"/960px-", "/330px-", i["url_960"])
    try:
        req = urllib.request.Request(u, headers={"User-Agent": F.UA})
        im = Image.open(io.BytesIO(urllib.request.urlopen(req, timeout=30).read())).convert("RGB")
        im.thumbnail((W, H))
    except Exception:  # noqa: BLE001
        im = Image.new("RGB", (W, H), "red")
    x, y = (n % cols) * W, (n // cols) * (H + 16)
    sheet.paste(im, (x, y))
    dr.text((x + 3, y + H + 2), f"#{n} {i['title'][:50]}", fill="black")
sheet.save(sys.argv[1], quality=78)
json.dump(infos, open(sys.argv[1] + ".json", "w"))
