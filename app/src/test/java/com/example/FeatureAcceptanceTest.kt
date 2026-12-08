package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AirQualityCurrentData
import com.example.domain.ActivityCalculator
import com.example.domain.ActivityType
import com.example.domain.AlertSeverity
import com.example.domain.CurrentWeather
import com.example.domain.HourlyPoint
import com.example.domain.InsightPriority
import com.example.domain.RainWindow
import com.example.domain.SevereAlert
import com.example.domain.SmartInsightsEngine
import com.example.domain.SolarCalculator
import com.example.domain.UserSettings
import com.example.domain.WeatherAnalyticsCalculator
import com.example.domain.WeatherConditionType
import com.example.notification.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeatureAcceptanceTest {

    @Test
    fun `moon visibility handles full moon at midnight vs new moon`() {
        // Known Full Moon ~ 14.765 days after 2024-01-11 11:57 UTC -> 2024-01-25 17:54 UTC
        // Test at local midnight (00:00 UTC on 2024-01-26) at lat=0, lon=0
        val fullMoonMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2024, Calendar.JANUARY, 26, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val fullState = SolarCalculator.calculate(0.0, 0.0, "UTC", fullMoonMidnight, cloudCoverPercent = 0)
        assertTrue("Full moon at midnight should have high illumination", fullState.moonIlluminationPercent >= 95)
        assertTrue("Full moon at midnight should be visible", fullState.isMoonVisible)

        // Known New Moon: 2024-01-11 11:57 UTC
        val newMoonMillis = 1704975420000L
        val newState = SolarCalculator.calculate(0.0, 0.0, "UTC", newMoonMillis, cloudCoverPercent = 0)
        assertTrue("New moon illumination should be near 0%", newState.moonIlluminationPercent <= 3)
        assertFalse("New moon should not be visible", newState.isMoonVisible)
    }

    @Test
    fun `activity calculator uses distinct activity rules and handles midnight crossing windows`() {
        val current = CurrentWeather(
            temperatureC = 20.0,
            feelsLikeC = 20.0,
            minTempTodayC = 16.0,
            maxTempTodayC = 24.0,
            conditionType = WeatherConditionType.CLEAR_DAY,
            conditionLabel = "Clear Sky",
            symbolCode = "clearsky_day",
            humidityPercent = 82,
            windSpeedKmh = 26.0,
            windDirectionDeg = 180.0,
            windCardinal = "S",
            cloudCoverPercent = 10,
            uvIndex = 3.0,
            airPressureHpa = 1014.0,
            dewPointC = 16.0,
            nextChangeDescription = "Stable"
        )
        val settings = UserSettings(idealTempMin = 15f, idealTempMax = 25f, maxWindTolerance = 30f, maxRainTolerance = 20f)

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 22, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val t0 = cal.timeInMillis
        val hourly = (0..4).map { offset ->
            val ms = t0 + offset * 3600_000L
            val h = (22 + offset) % 24
            HourlyPoint(
                timeIso = "2026-06-21T${String.format("%02d", h)}:00:00Z",
                hourLabel = "${String.format("%02d", h)}:00",
                temperatureC = 20.0,
                conditionType = WeatherConditionType.CLEAR_NIGHT,
                symbolCode = "clearsky_night",
                precipProbability = 0,
                precipAmountMm = 0.0,
                windSpeedKmh = 10.0,
                windDirectionDeg = 180.0,
                windCardinal = "S",
                humidityPercent = 50,
                isDaylight = true,
                epochMs = ms
            )
        }

        val laundryScore = ActivityCalculator.scoreHourForActivity(
            ActivityType.OUTDOOR_LAUNDRY, 20.0, 20.0, 0, 10.0, 82, true, settings
        )
        val walkScore = ActivityCalculator.scoreHourForActivity(
            ActivityType.WALKING, 20.0, 20.0, 0, 10.0, 82, true, settings
        )
        assertTrue("High humidity should penalize laundry more than walking", laundryScore < walkScore)

        val recs = ActivityCalculator.evaluateActivities(current, hourly, settings, timezoneId = "UTC", nowEpochMs = t0)
        val walkRec = recs.first { it.activity == ActivityType.WALKING }
        assertTrue(
            "Midnight-crossing window should include relative day context: ${walkRec.bestWindowLabel}",
            walkRec.bestWindowLabel.contains("Tomorrow") || walkRec.bestWindowLabel.contains("Jun")
        )
        assertEquals("Good", ActivityCalculator.classifyScore(80))
        assertEquals("Fair", ActivityCalculator.classifyScore(60))
        assertEquals("Poor", ActivityCalculator.classifyScore(35))
        assertTrue("Hourly scores must carry temperature and reasons", walkRec.hourlyScores.all { it.reasons.isNotEmpty() })
    }

    @Test
    fun `aqi dominant pollutant uses EPA threshold ratios rather than raw concentration`() {
        // O3 = 150 µg/m³ (above 137) vs PM2.5 = 12 µg/m³ (low)
        val obs = AirQualityCurrentData(
            usAqi = 115,
            pm25 = 12.0,
            pm10 = 20.0,
            ozone = 150.0,
            nitrogenDioxide = 15.0,
            carbonMonoxide = 200.0
        )
        val aqi = WeatherAnalyticsCalculator.evaluateAirQuality(obs)
        assertEquals("Ozone (O₃)", aqi.primaryPollutant)
        assertEquals("Unhealthy for Sensitive Groups", aqi.category)
    }

    @Test
    fun `smart insights prioritize severe alerts above routine insights`() {
        val current = CurrentWeather(
            temperatureC = 22.0,
            feelsLikeC = 22.0,
            minTempTodayC = 18.0,
            maxTempTodayC = 25.0,
            conditionType = WeatherConditionType.CLEAR_DAY,
            conditionLabel = "Clear Sky",
            symbolCode = "clearsky_day",
            humidityPercent = 50,
            windSpeedKmh = 12.0,
            windDirectionDeg = 180.0,
            windCardinal = "S",
            cloudCoverPercent = 10,
            uvIndex = 3.0,
            airPressureHpa = 1015.0,
            dewPointC = 11.0,
            nextChangeDescription = "Stable"
        )
        val alert = SevereAlert(
            id = "nws_1",
            event = "Tornado Watch",
            headline = "Tornado Watch in effect",
            severity = AlertSeverity.WATCH,
            area = "Local",
            effectiveTime = "",
            expiresTime = "",
            instruction = "Stay alert",
            sourceAgency = "NWS"
        )
        val insights = SmartInsightsEngine.generateInsights(
            current = current,
            hourly = emptyList(),
            rainWindow = RainWindow(false, "", "", 0, 0.0, "High", "Dry", "", ""),
            airQuality = null,
            astronomy = null,
            alerts = listOf(alert),
            userSettings = UserSettings()
        )
        assertTrue(insights.isNotEmpty())
        assertEquals(InsightPriority.SEVERE_ALERT, insights.first().priority)
        assertEquals("Tornado Watch", insights.first().title)
    }

    @Test
    fun `notification manager quiet hours handles overnight wraparound`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.WeatherDatabase.getInstance(context)
        val nm = NotificationManager(context, db.forecastDao())

        assertTrue(nm.isWithinQuietHours(23, quietEnabled = true, startHour = 22, endHour = 7))
        assertTrue(nm.isWithinQuietHours(4, quietEnabled = true, startHour = 22, endHour = 7))
        assertFalse(nm.isWithinQuietHours(12, quietEnabled = true, startHour = 22, endHour = 7))
        assertFalse(nm.isWithinQuietHours(23, quietEnabled = false, startHour = 22, endHour = 7))
    }
}
