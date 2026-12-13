package ua.kpi.practical_example_7.util

import java.util.Locale

private val UKRAINIAN: Locale = Locale.forLanguageTag("uk-UA")

fun Double.fmt(digits: Int = 1): String = String.format(UKRAINIAN, "%.${digits}f", this)
