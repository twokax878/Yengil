package com.yengil.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import java.util.Calendar

object Notify {
    private const val CH = "yengil"
    const val ACT = "com.yengil.app.ALARM"
    // (tur, soat, daqiqa) — tur: 0 ovqat, 1 suv, 2 tarozi
    val reminders = listOf(
        Triple(0, 8, 30), Triple(0, 13, 0), Triple(0, 19, 0),
        Triple(1, 11, 0), Triple(1, 15, 0), Triple(1, 18, 0),
        Triple(2, 8, 15)
    )
    fun quiet(hour: Int) = hour >= 22 || hour < 8
    var hourNow: () -> Int = { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    fun channel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Eslatmalar", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun pi(c: Context, code: Int, kind: Int, idx: Int, flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(c, code,
            Intent(c, AlarmReceiver::class.java).setAction(ACT).putExtra("kind", kind).putExtra("idx", idx),
            flag or PendingIntent.FLAG_IMMUTABLE)

    private fun set(c: Context, at: Long, code: Int, kind: Int, idx: Int) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, code, kind, idx, PendingIntent.FLAG_UPDATE_CURRENT)!!)
    }
    private fun cancel(c: Context, code: Int, kind: Int, idx: Int) {
        val p = pi(c, code, kind, idx, PendingIntent.FLAG_NO_CREATE) ?: return
        c.getSystemService(AlarmManager::class.java).cancel(p); p.cancel()
    }

    // Kind 9: ovqatdan keyin sayr. Kod = 10_000 + mealId
    fun scheduleWalk(c: Context, mealId: Long) {
        if (!Graph.prefs.walkNotify) return
        set(c, System.currentTimeMillis() + 10 * 60_000L, 10_000 + mealId.toInt(), 9, 0)
    }
    fun cancelWalk(c: Context, mealId: Long) = cancel(c, 10_000 + mealId.toInt(), 9, 0)

    // Kind 8: qadam sensorini fon rejimida o'qish (har 20 daqiqada). Kod 200.
    fun scheduleSteps(c: Context) = set(c, System.currentTimeMillis() + 20 * 60_000L, 200, 8, 0)

    fun nextTime(h: Int, m: Int): Long {
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
    fun enabled(kind: Int) = when (kind) { 0 -> Graph.prefs.remindFood; 1 -> Graph.prefs.remindWater; else -> Graph.prefs.remindWeigh }

    fun reschedule(c: Context, i: Int) {
        val (k, h, m) = reminders[i]
        if (enabled(k)) set(c, nextTime(h, m), 100 + i, k, i)
    }

    fun scheduleReminders(c: Context) {
        reminders.forEachIndexed { i, (k, h, m) ->
            if (enabled(k)) set(c, nextTime(h, m), 100 + i, k, i) else cancel(c, 100 + i, k, i)
        }
    }

    fun show(c: Context, id: Int, title: String, text: String) {
        channel(c)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CH).setSmallIcon(R.drawable.ic_notif).setContentTitle(title)
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).build()
        try { c.getSystemService(NotificationManager::class.java).notify(id, n) } catch (e: SecurityException) { }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val kind = i.getIntExtra("kind", -1); val idx = i.getIntExtra("idx", 0)
        if (kind == 8) {
            Notify.scheduleSteps(c)
            val pr = goAsync()
            StepTracker.sample(c) { pr?.finish() }
            return
        }
        val hour = Notify.hourNow()
        if (kind == 9) {
            if (Graph.prefs.walkNotify && !Notify.quiet(hour))
                Notify.show(c, 9, "Yengil sayr vaqti", "Ovqatdan keyin 10–15 daqiqa tinch sayr qilish o'zingizni yengil his qilishga yordam beradi.")
            return
        }
        val (k, h, m) = Notify.reminders.getOrNull(idx) ?: return
        Notify.reschedule(c, idx)
        if (!Notify.enabled(k) || Notify.quiet(hour)) return
        when (k) {
            0 -> Notify.show(c, 100 + idx, "Ovqat vaqti", "Ovqatingizni suratga oling yoki kundalikka yozing.")
            1 -> Notify.show(c, 100 + idx, "Suv vaqti", "Bir stakan suv iching.")
            else -> Notify.show(c, 100 + idx, "Tarozi", "Bugun vazningizni yozib qo'ying.")
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Notify.scheduleReminders(c); Notify.scheduleSteps(c)
    }
}
