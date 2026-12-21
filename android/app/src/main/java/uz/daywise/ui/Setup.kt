package uz.daywise.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.daywise.R
import uz.daywise.util.fmt

data class Goal(val id: String, val title: String, @DrawableRes val icon: Int, val color: Color)

val GOALS = listOf(
    Goal("save", "Pul tejash", R.drawable.ic_coin, Color(0xFF22B07D)),
    Goal("control", "Xarajatni nazorat qilish", R.drawable.ic_wallet, Color(0xFF3B82F6)),
    Goal("plan", "Kunni rejalash", R.drawable.ic_calendar, Color(0xFF6D5BFF)),
    Goal("habit", "Odat shakllantirish", R.drawable.ic_flame, Color(0xFFFF6B35)),
)
fun goalTitle(id: String) = GOALS.firstOrNull { it.id == id }?.title ?: ""

private val NAME_RE = Regex("^[\\p{L}'ʻʼ‘’ -]{2,30}$")
private fun cleanName(v: String) = v.trim().replace(Regex("\\s+"), " ")
    .split(" ").joinToString(" ") { w -> w.split("-").joinToString("-") { it.replaceFirstChar(Char::uppercaseChar) } }
private fun nameErr(v: String, what: String) = if (NAME_RE.matches(v.trim())) null else "$what yozing (faqat harflar, kamida 2 ta)"

/** Holds the daily/monthly pair: typing one fills the other (x30) until the other is edited by hand. */
private class Amounts(daily: String, monthly: String) {
    var daily by mutableStateOf(daily)
    var monthly by mutableStateOf(monthly)
    var dErr by mutableStateOf<String?>(null)
    var mErr by mutableStateOf<String?>(null)
    private var dTouched = daily.isNotEmpty()
    private var mTouched = monthly.isNotEmpty()
    fun typeDaily(v: String) { daily = v; dTouched = true; dErr = null; mErr = null; if (!mTouched) monthly = v.toLongOrNull()?.let { (it * 30).toString() } ?: "" }
    fun typeMonthly(v: String) { monthly = v; mTouched = true; dErr = null; mErr = null; if (!dTouched) daily = v.toLongOrNull()?.let { (it / 30).toString() } ?: "" }
    fun validate(): Boolean {
        val d = daily.toLongOrNull() ?: 0; val m = monthly.toLongOrNull() ?: 0
        dErr = if (d <= 0) "Kunlik summani yozing" else null
        mErr = when { m <= 0 -> "Oylik summani yozing"; d > 0 && m < d -> "Oylik summa kunlikdan kam bo'lmasin"; else -> null }
        return dErr == null && mErr == null
    }
}

@Composable
private fun AmountFields(a: Amounts, row: Boolean) {
    val d: @Composable (Modifier) -> Unit = { m -> Box(m) { Field(if (row) "Kuniga" else "Kuniga o'rtacha", a.daily, a::typeDaily, "Masalan: 50 000", a.dErr, money = true) } }
    val mo: @Composable (Modifier) -> Unit = { m -> Box(m) { Field(if (row) "Oyiga" else "Oyiga o'rtacha", a.monthly, a::typeMonthly, "Masalan: 1 500 000", a.mErr, money = true) } }
    if (row) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { d(Modifier.weight(1f)); mo(Modifier.weight(1f)) }
    else { d(Modifier); mo(Modifier); T("Kunlik summani yozsangiz, oylik o'zi hisoblanadi.", 12.5.sp, FontWeight.SemiBold, Ink3) }
}

@Composable
private fun GoalGrid(selected: String?, error: String?, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GOALS.chunked(2).forEach { pair ->
            Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { g ->
                    val on = g.id == selected
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 54.dp).clip(shape).background(if (on) Color.White else Ink.copy(alpha = 0.045f))
                            .border(1.5.dp, if (on) Accent else if (error != null) Danger.copy(alpha = 0.5f) else Color.Transparent, shape)
                            .clickable { onPick(g.id) }.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(g.color.tint()), contentAlignment = Alignment.Center) { Ic(g.icon, g.color, 18.dp) }
                        Spacer(Modifier.width(8.dp))
                        T(g.title, 13.sp, FontWeight.Bold, if (on) Ink else Ink2, maxLines = 2)
                    }
                }
            }
        }
        if (error != null) T(error, 12.5.sp, FontWeight.Bold, Danger)
    }
}

/* ======================= first launch: name, then goal + budget ======================= */

