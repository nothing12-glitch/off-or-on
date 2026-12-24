import SwiftUI

@main
struct OffOrOnApp: App {
    @StateObject private var viewModel = AppViewModel()

    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(viewModel)
        }
    }
}

struct RootView: View {
    @EnvironmentObject var vm: AppViewModel

    var body: some View {
        TabView {
            HomeView()
                .frame(maxWidth: 760)
                .tabItem { Label("Головна", systemImage: "bolt.fill") }
            ScheduleView()
                .frame(maxWidth: 760)
                .tabItem { Label("Графік", systemImage: "calendar") }
            GroupMapView()
                .frame(maxWidth: 760)
                .tabItem { Label("Мапа", systemImage: "map.fill") }
            StatisticsView()
                .frame(maxWidth: 760)
                .tabItem { Label("Стат.", systemImage: "chart.bar.fill") }
            LocationsView()
                .frame(maxWidth: 760)
                .tabItem { Label("Локації", systemImage: "location.fill") }
        }
        .tint(.orange)
        .preferredColorScheme(.dark)
        .background(nightGradient.ignoresSafeArea())
        .fullScreenCover(isPresented: $vm.showOnboarding) {
            OnboardingView().environmentObject(vm)
        }
    }
}

extension View {
    func glassCard(cornerRadius: CGFloat = 18) -> some View {
        self.background {
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .fill(.ultraThinMaterial)
                .overlay(
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .fill(Color.white.opacity(0.05))
                )
                .overlay(
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .strokeBorder(
                            LinearGradient(colors: [.white.opacity(0.22), .white.opacity(0.06)],
                                           startPoint: .top, endPoint: .bottom),
                            lineWidth: 1)
                )
        }
    }
}

let nightGradient = LinearGradient(
    colors: [Color(red: 0.04, green: 0.06, blue: 0.09),
             Color(red: 0.06, green: 0.09, blue: 0.15),
             Color(red: 0.05, green: 0.07, blue: 0.10)],
    startPoint: .top, endPoint: .bottom
)

struct GroupMapView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var region = "kyiv-city"

    private let columns = [GridItem(.adaptive(minimum: 56, maximum: 84), spacing: 8)]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Picker("Регіон", selection: $region) {
                        ForEach(Regions.all, id: \.slug) { r in
                            Text(r.covered ? r.name : "\(r.name) · незабаром").tag(r.slug)
                        }
                    }
                    .pickerStyle(.menu)
                    .onChange(of: region) { _, new in
                        if Regions.isCovered(new) {
                            Task { await vm.loadMap(region: new) }
                        }
                    }
                    if Regions.isCovered(region) {
                        LiveMapCard()
                    } else {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Графіків для «\(Regions.name(region))» поки немає")
                                .font(.subheadline.bold())
                            Text("Відкриті джерела ще не публікують плани відключень для цієї області. Ми стежимо — щойно дані зʼявляться, область оновиться автоматично. Поки що обери іншу область.")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color.orange.opacity(0.12), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    Text(vm.groupMap.isEmpty
                         ? "Дані ще не завантажено."
                         : "Зараз вимкнено груп: \(vm.groupMap.values.filter { $0 == .off }.count) з \(vm.groupMap.count)")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                    if vm.groupMap.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Свіжий графік ще не завантажено")
                                .font(.subheadline.bold())
                            Text("Потягни список вниз або натисни ⏺ на «Головній» — тут зʼявляться всі черги області з їхнім статусом просто зараз.")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard()
                    } else {
                        let queueList = QueueKey.sorted(vm.groupMap.keys)
                        let myGroup = vm.selected?.group
                        LazyVGrid(columns: columns, spacing: 8) {
                            ForEach(queueList, id: \.self) { group in
                                QueueChipCell(
                                    group: group,
                                    power: vm.groupMap[group] ?? .unknown,
                                    isMine: group == myGroup
                                )
                            }
                        }
                        if myGroup != nil {
                            Text("☝️ Обведена жовтим — твоя черга.")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    HStack(spacing: 14) {
                        Label("Увімкнено", systemImage: "circle.fill").foregroundStyle(.green)
                        Label("Вимкнено", systemImage: "circle.fill").foregroundStyle(.red)
                        Label("Можливе / немає даних", systemImage: "circle.fill").foregroundStyle(.gray)
                    }
                    .font(.caption)
                    Text("Кожне коло — група відключень, колір — статус просто зараз. Джерело: outage-data-ua, резерв — YASNO.")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                .padding()
                .frame(maxWidth: .infinity, alignment: .leading)
                .glassCard()
            }
            .scrollContentBackground(.hidden)
            .background(nightGradient)
            .navigationTitle("Мапа блімаутів")
            .refreshable { await vm.loadMap(region: region) }
            .onAppear { region = vm.selected?.region ?? region }
            .onChange(of: vm.selected?.id) { _, _ in region = vm.selected?.region ?? region }
        }
    }
}

