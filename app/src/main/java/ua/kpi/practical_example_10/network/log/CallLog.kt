package ua.kpi.practical_example_10.network.log

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CallRecord(
    val id: Long,
    val time: Long,
    val method: String,
    val path: String,
    val code: Int?,
    val durationMs: Long,
    val error: String?,
    val hasToken: Boolean
) {
    val isSuccessful: Boolean
        get() = code != null && code in 200..299
}

class CallLog(private val capacity: Int = 40) {
    private val counter = AtomicLong()
    private val state = MutableStateFlow<List<CallRecord>>(emptyList())
    val records: StateFlow<List<CallRecord>> = state.asStateFlow()

    fun nextId(): Long = counter.incrementAndGet()

    fun add(record: CallRecord) {
        state.update { (listOf(record) + it).take(capacity) }
    }

    fun clear() {
        state.value = emptyList()
    }
}
