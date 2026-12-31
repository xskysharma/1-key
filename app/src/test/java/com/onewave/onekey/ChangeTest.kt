package com.onewave.onekey

import com.onewave.onekey.engine.Change
import org.junit.Assert.assertEquals
import org.junit.Test

class ChangeTest {
    private fun old(list: List<Change>) = list.filter { it.kind != Change.Kind.NEW }.joinToString("") { it.text }
    private fun new(list: List<Change>) = list.filter { it.kind != Change.Kind.OLD }.joinToString("") { it.text }

    @Test
    fun bothTextsCanBeRebuilt() {
        for ((a, b) in listOf("he go home" to "He goes home", "" to "Hi", "same" to "same", "aap kaise ho" to "Aap kaise ho?", "one, two" to "two")) {
            val changes = Change.between(a, b)
            assertEquals(a, old(changes))
            assertEquals(b, new(changes))
        }
    }

    @Test
    fun onlyTheWrongWordIsMarked() {
        val changes = Change.between("he is go home", "he is going home")
        assertEquals(listOf("go"), changes.filter { it.kind == Change.Kind.OLD }.map { it.text })
        assertEquals(listOf("going"), changes.filter { it.kind == Change.Kind.NEW }.map { it.text })
    }
}
