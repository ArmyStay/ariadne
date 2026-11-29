import Ariadne
import UIKit

@main
@MainActor
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?
    private var media: IphoneMedia?

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        let media = IphoneMedia()
        self.media = media // retain platform delegates for the life of the app
        let controller = MainViewControllerKt.MainViewController(media: media.bridge)
        media.host = controller
        let window = UIWindow(frame: UIScreen.main.bounds)
        window.rootViewController = controller
        window.makeKeyAndVisible()
        self.window = window
        if let url = options?[.url] as? URL { _ = media.handleURL(url) }
        return true
    }

    func application(_ app: UIApplication, open url: URL,
                     options: [UIApplication.OpenURLOptionsKey: Any] = [:]) -> Bool {
        media?.handleURL(url) ?? false
    }
}
