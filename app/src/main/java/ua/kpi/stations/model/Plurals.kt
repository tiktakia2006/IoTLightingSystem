package ua.kpi.stations.model

import kotlin.math.abs

fun pluralUk(count: Int, one: String, few: String, many: String): String {
    val n = abs(count)
    val lastTwo = n % 100
    val last = n % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}

fun stationsCount(count: Int): String = "$count ${pluralUk(count, "станція", "станції", "станцій")}"

fun lampsCount(count: Int): String = "$count ${pluralUk(count, "світильник", "світильники", "світильників")}"

fun measurementsCount(count: Int): String = "$count ${pluralUk(count, "вимірювання", "вимірювання", "вимірювань")}"
