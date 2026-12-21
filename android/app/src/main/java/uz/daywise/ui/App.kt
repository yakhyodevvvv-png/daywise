package uz.daywise.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.daywise.R
import java.time.YearMonth
import kotlin.math.roundToInt

private enum class Phase { Splash, Onboarding, Setup, Main }

@Composable
fun DayWiseApp(vm: AppViewModel) {
    var phase by rememberSaveable { mutableStateOf(Phase.Splash) }
    Box(Modifier.fillMaxSize()) {
        BlobBackground()
        Crossfade(phase, animationSpec = tween(450), label = "phase") { p ->
            when (p) {
                Phase.Splash -> Splash { phase = when { !vm.onboarded -> Phase.Onboarding; vm.profile.value == null -> Phase.Setup; else -> Phase.Main } }
                Phase.Onboarding -> Onboarding { vm.finishOnboarding(); phase = if (vm.profile.value == null) Phase.Setup else Phase.Main }
                Phase.Setup -> SetupScreen(vm) { phase = Phase.Main }
                Phase.Main -> MainShell(vm)
            }
        }
    }
}

/* ======================= SPLASH ======================= */

@Composable
fun LogoMark(size: androidx.compose.ui.unit.Dp, progress: Float, coin: Float) {
    Canvas(Modifier.size(size).shadow(24.dp, RoundedCornerShape(size * 0.28f), spotColor = Accent)) {
        val s = this.size.width
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF6D5BFF), Color(0xFF22C3A6)), Offset.Zero, Offset(s, s)), cornerRadius = CornerRadius(s * 0.28f))
        val path = Path().apply { moveTo(s * 0.28f, s * 0.52f); lineTo(s * 0.42f, s * 0.66f); lineTo(s * 0.72f, s * 0.34f) }
        val pm = PathMeasure().apply { setPath(path, false) }
        val part = Path(); pm.getSegment(0f, pm.length * progress, part, true)
        drawPath(part, Color.White, style = Stroke(s * 0.086f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (coin > 0f) {
            drawCircle(Color.White, s * 0.13f * coin, Offset(s * 0.73f, s * 0.70f))
            drawCircle(Color(0xFFFFD166), s * 0.095f * coin, Offset(s * 0.73f, s * 0.70f))
        }
    }
}

@Composable
private fun Splash(onDone: () -> Unit) {
    val pop = remember { Animatable(0.3f) }
    val check = remember { Animatable(0f) }
    val coin = remember { Animatable(0f) }
    val letters = "DayWise"
    val shown = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(0.5f, 300f)) }
        delay(400); launch { check.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        for (i in letters.indices) { delay(60); shown.intValue = i + 1 }
        launch { coin.animateTo(1f, spring(0.45f, 400f)) }
        delay(1000); onDone()
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.scale(pop.value)) { LogoMark(96.dp, check.value, coin.value) }
        Spacer(Modifier.height(18.dp))
        Row {
            letters.forEachIndexed { i, ch ->
                val a by animateFloatAsState(if (i < shown.intValue) 1f else 0f, tween(400), label = "l$i")
                T(ch.toString(), 38.sp, FontWeight.ExtraBold, modifier = Modifier.graphicsLayer { alpha = a; translationY = (1 - a) * 40f })
            }
        }
        val sub by animateFloatAsState(if (shown.intValue == letters.length) 1f else 0f, tween(600), label = "sub")
        T("Kun + byudjet, bitta joyda", 15.sp, color = Ink2, modifier = Modifier.graphicsLayer { alpha = sub })
    }
}

/* ======================= ONBOARDING / GET STARTED ======================= */

@Composable
private fun Onboarding(onFinish: () -> Unit) {
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == 2
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        HorizontalPager(pager, Modifier.fillMaxSize().padding(bottom = 100.dp)) { page ->
            val active = pager.currentPage == page
            Column(Modifier.fillMaxSize().padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(244.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0.3f)))))
                    when (page) {
                        0 -> ArtTasks(active)
                        1 -> ArtMoney(active)
                        else -> ArtHabit(active)
                    }
                }
                Spacer(Modifier.height(36.dp))
                val a by animateFloatAsState(if (active) 1f else 0f, tween(600), label = "txt")
                Column(Modifier.graphicsLayer { alpha = a; translationY = (1 - a) * 30f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    val (t1, t2, body) = when (page) {
                        0 -> Triple("Kuningizni ", "rejalang", "Vazifalarni qo'shing, belgilang va har biriga taxminiy narx yozing.")
                        1 -> Triple("Har so'mni ", "kuzating", "Vazifani bajarsangiz, ilova \"Qancha sarfladingiz?\" deb so'raydi va xarajatni o'zi yozadi.")
                        else -> Triple("Odatlar va ", "streak", "\"Har kuni 20 daqiqa o'qish\" kabi odatlarni qo'shing va ketma-ket kunlarni yig'ing.")
                    }
                    Row { T(t1, 30.sp, FontWeight.ExtraBold); T(t2, 30.sp, FontWeight.ExtraBold, Accent) }
                    Spacer(Modifier.height(10.dp))
                    T(body, 15.sp, FontWeight.Medium, Ink2, align = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
                }
            }
        }
        T("O'tkazib yuborish", 14.sp, FontWeight.SemiBold, Ink2, Modifier.align(Alignment.TopEnd).padding(16.dp).clip(CircleShape).clickable(onClick = onFinish).padding(10.dp))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(26.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(3) { i ->
                    val w by animateFloatAsState(if (i == pager.currentPage) 26f else 8f, label = "dot")
                    Box(Modifier.height(8.dp).width(w.dp).clip(CircleShape).background(if (i == pager.currentPage) Accent else Ink.copy(alpha = 0.15f)))
                }
            }
            GradientButton(if (last) "Boshlash" else "Keyingi", trailing = R.drawable.ic_arrow_right) {
                if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
        }
    }
}

