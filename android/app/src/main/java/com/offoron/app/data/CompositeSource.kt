package com.offoron.app.data

import com.offoron.app.data.model.LiveStatus
import com.offoron.app.data.model.PowerState
import com.offoron.app.data.model.ScheduleSnapshot
import com.offoron.app.data.model.UserLocation

class CompositeSource(
    private val primary: OffOrOnSource,
    private val fallback: OffOrOnSource,
) : OffOrOnSource {

    override suspend fun fetchSchedule(region: String): ScheduleSnapshot =
        try {
            primary.fetchSchedule(region)
        } catch (e: Exception) {
            fallback.fetchSchedule(region)
        }

    override suspend fun fetchStatus(location: UserLocation): LiveStatus =
        try {
            primary.fetchStatus(location)
        } catch (e: Exception) {
            fallback.fetchStatus(location)
        }

    override suspend fun fetchGroupMap(region: String): Map<String, PowerState> =
        try {
            primary.fetchGroupMap(region).ifEmpty { fallback.fetchGroupMap(region) }
        } catch (e: Exception) {
            fallback.fetchGroupMap(region)
        }
}
