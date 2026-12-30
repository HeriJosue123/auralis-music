package echo.music.iad1tya.ai.weather

import androidx.compose.runtime.Immutable

@Immutable
data class WeatherInfo(
  val temperature: Double,
  val feelsLike: Double,
  val condition: String,
  val conditionCode: Int,
  val humidity: Int,
  val windSpeed: Double,
  val isDay: Boolean,
  val weatherEmoji: String,
) {
  val summaryBadgeText: String
    get() = "$weatherEmoji ${temperature.toInt()}°C • $condition • $humidity% de humedad"
}

sealed interface WeatherUiState {
  data object Idle : WeatherUiState

  data object Loading : WeatherUiState

  data class Success(val data: WeatherInfo) : WeatherUiState

  data class Error(
    val message: String,
    val isPermissionDenied: Boolean = false,
    val isPermanentlyDenied: Boolean = false,
  ) : WeatherUiState
}

fun mapWmoCodeToCondition(code: Int, isDay: Boolean): Pair<String, String> {
  return when (code) {
    0 -> if (isDay) "Soleado" to "☀️" else "Cielo despejado" to "🌙"
    1 -> if (isDay) "Mayormente soleado" to "🌤️" else "Mayormente despejado" to "🌙"
    2 -> "Parcialmente nublado" to "⛅"
    3 -> "Nublado" to "☁️"
    45,
    48 -> "Niebla" to "🌫️"
    51,
    53,
    55 -> "Llovizna" to "🌦️"
    56,
    57 -> "Llovizna helada" to "🌧️"
    61 -> "Lluvia ligera" to "🌧️"
    63 -> "Lluvia moderada" to "🌧️"
    65 -> "Lluvia fuerte" to "🌧️"
    66,
    67 -> "Lluvia helada" to "🌧️"
    71 -> "Nieve ligera" to "🌨️"
    73 -> "Nieve moderada" to "❄️"
    75 -> "Nieve fuerte" to "❄️"
    77 -> "Granos de nieve" to "❄️"
    80,
    81,
    82 -> "Chubascos" to "🌦️"
    85,
    86 -> "Chubascos de nieve" to "🌨️"
    95 -> "Tormenta" to "⛈️"
    96,
    99 -> "Tormenta fuerte" to "⛈️"
    else -> "Despejado" to if (isDay) "☀️" else "🌙"
  }
}

fun WeatherInfo.toSnapshotString(): String {
  return "WEATHER_VIBE:${temperature.toInt()}°C • $condition|$weatherEmoji|$condition|$humidity|${temperature.toInt()}"
}

fun parseWeatherSnapshot(params: String?): WeatherInfo? {
  if (params == null || !params.startsWith("WEATHER_VIBE:")) return null
  return try {
    val payload = params.removePrefix("WEATHER_VIBE:")
    val parts = payload.split("|")
    if (parts.size >= 4) {
      val emoji = parts[1]
      val condition = parts[2]
      val humidity = parts[3].toIntOrNull() ?: 50
      val temp =
        parts.getOrNull(4)?.toDoubleOrNull()
          ?: parts[0].substringBefore("°").toDoubleOrNull()
          ?: 20.0
      WeatherInfo(
        temperature = temp,
        feelsLike = temp,
        condition = condition,
        conditionCode = 0,
        humidity = humidity,
        windSpeed = 0.0,
        isDay = true,
        weatherEmoji = emoji,
      )
    } else null
  } catch (e: Exception) {
    null
  }
}
