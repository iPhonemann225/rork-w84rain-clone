import SwiftUI

struct Readout {
    var label: String
    var big: String
    var suffix: String?
    var line1: String
    var line2: String
    var windDir: Double?
    var degree: Bool
}

struct Fmt {
    var f: Forecast
    var imperial: Bool

    var windUnit: String { imperial ? "mph" : "km/h" }
    var precipUnit: String { imperial ? "in" : "mm" }

    func time(_ d: Date, minutes: Bool = false) -> String {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US")
        df.timeZone = f.timeZone
        df.dateFormat = minutes ? "h:mm a" : "h a"
        return df.string(from: d)
    }

    func weekday(_ d: Date, short: Bool = false) -> String {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US")
        df.timeZone = f.timeZone
        df.dateFormat = short ? "EEEEE" : "EEEE"
        return df.string(from: d)
    }

    func pressure(_ hpa: Double) -> String {
        imperial ? String(format: "%.2f", hpa * 0.02953) : String(format: "%.0f", hpa)
    }

    func precip(_ v: Double) -> String {
        String(format: imperial ? "%.2f" : "%.1f", v) + " " + precipUnit
    }

    func hm(_ seconds: TimeInterval) -> String {
        let s = max(0, Int(seconds))
        return String(format: "%d:%02d", s / 3600, (s % 3600) / 60)
    }

    func compass(_ deg: Double) -> String {
        let dirs = ["N", "NE", "E", "SE", "S", "SW", "W", "NW"]
        return dirs[Int(((deg + 22.5).truncatingRemainder(dividingBy: 360)) / 45) % 8]
    }

    func uvLabel(_ v: Double) -> String {
        switch v {
        case ..<3: return "Low"
        case ..<6: return "Moderate"
        case ..<8: return "High"
        case ..<11: return "Very high"
        default: return "Extreme"
        }
    }

    func dayLabel(_ d: Date) -> String {
        let cal = f.calendar
        if cal.isDate(d, inSameDayAs: f.now.time) { return "Today" }
        if let t = cal.date(byAdding: .day, value: 1, to: f.now.time), cal.isDate(d, inSameDayAs: t) { return "Tomorrow" }
        return weekday(d)
    }

    func day(for d: Date) -> Day? { f.days.first { f.calendar.isDate($0.date, inSameDayAs: d) } }

    /// Sun altitude 0...1 for a moment, using that day's sunrise and sunset.
    func sunAltitude(at t: Date) -> Double {
        guard let day = day(for: t) else { return 0 }
        let span = day.sunset.timeIntervalSince(day.sunrise)
        guard span > 0 else { return 0 }
        let p = t.timeIntervalSince(day.sunrise) / span
        return p < 0 || p > 1 ? 0 : sin(p * .pi)
    }

    func hourValue(_ m: Metric, _ h: Hour) -> Double {
        switch m {
        case .temp: return h.temp
        case .rain: return h.pop
        case .wind: return h.wind
        case .sun: return sunAltitude(at: h.time)
        case .uv: return h.uv
        case .pressure: return h.pressure
        }
    }

    func tabValue(_ m: Metric) -> String {
        let h = f.now
        switch m {
        case .temp: return "\(Int(h.temp.rounded()))°"
        case .rain: return "\(Int(h.pop.rounded()))%"
        case .wind: return "\(Int(h.wind.rounded()))"
        case .sun:
            if let d = f.days.first { return time(h.time < d.sunset ? d.sunset : (f.days.dropFirst().first?.sunrise ?? d.sunset), minutes: true).replacingOccurrences(of: " PM", with: "").replacingOccurrences(of: " AM", with: "") }
            return "–"
        case .uv: return "\(Int(h.uv.rounded()))"
        case .pressure: return pressure(h.pressure)
        }
    }

