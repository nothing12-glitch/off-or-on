import Foundation

struct RegionInfo {
    let slug: String
    let name: String
    let lat: Double
    let lng: Double
    // false = область у списку, але відкритих графіків поки немає
    var covered: Bool = true
}

enum Regions {
    static let all: [RegionInfo] = [
        RegionInfo(slug: "vinnytsia", name: "Вінницька", lat: 49.23, lng: 28.47),
        RegionInfo(slug: "volyn", name: "Волинська", lat: 50.75, lng: 25.32),
        RegionInfo(slug: "dnipropetrovsk", name: "Дніпропетровська", lat: 48.46, lng: 35.05),
        RegionInfo(slug: "donetsk", name: "Донецька", lat: 48.02, lng: 37.80, covered: false),
        RegionInfo(slug: "zhytomyr", name: "Житомирська", lat: 50.26, lng: 28.66),
        RegionInfo(slug: "zakarpattia", name: "Закарпатська", lat: 48.62, lng: 22.29),
        RegionInfo(slug: "zaporizhzhia", name: "Запорізька", lat: 47.83, lng: 35.14),
        RegionInfo(slug: "ivano-frankivsk", name: "Івано-Франківська", lat: 48.92, lng: 24.71),
        RegionInfo(slug: "kyiv-city", name: "м. Київ", lat: 50.45, lng: 30.52),
        RegionInfo(slug: "14", name: "Київська", lat: 49.95, lng: 31.0),
        RegionInfo(slug: "kirovohrad", name: "Кіровоградська", lat: 48.51, lng: 32.26),
        RegionInfo(slug: "crimea", name: "Крим", lat: 45.3, lng: 34.0, covered: false),
        RegionInfo(slug: "luhansk", name: "Луганська", lat: 48.57, lng: 39.31, covered: false),
        RegionInfo(slug: "lviv", name: "Львівська", lat: 49.84, lng: 24.03),
        RegionInfo(slug: "mykolaiv", name: "Миколаївська", lat: 46.97, lng: 32.00),
        RegionInfo(slug: "odesa", name: "Одеська", lat: 46.48, lng: 30.73),
        RegionInfo(slug: "poltava", name: "Полтавська", lat: 49.59, lng: 34.55),
        RegionInfo(slug: "rivne", name: "Рівненська", lat: 50.62, lng: 26.25),
        RegionInfo(slug: "sevastopol", name: "Севастополь", lat: 44.62, lng: 33.53, covered: false),
        RegionInfo(slug: "sumy", name: "Сумська", lat: 50.91, lng: 34.80),
        RegionInfo(slug: "ternopil", name: "Тернопільська", lat: 49.55, lng: 25.59),
        RegionInfo(slug: "kharkiv", name: "Харківська", lat: 49.99, lng: 36.23),
        RegionInfo(slug: "kherson", name: "Херсонська", lat: 46.64, lng: 32.62),
        RegionInfo(slug: "khmelnytskyi", name: "Хмельницька", lat: 49.42, lng: 27.00),
        RegionInfo(slug: "cherkasy", name: "Черкаська", lat: 49.44, lng: 32.06),
        RegionInfo(slug: "chernivtsi", name: "Чернівецька", lat: 48.29, lng: 25.94),
        RegionInfo(slug: "chernihiv", name: "Чернігівська", lat: 51.49, lng: 31.29),
    ]

    static func isCovered(_ slug: String) -> Bool {
        all.first(where: { $0.slug == normalize(slug) })?.covered ?? false
    }

    // Legacy app values: "kyiv" meant the city, "dnipro" — Дніпропетровська.
    static func normalize(_ region: String) -> String {
        switch region {
        case "kyiv": return "kyiv-city"
        case "dnipro": return "dnipropetrovsk"
        default: return region
        }
    }

    static func name(_ slug: String) -> String {
        let n = normalize(slug)
        return all.first(where: { $0.slug == n })?.name ?? slug
    }

    static func center(_ slug: String) -> (lat: Double, lng: Double)? {
        guard let r = all.first(where: { $0.slug == normalize(slug) }) else { return nil }
        return (r.lat, r.lng)
    }
}
