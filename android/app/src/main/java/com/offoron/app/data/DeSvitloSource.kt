package com.offoron.app.data

import com.offoron.app.BuildConfig
import com.offoron.app.data.model.DaySchedule
import com.offoron.app.data.model.LiveStatus
import com.offoron.app.data.model.OutageSlot
import com.offoron.app.data.model.PowerState
import com.offoron.app.data.model.ScheduleSnapshot
import com.offoron.app.data.model.UserLocation
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class DeSvitloSource : OffOrOnSource {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    private val key: String get() = BuildConfig.DE_SVITLO_KEY

    override suspend fun fetchSchedule(region: String): ScheduleSnapshot = withContext(Dispatchers.IO) {
        val root = getJsonObject("$base/schedules/today-tomorrow/${Regions.normalize(region)}")
        val days = mutableListOf<DaySchedule>()
        var updatedAt: String? = null
        for (dayKey in listOf("today", "tomorrow")) {
            val day = root[dayKey]?.jsonObject ?: continue
            val dateIso = day["date"]?.jsonPrimitive?.contentOrNull?.take(10) ?: continue
            updatedAt = day["updatedAt"]?.jsonPrimitive?.contentOrNull ?: updatedAt
            val byGroup = mutableMapOf<String, MutableList<OutageSlot>>()
            for (q in queuesOf(day)) {
                val group = queueKeyOf(q) ?: continue
                val planned = q["outages"] as? JsonArray ?: continue
                planned.mapNotNull { it as? JsonObject }.forEach { o ->
                    if (o.switchingOrPossible()) return@forEach
                    val start = o["start"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    val end = o["end"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    byGroup.getOrPut(group) { mutableListOf() }.add(OutageSlot(start, end))
                }
            }
            byGroup.forEach { (group, slots) ->
                if (slots.isNotEmpty()) {
                    days.add(DaySchedule(dateIso, group, slots.sortedBy { it.startIso }))
                }
            }
        }
        ScheduleSnapshot(
            fetchedAtEpochMs = System.currentTimeMillis(),
            region = region,
            days = days.sortedWith { x, y ->
                x.dateIso.compareTo(y.dateIso).let { if (it != 0) it else QueueKey.compare(x.group, y.group) }
            },
            sourceUpdatedAt = updatedAt,
            sourceName = "Де Світло",
        )
    }

    override suspend fun fetchStatus(location: UserLocation): LiveStatus = withContext(Dispatchers.IO) {
        val group = location.group
            ?: return@withContext LiveStatus(PowerState.UNKNOWN, System.currentTimeMillis())
        val state = try {
            fetchGroupMap(location.region)[group]
        } catch (e: Exception) {
            null
        }
        LiveStatus(
            state = state ?: PowerState.UNKNOWN,
            checkedAtEpochMs = System.currentTimeMillis(),
            description = if (state == PowerState.OFF) "За графіком «Де Світло»" else null,
        )
    }

    override suspend fun fetchGroupMap(region: String): Map<String, PowerState> = withContext(Dispatchers.IO) {
        val root = getJsonObject("$base/schedules/today-tomorrow/${Regions.normalize(region)}")
        val today = (root["today"] ?: root["tomorrow"])?.jsonObject ?: return@withContext emptyMap()
        val kyivNow = LocalTime.now(ZoneId.of("Europe/Kyiv"))
        val todayDate = LocalDate.now(ZoneId.of("Europe/Kyiv")).toString()
        if (today["date"]?.jsonPrimitive?.contentOrNull?.take(10) != todayDate) return@withContext emptyMap()
        val now = "%02d:%02d".format(kyivNow.hour, kyivNow.minute)

        buildMap {
            for (q in queuesOf(today)) {
                val group = queueKeyOf(q) ?: continue
                var plannedOff = false
                var possibleNow = false
                ((q["outages"] as? JsonArray) ?: JsonArray(emptyList()))
                    .mapNotNull { it as? JsonObject }
                    .forEach { o ->
                        val start = o["start"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val end = o["end"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        if (!(start <= now && now < end)) return@forEach
                        if (o["switching"]?.jsonPrimitive?.booleanOrNull == true ||
                            o["possible"]?.jsonPrimitive?.booleanOrNull == true
                        ) possibleNow = true else plannedOff = true
                    }
                val state = when {
                    plannedOff -> PowerState.OFF
                    possibleNow -> PowerState.UNKNOWN
                    else -> PowerState.ON
                }
                val current = get(group)
                val keep = when {
                    current == PowerState.OFF -> PowerState.OFF
                    state == PowerState.OFF -> PowerState.OFF
                    current == PowerState.UNKNOWN || state == PowerState.UNKNOWN -> PowerState.UNKNOWN
                    else -> state
                }
                put(group, keep)
            }
        }
    }

    private fun JsonObject.switchingOrPossible(): Boolean =
        this["switching"]?.jsonPrimitive?.booleanOrNull == true ||
            this["possible"]?.jsonPrimitive?.booleanOrNull == true

    private fun queuesOf(day: JsonObject): List<JsonObject> =
        ((day["queues"] as? JsonArray) ?: JsonArray(emptyList()))
            .plus((day["additionalQueues"] as? JsonArray) ?: JsonArray(emptyList()))
            .mapNotNull { it as? JsonObject }

    /** subqueue is the number users see on their schedules; id may carry a company prefix ("uz-1.2"). */
    private fun queueKeyOf(queue: JsonObject): String? {
        val sub = queue["subqueue"]?.jsonPrimitive?.contentOrNull
        return QueueKey.normalize(sub ?: "")
            ?: QueueKey.normalize(queue["id"]?.jsonPrimitive?.contentOrNull ?: "")
    }

    private fun getJsonObject(url: String): JsonObject {
        check(key.isNotBlank()) { "DeSvitlo API key is not configured" }
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-API-Key", key)
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: error("Empty body for $url")
            if (!response.isSuccessful) error("HTTP ${response.code} for $url")
            return json.parseToJsonElement(body).jsonObject
        }
    }

    private companion object {
        const val base = "https://desvitlo.in.ua/api/v1"
    }
}
