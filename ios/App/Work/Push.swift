import UIKit
import UserNotifications
import WeyerKit

/// Mitteilungen über neue Meldungen: Das Gerät meldet seine Kennung dem eigenen Dienst (api.eifel.cloud), zugestellt wird über Apple.
@MainActor
enum PushNews {
    private static let wanted = "push-an"
    private static let token = "push-kennung"
    private static let reported = "push-gemeldet"
    private static var prefs: UserDefaults { .standard }

    static var on: Bool { prefs.bool(forKey: wanted) }

    /// Einschalten: fragt beim ersten Mal nach der Erlaubnis; false, wenn sie fehlt. Die Kennung kommt danach über `arrived`.
    static func enable() async -> Bool {
        guard (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) == true else { return false }
        prefs.set(true, forKey: wanted)
        UIApplication.shared.registerForRemoteNotifications()
        return true
    }

    static func disable() async {
        prefs.set(false, forKey: wanted)
        UIApplication.shared.unregisterForRemoteNotifications()
        if let old = prefs.string(forKey: token) { _ = await send(old, on: false) }
        prefs.removeObject(forKey: token)
        prefs.set(false, forKey: reported)
    }

    /// Beim Start: Die Kennung kann sich ändern, und eine Meldung ohne Netz wird nachgeholt.
    static func refresh() {
        if on { UIApplication.shared.registerForRemoteNotifications() }
    }

    /// Apple hat die Kennung geliefert: dem Dienst melden, eine frühere dort löschen.
    static func arrived(_ new: String) async {
        guard on else { return }
        let old = prefs.string(forKey: token)
        if old == new && prefs.bool(forKey: reported) { return }
        if let old, old != new { _ = await send(old, on: false) }
        prefs.set(new, forKey: token)
        prefs.set(await send(new, on: true), forKey: reported)
    }

    private static func send(_ token: String, on: Bool) async -> Bool {
        guard let url = URL(string: Site.push) else { return false }
        var request = URLRequest(url: url, timeoutInterval: 20)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("WeyerApp/\(Store.version) (iOS)", forHTTPHeaderField: "User-Agent")
        request.httpBody = Push.message(token: token, on: on)
        guard let (_, response) = try? await URLSession.shared.data(for: request) else { return false }
        return (response as? HTTPURLResponse)?.statusCode == 200
    }
}
