import SwiftUI
import MapKit
import CoreLocation

private struct MapPin: Identifiable {
    let id: String
    let loc: UserLocation
    let coord: CLLocationCoordinate2D
}

struct LiveMapCard: View {
    @EnvironmentObject var vm: AppViewModel
    @State private var coords: [String: CLLocationCoordinate2D] = [:]
    @State private var camera: MapCameraPosition = .automatic

    var body: some View {
        Map(position: $camera) {
            ForEach(pins) { pin in
                MapCircle(center: pin.coord, radius: 1500)
                    .foregroundStyle(color(for: pin.loc).opacity(0.16))
                MapCircle(center: pin.coord, radius: 1500)
                    .stroke(color(for: pin.loc), lineWidth: 1.5)
                Annotation(pin.loc.name, coordinate: pin.coord) {
                    VStack(spacing: 2) {
                        Image(systemName: "bolt.fill")
                            .font(.caption.bold())
                            .foregroundStyle(.white)
                            .frame(width: 34, height: 34)
                            .background(color(for: pin.loc), in: Circle())
                            .shadow(color: color(for: pin.loc).opacity(0.8), radius: 6)
                        Text(pin.loc.name)
                            .font(.caption2.bold())
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(.ultraThinMaterial, in: Capsule())
                    }
                }
            }
        }
        .mapStyle(.standard(elevation: .flat, showsTraffic: false))
        .frame(height: 280)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(.white.opacity(0.12), lineWidth: 1)
        )
        .onAppear(perform: resolveCoords)
        .onChange(of: vm.locations.map(\.id)) { _, _ in resolveCoords() }
    }

    private var pins: [MapPin] {
        vm.locations.compactMap { loc in
            coords[loc.id].map { MapPin(id: loc.id, loc: loc, coord: $0) }
        }
    }

    private func color(for loc: UserLocation) -> Color {
        guard let group = loc.group else { return .gray }
        switch vm.groupMap[group] ?? .unknown {
        case .off: return .red
        case .on: return .green
        case .unknown: return .gray
        }
    }

    private func resolveCoords() {
        var changed = false
        for loc in vm.locations where coords[loc.id] == nil {
            if let center = Regions.center(loc.region) {
                coords[loc.id] = CLLocationCoordinate2D(latitude: center.lat, longitude: center.lng)
                changed = true
            }
        }
        guard changed || pins.isEmpty else { return }
        if let first = coords.values.first {
            withAnimation {
                camera = .region(MKCoordinateRegion(
                    center: first,
                    span: MKCoordinateSpan(latitudeDelta: 0.12, longitudeDelta: 0.12)))
            }
        }
    }
}
