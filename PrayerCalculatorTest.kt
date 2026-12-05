package com.albazi.prayerclock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PrayerCalculatorTest {
    private val date = LocalDate.of(2026, 12, 5)
    private val batkhelaLatitude = 34.62
    private val batkhelaLongitude = 71.97
    private val pakistanZone = ZoneId.of("Asia/Karachi")

    @Test
    fun batkhelaPrayerTimesAreFiniteAndChronological() {
        val times = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, pakistanZone
        )

        assertTrue(times.fajr.isFinite())
        assertTrue(times.sunrise.isFinite())
        assertTrue(times.dhuhr.isFinite())
        assertTrue(times.asr.isFinite())
        assertTrue(times.maghrib.isFinite())
        assertTrue(times.isha.isFinite())

        assertTrue(times.fajr < times.sunrise)
        assertTrue(times.sunrise < times.dhuhr)
        assertTrue(times.dhuhr < times.asr)
        assertTrue(times.asr < times.maghrib)
        assertTrue(times.maghrib < times.isha)
    }

    @Test
    fun timezoneOffsetChangesDisplayedCivilTime() {
        val utc = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, ZoneId.of("UTC")
        )
        val pakistan = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, pakistanZone
        )

        assertEquals(5.0, pakistan.dhuhr - utc.dhuhr, 0.02)
    }

    @Test
    fun hanafiAndShafiiAsrAreDifferent() {
        val hanafi = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, pakistanZone, hanafi = true
        )
        val shafii = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, pakistanZone, hanafi = false
        )

        assertTrue(hanafi.asr > shafii.asr)
    }

    @Test
    fun minuteAdjustmentIsApplied() {
        val baseline = PrayerCalculator.calculate(
            date, batkhelaLatitude, batkhelaLongitude, pakistanZone
        )
        val adjusted = PrayerCalculator.calculate(
            date,
            batkhelaLatitude,
            batkhelaLongitude,
            pakistanZone,
            minuteAdjustments = mapOf("Fajr" to 3)
        )

        assertEquals(3.0 / 60.0, adjusted.fajr - baseline.fajr, 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidLatitudeIsRejected() {
        PrayerCalculator.calculate(date, 91.0, batkhelaLongitude, pakistanZone)
    }

    @Test
    fun timeFormattingHandlesMidnightAndRounding() {
        assertEquals("00:00", PrayerCalculator.format(24.0))
        assertEquals("05:31", PrayerCalculator.format(5.0 + 30.6 / 60.0))
        assertEquals("--:--", PrayerCalculator.format(Double.NaN))
    }
}
