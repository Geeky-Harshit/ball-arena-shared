import Foundation
import Observation

/// The app's dependencies, created once at launch. Screens read it from the environment.
/// Swap an implementation here (for example, a backend-backed repository) without touching screens.
@Observable
final class AppContainer {
    let homeRepository: any HomeRepository
    let settingsRepository: any SettingsRepository
    let notificationsRepository: any NotificationsRepository

    init(
        homeRepository: any HomeRepository,
        settingsRepository: any SettingsRepository,
        notificationsRepository: any NotificationsRepository
    ) {
        self.homeRepository = homeRepository
        self.settingsRepository = settingsRepository
        self.notificationsRepository = notificationsRepository
    }

    static func live() -> AppContainer {
        let notifications = UserDefaultsNotificationsRepository(defaults: .standard)
        notifications.scheduler = SystemNotificationScheduler.shared
        return AppContainer(
            homeRepository: LiveHomeRepository(),
            settingsRepository: UserDefaultsSettingsRepository(defaults: .standard),
            notificationsRepository: notifications
        )
    }

    /// In-memory dependencies, for previews and tests.
    static func preview() -> AppContainer {
        AppContainer(
            homeRepository: InMemoryHomeRepository(),
            settingsRepository: InMemorySettingsRepository(),
            notificationsRepository: InMemoryNotificationsRepository()
        )
    }
}
