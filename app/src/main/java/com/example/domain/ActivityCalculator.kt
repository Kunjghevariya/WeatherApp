package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object ActivityCalculator {

    fun classifyScore(score: Int): String {
        return when {
            score >= 75 -> "Good"
            score >= 50 -> "Fair"
            else -> "Poor"
        }
    }

    fun evaluateActivities(
        current: CurrentWeather,
        hourly: List<HourlyPoint>,
        userSettings: UserSettings,
        timezoneId: String = "UTC",
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<ActivityRecommendation> {
        return ActivityType.values().map { activity ->
            evaluateSingleActivity(activity, current, hourly, userSettings, timezoneId, nowEpochMs)
        }
    }

    fun scoreHourForActivity(
        activity: ActivityType,
        tempC: Double,
        feelsLikeC: Double,
        rainProb: Int,
        windKmh: Double,
        humidityPercent: Int,
        isDaylight: Boolean,
        settings: UserSettings,
        uvIndex: Double? = null
    ): Int {
        var score = 100

        val rainWeight = when (activity) {
            ActivityType.OUTDOOR_LAUNDRY -> 1.45
            ActivityType.CYCLING, ActivityType.PHOTOGRAPHY -> 1.15
            ActivityType.COMMUTE -> 0.85
            else -> 1.0
        }
        if (rainProb > settings.maxRainTolerance) {
            val penalty = ((rainProb - settings.maxRainTolerance) * rainWeight).toInt()
            score -= penalty.coerceIn(8, 65)
        } else if (rainProb >= 30 && activity == ActivityType.OUTDOOR_LAUNDRY) {
            score -= 18
        }

        val effectiveTemp = if (activity == ActivityType.RUNNING || activity == ActivityType.WALKING || activity == ActivityType.DOG_WALKING) {
            (tempC * 0.65) + (feelsLikeC * 0.35)
        } else {
            tempC
        }
        if (effectiveTemp < settings.idealTempMin) {
            val diff = settings.idealTempMin - effectiveTemp
            score -= (diff * 4.0).toInt().coerceIn(4, 42)
        } else if (effectiveTemp > settings.idealTempMax) {
            val diff = effectiveTemp - settings.idealTempMax
            val heatMult = if (activity == ActivityType.RUNNING || activity == ActivityType.DOG_WALKING) 5.5 else 4.5
            score -= (diff * heatMult).toInt().coerceIn(4, 52)
        }

        if (windKmh > settings.maxWindTolerance) {
            val diff = windKmh - settings.maxWindTolerance
            val windMult = if (activity == ActivityType.CYCLING) 3.2 else 2.3
            score -= (diff * windMult).toInt().coerceIn(8, 52)
        }

        when (activity) {
            ActivityType.RUNNING -> {
                if (humidityPercent > 75) score -= 12
                if (uvIndex != null && uvIndex >= 7.0) score -= 8
            }
            ActivityType.CYCLING -> {
                if (windKmh > 20.0) score -= 14
                if (!isDaylight) score -= 10
            }
            ActivityType.OUTDOOR_LAUNDRY -> {
                if (!isDaylight) score -= 18
                if (humidityPercent < 58 && rainProb < 10) score += 6
                else if (humidityPercent >= 72) score -= 22
                if (windKmh in 8.0..28.0 && rainProb < 15) score += 4
            }
            ActivityType.PHOTOGRAPHY -> {
                if (!isDaylight) score -= 8
                if (rainProb > 40) score -= 15
            }
            ActivityType.DOG_WALKING -> {
                if (tempC > 29.0) score -= 22
            }
            ActivityType.GARDENING -> {
                if (!isDaylight) score -= 25
                if (uvIndex != null && uvIndex >= 8.0) score -= 10
            }
            else -> Unit
        }

        return score.coerceIn(5, 99)
    }

    private fun buildHourReasons(
        activity: ActivityType,
        tempC: Double,
        rainProb: Int,
        windKmh: Double,
        humidityPercent: Int,
        settings: UserSettings
    ): List<String> {
        val reasons = mutableListOf<String>()
        val isF = settings.tempUnit == "F"
        val tStr = if (isF) "${((tempC * 9 / 5) + 32).roundToInt()}°F" else "${tempC.roundToInt()}°C"

        when {
            tempC < settings.idealTempMin -> reasons.add("Cooler than preferred ($tStr)")
            tempC > settings.idealTempMax -> reasons.add("Warmer than preferred ($tStr)")
            else -> reasons.add("Comfortable temperature ($tStr)")
        }

        if (rainProb > settings.maxRainTolerance) {
            reasons.add("Higher chance of rain ($rainProb%)")
        } else {
            reasons.add("Low chance of rain ($rainProb%)")
        }

        if (windKmh > settings.maxWindTolerance) {
            reasons.add("Breezy wind (${windKmh.roundToInt()} km/h)")
        } else if (activity == ActivityType.OUTDOOR_LAUNDRY && humidityPercent >= 70) {
            reasons.add("High humidity ($humidityPercent%) slows drying")
        }
        return reasons
    }

    private fun evaluateSingleActivity(
        activity: ActivityType,
        current: CurrentWeather,
        hourly: List<HourlyPoint>,
        settings: UserSettings,
        timezoneId: String,
        nowEpochMs: Long
    ): ActivityRecommendation {
        val next12 = hourly.take(12)
        val currentRainChance = next12.firstOrNull()?.precipProbability ?: 0
        val factors = mutableListOf<ActivityFactor>()

        if (currentRainChance > settings.maxRainTolerance) {
            factors.add(ActivityFactor(false, "Chance of rain is $currentRainChance% right now"))
        } else {
            factors.add(ActivityFactor(true, "Low chance of rain ($currentRainChance%)"))
        }

        val idealMin = settings.idealTempMin
        val idealMax = settings.idealTempMax
        val temp = current.temperatureC
        val isF = settings.tempUnit == "F"
        val tempFormatted = if (isF) "${((temp * 9 / 5) + 32).toInt()}°F" else "${temp.toInt()}°C"
        val minFormatted = if (isF) "${((idealMin * 9 / 5) + 32).toInt()}°F" else "${idealMin.toInt()}°C"
        val maxFormatted = if (isF) "${((idealMax * 9 / 5) + 32).toInt()}°F" else "${idealMax.toInt()}°C"

        if (temp in idealMin..idealMax) {
            factors.add(ActivityFactor(true, "Comfortable temperature at $tempFormatted ($minFormatted–$maxFormatted)"))
        } else if (temp < idealMin) {
            factors.add(ActivityFactor(false, "Cooler than preferred ($tempFormatted vs $minFormatted min)"))
        } else {
            factors.add(ActivityFactor(false, "Warmer than preferred ($tempFormatted vs $maxFormatted max)"))
        }

        val wind = current.windSpeedKmh
        if (wind > settings.maxWindTolerance) {
            factors.add(ActivityFactor(false, "Gusty wind (${wind.toInt()} km/h)"))
        } else {
            factors.add(ActivityFactor(true, "Light wind (${wind.toInt()} km/h ${current.windCardinal})"))
        }

        when (activity) {
            ActivityType.RUNNING -> if (current.humidityPercent > 75) {
                factors.add(ActivityFactor(false, "High humidity (${current.humidityPercent}%)"))
            }
            ActivityType.CYCLING -> if (wind > 20) {
                factors.add(ActivityFactor(false, "Crosswinds (${wind.toInt()} km/h) may affect cycling"))
            }
            ActivityType.OUTDOOR_LAUNDRY -> if (current.humidityPercent < 60 && currentRainChance < 10) {
                factors.add(ActivityFactor(true, "Dry air (${current.humidityPercent}% humidity) helps drying"))
            } else if (current.humidityPercent >= 70) {
                factors.add(ActivityFactor(false, "High humidity (${current.humidityPercent}%) slows drying"))
            }
            ActivityType.DOG_WALKING -> if (temp > 28) {
                factors.add(ActivityFactor(false, "Warm air; prefer shaded routes and carry water"))
            }
            else -> Unit
        }

        val currentScore = scoreHourForActivity(
            activity = activity,
            tempC = current.temperatureC,
            feelsLikeC = current.feelsLikeC,
            rainProb = currentRainChance,
            windKmh = current.windSpeedKmh,
            humidityPercent = current.humidityPercent,
            isDaylight = current.conditionType != WeatherConditionType.CLEAR_NIGHT &&
                current.conditionType != WeatherConditionType.PARTLY_CLOUDY_NIGHT,
            settings = settings,
            uvIndex = current.uvIndex
        )

        val upcoming = hourly.take(24).filter { pt ->
            pt.epochMs <= 0L || pt.epochMs >= (nowEpochMs - 30 * 60_000L)
        }.ifEmpty { hourly.take(24) }

        val tz = try { TimeZone.getTimeZone(timezoneId) } catch (_: Exception) { TimeZone.getTimeZone("UTC") }
        val dayFmt = SimpleDateFormat("MMM d", Locale.US).apply { timeZone = tz }

        val hourlyScores = upcoming.map { pt ->
            val hScore = scoreHourForActivity(
                activity = activity,
                tempC = pt.temperatureC,
                feelsLikeC = pt.feelsLikeC ?: pt.temperatureC,
                rainProb = pt.precipProbability,
                windKmh = pt.windSpeedKmh,
                humidityPercent = pt.humidityPercent,
                isDaylight = pt.isDaylight,
                settings = settings,
                uvIndex = pt.uvIndex
            )
            val dLabel = if (pt.epochMs > 0L) relativeDayLabel(pt.epochMs, nowEpochMs, tz, dayFmt) else ""
            HourlyActivityScore(
                hourLabel = pt.hourLabel,
                timeIso = pt.timeIso,
                epochMs = pt.epochMs,
                scorePercent = hScore,
                temperatureC = pt.temperatureC,
                precipProbability = pt.precipProbability,
                windSpeedKmh = pt.windSpeedKmh,
                symbolCode = pt.symbolCode,
                dateLabel = dLabel,
                reasons = buildHourReasons(activity, pt.temperatureC, pt.precipProbability, pt.windSpeedKmh, pt.humidityPercent, settings)
            )
        }

        val windowInfo = findBestWindows(hourlyScores, settings, tz, nowEpochMs, dayFmt)
        val ratingLabel = classifyScore(currentScore)

        val currentSuitabilityText = when (ratingLabel) {
            "Good" -> "Good conditions right now for ${activity.displayName.lowercase()}."
            "Fair" -> "Fair conditions now; check the upcoming forecast window."
            else -> "Poor conditions right now; consider a better upcoming window."
        }

        return ActivityRecommendation(
            activity = activity,
            scorePercent = currentScore,
            ratingLabel = ratingLabel,
            bestWindowLabel = windowInfo.bestLabel,
            currentSuitabilityText = currentSuitabilityText,
            factors = factors,
            bestWindowEpochMs = windowInfo.bestEpochMs,
            alternativeWindowLabel = windowInfo.altLabel,
            hourlyScores = hourlyScores,
            bestWindowScore = windowInfo.bestScore,
            bestWindowSummary = windowInfo.bestSummary,
            bestWindowStartIndex = windowInfo.bestStartIdx,
            bestWindowEndIndex = windowInfo.bestEndIdx,
            practicalDaytimeWindowLabel = windowInfo.practicalDaytimeLabel
        )
    }

    private data class WindowResult(
        val bestLabel: String,
        val bestEpochMs: Long,
        val bestScore: Int,
        val bestSummary: String,
        val bestStartIdx: Int,
        val bestEndIdx: Int,
        val altLabel: String,
        val practicalDaytimeLabel: String
    )

    private fun findBestWindows(
        scores: List<HourlyActivityScore>,
        settings: UserSettings,
        tz: TimeZone,
        nowEpochMs: Long,
        dayFmt: SimpleDateFormat
    ): WindowResult {
        if (scores.isEmpty()) {
            return WindowResult("Now", 0L, 0, "", -1, -1, "", "")
        }
        if (scores.size == 1) {
            val s = scores[0]
            val tStr = formatTemp(s.temperatureC, settings.tempUnit)
            return WindowResult(
                bestLabel = formatSingleLabel(s, tz, nowEpochMs, dayFmt),
                bestEpochMs = s.epochMs,
                bestScore = s.scorePercent,
                bestSummary = "$tStr • ${s.precipProbability}% rain",
                bestStartIdx = 0,
                bestEndIdx = 0,
                altLabel = "",
                practicalDaytimeLabel = ""
            )
        }

        val windowSize = if (scores.size >= 3) 3 else 2
        var bestStart = 0
        var bestAvg = -1.0
        var secondStart = -1
        var secondAvg = -1.0

        for (i in 0..(scores.size - windowSize)) {
            val avg = (0 until windowSize).sumOf { scores[i + it].scorePercent }.toDouble() / windowSize
            if (avg > bestAvg) {
                if (bestStart != i && i - bestStart >= windowSize) {
                    secondAvg = bestAvg
                    secondStart = bestStart
                }
                bestAvg = avg
                bestStart = i
            } else if (avg > secondAvg && kotlin.math.abs(i - bestStart) >= windowSize) {
                secondAvg = avg
                secondStart = i
            }
        }

        val bestEnd = (bestStart + windowSize - 1).coerceAtMost(scores.size - 1)
        val bestLabel = formatWindowWithDateCheck(scores[bestStart], scores[bestEnd], tz, nowEpochMs, dayFmt)

        val windowSlice = scores.subList(bestStart, bestEnd + 1)
        val avgTemp = windowSlice.map { it.temperatureC }.average()
        val maxRain = windowSlice.maxOf { it.precipProbability }
        val bestSummary = "${formatTemp(avgTemp, settings.tempUnit)} • Up to $maxRain% rain"

        val altLabel = if (secondStart >= 0 && secondAvg >= 50.0) {
            val altEnd = (secondStart + windowSize - 1).coerceAtMost(scores.size - 1)
            formatWindowWithDateCheck(scores[secondStart], scores[altEnd], tz, nowEpochMs, dayFmt)
        } else ""

        // If best window starts overnight (00:00..05:00 local), find best practical daytime/evening window (07:00..21:00)
        var practicalDaytimeLabel = ""
        val bestStartHour = extractLocalHour(scores[bestStart], tz)
        if (bestStartHour in 0..5) {
            var dayStart = -1
            var dayAvg = -1.0
            for (i in 0..(scores.size - windowSize)) {
                val h = extractLocalHour(scores[i], tz)
                if (h in 7..20) {
                    val avg = (0 until windowSize).sumOf { scores[i + it].scorePercent }.toDouble() / windowSize
                    if (avg > dayAvg) {
                        dayAvg = avg
                        dayStart = i
                    }
                }
            }
            if (dayStart >= 0 && dayAvg >= 50.0) {
                val dayEnd = (dayStart + windowSize - 1).coerceAtMost(scores.size - 1)
                practicalDaytimeLabel = formatWindowWithDateCheck(scores[dayStart], scores[dayEnd], tz, nowEpochMs, dayFmt)
            }
        }

        return WindowResult(
            bestLabel = bestLabel,
            bestEpochMs = scores[bestStart].epochMs,
            bestScore = bestAvg.roundToInt(),
            bestSummary = bestSummary,
            bestStartIdx = bestStart,
            bestEndIdx = bestEnd,
            altLabel = altLabel,
            practicalDaytimeLabel = practicalDaytimeLabel
        )
    }

    private fun extractLocalHour(score: HourlyActivityScore, tz: TimeZone): Int {
        if (score.epochMs > 0L) {
            val cal = Calendar.getInstance(tz).apply { timeInMillis = score.epochMs }
            return cal.get(Calendar.HOUR_OF_DAY)
        }
        return score.hourLabel.take(2).toIntOrNull() ?: 12
    }

    private fun relativeDayLabel(
        targetMs: Long,
        nowMs: Long,
        tz: TimeZone,
        dayFmt: SimpleDateFormat
    ): String {
        val calNow = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val calTarget = Calendar.getInstance(tz).apply { timeInMillis = targetMs }
        val sameYear = calNow.get(Calendar.YEAR) == calTarget.get(Calendar.YEAR)
        val dayDiff = calTarget.get(Calendar.DAY_OF_YEAR) - calNow.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Tomorrow"
            else -> dayFmt.format(Date(targetMs))
        }
    }

    private fun formatSingleLabel(
        pt: HourlyActivityScore,
        tz: TimeZone,
        nowMs: Long,
        dayFmt: SimpleDateFormat
    ): String {
        if (pt.epochMs <= 0L) return pt.hourLabel
        val day = relativeDayLabel(pt.epochMs, nowMs, tz, dayFmt)
        return "$day, ${pt.hourLabel}"
    }

    private fun formatWindowWithDateCheck(
        start: HourlyActivityScore,
        end: HourlyActivityScore,
        tz: TimeZone,
        nowMs: Long,
        dayFmt: SimpleDateFormat
    ): String {
        if (start.epochMs <= 0L || end.epochMs <= 0L) {
            return "${start.hourLabel} – ${end.hourLabel}"
        }
        val startDay = relativeDayLabel(start.epochMs, nowMs, tz, dayFmt)
        val endDay = relativeDayLabel(end.epochMs, nowMs, tz, dayFmt)

        return if (startDay == endDay) {
            "$startDay, ${start.hourLabel} – ${end.hourLabel}"
        } else {
            "$startDay ${start.hourLabel} – $endDay ${end.hourLabel}"
        }
    }

    private fun formatTemp(tempC: Double, unit: String): String {
        return if (unit == "F") "${((tempC * 9 / 5) + 32).roundToInt()}°F" else "${tempC.roundToInt()}°C"
    }
}