struct QueueChipCell: View {
    let group: String
    let power: PowerState
    let isMine: Bool

    var body: some View {
        let fill: Color = switch power {
        case .off: .red
        case .on: .green
        case .unknown: Color.gray.opacity(0.5)
        }
        Text(group)
            .font(group.count > 2 ? .subheadline.bold() : .headline)
            .foregroundStyle(.white)
            .frame(width: 44, height: 44)
            .background(fill, in: Circle())
            .overlay(
                Circle().strokeBorder(isMine ? Color.yellow : Color.clear, lineWidth: 2.5)
            )
    }
}

struct HomeView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var name = ""
    @State private var groupText = ""
    @State private var showAdd = false

    var body: some View {
        NavigationStack {
            List {
                Section {
                    statusCard
                }
                if let errorText = vm.errorText {
                    Text(errorText)
                        .foregroundStyle(.red).font(.footnote)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard()
                        .listRowBackground(Color.clear)
                }
                if let hint = vm.nextOutageHint() {
                    Label {
                        Text(hint)
                    } icon: {
                        Image(systemName: "timer")
                    }
                    .foregroundStyle(.orange)
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .glassCard()
                    .listRowBackground(Color.clear)
                    .transition(.opacity.combined(with: .move(edge: .top)))
                }
                Section("Сьогодні") {
                    if vm.selected != nil && vm.selected?.group == nil {
                        Text("Для цієї локації не вказано номер групи — тож точний статус «зараз» недоступний. Додай номер черги з платіжки або сайту обленерго (буває у форматі 1.2).")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .glassCard()
                            .listRowBackground(Color.clear)
                    }
                    let slots = vm.todaySlots()
                    if slots.isEmpty {
                        Text(vm.selected == nil
                             ? "Додайте локацію на вкладці «Локації»."
                             : "Сьогодні відключень за графіком немає.")
                            .foregroundStyle(.secondary)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .glassCard()
                            .listRowBackground(Color.clear)
                    } else {
                        ForEach(Array(slots.enumerated()), id: \.offset) { _, slot in
                            Label(slot.display, systemImage: "smallcircle.filled.circle")
                                .foregroundStyle(.orange)
                                .padding(12)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .glassCard()
                                .listRowBackground(Color.clear)
                        }
                    }
                }
            }
            .navigationTitle(vm.selected?.name ?? "Off or On?")
            .scrollContentBackground(.hidden)
            .background(nightGradient)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await vm.refresh(force: true) }
                    } label: {
                        if vm.loading { ProgressView() }
                        else { Image(systemName: "arrow.clockwise") }
                    }
                }
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        showAdd = true
                    } label: { Image(systemName: "plus") }
                }
            }
            .sheet(isPresented: $showAdd) { AddLocationView(name: $name, groupText: $groupText) }
        }
    }

    private var statusCard: some View {
        let state = vm.status?.state ?? .unknown
        let (text, color, icon): (String, Color, String) = {
            switch state {
            case .off: return ("ВИМКНЕНО", .red, "bolt.slash.fill")
            case .on: return ("УВІМКНЕНО", .green, "lightbulb.fill")
            case .unknown: return ("НЕМАЄ ДАНИХ", .gray, "lightbulb")
            }
        }()
        return VStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 42))
                .foregroundStyle(color)
                .modifier(PulsingGlow(color: color))
                .contentTransition(.symbolEffect(.replace))
            Text(text).font(.title.bold()).foregroundStyle(color)
                .contentTransition(.opacity)
                .animation(.easeInOut(duration: 0.4), value: text)
            if let description = vm.status?.description {
                Text(description).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 16)
        .glassCard()
        .listRowBackground(Color.clear)
        .animation(.spring(duration: 0.5), value: state)
    }
}

