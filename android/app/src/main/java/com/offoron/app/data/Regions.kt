package com.offoron.app.data

data class RegionInfo(
    val slug: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    // false = область у списку, але відкритих графіків поки немає
    val covered: Boolean = true,
)

object Regions {

    val all: List<RegionInfo> = listOf(
        RegionInfo("vinnytsia", "Вінницька", 49.23, 28.47),
        RegionInfo("volyn", "Волинська", 50.75, 25.32),
        RegionInfo("dnipropetrovsk", "Дніпропетровська", 48.46, 35.05),
        RegionInfo("donetsk", "Донецька", 48.02, 37.80, covered = false),
        RegionInfo("zhytomyr", "Житомирська", 50.26, 28.66),
        RegionInfo("zakarpattia", "Закарпатська", 48.62, 22.29),
        RegionInfo("zaporizhzhia", "Запорізька", 47.83, 35.14),
        RegionInfo("ivano-frankivsk", "Івано-Франківська", 48.92, 24.71),
        RegionInfo("kyiv-city", "м. Київ", 50.45, 30.52),
        RegionInfo("14", "Київська", 49.95, 31.0),
        RegionInfo("kirovohrad", "Кіровоградська", 48.51, 32.26),
        RegionInfo("crimea", "Крим", 45.3, 34.0, covered = false),
        RegionInfo("luhansk", "Луганська", 48.57, 39.31, covered = false),
        RegionInfo("lviv", "Львівська", 49.84, 24.03),
        RegionInfo("mykolaiv", "Миколаївська", 46.97, 32.00),
        RegionInfo("odesa", "Одеська", 46.48, 30.73),
        RegionInfo("poltava", "Полтавська", 49.59, 34.55),
        RegionInfo("rivne", "Рівненська", 50.62, 26.25),
        RegionInfo("sevastopol", "Севастополь", 44.62, 33.53, covered = false),
        RegionInfo("sumy", "Сумська", 50.91, 34.80),
        RegionInfo("ternopil", "Тернопільська", 49.55, 25.59),
        RegionInfo("kharkiv", "Харківська", 49.99, 36.23),
        RegionInfo("kherson", "Херсонська", 46.64, 32.62),
        RegionInfo("khmelnytskyi", "Хмельницька", 49.42, 27.00),
        RegionInfo("cherkasy", "Черкаська", 49.44, 32.06),
        RegionInfo("chernivtsi", "Чернівецька", 48.29, 25.94),
        RegionInfo("chernihiv", "Чернігівська", 51.49, 31.29),
    )

    fun name(slug: String): String =
        normalize(slug).let { n -> all.firstOrNull { it.slug == n }?.name ?: n }

    fun isCovered(slug: String): Boolean =
        all.firstOrNull { it.slug == normalize(slug) }?.covered ?: false

    fun center(slug: String): Pair<Double, Double>? =
        all.firstOrNull { it.slug == normalize(slug) }?.let { it.lat to it.lng }

    fun normalize(region: String): String = when (region) {
        "kyiv" -> "kyiv-city"      // legacy app value meant the city
        "dnipro" -> "dnipropetrovsk"
        else -> region
    }
}
