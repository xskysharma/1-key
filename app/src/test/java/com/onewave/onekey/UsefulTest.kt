package com.onewave.onekey

import com.onewave.onekey.panels.Useful
import org.junit.Assert.assertEquals
import org.junit.Test

class UsefulTest {
    @Test
    fun findsTheUsefulPart() {
        for ((text, wanted) in listOf(
            "Call them at +12 3456 7890 today" to "+12 3456 7890",
            "See https://example.com/a?b=1." to "https://example.com/a?b=1",
            "Write to name.one@example.co.in, thanks" to "name.one@example.co.in",
            "482913 is your OTP. Do not share it." to "482913",
            "Your code: 5521" to "5521",
            // Nothing to take out, or nothing but the thing itself.
            "+1234567890" to null,
            "Meet me in 2026 at the station" to null,
            "The total is ₹48,000.50 now" to null,
            "hello there" to null,
            "" to null,
        )) assertEquals(text, wanted, Useful.part(text))
    }
}
