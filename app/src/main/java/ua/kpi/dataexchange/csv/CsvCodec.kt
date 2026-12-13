package ua.kpi.dataexchange.csv

data class CsvTable(val header: List<String>, val rows: List<List<String>>) {
    val columnCount: Int
        get() = header.size

    fun columnIndex(name: String): Int = header.indexOfFirst { it.trim().equals(name, ignoreCase = true) }

    fun column(name: String): List<String>? {
        val index = columnIndex(name)
        return if (index < 0) null else rows.map { it.getOrElse(index) { "" } }
    }
}

data class CsvError(val line: Int, val message: String)

sealed interface CsvParseResult {
    data class Success(val table: CsvTable) : CsvParseResult
    data class Failure(val error: CsvError) : CsvParseResult
}

object CsvCodec {
    const val COMMA = ','
    const val SEMICOLON = ';'
    const val TAB = '\t'

    fun escape(field: String, delimiter: Char): String {
        val needsQuotes = field.any { it == delimiter || it == '"' || it == '\n' || it == '\r' } ||
            field.startsWith(" ") || field.endsWith(" ")
        return if (needsQuotes) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    fun write(table: CsvTable, delimiter: Char = COMMA, lineBreak: String = "\r\n"): String {
        val separator = delimiter.toString()
        val builder = StringBuilder()
        builder.append(table.header.joinToString(separator) { escape(it, delimiter) }).append(lineBreak)
        table.rows.forEach { row ->
            val text = if (row.size == 1 && row[0].isEmpty()) "\"\"" else row.joinToString(separator) { escape(it, delimiter) }
            builder.append(text).append(lineBreak)
        }
        return builder.toString()
    }

    fun detectDelimiter(text: String): Char {
        val firstLine = text.removePrefix("\uFEFF").lineSequence().firstOrNull { it.isNotBlank() } ?: return COMMA
        var inQuotes = false
        var commas = 0
        var semicolons = 0
        var tabs = 0
        for (c in firstLine) {
            when {
                c == '"' -> inQuotes = !inQuotes
                inQuotes -> Unit
                c == COMMA -> commas++
                c == SEMICOLON -> semicolons++
                c == TAB -> tabs++
            }
        }
        return when {
            semicolons > commas && semicolons >= tabs -> SEMICOLON
            tabs > commas && tabs > semicolons -> TAB
            else -> COMMA
        }
    }

    fun parse(text: String, delimiter: Char = COMMA): CsvParseResult {
        val input = text.removePrefix("\uFEFF")
        val records = ArrayList<List<String>>()
        val startLines = ArrayList<Int>()
        var record = ArrayList<String>()
        var field = StringBuilder()
        var inQuotes = false
        var quoted = false
        var line = 1
        var recordStart = 1
        var index = 0

        fun finishRecord() {
            record.add(field.toString())
            val blank = record.size == 1 && record[0].isEmpty() && !quoted
            if (!blank) {
                records.add(record)
                startLines.add(recordStart)
            }
            record = ArrayList()
            field = StringBuilder()
            quoted = false
        }

        while (index < input.length) {
            val c = input[index]
            if (inQuotes) {
                if (c == '"') {
                    if (index + 1 < input.length && input[index + 1] == '"') {
                        field.append('"')
                        index += 2
                        continue
                    }
                    inQuotes = false
                    index++
                    continue
                }
                if (c == '\n') line++
                field.append(c)
                index++
                continue
            }
            when {
                c == '"' -> {
                    if (field.isEmpty() && !quoted) {
                        inQuotes = true
                        quoted = true
                    } else {
                        return CsvParseResult.Failure(CsvError(line, "Лапки всередині поля мають бути подвоєні"))
                    }
                    index++
                }
                c == delimiter -> {
                    record.add(field.toString())
                    field = StringBuilder()
                    quoted = false
                    index++
                }
                c == '\r' -> {
                    if (index + 1 < input.length && input[index + 1] == '\n') index++
                    finishRecord()
                    line++
                    recordStart = line
                    index++
                }
                c == '\n' -> {
                    finishRecord()
                    line++
                    recordStart = line
                    index++
                }
                quoted -> return CsvParseResult.Failure(CsvError(line, "Після закритих лапок очікується роздільник"))
                else -> {
                    field.append(c)
                    index++
                }
            }
        }
        if (inQuotes) {
            return CsvParseResult.Failure(CsvError(recordStart, "Не закрито лапки"))
        }
        if (field.isNotEmpty() || record.isNotEmpty() || quoted) {
            finishRecord()
        }
        if (records.isEmpty()) {
            return CsvParseResult.Failure(CsvError(1, "Файл порожній"))
        }
        val header = records[0].map { it.trim() }
        if (header.any { it.isEmpty() }) {
            return CsvParseResult.Failure(CsvError(startLines[0], "У заголовку є порожня назва колонки"))
        }
        val rows = records.drop(1)
        rows.forEachIndexed { rowIndex, row ->
            if (row.size != header.size) {
                return CsvParseResult.Failure(
                    CsvError(startLines[rowIndex + 1], "Очікувалось колонок: ${header.size}, знайдено: ${row.size}")
                )
            }
        }
        return CsvParseResult.Success(CsvTable(header, rows))
    }
}
