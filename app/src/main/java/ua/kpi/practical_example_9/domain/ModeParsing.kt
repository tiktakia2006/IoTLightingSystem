package ua.kpi.practical_example_9.domain

import ua.kpi.practical_example_7.model.LightingMode

fun parseMode(name: String?): LightingMode =
    LightingMode.values().firstOrNull { it.name == name } ?: LightingMode.DAY
