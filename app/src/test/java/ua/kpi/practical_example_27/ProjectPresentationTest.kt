package ua.kpi.practical_example_27

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.release.ProjectPresentation

class ProjectPresentationTest {

    @Test
    fun blocksCoverAllTwentySevenWorksExactlyOnce() {
        val covered = ProjectPresentation.blocks.flatMap { it.works.toList() }
        assertEquals((1..27).toList(), covered)
        assertEquals((1..6).toList(), ProjectPresentation.blocks.map { it.number })
    }

    @Test
    fun everySlideHasTextAndPoints() {
        assertTrue(ProjectPresentation.slides.size >= 8)
        ProjectPresentation.slides.forEach { slide ->
            assertTrue(slide.title.isNotBlank())
            assertTrue(slide.subtitle.isNotBlank())
            assertTrue(slide.points.isNotEmpty())
            assertTrue(slide.points.all { it.isNotBlank() })
        }
    }

    @Test
    fun slideTitlesAreUnique() {
        val titles = ProjectPresentation.slides.map { it.title }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun noSlideUsesLongDashes() {
        val text = ProjectPresentation.slides.joinToString(" ") { it.title + it.subtitle + it.points.joinToString(" ") }
        assertFalse(text.contains('\u2014'))
        assertFalse(text.contains('\u2013'))
    }
}
