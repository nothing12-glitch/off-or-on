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

    const val CHANNEL_OFF = "power_off"
    const val CHANNEL_ON = "power_on"
    const val CHANNEL_SOON = "power_soon"
    const val CHANNEL_CHANGE = "schedule_change"
    const val CHANNEL_DAILY = "daily_summary"
    private const val ACTION_OUTAGE_ALERT = "com.offoron.app.OUTAGE_ALERT"
    private const val ALARM_PREFS = "outage_alarms"
    private val KYIV = ZoneId.of("Europe/Kyiv")

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel("outage_alerts") // old channel without custom sounds
        fun channel(id: String, name: String, sound: String) {
            val uri = android.net.Uri.parse("android.resource://${context.packageName}/raw/$sound")
            val attributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .build()
            val c = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
            c.setSound(uri, attributes)
            c.enableVibration(true)
            manager.createNotificationChannel(c)
        }
        channel(CHANNEL_OFF, "Світло вимкнули", "light_off")
        channel(CHANNEL_ON, "Світло увімкнули", "light_on")
        channel(CHANNEL_SOON, "Скоро вимкнуть", "light_soon")
        channel(CHANNEL_CHANGE, "Зміни в графіку", "light_change")
        if (manager.getNotificationChannel(CHANNEL_DAILY) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_DAILY, "Графік на день", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun rescheduleFor(
        context: Context,
        location: UserLocation,
        days: List<DaySchedule>,
        leadMinutes: Int,
    ) {
        cancelFor(context, location.id)
        // the user switched notifications off: background refresh must not re-arm reminders
        val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (!settings.getBoolean("live_alerts", true) || !location.notify) return
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE)
        val group = location.group ?: return
        val now = LocalDateTime.now(KYIV)
        val issued = mutableListOf<Int>()
        days.asSequence()
            .filter { it.group == group }
            .flatMap { day -> day.slots.asSequence().map { day to it } }
            .mapNotNull { (day, slot) ->
                val start = parseStart(day, slot) ?: return@mapNotNull null
                start to start.minusMinutes(leadMinutes.toLong())
            }
            .filter { (_, trigger) -> trigger.isAfter(now) && trigger.isBefore(now.plusDays(3)) }
            .forEach { (start, trigger) ->
                val requestCode = requestCodeFor(location.id, start)
                val intent = Intent(context, OutageAlarmReceiver::class.java).apply {
                    action = ACTION_OUTAGE_ALERT
                    putExtra(OutageAlarmReceiver.EXTRA_TITLE, "Скоро вимкнуть! ⏳ Лишилося ${leadMinutes} хв")
                    putExtra(
                        OutageAlarmReceiver.EXTRA_TEXT,
                        "Заряджайте телефон 🔋 ${location.name} · група $group · о ${
                            start.format(DateTimeFormatter.ofPattern("HH:mm"))
                        }"
                    )
                }
                val pending = PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.atZone(KYIV).toInstant().toEpochMilli(),
                    pending,
                )
                issued += requestCode
            }
        prefs.edit().putString("alarms_${location.id}", issued.joinToString(",")).apply()
    }

    fun cancelFor(context: Context, locationId: String) {
        val prefs = context.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE)
        val codes = prefs.getString("alarms_$locationId", null)
            ?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
        if (codes.isEmpty()) return
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        codes.forEach { code ->
            val intent = Intent(context, OutageAlarmReceiver::class.java).apply { action = ACTION_OUTAGE_ALERT }
            val pending = PendingIntent.getBroadcast(
                context, code, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            pending?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
        prefs.edit().remove("alarms_$locationId").apply()
    }

    fun cancelAll(context: Context) {
        val prefs = context.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE)
        prefs.all.keys.filter { it.startsWith("alarms_") }.forEach { key ->
            val id = key.removePrefix("alarms_")
            val codes = prefs.getString(key, null)
                ?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
            if (codes.isNotEmpty()) {
                val alarmManager = context.getSystemService(AlarmManager::class.java)
                codes.forEach { code ->
                    val intent = Intent(context, OutageAlarmReceiver::class.java).apply { action = ACTION_OUTAGE_ALERT }
                    val pending = PendingIntent.getBroadcast(
                        context, code, intent,
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                    )
                    pending?.let {
                        alarmManager.cancel(it)
                        it.cancel()
                    }
                }
            }
            prefs.edit().remove(key).apply()
        }
    }

    private fun requestCodeFor(locationId: String, start: LocalDateTime): Int {
        val raw = (locationId.hashCode() * 31 + start.hashCode()) % 1_000_000
        return if (raw <= 0) -raw + 1000 else raw + 1000
    }

    fun postNow(context: Context, title: String, text: String, channel: String = CHANNEL_SOON) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(System.currentTimeMillis().toInt(), notification)
    }

    fun postDaily(context: Context, title: String, text: String) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify("daily-${System.currentTimeMillis() / 86_400_000L}".hashCode(), notification)
    }

    private fun parseStart(day: DaySchedule, slot: OutageSlot): LocalDateTime? =
        runCatching { LocalDateTime.parse(slot.startIso) }.getOrNull()
            ?: day.dateIso.takeIf { slot.startIso.length >= 5 }?.let { date ->
                runCatching { LocalDateTime.parse("${date}T${slot.startIso}:00") }.getOrNull()
            }
}