    func hourReadout(_ m: Metric, index: Int?) -> Readout {
        let h = index.map { f.hours[min($0, f.hours.count - 1)] } ?? f.now
        let isNow = index == nil || index == 0
        let label: String = isNow ? "Now" : "\(dayLabel(h.time)) \(time(h.time))"
        let sky = Sky(code: h.code)
        let today = day(for: h.time)
        switch m {
        case .temp:
            let hl = today.map { "\(Int($0.hi.rounded()))° " } ?? ""
            let lo = today.map { "\(Int($0.lo.rounded()))°" } ?? ""
            return Readout(label: label, big: "\(Int(h.temp.rounded()))", suffix: nil,
                           line1: sky.title(isDay: h.isDay), line2: hl + "|" + lo, windDir: nil, degree: true)
        case .rain:
            return Readout(label: label, big: "\(Int(h.pop.rounded()))", suffix: "%",
                           line1: precip(h.precip), line2: "Humidity \(Int(h.humidity.rounded()))%", windDir: nil, degree: false)
        case .wind:
            return Readout(label: label, big: "\(Int(h.wind.rounded()))", suffix: windUnit,
                           line1: compass(h.windDir), line2: "Gusts \(Int(h.gust.rounded()))", windDir: h.windDir, degree: false)
        case .sun:
            guard let d = today else { return Readout(label: label, big: "–", suffix: nil, line1: "", line2: "", windDir: nil, degree: false) }
            if h.time < d.sunrise {
                return Readout(label: label, big: hm(d.sunrise.timeIntervalSince(h.time)), suffix: nil,
                               line1: "to sunrise", line2: "Sunrise \(time(d.sunrise, minutes: true))", windDir: nil, degree: false)
            } else if h.time < d.sunset {
                return Readout(label: label, big: hm(d.sunset.timeIntervalSince(h.time)), suffix: nil,
                               line1: "to sunset", line2: "Golden hour \(time(d.sunset.addingTimeInterval(-3600), minutes: true))", windDir: nil, degree: false)
            } else {
                let next = f.days.first { $0.sunrise > h.time }?.sunrise ?? d.sunrise.addingTimeInterval(86400)
                return Readout(label: label, big: hm(next.timeIntervalSince(h.time)), suffix: nil,
                               line1: "to sunrise", line2: "Sunset was \(time(d.sunset, minutes: true))", windDir: nil, degree: false)
            }
        case .uv:
            return Readout(label: label, big: "\(Int(h.uv.rounded()))", suffix: nil,
                           line1: uvLabel(h.uv), line2: today.map { "Peak today \(Int($0.uvMax.rounded()))" } ?? "", windDir: nil, degree: false)
        case .pressure:
            let later = f.hours[min(f.hours.count - 1, (index ?? 0) + 3)].pressure
            let diff = later - h.pressure
            let trend = abs(diff) < 0.8 ? "Steady" : (diff > 0 ? "Rising" : "Falling")
            return Readout(label: label, big: pressure(h.pressure), suffix: nil,
                           line1: imperial ? "inHg" : "hPa", line2: trend, windDir: nil, degree: false)
        }
    }

    func dayReadout(_ m: Metric, _ d: Day) -> Readout {
        let label = dayLabel(d.date)
        let sky = Sky(code: d.code)
        switch m {
        case .temp:
            return Readout(label: label, big: "\(Int(d.hi.rounded()))", suffix: nil,
                           line1: sky.title(isDay: true), line2: "\(Int(d.hi.rounded()))° |\(Int(d.lo.rounded()))°", windDir: nil, degree: true)
        case .rain:
            return Readout(label: label, big: "\(Int(d.popMax.rounded()))", suffix: "%",
                           line1: precip(d.precip), line2: "Humidity \(Int(d.humidity.rounded()))%", windDir: nil, degree: false)
        case .wind:
            return Readout(label: label, big: "\(Int(d.windMax.rounded()))", suffix: windUnit,
                           line1: compass(d.windDir), line2: "Gusts \(Int(d.gustMax.rounded()))", windDir: d.windDir, degree: false)
        case .sun:
            return Readout(label: label, big: hm(d.sunset.timeIntervalSince(d.sunrise)), suffix: nil,
                           line1: "of daylight", line2: "Sunset \(time(d.sunset, minutes: true))", windDir: nil, degree: false)
        case .uv:
            return Readout(label: label, big: "\(Int(d.uvMax.rounded()))", suffix: nil,
                           line1: uvLabel(d.uvMax), line2: "Daily peak", windDir: nil, degree: false)
        case .pressure:
            return Readout(label: label, big: pressure(d.pressure), suffix: nil,
                           line1: imperial ? "inHg" : "hPa", line2: "Daily average", windDir: nil, degree: false)
        }
    }
}
