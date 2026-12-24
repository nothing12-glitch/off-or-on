# Off or On?

Застосунок, який знає, коли у тебе вимкнуть і повернуть світло. Без реєстрації, без реклами, без зайвого — просто графік відключень і нагадування.

## Що вміє

- **Поточний стан** — світло увімкнено чи вимкнено зараз, за твоєю групою відключень
- **Графік на сьогодні і завтра** — по днях, групах і підчергах, з позначкою «перемикання» та «можливе вимкнення»
- **Живі сповіщення** — push у момент, коли світло реально зникло або повернулося
- **Нагадування заздалегідь** — 5/10/15/30 хвилин перед плановим вимкненням
- **Мапа** — твої локації на карті, підфарбовані за станом мережі
- **Кілька локацій** — дім, офіс, бабуся в іншому місті
- **23 регіони** — всі області України + Київ (місто й область окремо)
- **Працює офлайн** — останній графік зберігається, дані не зникають без інтернету

## Звідки дані

Основне джерело — власний сервер `worker/` (Cloudflare Worker + D1 «offoron-db»), який синхронізує графіки 22 областей і Києва з API [«Де Світло»](https://desvitlo.in.ua) і дозволяє перевизначити будь-яку область вручну через `/admin`. Ключ DeSvitlo живе лише на сервері — у застунку його немає. Якщо власний сервер недоступний, застосунок автоматично перемикається на відкриті ендпоінти YASNO/ДТЕК (Київ і Дніпро).

## Встановлення

**Android:** з Releases цієї сторінки завантаж `OffOrOn-debug.apk` і встанови (дозволь встановлення з невідомих джерел).

**iOS:** зберіть IPA (див. нижче) або візьми готовий з Releases, встанови через [AltServer](https://altserver.pub) зі своїм безкоштовним Apple ID. Потрібно перевстановлювати щосемити, поки не спливе підпис.

## Структура проєкту

```
android/   — Kotlin + Jetpack Compose
ios/       — SwiftUI (проєкт генерується XcodeGen: xcodegen generate)
shared/    — спільний опис даних і рішень
design/    — макети
dist/      — готові збірки
```

Спільна логіка для обох платформ:

- **Models** — UserLocation, DaySchedule, OutageSlot, ScheduleSnapshot, LiveStatus
- **Sources** — DeSvitloSource (основне), YasnoSource (фолбек), CompositeSource (перемикає)
- **Repository** — мережа + кеш (30 хв свіжості), при помилці віддає кеш
- **Store** — локації та налаштування (DataStore / UserDefaults)
- **Notifier** — нагадування (AlarmManager / UNUserNotificationCenter) + живі сповіщення

## Збірка

**Android** (потрібен JDK 17 і Android SDK):

```bash
cd android && gradle assembleDebug
```

**iOS** (macOS + Xcode):

```bash
cd ios && xcodegen generate && xcodebuild -project OffOrOn.xcodeproj -scheme OffOrOn \
  -destination "generic/platform=iOS" -configuration Release CODE_SIGNING_ALLOWED=NO build
```

Або просто пуш у `main` — GitHub Actions збере IPA на macOS-раннері.

### API-ключ «Де Світло»

Ключ не лежить у репозиторії. Для локальної Android-збірки дода в `android/local.properties`:

```
desvitlo.api.key=dsv_...
```

Для iOS-збірок у CI поклади ключ у repository secret `DES_VITLO_API_KEY`. Без ключа застосунок працює на YASNO.

## Лицензія

MIT
