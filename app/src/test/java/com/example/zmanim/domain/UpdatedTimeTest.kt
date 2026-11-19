package com.example.zmanim.domain

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatedTimeTest {
    @Test fun footerUsesTheActualMinuteAndRespectsOverrideAndSystemClock() {
        val instant = Instant.parse("2026-11-19T19:59:58Z")
        val zone = ZoneId.of("Asia/Jerusalem")
        val settings = AppSettings(rounding = Rounding.UP, showSeconds = true)
        fun time(override: Boolean?, system: Boolean) =
            TimeFormatting.updatedTime(instant, zone, settings.copy(use24Hour = override), system, Locale.US)
        assertEquals("9:59 PM", time(false, true))
        assertEquals("21:59", time(true, false))
        assertEquals("9:59 PM", time(null, false))
        assertEquals("21:59", time(null, true))
    }
}
