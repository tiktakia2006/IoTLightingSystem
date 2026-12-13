package ua.kpi.practical_example_13.telemetry

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.collect

enum class LabOperator(val title: String, val description: String) {
    NONE("Без оператора", "Виробник чекає, поки споживач завершить кожен елемент"),
    BUFFER("buffer()", "Виробник працює окремо, елементи накопичуються в черзі"),
    CONFLATE("conflate()", "Проміжні значення пропускаються, лишається найновіше"),
    COLLECT_LATEST("collectLatest", "Обробка попереднього елемента скасовується новим"),
    DEBOUNCE("debounce(250)", "Передається лише значення після паузи без нових"),
    SAMPLE("sample(300)", "Передається останнє значення через кожні 300 мс"),
    FILTER_MAP("filter + map", "Парні числа множаться на 10, непарні відкидаються")
}

data class LabEvent(val atMs: Long, val text: String)

data class LabResult(
    val operator: LabOperator,
    val emitted: Int,
    val received: Int,
    val elapsedMs: Long,
    val events: List<LabEvent>
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
suspend fun runOperatorLab(
    operator: LabOperator,
    now: () -> Long,
    itemCount: Int = 10,
    produceEveryMs: Long = 100,
    consumeMs: Long = 250
): LabResult {
    val start = now()
    val events = ArrayList<LabEvent>()
    var emitted = 0
    var received = 0

    fun log(text: String) {
        events.add(LabEvent(now() - start, text))
    }

    val source = flow {
        for (index in 1..itemCount) {
            emitted++
            log("емісія $index")
            emit(index)
            delay(produceEveryMs)
        }
    }

    suspend fun consume(value: Int) {
        log("початок обробки $value")
        delay(consumeMs)
        received++
        log("кінець обробки $value")
    }

    when (operator) {
        LabOperator.NONE -> source.collect { consume(it) }
        LabOperator.BUFFER -> source.buffer().collect { consume(it) }
        LabOperator.CONFLATE -> source.conflate().collect { consume(it) }
        LabOperator.COLLECT_LATEST -> source.collectLatest { consume(it) }
        LabOperator.DEBOUNCE -> source.debounce(250).collect { consume(it) }
        LabOperator.SAMPLE -> source.sample(300).collect { consume(it) }
        LabOperator.FILTER_MAP -> source.filter { it % 2 == 0 }.map { it * 10 }.collect { consume(it) }
    }
    return LabResult(operator, emitted, received, now() - start, events)
}