@Composable
private fun ArtTasks(active: Boolean) {
    val items = listOf(Triple("Non va sut olish", "25 000", true), Triple("Sport zal", "—", true), Triple("Kitob o'qish", "20 daq", false))
    val inf = rememberInfiniteTransition(label = "bob")
    val bob by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2000), RepeatMode.Reverse), label = "b")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEachIndexed { i, (title, tail, done) ->
            val anim = remember { Animatable(0f) }
            LaunchedEffect(active) { if (active) { delay(120L * i); anim.animateTo(1f, spring(0.6f, 260f)) } else anim.snapTo(0f) }
            Row(
                Modifier.width(220.dp).offset(x = if (i == 1) 14.dp else 0.dp)
                    .graphicsLayer { alpha = anim.value.coerceIn(0f, 1f); translationY = (1 - anim.value) * 60f + bob * (6f + i * 2) }
                    .card(18.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckCircle(done && anim.value > 0.9f) {}
                Spacer(Modifier.width(10.dp))
                T(title, 14.sp, FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                T(tail, 12.sp, FontWeight.Bold, Ink3)
            }
        }
    }
}

@Composable
private fun ArtMoney(active: Boolean) {
    val segs = listOf(0.43f to Accent, 0.26f to Accent2, 0.16f to Color(0xFFFF8A65))
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) { if (active) progress.animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) else progress.snapTo(0f) }
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(180.dp)) {
            val st = Stroke(26f, cap = StrokeCap.Round)
            drawArc(Ink.copy(alpha = 0.06f), 0f, 360f, false, style = Stroke(26f))
            var start = -90f
            segs.forEach { (f, c) ->
                drawArc(c, start, 360f * f * progress.value, false, style = st)
                start += 360f * f + 8f
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T("Bu oy", 12.sp, FontWeight.Bold, Ink3)
            T("1.2 mln", 26.sp, FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ArtHabit(active: Boolean) {
    val inf = rememberInfiniteTransition(label = "flame")
    val pulse by inf.animateFloat(1f, 1.07f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "p")
    var count by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) { count = 0; if (active) repeat(7) { delay(220); count++ } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(104.dp).scale(pulse).shadow(20.dp, RoundedCornerShape(34.dp), spotColor = Color(0xFFFF5F6D)).clip(RoundedCornerShape(34.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF5F6D)))),
            contentAlignment = Alignment.Center,
        ) { Ic(R.drawable.ic_flame, Color.White, 64.dp) }
        Spacer(Modifier.height(16.dp))
        T("$count", 40.sp, FontWeight.ExtraBold)
        T("kunlik streak", 13.sp, FontWeight.SemiBold, Ink2)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(7) { i ->
                val on = i < count
                val sc by animateFloatAsState(if (on) 1.1f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "d")
                Box(Modifier.size(22.dp).scale(sc).clip(RoundedCornerShape(8.dp)).background(if (on) Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF5F6D))) else Brush.linearGradient(listOf(Ink.copy(alpha = 0.08f), Ink.copy(alpha = 0.08f)))))
            }
        }
    }
}

/* ======================= MAIN SHELL ======================= */

const val TAB_TODAY = 0
const val TAB_EXPENSES = 1
const val TAB_HOME = 2
const val TAB_HABITS = 3
const val TAB_ADD = 4

