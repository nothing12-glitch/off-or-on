package com.offoron.app.data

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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class YasnoSource : OffOrOnSource {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetchSchedule(region: String): ScheduleSnapshot = withContext(Dispatchers.IO) {
        val cfg = regionConfig(region) ?: error("YASNO has no schedule for region $region")
        val base = "https://app.yasno.ua/api/blackout-service/public/shutdowns"
        val root = getJsonObject("$base/regions/${cfg.regionId}/dsos/${cfg.dsoId}/planned-outages")
        val days = mutableListOf<DaySchedule>()
        var updatedOn: String? = null
        for ((groupKey, value) in root) {
            val group = groupKey.substringBefore(".").trim().takeIf { it.isNotEmpty() } ?: continue
            val entry = value as? JsonObject ?: continue
            updatedOn = entry["updatedOn"]?.jsonPrimitive?.contentOrNull ?: updatedOn
            for (dayKey in listOf("today", "tomorrow")) {
                val day = entry[dayKey] as? JsonObject ?: continue
                val dateIso = day["date"]?.jsonPrimitive?.contentOrNull?.take(10) ?: continue
                val slots = (day["slots"] as? kotlinx.serialization.json.JsonArray)
                    ?.mapNotNull { slot ->
                        val obj = slot as? JsonObject ?: return@mapNotNull null
                        if (obj["type"]?.jsonPrimitive?.contentOrNull != "Definite") return@mapNotNull null
                        val start = obj["start"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                        val end = obj["end"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                        OutageSlot(fmt(start), fmt(end))
                    }
                    .orEmpty()
                if (slots.isNotEmpty()) days.add(DaySchedule(dateIso, group, slots.sortedBy { it.startIso }))
            }
        }
        ScheduleSnapshot(
            fetchedAtEpochMs = System.currentTimeMillis(),
            region = region,
            days = days.sortedWith { x, y ->
                x.dateIso.compareTo(y.dateIso).let { if (it != 0) it else QueueKey.compare(x.group, y.group) }
            },
            sourceUpdatedAt = updatedOn,
            sourceName = "YASNO (резерв)",
        )
    }

    override suspend fun fetchStatus(location: UserLocation): LiveStatus = withContext(Dispatchers.IO) {
        val group = location.group
            ?: return@withContext LiveStatus(PowerState.UNKNOWN, System.currentTimeMillis())
        val map = try {
            fetchGroupMap(location.region)
        } catch (e: Exception) {
            return@withContext LiveStatus(PowerState.UNKNOWN, System.currentTimeMillis())
        }
        val state = map[group] ?: return@withContext LiveStatus(PowerState.UNKNOWN, System.currentTimeMillis())
        LiveStatus(
            state = state,
            checkedAtEpochMs = System.currentTimeMillis(),
            description = if (state == PowerState.OFF) "За київським графіком імовірних відключень" else null,
        )
    }

    override suspend fun fetchGroupMap(region: String): Map<String, PowerState> = withContext(Dispatchers.IO) {
        val cfg = regionConfig(region) ?: error("YASNO has no data for region $region")
        val root = getJsonObject("https://app.yasno.ua/api/blackout-service/public/shutdowns/probable-outages?regionId=${cfg.regionId}")
        val groups = root[cfg.regionId.toString()]?.jsonObject
            ?.get("dsos")?.jsonObject?.get(cfg.dsoId.toString())?.jsonObject
            ?.get("groups")?.jsonObject
            ?: return@withContext emptyMap()

        val kyivNow = LocalTime.now(ZoneId.of("Europe/Kyiv"))
        val jsDay = LocalDate.now(ZoneId.of("Europe/Kyiv")).dayOfWeek.value % 7 // 0=Sunday
        val minute = kyivNow.hour * 60 + kyivNow.minute

        buildMap {
            for ((groupKey, value) in groups) {
                val group = groupKey.substringBefore(".").trim().takeIf { it.isNotEmpty() } ?: continue
                val daySlots = (value as? JsonObject)
                    ?.get("slots")?.jsonObject?.get(jsDay.toString())
                    as? kotlinx.serialization.json.JsonArray ?: continue
                val off = daySlots.mapNotNull { it as? JsonObject }.any { obj ->
                    obj["type"]?.jsonPrimitive?.contentOrNull == "Definite" &&
                        (obj["start"]?.jsonPrimitive?.intOrNull ?: Int.MAX_VALUE) <= minute &&
                        minute < (obj["end"]?.jsonPrimitive?.intOrNull ?: -1)
                }
                put(group, if (off) PowerState.OFF else PowerState.ON)
            }
        }
    }

    private fun getJsonObject(url: String): JsonObject {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: error("Empty body for $url")
            if (!response.isSuccessful) error("HTTP ${response.code} for $url")
            return json.parseToJsonElement(body).jsonObject
        }
    }

    private fun fmt(minutes: Int): String =
        "%02d:%02d".format(minutes / 60, minutes % 60)

    private data class RegionConfig(val regionId: Int, val dsoId: Int)

    private fun regionConfig(region: String): RegionConfig? = when (region) {
        "dnipro", "dnipropetrovsk" -> RegionConfig(3, 301)
        "kyiv", "kyiv-city" -> RegionConfig(25, 902) // Київ, ДТЕК КЕМ
        // YASNO only really publishes Kyiv/Dnipro. Returning Kyiv data for an
        // oblast would be confidently wrong, so other regions must fail here.
        else -> null
    }
}
