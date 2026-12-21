package uz.daywise.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.daywise.R
import uz.daywise.util.CATEGORIES
import uz.daywise.util.Category

/* ---------------- palette ---------------- */
val Bg = Color(0xFFF3F4FB)
val Ink = Color(0xFF14162B)
val Ink2 = Color(0xFF5D6180)
val Ink3 = Color(0xFF9A9DB5)
val Line = Color(0x1214162B)
val Accent = Color(0xFF6D5BFF)
val Accent2 = Color(0xFF22C3A6)
val Danger = Color(0xFFEF4462)
val Grad = Brush.linearGradient(listOf(Color(0xFF6D5BFF), Color(0xFF8F6BFF), Color(0xFF22C3A6)))

@Composable
fun DayWiseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Accent, secondary = Accent2, background = Bg, surface = Color.White, onSurface = Ink, error = Danger),
        content = content,
    )
}

fun Color.tint(alpha: Float = 0.14f) = copy(alpha = alpha).compositeOver(Color.White)

/** White translucent card with a hairline border. */
fun Modifier.card(radius: Dp = 22.dp) = this
    .shadow(14.dp, RoundedCornerShape(radius), ambientColor = Color(0x332B2478), spotColor = Color(0x332B2478))
    .clip(RoundedCornerShape(radius))
    .background(Color.White.copy(alpha = 0.88f))
    .border(1.dp, Line, RoundedCornerShape(radius))

fun Modifier.noRippleClick(onClick: () -> Unit) = clickable(interactionSource = null, indication = null, onClick = onClick)

@Composable
fun Ic(@DrawableRes id: Int, tint: Color = Ink, size: Dp = 24.dp, modifier: Modifier = Modifier) =
    Icon(painterResource(id), null, tint = tint, modifier = modifier.size(size))

@Composable
fun T(text: String, size: TextUnit = 15.sp, weight: FontWeight = FontWeight.SemiBold, color: Color = Ink, modifier: Modifier = Modifier, align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, decoration: TextDecoration? = null) =
    Text(text, modifier = modifier, fontSize = size, fontWeight = weight, color = color, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textDecoration = decoration, letterSpacing = if (size >= 24.sp) (-0.6).sp else 0.sp)

/** Soft animated colour blobs behind everything, so the glass bar has something to show through. */
@Composable
fun BlobBackground() {
    val inf = rememberInfiniteTransition(label = "blobs")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(18000), RepeatMode.Reverse), label = "p")
    Box(
        Modifier.fillMaxSize().background(Bg).drawBehind {
            fun blob(c: Color, x: Float, y: Float, r: Float) = drawCircle(
                Brush.radialGradient(listOf(c.copy(alpha = 0.55f), Color.Transparent), center = Offset(x, y), radius = r), r, Offset(x, y),
            )
            val w = size.width; val h = size.height
            blob(Color(0xFFB9B0FF), w * (0.05f + 0.15f * p), h * (0.05f + 0.05f * p), w * 0.75f)
            blob(Color(0xFF9FF0DC), w * (1.0f - 0.15f * p), h * (0.8f - 0.05f * p), w * 0.7f)
            blob(Color(0xFFFFD1DC), w * (0.0f + 0.12f * p), h * 0.5f, w * 0.55f)
        },
    )
}

@Composable
fun CatIcon(cat: Category, box: Dp = 40.dp, icon: Dp = 22.dp) {
    Box(Modifier.size(box).clip(RoundedCornerShape(box * 0.35f)).background(cat.color.tint()), contentAlignment = Alignment.Center) {
        Ic(cat.icon, cat.color, icon)
    }
}

