"""Count which words follow which, for corrections, gliding and the next word.

Usage: python -I sentences.py TATOEBA_FOLDER DICT_FOLDER OUTPUT_FOLDER [HELD_BACK_FOLDER]

Source: Tatoeba sentences (https://tatoeba.org), CC BY 2.0, credited in the app.
One sentence in fifty is never counted, so that the engine can be tested fairly on it.
Each line is a word and then what follows it, with its likelihood as -10 ln(p).
"""
import bz2
import math
import re
import sys
import unicodedata
import zlib
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from dictionaries import in_serbian  # noqa: E402
from hinglish import written  # noqa: E402

CODES = {
    "en": "eng", "hi": "hin", "es": "spa", "fr": "fra", "de": "deu", "pt": "por", "ru": "rus", "it": "ita", "tr": "tur",
    "pl": "pol", "nl": "nld", "uk": "ukr", "cs": "ces", "da": "dan", "sv": "swe", "nb": "nob", "fi": "fin", "hu": "hun",
    "ro": "ron", "el": "ell", "bg": "bul", "ca": "cat", "hr": "hrv", "sr": "srp", "sk": "slk", "lt": "lit", "lv": "lvs",
    "is": "isl", "mk": "mkd", "he": "heb", "ar": "ara", "fa": "pes", "bn": "ben", "id": "ind", "ms": "zsm", "fil": "tgl",
    "mr": "mar", "ur": "urd", "sl": "slv",
}
# Example sentences use the same few people again and again. Nobody else's do.
NAMES = set("सामी लैला सामी को tom tom's mary mary's sami sami's layla layla's yanni skura ziri fadil john bill boston mennad rima ken jane "
            "том тома тому томом мэри мери мария марія том's tomas tomu tomem marie maria tomi marija टॉम मैरी टॉमने मेरी टॉमला मेरीला "
            "טום מרי توم ماري تام مری মেরি টম τομ μαίρη tomek".split())
MOST = {"en": 170_000, "en-hi": 40_000}
PERSIAN = str.maketrans("كي", "کی")


def pieces(text: str, lang: str):
    """Runs of plain words. Names, numbers and marks break a run."""
    text = unicodedata.normalize("NFC", text.replace("\u2019", "'")).lower()
    if lang == "fa":
        text = text.translate(PERSIAN)
    if lang in ("ar", "he"):
        text = "".join(c for c in text if not unicodedata.combining(c))
    for part in re.split(r"[^\w\s'\u200c\u200d\u0900-\u0dff-]|_", text):
        run = []
        for word in part.split():
            word = word.strip("'-")
            if not word or word in NAMES or any(c.isdigit() for c in word):
                yield run
                run = [None]
            else:
                run.append(word)
        yield run


def read(folder: Path, lang: str):
    """Yields (held back?, words)."""
    source = "hi" if lang == "en-hi" else lang
    if lang == "en-hi":
        # Written for 1-key, because no open collection shows how people really chat.
        for line in Path(__file__).with_name("hinglish-chat.txt").read_text("utf8").splitlines():
            for _ in range(12):
                yield False, True, line.split()
    with bz2.open(folder / f"{CODES[source]}.tsv.bz2", "rt", encoding="utf8") as lines:
        for line in lines:
            text = line.rstrip("\n").split("\t")[-1]
            back = zlib.crc32(text.encode()) % 50 == 0
            first = True
            for run in pieces(text, source):
                if lang == "sr":
                    run = [w and (in_serbian(w) if w.isascii() or any(c in "čćžšđ" for c in w) else w) for w in run]
                if lang == "en-hi":
                    run = [w and written(w) for w in run]
                if run:
                    yield back, first, run
                first = False


def main() -> None:
    source, dicts, out = map(Path, sys.argv[1:4])
    held = Path(sys.argv[4]) if len(sys.argv) > 4 else None
    out.mkdir(parents=True, exist_ok=True)
    for lang in [*CODES, "en-hi"]:
        known = set((dicts / f"{lang}.txt").read_text("utf8").splitlines())
        pairs: dict[str, Counter] = defaultdict(Counter)
        kept, tests = 0, []
        for back, first, run in read(source, lang):
            words = run if run[0] is None else ["^" if first else None, *run]
            if back:
                if first and None not in run and 3 <= len(run) <= 14:
                    tests.append(" ".join(run))
                continue
            kept += 1
            for a, b in zip(words, words[1:]):
                if a and b in known and (a == "^" or a in known):
                    pairs[a][b] += 1
        # A pair seen once says little unless the language has few sentences.
        least = 1 if kept < 30_000 else 2 if kept < 300_000 else 3
        every = sorted(((n, a, b) for a, c in pairs.items() for b, n in c.items() if n >= least), key=lambda t: (-t[0], t[1], t[2]))
        chosen: dict[str, list] = defaultdict(list)
        for n, a, b in every[:MOST.get(lang, 60_000)]:
            chosen[a].append((b, n))
        lines = []
        for a, next_words in sorted(chosen.items()):
            # Absolute discounting leaves room for words that were never seen here.
            total = sum(pairs[a].values()) + 4
            lines.append(a + " " + " ".join(f"{b} {round(-10 * math.log((n - 0.6) / total))}" for b, n in next_words))
        path = out / f"{lang}.txt"
        path.write_text("\n".join(lines), encoding="utf8", newline="\n")
        if held:
            held.mkdir(parents=True, exist_ok=True)
            (held / f"{lang}.txt").write_text("\n".join(sorted(set(tests), key=lambda t: zlib.crc32(t[::-1].encode()))[:6000]), encoding="utf8", newline="\n")
        print(f"{lang}: {kept} runs, {min(len(every), MOST.get(lang, 60_000))} of {len(every)} pairs, {path.stat().st_size // 1024} KB, {len(tests)} held back")


if __name__ == "__main__":
    main()
