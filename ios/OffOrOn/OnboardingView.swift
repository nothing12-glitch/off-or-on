import SwiftUI

struct OnboardingView: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var page = 0
    @State private var name = "Дім"
    @State private var region = "kyiv-city"
    @State private var groupText = ""

    var body: some View {
        ZStack {
            nightGradient.ignoresSafeArea()
            VStack(spacing: 20) {
                TabView(selection: $page) {
                    welcomePage.tag(0)
                    regionPage.tag(1)
                    groupPage.tag(2)
                }
                .tabViewStyle(.page(indexDisplayMode: .always))
                .indexViewStyle(.page(backgroundDisplayMode: .always))

                Button {
                    if page < 2 { withAnimation { page += 1 } }
                    else {
                        vm.finishOnboarding(name: name.trimmingCharacters(in: .whitespaces).isEmpty ? "Дім" : name,
                                           region: region,
                                           group: QueueKey.normalize(groupText))
                    }
                } label: {
                    Text(page < 2 ? "Далі" : "Готово!")
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 14)
                }
                .buttonStyle(.borderedProminent)
                .tint(.orange)
                .padding(.horizontal)

                Button("Пропустити") { vm.skipOnboarding() }
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .padding(.bottom, 8)
            }
        }
    }

    private var welcomePage: some View {
        VStack(spacing: 18) {
            Image(systemName: "lightbulb.fill")
                .font(.system(size: 84))
                .foregroundStyle(.yellow)
                .shadow(color: .orange.opacity(0.7), radius: 30)
            Text("Off or On?")
                .font(.largeTitle.bold())
                .foregroundStyle(.white)
            Text("Знає, коли вимкнуть і повернуть світло —\nза графіками «Де Світло» та YASNO, без зайвого.")
                .multilineTextAlignment(.center)
                .foregroundStyle(.secondary)
        }
        .padding(30)
    }

    private var regionPage: some View {
        VStack(spacing: 18) {
            Text("Де ти?")
                .font(.title.bold())
                .foregroundStyle(.white)
            Picker("Регіон", selection: $region) {
                ForEach(Regions.all, id: \.slug) { r in
                    Text(r.covered ? r.name : "\(r.name) · незабаром").tag(r.slug)
                }
            }
            .pickerStyle(.menu)
            .padding(.horizontal)
            TextField("Назва локації (дім, офіс)", text: $name)
                .textFieldStyle(.roundedBorder)
                .padding(.horizontal, 40)
            Text(Regions.isCovered(region)
                 ? "Область будь-коли можна змінити на вкладці «Мапа»."
                 : "Для цієї області графіків ще немає — вони зʼявляться автоматично.")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .padding(30)
    }

    private var groupPage: some View {
        VStack(spacing: 18) {
            Image(systemName: "number.square.fill")
                .font(.system(size: 64))
                .foregroundStyle(.orange)
            Text("Номер групи відключень")
                .font(.title2.bold())
                .multilineTextAlignment(.center)
                .foregroundStyle(.white)
            Text("Пиши так, як у графіку твого обленерго: звичайне число (27) або черга з крапкою (1.2). " +
                 "Є у платіжках, на сайті обленерго або в чаті ОСББ. Можна пропустити і додати пізніше.")
                .font(.subheadline)
                .multilineTextAlignment(.center)
                .foregroundStyle(.secondary)
            TextField("напр. 1.2", text: $groupText)
                .onChange(of: groupText) { _, raw in
                    groupText = String(raw.filter { $0.isNumber || $0 == "." || $0 == "," }.prefix(5))
                }
                #if canImport(UIKit)
                .keyboardType(.numbersAndPunctuation)
                #endif
                .textFieldStyle(.roundedBorder)
                .multilineTextAlignment(.center)
                .frame(width: 160)
        }
        .padding(30)
    }
}
