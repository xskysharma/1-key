"""Build the English + Hinglish word list from the English and Hindi lists.

Usage: python -I hinglish.py DICT_FOLDER   (run after dictionaries.py)

Hindi words are written in Roman letters the way people type them in chat:
no accents, long vowels usually single, and silent "a" sounds dropped.
"""
import re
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
lekin par pe aur ya phir fir abhi aaj kal parso subah shaam raat din ghar kaam baat log dost bhai paani
behen didi yaar beta mummy papa ji namaste shukriya dhanyavaad khana pani chai paisa paise jana
aana karna karo karta karti karte karke kiya kiye karunga karungi karenge karoge kijiye jao aao
jaldi chalo chal chale gaya gayi gaye aaya aayi aaye jaa jaldi mat bas bilkul zaroor zarur pata
matlab samajh samjha bolo bol bola boli bolna suno sun suna dekho dekh dekha dekhna dena do diya
lena lo liya milna milte mila mili mil rukो ruko ruk baad pehle saath sath andar bahar upar neeche
idhar udhar yahan yaha wahan waha itna utna kitna kitne kitni zyada thoda thodi sirf hamesha kabhi
shayad sach jhooth pyaar pyar dil yaad neend haal maaf maza chutti zindagi khush dukh accha arre oye kaisa hua hui hue hoga hogi
honge tak liye wala wali wale chahiye sakta sakti sakte lagta lagti laga raha rha rhi rhe kr krna
krta krti krte kro krke gya gyi mje mujhse tumse aapse unse insaan duniya desh shaadi padhai
kaam naam number bhej bhejo bheja bhejna padh padho likh likho soch socho socha soja sona utho
""".split()

# How people really write the commonest Hindi words in chat.
SPELT = dict(pair.split(":") for pair in """nahin:nahi hun:hoon yah:yeh vah:woh ve:wo vo:wo kyon:kyun kyonki:kyunki men:mein thik:theek
achha:acha achhi:achi achhe:ache achchha:acha donon:dono chahie:chahiye chahte:chahte dijie:dijiye kijie:kijiye lijie:lijiye gai:gayi gain:gayin
gae:gaye lie:liye kie:kiye die:diye tumhen:tumhe hamen:hame unhen:unhe inhen:inhe jinhen:jinhe kinhen:kinhe aen:aaye aae:aaye aega:aayega aegi:aayegi aenge:aayenge
jaega:jayega jaegi:jayegi jaenge:jayenge jaen:jaye jae:jaye nae:naye nai:nayi vahan:wahan aj:aaj vala:wala vale:wale vali:wali mainne:maine ham:hum hamne:humne hamare:hamare
huaa:hua huaaa:hua puchh:puch puchha:pucha puchhna:puchna puchho:pucho kuchh:kuch sabhi:sabhi idhar:idhar ghanta:ghanta bachche:bachche rahun:rahun dhundh:dhoondh
dekhen:dekhe karen:kare lagen:lage baten:baatein bat:baat baten:baatein bad:baad sath:saath hath:haath rat:raat dost:dost pas:paas nam:naam kam:kaam bap:baap mata:maata
apko:aapko apka:aapka apki:aapki apke:aapke apne:apne abhi:abhi zarur:zaroor sundar:sundar tabhi:tabhi svagat:swagat parivar:parivar vakt:waqt vaqt:waqt savdhan:savdhan
khub:khoob dur:door dudh:doodh jhuth:jhooth bhukh:bhookh phul:phool skul:school aspatal:hospital hu:hu""".split())


VERBS = """kar ja aa bol dekh sun bata chal de le rakh reh keh mil soch samajh likh padh khel kha pee so uth baith bhej pooch ruk
chhod pakad khol bana laga nikal nikaal pahunch badal bhool jeet haar nach ga hans ro daal dalwa karwa dikha sikha seekh chala bula manga kharid bech
dho khareed jaag bhaag gir todh jod dhoondh sambhal maan jaan pehchan chahta laut guzar""".split()
ENDINGS = "na ta te ti o ne ni unga enge ungi oge ogi ega egi kar ke a e i iye iyega".split()

LONG = {"ा": "aa", "ी": "ee", "ू": "oo"}


def romanise(word: str, long: bool = False) -> str | None:
    """Return None for anything that is not plain Devanagari. `long` writes long vowels inside the word double."""
    # Each syllable is [consonant, vowel]; the vowel "A" may turn out silent.
    parts: list[list[str]] = []
    for i, c in enumerate(word):
        if c in CONSONANTS:
            dotted = i + 1 < len(word) and word[i + 1] == NUKTA
            parts.append([DOTTED.get(c, CONSONANTS[c]) if dotted else CONSONANTS[c], "A"])
        elif c in SIGNS and parts:
            inside = any(k in CONSONANTS for k in word[i + 1:])
            parts[-1][1] = LONG[c] if long and inside and c in LONG else SIGNS[c]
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


def written(word: str) -> str | None:
    """The usual chat spelling. Short words double a long vowel: yaad, neend, door."""
    plain = romanise(word)
    if plain is None or plain in SPELT:
        return plain and SPELT[plain]
    vowels = sum(c in SIGNS or c in VOWELS for c in word)
    return romanise(word, long=True) if vowels == 1 and len(plain) < 7 else plain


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
            usual = written(word)
            add(usual, 150 + rank * 2)
            # Both ways are common, as in pani and paani.
            if roman != usual and roman not in SPELT:
                add(roman, 150 + rank * 3)
            add(romanise(word, long=True), 150 + rank * 4)
            # W for V, and the e that is heard in kehna, rehna and pehle.
            for base in (usual, roman):
                for other in (base.replace("v", "w"), re.sub(r"(?<![aeiou])a(h[^aeiou])", r"e\1", base)):
                    if other != base and rank < 15000:
                        add(other, 180 + rank * 3)
    # Everyday verbs in every form, because a list from articles misses the ones only said to a friend.
    for place, stem in enumerate(VERBS):
        vowel = stem[-1] in "aeiou"
        for step, end in enumerate(ENDINGS):
            if vowel and end[0] == "i" and end != "iye":
                end = "y" + end
            form = stem + ("y" if vowel and end[0] == "e" and end != "ega" else "") + end
            if "aaa" not in form and "oo" + "o" not in form:
                add(form, 700 + place * 25 + step * 60)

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
