import ActivityKit
import AppIntents
import SwiftUI

/// Kotlin 쪽 Glances.kt가 함께 쓰는 폴더에 적어 둔 그림과 말.
struct Glance: Decodable {
    struct Page: Decodable { let at: Double; let line: String; let image: String; let wall: [Int] }
    struct Out: Decodable { let name: String; let lines: [String]; let loves: [String]; let pet: String; let home: String; let asleep: Bool }
    let pages: [Page]
    let out: Out?

    static let folder = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: "group.com.kokomasoft.mongle")?.appendingPathComponent("glance")

    static func read() -> Glance? {
        guard let url = folder?.appendingPathComponent("glance.json"), let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(Glance.self, from: data)
    }

    static func image(_ name: String, scale: CGFloat) -> UIImage? {
        guard let url = folder?.appendingPathComponent(name), let data = try? Data(contentsOf: url) else { return nil }
        return UIImage(data: data, scale: scale)
    }
}

/// 마실 나온 펫의 라이브 액티비티. 말은 앱이 고른 언어로 미리 적혀 있다.
struct OutAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        var line: String
        /// 쓰다듬은 횟수. 0이면 아직.
        var loves: Int
        var glad: Bool
    }
    let since: Date
    let name: String
    let pet: String
    let home: String
}

/// 잠금 화면이나 다이내믹 아일랜드에서 쓰다듬는다. 앱을 열지 않고 표정과 말만 바꾼다.
struct StrokeIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Pet"
    static let isDiscoverable = false

    func perform() async throws -> some IntentResult {
        guard let out = Glance.read()?.out else { return .result() }
        for a in Activity<OutAttributes>.activities {
            let n = a.content.state.loves + 1
            let words = out.asleep ? out.lines : out.loves
            await a.update(ActivityContent(state: .init(line: words[n % words.count], loves: n, glad: true), staleDate: nil))
        }
        return .result()
    }
}
