package com.onewave.onekey

import com.onewave.onekey.data.Clip
import com.onewave.onekey.data.ClipboardRetention
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.Colours
import com.onewave.onekey.net.Updater
import org.junit.Assert.*
import org.junit.Test

class ReleasePrivacyTest {
    @Test fun expiredAndSensitiveHistoryIsPrunedEvenAfterUpgrade() {
        val clips = listOf(Clip("ओटीपी १२३४", 1, true), Clip("ওটিপি ৫৬৭৮", 0, false), Clip("old", 0, false), Clip("future", 3600001, true))
        assertTrue(ClipboardRetention.retain(clips, 3600000, 1).isEmpty())
    }

    @Test fun voicePhrasesAreLiteralAndSinglePass() {
        val rules = "one=1,one key=1-key,1-key=Keyboard,नम=Hi,আমার=Amar,c++=C++,bad"
        fun spell(text: String) = com.onewave.onekey.ime.VoiceSpellings.apply(text, rules)
        assertEquals("1-key. Someone, 1! Keyboard", spell("One Key. Someone, ONE! 1-key"))
        assertEquals("नमस्ते Hi Amar C++", spell("नमस्ते नम আমার c++"))
    }

    @Test fun allFinishesAndCustomShades() {
        for (dark in listOf(true, false)) {
            val samples = KeyboardTheme.all.map { if (dark) it.first else it.second } +
                (0..355 step 5).map { KeyboardTheme.custom(it, dark) } +
                KeyboardTheme.wallpaper(0xffeeeeee.toInt(), 0xff34365e.toInt(), 0xff339966.toInt(), dark)
            for (base in samples) for (theme in listOf(base, base.asSatin(), base.onBlack(), base.asSatin().onBlack())) {
                assertTrue(theme.name, theme.worstContrast() >= 7.0)
                assertTrue(theme.name, theme.worstContrast(theme.hint) >= 4.5)
                assertTrue(theme.name, Colours.contrast(theme.fill, theme.onFill) >= 4.5)
                if (dark) assertEquals(0xff000000.toInt(), theme.onBlack().solidBack)
            }
        }
    }

    @Test fun preserveSearchMarks() {
        for (word in listOf("कॉफी", "ভালোবাসা", "धन्यवाद", "চা", "咖啡", "감사합니다", "నమస్కారం", "தமிழ்", "شكرا", "काफ़ी")) {
            val query = com.onewave.onekey.data.EmojiTerms.query("  $word! ")
            assertEquals(java.text.Normalizer.normalize(word, java.text.Normalizer.Form.NFC), query)
        }
        assertTrue(com.onewave.onekey.data.EmojiTerms.aliases.getValue("চা").contains("☕"))
    }

    @Test fun endsStayInsideOriginalKey() {
        for (scale in listOf(1f, 2f, 3.5f)) {
            val path = floatArrayOf(6f * scale, 2f * scale, 45f * scale, 0f)
            for (i in listOf(0, 2)) com.onewave.onekey.keyboard.SwipeIntent.anchor(path, i, 0f, 0f, 40f * scale, 50f * scale)
            assertTrue(path[0] in 0f..5.9f * scale)
            assertEquals(45f * scale, path[2], 0f)
        }
    }

    @Test fun snippetsSkipUnrelatedWords() {
        val rules = com.onewave.onekey.data.SnippetRules
        val saved = mapOf("!gh" to "hello", "omw" to "on my way")
        assertTrue(rules.mightMatch(saved, "G"))
        assertTrue(rules.mightMatch(saved, "OMW"))
        assertFalse(rules.mightMatch(saved, "office"))
        assertTrue(rules.render("{{date}} {{time}}").matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}")))
    }

    @Test fun historyExpiresAndIsBounded() {
        val now = 10_000_000L
        val items = listOf(Clip("expired", now - 3_600_001, false), Clip("pinned", 0, true), Clip("fresh", now, false), Clip("future", now + 1, false))
        assertEquals(listOf("pinned", "fresh"), ClipboardRetention.retain(items, now, 1).map { it.text })
        val many = (1..100).map { Clip("pin$it", now - it, true) } + (1..100).map { Clip("copy$it", now - it, false) }
        val retained = ClipboardRetention.retain(many, now, 1)
        assertEquals(40, retained.count { it.pinned })
        assertEquals(40, retained.count { !it.pinned })
    }

    @Test fun onlyExpectedStableReleaseAssetsAreAccepted() {
        val release = Updater.Release("1.0.7", "", "https://github.com/xskysharma/1-key/releases/download/v1.0.7/1-key-1.0.7.apk", 512, "a".repeat(64))
        assertTrue(Updater.valid(release))
        assertEquals(10007L, Updater.versionCodeFor("1.0.7"))
        assertFalse(Updater.valid(release.copy(link = "https://example.org/1-key-1.0.7.apk")))
        assertFalse(Updater.valid(release.copy(sha256 = "z".repeat(64))))
        assertFalse(Updater.valid(release.copy(size = 0)))
        assertNull(Updater.versionCodeFor("1.0.7-beta"))
        assertNull(Updater.versionCodeFor("1.00.7"))
    }

    @Test fun everySatinThemeIsDistinctAndReadable() {
        for (dark in listOf(false, true)) {
            val themes = KeyboardTheme.all.map { (if (dark) it.first else it.second).asSatin() }
            assertEquals(themes.size, themes.map { it.backdrop }.distinct().size)
            for (theme in themes) {
                assertTrue(theme.name, theme.worstContrast() >= 7)
                assertTrue(theme.name, theme.worstContrast(theme.hint) >= 4.5)
                assertTrue(theme.name, Colours.contrast(theme.fill, theme.onFill) >= 4.5)
            }
        }
    }
}
