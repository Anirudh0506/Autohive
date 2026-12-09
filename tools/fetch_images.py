#!/usr/bin/env python3
"""
Finds openly licensed photographs on Wikimedia Commons for every image key in demo_data.IMAGE_SOURCES and records the
URL, author and licence so the app can show proper attribution. Writes tools/images.json.

Nothing is downloaded or copied: images are hot-linked from Wikimedia's thumbnail service at two standard widths
(960 for cards, 1920 for the gallery). Photos are *representative* of the model, not of the listed car.

Only these licences are accepted: CC BY, CC BY-SA, CC0, Public domain.
"""
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

from demo_data import IMAGE_SOURCES

API = "https://commons.wikimedia.org/w/api.php"
UA = "AutoHiveDemo/0.1 (personal project; anirudhbandi24@gmail.com)"
OK_LICENSE = re.compile(r"^(CC BY(-SA)? [0-9.]+|CC0.*|Public domain.*|PD.*)$", re.I)
INTERIOR = re.compile(r"interior|dashboard|cockpit|cabin|infotainment", re.I)
BAD_TITLE = re.compile(r"engine|wheel|badge|logo|emblem|crash|\bseats?\b|tail ?light|headlight|headlamp|steering|gear|"
                       r"\bpanel\b|detail|bonnet|grille|scale model|\btoy\b|diecast|rally|\brace\b|police|taxi|"
                       r"ambulance|camper|wrapped|advert|concept|prototype|mule|cutaway|spy|bicycle|\bbike\b|street|temple", re.I)


def api(params):
    params = {**params, "format": "json"}
    req = urllib.request.Request(API + "?" + urllib.parse.urlencode(params), headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=40) as r:
        return json.load(r)


def strip_html(s):
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", s or "")).strip()


def imageinfo(titles):
    """titles: list of 'File:...' (max 50 per call)."""
    out = []
    for i in range(0, len(titles), 50):
        data = api({
            "action": "query", "titles": "|".join(titles[i:i + 50]), "prop": "imageinfo",
            "iiprop": "url|size|extmetadata", "iiurlwidth": 960,
            "iiextmetadatafilter": "LicenseShortName|Artist|LicenseUrl",
        })
        for p in (data.get("query", {}).get("pages", {}) or {}).values():
            info = (p.get("imageinfo") or [None])[0]
            if not info or "thumburl" not in info:
                continue
            meta = info.get("extmetadata", {})
            lic = strip_html(meta.get("LicenseShortName", {}).get("value", ""))
            if not OK_LICENSE.match(lic):
                continue
            thumb = info["thumburl"]
            out.append({
                "title": p["title"].removeprefix("File:"),
                "width": info["width"], "height": info["height"], "license": lic,
                "license_url": strip_html(meta.get("LicenseUrl", {}).get("value", "")) or None,
                "author": strip_html(meta.get("Artist", {}).get("value", "")) or "Unknown",
                "page_url": info["descriptionurl"],
                "url_960": thumb, "url_1920": re.sub(r"/960px-", "/1920px-", thumb),
            })
        time.sleep(0.3)
    return out


def category_files(cat):
    titles, cont = [], {}
    while True:
        data = api({"action": "query", "list": "categorymembers", "cmtitle": f"Category:{cat}", "cmtype": "file",
                    "cmlimit": 200, **cont})
        titles += [m["title"] for m in data["query"]["categorymembers"]]
        if "continue" not in data:
            break
        cont = data["continue"]
    return titles


def search_files(query, title_re):
    data = api({"action": "query", "list": "search", "srsearch": f"filetype:bitmap {query}", "srnamespace": 6, "srlimit": 50})
    rx = re.compile(title_re, re.I)
    return [h["title"] for h in data["query"]["search"] if rx.search(h["title"])]


def choose(cands, n_ext=3, prefer=()):
    ratio_ok = lambda c: 1.3 <= c["width"] / c["height"] <= 1.9
    interior = [c for c in cands if INTERIOR.search(c["title"]) and c["width"] >= 1500 and 1.2 <= c["width"] / c["height"] <= 1.9]
    exterior = []
    for min_w in (2800, 2000, 1400):
        exterior = [c for c in cands if c["width"] >= min_w and ratio_ok(c) and not BAD_TITLE.search(c["title"]) and not INTERIOR.search(c["title"])]
        if len(exterior) >= n_ext:
            break
    exterior += [c for c in cands if c not in exterior and ratio_ok(c) and c["width"] >= 1400
                 and any(re.search(rx, c["title"]) for rx in prefer)]

    def rank(c):
        for i, rx in enumerate(prefer):
            if re.search(rx, c["title"]):
                return (0, i, 0)
        return (1, 0 if re.search(r"front", c["title"], re.I) else 1, -c["width"])
    exterior.sort(key=rank)
    picked, per_author = [], {}
    for c in exterior:
        if per_author.get(c["author"], 0) >= 2:
            continue
        per_author[c["author"]] = per_author.get(c["author"], 0) + 1
        picked.append(c)
        if len(picked) == n_ext:
            break
    return [dict(c, kind="EXTERIOR") for c in picked] + [dict(c, kind="INTERIOR") for c in interior[:1]]


def main():
    out = Path(__file__).with_name("images.json")
    only = set(sys.argv[1:])
    result = json.loads(out.read_text()) if only and out.exists() else {}
    result = {k: v for k, v in result.items() if k in IMAGE_SOURCES}
    thin = []
    for key, src in IMAGE_SOURCES.items():
        if only and key not in only:
            continue
        titles = []
        for cat in src.get("cats", []):
            titles += category_files(cat)
            time.sleep(0.2)
        if len(set(titles)) < 6 and "search" in src:
            titles += search_files(src["search"], src.get("title_re", "."))
        titles = list(dict.fromkeys(titles))
        imgs = choose(imageinfo(titles), prefer=src.get("prefer", ())) if titles else []
        result[key] = imgs
        ext = sum(1 for i in imgs if i["kind"] == "EXTERIOR")
        if ext == 0:
            thin.append(key)
        print(f"{key:16s} candidates={len(titles):3d} exterior={ext} interior={len(imgs) - ext}", file=sys.stderr)
    out.write_text(json.dumps(result, indent=1, ensure_ascii=False))
    if thin:
        print("NO EXTERIOR IMAGE FOR:", ", ".join(thin), file=sys.stderr)


if __name__ == "__main__":
    main()
