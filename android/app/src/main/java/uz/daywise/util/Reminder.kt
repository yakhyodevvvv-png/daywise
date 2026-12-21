package uz.daywise.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import uz.daywise.MainActivity
import uz.daywise.R
import uz.daywise.data.AppDatabase
import uz.daywise.data.Task
import uz.daywise.widget.Widgets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.YearMonth

/** User-chosen notification settings, kept in SharedPreferences. */
class NotifySettings(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("daywise", Context.MODE_PRIVATE)
    var evening: Boolean get() = p.getBoolean("n_evening", true); set(v) = p.edit().putBoolean("n_evening", v).apply()
    var eveningTime: String get() = p.getString("n_evening_t", "20:00")!!; set(v) = p.edit().putString("n_evening_t", v).apply()
    var habits: Boolean get() = p.getBoolean("n_habits", true); set(v) = p.edit().putBoolean("n_habits", v).apply()
    var habitsTime: String get() = p.getString("n_habits_t", "21:00")!!; set(v) = p.edit().putString("n_habits_t", v).apply()
    var taskTimes: Boolean get() = p.getBoolean("n_tasks", true); set(v) = p.edit().putBoolean("n_tasks", v).apply()
    /** Monthly budget in so'm, 0 = no limit. */
    var budget: Long get() = p.getLong("n_budget", 0); set(v) = p.edit().putLong("n_budget", v).apply()
    fun budgetLevel(month: String) = p.getInt("n_budget_lvl_$month", 0)
    fun setBudgetLevel(month: String, lvl: Int) = p.edit().putInt("n_budget_lvl_$month", lvl).apply()
}

object Notifier {
    const val CH_DAILY = "daily"
    const val CH_TASK = "task"
    const val CH_BUDGET = "budget"

    const val ACTION_EVENING = "uz.daywise.EVENING"
    const val ACTION_HABITS = "uz.daywise.HABITS"
    const val ACTION_TASK = "uz.daywise.TASK"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_DAILY, "Kunlik eslatmalar", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_TASK, "Vazifa vaqti", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_BUDGET, "Byudjet ogohlantirishi", NotificationManager.IMPORTANCE_HIGH))
    }

    fun show(context: Context, id: Int, channel: String, title: String, text: String, icon: Int = R.drawable.ic_bell) {
        createChannels(context)
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(icon)
            .setColor(0xFFC6F432.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) { }
    }

    /* ---------------- scheduling ---------------- */

    private fun alarm(context: Context, action: String, code: Int, extraId: Long = 0) = PendingIntent.getBroadcast(
        context, code,
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra("id", extraId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun at(context: Context, millis: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    private fun nextDaily(time: String): Long {
        val t = LocalTime.parse(time)
        var dt = LocalDate.now().atTime(t)
        if (!dt.isAfter(LocalDateTime.now())) dt = dt.plusDays(1)
        return dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** (Re)schedules the two daily reminders according to the settings. */
    fun scheduleDaily(context: Context) {
        val s = NotifySettings(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val ev = alarm(context, ACTION_EVENING, 1)
        val hb = alarm(context, ACTION_HABITS, 2)
        if (s.evening) at(context, nextDaily(s.eveningTime), ev) else am.cancel(ev)
        if (s.habits) at(context, nextDaily(s.habitsTime), hb) else am.cancel(hb)
    }

    fun scheduleTask(context: Context, task: Task) {
        val pi = alarm(context, ACTION_TASK, 1000 + task.id.toInt(), task.id)
        val time = task.dueTime
        if (task.isDone || task.isRepeating || time == null || !NotifySettings(context).taskTimes) {
            context.getSystemService(AlarmManager::class.java).cancel(pi); return
        }
        val dt = LocalDate.parse(task.dueDate).atTime(LocalTime.parse(time))
        if (dt.isBefore(LocalDateTime.now())) return
        at(context, dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    fun cancelTask(context: Context, taskId: Long) =
        context.getSystemService(AlarmManager::class.java).cancel(alarm(context, ACTION_TASK, 1000 + taskId.toInt(), taskId))

    suspend fun rescheduleAll(context: Context) {
        scheduleDaily(context)
        AppDatabase.get(context).tasks().all().forEach { scheduleTask(context, it) }
    }

    /** Budget warning at 80% and 100% of the monthly limit, once per level per month. */
    suspend fun checkBudget(context: Context) {
        val s = NotifySettings(context)
        if (s.budget <= 0) return
        val month = YearMonth.now().toString()
        val total = AppDatabase.get(context).expenses().monthTotal(month)
        val pct = total * 100 / s.budget
        val lvl = when { pct >= 100 -> 2; pct >= 80 -> 1; else -> 0 }
        if (lvl > s.budgetLevel(month)) {
            s.setBudgetLevel(month, lvl)
            val text = if (lvl == 2) "Oylik limit tugadi: ${som(total)} / ${som(s.budget)}. Xarajatlarni kamaytiring."
            else "Oylik limitning ${pct}% ishlatildi: ${som(total)} / ${som(s.budget)}."
            show(context, 30, CH_BUDGET, if (lvl == 2) "Byudjetdan oshdingiz" else "Byudjet tugayapti", text, R.drawable.ic_wallet)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(context)
                val today = today()
                when (intent.action) {
                    Notifier.ACTION_EVENING -> {
                        val open = db.tasks().countOpen(today)
                        if (open > 0) Notifier.show(context, 10, Notifier.CH_DAILY, "Kun yakunlanmoqda", "Bugun $open ta vazifa bajarilmagan. Ko'rib chiqing!", R.drawable.ic_today)
                        Notifier.scheduleDaily(context)
                    }
                    Notifier.ACTION_HABITS -> {
                        val logs = db.habits().all().filter { it.date == today }.map { it.taskId }.toSet()
                        val left = db.tasks().all().filter { it.isRepeating && it.id !in logs }
                        if (left.isNotEmpty()) {
                            val names = left.take(2).joinToString(", ") { it.title } + if (left.size > 2) " va yana ${left.size - 2} ta" else ""
                            Notifier.show(context, 11, Notifier.CH_DAILY, "Streak uzilmasin", "Bugun bajarilmagan odatlar: $names", R.drawable.ic_flame)
                        }
                        Notifier.scheduleDaily(context)
                    }
                    Notifier.ACTION_TASK -> {
                        val task = db.tasks().byId(intent.getLongExtra("id", 0))
                        if (task != null && !task.isDone) {
                            val cost = task.estimatedCost?.let { " · taxminan ${som(it)}" } ?: ""
                            Notifier.show(context, 1000 + task.id.toInt(), Notifier.CH_TASK, "Vaqt bo'ldi: ${task.title}", "${task.dueTime}$cost", R.drawable.ic_calendar)
                        }
                    }
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Notifier.rescheduleAll(context)
                }
                Widgets.refresh(context)
            } finally {
                result.finish()
            }
        }
    }
}
