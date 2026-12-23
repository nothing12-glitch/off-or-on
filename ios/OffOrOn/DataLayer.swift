import Foundation

protocol OffOrOnSource {
    func fetchSchedule(region: String) async throws -> ScheduleSnapshot
    func fetchStatus(location: UserLocation) async throws -> LiveStatus
    func fetchGroupMap(region: String) async throws -> [String: PowerState]
}

final class ScheduleRepository {
    private let source: OffOrOnSource
    private let cache = ScheduleCache()

    init(source: OffOrOnSource) {
        self.source = source
    }

    func schedule(region: String, forceRefresh: Bool = false) async -> Result<ScheduleSnapshot, Error> {
        if !forceRefresh, let cached = cache.load(region), isFresh(cached) {
            return .success(cached)
        }
        do {
            let snapshot = try await source.fetchSchedule(region: region)
            cache.save(snapshot)
            return .success(snapshot)
        } catch {
            if let cached = cache.load(region) {
                return .success(cached)
            }
            return .failure(error)
        }
    }

    func status(location: UserLocation) async -> Result<LiveStatus, Error> {
        do {
            return .success(try await source.fetchStatus(location: location))
        } catch {
            return .failure(error)
        }
    }

    func groupMap(region: String) async -> Result<[String: PowerState], Error> {
        do {
            return .success(try await source.fetchGroupMap(region: region))
        } catch {
            return .failure(error)
        }
    }

    private func isFresh(_ snapshot: ScheduleSnapshot) -> Bool {
        Int(Date().timeIntervalSince1970 * 1000) - snapshot.fetchedAtMs < 30 * 60 * 1000
    }
}

final class ScheduleCache {
    private var dir: URL {
        let url = SharedContainer.dir.appendingPathComponent("schedules", isDirectory: true)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }

    func save(_ snapshot: ScheduleSnapshot) {
        guard let data = try? JSONEncoder().encode(snapshot) else { return }
        try? data.write(to: dir.appendingPathComponent("\(snapshot.region).json"))
    }

    func load(_ region: String) -> ScheduleSnapshot? {
        guard let data = try? Data(contentsOf: dir.appendingPathComponent("\(region).json")) else { return nil }
        return try? JSONDecoder().decode(ScheduleSnapshot.self, from: data)
    }
}

final class LocationStore {
    private let defaults = UserDefaults.standard
    private let locationsKey = "locations_v1"
    private let selectedKey = "selected_location_v1"
    private let leadKey = "lead_minutes"
    private let onboardingKey = "onboarding_done_v1"
    private let alertsKey = "live_alerts_v1"

    var locations: [UserLocation] {
        get {
            guard let raw = defaults.data(forKey: locationsKey),
                  let list = try? JSONDecoder().decode([UserLocation].self, from: raw) else { return [] }
            return list
        }
        set {
            defaults.set(try? JSONEncoder().encode(newValue), forKey: locationsKey)
        }
    }

    var selectedId: String? {
        get { defaults.string(forKey: selectedKey) }
        set { defaults.set(newValue, forKey: selectedKey) }
    }

    var leadMinutes: Int {
        get { max(1, defaults.object(forKey: leadKey) as? Int ?? 10) }
        set { defaults.set(newValue, forKey: leadKey) }
    }

    var onboardingDone: Bool {
        get { defaults.bool(forKey: onboardingKey) }
        set { defaults.set(newValue, forKey: onboardingKey) }
    }

    var alertsEnabled: Bool {
        get { defaults.object(forKey: alertsKey) as? Bool ?? true }
        set { defaults.set(newValue, forKey: alertsKey) }
    }

    func upsert(_ location: UserLocation) {
        var list = locations
        if let idx = list.firstIndex(where: { $0.id == location.id }) {
            list[idx] = location
        } else {
            list.append(location)
        }
        locations = list
        if selectedId == nil { selectedId = location.id }
    }

    func remove(_ id: String) {
        locations = locations.filter { $0.id != id }
        if selectedId == id { selectedId = locations.first?.id }
    }
}
