package app.rork.baau7naz5bieoycxje426.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Serializable
data class Place(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
) {
    companion object {
        val newYork = Place("default-nyc", "New York", 40.7128, -74.0060)
    }
}

enum class Sky {
    CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM;

    val isWet get() = this == RAIN || this == SNOW || this == STORM

    fun title(isDay: Boolean) = when (this) {
        CLEAR -> if (isDay) "Sunny" else "Clear"
        PARTLY -> "Partly cloudy"
        CLOUDY -> "Cloudy"
        FOG -> "Foggy"
        RAIN -> "Rain"
        SNOW -> "Snow"
        STORM -> "Thunderstorm"
    }

    companion object {
        fun from(code: Int) = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}

enum class Metric(val label: String) {
    TEMP("Temp"), RAIN("Rain"), WIND("Wind"), SUN("Sun"), UV("UV"), PRESSURE("Pressure")
}

data class Hour(
    val time: Long,
    val temp: Double,
    val pop: Double,
    val precip: Double,
    val wind: Double,
    val gust: Double,
    val windDir: Double,
    val uv: Double,
    val pressure: Double,
    val humidity: Double,
    val code: Int,
    val isDay: Boolean,
) {
    val sky get() = Sky.from(code)
}

data class Day(
    val date: Long,
    val hi: Double,
    val lo: Double,
    val code: Int,
    val sunrise: Long,
    val sunset: Long,
    val uvMax: Double,
    val popMax: Double,
    val windMax: Double,
    val gustMax: Double,
    val windDir: Double,
    val precip: Double,
    val humidity: Double,
    val pressure: Double,
) {
    val sky get() = Sky.from(code)
}

data class Forecast(
    val offset: Int,
    val now: Hour,
    val feelsLike: Double,
    val hours: List<Hour>,
    val days: List<Day>,
) {
    val today: Day get() = days.first()
}

fun dayKey(t: Long, offset: Int): Long = Math.floorDiv(t + offset, 86400L)

// ---------- Open-Meteo ----------

@Serializable
private data class RawCurrent(
    val time: Long,
    val temperature_2m: Double? = null,
    val apparent_temperature: Double? = null,
    val relative_humidity_2m: Double? = null,
    val is_day: Int? = null,
    val precipitation: Double? = null,
    val weather_code: Int? = null,
    val pressure_msl: Double? = null,
    val wind_speed_10m: Double? = null,
    val wind_direction_10m: Double? = null,
    val wind_gusts_10m: Double? = null,
)

@Serializable
private data class RawHourly(
    val time: List<Long>,
    val temperature_2m: List<Double?> = emptyList(),
    val precipitation_probability: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    val weather_code: List<Int?> = emptyList(),
    val pressure_msl: List<Double?> = emptyList(),
    val wind_speed_10m: List<Double?> = emptyList(),
    val wind_gusts_10m: List<Double?> = emptyList(),
    val wind_direction_10m: List<Double?> = emptyList(),
    val uv_index: List<Double?> = emptyList(),
    val is_day: List<Int?> = emptyList(),
    val relative_humidity_2m: List<Double?> = emptyList(),
)

@Serializable
private data class RawDaily(
    val time: List<Long>,
    val weather_code: List<Int?> = emptyList(),
    val temperature_2m_max: List<Double?> = emptyList(),
    val temperature_2m_min: List<Double?> = emptyList(),
    val sunrise: List<Long?> = emptyList(),
    val sunset: List<Long?> = emptyList(),
    val uv_index_max: List<Double?> = emptyList(),
    val precipitation_probability_max: List<Double?> = emptyList(),
    val wind_speed_10m_max: List<Double?> = emptyList(),
    val wind_gusts_10m_max: List<Double?> = emptyList(),
    val wind_direction_10m_dominant: List<Double?> = emptyList(),
    val precipitation_sum: List<Double?> = emptyList(),
)

@Serializable
private data class RawResponse(
    val utc_offset_seconds: Int = 0,
    val current: RawCurrent,
    val hourly: RawHourly,
    val daily: RawDaily,
)

@Serializable
private data class RawGeoResult(
    val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val admin1: String? = null,
    val country: String? = null,
)

@Serializable
private data class RawGeo(val results: List<RawGeoResult> = emptyList())

object WeatherService {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client by lazy { HttpClient(Android) }

