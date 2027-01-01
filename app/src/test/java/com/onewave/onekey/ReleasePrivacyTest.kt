package com.onewave.onekey

import com.onewave.onekey.data.Clip
import com.onewave.onekey.data.ClipboardRetention
import com.onewave.onekey.keyboard.KeyboardTheme
import com.onewave.onekey.keyboard.Colours
import com.onewave.onekey.net.Updater
import org.junit.Assert.*
import org.junit.Test

class ReleasePrivacyTest {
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
