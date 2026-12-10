import Shared
import SwiftUI
import UIKit

/// Registers the background prefetch task before launch finishes (BGTaskScheduler requires it).
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        BgTaskPrefetchSchedulerKt.registerBackgroundFetch()
        return true
    }
}

/// The iOS shell around the shared Compose app (`MainViewController()` in `:shared`).
@main
struct IOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .onOpenURL { url in
                    _ = IosApp.shared.openUrl(url: url.absoluteString)
                }
        }
    }
}

/// Hosts the Compose UI full-screen; Compose applies the safe-area insets itself.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosAppKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