    suspend fun fetch(place: Place, imperial: Boolean, fahrenheit: Boolean): Forecast {
        val resp = client.get("https://api.open-meteo.com/v1/forecast") {
            parameter("latitude", place.latitude)
            parameter("longitude", place.longitude)
            parameter(
                "current",
                "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,precipitation,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
            )
            parameter(
                "hourly",
                "temperature_2m,precipitation_probability,precipitation,weather_code,pressure_msl,wind_speed_10m,wind_gusts_10m,wind_direction_10m,uv_index,is_day,relative_humidity_2m",
            )
            parameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant,precipitation_sum",
            )
            parameter("temperature_unit", if (fahrenheit) "fahrenheit" else "celsius")
            parameter("wind_speed_unit", if (imperial) "mph" else "kmh")
            parameter("precipitation_unit", if (imperial) "inch" else "mm")
            parameter("timeformat", "unixtime")
            parameter("timezone", "auto")
            parameter("past_days", 1)
            parameter("forecast_days", 10)
        }
        if (!resp.status.isSuccess()) throw IllegalStateException("HTTP ${resp.status.value}")
        val raw = json.decodeFromString<RawResponse>(resp.bodyAsText())
        val off = raw.utc_offset_seconds
        val h = raw.hourly

        fun <T> List<T?>.at(i: Int, d: T): T = getOrNull(i) ?: d

        val allHours = h.time.indices.map { i ->
            Hour(
                time = h.time[i],
                temp = h.temperature_2m.at(i, 0.0),
                pop = h.precipitation_probability.at(i, 0.0),
                precip = h.precipitation.at(i, 0.0),
                wind = h.wind_speed_10m.at(i, 0.0),
                gust = h.wind_gusts_10m.at(i, 0.0),
                windDir = h.wind_direction_10m.at(i, 0.0),
                uv = h.uv_index.at(i, 0.0),
                pressure = h.pressure_msl.at(i, 0.0),
                humidity = h.relative_humidity_2m.at(i, 0.0),
                code = h.weather_code.at(i, 3),
                isDay = h.is_day.at(i, 1) == 1,
            )
        }
        val c = raw.current
        val now = Hour(
            time = c.time,
            temp = c.temperature_2m ?: 0.0,
            pop = 0.0,
            precip = c.precipitation ?: 0.0,
            wind = c.wind_speed_10m ?: 0.0,
            gust = c.wind_gusts_10m ?: 0.0,
            windDir = c.wind_direction_10m ?: 0.0,
            uv = allHours.lastOrNull { it.time <= c.time }?.uv ?: 0.0,
            pressure = c.pressure_msl ?: 0.0,
            humidity = c.relative_humidity_2m ?: 0.0,
            code = c.weather_code ?: 3,
            isDay = (c.is_day ?: 1) == 1,
        )
        val start = allHours.indexOfLast { it.time <= c.time }.coerceAtLeast(0)
        val window = allHours.subList(start, minOf(allHours.size, start + 24))
        val nowKey = dayKey(c.time, off)

        val d = raw.daily
        val days = d.time.indices.mapNotNull { i ->
            val date = d.time[i]
            if (dayKey(date, off) < nowKey) return@mapNotNull null
            val key = dayKey(date, off)
            val dayHours = allHours.filter { dayKey(it.time, off) == key }
            Day(
                date = date,
                hi = d.temperature_2m_max.at(i, 0.0),
                lo = d.temperature_2m_min.at(i, 0.0),
                code = d.weather_code.at(i, 3),
                sunrise = d.sunrise.at(i, date + 6 * 3600L),
                sunset = d.sunset.at(i, date + 18 * 3600L),
                uvMax = d.uv_index_max.at(i, 0.0),
                popMax = d.precipitation_probability_max.at(i, 0.0),
                windMax = d.wind_speed_10m_max.at(i, 0.0),
                gustMax = d.wind_gusts_10m_max.at(i, 0.0),
                windDir = d.wind_direction_10m_dominant.at(i, 0.0),
                precip = d.precipitation_sum.at(i, 0.0),
                humidity = if (dayHours.isEmpty()) 0.0 else dayHours.map { it.humidity }.average(),
                pressure = if (dayHours.isEmpty()) 0.0 else dayHours.map { it.pressure }.average(),
            )
        }
        if (days.isEmpty()) throw IllegalStateException("No daily data")
        return Forecast(off, now, c.apparent_temperature ?: now.temp, window, days)
    }

