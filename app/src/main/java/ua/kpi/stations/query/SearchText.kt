package ua.kpi.stations.query

import ua.kpi.stations.model.LightingStation

object SearchText {

    fun normalizeChar(char: Char): Char = when (char) {
        '’', 'ʼ', '`', '´', '‘' -> '\''
        'ё' -> 'е'
        else -> char.lowercaseChar()
    }

    fun normalize(text: String): String {
        val chars = CharArray(text.length) { normalizeChar(text[it]) }
        return String(chars)
    }

    fun tokens(query: String): List<String> =
        normalize(query).split(' ', '\t', '\n').filter { it.isNotEmpty() }

    fun haystack(station: LightingStation): String = normalize(
        listOf(
            station.name,
            station.code,
            station.district,
            station.address,
            station.type.title,
            station.status.title
        ).joinToString(" ")
    )

    fun matches(station: LightingStation, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val text = haystack(station)
        return tokens.all { text.contains(it) }
    }

    fun highlightRanges(text: String, tokens: List<String>): List<IntRange> {
        if (tokens.isEmpty() || text.isEmpty()) return emptyList()
        val normalized = normalize(text)
        val found = ArrayList<IntRange>()
        for (token in tokens) {
            var from = 0
            while (from <= normalized.length - token.length) {
                val index = normalized.indexOf(token, from)
                if (index < 0) break
                found.add(index until index + token.length)
                from = index + token.length
            }
        }
        return merge(found)
    }

    private fun merge(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val result = ArrayList<IntRange>()
        var current = sorted.first()
        for (next in sorted.drop(1)) {
            if (next.first <= current.last + 1) {
                current = current.first..maxOf(current.last, next.last)
            } else {
                result.add(current)
                current = next
            }
        }
        result.add(current)
        return result
    }
}
