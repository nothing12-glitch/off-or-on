import Foundation

struct RegionConfig {
    var regionId: Int
    var dsoId: Int

    // YASNO only publishes real schedules for Kyiv (ДТЕК КЕМ) and Dnipro.
    // Mapping every oblast onto Kyiv data silently shows wrong schedules, so
    // unsupported regions must fail and let the cache surface instead.
    static func forRegion(_ region: String) -> RegionConfig? {
        switch region {
        case "dnipro", "dnipropetrovsk": return RegionConfig(regionId: 3, dsoId: 301)
        case "kyiv", "kyiv-city": return RegionConfig(regionId: 25, dsoId: 902)
        default: return nil
        }
    }
}

struct YasnoUnsupportedRegion: Error {}

final class YasnoSource: OffOrOnSource {

    private let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 20
        return URLSession(configuration: config)
    }()

    func fetchSchedule(region: String) async throws -> ScheduleSnapshot {
        guard let cfg = RegionConfig.forRegion(region) else { throw YasnoUnsupportedRegion() }
        let url = URL(string: "https://app.yasno.ua/api/blackout-service/public/shutdowns/regions/\(cfg.regionId)/dsos/\(cfg.dsoId)/planned-outages")!
        let root = try await getJSONObject(url)

        var days: [DaySchedule] = []
        var updatedOn: String?
        for (groupKey, value) in root {
            guard let group = QueueKey.normalize(String(groupKey.split(separator: ".").first ?? "")),
                  let entry = value as? [String: Any] else { continue }
            updatedOn = entry["updatedOn"] as? String ?? updatedOn
            for dayKey in ["today", "tomorrow"] {
                guard let day = entry[dayKey] as? [String: Any],
                      let dateIso = day["date"] as? String else { continue }
                let slots = (day["slots"] as? [[String: Any]] ?? [])
                    .filter { ($0["type"] as? String) == "Definite" }
                    .compactMap { slot -> OutageSlot? in
                        guard let start = slot["start"] as? Int, let end = slot["end"] as? Int else { return nil }
                        return OutageSlot(startIso: fmt(start), endIso: fmt(end))
                    }
                if !slots.isEmpty {
                    days.append(DaySchedule(dateIso: String(dateIso.prefix(10)), group: group,
                                            slots: slots.sorted { $0.startIso < $1.startIso }))
                }
            }
        }
        return ScheduleSnapshot(
            fetchedAtMs: Int(Date().timeIntervalSince1970 * 1000),
            region: region,
            days: days.sorted { $0.dateIso == $1.dateIso ? QueueKey.compare($0.group, $1.group) : $0.dateIso < $1.dateIso },
            sourceUpdatedAt: updatedOn,
            sourceName: "YASNO (резерв)"
        )
    }

    func fetchStatus(location: UserLocation) async throws -> LiveStatus {
        let nowMs = Int(Date().timeIntervalSince1970 * 1000)
        guard RegionConfig.forRegion(location.region) != nil else { throw YasnoUnsupportedRegion() }
        guard let group = location.group else {
            return LiveStatus(state: .unknown, checkedAtMs: nowMs)
        }
        let map: [String: PowerState]
        do {
            map = try await fetchGroupMap(region: location.region)
        } catch {
            return LiveStatus(state: .unknown, checkedAtMs: nowMs)
        }
        let state = map[group] ?? .unknown
        return LiveStatus(
            state: state,
            checkedAtMs: nowMs,
            description: state == .off ? "За київським графіком імовірних відключень" : nil
        )
    }

    func fetchGroupMap(region: String) async throws -> [String: PowerState] {
        guard let cfg = RegionConfig.forRegion(region) else { throw YasnoUnsupportedRegion() }
        let url = URL(string: "https://app.yasno.ua/api/blackout-service/public/shutdowns/probable-outages?regionId=\(cfg.regionId)")!
        let root = try await getJSONObject(url)

        guard let regionNode = root["\(cfg.regionId)"] as? [String: Any],
              let dsos = regionNode["dsos"] as? [String: Any],
              let dso = dsos["\(cfg.dsoId)"] as? [String: Any],
              let groups = dso["groups"] as? [String: Any] else { return [:] }

        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let now = Date()
        let jsDay = calendar.component(.weekday, from: now) - 1 // 0 = Sunday
        let minute = calendar.component(.hour, from: now) * 60 + calendar.component(.minute, from: now)

        var result: [String: PowerState] = [:]
        for (groupKey, value) in groups {
            guard let group = QueueKey.normalize(String(groupKey.split(separator: ".").first ?? "")),
                  let groupObj = value as? [String: Any],
                  let slots = groupObj["slots"] as? [String: Any],
                  let daySlots = slots["\(jsDay)"] as? [[String: Any]] else { continue }
            let off = daySlots.contains { slot in
                guard (slot["type"] as? String) == "Definite",
                      let start = slot["start"] as? Int, let end = slot["end"] as? Int else { return false }
                return start <= minute && minute < end
            }
            result[group] = off ? .off : .on
        }
        return result
    }

    private func getJSONObject(_ url: URL) async throws -> [String: Any] {
        var request = URLRequest(url: url)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
            throw URLError(.badServerResponse)
        }
        guard let object = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw URLError(.cannotParseResponse)
        }
        return object
    }

    private func fmt(_ minutes: Int) -> String {
        String(format: "%02d:%02d", minutes / 60, minutes % 60)
    }
}