    suspend fun search(query: String): List<Place> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val resp = client.get("https://geocoding-api.open-meteo.com/v1/search") {
            parameter("name", q)
            parameter("count", 8)
            parameter("language", "en")
        }
        if (!resp.status.isSuccess()) return emptyList()
        val geo = json.decodeFromString<RawGeo>(resp.bodyAsText())
        return geo.results.map {
            val name = listOfNotNull(it.name, it.admin1, it.country).joinToString(", ")
            Place("geo-${it.id}", name, it.latitude, it.longitude)
        }
    }
}

// ---------- Formatting ----------

data class Readout(
    val label: String,
    val big: String,
    val suffix: String,
    val line1: String,
    val line2: String,
    val windDir: Double? = null,
    val degree: Boolean = false,
)

class Fmt(val f: Forecast, val imperial: Boolean) {
    private fun fmtDate(pattern: String, t: Long): String {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        sdf.timeZone = SimpleTimeZone(f.offset * 1000, "loc")
        return sdf.format(Date(t * 1000))
    }

    fun time(t: Long, minutes: Boolean = false): String =
        fmtDate(if (minutes) "h:mm a" else "h a", t)

    fun axisHour(t: Long): String = fmtDate("h a", t)

    fun weekday(t: Long): String = fmtDate("EEE", t)

    fun dayLabel(d: Day): String {
        val k = dayKey(d.date, f.offset)
        val n = dayKey(f.now.time, f.offset)
        return when (k) {
            n -> "Today"
            n + 1 -> "Tomorrow"
            else -> fmtDate("EEEE", d.date)
        }
    }

    fun deg(v: Double) = "${v.roundToInt()}°"
    fun speedUnit() = if (imperial) "mph" else "km/h"
    fun precipUnit() = if (imperial) "in" else "mm"
    fun pressureText(hpa: Double) =
        if (imperial) String.format(Locale.US, "%.2f", hpa * 0.02953) else "${hpa.roundToInt()}"

    fun precipText(v: Double) =
        if (imperial) String.format(Locale.US, "%.2f", v) else String.format(Locale.US, "%.1f", v)

