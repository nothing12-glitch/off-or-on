import Foundation

extension ISO8601DateFormatter {
    static let yyyyMMdd: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withFullDate]
        f.timeZone = TimeZone(identifier: "Europe/Kyiv")
        return f
    }()
}

enum SharedContainer {
    static let groupID = "group.com.offoron.app"

    static var dir: URL {
        if let shared = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: groupID) {
            try? FileManager.default.createDirectory(at: shared, withIntermediateDirectories: true)
            return shared
        }
        let base = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        return base
    }
}

struct HistoryEntry: Codable, Equatable {
    var dateIso: String
    var group: String
    var totalMinutes: Int
    var slotCount: Int

    init(dateIso: String, group: String, totalMinutes: Int, slotCount: Int) {
        self.dateIso = dateIso
        self.group = group
        self.totalMinutes = totalMinutes
        self.slotCount = slotCount
    }

    private enum CodingKeys: String, CodingKey { case dateIso, group, totalMinutes, slotCount }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        dateIso = try c.decode(String.self, forKey: .dateIso)
        if let s = try? c.decode(String.self, forKey: .group) {
            group = QueueKey.normalize(s) ?? s
        } else {
            group = String(try c.decode(Int.self, forKey: .group))
        }
        totalMinutes = try c.decode(Int.self, forKey: .totalMinutes)
        slotCount = try c.decode(Int.self, forKey: .slotCount)
    }
}

struct DayStats: Identifiable {
    var dateIso: String
    var totalMinutes: Int
    var slotCount: Int
    var id: String { dateIso }
}

final class HistoryStore {

    private let file = SharedContainer.dir.appendingPathComponent("history.json")
    private var cache: [HistoryEntry]?

    private func kyivString(_ date: Date, offsetDays: Int = 0) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let shifted = calendar.date(byAdding: .day, value: offsetDays, to: date)!
        return ISO8601DateFormatter.yyyyMMdd.string(from: shifted)
    }

    func record(_ snapshot: ScheduleSnapshot) {
        let today = kyivString(Date())
        var entries = readAll()
        for day in snapshot.days where day.dateIso <= today {
            let total = day.slots.reduce(0) { acc, slot in
                var minutes = minutesOf(slot.endIso) - minutesOf(slot.startIso)
                if minutes < 0 { minutes += 24 * 60 }
                return acc + minutes
            }
            let entry = HistoryEntry(dateIso: day.dateIso, group: day.group, totalMinutes: total, slotCount: day.slots.count)
            if let idx = entries.firstIndex(where: { $0.dateIso == entry.dateIso && $0.group == entry.group }) {
                entries[idx] = entry
            } else {
                entries.append(entry)
            }
        }
        let cutoff = kyivString(Date(), offsetDays: -35)
        entries.removeAll { $0.dateIso < cutoff }
        cache = entries
        if let data = try? JSONEncoder().encode(entries) {
            try? data.write(to: file)
        }
    }

    func statsForGroup(_ group: String, days: Int = 30) -> [DayStats] {
        let cutoff = kyivString(Date(), offsetDays: -days)
        let today = kyivString(Date())
        let filtered = readAll().filter { $0.group == group && $0.dateIso >= cutoff && $0.dateIso <= today }
        return Dictionary(grouping: filtered, by: \.dateIso)
            .map { date, list in
                DayStats(dateIso: date,
                         totalMinutes: list.reduce(0) { $0 + $1.totalMinutes },
                         slotCount: list.reduce(0) { $0 + $1.slotCount })
            }
            .sorted { $0.dateIso < $1.dateIso }
    }

    func summary(_ group: String, days: Int = 30) -> (minutes: Int, slots: Int) {
        let stats = statsForGroup(group, days: days)
        return (stats.reduce(0) { $0 + $1.totalMinutes }, stats.reduce(0) { $0 + $1.slotCount })
    }

    static func readAll(from file: URL) -> [HistoryEntry] {
        guard let data = try? Data(contentsOf: file),
              let entries = try? JSONDecoder().decode([HistoryEntry].self, from: data) else { return [] }
        return entries
    }

    private func readAll() -> [HistoryEntry] {
        if let cache { return cache }
        let entries = Self.readAll(from: file)
        cache = entries
        return entries
    }

    private func minutesOf(_ hhmm: String) -> Int {
        let parts = hhmm.split(separator: ":")
        guard parts.count == 2, let h = Int(parts[0]), let m = Int(parts[1]) else { return 0 }
        return h * 60 + m
    }
}