@Composable
fun SetupScreen(vm: AppViewModel, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var first by rememberSaveable { mutableStateOf("") }
    var last by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf<String?>(null) }
    var firstErr by rememberSaveable { mutableStateOf<String?>(null) }
    var lastErr by rememberSaveable { mutableStateOf<String?>(null) }
    var goalErr by rememberSaveable { mutableStateOf<String?>(null) }
    val amounts = androidx.compose.runtime.remember { Amounts("", "") }
    BackHandler(step == 1) { step = 0 }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(2) { i ->
                val w by animateDpAsState(if (i == step) 26.dp else 8.dp, tween(400), label = "dot")
                Box(Modifier.padding(end = 7.dp).height(8.dp).width(w).clip(CircleShape).background(if (i == step) Accent else Ink.copy(alpha = 0.15f)))
            }
            Spacer(Modifier.weight(1f))
            if (step == 1) T("Orqaga", 14.sp, FontWeight.Bold, Ink2, Modifier.clip(RoundedCornerShape(10.dp)).clickable { step = 0 }.padding(8.dp))
        }
        AnimatedContent(
            step, Modifier.weight(1f),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(450)) { it * dir } + fadeIn()) togetherWith (slideOutHorizontally(tween(450)) { -it * dir } + fadeOut())
            },
            label = "setup",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(58.dp).clip(RoundedCornerShape(20.dp)).background(Grad), contentAlignment = Alignment.Center) {
                    Ic(if (s == 0) R.drawable.ic_sparkle else R.drawable.ic_target, Color.White, 30.dp)
                }
                if (s == 0) {
                    T("Keling, tanishaylik", 28.sp, FontWeight.ExtraBold)
                    T("Ilova sizga ismingiz bilan murojaat qiladi.", 15.sp, FontWeight.Medium, Ink2)
                    Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Field("Ismingiz", first, { first = it; firstErr = null }, "Masalan: Aziz", firstErr)
                        Field("Familiyangiz", last, { last = it; lastErr = null }, "Masalan: Karimov", lastErr)
                    }
                } else {
                    T("${cleanName(first)}, maqsadingiz nima?", 28.sp, FontWeight.ExtraBold)
                    T("O'rtacha qancha sarflashni xohlaysiz? Keyin ham o'zgartirsa bo'ladi.", 15.sp, FontWeight.Medium, Ink2)
                    Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            T("Asosiy maqsadingiz", 14.sp, FontWeight.Bold)
                            GoalGrid(goal, goalErr) { goal = it; goalErr = null }
                        }
                        AmountFields(amounts, row = false)
                    }
                }
            }
        }
        GradientButton(if (step == 0) "Davom etish" else "Boshlash", Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), trailing = R.drawable.ic_arrow_right) {
            if (step == 0) {
                firstErr = nameErr(first, "Ismingizni"); lastErr = nameErr(last, "Familiyangizni")
                if (firstErr == null && lastErr == null) step = 1
            } else {
                goalErr = if (goal == null) "Maqsadni tanlang" else null
                val ok = amounts.validate()
                if (goalErr == null && ok) {
                    val p = Profile(cleanName(first), cleanName(last), goal!!, amounts.daily.toLong(), amounts.monthly.toLong())
                    vm.saveProfile(p)
                    toast(ctx, "Xush kelibsiz, ${p.first}!")
                    onDone()
                }
            }
        }
    }
}

/* ======================= profile popup (avatar on Bugun) ======================= */

@Composable
fun Avatar(initials: String, size: androidx.compose.ui.unit.Dp = 46.dp, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.35f)).background(Grad).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { T(initials, (size.value * 0.33f).sp, FontWeight.ExtraBold, Color.White) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(vm: AppViewModel, p: Profile, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var first by rememberSaveable { mutableStateOf(p.first) }
    var last by rememberSaveable { mutableStateOf(p.last) }
    var goal by rememberSaveable { mutableStateOf(p.goal) }
    var firstErr by rememberSaveable { mutableStateOf<String?>(null) }
    var lastErr by rememberSaveable { mutableStateOf<String?>(null) }
    val amounts = androidx.compose.runtime.remember { Amounts(p.daily.toString(), p.monthly.takeIf { it > 0 }?.toString() ?: "") }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 26.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.initials, 58.dp)
                Spacer(Modifier.width(14.dp))
                Column { T("${p.first} ${p.last}", 22.sp, FontWeight.ExtraBold); T(goalTitle(p.goal), 14.sp, FontWeight.SemiBold, Ink2) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Field("Ism", first, { first = it; firstErr = null }, "", firstErr) }
                Box(Modifier.weight(1f)) { Field("Familiya", last, { last = it; lastErr = null }, "", lastErr) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { T("Maqsad", 14.sp, FontWeight.Bold); GoalGrid(goal, null) { goal = it } }
            AmountFields(amounts, row = true)
            T("Oylik summa byudjet ogohlantirishi uchun ham ishlatiladi (${fmt(80)}% va 100%).", 12.5.sp, FontWeight.SemiBold, Ink3)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Bekor qilish", Modifier.weight(1f), onClose)
                GradientButton("Saqlash", Modifier.weight(1.4f)) {
                    firstErr = nameErr(first, "Ismni"); lastErr = nameErr(last, "Familiyani")
                    val ok = amounts.validate()
                    if (firstErr == null && lastErr == null && ok) {
                        vm.saveProfile(Profile(cleanName(first), cleanName(last), goal, amounts.daily.toLong(), amounts.monthly.toLong()))
                        toast(ctx, "Profil saqlandi"); onClose()
                    }
                }
            }
        }
    }
}
