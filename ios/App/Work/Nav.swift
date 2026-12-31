import SwiftUI
import WeyerKit

/// Was über einem der vier Reiter geöffnet sein kann.
enum Screen: Hashable {
    case reader(String)
    case picture(String)
    case map(Layer, focus: String?)
    case trail
    case market
    case pickups
    case guide(String)
    case hikes
    case clubs
    case about
    case section(String, [MenuItem])
}

enum MainTab: String, Hashable, CaseIterable {
    case news, dates, discover, service

    var label: String {
        switch self {
        case .news: return "Aktuelles"
        case .dates: return "Termine"
        case .discover: return "Entdecken"
        case .service: return "Service"
        }
    }

    var icon: String {
        switch self {
        case .news: return "newspaper"
        case .dates: return "calendar"
        case .discover: return "safari"
        case .service: return "info.circle"
        }
    }
}

/// Wohin es geht: je Reiter ein Stapel geöffneter Ansichten und die Entscheidung, was mit einem Verweis geschieht.
@MainActor @Observable
final class Nav {
    static let shared = Nav()

    var tab: MainTab = .news
    var paths: [MainTab: [Screen]] = [:]
    /// Fremde Adresse, für die gerade gefragt wird, ob sie im Browser geöffnet werden soll.
    var ask: String?
    /// Text eines QR-Codes, der kein Verweis ist.
    var note: String?
    /// Kurzer Hinweis am unteren Rand.
    var toast: String?
    var scanning = false
    /// Art, auf die die Terminliste gerade eingeschränkt ist; leer zeigt alle.
    var category = ""

    func open(_ screen: Screen) {
        if paths[tab]?.last != screen { paths[tab, default: []].append(screen) }
    }

    /// Zurück zur ersten Ansicht eines Reiters.
    func home(_ tab: MainTab) {
        paths[tab] = []
        self.tab = tab
    }

    /// Verweis aus einer Seite, einer Meldung oder einem QR-Code. Eigene Seiten bleiben in der App, alles Fremde erst nach Rückfrage.
    func link(_ url: String) {
        switch Site.action(url) {
        case .ask(let target): ask = target
        case .ignore: break
        case .mail(let target): outside(target, missing: "Auf diesem Gerät ist keine E-Mail-App eingerichtet.")
        case .phone(let target): outside(target, missing: "Dieses Gerät kann nicht telefonieren.")
        case .picture(let target): open(.picture(target))
        case .document(let target): outside(target)
        case .home: home(.news)
        case .dates: home(.dates)
        case .reader(let target): open(.reader(target))
        }
    }

    func scanned(_ text: String) {
        scanning = false
        switch ScanTarget.of(text) {
        case .home: open(.trail)                 // Diesen Code tragen die Tafeln des Geschichtspfads
        case .own(let url): link(url)
        case .foreign(let url): ask = url
        case .text(let text): note = text
        }
    }

    /// Etwas außerhalb der App öffnen (Browser, Telefon, Karten-App); sagt Bescheid, wenn das nicht geht.
    func outside(_ address: String, missing: String = "Das lässt sich auf diesem Gerät nicht öffnen.") {
        guard let url = URL(string: address) else { toast = missing; return }
        UIApplication.shared.open(url) { [weak self] done in
            if !done { Task { @MainActor in self?.toast = missing } }
        }
    }
}
