import SwiftUI
import Charts

struct StatisticsView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var range = 14

    var body: some View {
        NavigationStack {
            let stats = vm.statsForSelected(days: range)
            let summary = vm.summaryForSelected(days: range)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 8) {
                        ForEach([7, 14, 30], id: \.self) { r in
                            Chip(title: "\(r) дн", selected: range == r) { range = r }
                        }
                    }
                    if vm.selected?.groupNumber == nil {
                        Text("Вибери локацію з номером групи, щоб побачити статистику.")
                            .foregroundStyle(.secondary)
                    } else if stats.isEmpty {
                        Text("Історії ще немає — вона накопичується автоматично після оновлень графіка.")
                            .foregroundStyle(.secondary)
                    } else {
                        HStack(spacing: 12) {
                            statCard(title: "загалом вимкнено",
                                     value: "\(summary.minutes / 60)г \(summary.minutes % 60)хв",
                                     color: .red)
                            statCard(title: "відключень",
                                     value: "\(summary.slots)",
                                     color: .orange)
                        }
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Хвилин вимкнено на день").font(.headline)
                            Chart(stats) { day in
                                BarMark(
                                    x: .value("Дата", day.dateIso.dateValue() ?? Date()),
                                    y: .value("Хвилин", day.totalMinutes)
                                )
                                .foregroundStyle(day.totalMinutes > 0 ? Color.red : Color.green.opacity(0.4))
                            }
                            .chartXAxis {
                                AxisMarks(values: .automatic(desiredCount: 4)) {
                                    AxisValueLabel(format: .dateTime.day().month(.abbreviated))
                                }
                            }
                            .frame(height: 180)
                        }
                        .padding(14)
                        .glassCard()
                        VStack(alignment: .leading, spacing: 6) {
                            ForEach(stats.reversed()) { day in
                                HStack {
                                    Text(day.dateIso)
                                    Spacer()
                                    Text("\(day.slotCount) сл.")
                                        .foregroundStyle(.secondary)
                                    Text("\(day.totalMinutes) хв")
                                        .foregroundStyle(day.totalMinutes > 0 ? Color.red : Color.green)
                                        .bold()
                                }
                                .font(.subheadline)
                                Divider()
                            }
                        }
                        .padding(14)
                        .glassCard()
                    }
                }
                .padding()
            }
            .scrollContentBackground(.hidden)
            .background(nightGradient)
            .navigationTitle("Статистика")
        }
    }

    private func statCard(title: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(value).font(.title2).bold().foregroundStyle(color)
            Text(title).font(.caption).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .glassCard()
    }
}
