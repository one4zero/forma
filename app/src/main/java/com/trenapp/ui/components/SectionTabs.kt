package com.trenapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette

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
