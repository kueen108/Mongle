import ActivityKit
import MongleKit
import SwiftUI
import WidgetKit

@main
struct MongleApp: App {
    @State private var mongle = Mongle(island: LiveIsland())

    var body: some Scene {
        WindowGroup {
            Screen(mongle: mongle)
                .ignoresSafeArea()
                // 라이브 액티비티의 "집으로 보내기".
                .onOpenURL { if $0.host == "home" { mongle.callHome() } }
        }
    }
}

private struct Screen: UIViewControllerRepresentable {
    let mongle: Mongle
    func makeUIViewController(context: Context) -> UIViewController { mongle.screen() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

private final class LiveIsland: Island {
    func follow() {
        guard ActivityAuthorizationInfo().areActivitiesEnabled, let out = Glance.read()?.out else { return }
        let state = OutAttributes.ContentState(line: out.lines[0], loves: 0, glad: false)
        do {
            _ = try Activity.request(attributes: OutAttributes(since: .now, name: out.name, pet: out.pet, home: out.home), content: .init(state: state, staleDate: nil))
        } catch {
            NSLog("라이브 액티비티를 띄우지 못함: \(error)")
        }
    }

    func comeHome() {
        Task { for a in Activity<OutAttributes>.activities { await a.end(nil, dismissalPolicy: .immediate) } }
    }

    func refresh() { WidgetCenter.shared.reloadAllTimelines() }
}
