package com.offoron.app.widget

import android.content.Context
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

private fun c(hex: String) = ColorProvider(android.graphics.Color.parseColor(hex))

class StatusWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as OffOrOnApp
        val selectedId = runCatching { app.locationStore.selectedId.first() }.getOrNull()
        val locations = runCatching { app.locationStore.locations.first() }.getOrNull().orEmpty()
        val location = locations.firstOrNull { it.id == selectedId } ?: locations.firstOrNull()
        val snapshot = location?.let {
            runCatching { app.repository.schedule(it.region).getOrNull() }.getOrNull()
        }

        val kyiv = ZonedDateTime.now(ZoneId.of("Europe/Kyiv"))
        val today = kyiv.toLocalDate().toString()
        val nowMin = kyiv.hour * 60 + kyiv.minute
        val group = location?.group

        // Without a queue number the region-wide schedule says nothing about this address.
        val todays = if (group == null) emptyList() else snapshot?.days
            ?.filter { it.dateIso == today && it.group == group }
            ?.flatMap { it.slots }.orEmpty()
        val isOff = todays.any { minutesOf(it.startIso) <= nowMin && nowMin < minutesOf(it.endIso) }
        val nextMin = todays.mapNotNull { minutesOf(it.startIso) }.filter { it > nowMin }.sorted().firstOrNull()
        val tomorrow = if (group == null) null else snapshot?.days
            ?.filter { it.dateIso == kyiv.toLocalDate().plusDays(1).toString() && it.group == group }
            ?.flatMap { it.slots }?.mapNotNull { minutesOf(it.startIso) }?.sorted()?.firstOrNull()

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(android.graphics.Color.parseColor("#101418"))
                    .padding(14)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when {
                            group == null -> "Чергу не вказано"
                            isOff -> "Вимкнено"
                            else -> "Є світло"
                        },
                        style = TextStyle(
                            fontWeight = FontWeight.Bold,
                            color = when {
                                group == null -> c("#9EA6AE")
                                isOff -> c("#EF5350")
                                else -> c("#66BB6A")
                            },
                        ),
                    )
                    Spacer(GlanceModifier.width(8))
                    location?.let {
                        Text(
                            text = it.name + (it.group?.let { g -> " · група $g" } ?: ""),
                            style = TextStyle(color = c("#9EA6AE")),
                        )
                    }
                }
                Spacer(GlanceModifier.height(10))
                val hint = when {
                    group == null -> "Вкажи номер черги в додатку, щоб бачити статус"
                    nextMin != null -> "Наступне вимкнення о %02d:%02d (через %d хв)".format(nextMin / 60, nextMin % 60, nextMin - nowMin)
                    tomorrow != null -> "Наступне вимкнення завтра о %02d:%02d".format(tomorrow / 60, tomorrow % 60)
                    snapshot != null -> "Сьогодні вимкнень немає"
                    else -> "Немає кешованих даних. Відкрий додаток."
                }
                Text(text = hint, style = TextStyle(color = c("#E6E9EC")))
                Spacer(GlanceModifier.fillMaxWidth().height(6))
                Text(
                    text = "Off or On? · " +
                        kyiv.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                    style = TextStyle(color = c("#5C6670")),
                )
            }
        }
    }

    private fun minutesOf(hhmm: String): Int {
        if (hhmm.length < 5) return 0
        val h = hhmm.substring(0, 2).toIntOrNull() ?: 0
        val m = hhmm.substring(3, 5).toIntOrNull() ?: 0
        return h * 60 + m
    }
}
