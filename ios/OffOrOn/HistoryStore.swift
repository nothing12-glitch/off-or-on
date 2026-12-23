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
    var groupNumber: Int
    var totalMinutes: Int
    var slotCount: Int
}

struct DayStats: Identifiable {
    var dateIso: String
    var totalMinutes: Int
    var slotCount: Int
    var id: String { dateIso }
}

final class HistoryStore {

    private let file = SharedContainer.dir.appendingPathComponent("history.json")

    func record(_ snapshot: ScheduleSnapshot) {
        var entries = readAll()
        for day in snapshot.days {
            let total = day.slots.reduce(0) { acc, slot in
                acc + max(0, minutesOf(slot.endIso) - minutesOf(slot.startIso))
            }
            let entry = HistoryEntry(dateIso: day.dateIso, groupNumber: day.groupNumber, totalMinutes: total, slotCount: day.slots.count)
            if let idx = entries.firstIndex(where: { $0.dateIso == entry.dateIso && $0.groupNumber == entry.groupNumber }) {
                entries[idx] = entry
            } else {
                entries.append(entry)
            }
        }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let cutoff = ISO8601DateFormatter.yyyyMMdd.string(
            from: calendar.date(byAdding: .day, value: -35, to: Date())!
        )
        entries.removeAll { $0.dateIso < cutoff }
        if let data = try? JSONEncoder().encode(entries) {
            try? data.write(to: file)
        }
    }

    func statsForGroup(_ group: Int, days: Int = 30) -> [DayStats] {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let cutoff = ISO8601DateFormatter.yyyyMMdd.string(
            from: calendar.date(byAdding: .day, value: -days, to: Date())!
        )
        let filtered = readAll().filter { $0.groupNumber == group && $0.dateIso >= cutoff }
        return Dictionary(grouping: filtered, by: \.dateIso)
            .map { date, list in
                DayStats(dateIso: date,
                         totalMinutes: list.reduce(0) { $0 + $1.totalMinutes },
                         slotCount: list.reduce(0) { $0 + $1.slotCount })
            }
            .sorted { $0.dateIso < $1.dateIso }
    }

    func summary(_ group: Int, days: Int = 30) -> (minutes: Int, slots: Int) {
        let stats = statsForGroup(group, days: days)
        return (stats.reduce(0) { $0 + $1.totalMinutes }, stats.reduce(0) { $0 + $1.slotCount })
    }

    static func readAll(from file: URL) -> [HistoryEntry] {
        guard let data = try? Data(contentsOf: file),
              let entries = try? JSONDecoder().decode([HistoryEntry].self, from: data) else { return [] }
        return entries
    }

    private func readAll() -> [HistoryEntry] { Self.readAll(from: file) }

    private func minutesOf(_ hhmm: String) -> Int {
        let parts = hhmm.split(separator: ":")
        guard parts.count == 2, let h = Int(parts[0]), let m = Int(parts[1]) else { return 0 }
        return h * 60 + m
    }
}
