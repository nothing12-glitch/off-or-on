package com.offoron.app.data

import android.content.Context
import com.offoron.app.data.model.ScheduleSnapshot
import kotlinx.serialization.json.Json
import java.io.File

class ScheduleCache(context: Context) {

    private val dir: File by lazy { File(context.filesDir, "schedules").apply { mkdirs() } }
    private val json = Json { ignoreUnknownKeys = true }

    fun save(snapshot: ScheduleSnapshot) {
        File(dir, "${snapshot.region}.json").writeText(json.encodeToString(ScheduleSnapshot.serializer(), snapshot))
    }

    fun load(region: String): ScheduleSnapshot? =
        File(dir, "$region.json").takeIf { it.exists() }?.let { file ->
            runCatching { json.decodeFromString(ScheduleSnapshot.serializer(), file.readText()) }.getOrNull()
        }
}
