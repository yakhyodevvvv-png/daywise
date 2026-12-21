package uz.daywise.util

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import uz.daywise.R
import java.time.LocalDate

val MONTHS = listOf("yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentabr", "oktabr", "noyabr", "dekabr")
val WEEK = listOf("dushanba", "seshanba", "chorshanba", "payshanba", "juma", "shanba", "yakshanba") // ISO order, Monday first
val WEEK_SHORT = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")

/** 120000 -> "120 000" */
fun fmt(n: Long): String = n.toString().reversed().chunked(3).joinToString(" ").reversed()
fun som(n: Long) = "${fmt(n)} so'm"

fun today(): String = LocalDate.now().toString()
fun String.toDate(): LocalDate = LocalDate.parse(this)

fun niceDate(key: String): String {
    val d = key.toDate()
    val t = LocalDate.now()
    return when (d) {
        t -> "Bugun"
        t.plusDays(1) -> "Ertaga"
        t.minusDays(1) -> "Kecha"
        else -> "${d.dayOfMonth}-${MONTHS[d.monthValue - 1]}"
    }
}

fun String.capitalized() = replaceFirstChar { it.uppercase() }

data class Category(val id: String, val title: String, @DrawableRes val icon: Int, val color: Color)

val CATEGORIES = listOf(
    Category("food", "Oziq-ovqat", R.drawable.ic_food, Color(0xFF22B07D)),
    Category("transport", "Transport", R.drawable.ic_taxi, Color(0xFF3B82F6)),
    Category("home", "Uy", R.drawable.ic_home, Color(0xFFF59E0B)),
    Category("fun", "Ko'ngilochar", R.drawable.ic_fun, Color(0xFFEC4899)),
    Category("health", "Sog'liq", R.drawable.ic_health, Color(0xFFEF4462)),
    Category("study", "Ta'lim", R.drawable.ic_study, Color(0xFF8B5CF6)),
    Category("other", "Boshqa", R.drawable.ic_other, Color(0xFF64748B)),
)

fun category(id: String): Category = CATEGORIES.firstOrNull { it.id == id } ?: CATEGORIES.last()
