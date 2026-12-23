package com.offoron.app.data

import com.offoron.app.data.model.LiveStatus
import com.offoron.app.data.model.PowerState
import com.offoron.app.data.model.ScheduleSnapshot
import com.offoron.app.data.model.UserLocation

interface OffOrOnSource {
    suspend fun fetchSchedule(region: String): ScheduleSnapshot
    suspend fun fetchStatus(location: UserLocation): LiveStatus
    suspend fun fetchGroupMap(region: String): Map<String, PowerState>
}

class ScheduleRepository(
    private val source: OffOrOnSource,
    private val cache: ScheduleCache,
) {
    suspend fun schedule(region: String, forceRefresh: Boolean = false): Result<ScheduleSnapshot> {
        if (!forceRefresh) cache.load(region)?.takeIf { fresh(it) }?.let { return Result.success(it) }
        return runCatching { source.fetchSchedule(region) }.onSuccess { cache.save(it) }
            .recoverCatching { cache.load(region) ?: throw it }
    }

    suspend fun status(location: UserLocation): Result<LiveStatus> =
        runCatching { source.fetchStatus(location) }

    suspend fun groupMap(region: String): Result<Map<String, PowerState>> =
        runCatching { source.fetchGroupMap(region) }

    private fun fresh(snapshot: ScheduleSnapshot): Boolean =
        System.currentTimeMillis() - snapshot.fetchedAtEpochMs < 30 * 60 * 1000L
}
