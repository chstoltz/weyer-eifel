package de.weyer_eifel.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.data.Waste
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Erinnerung an die Abfuhr: Die App sieht jeden Abend gegen 18 Uhr nach, ob morgen etwas abgeholt wird. Ohne Server. */
object WasteReminder {
    private const val NAME = "abfall-erinnerung"
    private val zone: ZoneId = ZoneId.of("Europe/Berlin")

    /** Wartezeit bis zum nächsten 18 Uhr. */
    fun delay(now: LocalDateTime = LocalDateTime.now(zone)): Duration {
        val today = now.toLocalDate().atTime(18, 0)
        return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1))
    }

    fun set(context: Context, on: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (!on) { manager.cancelUniqueWork(NAME); return }
        val work = PeriodicWorkRequestBuilder<WasteWorker>(1, TimeUnit.DAYS).setInitialDelay(delay().toMillis(), TimeUnit.MILLISECONDS).build()
        manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, work)
    }

    internal suspend fun run(context: Context) {
        val store = Store(context)
        val loaded = (try { store.fresh(Site.WASTE) } catch (_: Exception) { store.cached(Site.WASTE) }) ?: return
        val kinds = runCatching { Waste.tomorrow(Waste.parse(loaded.text), LocalDate.now(zone), store.strings(Store.WASTE_HIDDEN)) }.getOrDefault(emptyList())
        if (kinds.isNotEmpty()) Reminders.show(context, "abfall", "Morgen wird abgeholt", kinds.joinToString(", "), null, "abfall", "Abfuhr")
    }
}

class WasteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WasteReminder.run(applicationContext)
        return Result.success()
    }
}
