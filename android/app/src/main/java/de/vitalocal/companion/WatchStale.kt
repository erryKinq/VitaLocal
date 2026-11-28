package de.vitalocal.companion

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

/** Warns once when Gadgetbridge has not delivered fresh watch data for [STALE_HOURS]. */
object WatchStale {
    const val STALE_HOURS = 12L

    private const val CHANNEL = "watch-stale"
    private const val NOTIFICATION_ID = 43
    private const val PREFS = "watch_stale"
    private const val NOTIFIED_FOR = "notified_for"
    private const val FETCH_MAX_AGE_MS = 30 * 60 * 1000L
    private const val HOUR_MS = 3_600_000L

    internal enum class Action { NOTIFY, CLEAR, NONE }

    /**
     * Pure decision for one refresh. [fetchedAtMs] guards against stale cached data: an offline
     * phone must not turn an old fetch into a false alarm.
     */
    internal fun decide(lastWatchData: String?, fetchedAtMs: Long, nowMs: Long, notifiedFor: String?): Action {
        val last = lastWatchData ?: return Action.NONE
        val lastMs = runCatching { OffsetDateTime.parse(last).toInstant().toEpochMilli() }.getOrNull()
            ?: return Action.NONE
        if (nowMs - fetchedAtMs > FETCH_MAX_AGE_MS) return Action.NONE
        val ageMs = nowMs - lastMs
        return when {
            ageMs >= STALE_HOURS * HOUR_MS -> if (notifiedFor == last) Action.NONE else Action.NOTIFY
            notifiedFor != null -> Action.CLEAR
            else -> Action.NONE
        }
    }

    fun check(context: Context) {
        val settings = Settings(context)
        if (!settings.isConfigured || settings.dataSource != "gadgetbridge" || !settings.notifyWatchStale) return
        DayRepo.init(context)
        val nowMs = System.currentTimeMillis()
        val day = DayRepo.state.value.view(DayRepo.today)
        val last = day.lastWatchData ?: return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val notifiedFor = prefs.getString(NOTIFIED_FOR, null)
        when (decide(last, day.fetchedAt, nowMs, notifiedFor)) {
            Action.NOTIFY -> {
                if (!canNotify(context)) return
                val hours = Duration.between(OffsetDateTime.parse(last).toInstant(), Instant.ofEpochMilli(nowMs)).toHours()
                notify(context, hours)
                prefs.edit { putString(NOTIFIED_FOR, last) }
            }
            Action.CLEAR -> clear(context)
            Action.NONE -> Unit
        }
    }

    fun clear(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { remove(NOTIFIED_FOR) }
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, tr("Uhr-Sync"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = tr("Meldet, wenn die Uhr länger keine Daten geliefert hat")
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notify(context: Context, hours: Long) {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val text = tr("Ist Bluetooth an und die Uhr mit Gadgetbridge verbunden? Danach synchronisiert sie von selbst.")
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(tr("Keine Uhr-Daten seit {0} h", hours))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }
}
