package de.weyer_eifel.app.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.weyer_eifel.app.MainActivity
import de.weyer_eifel.app.R
import de.weyer_eifel.app.data.Event
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Erinnerung an einen Termin: eine Mitteilung auf dem Gerät, ohne Server. */
object Reminders {
    const val LINK = "link"
    private const val CHANNEL = "termine"
    private val zone: ZoneId = ZoneId.of("Europe/Berlin")

    /** Wann erinnert wird: am Vortag um 18 Uhr. */
    fun moment(event: Event): LocalDateTime = event.day.minusDays(1).atTime(LocalTime.of(18, 0))

    /** Verzögerung bis zur Erinnerung; null, wenn der Zeitpunkt schon vorbei ist. */
    fun delay(event: Event, now: LocalDateTime = LocalDateTime.now(zone)): Duration? {
        val start = event.time ?: event.day.atStartOfDay()
        if (!start.isAfter(now)) return null
        val at = moment(event)
        // Vortag schon vorbei, Termin aber noch nicht: gleich erinnern
        return if (at.isAfter(now)) Duration.between(now, at) else Duration.ZERO
    }

    fun text(event: Event): String {
        val day = event.day.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY))
        val time = event.time?.format(DateTimeFormatter.ofPattern("H:mm")).let { if (it == null) "" else ", $it Uhr" }
        return listOf(day + time, event.venue).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun name(id: String) = "termin-$id"

    /** Erinnerung einplanen; false, wenn der Termin schon begonnen hat. */
    fun schedule(context: Context, event: Event): Boolean {
        val delay = delay(event) ?: return false
        val data = Data.Builder().putString("title", event.title).putString("text", text(event)).putString(LINK, event.link).putString("id", event.id).build()
        val work = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS).setInputData(data).build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(event.id), ExistingWorkPolicy.REPLACE, work)
        return true
    }

    fun cancel(context: Context, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(id))
    }

    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")                       // geprüft über allowed()
    fun show(context: Context, id: String, title: String, text: String, link: String?, channel: String = CHANNEL, channelName: String = "Termine") {
        if (!allowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(channel, channelName, NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra(LINK, link)
        val pending = PendingIntent.getActivity(context, id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(id.hashCode(), notification) } catch (_: SecurityException) { }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val title = inputData.getString("title") ?: return Result.success()
        Reminders.show(applicationContext, inputData.getString("id").orEmpty(), title, inputData.getString("text").orEmpty(), inputData.getString(Reminders.LINK))
        return Result.success()
    }
}
