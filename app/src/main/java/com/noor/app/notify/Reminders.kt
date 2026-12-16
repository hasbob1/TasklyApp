package com.noor.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.noor.app.NoorApplication
import com.noor.app.agent.Reminders
import com.noor.app.data.Prayer
import com.noor.app.data.PrayerProvider
import com.noor.app.data.PrayerTimes
import com.noor.app.data.SettingsStore
import java.time.LocalDate
import java.time.ZoneId

private const val EXTRA_PRAYER = "prayer"
private const val EXTRA_LEAD = "lead"

class ReminderScheduler(private val context: Context) {

    private val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(times: PrayerTimes, date: LocalDate, leadMinutes: Int) {
        cancelAll()
        val zone = ZoneId.systemDefault()
        Prayer.entries.filter { it.isPrayer }.forEach { prayer ->
            val triggerAt = date.atTime(times.times.getValue(prayer))
                .minusMinutes(leadMinutes.toLong())
                .atZone(zone).toInstant().toEpochMilli()
            if (triggerAt > System.currentTimeMillis()) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending(prayer, leadMinutes))
            }
        }
    }

    fun cancelAll() = Prayer.entries.forEach { alarms.cancel(pending(it, 0)) }

    private fun pending(prayer: Prayer, leadMinutes: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_PRAYER, prayer.arabic)
            .putExtra(EXTRA_LEAD, leadMinutes)
        return PendingIntent.getBroadcast(
            context, prayer.ordinal, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(EXTRA_PRAYER) ?: return
        val lead = intent.getIntExtra(EXTRA_LEAD, 0)
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        val text = if (lead > 0) "باقي $lead دقيقة على صلاة $prayer" else "حان الآن موعد صلاة $prayer"
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, NoorApplication.CHANNEL_ID)
            .setContentIntent(openApp)
            .setSmallIcon(com.noor.app.R.drawable.ic_stat_noor)
            .setContentTitle("نور")
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(prayer.hashCode(), notification)
    }
}

class ReminderManager(
    private val settings: SettingsStore,
    private val prayers: PrayerProvider,
    private val scheduler: ReminderScheduler
) : Reminders {

    suspend fun apply() {
        val current = settings.current()
        if (current.reminders) {
            scheduler.schedule(prayers.today(), LocalDate.now(), current.leadMinutes)
        } else {
            scheduler.cancelAll()
        }
    }

    override suspend fun setEnabled(enabled: Boolean) {
        settings.update { it.copy(reminders = enabled) }
        apply()
    }
}
