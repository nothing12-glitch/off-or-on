import WidgetKit
import SwiftUI

struct WidgetSnapshotEntry: TimelineEntry {
    let date: Date
    let region: String
    let snapshot: ScheduleSnapshot?
    let note: String?
}

final class WidgetLoader {

    static func load(region: String) async -> ScheduleSnapshot? {
        if let cached = ScheduleCache().load(region), isFresh(cached) {
            return cached
        }
        if let snapshot = try? await CompositeSource(primary: DeSvitloSource(), fallback: YasnoSource()).fetchSchedule(region: region) {
            return snapshot
        }
        return ScheduleCache().load(region)
    }

    private static func isFresh(_ snapshot: ScheduleSnapshot) -> Bool {
        Int(Date().timeIntervalSince1970 * 1000) - snapshot.fetchedAtMs < 60 * 60 * 1000
    }
}

struct OffOrOnWidgetProvider: TimelineProvider {

    func placeholder(in context: Context) -> WidgetSnapshotEntry {
        WidgetSnapshotEntry(date: Date(), region: "kyiv", snapshot: nil, note: "Off or On?")
    }

    func getSnapshot(in context: Context, completion: @escaping (WidgetSnapshotEntry) -> Void) {
        Task { await deliver(completion) }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WidgetSnapshotEntry>) -> Void) {
        Task {
            await deliver { entry in
                let next = Date().addingTimeInterval(30 * 60)
                completion(Timeline(entries: [entry], policy: .after(next)))
            }
        }
    }

    func previewTimeline(in context: Context, completion: @escaping (Timeline<WidgetSnapshotEntry>) -> Void) {
        getTimeline(in: context, completion: completion)
    }

    private func deliver(_ completion: @escaping (WidgetSnapshotEntry) -> Void) async {
        let region = UserDefaults(suiteName: SharedContainer.groupID)?.string(forKey: "widget_region") ?? "kyiv"
        let snapshot = await WidgetLoader.load(region: region)
        let entry = WidgetSnapshotEntry(date: Date(), region: region, snapshot: snapshot,
                                        note: snapshot == nil ? "Немає даних. Відкрий додаток." : nil)
        completion(entry)
    }
}

struct NextOutageInfo {
    let groupNumber: Int
    let startMinutes: Int
    let isToday: Bool
}

func kyivNow(_ date: Date) -> (iso: String, minute: Int, tomorrowIso: String) {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
    let comps = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: date)
    let iso = String(format: "%04d-%02d-%02d", comps.year!, comps.month!, comps.day!)
    let tomorrow = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: date))!
    let tComps = calendar.dateComponents([.year, .month, .day], from: tomorrow)
    return (iso, comps.hour! * 60 + comps.minute!,
            String(format: "%04d-%02d-%02d", tComps.year!, tComps.month!, tComps.day!))
}

func nextOutage(_ snapshot: ScheduleSnapshot?, at date: Date) -> NextOutageInfo? {
    guard let snapshot else { return nil }
    let kyiv = kyivNow(date)
    func minutes(_ slot: OutageSlot) -> Int? {
        let parts = slot.startIso.split(separator: ":")
        guard parts.count == 2, let h = Int(parts[0]), let m = Int(parts[1]) else { return nil }
        return h * 60 + m
    }
    let upcomingToday = snapshot.days
        .filter { $0.dateIso == kyiv.iso }
        .flatMap { day in day.slots.compactMap(minutes).map { (day.groupNumber, $0) } }
        .filter { $0.1 > kyiv.minute }
        .sorted { $0.1 < $1.1 }
    if let first = upcomingToday.first {
        return NextOutageInfo(groupNumber: first.0, startMinutes: first.1, isToday: true)
    }
    let tomorrow = snapshot.days
        .filter { $0.dateIso == kyiv.tomorrowIso }
        .flatMap { day in day.slots.compactMap(minutes).map { (day.groupNumber, $0) } }
        .sorted { $0.1 < $1.1 }
    if let first = tomorrow.first {
        return NextOutageInfo(groupNumber: first.0, startMinutes: first.1, isToday: false)
    }
    return nil
}

struct OffOrOnWidgetView: View {
    var entry: WidgetSnapshotEntry
    @Environment(\.widgetFamily) var family

    var body: some View {
        let info = nextOutage(entry.snapshot, at: entry.date)
        VStack(alignment: .leading, spacing: 6) {
            Label("Off or On?", systemImage: "bolt.fill")
                .font(.caption).bold()
                .foregroundStyle(.orange)
            if let note = entry.note {
                Text(note).font(.footnote).foregroundStyle(.secondary)
            } else if let info {
                Text("\(String(format: "%02d:%02d", info.startMinutes / 60, info.startMinutes % 60))")
                    .font(family == .systemSmall ? .title2 : .largeTitle).bold()
                    .foregroundStyle(.primary)
                Text("група \(info.groupNumber) · \(info.isToday ? "сьогодні" : "завтра")")
                    .font(.caption).foregroundStyle(.secondary)
            } else {
                Text("Вимкнень не найближчим часом")
                    .font(.subheadline)
                Text("За графіком «Де Світло» · \(Regions.name(entry.region))")
                    .font(.caption2).foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .containerBackground(.background, for: .widget)
        .widgetURL(URL(string: "offoron://schedule"))
    }
}

@main
struct OffOrOnWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "OffOrOnWidget", provider: OffOrOnWidgetProvider()) { entry in
            OffOrOnWidgetView(entry: entry)
        }
        .configurationDisplayName("Найближче вимкнення")
        .description("Показує найближчий слот вимкнення за графіком YASNO.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
