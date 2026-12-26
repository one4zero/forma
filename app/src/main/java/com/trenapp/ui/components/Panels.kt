package com.trenapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.ControlShape
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette

/*
 * Видов два, и человек выбирает сам ([Look.flat]). Ровный — «Чертёж»: разделы лежат на листе, главное стоит на полосе
 * от края до края. На карточках каждый раздел — отдельная панель. Тема, светлая или тёмная, меняет только цвета.
 * Экраны об этом не знают: они складываются из [Slab], [Block], [SoftCard] и строк с [cardRow].
 */

/** Содержимое уже стоит на карточке: разделы внутри делит черта, а не ещё одна карточка. */
val LocalOnCard = compositionLocalOf { false }

/**
 * Сколько места внизу вкладки занимает панель, которая плавает над списком; 0 — она стоит под ним.
 * null — это не вкладка: внизу только системные кнопки.
 */
val LocalBarSpace = compositionLocalOf<Dp?> { null }

/** Последний отступ списка. Сам список доходит до края экрана, поэтому карточки не обрываются над системными кнопками. */
@Composable
fun listEnd(space: Dp = 32.dp): Dp =
    space + (LocalBarSpace.current ?: WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())

/** От края экрана до карточки. */
val CardGap = 12.dp

/** От края карточки до текста. */
val CardPad = 18.dp

/** Просвет между карточками. */
val CardSpace = 12.dp

val PanelShape = RoundedCornerShape(24.dp)

private val ShadowTint = Color(0xFF141C24)

/** Мягкая тень под тем, что лежит или плавает над листом. */
fun Modifier.lift(shape: androidx.compose.ui.graphics.Shape = PanelShape, height: Dp = 5.dp): Modifier =
    (if (Look.dark) Color.Black else ShadowTint.copy(alpha = 0.35f)).let { shadow(height, shape, clip = false, ambientColor = it, spotColor = it) }

/** Карточка во всю ширину страницы. Нажатие подсвечивает её целиком. */
private fun Modifier.panel(): Modifier = fullBleed(PagePad - CardGap).fillMaxWidth().lift().background(Palette.Card, PanelShape)

/** Карточки сейчас рисуются: вид такой и мы ещё не внутри другой карточки. */
@Composable
private fun cards(): Boolean = !Look.flat && !LocalOnCard.current

/**
 * Спокойная полоса от края до края под главным на экране: на ней стоит то, на что смотрят и что меняют.
 * На экране она одна; содержимое внутри выровнено по полю страницы. На карточках это одна из них.
 */
@Composable
fun Slab(modifier: Modifier = Modifier, top: Dp = 22.dp, bottom: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) {
    val card = cards()
    Column(
        when {
            Look.flat -> modifier.fullBleed().fillMaxWidth().background(Palette.Slab).padding(start = PagePad, end = PagePad, top = top, bottom = bottom)
            card -> modifier.padding(bottom = CardSpace).panel().padding(start = CardPad, end = CardPad, top = top.coerceIn(8.dp, 18.dp), bottom = bottom.coerceIn(8.dp, 18.dp))
            else -> modifier.fillMaxWidth().padding(top = top, bottom = bottom)
        },
    ) { OnCard(card) { content() } }
}

/**
 * Раздел прямо на листе. В ровном виде это просто отступы [top] и [bottom], иначе — карточка со своими полями
 * [cardTop] и [cardBottom].
 */
@Composable
fun Block(
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    cardTop: Dp = 14.dp,
    cardBottom: Dp = 16.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val card = cards()
    Column(
        if (card) {
            modifier.padding(bottom = CardSpace).panel().padding(start = CardPad, end = CardPad, top = cardTop, bottom = cardBottom)
        } else {
            modifier.fillMaxWidth().padding(top = top, bottom = bottom)
        },
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
    ) { OnCard(card) { content() } }
}

@Composable
fun OnCard(card: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOnCard provides (card || LocalOnCard.current), content = content)
}

/**
 * Строка длинного списка, который лежит на одной карточке: крайние строки скругляют её углы.
 * В ровном виде ничего не меняет.
 */
