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
                        OutageNotifier.postNow(applicationContext, "Світло вимкнули ⚡",
                            "${target.name} · група ${target.group ?: "?"}")
                    com.offoron.app.data.model.PowerState.ON ->
                        OutageNotifier.postNow(applicationContext, "Світло повернули 💡",
                            "${target.name} · усе гаразд")
                    else -> Unit
                }
            }
            app.setLastAlertState(target.id, status.state.name)
        }
        maybeDailySummary(app, snapshot, target)
        StatusWidgetReceiver.refreshWidgets(applicationContext)
        return Result.success()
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
