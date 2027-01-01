"""Count the most used words of languages that wordfreq does not cover well.

It has no list for most of these, and it cuts Korean words into pieces.

Usage: python -I wikipedia_words.py OUTPUT_FOLDER [LANGUAGE ...]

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
    "ko": (0xAC00, 0xD7A3),
}
# An encyclopaedia has no small talk, so words that people send each other come first.
EVERYDAY = {"ko": """네 응 아니요 아니 나 저 너 우리 내가 제가 네가 나는 저는 나도 저도 너는 너도 우리는 오늘 내일 어제 지금 이따 나중에 아직 벌써 정말 진짜 너무 많이 조금
좀 더 다 잘 왜 뭐 뭐해 어디 어디야 언제 누구 어떻게 얼마나 무슨 그럼 그래 그래요 그런데 근데 그리고 그래서 하지만 그냥 아마 혹시 물론 안녕 안녕하세요 안녕히 가세요
계세요 주무세요 감사합니다 고마워 고마워요 고맙습니다 죄송합니다 미안 미안해 미안해요 괜찮아 괜찮아요 괜찮습니다 알겠습니다 알았어 알았어요 알아 몰라 몰라요 모르겠어 모르겠어요
좋아 좋아요 좋아해 좋습니다 싫어 사랑해 사랑해요 보고 싶어 싶어요 싶습니다 축하해 축하해요 축하합니다 생일 화이팅 반가워 반가워요 반갑습니다 있어 있어요 있습니다 없어 없어요 없습니다
했어 했어요 했습니다 해요 할게 할게요 할까 할까요 하자 하고 하면 해서 해도 갈게 갈게요 가자 가고 가요 갔어 올게 와요 왔어 왔어요 먹었어 먹었어요 먹자 먹고 봐요 봤어 봤어요
주세요 해주세요 보내주세요 부탁해요 부탁드립니다 부탁드려요 전화 문자 사진 친구 엄마 아빠 언니 오빠 누나 형 동생 가족 집 집에 학교 학교에 회사 회사에 밥 점심 저녁 아침 커피 시간 시간이
이거 그거 저거 여기 거기 이건 그건 이게 그게 같아 같아요 맞아 맞아요 그렇구나 그렇군요 그렇죠 재미있어요 맛있어 맛있어요 피곤해 힘들어 배고파 늦어서 빨리 천천히 조심해 조심히 도착했어 도착했습니다 출발했어 이제 다시 같이 함께 먼저""".split()}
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
    words = list(dict.fromkeys(EVERYDAY.get(lang, []) + words))[:KEEP]
    if len(words) < 10000:
        raise SystemExit(f"{lang}: only {len(words)} words")
    Path(folder, f"{lang}.txt").write_text("\n".join(words), encoding="utf-8", newline="\n")
    return f"{lang}: {len(words)} words, starts {words[:8]}"


if __name__ == "__main__":
    Path(sys.argv[1]).mkdir(parents=True, exist_ok=True)
    with ProcessPoolExecutor(3) as pool:
        for line in pool.map(count, [(lang, sys.argv[1]) for lang in sys.argv[2:] or LANGUAGES]):
            print(line, flush=True)