/** Gradient checkbox that pops when checked. */
@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit) {
    val s by animateFloatAsState(if (checked) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "chk")
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(28.dp).clip(shape)
            .then(if (checked) Modifier.background(Grad) else Modifier.border(2.dp, Color(0xFFD4D6E6), shape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ic(R.drawable.ic_check, Color.White, 18.dp, Modifier.scale(s)) }
}

@Composable
fun IconButtonSoft(@DrawableRes id: Int, onClick: () -> Unit, active: Boolean = false, size: Dp = 46.dp) {
    Box(
        Modifier.size(size).card(size * 0.35f)
            .then(if (active) Modifier.background(Grad) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ic(id, if (active) Color.White else Ink, size * 0.48f) }
}

@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, @DrawableRes trailing: Int? = null, onClick: () -> Unit) {
    Row(
        modifier.height(54.dp)
            .shadow(18.dp, RoundedCornerShape(18.dp), spotColor = Accent, ambientColor = Accent)
            .clip(RoundedCornerShape(18.dp)).background(Grad).clickable(onClick = onClick)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        T(text, 16.sp, FontWeight.Bold, Color.White)
        if (trailing != null) { Spacer(Modifier.width(8.dp)); Ic(trailing, Color.White, 20.dp) }
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(54.dp).clip(RoundedCornerShape(18.dp)).background(Ink.copy(alpha = 0.05f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { T(text, 15.sp, FontWeight.Bold, Ink2) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(selected: String, onPick: (String) -> Unit, center: Boolean = false) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        CATEGORIES.forEach { c ->
            val on = c.id == selected
            val sc by animateFloatAsState(if (on) 1.04f else 1f, label = "chip")
            Row(
                Modifier.scale(sc).height(38.dp).clip(CircleShape)
                    .background(if (on) c.color.tint() else Ink.copy(alpha = 0.045f))
                    .border(1.5.dp, if (on) c.color else Color.Transparent, CircleShape)
                    .clickable { onPick(c.id) }.padding(start = 9.dp, end = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Ic(c.icon, c.color, 20.dp); Spacer(Modifier.width(6.dp))
                T(c.title, 13.sp, FontWeight.Bold, if (on) Ink else Ink2)
            }
        }
    }
}

/** Shows "120000" as "120 000" while typing. */
object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = uz.daywise.util.fmt(raw.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity))
        // map positions: count digits before the cursor
        val map = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var digits = 0; var i = 0
                while (i < out.length && digits < offset) { if (out[i] != ' ') digits++; i++ }
                return i
            }
            override fun transformedToOriginal(offset: Int): Int = out.take(offset).count { it != ' ' }.coerceAtMost(raw.length)
        }
        return TransformedText(AnnotatedString(out), map)
    }
}

/** A rounded input field with label + error line. */
@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    error: String? = null,
    money: Boolean = false,
    hint: String? = null,
    big: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label.isNotEmpty()) Row {
            T(label, 13.5.sp, FontWeight.Bold, Ink2)
            if (hint != null) T(" $hint", 13.5.sp, FontWeight.SemiBold, Ink3)
        }
        val shape = RoundedCornerShape(if (big) 18.dp else 16.dp)
        val border = when { error != null -> Danger; else -> Color.Transparent }
        Box(
            Modifier.fillMaxWidth().height(if (big) 64.dp else 52.dp).clip(shape)
                .background(if (error != null) Danger.copy(alpha = 0.05f) else Ink.copy(alpha = 0.045f))
                .border(1.5.dp, border, shape).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val style = TextStyle(fontSize = if (big) 26.sp else 16.sp, fontWeight = if (big) FontWeight.ExtraBold else FontWeight.SemiBold, color = Ink, textAlign = if (big) TextAlign.Center else TextAlign.Start)
            if (value.isEmpty()) T(placeholder, if (big) 26.sp else 16.sp, if (big) FontWeight.ExtraBold else FontWeight.SemiBold, Ink3, Modifier.fillMaxWidth(), align = if (big) TextAlign.Center else null)
            BasicTextField(
                value = value,
                onValueChange = { v -> onChange(if (money) v.filter(Char::isDigit).take(11) else v.take(60)) },
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(Accent),
                keyboardOptions = if (money) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                visualTransformation = if (money) ThousandsTransformation else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth().padding(end = if (money) 46.dp else 0.dp, start = if (big && money) 46.dp else 0.dp),
            )
            if (money) T("so'm", 15.sp, FontWeight.Bold, Ink3, Modifier.align(Alignment.CenterEnd))
        }
        if (error != null) T(error, 12.5.sp, FontWeight.Bold, Danger)
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, text: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .border(1.5.dp, Ink.copy(alpha = 0.12f), RoundedCornerShape(20.dp)).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ic(icon, Color(0xFFC3C6DC), 34.dp)
        Spacer(Modifier.height(6.dp))
        T(text, 14.sp, FontWeight.SemiBold, Ink3, align = TextAlign.Center)
    }
}

@Composable
fun ScreenHeader(eyebrow: String, title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            T(eyebrow.uppercase(), 13.sp, FontWeight.Bold, Ink3)
            T(title, 30.sp, FontWeight.ExtraBold)
        }
        trailing()
    }
}

val ScreenPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 130.dp)
