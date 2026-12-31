import ActivityKit
import AppIntents
import SwiftUI
import WidgetKit

@main
struct MongleWidgets: WidgetBundle {
    var body: some Widget { PetWidget(); OutActivity() }
}

private extension Color {
    init(hex: Int) { self.init(red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255) }
    static let ink = Color(hex: 0x4A3230)
    static let berry = Color(hex: 0xE77B8E)
}

// MARK: - 홈 화면 위젯

struct PetEntry: TimelineEntry { let date: Date; let page: Glance.Page? }

struct PetTimeline: TimelineProvider {
    func placeholder(in context: Context) -> PetEntry { PetEntry(date: .now, page: Glance.read()?.pages.first) }
    func getSnapshot(in context: Context, completion: @escaping (PetEntry) -> Void) { completion(placeholder(in: context)) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<PetEntry>) -> Void) {
        let pages = Glance.read()?.pages ?? []
        let entries = pages.map { PetEntry(date: Date(timeIntervalSince1970: $0.at / 1000), page: $0) }
        completion(Timeline(entries: entries.isEmpty ? [PetEntry(date: .now, page: nil)] : entries, policy: .never))
    }
}

struct PetWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "pet", provider: PetTimeline()) { PetView(entry: $0) }
            .configurationDisplayName("Mongle")
            .supportedFamilies([.systemSmall, .systemMedium])
            .contentMarginsDisabled()
    }
}

private struct PetView: View {
    let entry: PetEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let wall = entry.page?.wall ?? [0xFFE9DD, 0xFFD2C4]
        Group {
            if family == .systemMedium {
                HStack(spacing: 4) { pet.padding(.top, 10); bubble.frame(maxWidth: .infinity) }.padding(.horizontal, 16)
            } else {
                VStack(spacing: 2) { bubble; pet }.padding(.top, 12).padding(.horizontal, 8)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .containerBackground(for: .widget) { LinearGradient(colors: wall.map(Color.init(hex:)), startPoint: .top, endPoint: .bottom) }
    }

    @ViewBuilder private var pet: some View {
        if let page = entry.page, let image = Glance.image(page.image, scale: 3) { Image(uiImage: image).resizable().scaledToFit().accessibilityHidden(true) }
        else { Text("🥚").font(.system(size: 54)).frame(maxHeight: .infinity) }
    }

    @ViewBuilder private var bubble: some View {
        if let line = entry.page?.line {
            Text(line).font(.system(size: family == .systemMedium ? 17 : 13, weight: .bold, design: .rounded)).foregroundStyle(Color.ink)
                .lineLimit(family == .systemMedium ? 3 : 1).minimumScaleFactor(0.7).multilineTextAlignment(.center)
                .padding(.horizontal, 12).padding(.vertical, 6).background(.white.opacity(0.92), in: RoundedRectangle(cornerRadius: 16))
        }
    }
}

// MARK: - 마실 (잠금 화면과 다이내믹 아일랜드)

private struct Face: View {
    let glad: Bool
    let side: CGFloat
    var body: some View {
        if let image = Glance.image("out_\(glad ? 1 : 0)_face.png", scale: 3) { Image(uiImage: image).resizable().scaledToFit().frame(width: side, height: side) }
        else { Image(systemName: "pawprint.fill").foregroundStyle(Color.berry) }
    }
}

private struct Whole: View {
    let glad: Bool
    let width: CGFloat
    let height: CGFloat
    var body: some View {
        if let image = Glance.image("out_\(glad ? 1 : 0).png", scale: 3) { Image(uiImage: image).resizable().scaledToFit().frame(width: width, height: height) }
    }
}

private struct Buttons: View {
    let context: ActivityViewContext<OutAttributes>
    var body: some View {
        HStack(spacing: 8) {
            Button(intent: StrokeIntent()) { label(context.attributes.pet, "heart.fill", .white) }
                .background(Color.berry, in: Capsule())
            Link(destination: URL(string: "mongle://home")!) { label(context.attributes.home, "house.fill", .ink) }
                .background(Color(hex: 0xFFF4EA), in: Capsule())
        }.buttonStyle(.plain)
    }

    private func label(_ text: String, _ symbol: String, _ color: Color) -> some View {
        Label(text, systemImage: symbol).font(.system(size: 13, weight: .bold, design: .rounded)).lineLimit(1).minimumScaleFactor(0.6)
            .foregroundStyle(color).padding(.horizontal, 10).frame(maxWidth: .infinity, minHeight: 32)
    }
}

private struct Since: View {
    let date: Date
    var body: some View {
        Text(timerInterval: date...date.addingTimeInterval(8 * 3600), countsDown: false).monospacedDigit().font(.system(size: 13, weight: .semibold, design: .rounded))
    }
}

struct OutActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: OutAttributes.self) { context in
            HStack(spacing: 10) {
                Whole(glad: context.state.glad, width: 104, height: 92)
                VStack(alignment: .leading, spacing: 8) {
                    HStack { Text(context.attributes.name).font(.system(size: 14, weight: .bold, design: .rounded)); Spacer(); Since(date: context.attributes.since).multilineTextAlignment(.trailing).frame(maxWidth: 70) }
                    Text(context.state.line).font(.system(size: 17, weight: .bold, design: .rounded)).lineLimit(2).minimumScaleFactor(0.7).contentTransition(.opacity)
                    Buttons(context: context)
                }.foregroundStyle(Color.ink)
            }
            .padding(14)
            .background(LinearGradient(colors: [Color(hex: 0xAEE0FF), Color(hex: 0xE4F6FF), Color(hex: 0xFFF6EA)], startPoint: .top, endPoint: .bottom))
            .activityBackgroundTint(Color(hex: 0xFFF6EA))
            .activitySystemActionForegroundColor(.ink)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) { Whole(glad: context.state.glad, width: 84, height: 66).padding(.leading, 4) }
                DynamicIslandExpandedRegion(.trailing) { Since(date: context.attributes.since).foregroundStyle(.secondary).multilineTextAlignment(.trailing).frame(maxWidth: 60) }
                DynamicIslandExpandedRegion(.center) { Text(context.state.line).font(.system(size: 16, weight: .bold, design: .rounded)).lineLimit(2).minimumScaleFactor(0.7) }
                DynamicIslandExpandedRegion(.bottom) { Buttons(context: context).padding(.top, 4) }
            } compactLeading: {
                Face(glad: context.state.glad, side: 28)
            } compactTrailing: {
                Image(systemName: context.state.loves > 0 ? "heart.fill" : "leaf.fill").foregroundStyle(context.state.loves > 0 ? Color.berry : Color(hex: 0x9AD699))
            } minimal: {
                Face(glad: context.state.glad, side: 24)
            }
            .keylineTint(.berry)
        }
    }
}
