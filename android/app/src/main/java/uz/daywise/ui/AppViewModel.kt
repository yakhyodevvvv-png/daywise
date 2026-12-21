package uz.daywise.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.daywise.data.AppDatabase
import uz.daywise.data.Expense
import uz.daywise.data.HabitLog
import uz.daywise.data.Task
import uz.daywise.util.Notifier
import uz.daywise.util.NotifySettings
import uz.daywise.util.today
import uz.daywise.widget.Widgets
import java.time.LocalDate

/** A task that was just checked off and is waiting for "How much did you actually spend?". */
data class PendingSpend(val task: Task, val date: String)

data class SettingsState(
    val evening: Boolean, val eveningTime: String,
    val habits: Boolean, val habitsTime: String,
    val taskTimes: Boolean, val budget: Long,
)

/** Who the user is and how much they plan to spend on average. Monthly is also the budget-warning limit. */
data class Profile(val first: String, val last: String, val goal: String, val daily: Long, val monthly: Long) {
    val initials get() = "${first.first()}${last.first()}".uppercase()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()
    private val db = AppDatabase.get(app)
    private val prefs = app.getSharedPreferences("daywise", Context.MODE_PRIVATE)
    private val ns = NotifySettings(app)

    val tasks: StateFlow<List<Task>> = db.tasks().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val expenses: StateFlow<List<Expense>> = db.expenses().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val habitLogs: StateFlow<List<HabitLog>> = db.habits().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _pending = MutableStateFlow<PendingSpend?>(null)
    val pending = _pending.asStateFlow()

    private val _settings = MutableStateFlow(readSettings())
    val settings = _settings.asStateFlow()

    val onboarded: Boolean get() = prefs.getBoolean("onboarded", false)
    fun finishOnboarding() = prefs.edit().putBoolean("onboarded", true).apply()

    private val _profile = MutableStateFlow(readProfile())
    val profile = _profile.asStateFlow()

    private fun readProfile(): Profile? {
        val first = prefs.getString("p_first", null) ?: return null
        return Profile(first, prefs.getString("p_last", "")!!, prefs.getString("p_goal", "")!!, prefs.getLong("p_daily", 0), ns.budget)
    }

    fun saveProfile(p: Profile) = viewModelScope.launch {
        prefs.edit().putString("p_first", p.first).putString("p_last", p.last).putString("p_goal", p.goal).putLong("p_daily", p.daily).apply()
        setBudget(p.monthly)
        _profile.value = readProfile()
        _settings.value = readSettings()
        changed(budget = true)
    }

    init {
        Notifier.createChannels(app)
        viewModelScope.launch {
            Notifier.rescheduleAll(ctx)
            Widgets.refresh(ctx)
        }
    }

    /** Every write ends here: widgets show fresh numbers, budget is checked. */
    private suspend fun changed(budget: Boolean = false) {
        Widgets.refresh(ctx)
        if (budget) Notifier.checkBudget(ctx)
    }

    /* ---------- tasks ---------- */
    fun addTask(title: String, date: String, cost: Long?, category: String, repeating: Boolean, time: String?) = viewModelScope.launch {
        val t = Task(title = title, dueDate = date, estimatedCost = cost, category = category, isRepeating = repeating, dueTime = if (repeating) null else time)
        val id = db.tasks().insert(t)
        Notifier.scheduleTask(ctx, t.copy(id = id))
        changed()
    }

    fun deleteTask(task: Task) = viewModelScope.launch {
        db.tasks().delete(task)
        Notifier.cancelTask(ctx, task.id)
        changed()
    }

    /** Checkbox tapped. Done -> ask how much was spent. Undone -> remove the linked expense. */
    fun toggleTask(task: Task) = viewModelScope.launch {
        if (!task.isDone) {
            db.tasks().update(task.copy(isDone = true))
            Notifier.cancelTask(ctx, task.id)
            val date = if (task.dueDate < today()) today() else task.dueDate
            _pending.value = PendingSpend(task, date)
        } else {
            db.withTransaction {
                db.tasks().update(task.copy(isDone = false))
                db.expenses().deleteForTask(task.id)
            }
            Notifier.scheduleTask(ctx, task.copy(isDone = false))
        }
        changed()
    }

    /** The logic that connects the two tables: a finished task becomes an expense. */
    fun confirmSpend(amount: Long?, category: String) = viewModelScope.launch {
        val p = _pending.value ?: return@launch
        _pending.value = null
        if (amount != null && amount > 0) {
            db.expenses().insert(Expense(amount = amount, category = category, date = p.date, note = p.task.title, taskId = p.task.id))
            changed(budget = true)
        }
    }

    fun dismissSpend() { _pending.value = null }

    /* ---------- expenses ---------- */
    fun addExpense(amount: Long, category: String, date: String, note: String) = viewModelScope.launch {
        db.expenses().insert(Expense(amount = amount, category = category, date = date, note = note))
        changed(budget = true)
    }

    fun deleteExpense(e: Expense) = viewModelScope.launch { db.expenses().delete(e); changed() }

    /* ---------- habits ---------- */
    fun addHabit(title: String, category: String, cost: Long?) = viewModelScope.launch {
        db.tasks().insert(Task(title = title, dueDate = today(), category = category, isRepeating = true, estimatedCost = cost))
        changed()
    }

    fun toggleHabit(task: Task) = viewModelScope.launch {
        val t = today()
        val log = HabitLog(task.id, t)
        if (habitLogs.value.contains(log)) {
            db.withTransaction {
                db.habits().delete(log)
                db.expenses().deleteForTaskOn(task.id, t)
            }
        } else {
            db.habits().insert(log)
            if ((task.estimatedCost ?: 0) > 0) _pending.value = PendingSpend(task, t)
        }
        changed()
    }

    /** A new limit re-arms the 80% / 100% warnings for this month. */
    private fun setBudget(v: Long) {
        if (v != ns.budget) ns.setBudgetLevel(java.time.YearMonth.now().toString(), 0)
        ns.budget = v
    }

    /* ---------- notification settings ---------- */
    private fun readSettings() = SettingsState(ns.evening, ns.eveningTime, ns.habits, ns.habitsTime, ns.taskTimes, ns.budget)

    fun saveSettings(s: SettingsState) = viewModelScope.launch {
        ns.evening = s.evening; ns.eveningTime = s.eveningTime
        ns.habits = s.habits; ns.habitsTime = s.habitsTime
        ns.taskTimes = s.taskTimes; setBudget(s.budget)
        _settings.value = readSettings()
        _profile.value = readProfile()
        Notifier.rescheduleAll(ctx)
        changed(budget = true)
    }

    fun testNotification() = Notifier.show(ctx, 99, Notifier.CH_DAILY, "DayWise", "Bildirishnomalar ishlayapti. Eslatmalar shu yerda chiqadi.")
}

/** Consecutive days ending today (or yesterday, if today isn't done yet). */
fun streakOf(taskId: Long, logs: List<HabitLog>): Int {
    val days = logs.filter { it.taskId == taskId }.map { it.date }.toSet()
    var d = LocalDate.now()
    if (d.toString() !in days) d = d.minusDays(1)
    var n = 0
    while (d.toString() in days) { n++; d = d.minusDays(1) }
    return n
}
