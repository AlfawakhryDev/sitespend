import SwiftUI

/// Brand palette shared with the web app: blueprint slate, concrete paper, safety yellow for attention only.
enum Theme {
    static let ink = Color(red: 0x1B / 255, green: 0x24 / 255, blue: 0x30 / 255)
    static let steel = Color(red: 0x3A / 255, green: 0x5A / 255, blue: 0x78 / 255)
    static let steelSoft = Color(red: 0xB7 / 255, green: 0xC6 / 255, blue: 0xD4 / 255)
    static let safety = Color(red: 0xF2 / 255, green: 0xB7 / 255, blue: 0x05 / 255)
    static let ok = Color(red: 0x2F / 255, green: 0x7D / 255, blue: 0x4F / 255)
    static let danger = Color(red: 0xB4 / 255, green: 0x23 / 255, blue: 0x18 / 255)
    static let paper = Color(uiColor: .systemGroupedBackground)

    static func riskColor(_ risk: Risk) -> Color {
        switch risk {
        case .ok: ok
        case .watch: safety
        case .high, .over: danger
        }
    }
}

extension Font {
    /// Wide display type for screen titles and headline numbers, echoing the web app's Archivo.
    static func display(_ size: CGFloat) -> Font {
        .system(size: size, weight: .semibold).width(.expanded)
    }
}

struct PrimaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.body.weight(.semibold))
            .frame(maxWidth: .infinity)
            .padding(.vertical, 13)
            .background(Theme.safety.opacity(configuration.isPressed ? 0.8 : 1))
            .foregroundStyle(Theme.ink)
            .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}
