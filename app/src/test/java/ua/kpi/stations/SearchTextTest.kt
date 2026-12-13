package ua.kpi.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.query.RecentSearches
import ua.kpi.stations.query.SearchText

class SearchTextTest {

    @Test
    fun normalizationKeepsLengthAndUnifiesVariants() {
        val text = "Ёж’s `X` Солом’янський"
        val normalized = SearchText.normalize(text)
        assertEquals(text.length, normalized.length)
        assertEquals("еж's 'x' солом'янський", normalized)
    }

    @Test
    fun tokensSplitOnWhitespaceAndDropEmptyParts() {
        assertEquals(listOf("парк", "слави"), SearchText.tokens("  Парк   Слави "))
        assertTrue(SearchText.tokens("   ").isEmpty())
    }

    @Test
    fun matchesRequiresAllTokensAnywhereInStationText() {
        val station = SampleStations.all.first { it.id == 8L }
        assertTrue(SearchText.matches(station, SearchText.tokens("лавра печерський")))
        assertTrue(SearchText.matches(station, SearchText.tokens("фасад")))
        assertTrue(SearchText.matches(station, SearchText.tokens("працює")))
        assertTrue(!SearchText.matches(station, SearchText.tokens("лавра дарницький")))
        assertTrue(SearchText.matches(station, emptyList()))
    }

    @Test
    fun highlightRangesPointToOriginalCharacters() {
        assertEquals(listOf(0..3), SearchText.highlightRanges("Хрещатик, 22", listOf("хрещ")))
        assertEquals(listOf(10..11), SearchText.highlightRanges("Хрещатик, 22", listOf("22")))
    }

    @Test
    fun overlappingHighlightsAreMerged() {
        assertEquals(listOf(1..5), SearchText.highlightRanges("Макака", listOf("ка", "ак")))
    }

    @Test
    fun highlightHandlesNoMatchAndEmptyInput() {
        assertTrue(SearchText.highlightRanges("Київ", listOf("львів")).isEmpty())
        assertTrue(SearchText.highlightRanges("", listOf("a")).isEmpty())
        assertTrue(SearchText.highlightRanges("Київ", emptyList()).isEmpty())
    }

    @Test
    fun recentSearchesIgnoreShortInputAndKeepNewestFirst() {
        val recent = RecentSearches(capacity = 3)
        recent.add("a")
        recent.add("   ")
        recent.add("Парк")
        recent.add("Дарниця")
        assertEquals(listOf("Дарниця", "Парк"), recent.toList())
    }

    @Test
    fun recentSearchesMoveRepeatedEntryToTopWithoutDuplicates() {
        val recent = RecentSearches(capacity = 5)
        recent.add("Парк")
        recent.add("Дарниця")
        recent.add("парк")
        assertEquals(listOf("парк", "Дарниця"), recent.toList())
    }

    @Test
    fun recentSearchesRespectCapacityAndInitialOrder() {
        val recent = RecentSearches(capacity = 2, initial = listOf("перший", "другий", "третій"))
        assertEquals(listOf("перший", "другий"), recent.toList())
        recent.add("новий")
        assertEquals(listOf("новий", "перший"), recent.toList())
        recent.remove("перший")
        assertEquals(listOf("новий"), recent.toList())
        recent.clear()
        assertTrue(recent.toList().isEmpty())
    }
}
