package com.example.zmanim.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProfileRulesTest {
    private val place = Place(name = "Jerusalem", latitude = 31.78, longitude = 35.22,
        zoneId = "Asia/Jerusalem", elevation = 800.0)
    private val engine = CalculationEngine()
    private fun values(date: String, profile: Profile, israel: Boolean = true) =
        engine.calculate(CalculationQuery(LocalDate.parse(date), place, profile, inIsrael = israel)).associate { it.id to it.value }

    @Test fun israelDefaultUsesAdjustedSunsetEvenWithElevationSwitchOff() {
        val profile = Profile(selected = starterZmanim(true))
        engine.validateProfile(profile)
        val rows = values("2026-11-19", profile)
        val sunset = (rows.getValue("sunset") as CalculationValue.Time).instant
        assertEquals(CalculationValue.Time(sunset.plusSeconds(1200)), rows.getValue("tzais20-adjusted"))
        assertNotEquals(rows["sea-level-sunset"], rows["sunset"])
        assertEquals(listOf("tzais-geonim8-point5-degrees"), starterZmanim(false) - profile.selected.toSet())
    }

    @Test fun saturdayNightHolidayUsesShabbosEndAndFridayUsesMinhag() {
        // Pesach began Saturday night, April 12, 2025.
        val profile = Profile(selected = listOf("candle-lighting", "sea-level-sunset", "shabbos-end"),
            options = CalculationOptions(shabbosEndAmount = 55.0, candleLightingMinutes = 40.0))
        val saturday = values("2025-04-12", profile)
        val sunset = (saturday.getValue("sea-level-sunset") as CalculationValue.Time).instant
        assertEquals(CalculationValue.Time(sunset.plusSeconds(55 * 60)), saturday["candle-lighting"])
        val friday = values("2025-04-11", profile)
        assertEquals(CalculationValue.Time((friday.getValue("sea-level-sunset") as CalculationValue.Time).instant.minusSeconds(40 * 60)), friday["candle-lighting"])
        assertEquals(CalculationValue.NotApplicable, friday["shabbos-end"])
        assertEquals(CalculationValue.NotApplicable, values("2025-04-10", profile)["candle-lighting"])
    }

    @Test fun saturdayNightUsesAngleOrGraHoursForBothOutputs() {
        val outputs = listOf("shabbos-end", "candle-lighting", "tzais-geonim8-point5-degrees", "sea-level-sunrise", "sea-level-sunset")
        val angle = Profile(selected = outputs, options = CalculationOptions(shabbosEndKind = FormulaKind.SOLAR_ANGLE, shabbosEndAmount = 8.5))
        val date = "2025-04-12"
        val degrees = values(date, angle)
        assertEquals(degrees["tzais-geonim8-point5-degrees"], degrees["shabbos-end"])
        assertEquals(degrees["shabbos-end"], degrees["candle-lighting"])
        val temporal = angle.copy(options = CalculationOptions(shabbosEndKind = FormulaKind.TEMPORAL_HOURS, shabbosEndAmount = 0.75))
        val hours = values(date, temporal)
        val rise = (hours.getValue("sea-level-sunrise") as CalculationValue.Time).instant
        val set = (hours.getValue("sea-level-sunset") as CalculationValue.Time).instant
        val expectedOffset = Math.round(java.time.Duration.between(rise, set).toMillis() * 0.75 / 12)
        assertEquals(CalculationValue.Time(set.plusMillis(expectedOffset)), hours["shabbos-end"])
        assertEquals(hours["shabbos-end"], hours["candle-lighting"])
    }

    @Test fun candleLightingOnAnOrdinaryDayHonorsTheLocalHolidayCalendar() {
        val rule = CustomZman(name = "Five hours", kind = FormulaKind.TEMPORAL_HOURS, amount = 5.0,
            base = "sea-level-sunrise", requiresCandleLighting = true, excludeShabbosAndYomTov = true)
        val profile = Profile(selected = listOf(rule.id), custom = listOf(rule))
        fun applies(date: String, israel: Boolean = true) = values(date, profile, israel)[rule.id] is CalculationValue.Time
        assertTrue(applies("2025-04-11"))  // Friday before an ordinary Shabbos
        assertFalse(applies("2025-04-10")) // Ordinary Thursday
        assertFalse(applies("2025-04-12")) // Shabbos leading into Pesach
        assertTrue(applies("2024-10-02"))  // Wednesday leading into Rosh Hashanah
        assertFalse(applies("2024-10-03")) // First day leading into the second
        assertFalse(applies("2024-10-04")) // Yom Tov Friday leading into Shabbos
        val lightingOnly = profile.copy(custom = listOf(rule.copy(excludeShabbosAndYomTov = false)))
        assertTrue(values("2025-04-13", lightingOnly, false)[rule.id] is CalculationValue.Time)
        assertEquals(CalculationValue.NotApplicable, values("2025-04-13", lightingOnly, true)[rule.id])
    }

    @Test fun secondNightToggleReusesFridayOffsetOrShabbosEndOnTheHolidayDate() {
        for (useEnd in listOf(false, true)) {
            val profile = Profile(selected = listOf("candle-lighting", "sea-level-sunset", "shabbos-end"),
                options = CalculationOptions(candleLightingMinutes = 30.0, shabbosEndAmount = 55.0, secondNightUsesShabbosEnd = useEnd))
            fun checkOffset(date: String, minutes: Long) {
                val rows = values(date, profile)
                val sunset = (rows.getValue("sea-level-sunset") as CalculationValue.Time).instant
                assertEquals(CalculationValue.Time(sunset.plusSeconds(minutes * 60)), rows["candle-lighting"])
            }
            checkOffset("2024-10-03", if (useEnd) 55 else -30) // First day of Rosh Hashanah, Thursday
            checkOffset("2024-10-04", -30) // Yom Tov into Shabbos
            checkOffset("2025-04-12", 55) // Shabbos into Yom Tov
            assertEquals(CalculationValue.NotApplicable, values("2024-10-03", profile)["shabbos-end"])
        }
    }

    @Test fun weekdayConditionAlsoAppliesToDependentFormulas() {
        val base = CustomZman(name = "Friday", kind = FormulaKind.FIXED_MINUTES, weekdays = setOf(5))
        val derived = CustomZman(name = "Later", kind = FormulaKind.FIXED_MINUTES, base = base.id, amount = 10.0)
        val profile = Profile(selected = listOf(derived.id), custom = listOf(base, derived))
        assertEquals(CalculationValue.NotApplicable, values("2026-11-19", profile)[derived.id])
        assertTrue(values("2026-11-20", profile)[derived.id] is CalculationValue.Time)
    }
}
