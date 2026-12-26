package com.trenapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlin.math.floor
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Разделы одного экрана: вкладки закреплены вверху от края до края, под выбранной черта.
 * Разделы листаются и пальцем, черта при этом идёт за страницей. Прямоугольной подсветки нажатия нет, как и у
 * [SegmentedPills]: вместо неё чуть сжимается название.
 */
@Composable
fun SectionTabs(titles: List<String>, pager: PagerState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val flat = Look.flat
    val place = { pager.currentPage + pager.currentPageOffsetFraction }
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().background(Palette.Ground)) {
        // Кегль один на все вкладки, по самой длинной: сжимаясь поодиночке, соседние выходили бы разного роста.
        val room = with(density) { (constraints.maxWidth - (if (flat) 0.dp else CardGap * 2).toPx()) / titles.size - 16.dp.toPx() }
        val label = remember(titles, style, density, room) {
            val widest = titles.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }
            style.copy(fontSize = style.fontSize * (floor(room / widest * 50) / 50).coerceIn(0.5f, 1f))
        }
        Row(
            // На карточках это переключатель: выбранный раздел занимает свою часть целиком и едет вслед за страницей.
            if (flat) {
                Modifier.fillMaxWidth().selectableGroup()
            } else {
                Modifier.padding(start = CardGap, end = CardGap, top = 8.dp, bottom = 12.dp).fillMaxWidth().clip(RailShape).background(Palette.Rail)
                    .drawBehind { drawThumb(place(), titles.size) }.selectableGroup()
            },
        ) {
            titles.forEachIndexed { i, title ->
                val selected = pager.currentPage == i
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .selectable(selected, source, indication = null, role = Role.Tab) { onSelect(i) }
                        .scale(pressScale(source, 0.93f))
                        .heightIn(min = if (flat) 50.dp else 46.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneLine(title, label, if (selected) Palette.Ivory else Palette.TextSecondary)
                }
            }
        }
        if (flat) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).drawBehind {
                val line = 1.dp.toPx()
                drawRect(Palette.Divider, Offset(0f, size.height - line), Size(size.width, line))
                val tab = size.width / titles.size
                drawRect(Palette.Ivory, Offset(place() * tab, 0f), Size(tab, size.height))
            },
        )
    }
}

private val RailShape = RoundedCornerShape(16.dp)

private fun DrawScope.drawThumb(place: Float, count: Int) {
    val tab = Size(size.width / count, size.height)
    drawRoundRect(Palette.Thumb, Offset(place * tab.width, 0f), tab, CornerRadius(16.dp.toPx()))
}

/**
 * Экран из нескольких разделов: вкладки сверху и страницы, которые листаются нажатием или пальцем.
 * Каждый раздел помнит, где его оставили; «назад» возвращает к первому.
 *
 * @param section открытый раздел. Его помнит вызывающий: с других экранов ведут именно к нужному.
 */
@Composable
fun SectionPages(titles: List<String>, section: Int, onSection: (Int) -> Unit, page: @Composable (Int) -> Unit) {
    // Листание здесь не сохраняем: второе место памяти спорило бы с [section].
    val pager = remember { PagerState(currentPage = section) { titles.size } }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val settled by rememberUpdatedState(onSection)
    val open: (Int) -> Unit = { p -> scope.launch { pager.animateScrollToPage(p, animationSpec = Motion.glide()) } }
    BackHandler(pager.currentPage != 0) { open(0) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { settled(it) } }
    // Клавиатура поиска не должна остаться над соседним разделом.
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { focus.clearFocus() } }
    LaunchedEffect(section) { if (section != pager.settledPage && !pager.isScrollInProgress) pager.scrollToPage(section) }
    Column(Modifier.fillMaxSize()) {
        SectionTabs(titles, pager, open)
        // Соседний раздел готов заранее, иначе при первом свайпе он приезжал бы пустым.
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page(it) }
    }
}
