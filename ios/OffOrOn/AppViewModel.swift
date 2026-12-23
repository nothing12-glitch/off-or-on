import Foundation
import Combine
import WidgetKit

@MainActor
final class AppViewModel: ObservableObject {
    let store = LocationStore()
    let history = HistoryStore()
    private let repository = ScheduleRepository(source: CompositeSource(primary: DeSvitloSource(), fallback: YasnoSource()))

    @Published var locations: [UserLocation] = []
    @Published var selected: UserLocation?
    @Published var snapshot: ScheduleSnapshot?
    @Published var status: LiveStatus?
    @Published var groupMap: [String: PowerState] = [:]
    @Published var loading = false
    @Published var errorText: String?
    @Published var leadMinutes = 10
    @Published var alertsEnabled = true
    @Published var showOnboarding = false
    private var lastAlertState: PowerState?

    init() {
        locations = store.locations
        selected = locations.first { $0.id == store.selectedId } ?? locations.first
        leadMinutes = store.leadMinutes
        alertsEnabled = store.alertsEnabled
        showOnboarding = !store.onboardingDone && locations.isEmpty
        OutageNotifier.requestAuth()
        if let region = selected?.region {
            Task { await loadMap(region: region) }
        }
        if selected != nil { Task { await refresh(force: false) } }
    }

    func loadMap(region: String = "kyiv-city") async {
        if case .success(let map) = await repository.groupMap(region: region), !map.isEmpty {
            groupMap = map
        }
    }

    func refresh(force: Bool) async {
        guard let selected else { return }
        loading = true
        errorText = nil
        let scheduleResult = await repository.schedule(region: selected.region, forceRefresh: force)
        let mapResult = await repository.groupMap(region: selected.region)
        let freshMap: [String: PowerState]
        if case .success(let map) = mapResult, !map.isEmpty {
            groupMap = map
            freshMap = map
        } else {
            freshMap = groupMap
        }
        if case .success(let snapshot) = scheduleResult {
            self.snapshot = snapshot
            history.record(snapshot)
            UserDefaults(suiteName: SharedContainer.groupID)?.set(selected.region, forKey: "widget_region")
            WidgetCenter.shared.reloadAllTimelines()
            OutageNotifier.rescheduleFor(location: selected, days: snapshot.days, leadMinutes: leadMinutes)
        }
        // Derive the live status from the group map we already fetched — one network call fewer.
        if let group = selected.group, !freshMap.isEmpty {
            let state = freshMap[group] ?? .unknown
            let status = LiveStatus(
                state: state,
                checkedAtMs: Int(Date().timeIntervalSince1970 * 1000),
                description: state == .off ? "За графіком «Де Світло»" : nil
            )
            if alertsEnabled, let previous = lastAlertState, previous != status.state,
               previous != .unknown, status.state != .unknown {
                switch status.state {
                case .off: OutageNotifier.postNow(title: "Світло вимкнули ⚡",
                                                  body: "\(selected.name) · група \(selected.group ?? "?")")
                case .on: OutageNotifier.postNow(title: "Світло повернули 💡",
                                                 body: "\(selected.name) · усе гаразд")
                case .unknown: break
                }
            }
            lastAlertState = status.state
            self.status = status
        }
        if case .failure = scheduleResult, case .failure = mapResult {
            errorText = "Не вдалося оновити дані. Показано кеш."
        }
        loading = false
    }

    func addLocation(name: String, region: String = "kyiv-city", group: String?) {
        let location = UserLocation(
            id: String(Int(Date().timeIntervalSince1970 * 1000)),
            name: name,
            region: region,
            group: group
        )
        store.upsert(location)
        locations = store.locations
        if selected == nil { selected = location }
        Task { await refresh(force: true) }
    }

    func removeLocation(_ id: String) {
        store.remove(id)
        locations = store.locations
        if selected?.id == id { selected = locations.first }
    }

    func select(_ id: String) {
        store.selectedId = id
        selected = locations.first { $0.id == id }
        Task { await refresh(force: true) }
    }

    func setLead(_ minutes: Int) {
        leadMinutes = minutes
        store.leadMinutes = minutes
        if let selected, let snapshot {
            OutageNotifier.rescheduleFor(location: selected, days: snapshot.days, leadMinutes: minutes)
        }
    }

    func setAlerts(_ enabled: Bool) {
        alertsEnabled = enabled
        store.alertsEnabled = enabled
    }

    func finishOnboarding(name: String, region: String, group: String?) {
        store.onboardingDone = true
        showOnboarding = false
        addLocation(name: name, region: region, group: group)
    }

    func skipOnboarding() {
        store.onboardingDone = true
        showOnboarding = false
    }

    func statsForSelected(days: Int) -> [DayStats] {
        guard let group = selected?.group else { return [] }
        return history.statsForGroup(group, days: days)
    }

    func summaryForSelected(days: Int) -> (minutes: Int, slots: Int) {
        guard let group = selected?.group else { return (0, 0) }
        return history.summary(group, days: days)
    }

    func todaySlots() -> [OutageSlot] {
        let today = Date().formatted(.iso8601.year().month().day())
        guard let selected, let group = selected.group else { return [] }
        return (snapshot?.days ?? [])
            .filter { $0.dateIso == today && $0.group == group }
            .flatMap(\.slots)
    }

    func nextOutageHint() -> String? {
        guard let selected, let group = selected.group, let snapshot else { return nil }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Kyiv")!
        let kyiv = Date()
        let today = calendar.dateComponents([.year, .month, .day], from: kyiv)
        let tomorrow = calendar.date(byAdding: .day, value: 1, to: calendar.date(from: today)!)!
        let todayIso = ISO8601DateFormatter.yyyyMMdd.string(from: kyiv)
        let tomorrowIso = ISO8601DateFormatter.yyyyMMdd.string(from: tomorrow)
        let nowMinutes = calendar.component(.hour, from: kyiv) * 60 + calendar.component(.minute, from: kyiv)

        func minutes(_ slot: OutageSlot) -> Int? {
            let parts = slot.startIso.split(separator: ":")
            guard parts.count == 2, let h = Int(parts[0]), let m = Int(parts[1]) else { return nil }
            return h * 60 + m
        }

        let upcoming = (snapshot.days.filter { $0.dateIso == todayIso && $0.group == group })
            .flatMap(\.slots).compactMap(minutes).filter { $0 > nowMinutes }.sorted()
        if let next = upcoming.first {
            let wait = next - nowMinutes
            return String(format: "Наступне вимкнення сьогодні о %02d:%02d (через %d хв)", next / 60, next % 60, wait)
        }
        let nextDay = (snapshot.days.filter { $0.dateIso == tomorrowIso && $0.group == group })
            .flatMap(\.slots).compactMap(minutes).sorted().first
        if let nextDay {
            return String(format: "Наступне вимкнення завтра о %02d:%02d", nextDay / 60, nextDay % 60)
        }
        return nil
    }
}
