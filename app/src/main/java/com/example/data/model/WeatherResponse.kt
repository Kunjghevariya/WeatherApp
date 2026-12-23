package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MetWeatherResponse(
    @param:Json(name = "type") val type: String? = null,
    @param:Json(name = "properties") val properties: MetProperties? = null
)

@JsonClass(generateAdapter = true)
data class MetProperties(
    @param:Json(name = "meta") val meta: MetMeta? = null,
    @param:Json(name = "timeseries") val timeseries: List<MetTimeSeriesItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MetMeta(
    @param:Json(name = "updated_at") val updatedAt: String? = null,
    @param:Json(name = "units") val units: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class MetTimeSeriesItem(
    @param:Json(name = "time") val time: String,
    @param:Json(name = "data") val data: MetTimeSeriesData
)

@JsonClass(generateAdapter = true)
data class MetTimeSeriesData(
    @param:Json(name = "instant") val instant: MetInstantData? = null,
    @param:Json(name = "next_1_hours") val next1Hours: MetPeriodForecast? = null,
    @param:Json(name = "next_6_hours") val next6Hours: MetPeriodForecast? = null,
    @param:Json(name = "next_12_hours") val next12Hours: MetPeriodForecast? = null
)

@JsonClass(generateAdapter = true)
data class MetInstantData(
    @param:Json(name = "details") val details: MetInstantDetails? = null
)

@JsonClass(generateAdapter = true)
data class MetInstantDetails(
    @param:Json(name = "air_temperature") val airTemperature: Double? = null,
    @param:Json(name = "dew_point_temperature") val dewPointTemperature: Double? = null,
    @param:Json(name = "relative_humidity") val relativeHumidity: Double? = null,
    @param:Json(name = "wind_speed") val windSpeed: Double? = null,
    @param:Json(name = "wind_from_direction") val windFromDirection: Double? = null,
    @param:Json(name = "cloud_area_fraction") val cloudAreaFraction: Double? = null,
    @param:Json(name = "air_pressure_at_sea_level") val airPressureAtSeaLevel: Double? = null,
    @param:Json(name = "ultraviolet_index_clear_sky") val uvIndex: Double? = null
)

@JsonClass(generateAdapter = true)
data class MetPeriodForecast(
    @param:Json(name = "summary") val summary: MetPeriodSummary? = null,
    @param:Json(name = "details") val details: MetPeriodDetails? = null
)

@JsonClass(generateAdapter = true)
data class MetPeriodSummary(
    @param:Json(name = "symbol_code") val symbolCode: String? = null
)

@JsonClass(generateAdapter = true)
data class MetPeriodDetails(
    @param:Json(name = "precipitation_amount") val precipitationAmount: Double? = null,
    @param:Json(name = "precipitation_amount_max") val precipitationAmountMax: Double? = null,
    @param:Json(name = "precipitation_amount_min") val precipitationAmountMin: Double? = null,
    @param:Json(name = "probability_of_precipitation") val probabilityOfPrecipitation: Double? = null
)

// NWS Alert Models for US official warnings
@JsonClass(generateAdapter = true)
data class NwsAlertsResponse(
    @param:Json(name = "features") val features: List<NwsAlertFeature> = emptyList()
)

@JsonClass(generateAdapter = true)
data class NwsAlertFeature(
    @param:Json(name = "properties") val properties: NwsAlertProperties? = null
)

@JsonClass(generateAdapter = true)
data class NwsAlertProperties(
    @param:Json(name = "id") val id: String? = null,
    @param:Json(name = "event") val event: String? = null,
    @param:Json(name = "headline") val headline: String? = null,
    @param:Json(name = "severity") val severity: String? = null,
    @param:Json(name = "certainty") val certainty: String? = null,
    @param:Json(name = "urgency") val urgency: String? = null,
    @param:Json(name = "effective") val effective: String? = null,
    @param:Json(name = "expires") val expires: String? = null,
    @param:Json(name = "description") val description: String? = null,
    @param:Json(name = "instruction") val instruction: String? = null,
    @param:Json(name = "areaDesc") val areaDesc: String? = null,
    @param:Json(name = "senderName") val senderName: String? = null
)

// Open-Meteo Air Quality Models (Copernicus CAMS & NOAA GFS real atmospheric observation models)
@JsonClass(generateAdapter = true)
data class AirQualityResponse(
    @param:Json(name = "latitude") val latitude: Double? = null,
    @param:Json(name = "longitude") val longitude: Double? = null,
    @param:Json(name = "generationtime_ms") val generationTimeMs: Double? = null,
    @param:Json(name = "timezone") val timezone: String? = null,
    @param:Json(name = "current") val current: AirQualityCurrentData? = null
)

@JsonClass(generateAdapter = true)
data class AirQualityCurrentData(
    @param:Json(name = "time") val time: String? = null,
    @param:Json(name = "interval") val interval: Int? = null,
    @param:Json(name = "us_aqi") val usAqi: Int? = null,
    @param:Json(name = "pm2_5") val pm25: Double? = null,
    @param:Json(name = "pm10") val pm10: Double? = null,
    @param:Json(name = "carbon_monoxide") val carbonMonoxide: Double? = null,
    @param:Json(name = "nitrogen_dioxide") val nitrogenDioxide: Double? = null,
    @param:Json(name = "ozone") val ozone: Double? = null
)

