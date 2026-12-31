"""Build the English + Hinglish word list from the English and Hindi lists.

Usage: python -I hinglish.py DICT_FOLDER   (run after dictionaries.py)

Hindi words are written in Roman letters the way people type them in chat:
no accents, long vowels usually single, and silent "a" sounds dropped.
"""
import sys
from pathlib import Path

CONSONANTS = {
    "क": "k", "ख": "kh", "ग": "g", "घ": "gh", "ङ": "n", "च": "ch", "छ": "chh", "ज": "j",
    "झ": "jh", "ञ": "n", "ट": "t", "ठ": "th", "ड": "d", "ढ": "dh", "ण": "n", "त": "t",
    "थ": "th", "द": "d", "ध": "dh", "न": "n", "प": "p", "फ": "ph", "ब": "b", "भ": "bh",
    "म": "m", "य": "y", "र": "r", "ल": "l", "व": "v", "श": "sh", "ष": "sh", "स": "s", "ह": "h",
}
DOTTED = {"क": "q", "ख": "kh", "ग": "g", "ज": "z", "ड": "d", "ढ": "dh", "फ": "f"}
SIGNS = {"ा": "a", "ि": "i", "ी": "i", "ु": "u", "ू": "u", "े": "e", "ै": "ai", "ो": "o", "ौ": "au", "ृ": "ri", "ॉ": "o"}
VOWELS = {"अ": "a", "आ": "aa", "इ": "i", "ई": "i", "उ": "u", "ऊ": "u", "ए": "e", "ऐ": "ai", "ओ": "o", "औ": "au", "ऋ": "ri", "ऑ": "o"}
NUKTA, VIRAMA = "\u093c", "\u094d"

# Everyday chat words, most common first, including the short spellings.
CHAT = """
hai nahi kya ho main ki ka ke ko se me mein bhi toh to hi kar tum aap hu hoon hain tha thi the
raha rahi rahe ab yeh ye woh wo haan ha kaise kaisa kaisi kyu kyun kyunki kab kahan kaha kaun
kuch koi sab bahut bohot bht acha accha achha theek thik sahi nhi nahin hum mera meri mere tera
teri tere apna apni apne aapka aapki aapke tumhara tumhari tumhare hamara hamari hamare mujhe
tujhe tumhe unhe inhe usse isse uska uski uske iska iski iske unka unki unke jo jab tab agar
lekin par pe aur ya phir fir abhi aaj kal parso subah shaam raat din ghar kaam baat log dost bhai
behen didi yaar beta mummy papa ji namaste shukriya dhanyavaad khana pani chai paisa paise jana
aana karna karo karta karti karte karke kiya kiye karunga karungi karenge karoge kijiye jao aao
jaldi chalo chal chale gaya gayi gaye aaya aayi aaye jaa jaldi mat bas bilkul zaroor zarur pata
matlab samajh samjha bolo bol bola boli bolna suno sun suna dekho dekh dekha dekhna dena do diya
lena lo liya milna milte mila mili mil rukो ruko ruk baad pehle saath sath andar bahar upar neeche
idhar udhar yahan yaha wahan waha itna utna kitna kitne kitni zyada thoda thodi sirf hamesha kabhi
shayad sach jhooth pyaar pyar dil zindagi khush dukh accha arre oye kaisa hua hui hue hoga hogi
honge tak liye wala wali wale chahiye sakta sakti sakte lagta lagti laga raha rha rhi rhe kr krna
krta krti krte kro krke gya gyi mje mujhse tumse aapse unse insaan duniya desh shaadi padhai
kaam naam number bhej bhejo bheja bhejna padh padho likh likho soch socho socha soja sona utho
""".split()


def romanise(word: str) -> str | None:
    """Return None for anything that is not plain Devanagari."""
    # Each syllable is [consonant, vowel]; the vowel "A" may turn out silent.
    parts: list[list[str]] = []
    for i, c in enumerate(word):
        if c in CONSONANTS:
            dotted = i + 1 < len(word) and word[i + 1] == NUKTA
            parts.append([DOTTED.get(c, CONSONANTS[c]) if dotted else CONSONANTS[c], "A"])
        elif c in SIGNS and parts:
            parts[-1][1] = SIGNS[c]
        elif c in VOWELS:
            parts.append(["", VOWELS[c]])
        elif c == VIRAMA and parts:
            parts[-1][1] = ""
        elif c in "ंँ" and parts:
            parts.append(["n", ""])
        elif c not in (NUKTA, "\u200c", "\u200d"):
            return None
    # A final "a" is silent, and so is one between two sounded syllables.
    for i in range(len(parts) - 1, 0, -1):
        if parts[i][1] != "A":
            continue
        last = i == len(parts) - 1
        between = not last and parts[i - 1][1] != "" and parts[i + 1][1] not in ("", "A") and parts[i + 1][0]
        # "rajya" and "mitra" keep their final sound; "dost" does not.
        keeps = last and parts[i - 1][1] == "" and parts[i][0] in ("y", "r", "v")
        if (last or between) and not keeps:
            parts[i][1] = ""
    roman = "".join(c + v for c, v in parts).replace("A", "a")
    return roman.replace("chchh", "chh").replace("chch", "cch")


def main() -> None:
    folder = Path(sys.argv[1])
    english = (folder / "en.txt").read_text(encoding="utf-8").splitlines()
    hindi = (folder / "hi.txt").read_text(encoding="utf-8").splitlines()
    ranked: dict[str, float] = {}

    def add(word: str, rank: float) -> None:
        ranked[word] = min(rank, ranked.get(word, rank))

    for rank, word in enumerate(w for w in CHAT if w.isascii()):
        add(word, 5 + rank * 2.5)
    for rank, word in enumerate(english):
        add(word, rank)
    for rank, word in enumerate(hindi):
        roman = romanise(word)
        # Very short results collide with English too often to be useful.
        if roman and roman.isascii() and 3 <= len(roman) <= 18:
            add(roman, 150 + rank * 2)

    for word, wanted in {"नमस्ते": "namaste", "दोस्त": "dost", "करना": "karna", "समझना": "samajhna",
                         "ज़रूर": "zarur", "हिंदी": "hindi", "आपका": "aapka", "कमल": "kamal", "राज्य": "rajya",
                         "मित्र": "mitra", "अच्छा": "achha", "बच्चा": "baccha"}.items():
        if romanise(word) != wanted:
            raise SystemExit(f"{word} gave {romanise(word)}, wanted {wanted}")
    words = sorted(ranked, key=ranked.__getitem__)
    (folder / "en-hi.txt").write_text("\n".join(words), encoding="utf-8", newline="\n")
    # The same pairs the other way round, for writing Hinglish in Hindi script.
    pairs: dict[str, str] = {}
    for word in hindi:
        roman = romanise(word)
        if roman and roman.isascii():
            pairs.setdefault(roman, word)
    (folder / "roman-hi.txt").write_text("\n".join(f"{r}\t{w}" for r, w in pairs.items()), encoding="utf-8", newline="\n")
    print(f"en-hi: {len(words)} words, {len(words) - len(english)} more than English alone")
    print("sample:", " ".join(filter(None, map(romanise, hindi[200:230]))))


if __name__ == "__main__":
    main()
