package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

enum class SolarPhase {
    DEEP_NIGHT,
    PRE_DAWN,
    DAWN,
    SUNRISE,
    MORNING,
    MIDDAY,
    AFTERNOON,
    GOLDEN_HOUR,
    SUNSET,
    TWILIGHT,
    NIGHT
}

data class SolarState(
    val phase: SolarPhase,
    val solarElevationDeg: Double,
    val localHourFraction: Double,
    val sunriseHour: Double?,
    val sunsetHour: Double?,
    val solarNoonHour: Double,
    val dayLengthMinutes: Int,
    val isPolarDay: Boolean,
    val isPolarNight: Boolean,
    val isDaylight: Boolean,
    val sunProgressFraction: Float,
    val sunScreenXFraction: Float,
    val sunScreenYFraction: Float,
    val moonPhaseFraction: Double,
    val moonPhaseName: String,
    val moonPhaseEmoji: String,
    val moonIlluminationPercent: Int,
    val daysToFullMoon: Int,
    val isMoonVisible: Boolean,
    val moonScreenXFraction: Float,
    val moonScreenYFraction: Float,
    val starVisibility: Float,
    val localTimeLabel: String,
    val localDateLabel: String
)

/**
 * Pure-Kotlin astronomical & solar-cycle calculator.
 * Uses the selected city's latitude, longitude, timezone, and target timestamp
 * (never the phone's local timezone for another city).
 */
object SolarCalculator {

    private const val SYNODIC_MONTH_DAYS = 29.530588853
    private const val REF_NEW_MOON_MILLIS = 1704975420000L // 2024-01-11 11:57 UTC

