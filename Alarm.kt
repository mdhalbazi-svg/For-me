package com.albazi.prayerclock

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.LocalDate
import java.time.ZoneId

object PrayerAlarmScheduler {
    private const val PREFS = "prayer_clock_settings"
    private const val KEY_ENABLED = "enabled_prayers"
    private const val KEY_LATITUDE = "latitude"
    private const val KEY_LONGITUDE = "longitude"
    private val prayerNames = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    fun saveSettings(
        context: Context,
        latitude: Double,
        longitude: Double,
        enabled: Set<String>
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_ENABLED, enabled.intersect(prayerNames.toSet()))
            .putFloat(KEY_LATITUDE, latitude.toFloat())
            .putFloat(KEY_LONGITUDE, longitude.toFloat())
            .apply()
    }

    private fun readSettings(context: Context): Triple<Double, Double, Set<String>> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val latitude = prefs.getFloat(KEY_LATITUDE, 34.62f).toDouble()
        val longitude = prefs.getFloat(KEY_LONGITUDE, 71.97f).toDouble()
        val enabled = prefs.getStringSet(KEY_ENABLED, prayerNames.toSet())
            ?.intersect(prayerNames.toSet()) ?: emptySet()
        return Triple(latitude, longitude, enabled)
    }

    fun restore(context: Context) {
        val (latitude, longitude, enabled) = readSettings(context)
        scheduleNextForEnabled(context, latitude, longitude, enabled)
    }

    fun scheduleNextForEnabled(
        context: Context,
        latitude: Double,
        longitude: Double,
        enabled: Set<String>
    ) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        prayerNames.forEach { name ->
            val pendingIntent = pendingIntent(context, name)
            manager.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        enabled.intersect(prayerNames.toSet()).forEach { name ->
            scheduleNextForPrayer(context, latitude, longitude, name)
        }
    }

    private fun scheduleNextForPrayer(
        context: Context,
        latitude: Double,
        longitude: Double,
        prayerName: String
    ) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val zone = ZoneId.of("Asia/Karachi")
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()

        var targetMillis: Long? = null
        for (dayOffset in 0..1) {
            val date = today.plusDays(dayOffset.toLong())
            val times = PrayerCalculator.calculate(date, latitude, longitude, zone)
            val prayerHours = times.asMap()[prayerName] ?: return
            if (!prayerHours.isFinite()) continue

            val minutes = Math.floor(prayerHours * 60.0 + 0.5).toLong()
            val trigger = date.atStartOfDay().plusMinutes(minutes).atZone(zone).toInstant().toEpochMilli()

            if (trigger > now) {
                targetMillis = trigger
                break
            }
        }

        val triggerAt = targetMillis ?: return
        val operation = pendingIntent(context, prayerName)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !manager.canScheduleExactAlarms()
            ) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            } else {
                manager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }
    }

    private fun pendingIntent(context: Context, prayerName: String): PendingIntent {
        val intent = Intent(context, PrayerAlarmReceiver::class.java)
            .setAction("com.albazi.prayerclock.PRAYER_ALARM.$prayerName")
            .putExtra("prayer", prayerName)
        return PendingIntent.getBroadcast(
            context,
            prayerName.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun scheduleFollowingOccurrence(context: Context, prayerName: String) {
        val (latitude, longitude, enabled) = readSettings(context)
        if (prayerName in enabled) {
            scheduleNextForPrayer(context, latitude, longitude, prayerName)
        }
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("prayer") ?: return
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "prayer_alerts"
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                channelId,
                "Prayer alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when a prayer time begins"
                setSound(alarmSound, audioAttributes)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java)
        val contentIntent = PendingIntent.getActivity(
            context,
            prayerName.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$prayerName time has entered")
            .setContentText("It is time for $prayerName prayer.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(prayerName.hashCode(), notification)
        } catch (_: SecurityException) {
            // The user may have denied notification permission; keep the recurring alarm alive.
        } finally {
            PrayerAlarmScheduler.scheduleFollowingOccurrence(context, prayerName)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerAlarmScheduler.restore(context)
    }
}
