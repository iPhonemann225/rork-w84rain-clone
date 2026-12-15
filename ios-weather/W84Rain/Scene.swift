import SwiftUI

struct Theme {
    var top: Color
    var bottom: Color
    var ink: Color
    var sub: Color
    var panel: Color
    var dark: Bool

    static func make(sky: Sky, isDay: Bool) -> Theme {
        if !isDay {
            return Theme(top: Color(hex: 0x1B1D22), bottom: Color(hex: 0x0C0D10),
                         ink: .white, sub: Color.white.opacity(0.55),
                         panel: Color.white.opacity(0.08), dark: true)
        }
        switch sky {
        case .clear, .partly:
            return Theme(top: Color(hex: 0xF7F2EA), bottom: Color(hex: 0xEFE7DC),
                         ink: Color(hex: 0x16171A), sub: Color(hex: 0x16171A).opacity(0.5),
                         panel: Color.black.opacity(0.06), dark: false)
        case .fog:
            return Theme(top: Color(hex: 0xE4E6E8), bottom: Color(hex: 0xD3D6DA),
                         ink: Color(hex: 0x16171A), sub: Color(hex: 0x16171A).opacity(0.5),
                         panel: Color.black.opacity(0.06), dark: false)
        default:
            return Theme(top: Color(hex: 0xC5CCD4), bottom: Color(hex: 0xA9B2BD),
                         ink: Color(hex: 0x14161A), sub: Color(hex: 0x14161A).opacity(0.55),
                         panel: Color.white.opacity(0.28), dark: false)
        }
    }
}

extension Color {
    init(hex: UInt32, opacity: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255,
                  blue: Double(hex & 0xFF) / 255, opacity: opacity)
    }
}

struct SceneBackground: View {
    var sky: Sky
    var isDay: Bool
    @State private var drift = false

    var body: some View {
        let theme = Theme.make(sky: sky, isDay: isDay)
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            ZStack {
                LinearGradient(colors: [theme.top, theme.bottom], startPoint: .top, endPoint: .bottom)

                disc(w: w)
                    .position(x: w * 0.82, y: h * 0.27)
                    .offset(y: drift ? -8 : 8)

                if sky.isOvercast || sky == .partly {
                    clouds(w: w, h: h)
                }
                if sky == .rain || sky == .storm {
                    Precip(snow: false, tint: theme.dark ? .white : Color(hex: 0x3A4452))
                }
                if sky == .snow {
                    Precip(snow: true, tint: .white)
                }
                if sky == .storm {
                    Color.white.opacity(0.0)
                }
            }
            .frame(width: w, height: h)
            .clipped()
        }
        .ignoresSafeArea()
        .onAppear {
            withAnimation(.easeInOut(duration: 7).repeatForever(autoreverses: true)) { drift = true }
        }
        .animation(.easeInOut(duration: 0.8), value: sky)
        .animation(.easeInOut(duration: 0.8), value: isDay)
    }

    @ViewBuilder
    private func disc(w: CGFloat) -> some View {
        let size = w * 0.95
        if isDay {
            let muted = sky.isOvercast
            Circle()
                .fill(RadialGradient(colors: muted
                                     ? [Color(hex: 0xE9EDF1), Color(hex: 0xB4BDC8)]
                                     : [Color(hex: 0xFFC25E), Color(hex: 0xF2762C), Color(hex: 0xE0451F)],
                                     center: .init(x: 0.35, y: 0.25), startRadius: 4, endRadius: size * 0.7))
                .frame(width: size, height: size)
                .shadow(color: muted ? .clear : Color(hex: 0xF2762C, opacity: 0.35), radius: 60)
        } else {
            Circle()
                .fill(RadialGradient(colors: [Color(hex: 0xF1F1F4), Color(hex: 0xB9BAC2), Color(hex: 0x74757E)],
                                     center: .init(x: 0.3, y: 0.25), startRadius: 4, endRadius: size * 0.55))
                .frame(width: size * 0.62, height: size * 0.62)
                .shadow(color: Color.white.opacity(0.18), radius: 50)
        }
    }

    private func clouds(w: CGFloat, h: CGFloat) -> some View {
        let dense = sky.isOvercast
        let base: Color = isDay ? .white : Color(hex: 0x5A5F6B)
        let shade: Color = isDay ? Color(hex: 0x8D98A6) : Color(hex: 0x2B2F37)
        return ZStack {
            cloud(w: w * 1.1, base: shade, opacity: dense ? 0.85 : 0.0).offset(x: w * 0.25, y: h * 0.12)
            cloud(w: w * 0.9, base: base, opacity: dense ? 0.75 : 0.7).offset(x: -w * 0.1 + (drift ? 14 : -14), y: h * 0.2)
            cloud(w: w * 1.0, base: base, opacity: dense ? 0.65 : 0.55).offset(x: w * 0.3 + (drift ? -18 : 18), y: h * 0.33)
        }
    }

    private func cloud(w: CGFloat, base: Color, opacity: Double) -> some View {
        ZStack {
            Ellipse().frame(width: w * 0.7, height: w * 0.28).offset(x: -w * 0.12, y: w * 0.04)
            Ellipse().frame(width: w * 0.55, height: w * 0.32).offset(x: w * 0.14, y: -w * 0.02)
            Ellipse().frame(width: w * 0.8, height: w * 0.2).offset(y: w * 0.1)
        }
        .foregroundStyle(base)
        .opacity(opacity)
        .blur(radius: 22)
    }
}

struct Precip: View {
    var snow: Bool
    var tint: Color

    var body: some View {
        TimelineView(.animation) { ctx in
            Canvas { gc, size in
                let t = ctx.date.timeIntervalSinceReferenceDate
                let n = snow ? 70 : 90
                for i in 0..<n {
                    let seed = Double(i) * 12.9898
                    let rx = (sin(seed) * 43758.5453).truncatingRemainder(dividingBy: 1)
                    let ry = (sin(seed * 1.7) * 24634.6345).truncatingRemainder(dividingBy: 1)
                    let x0 = abs(rx) * size.width
                    let speed = snow ? 0.08 + abs(ry) * 0.06 : 0.6 + abs(ry) * 0.5
                    let p = (t * speed + abs(ry)).truncatingRemainder(dividingBy: 1)
                    let y = p * (size.height + 40) - 20
                    if snow {
                        let x = x0 + sin(t + seed) * 14
                        gc.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 4, height: 4)), with: .color(tint.opacity(0.8)))
                    } else {
                        let x = x0 + p * 40
                        var path = Path()
                        path.move(to: CGPoint(x: x, y: y))
                        path.addLine(to: CGPoint(x: x + 3, y: y + 16))
                        gc.stroke(path, with: .color(tint.opacity(0.35)), lineWidth: 1.2)
                    }
                }
            }
        }
        .allowsHitTesting(false)
    }
}
