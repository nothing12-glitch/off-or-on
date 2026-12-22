package com.offoron.app.notif

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.offoron.app.R
import com.offoron.app.data.model.DaySchedule
import com.offoron.app.data.model.OutageSlot
import com.offoron.app.data.model.UserLocation
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.ZoneId

object OutageNotifier {

    const val CHANNEL_ID = "outage_alerts"
    private const val ACTION_OUTAGE_ALERT = "com.offoron.app.OUTAGE_ALERT"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Відключення світла", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    fun rescheduleFor(
        context: Context,
        location: UserLocation,
        days: List<DaySchedule>,
        leadMinutes: Int,
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        var requestCode = 1000
        val now = LocalDateTime.now()
        days.asSequence()
            .filter { it.groupNumber == location.groupNumber }
            .flatMap { day -> day.slots.asSequence().map { day to it } }
            .mapNotNull { (day, slot) -> parseStart(day, slot)?.minusMinutes(leadMinutes.toLong()) }
            .filter { it.isAfter(now) && it.isBefore(now.plusDays(3)) }
            .forEach { trigger ->
                val intent = Intent(context, OutageAlarmReceiver::class.java).apply {
                    action = ACTION_OUTAGE_ALERT
                    putExtra(OutageAlarmReceiver.EXTRA_TITLE, "Світло вимкнуть за ${leadMinutes} хв")
                    putExtra(
                        OutageAlarmReceiver.EXTRA_TEXT,
                        "Група ${location.groupNumber ?: "?"} · ${location.name} · о ${
                            trigger.plusMinutes(leadMinutes.toLong())
                                .format(DateTimeFormatter.ofPattern("HH:mm"))
                        }"
                    )
                }
                val pending = PendingIntent.getBroadcast(
                    context, requestCode++, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.atZone(ZoneId.systemDefault()).toEpochSecond() * 1000,
                    pending,
                )
            }
    }

    fun postNow(context: Context, title: String, text: String) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun parseStart(day: DaySchedule, slot: OutageSlot): LocalDateTime? =
        runCatching { LocalDateTime.parse(slot.startIso) }.getOrNull()
            ?: day.dateIso.takeIf { slot.startIso.length >= 5 }?.let { date ->
                runCatching { LocalDateTime.parse("${date}T${slot.startIso}:00") }.getOrNull()
            }
}
