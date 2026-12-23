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
        StatusWidgetReceiver.refreshWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "schedule-refresh"
    }
}
