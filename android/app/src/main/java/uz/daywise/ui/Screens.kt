package uz.daywise.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import uz.daywise.R
import uz.daywise.data.Expense
import uz.daywise.data.HabitLog
import uz.daywise.data.Task
import uz.daywise.util.CATEGORIES
import uz.daywise.util.MONTHS
import uz.daywise.util.WEEK
import uz.daywise.util.WEEK_SHORT
import uz.daywise.util.capitalized
import uz.daywise.util.category
import uz.daywise.util.fmt
import uz.daywise.util.niceDate
import uz.daywise.util.som
import uz.daywise.util.today
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

data class AppData(val tasks: List<Task>, val expenses: List<Expense>, val logs: List<HabitLog>, val profile: Profile? = null)
data class AddPreset(val task: Boolean, val date: String)

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
fun pct(part: Long, total: Long): String { if (total <= 0) return "0%"; val p = part * 100.0 / total; return if (p > 0 && p < 1) "<1%" else "${kotlin.math.round(p).toInt()}%" }
fun short(n: Long) = if (n >= 1_000_000) String.format(java.util.Locale.US, "%.1f mln", n / 1_000_000.0).replace(".0 ", " ").replace(",0 ", " ") else fmt(n)
private fun monthName(m: YearMonth) = "${MONTHS[m.monthValue - 1].capitalized()} ${m.year}"

/* ======================= shared layout pieces ======================= */

/** Same list skeleton for every screen: status-bar aware padding, 10dp between rows. */
@Composable
fun ScreenList(content: LazyListScope.() -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 16.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Extra space before a new block so blocks are 22dp apart, rows 10dp. */
private val BlockGap = Modifier.padding(top = 12.dp)

@Composable
fun TopBar(@DrawableRes icon: Int, eyebrow: String, title: String, brush: Brush = Grad, trailing: @Composable RowScope.() -> Unit = {}) {
    val titleStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Ink, letterSpacing = (-0.4).sp)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).shadow(10.dp, RoundedCornerShape(16.dp), spotColor = Accent).clip(RoundedCornerShape(16.dp)).background(brush), contentAlignment = Alignment.Center) {
            Ic(icon, Color.White, 24.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(eyebrow, 12.5.sp, FontWeight.Bold, Ink3, maxLines = 1)
            androidx.compose.foundation.text.BasicText(
                title, style = titleStyle, maxLines = 1, softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(16.sp, 24.sp, 0.5.sp),
            )
        }
        Spacer(Modifier.width(10.dp))
        trailing()
    }
}

@Composable
fun MonthSwitch(month: YearMonth, onMonth: (YearMonth) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        IconButtonSoft(R.drawable.ic_chev_left, { onMonth(month.minusMonths(1)) }, size = 36.dp)
        IconButtonSoft(R.drawable.ic_chev_right, { onMonth(month.plusMonths(1)) }, size = 36.dp)
    }
}

