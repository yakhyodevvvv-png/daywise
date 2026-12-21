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
    Category("food", "Oziq-ovqat", R.drawable.ic_food, Color(0xFF34D399)),
    Category("transport", "Transport", R.drawable.ic_taxi, Color(0xFF60A5FA)),
    Category("home", "Uy", R.drawable.ic_home, Color(0xFFFBBF24)),
    Category("fun", "Ko'ngilochar", R.drawable.ic_fun, Color(0xFFF472B6)),
    Category("health", "Sog'liq", R.drawable.ic_health, Color(0xFFFB7185)),
    Category("study", "Ta'lim", R.drawable.ic_study, Color(0xFFA78BFA)),
    Category("other", "Boshqa", R.drawable.ic_other, Color(0xFF94A3B8)),
)

fun category(id: String): Category = CATEGORIES.firstOrNull { it.id == id } ?: CATEGORIES.last()
