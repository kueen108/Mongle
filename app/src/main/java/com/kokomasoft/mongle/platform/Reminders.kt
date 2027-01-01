package com.kokomasoft.mongle.platform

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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.tr
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object Reminders {
    private const val WORK = "pet_reminder"
    private const val TRIP = "trip_back"

    fun schedule(context: Context, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (on) wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.HOURS).setInitialDelay(1, TimeUnit.HOURS).build())
        else wm.cancelUniqueWork(WORK)
    }

    fun trip(context: Context, at: Long?) {
        val wm = WorkManager.getInstance(context)
        if (at == null) { wm.cancelUniqueWork(TRIP); return }
        // 한밤중에 돌아오면 아침 9시에 알린다.
        val back = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        val tell = when {
            back.hour < 9 -> back.withHour(9).withMinute(0)
            back.hour > 21 -> back.plusDays(1).withHour(9).withMinute(0)
            else -> back
        }
        val wait = (tell.toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0)
        wm.enqueueUniqueWork(TRIP, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<TripWorker>().setInitialDelay(wait, TimeUnit.MILLISECONDS).build())
    }
}

/** 한 시간에 한 번 펫 상태를 계산해 보고, 정말 필요할 때만 조용히 알린다. */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val c = applicationContext
        val saved = PetStore(c).load() ?: return Result.success()
        val now = System.currentTimeMillis()
        // 밤에는 보내지 않고, 한 번 보내면 6시간은 쉰다.
        if (!saved.settings.notify || LocalTime.now().hour !in 9..21) return Result.success()
        val prefs = c.getSharedPreferences("reminder", Context.MODE_PRIVATE)
        // A letter whose day has come is told once, on that day.
        val today = Moment(now).day.toString()
        Letters.due(saved, today).lastOrNull { it.opens == today && it.at > prefs.getLong("letter", 0) }?.let { l ->
            if (notify(c, 4, saved.name, tr("맡아 둔 편지를 돌려줄 날이에요. 예전의 내가 보낸 편지예요."))) prefs.edit().putLong("letter", l.at).putLong("last", now).apply()
            return Result.success()
        }
        if (now - prefs.getLong("last", 0) < TimeUnit.HOURS.toMillis(6)) return Result.success()

        val p = PetEngine.tick(saved, now)
        val text = when {
            p.sleeping || p.trip != null -> return Result.success()
            p.fullness < 25f -> tr("배에서 꼬르륵 소리가 나요. 맘마…")
            p.clean < 22f -> tr("조금 꼬질꼬질해졌어요. 씻겨 주세요!")
            p.joy < 28f -> tr("심심해서 데굴데굴 구르고 있어요.")
            else -> return Result.success()
        }
        if (notify(c, 1, p.name, text)) prefs.edit().putLong("last", now).apply()
        return Result.success()
    }
}

/** 여행에서 돌아온 시각에 한 번 알린다. */
class TripWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val p = PetStore(applicationContext).load() ?: return Result.success()
        val trip = p.trip
        if (trip != null && p.settings.notify) notify(applicationContext, 3, p.name, tr("{0}에서 돌아왔어요. 엽서를 써 왔대요!", trip.place.label))
        return Result.success()
    }
}

/** 보냈으면 true. 권한이 없으면 조용히 넘어간다. */
private fun notify(c: Context, id: Int, title: String, text: String): Boolean {
    if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false

    c.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel("care", tr("돌봄 알림"), NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    NotificationManagerCompat.from(c).notify(
        id,
        NotificationCompat.Builder(c, "care").setSmallIcon(R.drawable.ic_stat_pet).setContentTitle(title).setContentText(text)
            .setColor(0xFFE77B8E.toInt()).setContentIntent(open).setAutoCancel(true).build(),
    )
    return true
}
