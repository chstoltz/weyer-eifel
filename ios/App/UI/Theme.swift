import SwiftUI
import WeyerKit

/// Farben des Ortswappens: Blau und Rot auf Weiß, in den Flächen als Pastelltöne. Dieselben Werte wie in der Android-App.
struct Shade {
    let light: UInt32, dark: UInt32

    func hex(_ scheme: ColorScheme) -> String { String(format: "#%06X", scheme == .dark ? dark : light) }

    var color: Color {
        Color(UIColor { traits in
            let v = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat((v >> 16) & 0xFF) / 255, green: CGFloat((v >> 8) & 0xFF) / 255, blue: CGFloat(v & 0xFF) / 255, alpha: 1)
        })
    }
}

enum Theme {
    static let primary = Shade(light: 0x0A4190, dark: 0xABC7FF)
    static let primaryContainer = Shade(light: 0xDCE6F7, dark: 0x1B3F7A)
    static let onPrimaryContainer = Shade(light: 0x05234F, dark: 0xDCE6F7)
    static let secondaryContainer = Shade(light: 0xE3E9F4, dark: 0x3A475C)
    static let accent = Shade(light: 0xB22222, dark: 0xFFB3AC)
    static let surface = Shade(light: 0xFCFCFF, dark: 0x111318)
    static let onSurface = Shade(light: 0x1A1C20, dark: 0xE2E3EA)
    static let onSurfaceVariant = Shade(light: 0x444A57, dark: 0xC1C7D5)
    static let card = Shade(light: 0xF0F3FA, dark: 0x1D2027)
    static let line = Shade(light: 0xD0D6E3, dark: 0x414856)

    // Karte
    static let land = Shade(light: 0xF2F4E8, dark: 0x1B2018)
    static let forest = Shade(light: 0xC9DFB6, dark: 0x24341F)
    static let water = Shade(light: 0xA9CDEE, dark: 0x27425C)
    static let house = Shade(light: 0xD5CEC4, dark: 0x3A3A36)
    static let road = Shade(light: 0xFFFFFF, dark: 0x5A5F56)
    static let mainRoad = Shade(light: 0xF7D774, dark: 0x8A7A45)
    static let casing = Shade(light: 0xB9BDB0, dark: 0x11140F)
    static let track = Shade(light: 0xA08C6C, dark: 0x6E6552)
    static let mapLabel = Shade(light: 0x3A4036, dark: 0xD5D9CF)

    /// Farben der App für Seiten, die im Leser gezeigt werden.
    static func page(_ scheme: ColorScheme) -> PageColors {
        PageColors(text: onSurface.hex(scheme), background: surface.hex(scheme), link: primary.hex(scheme), line: line.hex(scheme), card: card.hex(scheme))
    }
}

extension Color {
    static let wPrimary = Theme.primary.color
    static let wPrimaryContainer = Theme.primaryContainer.color
    static let wOnPrimaryContainer = Theme.onPrimaryContainer.color
    static let wSecondaryContainer = Theme.secondaryContainer.color
    static let wAccent = Theme.accent.color
    static let wSurface = Theme.surface.color
    static let wOnSurface = Theme.onSurface.color
    static let wMuted = Theme.onSurfaceVariant.color
    static let wCard = Theme.card.color
    static let wLine = Theme.line.color
}

extension Kind {
    var color: Color {
        switch self {
        case .station: return .wPrimary
        case .stand: return .wAccent
        case .bench: return Color(red: 0x8D / 255.0, green: 0x5A / 255.0, blue: 0x2B / 255.0)
        case .rest: return Color(red: 0x2E / 255.0, green: 0x7D / 255.0, blue: 0x32 / 255.0)
        case .view: return Color(red: 0x6A / 255.0, green: 0x4F / 255.0, blue: 0xB3 / 255.0)
        case .parking: return Color(red: 0x54 / 255.0, green: 0x6E / 255.0, blue: 0x7A / 255.0)
        case .sight: return .wAccent
        case .stop: return Color(red: 0, green: 0x79 / 255.0, blue: 0x6B / 255.0)
        }
    }
}