/** One centred main number + two equal stats. */
@Composable
fun Hero(label: String, number: String, unit: String?, stats: List<Pair<String, String>>, brush: Brush = Grad, meter: Float? = null) {
    Column(
        Modifier.fillMaxWidth().shadow(22.dp, RoundedCornerShape(26.dp), spotColor = Accent).clip(RoundedCornerShape(26.dp)).background(brush)
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        T(label, 13.5.sp, FontWeight.SemiBold, Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            T(number, 38.sp, FontWeight.ExtraBold, Color.White)
            if (unit != null) T(" $unit", 16.sp, FontWeight.Bold, Color.White.copy(alpha = 0.8f), Modifier.padding(bottom = 5.dp))
        }
        if (meter != null) {
            val m by animateFloatAsState(meter.coerceIn(0f, 1f), tween(900), label = "heroMeter")
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
                Box(Modifier.fillMaxWidth(m).fillMaxHeight().clip(CircleShape).background(if (meter > 1f) Color(0xFFFFD1D8) else Color.White))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f))) {
            stats.forEachIndexed { i, (k, v) ->
                if (i > 0) Box(Modifier.width(1.dp).height(46.dp).background(Color.White.copy(alpha = 0.25f)).align(Alignment.CenterVertically))
                Column(Modifier.weight(1f).padding(vertical = 10.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T(k, if (stats.size > 2) 11.sp else 12.sp, FontWeight.SemiBold, Color.White.copy(alpha = 0.85f), maxLines = 1)
                    T(v, if (stats.size > 2) 13.5.sp else 15.sp, FontWeight.Bold, Color.White, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun BlockHead(title: String, modifier: Modifier = Modifier, step: Int? = null, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (step != null) {
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(Grad), contentAlignment = Alignment.Center) { T("$step", 13.sp, FontWeight.Bold, Color.White) }
            Spacer(Modifier.width(10.dp))
        }
        T(title, 17.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit) = T(text, 14.sp, FontWeight.Bold, Accent, Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(6.dp))

@Composable
private fun RowCard(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = 68.dp).card(20.dp).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun DeleteBtn(onClick: () -> Unit) = Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
    Ic(R.drawable.ic_trash, Ink3, 18.dp)
}

@Composable
fun TaskRow(t: Task, spent: Long, vm: AppViewModel, modifier: Modifier = Modifier) {
    val c = category(t.category)
    val late = !t.isDone && t.dueDate < today()
    RowCard(modifier) {
        CheckCircle(t.isDone) { vm.toggleTask(t) }
        Spacer(Modifier.width(12.dp)); CatIcon(c); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(t.title, 15.sp, FontWeight.Bold, if (t.isDone) Ink3 else Ink, maxLines = 1, decoration = if (t.isDone) TextDecoration.LineThrough else null)
            val est = if (!t.isDone) t.estimatedCost?.let { " · ~${short(it)}" } ?: "" else ""
            val sub = when { late -> "Kechikkan · ${niceDate(t.dueDate)}"; t.isDone -> "Bajarildi · ${c.title}"; else -> listOfNotNull(t.dueTime, c.title).joinToString(" · ") } + est
            T(sub, 12.5.sp, FontWeight.SemiBold, if (late) Danger else Ink3, maxLines = 1)
        }
        // open tasks show the planned price in the sub-line, so the title keeps its room
        val amt = if (t.isDone && spent > 0) short(spent) else ""
        if (amt.isNotEmpty()) T(amt, 14.sp, FontWeight.ExtraBold, if (t.isDone) Ink else Ink3, Modifier.padding(start = 8.dp))
        DeleteBtn { vm.deleteTask(t) }
    }
}

@Composable
fun ExpenseRow(e: Expense, tasks: List<Task>, vm: AppViewModel, modifier: Modifier = Modifier) {
    val c = category(e.category)
    val task = e.taskId?.let { id -> tasks.firstOrNull { it.id == id } }
    RowCard(modifier) {
        CatIcon(c); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(e.note.ifBlank { task?.title ?: c.title }, 15.sp, FontWeight.Bold, maxLines = 1)
            T(niceDate(e.date) + if (task != null) " · vazifadan" else "", 12.5.sp, FontWeight.SemiBold, Ink3, maxLines = 1)
        }
        T("−${short(e.amount)}", 14.sp, FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
        DeleteBtn { vm.deleteExpense(e) }
    }
}

/* ======================= 0 · BUGUN ======================= */

private data class DayPart(val text: String, @DrawableRes val icon: Int, val brush: Brush)

private fun dayPart(hour: Int) = when (hour) {
    in 5..10 -> DayPart("Xayrli tong", R.drawable.ic_sunrise, Brush.linearGradient(listOf(Color(0xFFFFB86B), Color(0xFFFF7A8A))))
    in 11..16 -> DayPart("Xayrli kun", R.drawable.ic_sun, Brush.linearGradient(listOf(Color(0xFFFFCF5A), Color(0xFFFF9F43))))
    in 17..21 -> DayPart("Xayrli kech", R.drawable.ic_sunset, Brush.linearGradient(listOf(Color(0xFFFF8A65), Color(0xFF8F6BFF))))
    else -> DayPart("Xayrli tun", R.drawable.ic_moon, Brush.linearGradient(listOf(Color(0xFF4C4BB8), Color(0xFF1E1B4B))))
}

@Composable
fun TodayScreen(d: AppData, vm: AppViewModel, onAdd: (String) -> Unit, onSettings: () -> Unit, onProfile: () -> Unit) {
    // device clock, ticking every second
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(1000) } }
    val t = now.toLocalDate().toString()
    var sel by remember { mutableStateOf(t) }
    val part = dayPart(now.hour)

    val todays = d.tasks.filter { !it.isRepeating && (it.dueDate == t || (it.dueDate < t && !it.isDone)) }
    val list = d.tasks.filter { !it.isRepeating && (it.dueDate == sel || (sel == t && it.dueDate < t && !it.isDone)) }
        .sortedWith(compareBy({ it.isDone }, { it.dueTime ?: "99" }, { it.dueDate }))

    ScreenList {
        item {
            TopBar(part.icon, "%02d:%02d · %s, %d-%s".format(now.hour, now.minute, WEEK[now.dayOfWeek.value - 1], now.dayOfMonth, MONTHS[now.monthValue - 1]), d.profile?.let { "${part.text}, ${it.first}" } ?: part.text, part.brush) {
                d.profile?.let { Avatar(it.initials, 42.dp, onProfile); Spacer(Modifier.width(6.dp)) }
                IconButtonSoft(R.drawable.ic_bell, onSettings)
            }
        }
        item {
            val spent = d.expenses.filter { it.date == t }.sumOf { it.amount }
            val daily = d.profile?.daily ?: 0
            val left = daily - spent
            Hero(
                "Bugun sarflandi", fmt(spent), "so'm",
                listOf(
                    (if (left < 0) "Kunlik limitdan oshdi" else "Kunlik limitdan qoldi") to (if (daily > 0) som(kotlin.math.abs(left)) else "—"),
                    "Vazifalar" to "${todays.count { it.isDone }} / ${todays.size}",
                ),
                meter = if (daily > 0) spent.toFloat() / daily else null,
            )
        }
        item { CalendarBlock(d.tasks, sel, t) { sel = it } }
        item {
            BlockHead(if (sel == t) "Bugungi vazifalar" else "${niceDate(sel)} vazifalari", BlockGap) { LinkText("+ Qo'shish") { onAdd(sel) } }
        }
        if (list.isEmpty()) item { EmptyState(R.drawable.ic_calendar, "Bu kunga vazifa yo'q") }
        items(list, key = { it.id }) { task ->
            TaskRow(task, d.expenses.filter { it.taskId == task.id }.sumOf { it.amount }, vm, Modifier.animateItem())
        }
    }
}

@Composable
private fun CalendarBlock(tasks: List<Task>, sel: String, today: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(LocalDate.parse(sel)) }
    val rot by animateFloatAsState(if (open) 180f else 0f, label = "chev")
    Column(BlockGap, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { open = !open; anchor = LocalDate.parse(sel) }.padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                T(monthName(YearMonth.from(anchor)), 17.sp, FontWeight.ExtraBold)
                Ic(R.drawable.ic_chev_down, Ink3, 20.dp, Modifier.rotate(rot))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButtonSoft(R.drawable.ic_chev_left, { anchor = if (open) anchor.minusMonths(1) else anchor.minusWeeks(1) }, size = 36.dp)
                IconButtonSoft(R.drawable.ic_chev_right, { anchor = if (open) anchor.plusMonths(1) else anchor.plusWeeks(1) }, size = 36.dp)
            }
        }
        Column(Modifier.fillMaxWidth().card().padding(10.dp).animateContentSize(tween(400))) {
            Row { WEEK_SHORT.forEach { T(it, 11.sp, FontWeight.Bold, Ink3, Modifier.weight(1f).padding(bottom = 6.dp), align = TextAlign.Center) } }
            val first = if (open) anchor.withDayOfMonth(1) else anchor
            val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
            val weeks = if (open) ((ChronoUnit.DAYS.between(start, anchor.withDayOfMonth(anchor.lengthOfMonth())) / 7) + 1).toInt() else 1
            repeat(weeks) { w ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    repeat(7) { i ->
                        val day = start.plusDays((w * 7 + i).toLong())
                        val k = day.toString()
                        val dayTasks = tasks.filter { !it.isRepeating && it.dueDate == k }
                        val isSel = k == sel
                        val muted = open && day.month != anchor.month
                        Box(
                            Modifier.weight(1f).height(42.dp).padding(horizontal = 2.dp).clip(RoundedCornerShape(13.dp))
                                .then(if (isSel) Modifier.background(Grad) else Modifier)
                                .clickable { onPick(k); anchor = day },
                            contentAlignment = Alignment.Center,
                        ) {
                            T("${day.dayOfMonth}", 15.sp, FontWeight.Bold, when { isSel -> Color.White; k == today -> Accent; muted -> Color(0xFFC6C8DA); else -> Ink })
                            if (dayTasks.isNotEmpty()) Box(
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(5.dp).clip(CircleShape)
                                    .background(if (isSel) Color.White else if (dayTasks.all { it.isDone }) Accent2 else Accent),
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ======================= 1 · XARAJATLAR ======================= */

private data class Group(val cat: uz.daywise.util.Category, val items: List<Expense>, val sum: Long)

private fun groupsOf(list: List<Expense>) = CATEGORIES.map { c ->
    val items = list.filter { it.category == c.id }.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
    Group(c, items, items.sumOf { it.amount })
}.filter { it.sum > 0 }.sortedByDescending { it.sum }

@Composable
fun ExpensesScreen(d: AppData, vm: AppViewModel, month: YearMonth, onMonth: (YearMonth) -> Unit) {
    val list = d.expenses.filter { it.date.startsWith(month.toString()) }
    val total = list.sumOf { it.amount }
    val groups = groupsOf(list)
    ScreenList {
        item { TopBar(R.drawable.ic_wallet, "Xarajatlar", monthName(month)) { MonthSwitch(month, onMonth) } }
        item {
            Row(Modifier.fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                val p = remember(month, total) { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(month, total) { p.animateTo(1f, tween(900)) }
                Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val sw = 15.dp.toPx()
                        drawArc(Ink.copy(alpha = 0.06f), 0f, 360f, false, style = Stroke(sw))
                        var start = -90f
                        groups.forEach { g ->
                            val sweep = 360f * g.sum / total
                            drawArc(g.cat.color, start, (sweep - if (groups.size > 1) 2f else 0f) * p.value, false, style = Stroke(sw))
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        T("Jami", 11.sp, FontWeight.Bold, Ink3); T(short(total), 18.sp, FontWeight.ExtraBold); T("so'm", 11.sp, FontWeight.Bold, Ink3)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (groups.isEmpty()) { T("Bu oyda xarajat yo'q", 15.sp, FontWeight.ExtraBold); T("«Qo'shish» bo'limidan birinchi xarajatni yozing", 13.sp, FontWeight.SemiBold, Ink3) }
                    groups.take(5).forEach { g ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(4.dp)).background(g.cat.color))
                            Spacer(Modifier.width(8.dp))
                            T(g.cat.title, 13.sp, FontWeight.Bold, Ink2, Modifier.weight(1f), maxLines = 1)
                            T(pct(g.sum, total), 13.sp, FontWeight.Bold)
                        }
                    }
                }
            }
        }
        groups.forEach { g ->
            item(key = "h-${g.cat.id}") {
                BlockHead(g.cat.title, BlockGap) { T(som(g.sum), 15.sp, FontWeight.ExtraBold) }
            }
            items(g.items, key = { "e-${it.id}" }) { e -> ExpenseRow(e, d.tasks, vm, Modifier.animateItem()) }
        }
    }
}

/* ======================= 2 · ASOSIY (monthly overview) ======================= */

@Composable
fun HomeScreen(d: AppData, month: YearMonth, onMonth: (YearMonth) -> Unit, onDetails: () -> Unit) {
    val now = YearMonth.now()
    val elapsed = when { month == now -> LocalDate.now().dayOfMonth; month.isAfter(now) -> 0; else -> month.lengthOfMonth() }
    val exps = d.expenses.filter { it.date.startsWith(month.toString()) }
    val total = exps.sumOf { it.amount }
    val prev = d.expenses.filter { it.date.startsWith(month.minusMonths(1).toString()) }.sumOf { it.amount }
    val trend = if (prev > 0) (if (total >= prev) "+" else "−") + "${kotlin.math.abs((total - prev) * 100 / prev)}%" else "—"
    val mt = d.tasks.filter { !it.isRepeating && it.dueDate.startsWith(month.toString()) }
    val md = mt.count { it.isDone }
    val habits = d.tasks.filter { it.isRepeating }
    val hLogs = d.logs.count { l -> l.date.startsWith(month.toString()) && habits.any { it.id == l.taskId } }
    val hp = if (habits.isNotEmpty() && elapsed > 0) minOf(100, hLogs * 100 / (habits.size * elapsed)) else 0
    val planned = mt.filter { it.isDone && it.estimatedCost != null }
    val est = planned.sumOf { it.estimatedCost ?: 0 }
    val act = planned.sumOf { p -> d.expenses.filter { it.taskId == p.id }.sumOf { it.amount } }
    val groups = groupsOf(exps)

    ScreenList {
        item { TopBar(R.drawable.ic_overview, "Oylik ko'rinish", monthName(month)) { MonthSwitch(month, onMonth) } }
        item {
            val limit = d.profile?.monthly ?: 0
            val left = limit - total
            Hero(
                "Shu oyda sarflandi", fmt(total), "so'm",
                listOf(
                    (if (left < 0) "Limitdan oshdi" else "Limitdan qoldi") to (if (limit > 0) short(kotlin.math.abs(left)) else "—"),
                    "Kunlik o'rtacha" to short(if (elapsed > 0) total / elapsed else 0),
                    "O'tgan oyga" to trend,
                ),
                meter = if (limit > 0) total.toFloat() / limit else null,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(R.drawable.ic_today, Accent, "Vazifalar", "$md / ${mt.size}", progress = if (mt.isEmpty()) 0f else md.toFloat() / mt.size)
                    Tile(R.drawable.ic_flame, Color(0xFFFF6B35), "Odatlar bajarildi", "$hp%", progress = hp / 100f)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val diff = act - est
                    Tile(
                        R.drawable.ic_target, Color(0xFF22B07D), "Reja bo'yicha", if (planned.isEmpty()) "—" else short(act),
                        note = when { planned.isEmpty() -> "Narxli vazifa yo'q"; diff > 0 -> "Rejadan ${short(diff)} ko'p"; diff < 0 -> "${short(-diff)} tejaldi"; else -> "Rejaga teng" },
                        noteColor = when { planned.isEmpty() -> Ink3; diff > 0 -> Danger; else -> Color(0xFF16A34A) },
                    )
                    Tile(R.drawable.ic_coin, Color(0xFF3B82F6), "Xarajatlar soni", "${exps.size}", note = "${exps.count { it.taskId != null }} tasi vazifadan")
                }
            }
        }
        item { DailyBars(exps, month) }
        item { BlockHead("Kategoriyalar", BlockGap) { LinkText("Batafsil", onDetails) } }
        item {
            Column(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 6.dp)) {
                if (groups.isEmpty()) T("Bu oyda xarajat yo'q", 14.sp, FontWeight.SemiBold, Ink3, Modifier.padding(vertical = 14.dp))
                groups.forEachIndexed { i, g ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CatIcon(g.cat, 32.dp, 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                T(g.cat.title, 14.5.sp, FontWeight.Bold); T("  ${pct(g.sum, total)}", 12.sp, FontWeight.Bold, Ink3, Modifier.weight(1f))
                                T(fmt(g.sum), 14.sp, FontWeight.ExtraBold)
                            }
                            Meter(g.sum.toFloat() / total, g.cat.color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Meter(progress: Float, color: Color) {
    val p by animateFloatAsState(progress, tween(900), label = "meter")
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Ink.copy(alpha = 0.06f))) {
        Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable
private fun RowScope.Tile(@DrawableRes icon: Int, color: Color, label: String, value: String, progress: Float? = null, note: String? = null, noteColor: Color = Ink3) {
    Column(Modifier.weight(1f).heightIn(min = 128.dp).card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.padding(bottom = 6.dp).size(34.dp).clip(RoundedCornerShape(11.dp)).background(color.tint()), contentAlignment = Alignment.Center) { Ic(icon, color, 20.dp) }
        T(label, 12.5.sp, FontWeight.Bold, Ink3, maxLines = 1)
        T(value, 20.sp, FontWeight.ExtraBold, maxLines = 1)
        if (note != null) T(note, 12.sp, FontWeight.Bold, noteColor, maxLines = 1)
        if (progress != null) { Spacer(Modifier.weight(1f)); Meter(progress, color) }
    }
}

@Composable
private fun DailyBars(exps: List<Expense>, month: YearMonth) {
    val days = month.lengthOfMonth()
    val sums = (1..days).map { day -> exps.filter { it.date == month.atDay(day).toString() }.sumOf { it.amount } }
    val max = maxOf(1L, sums.maxOrNull() ?: 0)
    var selected by remember(month) { mutableStateOf<Int?>(null) }
    val top = sums.indices.maxByOrNull { sums[it] } ?: 0
    fun info(i: Int) = "${i + 1}-${MONTHS[month.monthValue - 1].take(3)}: ${som(sums[i])}"
    val grow = remember(month) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(month) { grow.animateTo(1f, tween(800)) }
    val todayKey = today()
    Column(BlockGap, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BlockHead("Kunlik xarajat") {
            T(selected?.let { info(it) } ?: if (sums.sum() > 0) "Eng ko'p: ${info(top)}" else "", 12.sp, FontWeight.Bold, Ink3, maxLines = 1)
        }
        Column(Modifier.fillMaxWidth().card().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)) {
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                sums.forEachIndexed { i, v ->
                    val isToday = month.atDay(i + 1).toString() == todayKey
                    Box(Modifier.weight(1f).fillMaxHeight().clickable { selected = if (selected == i) null else i }, contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight((v.toFloat() / max * grow.value).coerceAtLeast(0.025f)).clip(RoundedCornerShape(4.dp))
                                .background(when { selected == i -> Accent; isToday -> Accent2; else -> Accent.copy(alpha = 0.22f) }),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(1, 8, 15, 22, days).forEach { T("$it", 11.sp, FontWeight.Bold, Ink3) }
            }
        }
    }
}

/* ======================= 3 · ODATLAR ======================= */

@Composable
fun HabitsScreen(d: AppData, vm: AppViewModel) {
    val t = LocalDate.now()
    val habits = d.tasks.filter { it.isRepeating }
    fun done(id: Long, day: LocalDate) = d.logs.any { it.taskId == id && it.date == day.toString() }
    val doneToday = habits.count { done(it.id, t) }
    val week = if (habits.isEmpty()) 0 else habits.sumOf { h -> (0..6).count { done(h.id, t.minusDays(it.toLong())) } } * 100 / (habits.size * 7)
    val warm = Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF6B6B), Color(0xFFE9488A)))
    ScreenList {
        item { TopBar(R.drawable.ic_flame, "Har kuni", "Odatlar", warm) }
        item { Hero("Bugun bajarildi", "$doneToday / ${habits.size}", null, listOf("Eng uzun streak" to "${habits.maxOfOrNull { streakOf(it.id, d.logs) } ?: 0} kun", "Bu hafta" to "$week%"), warm) }
        item { BlockHead("Mening odatlarim", BlockGap) }
        if (habits.isEmpty()) item { EmptyState(R.drawable.ic_flame, "Hali odat yo'q. Pastdagi + tugmasini bosing") }
        items(habits, key = { it.id }) { h ->
            val c = category(h.category)
            val s = streakOf(h.id, d.logs)
            Column(Modifier.animateItem().fillMaxWidth().card(20.dp).padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckCircle(done(h.id, t)) { vm.toggleHabit(h) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        T(h.title, 15.sp, FontWeight.Bold, maxLines = 1)
                        T(c.title + (h.estimatedCost?.let { " · ~${fmt(it)} so'm" } ?: ""), 12.5.sp, FontWeight.SemiBold, Ink3, maxLines = 1)
                    }
                    Row(
                        Modifier.height(30.dp).clip(CircleShape).background(if (s > 0) Color(0xFFFFF1E6) else Ink.copy(alpha = 0.05f)).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ic(R.drawable.ic_flame, if (s > 0) Color(0xFFFF6B35) else Ink3, 16.dp); Spacer(Modifier.width(4.dp))
                        T("$s kun", 13.sp, FontWeight.ExtraBold, if (s > 0) Color(0xFFC2410C) else Ink3)
                    }
                    DeleteBtn { vm.deleteTask(h) }
                }
                Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (6 downTo 0).forEach { back ->
                        val day = t.minusDays(back.toLong())
                        val on = done(h.id, day)
                        Box(
                            Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(9.dp))
                                .background(if (on) Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF5F6D))) else Brush.linearGradient(listOf(Ink.copy(alpha = 0.05f), Ink.copy(alpha = 0.05f))))
                                .then(if (back == 0) Modifier.border(1.5.dp, Color(0xFFFF6B35), RoundedCornerShape(9.dp)) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) { T(WEEK_SHORT[day.dayOfWeek.value - 1], 10.5.sp, FontWeight.ExtraBold, if (on) Color.White else Ink3) }
                    }
                }
            }
        }
    }
}