struct PulsingGlow: ViewModifier {
    let color: Color

    func body(content: Content) -> some View {
        content.shadow(color: color.opacity(0.5), radius: 12)
    }
}

struct AddLocationView: View {
    @EnvironmentObject var vm: AppViewModel
    @Environment(\.dismiss) private var dismiss
    @Binding var name: String
    @Binding var groupText: String
    @State private var region = "kyiv-city"

    var body: some View {
        NavigationStack {
            Form {
                TextField("Назва (дім, офіс)", text: $name)
                RegionQueuePicker(region: $region, groupText: $groupText)
            }
            .navigationTitle("Нова локація")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Скасувати") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Додати") {
                        let trimmed = name.trimmingCharacters(in: .whitespaces)
                        guard !trimmed.isEmpty else { return }
                        vm.addLocation(name: trimmed, region: region, group: QueueKey.normalize(groupText))
                        name = ""
                        groupText = ""
                        dismiss()
                    }
                }
            }
            .onAppear {
                region = vm.selected?.region ?? "kyiv-city"
                Task { await vm.loadQueues(region: region) }
            }
        }
    }
}

/// Region dropdown + tappable queue chips from the live schedule + manual fallback.
struct RegionQueuePicker: View {
    @EnvironmentObject var vm: AppViewModel
    @Binding var region: String
    @Binding var groupText: String
    var showRegion = true

    private let columns = [GridItem(.adaptive(minimum: 56, maximum: 72), spacing: 6)]

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if showRegion {
                Picker("Область", selection: $region) {
                    ForEach(Regions.all, id: \.slug) { r in
                        Text(r.covered ? r.name : "\(r.name) · незабаром").tag(r.slug)
                    }
                }
                .pickerStyle(.menu)
            }
            VStack(alignment: .leading, spacing: 6) {
                Text("Обери свою чергу зі списку — вона з актуального графіка. Або введи номер вручну.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                if vm.regionQueues.isEmpty {
                    Label("Черги ще не завантажились — введи вручну нижче.", systemImage: "hourglass")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                } else {
                    LazyVGrid(columns: columns, alignment: .leading, spacing: 6) {
                        ForEach(vm.regionQueues, id: \.self) { q in
                            Button {
                                groupText = q
                            } label: {
                                Text(q)
                                    .font(.subheadline.bold())
                                    .foregroundStyle(.primary)
                                    .frame(maxWidth: .infinity, minHeight: 34)
                                    .background(groupText == q ? Color.orange.opacity(0.4) : Color.gray.opacity(0.15),
                                                in: Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            TextField("номер вручну, напр. 1.2", text: $groupText)
                .onChange(of: groupText) { _, raw in
                    groupText = String(raw.filter { $0.isNumber || $0 == "." || $0 == "," }.prefix(5))
                }
                #if canImport(UIKit)
                .keyboardType(.numbersAndPunctuation)
                #endif
                .textFieldStyle(.roundedBorder)
        }
        .onChange(of: region) { _, new in
            groupText = ""
            Task { await vm.loadQueues(region: new) }
        }
    }
}

struct ScheduleView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var groupFilter: String?

    var body: some View {
        NavigationStack {
            let days = (vm.snapshot?.days ?? []).sorted { $0.dateIso < $1.dateIso }
            let groups = QueueKey.sorted(Set(days.map(\.group)))
            let shown = days.filter { groupFilter == nil || $0.group == groupFilter }
            List {
                Section {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Графік відключень")
                            .font(.headline)
                        if let snap = vm.snapshot {
                            Text("Область: \(Regions.name(snap.region)) · оновлено \(updateTime(snap.fetchedAtMs)) · «\(snap.sourceName ?? "outage-data-ua")»")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        } else {
                            Text("Обери локацію — графік підтягнеться автоматично.")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .listRowBackground(Color.clear)
                    if !groups.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack {
                                Chip(title: "Всі", selected: groupFilter == nil) { groupFilter = nil }
                                ForEach(groups, id: \.self) { g in
                                    Chip(title: "Черга \(g)", selected: groupFilter == g) { groupFilter = g }
                                }
                            }
                        }
                        .listRowBackground(Color.clear)
                    }
                }
                if shown.isEmpty {
                    Text("Графік ще не завантажено. Онови екран свайпом вниз — або перевір, чи для твоєї області є дані на вкладці «Мапа».")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .listRowBackground(Color.clear)
                } else {
                    ForEach(Array(shown.enumerated()), id: \.offset) { _, day in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(dayLabel(day.dateIso) + " · Черга \(day.group)")
                                .font(.headline)
                            if day.slots.isEmpty {
                                Text("—").foregroundStyle(.secondary)
                            } else {
                                ForEach(Array(day.slots.enumerated()), id: \.offset) { _, slot in
                                    Text(slot.display)
                                }
                            }
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard()
                        .listRowBackground(Color.clear)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(nightGradient)
            .navigationTitle("Графік відключень")
            .refreshable { await vm.refresh(force: true) }
        }
    }

    private func updateTime(_ ms: Int) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(ms) / 1000)
        return date.formatted(date: .omitted, time: .shortened)
    }

    private func dayLabel(_ iso: String) -> String {
        guard let date = iso.dateValue() else { return iso }
        return date.formatted(.dateTime.day().month(.abbreviated).weekday(.abbreviated))
    }
}

struct Chip: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline)
                .padding(.horizontal, 12).padding(.vertical, 6)
                .background(selected ? Color.accentColor.opacity(0.25) : Color.gray.opacity(0.12),
                            in: Capsule())
        }
        .buttonStyle(.plain)
    }
}

