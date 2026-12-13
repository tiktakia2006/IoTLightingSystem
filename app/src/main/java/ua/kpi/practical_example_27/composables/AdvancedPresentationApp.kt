
package ua.kpi.practical_example_27.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.kpi.release.ProjectPresentation
import ua.kpi.release.Slide
import ua.kpi.stations.ui.SectionCard

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdvancedPresentationApp() {
    val slides = ProjectPresentation.slides
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val current = pagerState.currentPage

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("presentation_pager")
        ) { page ->
            SlideContent(slides[page], page)
        }

        PageDots(count = slides.size, selected = current)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(current - 1)
                    }
                },
                enabled = current > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("presentation_prev")
            ) {
                Text("Назад")
            }

            Text(
                text = (current + 1).toString() + " / " + slides.size,
                style = MaterialTheme.typography.bodyMedium
            )

            Button(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(current + 1)
                    }
                },
                enabled = current < slides.size - 1,
                modifier = Modifier
                    .weight(1f)
                    .testTag("presentation_next")
            ) {
                Text("Далі")
            }
        }
    }
}

@Composable
private fun SlideContent(slide: Slide, index: Int) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("slide_" + index),
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(
                title = slide.title,
                subtitle = slide.subtitle
            ) {
                slide.points.forEach { point ->
                    Text(
                        "\u2022 " + point,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        if (index == 0) {
            items(
                ProjectPresentation.blocks,
                key = { it.number }
            ) { block ->
                SectionCard(
                    title = "Робота " + block.number + ". " + block.title,
                    subtitle = "Заняття " + block.works.first +
                        " - " + block.works.last
                ) {
                    Text(
                        block.summary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, selected: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(if (index == selected) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
    }
}