fun Modifier.cardRow(first: Boolean, last: Boolean): Modifier {
    if (Look.flat) return this
    val r = 24.dp
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    return padding(bottom = if (last) CardSpace else 0.dp)
        .fullBleed(PagePad - CardGap)
        .fillMaxWidth()
        .background(Palette.Card, shape)
        .padding(start = CardPad, end = CardPad, top = if (first) 6.dp else 0.dp, bottom = if (last) 6.dp else 0.dp)
}

/**
 * Список и кнопка, закреплённая под ним. В ровном виде она стоит на своей полосе, на карточках плавает над списком,
 * который тает под ней.
 * @param content получает место, которое надо оставить в конце списка
 */
@Composable
fun PinnedBottom(bottom: (@Composable () -> Unit)?, content: @Composable (Dp) -> Unit) {
    val bar = LocalBarSpace.current ?: 0.dp
    val flat = Look.flat
    // Содержимое вызывается в одном месте: иначе при смене вида оно создавалось бы заново и теряло прокрутку и ввод.
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content(if (flat) 0.dp else bar + if (bottom != null) 64.dp else 0.dp)
            if (!flat && bottom != null) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(fade())
                        .padding(start = CardGap, end = CardGap, top = 26.dp, bottom = 10.dp + bar),
                ) { Box(Modifier.lift(ControlShape, 6.dp)) { bottom() } }
            }
        }
        if (flat && bottom != null) {
            Column(Modifier.fillMaxWidth().background(Palette.NavBar).padding(start = PagePad, end = PagePad, top = 12.dp, bottom = 10.dp + bar)) { bottom() }
        }
    }
}

/** Переключатель прямо на листе: у карточек он вровень с карточками, а не с их текстом. */
fun Modifier.rail(): Modifier = if (Look.flat) this else fullBleed(PagePad - CardGap)

/** Просвет, нужный только в ровном виде: у карточек расстояния свои. */
fun onSheet(space: Dp): Dp = if (Look.flat) space else 0.dp

/** Цвет, на котором стоит содержимое: сам лист или карточка на нём. */
@Composable
fun underColor(): Color = if (!Look.flat && LocalOnCard.current) Palette.Card else Palette.Ground

/** Полоса отдыха или паузы: у карточек она плавает, как вкладки. */
@Composable
fun Modifier.strip(): Modifier = if (Look.flat) {
    fillMaxWidth().background(Palette.NavBar).navigationBarsPadding()
} else {
    navigationBarsPadding().padding(start = CardGap, end = CardGap, top = 4.dp, bottom = 10.dp).fillMaxWidth()
        .lift(height = 10.dp).background(Palette.NavBar, PanelShape).clip(PanelShape)
}

/** Подложка тихой кнопки и плашки. На листе она цвета карточки, на карточке — на ступень плотнее. */
@Composable
fun softFill(): Color = if (Look.flat || LocalOnCard.current) Palette.CardHigh else Palette.Card

/**
 * Край списка, рядом с которым стоит панель, кнопка или полоса: карточки там тают, а не обрываются по прямой.
 * Включать, только если край не на краю экрана.
 */
fun Modifier.melt(bottom: Boolean = true, top: Boolean = false): Modifier = if (Look.flat || !(bottom || top)) this else drawWithContent {
    drawContent()
    val clear = Palette.Ground.copy(alpha = 0f)
    if (bottom) {
        val high = 28.dp.toPx()
        val y = size.height - high
        drawRect(Brush.verticalGradient(listOf(clear, Palette.Ground), startY = y, endY = size.height), Offset(0f, y), Size(size.width, high))
    }
    if (top) {
        val high = 12.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Palette.Ground, clear), startY = 0f, endY = high), Offset.Zero, Size(size.width, high))
    }
}

/** Лист тает книзу под тем, что над ним плавает: строки не обрываются на краю. */
fun fade(): Brush = Brush.verticalGradient(0f to Palette.Ground.copy(alpha = 0f), 0.45f to Palette.Ground.copy(alpha = 0.92f), 1f to Palette.Ground)
