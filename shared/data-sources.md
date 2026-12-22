# Джерела даних (перевірено 2026-12-22)

Єдине живе офіційне джерело — неофіційний JSON API «blackout-service» на `app.yasno.ua`
(той самий, що живить mapку YASNO `https://static.yasno.ua/kyiv/outages`).
Без авторизації, відповіді українською, GET. CORS не хвилює (нативні клієнти).

## Ендпоінти

1. `GET https://app.yasno.ua/api/blackout-service/public/shutdowns/addresses/v2/regions`
   Список регіонів/DSO. Київ = regionId **25**, ДТЕК КЕМ = dsoId **902**; Дніпро = 3 / 301 (ДнЕМ).

2. `GET https://app.yasno.ua/api/blackout-service/public/shutdowns/regions/{regionId}/dsos/{dsoId}/planned-outages`
   **Графік відключень.** Корінь — об'єкт, ключі: `1.1` … `60.1` (номер групи). Кожен:
   - `today` / `tomorrow`: `{ slots: [{start, end, type}], date: "ISO", status }`
   - `updatedOn`: ISO-час оновлення
   - `start`/`end` — хвилини від 00:00 за київським часом
   - `type`: `Definite` (планове відключення) | `NotPlanned`
   - `status`: `ScheduleApplies | WaitingForSchedule | NoOutages | EmergencyShutdowns`
   Враховувати порожні `tomorrow.slots` + `WaitingForSchedule` — звична зараз ситуація.

3. `GET https://app.yasno.ua/api/blackout-service/public/shutdowns/probable-outages?regionId={id}`
   **Мапа блімаутів** (для «поточного стану»): `regionId → dsos → dsoId → groups → "1.1" → slots → "0".."6"` (день тижня, ймовірно JS `getDay()`: 0=нд) → `[{start,end,type}]`.
   Припущення про нумерацію днів слід перевірити на живих даних за потреби.

## Зауваження / ризики
- API недокументований, за даними стоїть Imperva/Incapsula — possible tightening (як сталося з dtek-kem.com.ua, 403).
- Пошук адрес `addresses/v2/streets|houses|cities` повертає `[]` — не працює; мапимо групу вручну.
-дані належать ДТЕК/Ясно — вказувати «Джерело: YASNO/ДТЕК КЕМ» + посилання, не ремаєтувати адресні бази.
- Київради/області у списку регіонів немає (лише Київ-місто і Дніпро).
- Репозиторий-орієнтир: github.com/denysdovhan/ha-yasno-outages (poll кожні 15 хв).

## Fallback
- ICS на групу: `https://andrewjswan.github.io/dtek-blackout-schedule-calendars/manual/kyiv/{group}.ical` (оновлюється щодня).
- За потреби — проксі через власний Cloudflare Worker з кешем, щоб не дратувати Imperva.
