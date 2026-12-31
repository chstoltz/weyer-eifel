import SwiftUI
import UserNotifications
import WeyerKit

/// Weyer für iPhone und iPad: zeigt die Inhalte von weyer-eifel.de. Gleicher Umfang wie die Android-App,
/// ohne Push und ohne eigene Aktualisierung (die übernimmt der App Store).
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
                }
        }
    }
}

/// Nimmt das Antippen einer Erinnerung entgegen und öffnet den Termin.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let link = response.notification.request.content.userInfo[Reminders.link] as? String
        await MainActor.run {
            if let link, !link.isEmpty { Nav.shared.link(link) } else { Nav.shared.home(.dates) }
        }
    }
}
