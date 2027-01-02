package com.onewave.onekey.keyboard

enum class Kind { TEXT, SHIFT, DELETE, SPACE, ENTER, EMOJI, SYMBOLS, MORE_SYMBOLS, LETTERS, NUMPAD }

/** A key with its place on the board. Positions are filled in by [Board.place]. */
class Key(
    val kind: Kind,
    val text: String = "",
    /** Typed by holding the key, and shown small in its corner. */
    val hint: String = "",
    val weight: Float = 1f,
) {
    var left = 0f
    var top = 0f
    var right = 0f
    var bottom = 0f
    val centreX get() = (left + right) / 2
    val centreY get() = (top + bottom) / 2
}

/** Keeps two word parts close without joining their letters, as in می‌خواهم. */
const val HALF_SPACE = "\u200c"

/** Which keys the user wants to see. */
data class KeyChoice(val emoji: Boolean = true, val comma: Boolean = true, val period: Boolean = true, val symbols: Boolean = true)

/** Letters for one language, plus how it is named and which word list it uses. */
class Language(
    val code: String,
    val name: String,
    val dictionary: String,
    rows: List<String>,
    /** Extra letters offered when a key is held. */
    accents: Map<Char, String> = emptyMap(),
    /** What Shift shows in scripts without capital letters, in the same places as [rows]. */
    shift: List<String> = emptyList(),
    /** What ends a sentence. Pressing Space twice types it. */
    val stop: String = ".",
    private val comma: String = ",",
    private val latin: Boolean = true,
) {
    // A row with spaces lists its keys one by one, for keys that hold two characters.
    private val rows = rows.map(::keys)
    private val second: Map<String, String> =
        if (code in CAPITALS) emptyMap()
        else if (shift.isEmpty() && !latin) accents.entries.associate { it.key.toString() to it.value.take(1) }
        else this.rows.zip(shift.map(::keys)).flatMap { (base, alternate) -> base.zip(alternate) }.toMap()
    private val locale = java.util.Locale.forLanguageTag(code.substringBefore('-'))

    /** Holding a key always offers its second letter too. */
    val accents = if (latin) accents else second.filterKeys { it.length == 1 }.mapKeys { it.key[0] } + accents.mapValues { (key, more) -> (second[key.toString()].orEmpty() + more).toList().distinct().joinToString("") }

    /** Does this script have capital letters? */
    val cased = latin && code !in setOf("zh", "ja") || code in CAPITALS
    /**
     * Korean and many Indian words join with their endings in too many ways for any list, and the
     * lists counted from Wikipedia are small. There, Space only changes an obvious slip in a long word.
     */
    val careful = code in setOf("ko", "ta", "te", "kn", "ml", "mr", "gu", "pa", "ne")
    /** The name in English, to find a language in a script you cannot read. */
    val english: String get() = if (code == "en-hi") "Hindi in English letters" else locale.getDisplayLanguage(java.util.Locale.ENGLISH)
    /** Can it write passwords and web addresses? */
    val webReady = latin && code !in setOf("zh", "ja")
    val letters = (this.rows.flatten() + second.values + (if (!latin) this.accents.values else emptyList())).joinToString("").toSet().joinToString("")

    /** What a key gives with Shift. Turkish i becomes İ, and Hindi keys show their second letter. */
    fun upper(text: String) = second[text] ?: if (cased) text.uppercase(locale) else text
    fun lower(text: String) = text.lowercase(locale)
    fun title(text: String) = if (cased && text.isNotEmpty()) text.take(1).uppercase(locale) + text.drop(1) else text

    private fun keys(row: String) = if (' ' in row) row.split(' ') else row.map(Char::toString)

    fun board(numberRow: Boolean, keys: KeyChoice = KeyChoice()): Board {
        val out = mutableListOf<List<Key>>()
        if (numberRow) out += DIGITS.map { Key(Kind.TEXT, it.toString()) }
        rows.forEachIndexed { index, row ->
            val letters = row.mapIndexed { i, c ->
                val marks = if (stop == "。") WIDE_HINTS else HINTS
                val hints = if (index == 0) (if (numberRow) "" else DIGITS) else if (keys.symbols) marks[index - 1] else ""
                Key(Kind.TEXT, c, hints.getOrNull(i)?.toString().orEmpty())
            }
            out += if (index == rows.lastIndex) {
                listOf(Key(Kind.SHIFT, weight = 1.5f)) + letters + Key(Kind.DELETE, weight = 1.5f)
            } else {
                letters
            }
        }
        val bottom = Board.bottomRow(Kind.SYMBOLS, keys, comma, stop)
        // Persian joins word parts with a half-space, so it has its own key next to Space.
        out += if (code != "fa") bottom else bottom.flatMap { if (it.kind == Kind.SPACE) listOf(it, Key(Kind.TEXT, HALF_SPACE)) else listOf(it) }
        return Board(out)
    }

    companion object {
        /** Scripts other than Latin that have capital letters. */
        private val CAPITALS = setOf("ru", "uk", "bg", "mk", "sr", "el")
        private const val DIGITS = "1234567890"
        private val HINTS = listOf("@#₹_&-+()", "*\"':;!?")
        private val WIDE_HINTS = listOf("@#¥_&-+（）", "*“‘：；！？")
        private val QWERTY = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

        val all = listOf(
            Language("en-hi", "English + Hinglish", "en-hi", QWERTY),
            Language("en", "English", "en", QWERTY, mapOf('e' to "éèê", 'a' to "àâä", 'c' to "ç", 'i' to "ïî", 'o' to "öô", 'u' to "üû", 'n' to "ñ")),
            Language(
                "hi", "हिन्दी", "hi", listOf("ौैाीूबहगदजड", "ोे्िुपरकतचट", "ंमनवलसय़"),
                mapOf('ा' to "ॉऑ", 'आ' to "ऑ", 'ं' to "ःँ", 'र' to "ऋृ"),
                shift = listOf("औऐआईऊभङघधझढ", "ओएअइउफऋखथछठ", "ँणञृळशषॉ"), stop = "।", latin = false,
            ),
            Language(
                "bn", "বাংলা", "bn", listOf("ৌৈাীূবহগদজড", "োে্িুপরকতচট", "ং ম ন য় ল স য ়"),
                shift = listOf("ঔঐআঈঊভঙঘধঝঢ", "ওএঅইউফৎখথছঠ", "ঁণঞঃৃশষঋ"), stop = "।", latin = false,
            ),
            Language("mr", "मराठी", "mr", listOf("ौैाीूबहगदजड", "ोे्िुपरकतचट", "ंमनवलसय़"), mapOf('ा' to "ॉऑॲॅ", 'आ' to "ऑ", 'ं' to "ःँ", 'र' to "ऋृऱ"), shift = listOf("औऐआईऊभङघधझढ", "ओएअइउफऋखथछठ", "ँणञृळशषॉ"), latin = false),
            Language("te", "తెలుగు", "te", listOf("ౌైాీూబహగదజడ", "ోే్ిుపరకతచట", "ెొంమనవలసయ"), mapOf('ర' to "ృఋ"), shift = listOf("ఔఐఆఈఊభఙఘధఝఢ", "ఓఏఅఇఉఫఱఖథఛఠ", "ఎఒఁణఞఃళశష"), latin = false),
            Language("gu", "ગુજરાતી", "gu", listOf("ૌૈાીૂબહગદજડ", "ોે્િુપરકતચટ", "ંમનવલસયળ"), mapOf('ા' to "ૉઑ", 'ર' to "ઋૃ", 'ે' to "ૅઍ", 'ં' to "ઃઁ", 'ય' to "઼"), shift = listOf("ઔઐઆઈઊભઙઘધઝઢ", "ઓએઅઇઉફઋખથછઠ", "ઁણઞૃઃશષૉ"), latin = false),
            Language("kn", "ಕನ್ನಡ", "kn", listOf("ೌೈಾೀೂಬಹಗದಜಡ", "ೋೇ್ಿುಪರಕತಚಟ", "ೆೊಂಮನವಲಸಯ"), mapOf('ರ' to "ೃಋ"), shift = listOf("ಔಐಆಈಊಭಙಘಧಝಢ", "ಓಏಅಇಉಫಱಖಥಛಠ", "ಎಒ಼ಣಞಃಳಶಷ"), latin = false),
            Language("ml", "മലയാളം", "ml", listOf("ൗൈാീൂബഹഗദജഡ", "ോേ്ിുപരകതചട", "െൊംമനവലസയ"), mapOf('ര' to "ർൃഋ", 'ന' to "ൻൺ", 'ല' to "ൽൾ", 'ക' to "ൿ"), shift = listOf("ഔഐആഈഊഭങഘധഝഢ", "ഓഏഅഇഉഫറഖഥഛഠ", "എഒഴണഞഃളശഷ"), latin = false),
            Language("pa", "ਪੰਜਾਬੀ", "pa", listOf("ੌੈਾੀੂਬਹਗਦਜਡ", "ੋੇ੍ਿੁਪਰਕਤਚਟ", "ੰਮਨਵਲਸਯੱ"), mapOf('ਯ' to "਼", 'ਾ' to "ੳੲ", 'ਹ' to "ਃ"), shift = listOf("ਔਐਆਈਊਭਙਘਧਝਢ", "ਓਏਅਇਉਫੜਖਥਛਠ", "ਂ ਣ ਞ ਁ ਲ਼ ਸ਼ ਜ਼ ਖ਼"), stop = "।", latin = false),
            Language("ne", "नेपाली", "ne", listOf("ौैाीूबहगदजड", "ोे्िुपरकतचट", "ंमनवलसय़"), mapOf('ा' to "ॉऑ", 'आ' to "ऑ", 'ं' to "ःँ", 'र' to "ऋृ"), shift = listOf("औऐआईऊभङघधझढ", "ओएअइउफऋखथछठ", "ँणञृळशषॉ"), stop = "।", latin = false),
            Language("ta", "தமிழ்", "ta", listOf("ௌைாீூபகதசடற", "ோே்ிுரலளழனண", "ெொமநவயஸ"), shift = listOf("ஔஐஆஈஊஹஙஜஞஷ௹", "ஓஏஅஇஉஃ௳௴௵௸௺", "எஒ"), latin = false),
            Language("zh", "中文 (拼音)", "zh", QWERTY, stop = "。", comma = "，"),
            Language("ja", "日本語 (ローマ字)", "ja", listOf("qwertyuiop", "asdfghjklー", "zxcvbnm"), stop = "。", comma = "、"),
            Language("vi", "Tiếng Việt (Telex)", "vi", QWERTY, mapOf('a' to "ăâáàảãạ", 'd' to "đ", 'e' to "êéèẻẽẹ", 'i' to "íìỉĩị", 'o' to "ôơóòỏõọ", 'u' to "ưúùủũụ", 'y' to "ýỳỷỹỵ")),
            Language("es", "Español", "es", listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm"), mapOf('a' to "á", 'e' to "é", 'i' to "í", 'o' to "ó", 'u' to "úü")),
            Language("fr", "Français", "fr", listOf("azertyuiop", "qsdfghjklm", "wxcvbn"), mapOf('e' to "éèêë", 'a' to "àâæ", 'c' to "ç", 'i' to "îï", 'o' to "ôœ", 'u' to "ùûü", 'y' to "ÿ")),
            Language("de", "Deutsch", "de", listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnm"), mapOf('s' to "ß")),
            Language("pt", "Português", "pt", QWERTY, mapOf('a' to "ãáâà", 'c' to "ç", 'e' to "éê", 'i' to "í", 'o' to "õóôº", 'u' to "úü")),
            Language("id", "Indonesia", "id", QWERTY),
            Language("tr", "Türkçe", "tr", listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"), mapOf('a' to "â", 'u' to "û", 'i' to "î")),
            Language("ru", "Русский", "ru", listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю"), mapOf('е' to "ё", 'ь' to "ъ"), stop = ".", comma = ",", latin = false),
            Language("ar", "العربية", "ar", listOf("ضصثقفغعهخحج", "شسيبلاتنمكط", "ذءؤرىةوزظد"), mapOf('ا' to "أإآ", 'ي' to "ئ"), stop = ".", comma = "،", latin = false),
            Language(
                "ur", "اردو", "ur", listOf("قوعرتےءیہپ", "اسدفگحجکل", "زشچطبنم"),
                mapOf('ہ' to "ھۃه", 'ی' to "ئيى", 'ک' to "خك", 'ا' to "آأإ", 'و' to "ؤ"),
                shift = listOf("\u0652ؤ\u064Eڑٹۓئ\u0650ۃ\u064F", "آصڈ\u0651غھضخ\u0670", "ذژثظۂں\u0654"), stop = "۔", comma = "،", latin = false,
            ),
            Language("ko", "한국어", "ko", listOf("ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ", "ㅁㄴㅇㄹㅎㅗㅓㅏㅣ", "ㅋㅌㅊㅍㅠㅜㅡ"), shift = listOf("ㅃㅉㄸㄲㅆㅛㅕㅑㅒㅖ"), latin = false),
            Language("fil", "Filipino", "fil", QWERTY, mapOf('n' to "ñ", 'a' to "áàâ", 'e' to "éèê", 'i' to "íìî", 'o' to "óòô", 'u' to "úùû")),
            Language("ms", "Bahasa Melayu", "ms", QWERTY),
            Language("it", "Italiano", "it", QWERTY, mapOf('a' to "àá", 'e' to "èé", 'i' to "ìí", 'o' to "òó", 'u' to "ùú")),
            Language("nl", "Nederlands", "nl", QWERTY, mapOf('a' to "áàä", 'e' to "ëéèê", 'i' to "ïí", 'o' to "öó", 'u' to "üú")),
            Language("pl", "Polski", "pl", QWERTY, mapOf('a' to "ą", 'c' to "ć", 'e' to "ę", 'l' to "ł", 'n' to "ń", 'o' to "ó", 's' to "ś", 'z' to "żź")),
            Language("ro", "Română", "ro", QWERTY, mapOf('a' to "ăâ", 'i' to "î", 's' to "șş", 't' to "țţ")),
            Language("ca", "Català", "ca", listOf("qwertyuiop", "asdfghjklç", "zxcvbnm"), mapOf('a' to "àá", 'n' to "ñ", 'e' to "èé", 'i' to "íï", 'o' to "òó", 'u' to "úü")),
            Language("cs", "Čeština", "cs", listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"), mapOf('a' to "á", 'c' to "č", 'd' to "ď", 'e' to "ěé", 'i' to "í", 'n' to "ň", 'o' to "ó", 'r' to "ř", 's' to "š", 't' to "ť", 'u' to "ůú", 'y' to "ý", 'z' to "ž")),
            Language("sk", "Slovenčina", "sk", listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"), mapOf('a' to "áä", 'c' to "č", 'd' to "ď", 'e' to "é", 'i' to "í", 'l' to "ľĺ", 'n' to "ň", 'o' to "óô", 'r' to "ŕ", 's' to "š", 't' to "ť", 'u' to "ú", 'y' to "ý", 'z' to "ž")),
            Language("hu", "Magyar", "hu", listOf("qwertzuiopő", "asdfghjkléá", "yxcvbnmöü"), mapOf('i' to "í", 'o' to "óöő", 'u' to "úüű")),
            Language("hr", "Hrvatski", "hr", listOf("qwertzuiopš", "asdfghjklčć", "yxcvbnmžđ")),
            Language("sl", "Slovenščina", "sl", listOf("qwertzuiopš", "asdfghjklč", "yxcvbnmž"), mapOf('c' to "ć", 'd' to "đ")),
            Language("lt", "Lietuvių", "lt", QWERTY, mapOf('a' to "ą", 'c' to "č", 'e' to "ėę", 'i' to "į", 's' to "š", 'u' to "ųū", 'z' to "ž")),
            Language("lv", "Latviešu", "lv", QWERTY, mapOf('a' to "ā", 'c' to "č", 'e' to "ē", 'g' to "ģ", 'i' to "ī", 'k' to "ķ", 'l' to "ļ", 'n' to "ņ", 's' to "š", 'u' to "ū", 'z' to "ž")),
            Language("sv", "Svenska", "sv", listOf("qwertyuiopå", "asdfghjklöä", "zxcvbnm"), mapOf('e' to "é", 'a' to "à")),
            Language("nb", "Norsk", "nb", listOf("qwertyuiopå", "asdfghjkløæ", "zxcvbnm"), mapOf('e' to "éèê", 'o' to "óòô", 'a' to "à")),
            Language("da", "Dansk", "da", listOf("qwertyuiopå", "asdfghjklæø", "zxcvbnm"), mapOf('e' to "é")),
            Language("fi", "Suomi", "fi", listOf("qwertyuiopå", "asdfghjklöä", "zxcvbnm"), mapOf('s' to "š", 'z' to "ž")),
            Language("is", "Íslenska", "is", listOf("qwertyuiopð", "asdfghjklæö", "zxcvbnmþ"), mapOf('a' to "á", 'e' to "é", 'i' to "í", 'o' to "ó", 'u' to "ú", 'y' to "ý")),
            Language("el", "Ελληνικά", "el", listOf("ςερτυθιοπ", "ασδφγηξκλ", "ζχψωβνμ"), mapOf('α' to "ά", 'ε' to "έ", 'η' to "ή", 'ι' to "ίϊΐὶ", 'ο' to "ό", 'υ' to "ύϋΰ", 'ω' to "ώ"), latin = false),
            Language("uk", "Українська", "uk", listOf("йцукенгшщзхї", "фівапролджє", "ячсмитьбю"), mapOf('г' to "ґ", 'ь' to "'"), latin = false),
            Language("bg", "Български", "bg", listOf("явертъуиопч", "асдфгхйклшщ", "зьцжбнмю"), mapOf('и' to "ѝ"), latin = false),
            Language("mk", "Македонски", "mk", listOf("љњертѕуиопш", "асдфгхјклчќ", "зџцвбнмѓж"), mapOf('е' to "ѐ", 'и' to "ѝ"), latin = false),
            Language("sr", "Српски", "sr", listOf("љњертзуиопш", "асдфгхјклчћ", "ђџцвбнмж"), latin = false),
            Language("fa", "فارسی", "fa", listOf("ضصثقفغعهخحجچ", "شسیبلاتنمکگ", "ظطژزرذدپو"), mapOf('ا' to "آأإء", 'و' to "ؤ", 'ی' to "ئى", 'ه' to "ةۀ"), comma = "،", latin = false),
            Language("he", "עברית", "he", listOf("קראטוןםפ", "שדגכעיחלךף", "זסבהנמצתץ"), latin = false),
        )

        fun find(code: String) = all.firstOrNull { it.code == code } ?: all.first()
    }
}

/** Portrait proportions measured on a 576 px keyboard. Drawing insets never shrink hit areas. */
internal object KeyGrid {
    fun heightBudget(screenDp: Int, rows: Int): Float {
        val height = screenDp.coerceAtLeast(240)
        return minOf(height * .52f, maxOf(height * .36f, rows * 43f))
    }
    fun margin(width: Float, density: Float, four: Boolean = false) = minOf(width * (if (four) 3.5f / 588f else 11.5f / 576f), 9f * density)
    fun pitch(width: Float, density: Float, four: Boolean = false) = (width * (if (four) 82.5f / 588f else 73f / 576f)).coerceIn(42f * density, 54f * density)
    fun inset(unit: Float) = unit * 3.65f / 55.3f
    fun vertical(pitch: Float, four: Boolean = false) = pitch * (if (four) 8.25f / 82.5f else 6f / 73f)
}

class Board(val rows: List<List<Key>>) {
    var keyWidth = 0f
        private set
    var rowHeight = 0f
        private set

    /** Lay the keys out edge to edge. [gap] splits the board down the middle. */
    fun place(left: Float, top: Float, width: Float, rowHeight: Float, gap: Float = 0f) {
        this.rowHeight = rowHeight
        // The widest row of plain keys sets the size of one key.
        val widest = rows.maxOf { row -> row.sumOf { it.weight.toDouble() }.toFloat() }.coerceAtLeast(10f)
        keyWidth = (width - gap) / widest
        rows.forEachIndexed { r, row ->
            val space = row.indexOfFirst { it.kind == Kind.SPACE }
            val fixed = row.filter { it.kind != Kind.SPACE }.sumOf { it.weight.toDouble() }.toFloat() * keyWidth
            // Space takes what is left over; other short rows are centred.
            var x = if (space >= 0) left else left + (width - gap - fixed) / 2
            val half = if (space >= 0) -1 else (row.size + 1) / 2
            row.forEachIndexed { i, key ->
                if (i == half) x += gap
                val w = if (key.kind == Kind.SPACE) width - fixed else key.weight * keyWidth
                key.left = x
                key.right = x + w
                key.top = top + r * rowHeight
                key.bottom = key.top + rowHeight
                x += w
            }
        }
    }

    /** The key under a finger. There are no dead gaps: the nearest key always answers. */
    fun keyAt(x: Float, y: Float): Key? {
        val row = rows.minByOrNull { r ->
            val k = r.first()
            if (y < k.top) k.top - y else if (y > k.bottom) y - k.bottom else 0f
        } ?: return null
        return row.minByOrNull { k -> if (x < k.left) k.left - x else if (x > k.right) x - k.right else 0f }
    }

    /** Physical touch response: ordinary gutters remain live; a wide split has a real dead zone. */
    fun touchAt(x: Float, y: Float): Key? {
        val key = keyAt(x, y) ?: return null
        val dx = maxOf(key.left - x, 0f, x - key.right)
        val dy = maxOf(key.top - y, 0f, y - key.bottom)
        return key.takeIf { dx <= keyWidth * 0.48f && dy <= rowHeight * 0.42f }
    }

    companion object {
        fun bottomRow(switch: Kind, keys: KeyChoice = KeyChoice(), comma: String = ",", stop: String = ".") = listOfNotNull(
            Key(switch, weight = 1.5f),
            Key(Kind.TEXT, comma).takeIf { keys.comma },
            Key(Kind.EMOJI).takeIf { keys.emoji },
            Key(Kind.SPACE, weight = 4f),
            Key(Kind.TEXT, stop).takeIf { keys.period },
            Key(Kind.ENTER, weight = 1.5f),
        )

        private fun symbols(first: String, second: String, third: String, switch: Kind) = Board(
            listOf(
                first.split(' ').map { Key(Kind.TEXT, it) },
                second.split(' ').map { Key(Kind.TEXT, it) },
                listOf(Key(switch, weight = 1.5f)) +
                    third.split(' ').map { Key(Kind.TEXT, it) } + Key(Kind.DELETE, weight = 1.5f),
                listOf(Key(Kind.LETTERS, weight = 1.5f),
                    Key(Kind.TEXT, if (switch == Kind.MORE_SYMBOLS) "," else "<"),
                    Key(Kind.NUMPAD), Key(Kind.SPACE, weight = 4f),
                    Key(Kind.TEXT, if (switch == Kind.MORE_SYMBOLS) "." else ">"),
                    Key(Kind.ENTER, weight = 1.5f)),
            ),
        )

        fun symbols() = symbols("1 2 3 4 5 6 7 8 9 0", "@ # ₹ _ & - + ( ) /", "* \" ' : ; ! ?", Kind.MORE_SYMBOLS)
        fun moreSymbols() = symbols("~ \u0060 | • √ π ÷ × § Δ", "£ € $ ¢ ^ ° = { } \\", "% © ® ™ ✓ [ ]", Kind.SYMBOLS)
        fun numbers(manual: Boolean = false, phone: Boolean = false) = Board(
            listOf(
                listOf("1", "2", "3", if (phone) "+" else "-").map { Key(Kind.TEXT, it, weight = 2.5f) },
                listOf("4", "5", "6", if (phone) "#" else "+").map { Key(Kind.TEXT, it, weight = 2.5f) },
                listOf("7", "8", "9").map { Key(Kind.TEXT, it, weight = 2.5f) } + Key(Kind.DELETE, weight = 2.5f),
                listOf(if (manual) Key(Kind.LETTERS, weight = 2.5f) else Key(Kind.TEXT, if (phone) "*" else ",", weight = 2.5f),
                    Key(Kind.TEXT, "0", weight = 2.5f),
                    if (phone) Key(Kind.SPACE, weight = 2.5f) else Key(Kind.TEXT, ".", weight = 2.5f),
                    Key(Kind.ENTER, weight = 2.5f)),
            ),
        )
    }
}

/** Letters and the signs that join them, such as Hindi vowel signs. */
fun Char.isWordPart() = isLetter() || this == '\u200c' || this == '\u200d' || when (category) {
    CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK -> true
    else -> false
}
