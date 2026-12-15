import SwiftUI

struct PlacesView: View {
    @Environment(AppModel.self) private var model
    var goHome: () -> Void
    @State private var query = ""
    @State private var results: [Place] = []
    @State private var searchTask: Task<Void, Never>?

    private var theme: Theme {
        if let f = model.forecast { return Theme.make(sky: Sky(code: f.now.code), isDay: f.now.isDay) }
        return Theme.make(sky: .clear, isDay: true)
    }

    var body: some View {
        let t = theme
        ZStack {
            LinearGradient(colors: [t.top, t.bottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Places")
                        .font(.system(size: 64, weight: .black).width(.compressed))
                        .foregroundStyle(t.ink)

                    HStack(spacing: 10) {
                        Image(systemName: "magnifyingglass").foregroundStyle(t.sub)
                        TextField("Search a city", text: $query)
                            .textInputAutocapitalization(.words)
                            .autocorrectionDisabled()
                            .foregroundStyle(t.ink)
                        if !query.isEmpty {
                            Button { query = ""; results = [] } label: {
                                Image(systemName: "xmark.circle.fill").foregroundStyle(t.sub)
                            }
                        }
                    }
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(t.panel))
                    .onChange(of: query) { _, q in
                        searchTask?.cancel()
                        let trimmed = q.trimmingCharacters(in: .whitespaces)
                        guard trimmed.count >= 2 else { results = []; return }
                        searchTask = Task {
                            try? await Task.sleep(for: .milliseconds(300))
                            guard !Task.isCancelled else { return }
                            let r = await W84RainService.search(trimmed)
                            if !Task.isCancelled { results = r }
                        }
                    }

                    if !results.isEmpty {
                        VStack(spacing: 0) {
                            ForEach(results) { p in
                                Button {
                                    model.add(p); query = ""; results = []; goHome()
                                } label: {
                                    HStack {
                                        Text(p.name).font(.system(size: 16, weight: .semibold)).foregroundStyle(t.ink)
                                            .multilineTextAlignment(.leading)
                                        Spacer()
                                        Image(systemName: "plus").foregroundStyle(Color(hex: 0xFF4A2B))
                                    }
                                    .padding(.vertical, 12).padding(.horizontal, 14)
                                }
                                .buttonStyle(PressStyle())
                                if p.id != results.last?.id { Divider().overlay(t.sub.opacity(0.3)) }
                            }
                        }
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(t.panel))
                    } else {
                        ForEach(model.places) { p in row(p, t) }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 10)
            }
            .scrollDismissesKeyboard(.interactively)
        }
    }

    private func row(_ p: Place, _ t: Theme) -> some View {
        let f = model.forecasts[p.id]
        return Button {
            model.select(p); goHome()
        } label: {
            HStack(alignment: .center) {
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(p.name.components(separatedBy: ",").first ?? p.name)
                            .font(.system(size: 20, weight: .bold))
                        if p.isCurrentLocation { Image(systemName: "location.fill").font(.system(size: 11)) }
                    }
                    Text(f.map { Sky(code: $0.now.code).title(isDay: $0.now.isDay) + (($0.days.first).map { " · \(Int($0.hi.rounded()))° \(Int($0.lo.rounded()))°" } ?? "") } ?? "Loading…")
                        .font(.system(size: 13, weight: .medium)).foregroundStyle(t.sub)
                }
                Spacer()
                Text(f.map { "\(Int($0.now.temp.rounded()))°" } ?? "–")
                    .font(.system(size: 52, weight: .black).width(.compressed))
            }
            .foregroundStyle(t.ink)
            .padding(16)
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(t.panel))
            .overlay {
                if p.id == model.selectedID {
                    RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Color(hex: 0xFF4A2B), lineWidth: 2)
                }
            }
        }
        .buttonStyle(PressStyle())
        .contextMenu {
            if model.places.count > 1 {
                Button(role: .destructive) { model.remove(p) } label: { Label("Remove", systemImage: "trash") }
            }
        }
    }
}

struct SettingsView: View {
    @Environment(AppModel.self) private var model

    private var theme: Theme {
        if let f = model.forecast { return Theme.make(sky: Sky(code: f.now.code), isDay: f.now.isDay) }
        return Theme.make(sky: .clear, isDay: true)
    }

    var body: some View {
        let t = theme
        @Bindable var m = model
        ZStack {
            LinearGradient(colors: [t.top, t.bottom], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            VStack(alignment: .leading, spacing: 18) {
                Text("Settings")
                    .font(.system(size: 64, weight: .black).width(.compressed))
                    .foregroundStyle(t.ink)

                VStack(alignment: .leading, spacing: 10) {
                    Text("Temperature").font(.system(size: 13, weight: .bold)).foregroundStyle(t.sub)
                    HStack(spacing: 10) {
                        unitButton("Fahrenheit °F", on: model.fahrenheit, t) { model.fahrenheit = true }
                        unitButton("Celsius °C", on: !model.fahrenheit, t) { model.fahrenheit = false }
                    }
                    Text("Wind & rain").font(.system(size: 13, weight: .bold)).foregroundStyle(t.sub).padding(.top, 6)
                    HStack(spacing: 10) {
                        unitButton("mph · in", on: model.imperial, t) { model.imperial = true }
                        unitButton("km/h · mm", on: !model.imperial, t) { model.imperial = false }
                    }
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("About").font(.system(size: 13, weight: .bold)).foregroundStyle(t.sub)
                    Text("Forecasts by Open-Meteo.com. Your location is only used to find the weather where you are.")
                        .font(.system(size: 14, weight: .medium)).foregroundStyle(t.ink.opacity(0.8))
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(t.panel))

                Spacer()
            }
            .padding(.horizontal, 20)
            .padding(.top, 10)
        }
    }

    private func unitButton(_ title: String, on: Bool, _ t: Theme, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(on ? (t.dark ? Color.black : Color.white) : t.ink)
                .frame(maxWidth: .infinity).frame(height: 48)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(on ? (t.dark ? Color.white : Color(hex: 0x16171A)) : t.panel))
        }
        .buttonStyle(PressStyle())
        .sensoryFeedback(.selection, trigger: on)
    }
}
