package com.offoron.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.offoron.app.OffOrOnApp
import com.offoron.app.MainActivity
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.time.ZonedDateTime

private fun c(hex: String) =
    ColorProvider(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)))

private data class WidgetRow(val name: String, val status: String, val progress: Float, val color: String)

class StatusWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as OffOrOnApp
        val selectedId = runCatching { app.locationStore.selectedId.first() }.getOrNull()
        val locations = runCatching { app.locationStore.locations.first() }.getOrNull().orEmpty()
            .sortedByDescending { it.id == selectedId }.take(4)
        val kyiv = ZonedDateTime.now(ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val now = kyiv.hour * 60 + kyiv.minute

        val rows = locations.map { loc ->
            val day = runCatching { app.repository.schedule(loc.region).getOrNull() }.getOrNull()
                ?.days?.firstOrNull { it.dateIso == today && it.group == loc.group }
            if (day == null) {
                WidgetRow(loc.name, if (loc.group == null) "вкажіть чергу" else "немає графіка", 0f, "#8E8E93")
            } else {
                val windows = day.slots.map {
                    val start = minutesOf(it.startIso)
                    val end = minutesOf(it.endIso)
                    start to if (end <= start) end + 1440 else end
                }
                val current = windows.firstOrNull { now >= it.first && now < it.second }
                // the current stretch runs from the last switch to the next one
                val from = current?.first ?: windows.map { it.second }.filter { it <= now }.maxOrNull() ?: 0
                val to = current?.second ?: windows.map { it.first }.filter { it > now }.minOrNull() ?: 1440
                val until = "до %02d:%02d".format((to / 60) % 24, to % 60)
                val progress = ((now - from).toFloat() / (to - from).coerceAtLeast(1)).coerceIn(0f, 1f)
                if (current != null) WidgetRow(loc.name, "немає $until", progress, "#FF6B6B")
                else WidgetRow(loc.name, "є $until", progress, "#4ADE80")
            }
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(c("#000000"))
                    .cornerRadius(24.dp)
                    .padding(10.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                if (rows.isEmpty()) {
                    Text("Додайте локацію в додатку", style = TextStyle(color = c("#FFFFFF")))
                }
                rows.forEach { row ->
                    Column(
                        GlanceModifier.fillMaxWidth().background(c("#1C1C1E"))
                            .cornerRadius(16.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(GlanceModifier.fillMaxWidth()) {
                            Text(row.name, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(color = c("#FFFFFF"), fontWeight = FontWeight.Bold))
                            Text(row.status, maxLines = 1,
                                style = TextStyle(color = c(row.color), fontWeight = FontWeight.Bold))
                        }
                        Spacer(GlanceModifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = row.progress,
                            modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                            color = c(row.color),
                            backgroundColor = c("#3A3A3C"),
                        )
                    }
                    Spacer(GlanceModifier.height(6.dp))
                }
            }
        }
    }

    private fun minutesOf(hhmm: String): Int {
        if (hhmm.length < 5) return 0
        val h = hhmm.takeLast(5).substring(0, 2).toIntOrNull() ?: 0
        val m = hhmm.takeLast(5).substring(3, 5).toIntOrNull() ?: 0
        return h * 60 + m
    }
}