struct LocationsView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var name = ""
    @State private var groupText = ""
    @State private var region = "kyiv-city"

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Toggle(isOn: Binding(get: { vm.alertsEnabled }, set: { vm.setAlerts($0) })) {
                        Label("Сповіщення «вимкнули / повернули»", systemImage: "bell.badge.fill")
                            .foregroundStyle(.orange)
                    }
                    Stepper(value: Binding(
                        get: { vm.leadMinutes },
                        set: { vm.setLead($0) }
                    ), in: 5...60, step: 5) {
                        Text("Нагадування заздалегідь: \(vm.leadMinutes) хв")
                    }
                    .padding(12)
                    .glassCard()
                    .listRowBackground(Color.clear)
                }
                Section("Локації") {
                    ForEach(vm.locations) { loc in
                        Button {
                            vm.select(loc.id)
                        } label: {
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(loc.name)
                                        .foregroundStyle(.primary)
                                    Text("Група \(loc.group ?? "?") · \(Regions.name(loc.region))")
                                        .font(.caption).foregroundStyle(.secondary)
                                }
                                Spacer()
                                if vm.selected?.id == loc.id {
                                    Image(systemName: "checkmark.circle.fill").foregroundStyle(.green)
                                }
                            }
                            .padding(12)
                            .glassCard()
                            .listRowBackground(Color.clear)
                        }
                    }
                    .onDelete { indexSet in
                        let ids = indexSet.compactMap { vm.locations[safe: $0]?.id }
                        for id in ids { vm.removeLocation(id) }
                    }
                }
                Section {
                    TextField("Назва (дім, офіс)", text: $name)
                    RegionQueuePicker(region: $region, groupText: $groupText)
                    Button("Додати") {
                        let trimmed = name.trimmingCharacters(in: .whitespaces)
                        guard !trimmed.isEmpty else { return }
                        vm.addLocation(name: trimmed, region: region, group: QueueKey.normalize(groupText))
                        name = ""; groupText = ""
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .scrollContentBackground(.hidden)
            .background(nightGradient)
            .navigationTitle("Локації")
            .onAppear {
                region = vm.selected?.region ?? "kyiv-city"
                Task { await vm.loadQueues(region: region) }
            }
        }
    }
}

extension String {
    func dateValue() -> Date? {
        let df = DateFormatter()
        df.locale = Locale(identifier: "uk_UA")
        df.dateFormat = "yyyy-MM-dd"
        return df.date(from: self)
    }
}

extension Collection {
    subscript(safe index: Index) -> Element? {
        indices.contains(index) ? self[index] : nil
    }
}
