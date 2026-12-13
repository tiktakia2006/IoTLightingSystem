package ua.kpi.practical_example_9.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LogEntry(val time: Long, val tag: String, val text: String)

class OperationLog(
    private val capacity: Int = 60,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val state = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = state.asStateFlow()

    fun add(tag: String, text: String) {
        val entry = LogEntry(clock(), tag, text)
        state.update { (listOf(entry) + it).take(capacity) }
    }

    fun clear() {
        state.value = emptyList()
    }
}
