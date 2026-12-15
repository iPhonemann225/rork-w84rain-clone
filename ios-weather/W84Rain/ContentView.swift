import SwiftUI

enum Tab: CaseIterable {
    case weather, places, settings
    var title: String { self == .weather ? "W84Rain" : self == .places ? "Places" : "Settings" }
    var symbol: String { self == .weather ? "cloud.sun.fill" : self == .places ? "mappin" : "gearshape.fill" }
}

struct ContentView: View {
    @State private var model = AppModel()
    @State private var tab: Tab = .weather
    @Environment(\.scenePhase) private var phase

    private var theme: Theme {
        if let f = model.forecast { return Theme.make(sky: Sky(code: f.now.code), isDay: f.now.isDay) }
        return Theme.make(sky: .clear, isDay: true)
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            Group {
                switch tab {
                case .weather: W84RainView()
                case .places: PlacesView(goHome: { withAnimation(.snappy) { tab = .weather } })
                case .settings: SettingsView()
                }
            }
            .safeAreaInset(edge: .bottom) { Color.clear.frame(height: 62) }

            tabBar
        }
        .environment(model)
        .preferredColorScheme(theme.dark ? .dark : .light)
        .onChange(of: phase) { _, p in
            if p == .active {
                model.requestLocation()
                Task { await model.refreshAll() }
            }
        }
    }

    private var tabBar: some View {
        HStack {
            ForEach(Tab.allCases, id: \.self) { t in
                Button {
                    withAnimation(.snappy(duration: 0.25)) { tab = t }
                } label: {
                    VStack(spacing: 3) {
                        Image(systemName: t.symbol).font(.system(size: 19))
                        Text(t.title).font(.system(size: 10, weight: .bold))
                    }
                    .foregroundStyle(tab == t ? Color(hex: 0xFF4A2B) : theme.ink.opacity(0.75))
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
            }
        }
        .padding(.top, 8)
        .padding(.bottom, 2)
        .background(.ultraThinMaterial.opacity(0.0))
        .sensoryFeedback(.selection, trigger: tab)
    }
}

#Preview { ContentView() }
