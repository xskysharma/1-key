package com.onewave.onekey

import android.text.InputType
import com.onewave.onekey.ime.FieldMode
import com.onewave.onekey.ime.TranslationPreview
import com.onewave.onekey.ime.TranslationRequest
import org.junit.Assert.*
import org.junit.Test

class TranslationTest {
    @Test fun explicitTranslationWorksInNoSuggestionsChatFields() {
        val mode = FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        assertTrue(mode.noWords)
        assertTrue(mode.translationText)
        val web = FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT)
        assertTrue(web.translationText)
    }

    @Test fun passwordOtpAddressAndNumericFieldsStayBlocked() {
        val cases = listOf(
            FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),
            FieldMode.from(InputType.TYPE_CLASS_TEXT, "verification code"),
            FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
            FieldMode.from(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
            FieldMode.from(InputType.TYPE_CLASS_NUMBER)
        )
        cases.forEach { assertFalse(it.translationText) }
    }

    @Test fun previewCannotInsertAnOutdatedDraftOrLanguage() {
        val p = TranslationPreview()
        val r = TranslationRequest("hello", "en", "hi", "offline")
        assertTrue(p.accept(r, "नमस्ते"))
        for (old in listOf(r.copy(text = "hello world"), r.copy(to = "bn"), r.copy(service = "google"))) {
            assertNull(p.value(old))
            assertFalse(p.insert(old) { error("stale request written") })
        }
        assertEquals("नमस्ते", p.value(r))
    }

    @Test fun editorRejectionKeepsDraftAndSuccessfulInsertConsumesOnce() {
        val p = TranslationPreview()
        val r = TranslationRequest("hello", "en", "hi", "offline")
        assertFalse(p.accept(r, ""))
        assertTrue(p.accept(r, "नमस्ते"))
        assertFalse(p.insert(r) { false })
        assertFalse(p.insert(r) { throw IllegalStateException("editor disappeared") })
        assertEquals("नमस्ते", p.value(r))
        val written = mutableListOf<String>()
        assertTrue(p.insert(r) { written.add(it) })
        assertFalse(p.insert(r) { written.add(it) })
        assertEquals(listOf("नमस्ते"), written)
        assertNull(p.value(r))
    }
}