    fun compass(d: Double): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return dirs[((((d + 22.5) % 360 + 360) % 360) / 45).toInt() % 8]
    }

    fun uvLabel(v: Double) = when {
        v < 3 -> "Low"
        v < 6 -> "Moderate"
        v < 8 -> "High"
        v < 11 -> "Very high"
        else -> "Extreme"
    }

    fun clock(t: Long): String = time(t, true).replace(" AM", "").replace(" PM", "")

    fun sunAltitude(t: Long): Double {
        val key = dayKey(t, f.offset)
        val d = f.days.firstOrNull { dayKey(it.date, f.offset) == key } ?: return 0.0
        val span = (d.sunset - d.sunrise).toDouble()
        if (span <= 0) return 0.0
        val p = (t - d.sunrise) / span
        return if (p in 0.0..1.0) sin(p * PI) else 0.0
    }

    fun dayOf(h: Hour): Day {
        val key = dayKey(h.time, f.offset)
        return f.days.firstOrNull { dayKey(it.date, f.offset) == key } ?: f.today
    }

    fun hourValue(m: Metric, h: Hour): Double = when (m) {
        Metric.TEMP -> h.temp
        Metric.RAIN -> h.pop
        Metric.WIND -> h.wind
        Metric.SUN -> sunAltitude(h.time)
        Metric.UV -> h.uv
        Metric.PRESSURE -> h.pressure
    }

    fun tabValue(m: Metric): String {
        val n = f.now
        val d = f.today
        return when (m) {
            Metric.TEMP -> "Temp"
            Metric.RAIN -> "${(f.hours.firstOrNull()?.pop ?: 0.0).roundToInt()}%"
            Metric.WIND -> "${n.wind.roundToInt()}"
            Metric.SUN -> if (n.time < d.sunset) clock(d.sunset)
            else clock(f.days.getOrNull(1)?.sunrise ?: (d.sunrise + 86400))
            Metric.UV -> "${n.uv.roundToInt()}"
            Metric.PRESSURE -> pressureText(n.pressure)
        }
    }

    fun nowReadout(m: Metric): Readout {
        val n = f.now
        val d = f.today
        return when (m) {
            Metric.TEMP -> Readout(
                "Now", "${n.temp.roundToInt()}", "", n.sky.title(n.isDay),
                "${deg(d.hi)}  ${deg(d.lo)}", degree = true,
            )
            Metric.RAIN -> Readout(
                "Chance of rain", "${(f.hours.firstOrNull()?.pop ?: 0.0).roundToInt()}", "%",
                "${precipText(d.precip)} ${precipUnit()} expected today",
                "Humidity ${n.humidity.roundToInt()}%",
            )
            Metric.WIND -> Readout(
                "Wind", "${n.wind.roundToInt()}", speedUnit(),
                "From the ${compass(n.windDir)}", "Gusts ${n.gust.roundToInt()} ${speedUnit()}",
                windDir = n.windDir,
            )
            Metric.SUN -> {
                val rising = n.time >= d.sunset
                val target = if (rising) (f.days.getOrNull(1)?.sunrise ?: (d.sunrise + 86400)) else d.sunset
                Readout(
                    if (rising) "Sunrise" else "Sunset", clock(target),
                    if (time(target, true).endsWith("AM")) "AM" else "PM",
                    "Sunrise ${time(d.sunrise, true)}", "Sunset ${time(d.sunset, true)}",
                )
            }
            Metric.UV -> Readout(
                "UV index", "${n.uv.roundToInt()}", "", uvLabel(n.uv),
                "Peak ${d.uvMax.roundToInt()} today",
            )
            Metric.PRESSURE -> Readout(
                "Pressure", pressureText(n.pressure), if (imperial) "inHg" else "hPa",
                "Humidity ${n.humidity.roundToInt()}%", "",
            )
        }
    }

    fun hourReadout(m: Metric, h: Hour, isNow: Boolean): Readout {
        val label = if (isNow) "Now" else time(h.time)
        val d = dayOf(h)
        return when (m) {
            Metric.TEMP -> Readout(
                label, "${h.temp.roundToInt()}", "", h.sky.title(h.isDay),
                "${deg(d.hi)}  ${deg(d.lo)}", degree = true,
            )
            Metric.RAIN -> Readout(
                label, "${h.pop.roundToInt()}", "%",
                "${precipText(h.precip)} ${precipUnit()}", "Humidity ${h.humidity.roundToInt()}%",
            )
            Metric.WIND -> Readout(
                label, "${h.wind.roundToInt()}", speedUnit(),
                "From the ${compass(h.windDir)}", "Gusts ${h.gust.roundToInt()} ${speedUnit()}",
                windDir = h.windDir,
            )
            Metric.SUN -> {
                val up = h.time in d.sunrise..d.sunset
                Readout(
                    label, if (up) "${(sunAltitude(h.time) * 100).roundToInt()}" else "0", "%",
                    if (up) "Sun is up" else "Sun is down",
                    "Sunrise ${time(d.sunrise, true)}",
                )
            }
            Metric.UV -> Readout(label, "${h.uv.roundToInt()}", "", uvLabel(h.uv), "Peak ${d.uvMax.roundToInt()} today")
            Metric.PRESSURE -> Readout(
                label, pressureText(h.pressure), if (imperial) "inHg" else "hPa",
                "Humidity ${h.humidity.roundToInt()}%", "",
            )
        }
    }

    fun dayReadout(m: Metric, d: Day): Readout {
        val label = dayLabel(d)
        return when (m) {
            Metric.TEMP -> Readout(
                label, "${d.hi.roundToInt()}", "", d.sky.title(true), "Low ${deg(d.lo)}", degree = true,
            )
            Metric.RAIN -> Readout(
                label, "${d.popMax.roundToInt()}", "%",
                "${precipText(d.precip)} ${precipUnit()}", "Humidity ${d.humidity.roundToInt()}%",
            )
            Metric.WIND -> Readout(
                label, "${d.windMax.roundToInt()}", speedUnit(),
                "From the ${compass(d.windDir)}", "Gusts ${d.gustMax.roundToInt()} ${speedUnit()}",
                windDir = d.windDir,
            )
            Metric.SUN -> Readout(
                label, clock(d.sunset), "PM", "Sunrise ${time(d.sunrise, true)}", "Sunset ${time(d.sunset, true)}",
            )
            Metric.UV -> Readout(label, "${d.uvMax.roundToInt()}", "", uvLabel(d.uvMax), "Peak UV")
            Metric.PRESSURE -> Readout(
                label, pressureText(d.pressure), if (imperial) "inHg" else "hPa",
                "Humidity ${d.humidity.roundToInt()}%", "",
            )
        }
    }

    fun dayValue(m: Metric, d: Day): Double = when (m) {
        Metric.TEMP -> d.hi
        Metric.RAIN -> d.popMax
        Metric.WIND -> d.windMax
        Metric.SUN -> (d.sunset - d.sunrise) / 3600.0
        Metric.UV -> d.uvMax
        Metric.PRESSURE -> d.pressure
    }
}
