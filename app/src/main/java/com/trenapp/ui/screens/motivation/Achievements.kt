package com.trenapp.ui.screens.motivation

import com.trenapp.i18n.I18n
import com.trenapp.i18n.t
import com.trenapp.ui.components.OnCard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trenapp.domain.Achievement
import com.trenapp.domain.AchievementGroup
import com.trenapp.domain.BadgePose
import com.trenapp.ui.appContainer
import com.trenapp.ui.badge.Badge
import com.trenapp.ui.badge.BadgeReveal
import com.trenapp.ui.badge.BadgeTurn
import com.trenapp.ui.badge.tilted
import com.trenapp.ui.components.Meter
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.rememberTilt
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val longDate get() = DateTimeFormatter.ofPattern("d MMMM yyyy", I18n.locale)
private val engraved get() = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private val rest = BadgePose()

/** Витрина: все значки по группам. Полученные блестят, остальные — сырой металл без эмали. */
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val container = appContainer()
    var list by remember { mutableStateOf<List<Achievement>?>(null) }
    LaunchedEffect(Unit) { list = container.motivation.achievements() }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val tilt = rememberTilt()
    val grid = rememberLazyGridState()
    // Пока список едет, свет на значках стоит: иначе шейдер каждого значка считался бы заново в каждом кадре прокрутки.
    val calm = remember { mutableStateOf(tilt.value) }
    LaunchedEffect(grid) {
        snapshotFlow { if (grid.isScrollInProgress) null else tilt.value }.collect { if (it != null) calm.value = it }
    }
    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        Header(t("Достижения"), onBack)
        val all = list ?: return@Column
        // При крупном шрифте длинные слова в три колонки не помещаются: «подтягиваний» рвалось бы посередине.
        val cell = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 136.dp else 104.dp
        LazyVerticalGrid(
            GridCells.Adaptive(cell),
            state = grid,
            contentPadding = PaddingValues(start = PagePad, end = PagePad, top = 4.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Получено {0} из {1}", all.count { it.unlocked }, all.size), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
            AchievementGroup.entries.forEach { g ->
                val rows = all.filter { it.group == g }
                if (rows.isEmpty()) return@forEach
                item(key = g.name, span = { GridItemSpan(maxLineSpan) }) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
                }
                items(rows, key = { it.id }) { a -> Shelf(a, calm) { opened = a.id } }
            }
        }
    }
    list?.firstOrNull { it.id == opened }?.let { AchievementSheet(it, tilt) { opened = null } }
}

/** Один значок на полке: сам значок, название и, пока он не получен, сколько уже есть. */
@Composable
private fun Shelf(a: Achievement, tilt: State<Offset>, onOpen: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onOpen)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "${a.title}, ${if (a.unlocked) t("получено") else a.progress}"
                onClick { onOpen(); true }
            }
            .padding(bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Свой слой: при прокрутке система двигает готовый рисунок, а не рисует значок заново.
        Badge(
            a.badge, locked = !a.unlocked, size = 104.dp,
            modifier = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) { rest.tilted(tilt.value) }
        Spacer(Modifier.height(4.dp))
        Text(a.title, style = MaterialTheme.typography.bodyMedium, color = if (a.unlocked) Palette.Ivory else Palette.TextSecondary, textAlign = TextAlign.Center)
        if (!a.unlocked) Text(a.progress, style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint, textAlign = TextAlign.Center)
    }
}

/** Один значок крупно: его можно повернуть пальцем, на обороте выгравирован день. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementSheet(a: Achievement, tilt: State<Offset>, onDismiss: () -> Unit) {
    OnCard {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Palette.Card,
            scrimColor = Palette.Scrim,
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val day = a.day?.takeIf { a.unlocked }?.let(LocalDate::ofEpochDay)
                BadgeTurn(a.badge, a.title, locked = !a.unlocked, date = day?.format(engraved), size = 280.dp, tilt = tilt)
                Spacer(Modifier.height(12.dp))
                Text(a.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(a.text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                if (a.unlocked) {
                    Text(if (day != null) t("Получено {0}", day.format(longDate)) else t("Получено"), style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
                } else {
                    Text(a.progress, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Spacer(Modifier.height(8.dp))
                    Meter(a.fraction, Palette.Ivory, Modifier.width(200.dp), height = 6.dp)
                }
            }
        }
    }
}

/** Новые достижения в итогах тренировки: значки вкатываются по очереди, когда карточка показалась на экране. */
@Composable
fun FreshAchievementsCard(list: List<Achievement>) {
    val tilt = rememberTilt()
    var seen by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    SoftCard(Modifier.onVisibilityChanged(minFractionVisible = 0.6f) { if (it) seen = true }, padding = PaddingValues(top = 16.dp, bottom = 4.dp)) {
        Text(if (list.size == 1) t("Новое достижение") else t("Новые достижения"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        list.forEachIndexed { i, a ->
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { opened = a.id },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgeReveal(a.badge, 112.dp, tilt, wait = 150 + i * 350, play = seen)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(a.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Text(a.text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                }
            }
        }
    }
    list.firstOrNull { it.id == opened }?.let { AchievementSheet(it, tilt) { opened = null } }
}
