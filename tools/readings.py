"""Write the reading lists for Chinese (pinyin) and Japanese (kana).

Usage: python -I readings.py OUTPUT_FOLDER LIBRARY_FOLDER...

Each line is "reading<TAB>word<TAB>cost", sorted by reading. A lower cost means a
more common word. Chinese lines also end with the first letter of each sound. Words and their order: wordfreq (CC BY-SA 4.0). Readings:
pypinyin (MIT) and UniDic through fugashi (BSD).
"""
import math
import sys
from pathlib import Path

sys.path[:0] = sys.argv[2:]
from fugashi import Tagger
from pypinyin import Style, lazy_pinyin, pinyin
from wordfreq import top_n_list


def cost(rank: int) -> int:
    return round(10 * (math.log(rank + 1) + 2.3))


def write(path: Path, rows: dict) -> None:
    lines = []
    for (reading, word), c in rows.items():
        parts = reading.split("'")
        initials = "\t" + "".join(p[0] for p in parts) if 2 <= len(parts) <= 6 else ""
        lines.append((reading.replace("'", ""), c, word, initials))
    lines.sort()
    path.write_text("\n".join(f"{a}\t{b}\t{c}{i}" for a, c, b, i in lines), encoding="utf-8", newline="\n")
    print(path.name, len(lines), path.stat().st_size // 1024, "KB")


def han(text: str) -> bool:
    return all("\u4e00" <= c <= "\u9fff" or c == "\u3007" for c in text)


def chinese() -> dict:
    rows = {}
    for rank, word in enumerate(w for w in top_n_list("zh", 60000) if han(w) and len(w) < 9):
        reading = lazy_pinyin(word, errors="ignore")
        if len(reading) == len(word):
            rows.setdefault(("'".join(reading), word), cost(rank))
        if len(word) == 1:
            # Most characters with two readings use the first far more often.
            for i, other in enumerate(pinyin(word, style=Style.NORMAL, heteronym=True)[0][:4]):
                key = (other.replace("\u00fc", "v"), word)
                rows.setdefault(key, cost(rank) + 25 + 10 * i)
    for word in CHINESE_PHRASES:
        rows[("'".join(lazy_pinyin(word)), word)] = min(110, rows.get(("'".join(lazy_pinyin(word)), word), 999))
    # Everyday second readings that deserve a high place.
    for reading, word, c in [("hai", "还", 55), ("huan", "还", 95), ("dou", "都", 55), ("hang", "行", 85), ("xing", "行", 70), ("le", "了", 35), ("de", "得", 60), ("zhang", "长", 80), ("chang", "长", 78), ("shei", "谁", 75), ("shui", "谁", 90), ("na", "那", 58), ("nei", "那", 95), ("zhe", "这", 50), ("lv", "绿", 95), ("nv", "女", 75)]:
        rows[(reading, word)] = c
    return rows


# Everyday phrases that a word list does not hold, written for 1-key.
CHINESE_PHRASES = """多少钱 我想去 我想要 我想你 想不想 要不要 好不好 是不是 有没有 能不能 会不会 对不起 没关系 不客气 不用谢 怎么办 怎么样 怎么了 为什么 干什么 做什么
什么时候 在哪里 在哪儿 我爱你 我知道 不知道 我明白 没问题 没事 晚安 早上好 下午好 晚上好 新年快乐 生日快乐 恭喜发财 一路平安 好久不见 辛苦了 加油 等一下 马上到
我到了 你到了吗 吃饭了吗 吃了吗 睡了吗 在吗 在干嘛 好的 好吧 可以吗 行不行 太好了 太贵了 便宜点 请问 谢谢你 非常感谢 祝你好运 注意安全 保重身体 几点了 现在几点 快一点 慢一点
我觉得 我认为 我喜欢 我不喜欢 你喜欢 我也是 我也想 真的吗 当然可以 明天见 回头见 周末愉快 你叫什么名字 很高兴认识你""".split()
JAPANESE_PHRASES = """ありがとうございます ありがとうございました おはようございます おやすみなさい お願いします よろしくお願いします すみません ごめんなさい 失礼します
お疲れ様です お疲れ様でした いただきます ごちそうさまでした いってきます ただいま おかえりなさい はじめまして お久しぶりです しています している していました してください しましょう
しました しません でしょうか でしょう ですか ました ません ています ている てください ではありません じゃない だと思います と思います かもしれません なければなりません
分かりました 分かりません 了解です 大丈夫です 楽しみにしています 気をつけて お元気ですか お誕生日おめでとう 明けましておめでとうございます 今どこ 何時ですか いくらですか 行きたい 食べたい""".split()


KATAKANA = {chr(c): chr(c - 0x60) for c in range(0x30A1, 0x30F7)}


def hiragana(text: str) -> str:
    return "".join(KATAKANA.get(c, c) for c in text)


def kana_only(text: str) -> bool:
    return bool(text) and all("\u3041" <= c <= "\u3096" or c == "\u30fc" for c in text)


# The dictionary's first reading is formal for these. This is what people type.
EVERYDAY = {
    "私": "わたし", "明日": "あした あす", "昨日": "きのう", "一人": "ひとり", "二人": "ふたり", "何": "なに なん", "人": "ひと じん にん",
    "日": "ひ にち", "今日": "きょう", "大人": "おとな", "今年": "ことし", "方": "ほう かた", "家": "いえ うち", "日本": "にほん にっぽん",
    "一日": "いちにち ついたち", "時": "とき じ", "分": "ぶん ふん", "年": "ねん とし", "月": "つき げつ がつ", "上手": "じょうず", "下手": "へた",
    "お母さん": "おかあさん", "お父さん": "おとうさん", "今": "いま", "後": "あと ご", "中": "なか ちゅう", "行く": "いく", "他": "ほか", "開く": "ひらく あく",
}


def japanese() -> dict:
    tagger = Tagger()
    rows = {}
    for rank, word in enumerate(w for w in top_n_list("ja", 60000) if not any(c.isascii() or c.isdigit() for c in w) and len(w) < 13):
        readings = EVERYDAY.get(word, "").split()
        if kana_only(hiragana(word)):
            readings = [hiragana(word)]
        for path in tagger.nbestToNodeList(word, 6) if not readings else []:
            parts = [hiragana(n.feature.kana or "") for n in path]
            joined = "".join(parts)
            if all(parts) and kana_only(joined) and joined not in readings:
                readings.append(joined)
        for i, reading in enumerate(readings[: 4 if rank < 8000 else 1]):
            rows.setdefault((reading, word), cost(rank) + 15 * i)
    for word in JAPANESE_PHRASES:
        reading = hiragana("".join(n.feature.kana or n.surface for n in tagger(word)))
        rows[(reading, word)] = min(105, rows.get((reading, word), 999))
    return rows


out = Path(sys.argv[1])
write(out / "zh-read.txt", chinese())
write(out / "ja-read.txt", japanese())
