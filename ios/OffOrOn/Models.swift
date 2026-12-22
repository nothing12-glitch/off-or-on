import Foundation

struct UserLocation: Identifiable, Codable, Equatable {
    var id: String
    var name: String
    var region: String = "kyiv"
    var groupNumber: Int?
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
    var groupNumber: Int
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
