package ua.kpi.practical_example_6.forms

object Zones {
    val names: List<String> = listOf("Вітальня", "Кухня", "Спальня", "Коридор", "Двір")
}

data class LampFormState(
    val name: String = "",
    val zone: String = "",
    val power: String = "",
    val brightness: String = "",
    val hours: String = "",
    val motionSensor: Boolean = false
)

data class LampFormErrors(
    val name: String? = null,
    val zone: String? = null,
    val power: String? = null,
    val brightness: String? = null,
    val hours: String? = null
) {
    val hasErrors: Boolean
        get() = listOf(name, zone, power, brightness, hours).any { it != null }
}

fun String.toNumberOrNull(): Double? =
    replace(',', '.').trim().toDoubleOrNull()?.takeIf { it.isFinite() }

object LampFormValidator {
    const val MIN_NAME_LENGTH = 2
    const val MAX_NAME_LENGTH = 30
    const val MAX_POWER_W = 1000.0
    const val MAX_TARIFF = 100.0

    fun validateName(value: String): String? {
        val text = value.trim()
        return when {
            text.isEmpty() -> "Введіть назву світильника"
            text.length < MIN_NAME_LENGTH -> "Назва має містити щонайменше $MIN_NAME_LENGTH символи"
            text.length > MAX_NAME_LENGTH -> "Назва задовга: максимум $MAX_NAME_LENGTH символів"
            else -> null
        }
    }

    fun validateZone(value: String): String? = when {
        value.isBlank() -> "Оберіть зону зі списку"
        value !in Zones.names -> "Оберіть зону зі списку: ${Zones.names.joinToString(", ")}"
        else -> null
    }

    fun validatePower(value: String): String? {
        if (value.isBlank()) return "Введіть потужність"
        val number = value.toNumberOrNull() ?: return "Потужність має бути числом"
        return when {
            number <= 0.0 -> "Потужність має бути більшою за нуль"
            number > MAX_POWER_W -> "Максимум ${MAX_POWER_W.toInt()} Вт"
            else -> null
        }
    }

    fun validateBrightness(value: String): String? {
        if (value.isBlank()) return "Введіть яскравість"
        val number = value.trim().toIntOrNull() ?: return "Яскравість має бути цілим числом"
        return if (number !in 0..100) "Яскравість має бути від 0 до 100 %" else null
    }

    fun validateHours(value: String): String? {
        if (value.isBlank()) return "Введіть кількість годин"
        val number = value.toNumberOrNull() ?: return "Години мають бути числом"
        return if (number < 0.0 || number > 24.0) "Години роботи: від 0 до 24" else null
    }

    fun validateTariff(value: String): String? {
        if (value.isBlank()) return "Введіть тариф"
        val number = value.toNumberOrNull() ?: return "Тариф має бути числом"
        return when {
            number <= 0.0 -> "Тариф має бути більшим за нуль"
            number > MAX_TARIFF -> "Занадто великий тариф"
            else -> null
        }
    }

    fun validateOccupancy(value: String): String? {
        if (value.isBlank()) return "Введіть відсоток"
        val number = value.toNumberOrNull() ?: return "Відсоток має бути числом"
        return if (number < 0.0 || number > 100.0) "Відсоток: від 0 до 100" else null
    }

    fun validate(form: LampFormState): LampFormErrors = LampFormErrors(
        name = validateName(form.name),
        zone = validateZone(form.zone),
        power = validatePower(form.power),
        brightness = validateBrightness(form.brightness),
        hours = validateHours(form.hours)
    )
}
