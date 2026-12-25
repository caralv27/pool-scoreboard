import SwiftUI
import AppTemplate

@main
struct TemplateApp: App {
    init() {
        print("Pool scoreboard Kotlin framework: \(KotlinFrameworkBuild.fingerprint)")
        MainViewControllerKt.startIos()
    }

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .onOpenURL { MainViewControllerKt.handleDeepLink(url: $0.absoluteString) }
                .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
                    if let url = activity.webpageURL {
                        MainViewControllerKt.handleDeepLink(url: url.absoluteString)
                    }
                }
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
