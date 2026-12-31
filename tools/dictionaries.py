"""Write one frequency-ordered word list per language.

Usage: python -I dictionaries.py OUTPUT_FOLDER [LANGUAGE ...]

Source: wordfreq 3.1.1 by Robyn Speer and contributors. The derived lists are
shared under CC BY-SA 4.0 and credited in the app's licences screen.
"""
import sys
import unicodedata
from pathlib import Path

from wordfreq import top_n_list

# How many entries to read for each language. Chinese and Japanese are in readings.py.
LANGUAGES = {
    "en": 60000, "hi": 40000, "es": 50000, "ar": 50000,
    "fr": 50000, "bn": 40000, "pt": 50000, "ru": 60000, "id": 40000,
    "ur": 40000, "de": 60000, "tr": 50000, "vi": 30000,
    "it": 50000, "nl": 50000, "pl": 60000, "uk": 50000, "fa": 40000, "ta": 40000, "ko": 40000,
    "bg": 50000, "ca": 40000, "cs": 60000, "da": 50000, "el": 50000, "fi": 60000, "fil": 30000,
    "he": 50000, "hu": 60000, "is": 40000, "lt": 50000, "lv": 40000, "mk": 40000, "ms": 40000,
    "nb": 50000, "ro": 50000, "hr": 50000, "sr": 50000, "sk": 50000, "sl": 50000, "sv": 50000,
}

# wordfreq keeps Croatian and Serbian as one list in Latin letters.
SHARED = {"hr": "sh", "sr": "sh"}
SERBIAN = {
    "lj": "љ", "nj": "њ", "dž": "џ", "a": "а", "b": "б", "v": "в", "g": "г", "d": "д", "đ": "ђ", "e": "е", "ž": "ж",
    "z": "з", "i": "и", "j": "ј", "k": "к", "l": "л", "m": "м", "n": "н", "o": "о", "p": "п", "r": "р", "s": "с",
    "t": "т", "ć": "ћ", "u": "у", "f": "ф", "h": "х", "c": "ц", "č": "ч", "š": "ш",
}
OTHER_SCRIPTS = {"zh", "hi", "ar", "bn", "ru", "ur", "ja", "uk", "fa", "ta", "ko", "bg", "el", "he", "mk", "sr"}


def in_serbian(word: str) -> str:
    out = ""
    while word:
        size = 2 if word[:2] in SERBIAN else 1
        out += SERBIAN.get(word[:size], "?")
        word = word[size:]
    return out

# Real one-letter words. Other single letters in the data are noise.
SINGLE = {
    "en": {"a", "i"}, "es": {"a", "e", "o", "u", "y"}, "fr": {"a", "à", "y"},
    "pt": {"a", "e", "o", "à", "é"}, "ru": set("авикосуя"), "tr": {"o"},
}


# Frequent on the web but not correct spellings, so they must not count as known.
MISSPELT = {
    "en": set(
        "teh hte thier definately definatly seperate seperated seperately occured occurence "
        "occuring goverment recieve recieved beleive beleived wierd untill tommorow tommorrow "
        "tomorow alot begining enviroment noticable neccessary necesary accomodate accomodation "
        "acheive acheived arguement calender collegue commited concious embarass existance foriegn "
        "freind fourty gaurd grammer happend immediatly independant knowlege liason maintainance "
        "millenium mispell occassion occassionally paralel persistant posession prefered publically "
        "realy reccomend recomend refered relevent succesful successfull suprise suprised truely "
        "unfortunatly usefull vaccum writting becasue shoudl woudl coudl adn "
        "thats dont doesnt didnt isnt wasnt arent werent havent hasnt hadnt couldnt wouldnt "
        "shouldnt youre theyre ive im theres whats".split()
    ),
}


# Written lists come mostly from articles. People type these far more often in messages.
CHAT = """hi hey hello thanks thank please sorry okay ok yes yeah yep nope bye lol
morning afternoon evening tonight tomorrow today yesterday soon later welcome
congratulations congrats birthday happy miss love awesome amazing cool great nice
sure maybe because really coming going home dinner lunch call text meeting""".split()


def lift(words: list[str]) -> list[str]:
    """Give everyday message words the place of a word four times as common. A greeting starts most chats."""
    place = {w: i for i, w in enumerate(words)}
    return sorted(words, key=lambda w: place[w] / (16 if w == "hello" else 4) if w in CHAT else place[w])


# Letters that show a word is from a neighbouring language or badly typed.
FOREIGN = {"uk": "ыэъё", "ro": "ã", "bg": "ыэё", "mk": "ыэйщъь", "hr": "qwxy"}
# Persian is often typed with the Arabic forms of two letters.
PERSIAN = str.maketrans("كي", "کی")


def is_word(word: str, lang: str) -> bool:
    if word in MISSPELT.get(lang, ()):
        return False
    if len(word) > 24:
        return False
    if len(word) == 1 and lang not in ("zh", "ja"):
        return word in SINGLE.get(lang, set())
    body = word.replace("'", "").replace("\u2019", "").replace("\u200c", "").replace("\u200d", "")
    if lang == "vi":
        body = body.replace(" ", "")
    if not body or not all(unicodedata.category(c)[0] in "LM" for c in body):
        return False
    # Keep Latin words out of the lists for other scripts.
    if lang in OTHER_SCRIPTS:
        if any(unicodedata.name(c, "").startswith("LATIN") for c in body):
            return False
    if lang == "ko":
        return all("\uac00" <= c <= "\ud7a3" for c in body)
    return not any(c in FOREIGN.get(lang, "") for c in body)


# How many times more common the accented spelling must be before the plain one counts as a shortcut.
PLAIN = {lang: 4 for lang in ("pl", "cs", "sk", "ro", "lt", "lv", "hr", "hu", "is", "sl", "tr", "ca")} | {"el": 1}


def proper(words: list[str], times: int) -> list[str]:
    """Leave out words typed without their accents, such as "dziekuje" for "dziękuję"."""
    def plain(word: str) -> str:
        letters = unicodedata.normalize("NFD", word.replace("ł", "l").replace("đ", "d").replace("ı", "i"))
        return "".join(c for c in letters if not unicodedata.combining(c))

    best: dict[str, int] = {}
    for rank, word in enumerate(words):
        if plain(word) != word:
            best.setdefault(plain(word), rank)
    return [w for rank, w in enumerate(words) if w not in best or rank < (best[w] + 25) * times]


def main() -> None:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for lang, count in LANGUAGES.items():
        if sys.argv[2:] and lang not in sys.argv[2:]:
            continue
        found = top_n_list(SHARED.get(lang, lang), count)
        if lang == "sr":
            found = map(in_serbian, found)
        if lang == "fa":
            found = [w.translate(PERSIAN) for w in found]
        words = [w for w in found if is_word(w, lang)]
        words = list(dict.fromkeys(unicodedata.normalize("NFC", w) for w in words))
        if lang in PLAIN:
            words = proper(words, PLAIN[lang])
        if lang == "en":
            words = lift(words)
        if len(words) < 8000:
            raise SystemExit(f"{lang}: only {len(words)} words, expected at least 8000")
        path = out / f"{lang}.txt"
        path.write_text("\n".join(words), encoding="utf-8", newline="\n")
        print(f"{lang}: {len(words)} words, {path.stat().st_size // 1024} KB, starts {words[:6]}")


if __name__ == "__main__":
    main()
