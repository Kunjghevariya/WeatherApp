package com.example

import com.example.data.repository.WeatherFetchResult
import com.example.domain.CurrentWeather
import com.example.domain.DataFreshness
import com.example.domain.FreshnessStatus
import com.example.domain.HourlyPoint
import com.example.domain.RainWindow
import com.example.domain.SolarCalculator
import com.example.domain.WeatherAnalyticsCalculator
import com.example.domain.WeatherConditionType
import com.example.ui.WeatherUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SolarAndTimeTravelTest {

    @Test
    fun `solar calculator distinguishes day and night for same UTC instant in different timezones`() {
        // 2026-06-21 12:00 UTC -> Noon in London (daylight), Night in Tokyo (21:00 JST)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val utcMillis = cal.timeInMillis

        val londonSolar = SolarCalculator.calculate(
            latitude = 51.5074,
            longitude = -0.1278,
            timezoneId = "Europe/London",
            targetTimeMillis = utcMillis
        )
        val tokyoSolar = SolarCalculator.calculate(
            latitude = 35.6762,
            longitude = 139.6503,
            timezoneId = "Asia/Tokyo",
            targetTimeMillis = utcMillis
        )

        assertTrue("London should be in daylight at 12:00 UTC", londonSolar.isDaylight)
        assertTrue("London solar elevation should be high", londonSolar.solarElevationDeg > 45.0)
        assertFalse("Tokyo should be at night at 12:00 UTC (21:00 JST)", tokyoSolar.isDaylight)
        assertTrue("Tokyo solar elevation should be negative", tokyoSolar.solarElevationDeg < 0.0)
        assertNotEquals(londonSolar.localTimeLabel, tokyoSolar.localTimeLabel)
    }

    @Test
    fun `solar calculator handles polar day and polar night without NaN`() {
        val summerSolstice = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
        }.timeInMillis

        val winterSolstice = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 21, 12, 0, 0)
        }.timeInMillis

        // Svalbard (~78.2 N)
        val polarSummer = SolarCalculator.calculate(78.2232, 15.6267, "Arctic/Longyearbyen", summerSolstice)
        assertTrue(polarSummer.isPolarDay)
        assertFalse(polarSummer.isPolarNight)
        assertNull(polarSummer.sunriseHour)
        assertNull(polarSummer.sunsetHour)
        assertEquals(24 * 60, polarSummer.dayLengthMinutes)

        val polarWinter = SolarCalculator.calculate(78.2232, 15.6267, "Arctic/Longyearbyen", winterSolstice)
        assertTrue(polarWinter.isPolarNight)
        assertFalse(polarWinter.isPolarDay)
        assertEquals(0, polarWinter.dayLengthMinutes)

        val astroWinter = WeatherAnalyticsCalculator.calculateAstronomy(78.2232, 15.6267, "Arctic/Longyearbyen", winterSolstice)
        assertEquals("Polar Night", astroWinter.sunriseTime)
    }

    @Test
    fun `star visibility is zero during bright day and attenuated by clouds at night`() {
        val noonUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
        }.timeInMillis
        val midnightUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 0, 0, 0)
        }.timeInMillis

        val day = SolarCalculator.calculate(40.7128, -74.0060, "UTC", noonUtc, cloudCoverPercent = 0)
        assertEquals(0f, day.starVisibility, 0.001f)

        val clearNight = SolarCalculator.calculate(0.0, 0.0, "UTC", midnightUtc, cloudCoverPercent = 0)
        val cloudyNight = SolarCalculator.calculate(0.0, 0.0, "UTC", midnightUtc, cloudCoverPercent = 95)
        assertTrue("Clear night should show stars", clearNight.starVisibility > 0.7f)
        assertTrue("Cloudy night should attenuate stars", cloudyNight.starVisibility < clearNight.starVisibility)
    }

    @Test
    fun `time travel forecast selection resolves by authoritative timestamp and isolates live weather`() {
        val liveCurrent = CurrentWeather(
            temperatureC = 22.0,
            feelsLikeC = 21.0,
            minTempTodayC = 16.0,
            maxTempTodayC = 25.0,
            conditionType = WeatherConditionType.CLEAR_DAY,
            conditionLabel = "Clear Sky",
            symbolCode = "clearsky_day",
            humidityPercent = 50,
            windSpeedKmh = 10.0,
            windDirectionDeg = 180.0,
            windCardinal = "S",
            cloudCoverPercent = 10,
            uvIndex = 4.0,
            airPressureHpa = 1015.0,
            dewPointC = 11.0,
            nextChangeDescription = "Stable"
        )
        val h0 = HourlyPoint("2026-06-21T12:00:00Z", "12:00", 22.0, WeatherConditionType.CLEAR_DAY, "clearsky_day", 0, 0.0, 10.0, 180.0, "S", 50, true)
        val h1 = HourlyPoint("2026-06-21T13:00:00Z", "13:00", 24.0, WeatherConditionType.PARTLY_CLOUDY_DAY, "partlycloudy_day", 10, 0.0, 12.0, 190.0, "S", 48, true)
        val h2 = HourlyPoint("2026-06-21T14:00:00Z", "14:00", 19.0, WeatherConditionType.LIGHT_RAIN, "lightrain", 70, 1.8, 18.0, 210.0, "SW", 78, true)

        val result = WeatherFetchResult(
            current = liveCurrent,
            hourly = listOf(h0, h1, h2),
            daily = emptyList(),
            rainWindow = RainWindow(false, "", "", 0, 0.0, "High", "Dry", "", ""),
            alerts = emptyList(),
            freshness = DataFreshness(FreshnessStatus.LIVE, 0L, "")
        )

        val liveState = WeatherUiState(weatherData = result)
        assertFalse(liveState.isPreviewingForecast)
        assertNull(liveState.activeForecastPoint)

        val previewState = liveState.copy(
            selectedTimeTravelHourIndex = 2,
            selectedForecastTimeIso = "2026-06-21T14:00:00Z"
        )
        assertTrue(previewState.isPreviewingForecast)
        assertEquals(h2, previewState.activeForecastPoint)
        // Live current weather remains untouched
        assertEquals(22.0, previewState.weatherData?.current?.temperatureC ?: 0.0, 0.01)
    }
}
