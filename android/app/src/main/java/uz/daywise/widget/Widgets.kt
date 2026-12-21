package uz.daywise.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import uz.daywise.MainActivity
import uz.daywise.R
import uz.daywise.data.AppDatabase
import uz.daywise.data.HabitLog
import uz.daywise.ui.streakOf
import uz.daywise.util.MONTHS
import uz.daywise.util.NotifySettings
import uz.daywise.util.WEEK
import uz.daywise.util.capitalized
import uz.daywise.util.category
import uz.daywise.util.fmt
import uz.daywise.util.today
import java.time.LocalDate
import java.time.YearMonth

/** Home-screen widgets. They read Room directly, so they stay in sync with the app. */
object Widgets {
    suspend fun refresh(context: Context) {
        runCatching {
            TodayWidget().updateAll(context)
            MonthWidget().updateAll(context)
            HabitsWidget().updateAll(context)
        }
    }
}

private val White = ColorProvider(Color.White)
private val WhiteSoft = ColorProvider(Color(0xD9FFFFFF))
private val Ink = ColorProvider(Color(0xFFF2F3F5))
private val Ink3 = ColorProvider(Color(0xFF8A8F98))
private val Accent = ColorProvider(Color(0xFFC6F432))

@Composable
private fun Label(text: String, color: ColorProvider, size: Int = 13, bold: Boolean = false, maxLines: Int = 1, modifier: GlanceModifier = GlanceModifier) =
    Text(text, modifier, style = TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium), maxLines = maxLines)

@Composable
private fun Icon(res: Int, tint: ColorProvider, size: Int = 18) =
    Image(ImageProvider(res), null, GlanceModifier.size(size.dp), colorFilter = ColorFilter.tint(tint))

private val openApp get() = actionStartActivity<MainActivity>()

/* ======================= 1. BUGUN ======================= */

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.get(context)
        val t0 = db.tasks().all(); val e0 = db.expenses().all()
        provideContent {
            val tasks by db.tasks().observeAll().collectAsState(t0)
            val exps by db.expenses().observeAll().collectAsState(e0)
            val t = today()
            val todays = tasks.filter { !it.isRepeating && (it.dueDate == t || (it.dueDate < t && !it.isDone)) }
            val open = todays.filter { !it.isDone }.sortedBy { it.dueTime ?: "99" }
            val spent = exps.filter { it.date == t }.sumOf { it.amount }
            val d = LocalDate.now()

            Column(
                GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg_grad)).cornerRadius(24.dp).padding(16.dp).clickable(openApp),
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(R.drawable.ic_today, White, 18)
                    Spacer(GlanceModifier.width(6.dp))
                    Label("Bugun · ${WEEK[d.dayOfWeek.value - 1]}", WhiteSoft, 12, true, modifier = GlanceModifier.defaultWeight())
                    Label("${todays.count { it.isDone }} / ${todays.size}", White, 12, true)
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Label(fmt(spent), White, 26, true)
                    Spacer(GlanceModifier.width(4.dp))
                    Label("so'm sarflandi", WhiteSoft, 12)
                }
                Spacer(GlanceModifier.height(10.dp))
                if (open.isEmpty()) {
                    Label("Bugungi vazifalar bajarildi", WhiteSoft, 13)
                } else {
                    open.take(3).forEach { task ->
                        Row(
                            GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(GlanceModifier.size(16.dp).background(ImageProvider(R.drawable.widget_check_off))) {}
                            Spacer(GlanceModifier.width(8.dp))
                            Label(task.title, White, 13, modifier = GlanceModifier.defaultWeight())
                            val tail = task.dueTime ?: task.estimatedCost?.let { "~${fmt(it)}" }
                            if (tail != null) Label(tail, WhiteSoft, 12)
                        }
                    }
                    if (open.size > 3) Label("+ yana ${open.size - 3} ta", WhiteSoft, 12)
                }
            }
        }
    }
}

/* ======================= 2. OYLIK ======================= */

class MonthWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.get(context)
        val e0 = db.expenses().all()
        val budget = NotifySettings(context).budget
        provideContent {
            val exps by db.expenses().observeAll().collectAsState(e0)
            val ym = YearMonth.now()
            val list = exps.filter { it.date.startsWith(ym.toString()) }
            val total = list.sumOf { it.amount }
            val avg = total / LocalDate.now().dayOfMonth
            val top = list.groupBy { it.category }.mapValues { (_, v) -> v.sumOf { it.amount } }.maxByOrNull { it.value }

            Column(
                GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg_light)).cornerRadius(24.dp).padding(16.dp).clickable(openApp),
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(R.drawable.ic_overview, Accent, 18)
                    Spacer(GlanceModifier.width(6.dp))
                    Label("${MONTHS[ym.monthValue - 1].capitalized()} oyi", Ink3, 12, true)
                }
                Spacer(GlanceModifier.height(6.dp))
                Label(fmt(total), Ink, 26, true)
                Label("so'm sarflandi", Ink3, 12)
                Spacer(GlanceModifier.height(10.dp))
                if (budget > 0) {
                    val p = (total.toFloat() / budget).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = p,
                        modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                        color = ColorProvider(if (total > budget) Color(0xFFFF5A5F) else Color(0xFFC6F432)),
                        backgroundColor = ColorProvider(Color(0x14FFFFFF)),
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    Label("Limit: ${fmt(budget)} · ${(total * 100 / budget)}%", Ink3, 12, true)
                } else {
                    Label("Kunlik o'rtacha: ${fmt(avg)}", Ink3, 12, true)
                }
                if (top != null) Label("Ko'p: ${category(top.key).title} · ${fmt(top.value)}", Ink3, 12)
            }
        }
    }
}

/* ======================= 3. ODATLAR (interactive) ======================= */

private val HabitKey = ActionParameters.Key<Long>("habit")

class HabitsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDatabase.get(context)
        val t0 = db.tasks().all(); val l0 = db.habits().all()
        provideContent {
            val tasks by db.tasks().observeAll().collectAsState(t0)
            val logs by db.habits().observeAll().collectAsState(l0)
            val t = today()
            val habits = tasks.filter { it.isRepeating }
            val done = habits.count { h -> logs.any { it.taskId == h.id && it.date == t } }

            Column(
                GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg_warm)).cornerRadius(24.dp).padding(16.dp),
            ) {
                Row(GlanceModifier.fillMaxWidth().clickable(openApp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(R.drawable.ic_flame, White, 18)
                    Spacer(GlanceModifier.width(6.dp))
                    Label("Odatlar", White, 13, true, modifier = GlanceModifier.defaultWeight())
                    Label("$done / ${habits.size} bugun", WhiteSoft, 12, true)
                }
                Spacer(GlanceModifier.height(8.dp))
                if (habits.isEmpty()) Label("Ilovada odat qo'shing", WhiteSoft, 13, modifier = GlanceModifier.clickable(openApp))
                habits.take(4).forEach { h ->
                    val on = logs.any { it.taskId == h.id && it.date == t }
                    Row(
                        GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clickable(actionRunCallback<ToggleHabitAction>(actionParametersOf(HabitKey to h.id))),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            GlanceModifier.size(20.dp).background(ImageProvider(if (on) R.drawable.widget_check_on else R.drawable.widget_check_off)),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(R.drawable.ic_check, ColorProvider(Color(0xFF0E0F12)), 14) }
                        Spacer(GlanceModifier.width(8.dp))
                        Label(h.title, White, 13, modifier = GlanceModifier.defaultWeight())
                        Label("${streakOf(h.id, logs)} kun", WhiteSoft, 12, true)
                    }
                }
            }
        }
    }
}

/** Tapping a habit in the widget marks it done for today (or undoes it). */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[HabitKey] ?: return
        val dao = AppDatabase.get(context).habits()
        val log = HabitLog(id, today())
        if (dao.all().contains(log)) dao.delete(log) else dao.insert(log)
        HabitsWidget().updateAll(context)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }
class MonthWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MonthWidget() }
class HabitsWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = HabitsWidget() }
