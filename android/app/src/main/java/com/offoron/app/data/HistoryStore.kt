package com.offoron.app.data

import android.content.Context
import com.offoron.app.data.model.DaySchedule
import com.offoron.app.data.model.ScheduleSnapshot
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class HistoryEntry(
    val dateIso: String,
    val region: String = "",
    val group: String,
    val totalMinutes: Int,
    val slotCount: Int,
)

@Serializable
data class DayStats(
    val dateIso: String,
    val totalMinutes: Int,
    val slotCount: Int,
)

class HistoryStore(context: Context) {

    private val file = File(context.filesDir, "history.jsonl")
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(HistoryEntry.serializer())
    private var cache: List<HistoryEntry>? = null

    private fun kyivDate(offsetDays: Long = 0): String =
        java.time.LocalDate.now(java.time.ZoneId.of("Europe/Kyiv")).plusDays(offsetDays).toString()

    fun record(snapshot: ScheduleSnapshot) {
        val today = kyivDate()
        val entries = snapshot.days
            .filter { it.dateIso <= today }
            .map { day ->
            HistoryEntry(
                dateIso = day.dateIso,
                region = snapshot.region,
                group = day.group,
                totalMinutes = day.slots.sumOf { slot ->
                    val diff = minutesOf(slot.endIso) - minutesOf(slot.startIso)
                    if (diff < 0) diff + 24 * 60 else diff
                },
                slotCount = day.slots.size,
            )
        }
        val existing = readAll().toMutableList()
        entries.forEach { e ->
            val idx = existing.indexOfFirst {
                it.dateIso == e.dateIso && it.group == e.group && it.region == e.region
            }
            if (idx >= 0) existing[idx] = e else existing.add(e)
        }
        val cutoff = kyivDate(-35)
        existing.removeAll { it.dateIso < cutoff }
        file.writeText(existing.joinToString("\n") { json.encodeToString(HistoryEntry.serializer(), it) })
        cache = existing
    }

    fun statsForGroup(region: String, group: String, days: Int = 30): List<DayStats> {
        val cutoff = kyivDate(-days.toLong())
        val today = kyivDate()
        return readAll()
            .filter { it.region == region && it.group == group && it.dateIso >= cutoff && it.dateIso <= today }
            .groupBy { it.dateIso }
            .map { (date, list) -> DayStats(date, list.sumOf { it.totalMinutes }, list.sumOf { it.slotCount }) }
            .sortedBy { it.dateIso }
    }

    fun summary(region: String, group: String, days: Int = 30): Pair<Int, Int> {
        val stats = statsForGroup(region, group, days)
        return stats.sumOf { it.totalMinutes } to stats.sumOf { it.slotCount }
    }

    private fun readAll(): List<HistoryEntry> {
        cache?.let { return it }
        val loaded = if (!file.exists()) emptyList()
        else file.readLines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching { json.decodeFromString(HistoryEntry.serializer(), line) }.getOrNull()
        }
        cache = loaded
        return loaded
    }

    private fun minutesOf(hhmm: String): Int {
        if (hhmm.length < 5) return 0
        val h = hhmm.substring(0, 2).toIntOrNull() ?: 0
        val m = hhmm.substring(3, 5).toIntOrNull() ?: 0
        return h * 60 + m
    }
}
