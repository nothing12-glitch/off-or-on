package com.offoron.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.offoron.app.OffOrOnApp
import com.offoron.app.notif.OutageNotifier
import com.offoron.app.widget.StatusWidgetReceiver
import kotlinx.coroutines.flow.first

class RefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as OffOrOnApp
        val location = app.locationStore.locations.first().firstOrNull() ?: return Result.success()
        val selectedId = app.locationStore.selectedId.first()
        val target = app.locationStore.locations.first()
            .firstOrNull { it.id == selectedId } ?: location
        val snapshot = app.repository.schedule(target.region, forceRefresh = true).getOrNull()
            ?: return Result.retry()
        app.historyStore.record(snapshot)
        // every location with notifications on is watched, not only the selected one
        val byRegion = mutableMapOf(target.region to snapshot)
        for (loc in app.locationStore.locations.first().filter { it.notify }) {
            val snap = byRegion[loc.region]
                ?: app.repository.schedule(loc.region, forceRefresh = true).getOrNull()
                    ?.also { byRegion[loc.region] = it }
                ?: continue
            checkLocation(app, snap, loc)
        }
        if (target.notify) maybeDailySummary(app, snapshot, target)
        StatusWidgetReceiver.refreshWidgets(applicationContext)
        return Result.success()
    }

    private suspend fun checkLocation(app: OffOrOnApp, snapshot: com.offoron.app.data.model.ScheduleSnapshot, loc: com.offoron.app.data.model.UserLocation) {
        OutageNotifier.rescheduleFor(applicationContext, loc, snapshot.days, app.leadMinutes())
        val status = app.repository.status(loc).getOrNull()
        if (status != null && app.alertsEnabled()) {
            val prev = app.lastAlertState(loc.id)
            if (prev != null && prev != "UNKNOWN" && status.state.name != "UNKNOWN" && prev != status.state.name) {
                when (status.state) {
                    com.offoron.app.data.model.PowerState.OFF ->
                        OutageNotifier.postNow(applicationContext, "Ой, лишенько! 🕯️",
                            "Світло вимкнули · ${loc.name} · група ${loc.group ?: "?"}", OutageNotifier.CHANNEL_OFF)
                    com.offoron.app.data.model.PowerState.ON ->
                        OutageNotifier.postNow(applicationContext, "Ура, хай буде світло! 💡",
                            "Світло повернули · ${loc.name}", OutageNotifier.CHANNEL_ON)
                    else -> Unit
                }
            }
            app.setLastAlertState(loc.id, status.state.name)
        }
        maybeScheduleChanged(app, snapshot, loc)
    }

    // Push when today's windows differ from what we saw earlier today.
    private fun maybeScheduleChanged(app: OffOrOnApp, snapshot: com.offoron.app.data.model.ScheduleSnapshot, target: com.offoron.app.data.model.UserLocation) {
        val group = target.group ?: return
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Kyiv")).toString()
        val day = snapshot.days.firstOrNull { it.dateIso == today && it.group == group } ?: return
        val value = "$today|" + day.slots.joinToString { "${it.startIso.takeLast(5)}–${it.endIso.takeLast(5)}" }
        val prefs = applicationContext.getSharedPreferences("schedule_seen", Context.MODE_PRIVATE)
        val key = "${target.id}_$group"
        val old = prefs.getString(key, null)
        prefs.edit().putString(key, value).apply()
        if (old == null || old == value || !old.startsWith(today) || !app.alertsEnabled()) return
        val windows = value.substringAfter('|').ifEmpty { "вимкнень немає" }
        OutageNotifier.postNow(applicationContext, "Увага, графік змінився! 🔄",
            "${target.name}: $windows", OutageNotifier.CHANNEL_CHANGE)
    }

    // One push per day, from ~07:00 Kyiv: today's windows for the user's queue,
    // or the reassurance that nothing is planned.
    private fun maybeDailySummary(app: OffOrOnApp, snapshot: com.offoron.app.data.model.ScheduleSnapshot, target: com.offoron.app.data.model.UserLocation) {
        if (!app.alertsEnabled()) return
        val kyiv = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
        if (kyiv.hour < 7) return
        val today = kyiv.toLocalDate().toString()
        val prefs = applicationContext.getSharedPreferences("summary", Context.MODE_PRIVATE)
        if (prefs.getString("last_day", "") == today) return
        prefs.edit().putString("last_day", today).apply()
        val group = target.group
        val text = when {
            group == null ->
                "${target.name}: вкажи номер черги у «Локаціях», щоб бачити саме твій графік"
            else -> {
                val slots = snapshot.days
                    .filter { it.dateIso == today && it.group == group }
                    .flatMap { it.slots }
                    .sortedBy { it.startIso }
                if (slots.isEmpty())
                    "${target.name}: сьогодні за графіком світло не вимкнюватимуть ✅"
                else
                    "${target.name}: " + slots.take(3).joinToString(" · ") {
                        "${it.startIso.takeLast(5)}–${it.endIso.takeLast(5)}"
                    } + if (slots.size > 3) " …" else ""
            }
        }
        OutageNotifier.postDaily(applicationContext, "Графік на сьогодні", text)
    }

    companion object {
        const val UNIQUE_NAME = "schedule-refresh"
    }
}
