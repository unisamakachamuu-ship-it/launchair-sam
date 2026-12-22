package app.lawnchair.dynamicisland

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.kotlinxJson
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

class WeatherIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
    private val prefs2: PreferenceManager2,
) {
    private val _weatherItem = MutableStateFlow<DynamicIslandItem.WeatherItem?>(null)
    val weatherItem: StateFlow<DynamicIslandItem.WeatherItem?> = _weatherItem.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val prefsCache = context.getSharedPreferences("dynamic_island_weather", Context.MODE_PRIVATE)
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private var pollingJob: Job? = null
    private var lastFetchTimeMs: Long = 0L
    private var useFahrenheit: Boolean = false

    fun start() {
        if (pollingJob != null) return
        pollingJob = scope.launch {
            launch {
                prefs2.dynamicIslandWeatherUseFahrenheit.get()
                    .distinctUntilChanged()
                    .collect { fahrenheit ->
                        useFahrenheit = fahrenheit
                        refreshWeather(force = true)
                    }
            }
            while (isActive) {
                val interval = if (powerManager?.isPowerSaveMode == true) {
                    WEATHER_POWER_SAVE_INTERVAL_MS
                } else {
                    WEATHER_REFRESH_INTERVAL_MS
                }
                if (powerManager?.isInteractive != false) {
                    refreshWeather(force = false)
                }
                delay(interval)
            }
        }
    }

    fun onScreenTurnedOn() {
        if (pollingJob == null) return
        val cooldown = if (powerManager?.isPowerSaveMode == true) {
            WEATHER_POWER_SAVE_INTERVAL_MS
        } else {
            WEATHER_REFRESH_INTERVAL_MS
        }
        val elapsed = System.currentTimeMillis() - lastFetchTimeMs
        if (elapsed >= cooldown || _weatherItem.value == null) {
            refreshWeather(force = false)
        }
    }

    fun stop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun refreshWeather(force: Boolean = true) {
        if (!force && powerManager?.isInteractive == false) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastFetchTimeMs) < WEATHER_MIN_COOLDOWN_MS && _weatherItem.value != null) {
            return
        }
        scope.launch(Dispatchers.IO) {
            val coords = resolveCoordinates() ?: return@launch
            fetchOpenMeteo(coords.first, coords.second)
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveCoordinates(): Pair<Double, Double>? {
        val hasLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

        if (hasLocation) {
            val lm = context.getSystemService(LocationManager::class.java)
            val bestLocation: Location? = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            ).mapNotNull { provider ->
                runCatching { lm?.getLastKnownLocation(provider) }.getOrNull()
            }.maxByOrNull { it.time }
                ?: runCatching { lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()

            if (bestLocation != null) {
                prefsCache.edit()
                    .putFloat(KEY_LAT, bestLocation.latitude.toFloat())
                    .putFloat(KEY_LON, bestLocation.longitude.toFloat())
                    .apply()
                return bestLocation.latitude to bestLocation.longitude
            }
        }

        if (prefsCache.contains(KEY_LAT) && prefsCache.contains(KEY_LON)) {
            return prefsCache.getFloat(KEY_LAT, 0f).toDouble() to prefsCache.getFloat(KEY_LON, 0f).toDouble()
        }
        return null
    }

    private suspend fun fetchOpenMeteo(lat: Double, lon: Double) {
        val unitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,is_day,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&temperature_unit=$unitParam&timezone=auto&forecast_days=1"

        val responseJson = runCatching {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull() ?: return

        val parsed = runCatching {
            kotlinxJson.decodeFromString<OpenMeteoResponse>(responseJson)
        }.onFailure {
            Log.w(TAG, "Failed to parse weather response", it)
        }.getOrNull() ?: return

        val current = parsed.current ?: return
        val temp = current.temperature2m.roundToInt()
        val humidity = current.relativeHumidity2m
        val high = parsed.daily?.temperature2mMax?.firstOrNull()?.roundToInt() ?: temp
        val low = parsed.daily?.temperature2mMin?.firstOrNull()?.roundToInt() ?: temp
        val rainProb = parsed.daily?.precipitationProbabilityMax?.firstOrNull() ?: 0
        val city = resolveCityLabel(lat, lon)

        lastFetchTimeMs = System.currentTimeMillis()
        _weatherItem.value = DynamicIslandItem.WeatherItem(
            id = "weather:current",
            timestampMs = lastFetchTimeMs,
            temperatureText = "$temp°",
            conditionText = weatherCodeToDescription(current.weatherCode),
            highLowText = "H:$high$unitSymbol  L:$low$unitSymbol",
            humidityText = "$humidity%",
            rainChanceText = "$rainProb%",
            locationLabel = city,
            weatherCode = current.weatherCode,
            isDay = current.isDay == 1,
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityLabel(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            if (!Geocoder.isPresent()) return@runCatching "Local Weather"
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Keep sync helper guarded for background thread
                geocoder.getFromLocation(lat, lon, 1)
            } else {
                geocoder.getFromLocation(lat, lon, 1)
            }
            val addr = addresses?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "Local Weather"
        }.getOrDefault("Local Weather")
    }

    private fun weatherCodeToDescription(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Weather"
    }

    @Serializable
    private data class OpenMeteoResponse(
        val current: CurrentWeather? = null,
        val daily: DailyWeather? = null,
    )

    @Serializable
    private data class CurrentWeather(
        @SerialName("temperature_2m") val temperature2m: Float = 0f,
        @SerialName("relative_humidity_2m") val relativeHumidity2m: Int = 0,
        @SerialName("is_day") val isDay: Int = 1,
        @SerialName("weather_code") val weatherCode: Int = 0,
    )

    @Serializable
    private data class DailyWeather(
        @SerialName("temperature_2m_max") val temperature2mMax: List<Float> = emptyList(),
        @SerialName("temperature_2m_min") val temperature2mMin: List<Float> = emptyList(),
        @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int> = emptyList(),
    )

    companion object {
        private const val TAG = "WeatherIslandCollector"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val WEATHER_REFRESH_INTERVAL_MS = 30 * 60 * 1000L
        private const val WEATHER_POWER_SAVE_INTERVAL_MS = 60 * 60 * 1000L
        private const val WEATHER_MIN_COOLDOWN_MS = 60 * 1000L
    }
}
