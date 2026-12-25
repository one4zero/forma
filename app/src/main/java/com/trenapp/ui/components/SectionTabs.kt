package com.trenapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Разделы одного экрана: вкладки закреплены вверху от края до края, под выбранной черта.
 * Разделы листаются и пальцем, черта при этом идёт за страницей.
 */
@Composable
fun SectionTabs(titles: List<String>, pager: PagerState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Palette.Ground)) {
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            titles.forEachIndexed { i, title ->
                val selected = pager.currentPage == i
                Box(
                    Modifier
                        .weight(1f)
                        .selectable(selected = selected, role = Role.Tab) { onSelect(i) }
                        .heightIn(min = 50.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneLine(title, MaterialTheme.typography.titleMedium, if (selected) Palette.Ivory else Palette.TextSecondary)
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(3.dp).drawBehind {
                val line = 1.dp.toPx()
                drawRect(Palette.Divider, Offset(0f, size.height - line), Size(size.width, line))
                val tab = size.width / titles.size
                drawRect(Palette.Ivory, Offset((pager.currentPage + pager.currentPageOffsetFraction) * tab, 0f), Size(tab, size.height))
            },
        )
    }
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
    val open: (Int) -> Unit = { p -> scope.launch { pager.animateScrollToPage(p) } }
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
