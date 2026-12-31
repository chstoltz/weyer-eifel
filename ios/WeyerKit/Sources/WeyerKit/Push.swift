import Foundation

/// Mitteilungen über neue Meldungen: was der eigene Dienst (`Site.push`) zum An- und Abmelden bekommt.
/// Zugestellt wird über Apple; der Dienst speichert dafür nur die Gerätekennung.
public enum Push {
    /// Name dieser App und der Kanal beim Versender.
    public static let app = "weyer"
    public static let channel = "meldungen"

    /// Gerätekennung von Apple als Hex-Text.
    public static func token(_ data: Data) -> String {
        data.map { ($0 < 16 ? "0" : "") + String($0, radix: 16) }.joined()
    }

    /// Anfrage zum An- oder Abmelden (JSON).
    public static func message(token: String, on: Bool) -> Data {
        var fields: [String: Any] = ["app": app, "adresse": token]
        if on {
            fields["kanal"] = channel
            fields["art"] = "apns"
        } else {
            fields["an"] = false
        }
        return (try? JSONSerialization.data(withJSONObject: fields, options: [.sortedKeys])) ?? Data()
    }

    /// Seite, die eine angetippte Mitteilung öffnen soll (Feld `url`); nur Seiten des Ortes.
    public static func link(_ info: [AnyHashable: Any]) -> String? {
        guard let url = info["url"] as? String, let full = Site.absolute(url), Site.isOwn(full) else { return nil }
        return full
    }
}