@Composable
private fun MainShell(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var addPreset by remember { mutableStateOf<AddPreset?>(null) }
    var habitSheet by remember { mutableStateOf(false) }
    var settingsSheet by remember { mutableStateOf(false) }

    val tasks by vm.tasks.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val logs by vm.habitLogs.collectAsState()
    val pending by vm.pending.collectAsState()
    val profile by vm.profile.collectAsState()
    var profileSheet by remember { mutableStateOf(false) }
    val data = AppData(tasks, expenses, logs, profile)

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(tween(320, delayMillis = 60)) + scaleIn(tween(420, delayMillis = 60), initialScale = 0.985f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.985f))
            },
            label = "tabs",
            modifier = Modifier.fillMaxSize(),
        ) { t ->
            when (t) {
                TAB_TODAY -> TodayScreen(data, vm, onAdd = { day -> addPreset = AddPreset(true, day); tab = TAB_ADD }, onSettings = { settingsSheet = true }, onProfile = { profileSheet = true })
                TAB_EXPENSES -> ExpensesScreen(data, vm, month) { month = it }
                TAB_HOME -> HomeScreen(data, month, onMonth = { month = it }, onDetails = { tab = TAB_EXPENSES })
                TAB_HABITS -> HabitsScreen(data, vm)
                else -> AddScreen(vm, addPreset) { goTo, newMonth ->
                    addPreset = null
                    if (newMonth != null) month = newMonth
                    tab = goTo
                }
            }
        }

        // floating + on the habits tab opens a popup
        val fab by animateFloatAsState(if (tab == TAB_HABITS) 1f else 0f, spring(0.55f, 400f), label = "fab")
        if (fab > 0.01f) {
            Box(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 24.dp, bottom = 106.dp).scale(fab)
                    .size(58.dp).shadow(18.dp, RoundedCornerShape(20.dp), spotColor = Color(0xFFFF5F6D)).clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF5F6D)))).clickable { habitSheet = true },
                contentAlignment = Alignment.Center,
            ) { Ic(R.drawable.ic_add, Color.White, 26.dp) }
        }

        GlassNav(tab, { tab = it }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 18.dp))
    }

    pending?.let { SpendSheet(it, vm) }
    if (habitSheet) HabitSheet(vm) { habitSheet = false }
    if (settingsSheet) SettingsSheet(vm) { settingsSheet = false }
    profile?.let { p -> if (profileSheet) ProfileSheet(vm, p) { profileSheet = false } }
}

/* ======================= GLASS BOTTOM BAR (tap or drag) ======================= */

private val NAV = listOf(
    "Bugun" to R.drawable.ic_today,
    "Xarajat" to R.drawable.ic_wallet,
    "Asosiy" to R.drawable.ic_overview,
    "Odatlar" to R.drawable.ic_flame,
    "Qo'shish" to R.drawable.ic_add,
)

@Composable
private fun GlassNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
    val sel by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val shape = RoundedCornerShape(30.dp)
    BoxWithConstraints(
        modifier.widthIn(max = 440.dp).fillMaxWidth().height(72.dp)
            .shadow(28.dp, shape, ambientColor = Color(0x591E185A), spotColor = Color(0x591E185A))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.6f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.4f))), shape)
            .padding(6.dp),
    ) {
        val n = NAV.size
        val itemW = with(LocalDensity.current) { (maxWidth / n).toPx() }
        val x = remember { Animatable(selected * itemW) }
        var dragging by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(selected, itemW) { if (!dragging) x.animateTo(selected * itemW, spring(0.68f, 380f)) }
        val lens by animateFloatAsState(if (dragging) 1f else 0f, spring(0.6f, 500f), label = "lens")

        // the bubble: becomes a bigger, clearer "lens" while you drag it
        Box(
            Modifier.offset { IntOffset(x.value.roundToInt(), 0) }.width(maxWidth / n).fillMaxHeight()
                .graphicsLayer { scaleX = 1f + 0.18f * lens; scaleY = 1f + 0.12f * lens }
                .shadow((6 + 8 * lens).dp, RoundedCornerShape(24.dp), spotColor = Color(0x592B2478))
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.9f - 0.5f * lens))
                .border((1.5f * lens).dp, Color.White, RoundedCornerShape(24.dp)),
        )
        Row(
            Modifier.fillMaxSize()
                .pointerInput(itemW) { detectTapGestures { o -> select((o.x / itemW).toInt().coerceIn(0, n - 1)) } }
                .pointerInput(itemW) {
                    var grab = itemW / 2
                    detectHorizontalDragGestures(
                        onDragStart = { o ->
                            dragging = true
                            grab = if (o.x >= x.value && o.x <= x.value + itemW) o.x - x.value else itemW / 2
                            scope.launch { x.snapTo((o.x - grab).coerceIn(0f, itemW * (n - 1))) }
                        },
                        onDragEnd = { dragging = false; scope.launch { x.animateTo(sel * itemW, spring(0.68f, 380f)) } },
                        onDragCancel = { dragging = false; scope.launch { x.animateTo(sel * itemW, spring(0.68f, 380f)) } },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val nx = (change.position.x - grab).coerceIn(0f, itemW * (n - 1))
                            scope.launch { x.snapTo(nx) }
                            val idx = (nx / itemW).roundToInt()
                            if (idx != sel) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); select(idx) }
                        },
                    )
                },
        ) {
            NAV.forEachIndexed { i, (label, icon) ->
                val on = i == selected
                val sc by animateFloatAsState(if (on) 1.08f + 0.14f * lens else 1f, spring(0.5f, 500f), label = "ic")
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Ic(icon, if (on) Accent else Ink2, 25.dp, Modifier.scale(sc))
                    Spacer(Modifier.height(3.dp))
                    T(label, 10.5.sp, FontWeight.Bold, if (on) Accent else Ink2, maxLines = 1)
                }
            }
        }
    }
}