    fun calculate(
        latitude: Double,
        longitude: Double,
        timezoneId: String,
        targetTimeMillis: Long = System.currentTimeMillis(),
        cloudCoverPercent: Int = 0
    ): SolarState {
        val tz = resolveTimeZone(timezoneId)
        val calendar = Calendar.getInstance(tz).apply { timeInMillis = targetTimeMillis }

        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val localHourFraction =
            calendar.get(Calendar.HOUR_OF_DAY) +
                (calendar.get(Calendar.MINUTE) / 60.0) +
                (calendar.get(Calendar.SECOND) / 3600.0)

        // Solar declination and equation of time
        val bRad = Math.toRadians((360.0 / 365.0) * (dayOfYear - 81))
        val declinationRad = Math.toRadians(23.44 * sin(bRad))
        val eotMinutes = 9.87 * sin(2 * bRad) - 7.53 * cos(bRad) - 1.5 * sin(bRad)

        val tzOffsetHours = tz.getOffset(targetTimeMillis) / 3600000.0
        val solarNoonHour = normalizeHour(12.0 - (longitude / 15.0) + tzOffsetHours - (eotMinutes / 60.0))

        // True solar time and hour angle
        val solarTimeHours = normalizeHour(localHourFraction + (longitude / 15.0) - tzOffsetHours + (eotMinutes / 60.0))
        val hourAngleDeg = (solarTimeHours - 12.0) * 15.0
        val hourAngleRad = Math.toRadians(hourAngleDeg)

        val latRad = Math.toRadians(latitude.coerceIn(-89.9, 89.9))
        val sinElevation = sin(latRad) * sin(declinationRad) +
            cos(latRad) * cos(declinationRad) * cos(hourAngleRad)
        val solarElevationDeg = Math.toDegrees(asin(sinElevation.coerceIn(-1.0, 1.0)))

        // Sunrise / sunset hour angle
        val cosSunriseAngle = -tan(latRad) * tan(declinationRad)
        val isPolarDay = cosSunriseAngle <= -1.0
        val isPolarNight = cosSunriseAngle >= 1.0

        val sunriseHour: Double?
        val sunsetHour: Double?
        val dayLengthMinutes: Int

        if (isPolarDay) {
            sunriseHour = null
            sunsetHour = null
            dayLengthMinutes = 24 * 60
        } else if (isPolarNight) {
            sunriseHour = null
            sunsetHour = null
            dayLengthMinutes = 0
        } else {
            val halfDayHours = Math.toDegrees(acos(cosSunriseAngle.coerceIn(-1.0, 1.0))) / 15.0
            sunriseHour = normalizeHour(solarNoonHour - halfDayHours)
            sunsetHour = normalizeHour(solarNoonHour + halfDayHours)
            dayLengthMinutes = (halfDayHours * 2.0 * 60.0).roundToInt().coerceIn(0, 24 * 60)
        }

        val isDaylight = solarElevationDeg > -0.833

        // Continuous 11-phase solar classification based on solar elevation & solar noon
        val isBeforeNoon = hourAngleDeg <= 0.0
        val phase = classifySolarPhase(solarElevationDeg, isBeforeNoon)

        // Sun screen position (illustrative arc across sky)
        val sunProgress = when {
            isPolarDay -> ((localHourFraction / 24.0).toFloat()).coerceIn(0f, 1f)
            isPolarNight -> 0f
            sunriseHour != null && sunsetHour != null -> {
                val span = positiveHourDiff(sunriseHour, sunsetHour).coerceAtLeast(1.0)
                val elapsed = positiveHourDiff(sunriseHour, localHourFraction)
                if (isDaylight) (elapsed / span).toFloat().coerceIn(0f, 1f)
                else if (solarElevationDeg < -0.833 && isBeforeNoon) 0f else 1f
            }
            else -> 0.5f
        }

        // Map progress 0..1 to smooth arc X (0.12..0.88) and Y (0.58 at horizon to 0.14 at zenith)
        val arcAngle = PI * (1.0 - sunProgress)
        val sunScreenX = (0.5f + 0.38f * cos(arcAngle).toFloat()).coerceIn(0.08f, 0.92f)
        val normalizedElev = ((solarElevationDeg + 6.0) / 76.0).coerceIn(0.0, 1.0).toFloat()
        val sunScreenY = (0.56f - 0.42f * sin(arcAngle).toFloat() * (0.45f + 0.55f * normalizedElev)).coerceIn(0.11f, 0.65f)

        // Moon phase & approximate visibility
        val diffDays = (targetTimeMillis - REF_NEW_MOON_MILLIS) / (1000.0 * 60.0 * 60.0 * 24.0)
        val cyclePosition = (diffDays % SYNODIC_MONTH_DAYS).let { if (it < 0) it + SYNODIC_MONTH_DAYS else it }
        val phaseFraction = cyclePosition / SYNODIC_MONTH_DAYS

        val (moonName, moonEmoji) = when {
            phaseFraction < 0.03 || phaseFraction >= 0.97 -> "New Moon" to "🌑"
            phaseFraction < 0.22 -> "Waxing Crescent" to "🌒"
            phaseFraction < 0.28 -> "First Quarter" to "🌓"
            phaseFraction < 0.47 -> "Waxing Gibbous" to "🌔"
            phaseFraction < 0.53 -> "Full Moon" to "🌕"
            phaseFraction < 0.72 -> "Waning Gibbous" to "🌖"
            phaseFraction < 0.78 -> "Last Quarter" to "🌗"
            else -> "Waning Crescent" to "🌘"
        }

        val illumination = ((1.0 - cos(phaseFraction * 2.0 * PI)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)
        val daysToFull = ((0.5 - phaseFraction).let { if (it < 0) it + 1.0 else it } * SYNODIC_MONTH_DAYS).roundToInt()

        // Approximate lunar transit hour relative to solar noon:
        // New Moon transits near 12:00 solar time; Full Moon transits near 00:00 solar time.
        val moonTransitSolarHour = normalizeHour(12.0 + phaseFraction * 24.0)
        val moonHourDiff = signedHourDiff(solarTimeHours, moonTransitSolarHour)
        // Moon is above horizon within +/- 6.5 hours of its transit, and visible when illumination >= 3%
        val isMoonAboveHorizon = abs(moonHourDiff) <= 6.5 && illumination >= 3
        // Moon is visually discernible when solar elevation < 10 deg and moon is above horizon
        val isMoonVisible = isMoonAboveHorizon && solarElevationDeg < 10.0
        val moonProgress = ((moonHourDiff + 6.5) / 13.0).toFloat().coerceIn(0f, 1f)
        val moonArcAngle = PI * (1.0 - moonProgress)
        val moonScreenX = (0.5f + 0.36f * cos(moonArcAngle).toFloat()).coerceIn(0.12f, 0.88f)
        val moonScreenY = (0.38f - 0.24f * sin(moonArcAngle).toFloat()).coerceIn(0.11f, 0.42f)

        // Star visibility: starts appearing below -2 deg, full below -12 deg, attenuated by cloud cover
        val rawStarAlpha = when {
            solarElevationDeg >= -2.0 -> 0f
            solarElevationDeg <= -12.0 -> 1f
            else -> ((-2.0 - solarElevationDeg) / 10.0).toFloat()
        }
        val cloudAttenuation = (1f - (cloudCoverPercent.coerceIn(0, 100) / 115f)).coerceIn(0.08f, 1f)
        val starVisibility = (rawStarAlpha * cloudAttenuation).coerceIn(0f, 1f)

        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply { timeZone = tz }
        val targetDate = Date(targetTimeMillis)

        return SolarState(
            phase = phase,
            solarElevationDeg = solarElevationDeg,
            localHourFraction = localHourFraction,
            sunriseHour = sunriseHour,
            sunsetHour = sunsetHour,
            solarNoonHour = solarNoonHour,
            dayLengthMinutes = dayLengthMinutes,
            isPolarDay = isPolarDay,
            isPolarNight = isPolarNight,
            isDaylight = isDaylight,
            sunProgressFraction = sunProgress,
            sunScreenXFraction = sunScreenX,
            sunScreenYFraction = sunScreenY,
            moonPhaseFraction = phaseFraction,
            moonPhaseName = moonName,
            moonPhaseEmoji = moonEmoji,
            moonIlluminationPercent = illumination,
            daysToFullMoon = daysToFull,
            isMoonVisible = isMoonVisible,
            moonScreenXFraction = moonScreenX,
            moonScreenYFraction = moonScreenY,
            starVisibility = starVisibility,
            localTimeLabel = timeFmt.format(targetDate),
            localDateLabel = dateFmt.format(targetDate)
        )
    }

    private fun classifySolarPhase(elevationDeg: Double, isBeforeNoon: Boolean): SolarPhase {
        return when {
            elevationDeg < -14.0 -> SolarPhase.DEEP_NIGHT
            elevationDeg < -6.0 -> if (isBeforeNoon) SolarPhase.PRE_DAWN else SolarPhase.NIGHT
            elevationDeg < -0.5 -> if (isBeforeNoon) SolarPhase.DAWN else SolarPhase.TWILIGHT
            elevationDeg < 5.0 -> if (isBeforeNoon) SolarPhase.SUNRISE else SolarPhase.SUNSET
            elevationDeg < 14.0 -> if (isBeforeNoon) SolarPhase.MORNING else SolarPhase.GOLDEN_HOUR
            elevationDeg < 34.0 -> if (isBeforeNoon) SolarPhase.MORNING else SolarPhase.AFTERNOON
            else -> SolarPhase.MIDDAY
        }
    }

    fun formatHourFraction(hourFraction: Double?): String {
        if (hourFraction == null) return "--:--"
        val normalized = normalizeHour(hourFraction)
        val h = normalized.toInt().coerceIn(0, 23)
        val m = ((normalized - h) * 60.0).roundToInt().coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun resolveTimeZone(timezoneId: String): TimeZone {
        if (timezoneId.isBlank()) return TimeZone.getTimeZone("UTC")
        return TimeZone.getTimeZone(timezoneId)
    }

    private fun normalizeHour(h: Double): Double {
        var res = h % 24.0
        if (res < 0) res += 24.0
        return res
    }

    private fun positiveHourDiff(start: Double, end: Double): Double {
        var diff = end - start
        if (diff < 0) diff += 24.0
        return diff
    }

    private fun signedHourDiff(a: Double, b: Double): Double {
        var diff = a - b
        while (diff > 12.0) diff -= 24.0
        while (diff < -12.0) diff += 24.0
        return diff
    }
}
