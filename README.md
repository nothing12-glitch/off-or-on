# Off or On?

Кросплатформний застосунок про графіки відключень світла (Київ / ДТЕК-Ясно).

- `android/` — нативний Kotlin + Jetpack Compose застосунок
- `ios/` — нативний SwiftUI застосунок (відкривати через XcodeGen: `xcodegen generate`)
- `shared/` — спільний опис даних і рішень

## MVP
- Поточний стан (УВІМКНЕНО / ВИМКНЕНО / немає даних) і графік по днях та групах
- Кілька локацій, офлайн-кеш графіків
- Локальні нагадування перед плановим відключенням (вибір часу заздалегідь)
- Джерело даних: відкриті ендпоінти YASNO/ДТЕК (див. `shared/data-sources.md`)

## Структура код(спільна для обох платформ)
- Models — UserLocation, DaySchedule, OutageSlot, ScheduleSnapshot, LiveStatus
- Source (YasnoSource) — мережевий адаптер, ізолює специфіку API
- Repository — мережа + кеш (30 хв свіжості), повертає кеш при мережевих помилках
- Store — локації та налаштування (DataStore / UserDefaults)
- Notifier — планувальник нагадувань (AlarmManager / UNUserNotificationCenter)
