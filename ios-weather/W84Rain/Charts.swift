import SwiftUI

struct HourChart: View {
    var f: Forecast
    var fmt: Fmt
    var metric: Metric
    var theme: Theme
    @Binding var index: Int?

    private var values: [Double] { f.hours.map { fmt.hourValue(metric, $0) } }

    private var range: ClosedRange<Double> {
        let v = values
        switch metric {
        case .rain: return 0...100
        case .sun: return 0...1
        case .uv: return 0...max(6, (v.max() ?? 6))
        case .wind: return 0...max(10, (v.max() ?? 10) * 1.1)
        default:
            let lo = v.min() ?? 0, hi = v.max() ?? 1
            let pad = max((hi - lo) * 0.15, metric == .pressure ? 2 : 2)
            return (lo - pad)...(hi + pad)
        }
    }

    var body: some View {
        VStack(spacing: 6) {
            GeometryReader { geo in
                let w = geo.size.width, h = geo.size.height
                let vals = values
                let r = range
                let n = max(vals.count - 1, 1)
                let pts: [CGPoint] = vals.enumerated().map { i, v in
                    CGPoint(x: w * CGFloat(i) / CGFloat(n),
                            y: h - 14 - (h - 28) * CGFloat((v - r.lowerBound) / (r.upperBound - r.lowerBound)))
                }
                let sel = index ?? 0
                ZStack(alignment: .topLeading) {
                    // night shading
                    ForEach(nightRanges(), id: \.0) { a, b in
                        RoundedRectangle(cornerRadius: 4)
                            .fill(theme.panel)
                            .frame(width: max(w * CGFloat(b - a) / CGFloat(n), 2), height: h)
                            .offset(x: w * CGFloat(a) / CGFloat(n))
                    }
                    // fill under
                    smooth(pts, close: h).fill(LinearGradient(colors: [theme.ink.opacity(0.10), .clear], startPoint: .top, endPoint: .bottom))
                    smooth(pts, close: nil).stroke(theme.ink, style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))

                    // scrub line + dot
                    let p = pts[min(sel, pts.count - 1)]
                    Rectangle().fill(theme.ink.opacity(0.25)).frame(width: 1, height: h).offset(x: p.x)
                    Circle().fill(Color(hex: 0xFF4A2B)).frame(width: 11, height: 11)
                        .overlay(Circle().stroke(theme.dark ? Color.black : Color.white, lineWidth: 2))
                        .offset(x: p.x - 5.5, y: p.y - 5.5)
                    Text(valueLabel(vals[min(sel, vals.count - 1)]))
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(theme.ink)
                        .position(x: min(max(p.x, 24), w - 24), y: max(p.y - 18, 8))
                }
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 0).onChanged { g in
                    let i = Int((g.location.x / w * CGFloat(n)).rounded())
                    let c = min(max(i, 0), n)
                    let new: Int? = c == 0 ? nil : c
                    if new != index { index = new }
                })
                .sensoryFeedback(.selection, trigger: index)
                .animation(.snappy(duration: 0.25), value: metric)
            }
            // axis
            GeometryReader { geo in
                let w = geo.size.width
                let n = max(f.hours.count - 1, 1)
                ZStack(alignment: .leading) {
                    Text("Now").position(x: 12, y: 8)
                    ForEach(Array(f.hours.enumerated()), id: \.offset) { i, hr in
                        let hour = f.calendar.component(.hour, from: hr.time)
                        if i > 1, i < n, hour % 6 == 0 {
                            Text(fmt.time(hr.time)).position(x: w * CGFloat(i) / CGFloat(n), y: 8)
                        }
                    }
                }
                .font(.system(size: 10, weight: .medium))
                .foregroundStyle(theme.sub)
            }
            .frame(height: 16)
        }
    }

    private func valueLabel(_ v: Double) -> String {
        switch metric {
        case .temp: return "\(Int(v.rounded()))°"
        case .rain: return "\(Int(v.rounded()))%"
        case .wind: return "\(Int(v.rounded()))"
        case .sun: return ""
        case .uv: return "\(Int(v.rounded()))"
        case .pressure: return fmt.pressure(v)
        }
    }

    private func nightRanges() -> [(Int, Int)] {
        var out: [(Int, Int)] = []
        var start: Int?
        for (i, h) in f.hours.enumerated() {
            if !h.isDay, start == nil { start = i }
            if h.isDay, let s = start { out.append((s, i)); start = nil }
        }
        if let s = start { out.append((s, f.hours.count - 1)) }
        return out
    }

    private func smooth(_ pts: [CGPoint], close: CGFloat?) -> Path {
        var p = Path()
        guard pts.count > 1 else { return p }
        p.move(to: pts[0])
        for i in 1..<pts.count {
            let a = pts[i - 1], b = pts[i]
            let mx = (a.x + b.x) / 2
            p.addCurve(to: b, control1: CGPoint(x: mx, y: a.y), control2: CGPoint(x: mx, y: b.y))
        }
        if let c = close {
            p.addLine(to: CGPoint(x: pts.last!.x, y: c))
            p.addLine(to: CGPoint(x: pts[0].x, y: c))
            p.closeSubpath()
        }
        return p
    }
}

