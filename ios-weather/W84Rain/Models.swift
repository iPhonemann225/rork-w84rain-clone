import Foundation
import SwiftUI

nonisolated struct Place: Codable, Identifiable, Hashable, Sendable {
    var id: String
    var name: String
    var latitude: Double
    var longitude: Double
    var isCurrentLocation: Bool = false

    static let newYork = Place(id: "default-nyc", name: "New York", latitude: 40.7128, longitude: -74.0060)
}

enum Sky {
    case clear, partly, cloudy, fog, rain, snow, storm

    init(code: Int) {
        switch code {
        case 0, 1: self = .clear
        case 2: self = .partly
        case 3: self = .cloudy
        case 45, 48: self = .fog
        case 51...67, 80...82: self = .rain
        case 71...77, 85, 86: self = .snow
        case 95...99: self = .storm
        default: self = .cloudy
        }
    }

    func title(isDay: Bool) -> String {
        switch self {
        case .clear: return isDay ? "Sunny" : "Clear"
        case .partly: return "Partly cloudy"
        case .cloudy: return "Cloudy"
        case .fog: return "Fog"
        case .rain: return "Rain"
        case .snow: return "Snow"
        case .storm: return "Thunderstorm"
        }
    }

    var isWet: Bool { self == .rain || self == .snow || self == .storm }
    var isOvercast: Bool { self != .clear && self != .partly }
}

nonisolated struct Hour: Sendable, Identifiable {
    var id: Date { time }
    var time: Date
    var temp: Double
    var pop: Double
    var wind: Double
    var gust: Double
    var windDir: Double
    var uv: Double
    var pressure: Double // hPa
    var code: Int
    var isDay: Bool
    var humidity: Double
    var precip: Double
}

nonisolated struct Day: Sendable, Identifiable {
    var id: Date { date }
    var date: Date
    var hi: Double
    var lo: Double
    var code: Int
    var sunrise: Date
    var sunset: Date
    var uvMax: Double
    var popMax: Double
    var windMax: Double
    var gustMax: Double
    var windDir: Double
    var precip: Double
    var humidity: Double
    var pressure: Double
}

nonisolated struct Forecast: Sendable {
    var timeZone: TimeZone
    var now: Hour
    var feelsLike: Double
    var hours: [Hour]   // 24 hours starting with the current one
    var days: [Day]
    var fetched: Date

    var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = timeZone
        return c
    }
}

nonisolated enum Metric: Int, CaseIterable, Identifiable, Sendable {
    case temp, rain, wind, sun, uv, pressure
    var id: Int { rawValue }

    var title: String {
        switch self {
        case .temp: return "Temp"
        case .rain: return "Rain"
        case .wind: return "Wind"
        case .sun: return "Sun"
        case .uv: return "UV"
        case .pressure: return "Pressure"
        }
    }

    var symbol: String {
        switch self {
        case .temp: return "thermometer.medium"
        case .rain: return "drop"
        case .wind: return "wind"
        case .sun: return "sunset"
        case .uv: return "sun.max"
        case .pressure: return "gauge.with.needle"
        }
    }
}

nonisolated enum W84RainError: Error { case bad }

