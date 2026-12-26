package com.offoron.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class UserLocation(
    val id: String,
    val name: String,
    val region: String = "kyiv",
    val group: String? = null,
    val addressQuery: String? = null,
    val notify: Boolean = true,
)

@Serializable
data class OutageSlot(
    val startIso: String,
    val endIso: String,
)

@Serializable
data class DaySchedule(
    val dateIso: String,
    val group: String,
    val slots: List<OutageSlot>,
)

@Serializable
data class ScheduleSnapshot(
    val fetchedAtEpochMs: Long,
    val region: String,
    val days: List<DaySchedule>,
    val sourceUpdatedAt: String? = null,
    val sourceName: String? = null,
)

enum class PowerState { ON, OFF, UNKNOWN }

@Serializable
data class LiveStatus(
    val state: PowerState,
    val checkedAtEpochMs: Long,
    val description: String? = null,
) {
    val isStale: Boolean
        get() = System.currentTimeMillis() - checkedAtEpochMs > 15 * 60 * 1000L
}
