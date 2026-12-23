import Foundation

/// Queue keys are user-facing outage numbers. Some oblenergo use plain ids
/// ("27"), some fractional sub-queues ("1.2"); additional queues arrive as
/// "uz-1.2"/"cek-1.2" with subqueue "1.2", so subqueue is the canonical key.
enum QueueKey {
    static func normalize(_ raw: String) -> String? {
        let cleaned = raw
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: ".")
            .trimmingCharacters(in: CharacterSet(charactersIn: "."))
        guard !cleaned.isEmpty, cleaned.contains(where: { $0.isNumber }) else { return nil }
        return cleaned
    }

    /// "1" < "1.1" < "1.2" < "2" < "10" — numeric-aware ordering.
    static func compare(_ a: String, _ b: String) -> Bool {
        let ta = tokens(a)
        let tb = tokens(b)
        for i in 0..<min(ta.count, tb.count) {
            let (x, y) = (ta[i], tb[i])
            if x == y { continue }
            if let nx = Int(x), let ny = Int(y) { return nx < ny }
            return x < y
        }
        return ta.count < tb.count
    }

    static func sorted(_ keys: some Sequence<String>) -> [String] {
        keys.sorted { compare($0, $1) }
    }

    private static func tokens(_ s: String) -> [String] {
        var result: [String] = []
        var current = ""
        var currentIsDigit = false
        for ch in s {
            let isDigit = ch.isNumber
            if current.isEmpty || isDigit == currentIsDigit {
                current.append(ch)
                currentIsDigit = isDigit
            } else {
                result.append(current)
                current = String(ch)
                currentIsDigit = isDigit
            }
        }
        if !current.isEmpty { result.append(current) }
        return result
    }
}

struct UserLocation: Identifiable, Codable, Equatable {
    var id: String
    var name: String
    var region: String = "kyiv"
    var group: String?
}

struct OutageSlot: Codable, Equatable {
    var startIso: String
    var endIso: String

    var display: String {
        "\(tail(startIso)) – \(tail(endIso))"
    }

    private func tail(_ iso: String) -> String {
        iso.count >= 5 ? String(iso.suffix(5)) : iso
    }
}

struct DaySchedule: Codable, Equatable {
    var dateIso: String
    var group: String
    var slots: [OutageSlot]
}

struct ScheduleSnapshot: Codable {
    var fetchedAtMs: Int
    var region: String
    var days: [DaySchedule]
    var sourceUpdatedAt: String?
}

enum PowerState: String, Codable {
    case on, off, unknown
}

struct LiveStatus: Codable {
    var state: PowerState
    var checkedAtMs: Int
    var description: String?
}
