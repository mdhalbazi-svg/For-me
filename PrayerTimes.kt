package com.albazi.prayerclock

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.*

data class PrayerTimes(
    val fajr: Double,
    val sunrise: Double,
    val dhuhr: Double,
    val asr: Double,
    val maghrib: Double,
    val isha: Double
) {
    fun asMap(): LinkedHashMap<String, Double> = linkedMapOf(
        "Fajr" to fajr,
        "Dhuhr" to dhuhr,
        "Asr" to asr,
        "Maghrib" to maghrib,
        "Isha" to isha
    )
}

/**
 * Offline solar-time calculation.
 *
 * The result is expressed in the supplied civil time zone. This implementation
 * supports configurable Fajr/Isha angles, Hanafi/Shafi Asr and minute offsets.
 * It does not implement calculation-method presets or high-latitude fallbacks.
 * Validate the output against a trusted local timetable before religious use.
 */
object PrayerCalculator {
    private const val DEG = Math.PI / 180.0

    private fun normalizeDegrees(value: Double): Double =
        ((value % 360.0) + 360.0) % 360.0

    private fun julianDayAtUtcMidnight(date: LocalDate): Double {
        var year = date.year
        var month = date.monthValue
        val day = date.dayOfMonth
        if (month <= 2) {
            year -= 1
            month += 12
        }
        val a = floor(year / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (year + 4716)) +
            floor(30.6001 * (month + 1)) + day + b - 1524.5
    }

    private data class SolarPosition(
        val declinationDegrees: Double,
        val equationOfTimeMinutes: Double
    )

    // NOAA fractional-year approximation evaluated at 12:00 UTC.
    private fun solarPosition(julianDay: Double): SolarPosition {
        val daysFromJ2000 = julianDay - 2451545.0
        val meanAnomaly = normalizeDegrees(357.529 + 0.98560028 * daysFromJ2000) * DEG
        val meanLongitude = normalizeDegrees(280.459 + 0.98564736 * daysFromJ2000)
        val eclipticLongitude = normalizeDegrees(
            meanLongitude + 1.915 * sin(meanAnomaly) + 0.020 * sin(2.0 * meanAnomaly)
        )
        val obliquity = (23.439 - 0.00000036 * daysFromJ2000) * DEG
        val longitudeRadians = eclipticLongitude * DEG

        val rightAscension = normalizeDegrees(
            atan2(
                cos(obliquity) * sin(longitudeRadians),
                cos(longitudeRadians)
            ) / DEG
        )
        val declination = asin(sin(obliquity) * sin(longitudeRadians)) / DEG
        val equationOfTime = 4.0 * (meanLongitude - rightAscension)

        return SolarPosition(declination, equationOfTime)
    }

    private fun hourAngleDegrees(
        latitude: Double,
        declination: Double,
        solarAltitude: Double
    ): Double {
        val latitudeRadians = latitude * DEG
        val declinationRadians = declination * DEG
        val altitudeRadians = solarAltitude * DEG
        val denominator = cos(latitudeRadians) * cos(declinationRadians)
        if (abs(denominator) < 1e-12) return Double.NaN

        val cosine = (
            sin(altitudeRadians) -
                sin(latitudeRadians) * sin(declinationRadians)
            ) / denominator

        return if (cosine !in -1.0..1.0) Double.NaN
        else acos(cosine) / DEG
    }

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zone: ZoneId = ZoneId.systemDefault(),
        hanafi: Boolean = true,
        fajrAngle: Double = 18.0,
        ishaAngle: Double = 18.0,
        minuteAdjustments: Map<String, Int> = emptyMap()
    ): PrayerTimes {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Latitude must be between -90 and 90 degrees."
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Longitude must be between -180 and 180 degrees."
        }
        require(fajrAngle.isFinite() && fajrAngle in 0.0..30.0) {
            "Fajr angle must be between 0 and 30 degrees."
        }
        require(ishaAngle.isFinite() && ishaAngle in 0.0..30.0) {
            "Isha angle must be between 0 and 30 degrees."
        }

        val solar = solarPosition(julianDayAtUtcMidnight(date) + 0.5)
        val offsetMinutes = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 60.0
        val solarNoon = 720.0 - 4.0 * longitude -
            solar.equationOfTimeMinutes + offsetMinutes

        fun eventMinutes(altitude: Double, morning: Boolean): Double {
            val angle = hourAngleDegrees(latitude, solar.declinationDegrees, altitude)
            if (!angle.isFinite()) return Double.NaN
            return (solarNoon + (if (morning) -1.0 else 1.0) * 4.0 * angle) / 60.0
        }

        val fajr = eventMinutes(-fajrAngle, morning = true)
        val sunrise = eventMinutes(-0.833, morning = true)
        val sunset = eventMinutes(-0.833, morning = false)
        val isha = eventMinutes(-ishaAngle, morning = false)

        val shadowFactor = if (hanafi) 2.0 else 1.0
        val latitudeRadians = latitude * DEG
        val declinationRadians = solar.declinationDegrees * DEG
        val asrAltitude = atan(
            1.0 / (
                shadowFactor +
                    tan(abs(latitudeRadians - declinationRadians))
                )
        ) / DEG
        val asr = eventMinutes(asrAltitude, morning = false)

        fun adjusted(name: String, value: Double): Double =
            if (value.isFinite()) value + (minuteAdjustments[name] ?: 0) else value

        return PrayerTimes(
            fajr = adjusted("Fajr", fajr),
            sunrise = sunrise,
            dhuhr = adjusted("Dhuhr", solarNoon / 60.0),
            asr = adjusted("Asr", asr),
            maghrib = adjusted("Maghrib", sunset),
            isha = adjusted("Isha", isha)
        )
    }

    fun format(hours: Double): String {
        if (!hours.isFinite()) return "--:--"
        val totalMinutes = Math.floor(hours * 60.0 + 0.5).toInt()
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        return String.format(Locale.ROOT, "%02d:%02d", normalized / 60, normalized % 60)
    }
}
