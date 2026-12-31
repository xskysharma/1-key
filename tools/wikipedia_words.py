"""Count the most used words of languages that wordfreq does not cover.

Usage: python -I wikipedia_words.py OUTPUT_FOLDER

Source: the newest Wikipedia dump of each language, written by Wikipedia's
contributors and shared under CC BY-SA 4.0. Only a word list ordered by how
often each word is used is kept, under the same licence.
"""
import bz2
import re
import sys
import unicodedata
import urllib.request
from collections import Counter
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

# The letters of each script, how much of the dump to read in MB, and how many words to keep.
LANGUAGES = {
    "mr": (0x0900, 0x097F), "ne": (0x0900, 0x097F), "gu": (0x0A80, 0x0AFF), "pa": (0x0A00, 0x0A7F),
    "te": (0x0C00, 0x0C7F), "kn": (0x0C80, 0x0CFF), "ml": (0x0D00, 0x0D7F),
}
READ = 110_000_000
KEEP = 40000


def count(job: tuple[str, str]) -> str:
    lang, folder = job
    low, high = LANGUAGES[lang]
    # A word is letters and vowel signs of the script. Digits and the full stop sign are not.
    word = re.compile("[%c-%c\u200c\u200d]+" % (low, high))
    link = f"https://dumps.wikimedia.org/{lang}wiki/latest/{lang}wiki-latest-pages-articles.xml.bz2"
    seen: Counter[str] = Counter()
    pages: Counter[str] = Counter()
    unzip, left, rest = bz2.BZ2Decompressor(), READ, ""
    with urllib.request.urlopen(urllib.request.Request(link, headers={"User-Agent": "client"}), timeout=60) as page:
        while left > 0 and (block := page.read(1 << 20)):
            left -= len(block)
            data = b""
            while block:
                data += unzip.decompress(block)
                block = unzip.unused_data if unzip.eof else b""
                if unzip.eof:
                    unzip = bz2.BZ2Decompressor()
            articles = (rest + data.decode("utf-8", "ignore")).split("</page>")
            rest = articles.pop()
            for article in articles:
                # Only whole articles count. Short ones about places are mostly made by programs, and so are
                # tables, templates and links to files and categories.
                body = article.partition("<text")[2].partition(">")[2]
                if "<ns>0</ns>" not in article or "<redirect" in article or len(body) < 2500:
                    continue
                body = body.replace("&lt;", "<").replace("&gt;", ">")
                text = re.sub(r"\{\{[^{}]*\}\}|\{\|.*?\|\}|<ref.*?</ref>|<[^>]*>|\[\[[^\]|]*:[^\]]*\]\]|\[\[[^\]|]*\||^=.*?=$", " ", body, flags=re.S | re.M)
                found = Counter(word.findall(unicodedata.normalize("NFC", text)))
                # Lists of villages repeat one word many times, so each page counts a word three times at most.
                for w, n in found.items():
                    seen[w] += min(n, 3)
                    pages[w] += 1
    words = []
    for w, n in seen.most_common():
        w = w.strip("\u200c\u200d")
        kinds = {unicodedata.category(c)[0] for c in w if c not in "\u200c\u200d"}
        if 1 < len(w) <= 24 and pages[w] >= 4 and kinds <= {"L", "M"} and "L" in kinds and unicodedata.category(w[0])[0] == "L":
            words.append(w)
    words = list(dict.fromkeys(words))[:KEEP]
    if len(words) < 10000:
        raise SystemExit(f"{lang}: only {len(words)} words")
    Path(folder, f"{lang}.txt").write_text("\n".join(words), encoding="utf-8", newline="\n")
    return f"{lang}: {len(words)} words, starts {words[:8]}"


if __name__ == "__main__":
    Path(sys.argv[1]).mkdir(parents=True, exist_ok=True)
    with ProcessPoolExecutor(3) as pool:
        for line in pool.map(count, [(lang, sys.argv[1]) for lang in LANGUAGES]):
            print(line, flush=True)
