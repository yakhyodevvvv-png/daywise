package uz.daywise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.daywise.R
import uz.daywise.util.category
import uz.daywise.util.som

private val SheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

/* ======================= "Qancha sarfladingiz?" ======================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendSheet(p: PendingSpend, vm: AppViewModel) {
    val ctx = LocalContext.current
    var amount by remember(p) { mutableStateOf(p.task.estimatedCost?.toString() ?: "") }
    var cat by remember(p) { mutableStateOf(p.task.category) }
    var err by remember(p) { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = vm::dismissSpend, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = SheetShape, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 26.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CatIcon(category(cat), 58.dp, 30.dp)
            T("Qancha sarfladingiz?", 22.sp, FontWeight.ExtraBold)
            T("\"${p.task.title}\" bajarildi", 15.sp, FontWeight.SemiBold, Ink2, align = TextAlign.Center)
            Field("", amount, { amount = it; err = null }, "0", err, money = true, big = true)
            CategoryChips(cat, { cat = it }, center = true)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Xarajat yo'q", Modifier.weight(1f)) { vm.confirmSpend(null, cat) }
                GradientButton("Saqlash", Modifier.weight(1.4f)) {
                    val a = amount.toLongOrNull()
                    if (a == null || a <= 0) err = "Summani kiriting yoki \"Xarajat yo'q\" ni bosing"
                    else { vm.confirmSpend(a, cat); toast(ctx, "${som(a)} \"${category(cat).title}\" ga yozildi") }
                }
            }
        }
    }
}

/* ======================= Yangi odat (from the + button) ======================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitSheet(vm: AppViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("health") }
    var amount by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = SheetShape, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 26.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            SheetTitle(R.drawable.ic_flame, "Yangi odat", "Har kuni bajariladigan ish", Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFFF5F6D))))
            Field("Odat nomi", title, { title = it; err = null }, "Masalan: 20 daqiqa kitob o'qish", err)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { T("Kategoriya", 14.sp, FontWeight.Bold); CategoryChips(cat, { cat = it }) }
            Field("Kunlik narx", amount, { amount = it }, "0", money = true, hint = "(ixtiyoriy)")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Bekor qilish", Modifier.weight(1f), onClose)
                GradientButton("Qo'shish", Modifier.weight(1.4f)) {
                    if (title.trim().length < 2) err = "Odat nomini yozing (kamida 2 ta harf)"
                    else { vm.addHabit(title.trim(), cat, amount.toLongOrNull()?.takeIf { it > 0 }); toast(ctx, "Odat qo'shildi"); onClose() }
                }
            }
        }
    }
}

/* ======================= Bildirishnoma sozlamalari (bell button) ======================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: AppViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cur by vm.settings.collectAsState()
    var s by remember { mutableStateOf(cur) }
    var budget by remember { mutableStateOf(if (cur.budget > 0) cur.budget.toString() else "") }
    var pickTime by remember { mutableStateOf<Int?>(null) } // 0 = evening, 1 = habits
    val ask = rememberNotificationPermission { ok -> if (!ok) toast(ctx, "Bildirishnomaga ruxsat berilmadi") }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = SheetShape, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 26.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetTitle(R.drawable.ic_bell, "Bildirishnomalar", "Nima va qachon eslatilsin", Grad)
            SettingRow(R.drawable.ic_today, Accent, "Kechki eslatma", "Ochiq vazifalar haqida", s.evening, { s = s.copy(evening = it) }, s.eveningTime) { pickTime = 0 }
            SettingRow(R.drawable.ic_flame, Color(0xFFFF6B35), "Odat eslatmasi", "Streak uzilmasin deb", s.habits, { s = s.copy(habits = it) }, s.habitsTime) { pickTime = 1 }
            SettingRow(R.drawable.ic_calendar, Color(0xFF3B82F6), "Vazifa vaqti", "Soat qo'yilgan vazifalar o'z vaqtida", s.taskTimes, { s = s.copy(taskTimes = it) })
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Oylik byudjet limiti", budget, { budget = it }, "Limit yo'q", money = true, hint = "(80% va 100% da ogohlantiradi)")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Sinab ko'rish", Modifier.weight(1f)) { ask(); vm.testNotification() }
                GradientButton("Saqlash", Modifier.weight(1.4f)) {
                    ask()
                    vm.saveSettings(s.copy(budget = budget.toLongOrNull() ?: 0))
                    toast(ctx, "Sozlamalar saqlandi"); onClose()
                }
            }
        }
    }
    pickTime?.let { which ->
        TimeDialog(if (which == 0) s.eveningTime else s.habitsTime, { v ->
            s = if (which == 0) s.copy(eveningTime = v) else s.copy(habitsTime = v); pickTime = null
        }) { pickTime = null }
    }
}

@Composable
private fun SheetTitle(icon: Int, title: String, sub: String, brush: Brush) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(20.dp)).background(brush), contentAlignment = Alignment.Center) { Ic(icon, Color.White, 30.dp) }
        Spacer(Modifier.width(14.dp))
        Column { T(title, 22.sp, FontWeight.ExtraBold); T(sub, 14.sp, FontWeight.SemiBold, Ink2) }
    }
}

@Composable
private fun SettingRow(icon: Int, color: Color, title: String, sub: String, on: Boolean, onToggle: (Boolean) -> Unit, time: String? = null, onTime: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.copy(alpha = 0.035f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(color.tint()), contentAlignment = Alignment.Center) { Ic(icon, color, 20.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { T(title, 15.sp, FontWeight.Bold); T(sub, 12.5.sp, FontWeight.SemiBold, Ink3, maxLines = 1) }
        if (time != null && on) {
            QuickRow(listOf(time to false)) { onTime() }
            Spacer(Modifier.width(8.dp))
        }
        Switch(on, onToggle, colors = SwitchDefaults.colors(checkedTrackColor = Accent2, checkedThumbColor = Color.White))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val (h, m) = initial.split(":").map { it.toInt() }
    val st = rememberTimePickerState(h, m, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { T("Vaqtni tanlang", 18.sp, FontWeight.ExtraBold) },
        text = { TimePicker(st, colors = TimePickerDefaults.colors(selectorColor = Accent, timeSelectorSelectedContainerColor = Accent.tint())) },
        confirmButton = { TextButton({ onPick("%02d:%02d".format(st.hour, st.minute)) }) { T("Tanlash", 15.sp, FontWeight.Bold, Accent) } },
        dismissButton = { TextButton(onDismiss) { T("Bekor", 15.sp, FontWeight.Bold, Ink2) } },
    )
}

