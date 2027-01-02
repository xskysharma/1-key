package com.onewave.onekey.settings

/** A local index of actual settings pages: search never sends anything online. */
internal object SettingsIndex {
    data class Target(val tab: Int, val part: Int, val title: String, val description: String, val keywords: String)
    val parts = listOf(emptyList(), listOf("Colours", "Background", "Keys", "Position", "Emoji"),
        listOf("Languages", "Corrections", "Touch & glide", "Personal dictionary", "Snippets"),
        listOf("Translation", "Offline models", "Dictation", "Toolbar & clipboard", "Android integration"), emptyList())
    val targets = listOf(
        Target(1,0,"Colours & themes","Light, dark, custom colours and wallpaper","theme colour color accent dark light oled amoled wallpaper custom shade satin graphite finish texture"),
        Target(1,1,"Background","Scenes, photo and tint","picture image background wallpaper photo scenes tint"),
        Target(1,2,"Keys & layout","Number row, key size, symbols and punctuation","font number digits height size keys spacing comma period symbol popup animations satin texture material glass"),
        Target(1,3,"Keyboard position","Full, floating, one-handed and split","position floating left right split tablet foldable landscape"),
        Target(1,4,"Emoji & symbols","Emoji appearance, suggestions, recents and density","emoji emoticon smiley gif sticker skin tone reactions history symbol density recent"),
        Target(2,0,"Languages","Manage typing languages and scripts","hinglish hindi english banglish bangla bengali marathi language script transliteration keyboard"),
        Target(2,1,"Corrections & suggestions","Autocorrect, grammar, spacing and predictions","grammar autocorrect prediction corrections suggestions spell quick fix punctuation"),
        Target(2,2,"Touch & glide","Haptic feedback, sound, gestures and adaptive touch","adaptive thumb touch haptic vibration sound glide swipe cursor trackpoint flick"),
        Target(2,3,"Personal dictionary","Learning and private mode","privacy incognito learning dictionary forget words"),
        Target(2,4,"Snippets & quicklinks","Text expansion, reusable replies, links and triggers","snippets quicklinks shortcuts expansion multiline templates saved words"),
        Target(3,0,"Translation","Choose a translation service and languages","translate translation cloud offline service"),
        Target(3,1,"Offline models","Download translation languages","offline models download storage languages"),
        Target(3,2,"Dictation","Speech formatting, punctuation and voice models","voice microphone dictation speech punctuation offline audio"),
        Target(3,3,"Toolbar & clipboard","Quick actions, clipboard and browser assistant","toolbar clipboard history copy paste assistant ai rewrite quick actions meaning markdown formatting bold italic checklist table"),
        Target(3,4,"Android integration","Selected text, sharesheet, launcher and Quick Settings","android integration writing selected text share system native quick settings shortcuts tile"),
        Target(4,0,"About & updates","Version, source code, privacy and feedback","about version update ota software download upgrade licence feedback privacy report")
    )
    fun search(query: String): List<Target> {
        val terms = query.lowercase(java.util.Locale.ROOT).trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return targets.filter { target ->
            val text = "${target.title} ${target.description} ${target.keywords}".lowercase(java.util.Locale.ROOT)
            terms.all { text.contains(it) }
        }
    }
}
