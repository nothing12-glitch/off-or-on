import Foundation

enum ApiConfig {
    // The app copies its Info.plist key into the shared app-group defaults on
    // launch so the widget extension can pick it up even when its own plist
    // placeholder was empty at build time.
    static var deSvitloKey: String {
        let shared = UserDefaults(suiteName: SharedContainer.groupID)?
            .string(forKey: "de_svitlo_key")?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !shared.isEmpty { return shared }
        return (Bundle.main.infoDictionary?["DE_SVITLO_KEY"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }
}

final class DeSvitloSource: OffOrOnSource {

    private let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 20
        return URLSession(configuration: config)
    }()
    private let base = "https://offoron-api.homakarsenij68.workers.dev/api/v1"

    func fetchSchedule(region: String) async throws -> ScheduleSnapshot {
        let root = try await getJSONObject("\(base)/schedules/today-tomorrow/\(Regions.normalize(region))")
        var days: [DaySchedule] = []
        var updatedAt: String?
        for dayKey in ["today", "tomorrow"] {
            guard let day = root[dayKey] as? [String: Any],
                  let dateIso = (day["date"] as? String).map({ String($0.prefix(10)) }) else { continue }
            updatedAt = day["updatedAt"] as? String ?? updatedAt
            var byGroup: [String: [OutageSlot]] = [:]
            for q in queues(of: day) {
                guard let group = queueKey(of: q) else { continue }
                for o in q["outages"] as? [[String: Any]] ?? [] {
                    if isSwitchingOrPossible(o) { continue }
                    guard let start = o["start"] as? String, let end = o["end"] as? String else { continue }
                    byGroup[group, default: []].append(OutageSlot(startIso: start, endIso: end))
                }
            }
            for (group, slots) in byGroup where !slots.isEmpty {
                days.append(DaySchedule(dateIso: dateIso, group: group,
                                        slots: slots.sorted { $0.startIso < $1.startIso }))
            }
        }
        return ScheduleSnapshot(
            fetchedAtMs: Int(Date().timeIntervalSince1970 * 1000),
            region: region,
            days: days.sorted { $0.dateIso == $1.dateIso ? QueueKey.compare($0.group, $1.group) : $0.dateIso < $1.dateIso },
            sourceUpdatedAt: updatedAt,
            sourceName: "Де Світло"
        )
    }

    func fetchStatus(location: UserLocation) async throws -> LiveStatus {
        let nowMs = Int(Date().timeIntervalSince1970 * 1000)
        guard let group = location.group else {
            return LiveStatus(state: .unknown, checkedAtMs: nowMs)
        }
        let state: PowerState
        do {
            state = try await fetchGroupMap(region: location.region)[group] ?? .unknown
        } catch {
            return LiveStatus(state: .unknown, checkedAtMs: nowMs)
        }
        return LiveStatus(
            state: state,
            checkedAtMs: nowMs,
            description: state == .off ? "За графіком «Де Світло»" : nil
        )
    }

    func fetchGroupMap(region: String) async throws -> [String: PowerState] {
        let root = try await getJSONObject("\(base)/schedules/today-tomorrow/\(Regions.normalize(region))")
        guard let day = (root["today"] as? [String: Any]) ?? (root["tomorrow"] as? [String: Any]) else { return [:] }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let now = Date()
        let todayDate = calendar.dateComponents([.year, .month, .day], from: now)
        let todayString = String(format: "%04d-%02d-%02d", todayDate.year!, todayDate.month!, todayDate.day!)
        guard String(((day["date"] as? String) ?? "").prefix(10)) == todayString else { return [:] }
        let minuteNow = String(format: "%02d:%02d",
                               calendar.component(.hour, from: now),
                               calendar.component(.minute, from: now))

        var result: [String: PowerState] = [:]
        func rank(_ p: PowerState) -> Int { switch p { case .off: return 2; case .unknown: return 1; case .on: return 0 } }
        for q in queues(of: day) {
            guard let group = queueKey(of: q) else { continue }
            var plannedOff = false
            var possibleNow = false
            for o in q["outages"] as? [[String: Any]] ?? [] {
                guard let start = o["start"] as? String, let end = o["end"] as? String,
                      start <= minuteNow, minuteNow < end else { continue }
                if isSwitchingOrPossible(o) { possibleNow = true } else { plannedOff = true }
            }
            let state: PowerState = plannedOff ? .off : (possibleNow ? .unknown : .on)
            if let current = result[group], rank(current) >= rank(state) { continue }
            result[group] = state
        }
        return result
    }

    private func queues(of day: [String: Any]) -> [[String: Any]] {
        ((day["queues"] as? [[String: Any]]) ?? []) + ((day["additionalQueues"] as? [[String: Any]]) ?? [])
    }

    /// subqueue is the number users see on their schedules; id may carry a company prefix ("uz-1.2").
    private func queueKey(of queue: [String: Any]) -> String? {
        if let sub = stringValue(queue["subqueue"]), let key = QueueKey.normalize(sub) { return key }
        if let id = stringValue(queue["id"]), let key = QueueKey.normalize(id) { return key }
        return nil
    }

    private func stringValue(_ value: Any?) -> String? {
        if let s = value as? String { return s }
        if let n = value as? NSNumber { return n.stringValue }
        return nil
    }

    private func isSwitchingOrPossible(_ outage: [String: Any]) -> Bool {
        (outage["switching"] as? Bool == true) || (outage["possible"] as? Bool == true)
    }

    private func getJSONObject(_ urlString: String) async throws -> [String: Any] {
        guard !ApiConfig.deSvitloKey.isEmpty else { throw URLError(.unsupportedURL) }
        guard let url = URL(string: urlString) else { throw URLError(.badURL) }
        var request = URLRequest(url: url)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue(ApiConfig.deSvitloKey, forHTTPHeaderField: "X-API-Key")
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
            throw URLError(.badServerResponse)
        }
        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw URLError(.cannotParseResponse)
        }
        return object
    }
}

final class CompositeSource: OffOrOnSource {

    private let primary: OffOrOnSource
    private let fallback: OffOrOnSource

    init(primary: OffOrOnSource, fallback: OffOrOnSource) {
        self.primary = primary
        self.fallback = fallback
    }

    func fetchSchedule(region: String) async throws -> ScheduleSnapshot {
        do { return try await primary.fetchSchedule(region: region) }
        catch { return try await fallback.fetchSchedule(region: region) }
    }

    func fetchStatus(location: UserLocation) async throws -> LiveStatus {
        do { return try await primary.fetchStatus(location: location) }
        catch { return try await fallback.fetchStatus(location: location) }
    }

    func fetchGroupMap(region: String) async throws -> [String: PowerState] {
        do {
            let map = try await primary.fetchGroupMap(region: region)
            return map.isEmpty ? try await fallback.fetchGroupMap(region: region) : map
        } catch {
            return try await fallback.fetchGroupMap(region: region)
        }
    }
}
