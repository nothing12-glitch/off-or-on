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
        StatusWidgetReceiver.refreshWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "schedule-refresh"
    }
}
