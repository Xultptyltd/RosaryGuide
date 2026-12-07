import Foundation
import Observation
import UserNotifications

/// Holds a feast-day notification tap until the Feasts tab can open the info page.
/// The `UNUserNotificationCenter` delegate is installed at launch so a cold start
/// from a notification is not missed, even before Home or the tab bar has appeared.
@Observable
final class NotificationDeepLink: NSObject, UNUserNotificationCenterDelegate, @unchecked Sendable {
    static let shared = NotificationDeepLink()

    /// Set when the user taps a feast-day notification; cleared once FeastsView opens the page.
    var pending: NotificationRoute?

    func install() {
        UNUserNotificationCenter.current().delegate = self
    }

    func handle(userInfo: [AnyHashable: Any]) {
        pending = NotificationRoute.from(userInfo: userInfo)
    }

    func clear() {
        pending = nil
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        handle(userInfo: response.notification.request.content.userInfo)
        completionHandler()
    }
}
