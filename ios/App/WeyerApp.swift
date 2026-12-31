import SwiftUI
import UserNotifications
import WeyerKit

/// Weyer für iPhone und iPad: zeigt die Inhalte von weyer-eifel.de. Gleicher Umfang wie die Android-App,
/// ohne eigene Aktualisierung (die übernimmt der App Store).
@main
@MainActor
struct WeyerApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    private let nav = Nav.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(nav)
                .tint(Color.wPrimary)
                .task {
                    await Store.shared.refreshPlaces()
                    await WasteReminders.refresh()
                    PushNews.refresh()
                }
        }
    }
}

/// Nimmt das Antippen einer Erinnerung oder Mitteilung entgegen und öffnet die Seite dazu; reicht die Gerätekennung für Mitteilungen weiter.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let info = response.notification.request.content.userInfo
        let pushed = info["aps"] != nil                      // von Apple zugestellt: eine neue Meldung
        let link = pushed ? Push.link(info) : info[Reminders.link] as? String
        await MainActor.run {
            if let link, !link.isEmpty { Nav.shared.link(link) } else { Nav.shared.home(pushed ? .news : .dates) }
        }
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        let token = Push.token(deviceToken)
        Task { @MainActor in await PushNews.arrived(token) }
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
        // Ohne Netz oder ohne Berechtigung im Bau: Der nächste Start versucht es wieder
    }
}
