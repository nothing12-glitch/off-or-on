package com.offoron.app

import android.app.Application
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.offoron.app.data.CompositeSource
import com.offoron.app.data.DeSvitloSource
import com.offoron.app.data.HistoryStore
import com.offoron.app.data.LocationStore
import com.offoron.app.data.ScheduleCache
import com.offoron.app.data.ScheduleRepository
import com.offoron.app.data.YasnoSource
import com.offoron.app.work.RefreshWorker
import java.util.concurrent.TimeUnit

class OffOrOnApp : Application() {

    lateinit var locationStore: LocationStore
        private set
    lateinit var repository: ScheduleRepository
        private set
    lateinit var historyStore: HistoryStore
        private set

    override fun onCreate() {
        super.onCreate()
        locationStore = LocationStore(this)
        historyStore = HistoryStore(this)
        repository = ScheduleRepository(
            CompositeSource(DeSvitloSource(), YasnoSource()),
            ScheduleCache(this),
        )

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            RefreshWorker.UNIQUE_NAME,
            // UPDATE so installs that queued the old 1h interval adopt the new one.
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    fun leadMinutes(): Int =
        getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("lead_minutes", 10)

    fun setLeadMinutes(minutes: Int) {
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putInt("lead_minutes", minutes).apply()
    }

    fun onboardingDone(): Boolean =
        getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("onboarding_done", false)

    fun setOnboardingDone(done: Boolean) {
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("onboarding_done", done).apply()
    }

    fun alertsEnabled(): Boolean =
        getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("live_alerts", true)

    fun setAlertsEnabled(enabled: Boolean) {
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("live_alerts", enabled).apply()
    }

    fun lastAlertState(locationId: String): String? =
        getSharedPreferences("settings", Context.MODE_PRIVATE).getString("last_alert_state_$locationId", null)

    fun setLastAlertState(locationId: String, state: String?) {
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString("last_alert_state_$locationId", state).apply()
    }
}
