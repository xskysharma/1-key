"""Pack the open Noto 3D emoji for the emoji panel.

Usage: python -I -X utf8 emoji.py <Noto-3D-128.ttf> <folder with emoji-test.txt, en.json, hi.json, hi-Latn.json> <assets folder>

emoji.txt  group, emoji, offset, length, skin tone versions, search words
emoji.bin  every picture as WebP, one after another
"""
import io
import json
import re
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from fontTools.ttLib import TTFont
from PIL import Image

SIZE = 96
TONES = {chr(c) for c in range(0x1F3FB, 0x1F400)}

font_path, data, out = map(Path, sys.argv[1:4])
font = TTFont(font_path, lazy=True)
cmap = font.getBestCmap()
strike = max(font["sbix"].strikes.values(), key=lambda s: s.ppem).glyphs

ligatures = {}
for lookup in font["GSUB"].table.LookupList.Lookup:
    for table in lookup.SubTable:
        table = getattr(table, "ExtSubTable", table)
        for first, options in getattr(table, "ligatures", {}).items():
            for option in options:
                ligatures[(first, *option.Component)] = option.LigGlyph


def glyph_for(emoji):
    """The glyph for a whole sequence, with or without variation selectors."""
    for text in (emoji, emoji.replace("\ufe0f", "")):
        names = [cmap.get(ord(c)) for c in text]
        names = [n for n in names if n]
        if len(names) == 1:
            return names[0]
        if tuple(names) in ligatures:
            return ligatures[tuple(names)]
    return None


def picture(name):
    glyph = strike[name]
    while glyph.graphicType == "dupe":
        glyph = strike[glyph.referenceGlyphName]
    image = Image.open(io.BytesIO(glyph.imageData)).convert("RGBA")
    image.thumbnail((SIZE, SIZE), Image.Resampling.LANCZOS)
    buffer = io.BytesIO()
    image.save(buffer, "WEBP", quality=82, method=6)
    return buffer.getvalue()


words = {}
for language in ("en", "hi", "hi-Latn"):
    notes = json.loads((data / f"{language}.json").read_text("utf8"))["annotations"]["annotations"]
    for emoji, note in notes.items():
        found = words.setdefault(emoji.replace("\ufe0f", ""), [])
        found += [w.lower() for w in note.get("tts", []) + note.get("default", [])]

group, entries, by_base = "", [], {}
for line in (data / "emoji-test.txt").read_text("utf8").splitlines():
    if line.startswith("# group:"):
        group = line.split(":")[1].strip()
    match = re.match(r"([0-9A-F ]+); fully-qualified\s+# \S+ E[\d.]+ (.+)", line)
    if not match or group == "Component":
        continue
    emoji = "".join(chr(int(c, 16)) for c in match[1].split())
    base = "".join(c for c in emoji if c not in TONES).replace("\ufe0f", "")
    if base != emoji.replace("\ufe0f", "") and base in by_base:
        by_base[base]["tones"].append(emoji)
        continue
    entry = {"group": group, "emoji": emoji, "tones": [], "name": match[2]}
    by_base[base] = entry
    entries.append(entry)

everything = [e for entry in entries for e in (entry["emoji"], *entry["tones"])]
glyphs = {e: glyph_for(e) for e in everything}
missing = [e for e, g in glyphs.items() if not g or g not in strike or not strike[g].graphicType]
needed = sorted({g for e, g in glyphs.items() if e not in missing})
with ThreadPoolExecutor(8) as pool:
    pictures = dict(zip(needed, pool.map(picture, needed)))

place, blob = {}, bytearray()
for name in needed:
    place[name] = (len(blob), len(pictures[name]))
    blob += pictures[name]


def where(emoji):
    return place.get(glyphs[emoji], (0, 0))


rows = []
for entry in entries:
    if entry["emoji"] in missing:
        continue
    tones = " ".join(f"{t}:{where(t)[0]}:{where(t)[1]}" for t in entry["tones"] if t not in missing)
    found = [entry["name"].lower(), *words.get(entry["emoji"].replace("\ufe0f", ""), [])]
    search = " ".join(dict.fromkeys(" ".join(found).replace("\t", " ").replace(":", "").split()))
    offset, length = where(entry["emoji"])
    rows.append("\t".join((entry["group"], entry["emoji"], str(offset), str(length), tones, search)))

out.mkdir(parents=True, exist_ok=True)
(out / "emoji.bin").write_bytes(blob)
(out / "emoji.txt").write_text("\n".join(rows), "utf8", newline="\n")
print(f"{len(rows)} emoji, {len(everything)} with skin tones, {len(missing)} missing {missing[:10]}, {len(blob) / 1e6:.1f} MB")
