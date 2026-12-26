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
        val result = app.repository.schedule(target.region, forceRefresh = true)
        val snapshot = result.getOrNull() ?: return Result.retry()
        app.historyStore.record(snapshot)
        OutageNotifier.rescheduleFor(applicationContext, target, snapshot.days, app.leadMinutes())
        val status = app.repository.status(target).getOrNull()
        if (status != null && app.alertsEnabled()) {
            val prev = app.lastAlertState(target.id)
            if (prev != null && prev != "UNKNOWN" && status.state.name != "UNKNOWN" && prev != status.state.name) {
                when (status.state) {
                    com.offoron.app.data.model.PowerState.OFF ->
                        OutageNotifier.postNow(applicationContext, "Ой, лишенько! 🕯️",
                            "Світло вимкнули · ${target.name} · група ${target.group ?: "?"}", OutageNotifier.CHANNEL_OFF)
                    com.offoron.app.data.model.PowerState.ON ->
                        OutageNotifier.postNow(applicationContext, "Ура, хай буде світло! 💡",
                            "Світло повернули · ${target.name}", OutageNotifier.CHANNEL_ON)
                    else -> Unit
                }
            }
            app.setLastAlertState(target.id, status.state.name)
        }
        maybeScheduleChanged(app, snapshot, target)
        maybeDailySummary(app, snapshot, target)
        StatusWidgetReceiver.refreshWidgets(applicationContext)
        return Result.success()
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
