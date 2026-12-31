"""Pin every offline translation file to one exact version.

Usage: python -I -X utf8 translations.py ASSETS_FOLDER
Lists Mozilla's Firefox translation models with a checksum for each download,
so the app never opens a file that differs from the one tested here.
"""
import hashlib
import json
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.request import urlopen

INDEX = "https://storage.googleapis.com/moz-fx-translations-data--303e-prod-translations-data/db/models.json"
LANGUAGES = ("hi es fr de pt ru ar bn ur id ja zh tr vi it ko nl pl uk fa ta te gu kn ml "
             "bg ca cs da el fi he hr hu is lt lv ms nb ro sk sl sr sv").split()

index = json.load(urlopen(INDEX))
jobs = []
for language in LANGUAGES:
    pair = {}
    for name in (f"{language}-en", f"en-{language}"):
        found = [m for m in index["models"].get(name, []) if str(m["releaseStatus"]).startswith("Release")]
        # The phone release is smaller. Fall back to the desktop one where it is the only one.
        found.sort(key=lambda m: m["releaseStatus"] != "Release")
        if found:
            pair[name] = found[0]["files"]
    if len(pair) == 2:
        jobs += [(name, kind, f["path"]) for name, files in pair.items() for kind, f in files.items()]
    else:
        print("no two-way model:", language)


# A file never changes once it is published, so those pinned before are not fetched again.
out = Path(sys.argv[1]) / "translate"
out.mkdir(exist_ok=True)
old = out / "models.txt"
KNOWN = {tuple(r[:3]): tuple(r[3:]) for r in (line.split("\t") for line in old.read_text("utf8").splitlines())} if old.exists() else {}


def pin(job):
    digest, size = hashlib.sha256(), 0
    if job in KNOWN:
        return (*job, *KNOWN[job])
    with urlopen(f"{index['baseUrl']}/{job[2]}", timeout=60) as response:
        while chunk := response.read(1 << 20):
            digest.update(chunk)
            size += len(chunk)
    return (*job, str(size), digest.hexdigest())


with ThreadPoolExecutor(10) as pool:
    rows = list(pool.map(pin, jobs))
(out / "models.txt").write_text("\n".join("\t".join(r) for r in rows), "utf8", newline="\n")
print(len({r[0] for r in rows}), "directions,", round(sum(int(r[3]) for r in rows) / 1e6), "MB if every language is downloaded")
