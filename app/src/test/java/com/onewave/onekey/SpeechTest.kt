package com.onewave.onekey

import com.onewave.onekey.engine.Speech
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTest {
    @Test
    fun onlyThinkingSoundsAreRemoved() {
        for ((said, wanted) in listOf(
            "Um, I will call you" to "I will call you", "I I think the the bus is late" to "I think the bus is late",
            "uh so hmm maybe" to "so maybe", "very very good" to "very very good", "dheere dheere chalo" to "dheere dheere chalo",
            "He hummed in the summer" to "He hummed in the summer", "umbrella" to "umbrella",
        )) assertEquals(wanted, Speech.tidy(said))
    }
}