/* ======================= 4 · QO'SHISH ======================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(vm: AppViewModel, preset: AddPreset?, onSaved: (goTo: Int, month: YearMonth?) -> Unit) {
    val ctx = LocalContext.current
    var isTask by remember { mutableStateOf(preset?.task ?: true) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("food") }
    var date by remember { mutableStateOf(preset?.date ?: today()) }
    var time by remember { mutableStateOf<String?>(null) }
    var repeat by remember { mutableStateOf(false) }
    var titleErr by remember { mutableStateOf<String?>(null) }
    var amountErr by remember { mutableStateOf<String?>(null) }
    var dateErr by remember { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }

    val t = LocalDate.now()
    val diff = ChronoUnit.DAYS.between(t, LocalDate.parse(date))
    val amt = amount.toLongOrNull()

    fun save() {
        titleErr = null; amountErr = null; dateErr = null
        var ok = true
        if (isTask && title.trim().length < 2) { titleErr = "Nima qilishingizni yozing (kamida 2 ta harf)"; ok = false }
        if (!isTask && (amt == null || amt <= 0)) { amountErr = "Summa bo'sh bo'lishi mumkin emas"; ok = false }
        if (!isTask && date > today()) { dateErr = "Kelajakdagi sanaga xarajat yozib bo'lmaydi"; ok = false }
        if (!ok) return
        if (isTask) {
            vm.addTask(title.trim(), date, amt, cat, repeat, time)
            toast(ctx, if (repeat) "Odat qo'shildi" else "Vazifa qo'shildi")
            onSaved(if (repeat) TAB_HABITS else TAB_TODAY, null)
        } else {
            vm.addExpense(amt!!, cat, date, note.trim())
            toast(ctx, "${som(amt)} xarajat yozildi")
            onSaved(TAB_EXPENSES, YearMonth.from(LocalDate.parse(date)))
        }
    }

    ScreenList {
        item { TopBar(R.drawable.ic_add, "Yangi yozuv", "Nima qo'shamiz?") }
        item { BlockHead("Turini tanlang", step = 1) }
        item {
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KindCard(isTask, R.drawable.ic_today, "Vazifa", "Qilinadigan ish. Bajarilgach xarajat so'raladi.") { isTask = true; titleErr = null; amountErr = null }
                KindCard(!isTask, R.drawable.ic_wallet, "Xarajat", "Pul sarflandi. Hozir yozib qo'yamiz.") {
                    isTask = false; titleErr = null; amountErr = null; if (date > today()) date = today()
                }
            }
        }
        item { BlockHead(if (isTask) "Vazifa haqida" else "Xarajat haqida", BlockGap, step = 2) }
        item {
            Column(Modifier.fillMaxWidth().card().padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                val titleF: @Composable () -> Unit = { Field("Nima qilasiz?", title, { title = it; titleErr = null }, "Masalan: Oziq-ovqat xarid qilish", titleErr) }
                val amountF: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field(if (isTask) "Taxminiy narx" else "Qancha sarfladingiz?", amount, { amount = it; amountErr = null }, "0", amountErr, money = true, hint = if (isTask) "(ixtiyoriy)" else null)
                        QuickRow(listOf(10_000L, 25_000L, 50_000L, 100_000L).map { fmt(it) to (amt == it) }) { i -> amount = listOf(10_000, 25_000, 50_000, 100_000)[i].toString(); amountErr = null }
                        T(if (isTask) "Bajarganingizda aniq summani so'raymiz." else "Majburiy maydon.", 12.5.sp, FontWeight.SemiBold, Ink3)
                    }
                }
                val catF: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { T(if (isTask) "Kategoriya" else "Nimaga sarfladingiz?", 14.sp, FontWeight.Bold); CategoryChips(cat, { cat = it }) }
                }
                val dateF: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T("Qachon?", 14.sp, FontWeight.Bold)
                        val second = if (isTask) "Ertaga" to 1L else "Kecha" to -1L
                        val custom = diff != 0L && diff != second.second
                        QuickRow(listOf("Bugun" to (diff == 0L), second.first to (diff == second.second), (if (custom) niceDate(date) else "Boshqa sana") to custom), icons = mapOf(2 to R.drawable.ic_calendar)) { i ->
                            when (i) { 0 -> date = today(); 1 -> date = t.plusDays(second.second).toString(); else -> showDate = true }
                            dateErr = null
                        }
                        if (isTask && !repeat) QuickRow(listOf((time?.let { "Soat $it" } ?: "Soat qo'shish (eslatma)") to (time != null)), icons = mapOf(0 to R.drawable.ic_bell)) {
                            if (time == null) showTime = true else time = null
                        }
                        if (dateErr != null) T(dateErr!!, 12.5.sp, FontWeight.Bold, Danger)
                    }
                }
                val noteF: @Composable () -> Unit = { Field("Izoh", note, { note = it }, "Masalan: Taksi uyga", hint = "(ixtiyoriy)") }
                val repeatF: @Composable () -> Unit = {
                    Column {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                T("Har kuni takrorlash", 15.sp, FontWeight.Bold)
                                T("Odatlar bo'limiga tushadi va streak hisoblanadi", 12.5.sp, FontWeight.SemiBold, Ink3)
                            }
                            Switch(repeat, { repeat = it }, colors = SwitchDefaults.colors(checkedTrackColor = Accent2, checkedThumbColor = Color.White))
                        }
                    }
                }
                // the fields are ordered like a list of questions for each kind
                if (isTask) { titleF(); dateF(); catF(); amountF(); repeatF() } else { amountF(); catF(); dateF(); noteF() }
            }
        }
        item {
            val parts = listOfNotNull(
                if (isTask) "Vazifa" else "Xarajat", niceDate(date), time?.takeIf { isTask && !repeat }, category(cat).title,
                amt?.let { if (isTask) "~${som(it)}" else som(it) }, if (isTask && repeat) "har kuni" else null,
            )
            T(parts.joinToString(" · "), 13.5.sp, FontWeight.SemiBold, Ink2, Modifier.fillMaxWidth().padding(top = 2.dp), align = TextAlign.Center)
        }
        item { GradientButton(if (isTask) "Vazifani saqlash" else "Xarajatni saqlash", Modifier.fillMaxWidth()) { save() } }
    }

    if (showDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    showDate = false
                }) { T("Tanlash", 15.sp, FontWeight.Bold, Accent) }
            },
            dismissButton = { TextButton({ showDate = false }) { T("Bekor", 15.sp, FontWeight.Bold, Ink2) } },
        ) { DatePicker(st) }
    }
    if (showTime) TimeDialog(time ?: "09:00", { time = it; showTime = false }) { showTime = false }
}

@Composable
private fun RowScope.KindCard(on: Boolean, @DrawableRes icon: Int, title: String, body: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.weight(1f).fillMaxHeight().card().border(if (on) 2.dp else 0.dp, if (on) Accent else Color.Transparent, shape)
            .clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.padding(bottom = 4.dp).size(38.dp).clip(RoundedCornerShape(13.dp)).then(if (on) Modifier.background(Grad) else Modifier.background(Ink.copy(alpha = 0.05f))), contentAlignment = Alignment.Center) {
            Ic(icon, if (on) Color.White else Ink2, 20.dp)
        }
        T(title, 16.sp, FontWeight.ExtraBold)
        T(body, 12.5.sp, FontWeight.SemiBold, Ink3)
    }
}

/** Row of small quick-pick buttons. */
@Composable
fun QuickRow(items: List<Pair<String, Boolean>>, icons: Map<Int, Int> = emptyMap(), onClick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, (label, on) ->
            Row(
                Modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Ink else Ink.copy(alpha = 0.05f)).clickable { onClick(i) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icons[i]?.let { Ic(it, if (on) Color.White else Ink2, 17.dp); Spacer(Modifier.width(6.dp)) }
                T(label, 13.sp, FontWeight.Bold, if (on) Color.White else Ink2, maxLines = 1)
            }
        }
    }
}

/* ---------- notification permission helper (Android 13+) ---------- */
@Composable
fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult(it) }
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else onResult(true)
    }
}
