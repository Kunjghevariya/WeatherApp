package com.example.domain

import kotlin.math.roundToInt

enum class InsightPriority(val rank: Int) {
    SEVERE_ALERT(1),
    WEATHER_RISK(2),
    RAIN_OR_TEMP_SWING(3),
    AIR_QUALITY(4),
    ACTIVITY_COMFORT(5),
    LIFESTYLE(6),
    ASTRONOMY(7)
}

data class SmartInsight(
    val id: String,
    val title: String,
    val detail: String,
    val priority: InsightPriority,
    val isPreview: Boolean = false
)

/**
 * Deterministic, local weather intelligence layer that derives 2-4 concise,
 * prioritized insights strictly from available forecast and observation data.
 */
object SmartInsightsEngine {

    fun generateInsights(
        current: CurrentWeather,
        hourly: List<HourlyPoint>,
        rainWindow: RainWindow,
        airQuality: AirQualityData?,
        astronomy: AstronomyData?,
        alerts: List<SevereAlert>,
        userSettings: UserSettings,
        conservativeAqiGuidance: Boolean = false,
        isPreview: Boolean = false,
        previewHourLabel: String? = null
    ): List<SmartInsight> {
        val candidates = mutableListOf<SmartInsight>()
        val next12 = hourly.take(12)
        val isF = userSettings.tempUnit == "F"

        fun fmtTemp(c: Double): String {
            return if (isF) "${((c * 9 / 5) + 32).roundToInt()}°F" else "${c.roundToInt()}°C"
        }

        // 1. Genuine severe weather warnings (exclude simulated test alerts from real risk prioritization)
        val realAlert = alerts.firstOrNull { it.id != "demo_alert" }
        if (realAlert != null) {
            candidates.add(
                SmartInsight(
                    id = "severe_alert",
                    title = realAlert.event,
                    detail = "${realAlert.headline} (${realAlert.sourceAgency})",
                    priority = InsightPriority.SEVERE_ALERT,
                    isPreview = false
                )
            )
        }

        // 2. Significant weather risks (heavy wind, high UV, heat/freeze)
        val maxWind12h = next12.maxOfOrNull { it.windSpeedKmh } ?: current.windSpeedKmh
        if (maxWind12h >= 40.0) {
            val peakWindHour = next12.maxByOrNull { it.windSpeedKmh }?.hourLabel ?: "later"
            candidates.add(
                SmartInsight(
                    id = "strong_wind",
                    title = "Strong wind expected around $peakWindHour",
                    detail = "Wind speeds reach ${maxWind12h.roundToInt()} km/h, which may affect cycling or outdoor plans.",
                    priority = InsightPriority.WEATHER_RISK,
                    isPreview = isPreview
                )
            )
        }

        if (current.uvIndex >= 6.0) {
            candidates.add(
                SmartInsight(
                    id = "high_uv",
                    title = "High UV exposure (${String.format(java.util.Locale.US, "%.1f", current.uvIndex)})",
                    detail = "Use SPF 30+ sunscreen and sunglasses if spending extended time outdoors.",
                    priority = InsightPriority.WEATHER_RISK,
                    isPreview = isPreview
                )
            )
        }

        // 3. Rain & major temperature swings
        if (rainWindow.hasRain && rainWindow.peakProbability >= 40) {
            candidates.add(
                SmartInsight(
                    id = "rain_expected",
                    title = "Carry an umbrella (${rainWindow.startHour}–${rainWindow.endHour})",
                    detail = "${rainWindow.peakProbability}% peak chance of rain. ${rainWindow.detailedReasoning}",
                    priority = InsightPriority.RAIN_OR_TEMP_SWING,
                    isPreview = isPreview
                )
            )
        }

        if (next12.size >= 4) {
            val minNext = next12.minOf { it.temperatureC }
            val maxNext = next12.maxOf { it.temperatureC }
            val drop = current.temperatureC - minNext
            val rise = maxNext - current.temperatureC
            if (drop >= 6.0) {
                val coldHour = next12.minByOrNull { it.temperatureC }?.hourLabel ?: "overnight"
                candidates.add(
                    SmartInsight(
                        id = "temp_drop",
                        title = "Cooler conditions expected by $coldHour",
                        detail = "Temperatures drop from ${fmtTemp(current.temperatureC)} to ${fmtTemp(minNext)} over the next 12 hours.",
                        priority = InsightPriority.RAIN_OR_TEMP_SWING,
                        isPreview = isPreview
                    )
                )
            } else if (rise >= 6.0) {
                val warmHour = next12.maxByOrNull { it.temperatureC }?.hourLabel ?: "later"
                candidates.add(
                    SmartInsight(
                        id = "temp_rise",
                        title = "Warming up to ${fmtTemp(maxNext)} by $warmHour",
                        detail = "Plan lighter layers if heading out later in the day.",
                        priority = InsightPriority.RAIN_OR_TEMP_SWING,
                        isPreview = isPreview
                    )
                )
            }
        }

        // 4. Air quality (associated with live observations, not future preview)
        val aqiThreshold = if (conservativeAqiGuidance) 51 else 101
        if (airQuality != null && airQuality.isAvailable && airQuality.aqi >= aqiThreshold) {
            candidates.add(
                SmartInsight(
                    id = "aqi_attention",
                    title = "Air quality needs attention (${airQuality.aqi} US AQI)",
                    detail = "${airQuality.category} — ${airQuality.sensitiveGroupsAdvisory}",
                    priority = InsightPriority.AIR_QUALITY,
                    isPreview = false
                )
            )
        }

        // 5. Personalized comfort & activity recommendation (prefer practical daytime/evening windows)
        if (!isPreview && next12.isNotEmpty()) {
            val practicalHours = next12.filter { it.isDaylight }
            if (practicalHours.isNotEmpty()) {
                val walkRec = ActivityCalculator.evaluateActivities(current, practicalHours, userSettings)
                    .firstOrNull { it.activity == ActivityType.WALKING }
                if (walkRec != null && walkRec.scorePercent >= 60) {
                    candidates.add(
                        SmartInsight(
                            id = "best_walk_window",
                            title = "Good time for a walk: ${walkRec.bestWindowLabel}",
                            detail = "Current walking comfort is ${walkRec.scorePercent}% (${walkRec.ratingLabel}).",
                            priority = InsightPriority.ACTIVITY_COMFORT,
                            isPreview = false
                        )
                    )
                }
            }
        } else if (isPreview && previewHourLabel != null) {
            candidates.add(
                SmartInsight(
                    id = "preview_summary",
                    title = "Forecast at $previewHourLabel: ${fmtTemp(current.temperatureC)}, ${current.conditionLabel}",
                    detail = "Feels like ${fmtTemp(current.feelsLikeC)} with ${current.windSpeedKmh.roundToInt()} km/h ${current.windCardinal} wind.",
                    priority = InsightPriority.ACTIVITY_COMFORT,
                    isPreview = true
                )
            )
        }

        // 6. Astronomy / daylight
        if (astronomy != null && astronomy.sunsetTime != "--:--" && astronomy.sunsetTime != "Polar Night" && astronomy.sunsetTime != "24h Sun") {
            candidates.add(
                SmartInsight(
                    id = "golden_hour",
                    title = "Golden hour ${astronomy.goldenHourEvening}",
                    detail = "Sunset at ${astronomy.sunsetTime} (${astronomy.dayLengthHours}h ${astronomy.dayLengthMinutes}m daylight).",
                    priority = InsightPriority.ASTRONOMY,
                    isPreview = isPreview
                )
            )
        }

        return candidates
            .sortedBy { it.priority.rank }
            .distinctBy { it.id }
            .take(4)
    }
}