nonisolated enum W84RainService {
    private struct Raw: Decodable {
        struct Current: Decodable {
            var time: Double
            var temperature_2m: Double
            var apparent_temperature: Double
            var relative_humidity_2m: Double
            var is_day: Int
            var precipitation: Double
            var weather_code: Int
            var pressure_msl: Double
            var wind_speed_10m: Double
            var wind_direction_10m: Double
            var wind_gusts_10m: Double
        }
        struct Hourly: Decodable {
            var time: [Double]
            var temperature_2m: [Double?]
            var precipitation_probability: [Double?]
            var precipitation: [Double?]
            var weather_code: [Int?]
            var pressure_msl: [Double?]
            var wind_speed_10m: [Double?]
            var wind_gusts_10m: [Double?]
            var wind_direction_10m: [Double?]
            var uv_index: [Double?]
            var is_day: [Int?]
            var relative_humidity_2m: [Double?]
        }
        struct Daily: Decodable {
            var time: [Double]
            var weather_code: [Int?]
            var temperature_2m_max: [Double?]
            var temperature_2m_min: [Double?]
            var sunrise: [Double?]
            var sunset: [Double?]
            var uv_index_max: [Double?]
            var precipitation_probability_max: [Double?]
            var wind_speed_10m_max: [Double?]
            var wind_gusts_10m_max: [Double?]
            var wind_direction_10m_dominant: [Double?]
            var precipitation_sum: [Double?]
        }
        var utc_offset_seconds: Int
        var current: Current
        var hourly: Hourly
        var daily: Daily
    }

    static func fetch(place: Place, imperial: Bool, fahrenheit: Bool) async throws -> Forecast {
        var c = URLComponents(string: "https://api.open-meteo.com/v1/forecast")!
        c.queryItems = [
            .init(name: "latitude", value: String(place.latitude)),
            .init(name: "longitude", value: String(place.longitude)),
            .init(name: "current", value: "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,precipitation,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m"),
            .init(name: "hourly", value: "temperature_2m,precipitation_probability,precipitation,weather_code,pressure_msl,wind_speed_10m,wind_gusts_10m,wind_direction_10m,uv_index,is_day,relative_humidity_2m"),
            .init(name: "daily", value: "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant,precipitation_sum"),
            .init(name: "temperature_unit", value: fahrenheit ? "fahrenheit" : "celsius"),
            .init(name: "wind_speed_unit", value: imperial ? "mph" : "kmh"),
            .init(name: "precipitation_unit", value: imperial ? "inch" : "mm"),
            .init(name: "timeformat", value: "unixtime"),
            .init(name: "timezone", value: "auto"),
            .init(name: "past_days", value: "1"),
            .init(name: "forecast_days", value: "10"),
        ]
        let (data, resp) = try await URLSession.shared.data(from: c.url!)
        guard (resp as? HTTPURLResponse)?.statusCode == 200 else { throw W84RainError.bad }
        let raw = try JSONDecoder().decode(Raw.self, from: data)
        let tz = TimeZone(secondsFromGMT: raw.utc_offset_seconds) ?? .current
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz

        let h = raw.hourly
        var all: [Hour] = []
        for i in h.time.indices {
            all.append(Hour(
                time: Date(timeIntervalSince1970: h.time[i]),
                temp: h.temperature_2m[i] ?? 0,
                pop: h.precipitation_probability[i] ?? 0,
                wind: h.wind_speed_10m[i] ?? 0,
                gust: h.wind_gusts_10m[i] ?? 0,
                windDir: h.wind_direction_10m[i] ?? 0,
                uv: h.uv_index[i] ?? 0,
                pressure: h.pressure_msl[i] ?? 1013,
                code: h.weather_code[i] ?? 0,
                isDay: (h.is_day[i] ?? 1) == 1,
                humidity: h.relative_humidity_2m[i] ?? 0,
                precip: h.precipitation[i] ?? 0))
        }
        let cur = raw.current
        let nowDate = Date(timeIntervalSince1970: cur.time)
        let startIdx = all.lastIndex(where: { $0.time <= nowDate }) ?? 0
        let window = Array(all[startIdx..<min(all.count, startIdx + 24)])
        let now = Hour(time: nowDate, temp: cur.temperature_2m, pop: window.first?.pop ?? 0,
                       wind: cur.wind_speed_10m, gust: cur.wind_gusts_10m, windDir: cur.wind_direction_10m,
                       uv: window.first?.uv ?? 0, pressure: cur.pressure_msl, code: cur.weather_code,
                       isDay: cur.is_day == 1, humidity: cur.relative_humidity_2m, precip: cur.precipitation)

        let d = raw.daily
        var days: [Day] = []
        let todayStart = cal.startOfDay(for: nowDate)
        for i in d.time.indices {
            let date = Date(timeIntervalSince1970: d.time[i])
            if cal.startOfDay(for: date) < todayStart { continue }
            let dayHours = all.filter { cal.isDate($0.time, inSameDayAs: date) }
            let avgP = dayHours.isEmpty ? 1013 : dayHours.map(\.pressure).reduce(0, +) / Double(dayHours.count)
            let avgH = dayHours.isEmpty ? 0 : dayHours.map(\.humidity).reduce(0, +) / Double(dayHours.count)
            days.append(Day(
                date: date,
                hi: d.temperature_2m_max[i] ?? 0,
                lo: d.temperature_2m_min[i] ?? 0,
                code: d.weather_code[i] ?? 0,
                sunrise: Date(timeIntervalSince1970: d.sunrise[i] ?? d.time[i] + 6 * 3600),
                sunset: Date(timeIntervalSince1970: d.sunset[i] ?? d.time[i] + 18 * 3600),
                uvMax: d.uv_index_max[i] ?? 0,
                popMax: d.precipitation_probability_max[i] ?? 0,
                windMax: d.wind_speed_10m_max[i] ?? 0,
                gustMax: d.wind_gusts_10m_max[i] ?? 0,
                windDir: d.wind_direction_10m_dominant[i] ?? 0,
                precip: d.precipitation_sum[i] ?? 0,
                humidity: avgH,
                pressure: avgP))
        }
        return Forecast(timeZone: tz, now: now, feelsLike: cur.apparent_temperature,
                        hours: window, days: days, fetched: Date())
    }

    private struct GeoResponse: Decodable {
        struct R: Decodable {
            var id: Int
            var name: String
            var latitude: Double
            var longitude: Double
            var admin1: String?
            var country: String?
        }
        var results: [R]?
    }

    static func search(_ query: String) async -> [Place] {
        var c = URLComponents(string: "https://geocoding-api.open-meteo.com/v1/search")!
        c.queryItems = [.init(name: "name", value: query), .init(name: "count", value: "8"), .init(name: "language", value: "en")]
        guard let (data, _) = try? await URLSession.shared.data(from: c.url!),
              let r = try? JSONDecoder().decode(GeoResponse.self, from: data) else { return [] }
        return (r.results ?? []).map {
            let sub = [$0.admin1, $0.country].compactMap { $0 }.joined(separator: ", ")
            return Place(id: "geo-\($0.id)", name: sub.isEmpty ? $0.name : "\($0.name), \(sub)",
                         latitude: $0.latitude, longitude: $0.longitude)
        }
    }
}