struct DayBars: View {
    var f: Forecast
    var fmt: Fmt
    var theme: Theme
    @Binding var index: Int

    var body: some View {
        let days = f.days
        let hi = days.map(\.hi).max() ?? 1
        let lo = days.map(\.lo).min() ?? 0
        let span = max(hi - lo, 1)
        let area: CGFloat = 104

        VStack(spacing: 8) {
            HStack(spacing: 0) {
                ForEach(Array(days.enumerated()), id: \.offset) { i, d in
                    VStack(spacing: 6) {
                        Text(i == 0 ? "T" : fmt.weekday(d.date, short: true))
                            .font(.system(size: 11, weight: .bold))
                            .foregroundStyle(i == index ? (theme.dark ? Color.black : Color.white) : theme.sub)
                            .frame(width: 20, height: 20)
                            .background(Circle().fill(i == index ? (theme.dark ? Color.white : Color(hex: 0x16171A)) : .clear))
                        SkyDot(code: d.code).frame(width: 20, height: 20)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            HStack(alignment: .top, spacing: 0) {
                ForEach(Array(days.enumerated()), id: \.offset) { i, d in
                    let barH = max(16, CGFloat((d.hi - d.lo) / span) * area)
                    let top = CGFloat((hi - d.hi) / span) * area
                    VStack(spacing: 3) {
                        Text("\(Int(d.hi.rounded()))").font(.system(size: 10, weight: .bold))
                        Capsule()
                            .fill(i == index ? (theme.dark ? Color.white : Color(hex: 0x16171A)) : theme.ink.opacity(0.18))
                            .frame(width: 14, height: barH)
                        Text("\(Int(d.lo.rounded()))").font(.system(size: 10, weight: .bold))
                    }
                    .foregroundStyle(i == index ? theme.ink : theme.sub)
                    .offset(y: top)
                    .frame(maxWidth: .infinity, alignment: .top)
                    .contentShape(Rectangle())
                    .onTapGesture { withAnimation(.snappy) { index = i } }
                }
            }
            .frame(height: area + 40, alignment: .top)
        }
        .sensoryFeedback(.selection, trigger: index)
    }
}

struct SkyDot: View {
    var code: Int
    var body: some View {
        let s = Sky(code: code)
        Circle()
            .fill(LinearGradient(colors: s.isOvercast
                                 ? [Color(hex: 0x9DB0CC), Color(hex: 0x5F7599)]
                                 : [Color(hex: 0xFFC25E), Color(hex: 0xE8541F)],
                                 startPoint: .topLeading, endPoint: .bottomTrailing))
            .overlay {
                if s.isWet {
                    Image(systemName: "drop.fill").font(.system(size: 8)).foregroundStyle(.white.opacity(0.9))
                } else if s == .partly {
                    Image(systemName: "cloud.fill").font(.system(size: 9)).foregroundStyle(.white.opacity(0.9))
                }
            }
    }
}
