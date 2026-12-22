import Foundation
import Combine

@MainActor
final class AppViewModel: ObservableObject {
    let store = LocationStore()
    private let repository = ScheduleRepository(source: YasnoSource())

    @Published var locations: [UserLocation] = []
    @Published var selected: UserLocation?
    @Published var snapshot: ScheduleSnapshot?
    @Published var status: LiveStatus?
    @Published var groupMap: [Int: PowerState] = [:]
    @Published var loading = false
    @Published var errorText: String?
    @Published var leadMinutes = 10

    init() {
        locations = store.locations
        selected = locations.first { $0.id == store.selectedId } ?? locations.first
        leadMinutes = store.leadMinutes
        OutageNotifier.requestAuth()
        Task { await loadMap() }
        if selected != nil { Task { await refresh(force: false) } }
    }

    func loadMap(region: String = "kyiv") async {
        if case .success(let map) = await repository.groupMap(region: region), !map.isEmpty {
            groupMap = map
        }
    }

    func refresh(force: Bool) async {
        guard let selected else { return }
        loading = true
        errorText = nil
        let scheduleResult = await repository.schedule(region: selected.region, forceRefresh: force)
        let statusResult = await repository.status(location: selected)
        if case .success(let map) = await repository.groupMap(region: selected.region), !map.isEmpty {
            groupMap = map
        }
        if case .success(let snapshot) = scheduleResult {
            self.snapshot = snapshot
            OutageNotifier.rescheduleFor(location: selected, days: snapshot.days, leadMinutes: leadMinutes)
        }
        if case .success(let status) = statusResult {
            self.status = status
        }
        if case .failure = scheduleResult, case .failure = statusResult {
            errorText = "Не вдалося оновити дані. Показано кеш."
        }
        loading = false
    }

    func addLocation(name: String, groupNumber: Int?) {
        let location = UserLocation(
            id: String(Int(Date().timeIntervalSince1970 * 1000)),
            name: name,
            groupNumber: groupNumber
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

    func todaySlots() -> [OutageSlot] {
        let today = Date().formatted(.iso8601.year().month().day())
        guard let selected, let group = selected.groupNumber else { return [] }
        return (snapshot?.days ?? [])
            .filter { $0.dateIso == today && $0.groupNumber == group }
            .flatMap(\.slots)
    }
}
