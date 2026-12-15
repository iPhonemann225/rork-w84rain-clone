import SwiftUI

enum Span: String, CaseIterable { case hours = "24 hours", days = "10 days" }

struct W84RainView: View {
    @Environment(AppModel.self) private var model
    @State private var metric: Metric = .temp
    @State private var span: Span = .hours
    @State private var hourIndex: Int? = nil
    @State private var dayIndex: Int = 0

    var body: some View {
        ZStack {
            if let f = model.forecast, let place = model.selected {
                let theme = Theme.make(sky: Sky(code: f.now.code), isDay: f.now.isDay)
                let fmt = Fmt(f: f, imperial: model.imperial)
                SceneBackground(sky: Sky(code: f.now.code), isDay: f.now.isDay)
                content(f: f, fmt: fmt, theme: theme, place: place)
                    .transition(.opacity)
            } else if let place = model.selected, model.failed.contains(place.id) {
                SceneBackground(sky: .clear, isDay: true)
                VStack(spacing: 14) {
                    Text("Can't reach the forecast")
                        .font(.system(size: 22, weight: .heavy))
                    Text("Check your connection and try again.")
                        .foregroundStyle(.secondary)
                    Button("Retry") { Task { await model.refresh(place) } }
                        .buttonStyle(.borderedProminent).tint(.black)
                }
                .foregroundStyle(Color(hex: 0x16171A))
            } else {
                SceneBackground(sky: .clear, isDay: true)
                ProgressView().controlSize(.large).tint(Color(hex: 0x16171A))
            }
        }
        .animation(.easeInOut(duration: 0.4), value: model.forecast?.fetched)
        .onChange(of: model.selectedID) { _, _ in hourIndex = nil; dayIndex = 0 }
        .onChange(of: model.imperial) { _, _ in hourIndex = nil }
    }

    private func readout(_ fmt: Fmt, _ f: Forecast) -> Readout {
        if span == .hours { return fmt.hourReadout(metric, index: hourIndex) }
        return fmt.dayReadout(metric, f.days[min(dayIndex, f.days.count - 1)])
    }

    private func content(f: Forecast, fmt: Fmt, theme: Theme, place: Place) -> some View {
        let r = readout(fmt, f)
        return VStack(alignment: .leading, spacing: 0) {
            // Header
            HStack {
                Text(place.name.components(separatedBy: ",").first ?? place.name)
                    .font(.system(size: 15, weight: .semibold))
                if place.isCurrentLocation {
                    Image(systemName: "location.fill").font(.system(size: 11))
                }
                Spacer()
            }
            .foregroundStyle(theme.ink)
            .padding(.horizontal, 24)
            .padding(.top, 8)

            Spacer(minLength: 0)

            // Big readout
            VStack(alignment: .leading, spacing: 0) {
                Text(r.label)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(theme.sub)
                    .contentTransition(.opacity)
                    .padding(.leading, 4)
                HStack(alignment: .top, spacing: 4) {
                    Text(r.big)
                        .font(.system(size: 230, weight: .black).width(.compressed))
                        .lineLimit(1)
                        .minimumScaleFactor(0.4)
                        .foregroundStyle(theme.ink)
                        .contentTransition(.numericText())
                        .kerning(-4)
                    if r.degree {
                        Circle().strokeBorder(theme.ink, lineWidth: 9)
                            .frame(width: 34, height: 34).padding(.top, 34)
                    }
                    if let s = r.suffix {
                        Text(s).font(.system(size: 20, weight: .semibold))
                            .foregroundStyle(theme.ink).padding(.top, 34)
                    }
                }
                .frame(height: 190, alignment: .top)
                .padding(.top, 2)

                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        if let d = r.windDir {
                            Image(systemName: "location.north.fill")
                                .font(.system(size: 12))
                                .rotationEffect(.degrees(d + 180))
                        }
                        Text(r.line1)
                    }
                    .font(.system(size: 19, weight: .bold))
                    .foregroundStyle(theme.ink)
                    lineTwo(r.line2, theme: theme)
                }
                .padding(.leading, 4)
                .padding(.top, 6)
            }
            .padding(.horizontal, 20)
            .animation(.snappy(duration: 0.25), value: r.big)
            .animation(.snappy(duration: 0.25), value: r.line1)

            Spacer(minLength: 12)

            // Metric tabs
            HStack(spacing: 0) {
                ForEach(Metric.allCases) { m in
                    MetricTab(metric: m, value: fmt.tabValue(m), selected: m == metric, theme: theme) {
                        withAnimation(.snappy(duration: 0.3)) { metric = m }
                    }
                }
            }
            .padding(.horizontal, 12)

            // Span switch
            HStack(spacing: 18) {
                ForEach(Span.allCases, id: \.self) { s in
                    Button {
                        withAnimation(.snappy) { span = s }
                    } label: {
                        Text(s.rawValue)
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(span == s ? theme.ink : theme.sub)
                    }
                    .buttonStyle(.plain)
                }
                Spacer()
                if span == .hours && hourIndex != nil {
                    Button {
                        withAnimation(.snappy) { hourIndex = nil }
                    } label: {
                        Text("Now").font(.system(size: 14, weight: .bold)).foregroundStyle(theme.sub)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 14)
            .sensoryFeedback(.selection, trigger: span)

            Group {
                if span == .hours {
                    HourChart(f: f, fmt: fmt, metric: metric, theme: theme, index: $hourIndex)
                } else {
                    DayBars(f: f, fmt: fmt, theme: theme, index: $dayIndex)
                }
            }
            .frame(height: 190)
            .padding(.horizontal, 24)
            .padding(.top, 8)

            Text("W84Rain data by Open-Meteo")
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(theme.sub)
                .padding(.horizontal, 24)
                .padding(.top, 4)
                .padding(.bottom, 10)
        }
        .refreshable { await model.refreshAll() }
    }

    @ViewBuilder
    private func lineTwo(_ s: String, theme: Theme) -> some View {
        if s.contains("|") {
            let parts = s.components(separatedBy: "|")
            HStack(spacing: 0) {
                Text(parts[0]).foregroundStyle(theme.ink)
                Text(parts[1]).foregroundStyle(theme.sub)
            }
            .font(.system(size: 15, weight: .semibold))
        } else {
            Text(s).font(.system(size: 15, weight: .medium)).foregroundStyle(theme.sub)
        }
    }
}

struct MetricTab: View {
    var metric: Metric
    var value: String
    var selected: Bool
    var theme: Theme
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 5) {
                Image(systemName: metric.symbol)
                    .font(.system(size: 17, weight: .regular))
                Text(selected ? metric.title : value)
                    .font(.system(size: 11, weight: .bold))
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(selected ? (theme.dark ? Color.black : Color.white) : theme.ink.opacity(0.8))
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .background {
                if selected {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(theme.dark ? Color.white : Color(hex: 0x16171A))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .sensoryFeedback(.selection, trigger: selected)
        .accessibilityLabel("\(metric.title) \(value)")
    }
}

struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.92 : 1)
            .animation(.snappy(duration: 0.15), value: configuration.isPressed)
    }
}
