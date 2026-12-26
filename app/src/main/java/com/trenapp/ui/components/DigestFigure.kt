package com.trenapp.ui.components

import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.percent
import com.trenapp.i18n.t
import com.trenapp.ui.theme.ControlShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.DigestPlan
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.appContainer
import com.trenapp.ui.theme.DigestType
import com.trenapp.ui.theme.Palette

@Composable
fun rememberDigestArt(): DigestArt {
    val context = LocalContext.current
    val density = LocalDensity.current
    val shades = Palette.now
    val ground = underColor()
    return remember(density, shades, ground) { DigestArt(thinFace(context), density.density, shades, ground) { with(density) { it.sp.toDp().value } } }
}

/**
 * Куда ушла нагрузка: фигура, которую можно повернуть, с линиями к главным мышцам.
 * Если телефон не покажет живую, стоит плоская: левая половина спереди, правая сзади.
 *
 * @param width ширина поля; место под рисунок занято сразу, даже если он ещё не готов
 */
@Composable
fun DigestFigure(digest: WorkoutDigest, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val art = rememberDigestArt()
    val context = LocalContext.current
    var live by rememberSaveable { mutableStateOf(canShowLive(context)) }
    var plan by remember { mutableStateOf<DigestPlan?>(null) }
    var open by rememberSaveable { mutableStateOf(false) }
    val rest = plan?.rest.orEmpty()
    Column(modifier.width(width)) {
        Box(
            Modifier
                .size(width, height + art.captionHeight.dp)
                .semantics { contentDescription = t("Куда ушла нагрузка: ") + digest.percents.joinToString(", ") { (m, p) -> "${m.title.low()} ${percent(p)}" } },
        ) {
            if (live) {
                LiveFigure(digest, width, height, onFail = { live = false }, onPlan = { plan = it })
                val hidden by appContainer().profileStore.hiddenTips.collectAsStateWithLifecycle(initialValue = null)
                if (plan != null && hidden?.contains(TURN_TIP) == false) {
                    Text(t("Фигуру можно повернуть"), style = DigestType.note, color = Palette.TextHint, maxLines = 1, modifier = Modifier.align(Alignment.BottomCenter))
                }
            } else {
                FlatFigure(digest, width, height, art) { plan = it }
            }
            plan?.takeIf { rest.size > 1 }?.let { p ->
                val (w, h) = art.restSize(p)
                // Нажимаем не только на буквы: вокруг строки есть поле. Сама надпись нарисована на фигуре под ним,
                // бледнеть здесь нечему, поэтому подсветка обычная.
                Box(
                    Modifier
                        .offset((-8).dp, (p.restTop - 8).dp)
                        .size((w + 16).dp, maxOf(h + 14, 48f).dp)
                        .clip(ControlShape)
                        .clickable(
                            remember { MutableInteractionSource() }, ripple(), role = Role.Button,
                            onClickLabel = if (open) t("Свернуть список мышц") else t("Показать список"),
                        ) { open = !open }
                        .semantics { contentDescription = "${DigestArt.restName(p)}, ${percent(p.restPercent)}" },
                )
            }
        }
        AnimatedVisibility(open && rest.size > 1) {
            Text(
                rest.joinToString(", ") { (m, p) -> "${m.title.low()}\u00a0${percent(p)}" }.cap(),
                style = DigestType.row,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/** Плоская фигура: луч проходит сверху вниз, за ним проступают мышцы. */
@Composable
private fun FlatFigure(digest: WorkoutDigest, width: Dp, height: Dp, art: DigestArt, onPlan: (DigestPlan) -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val picture by produceState<DigestPicture?>(null, digest, width, height, art) {
        val made = orNull { art.prepare(BodyPictures.load(context), digest, width.value, height.value, animated = true) }
        if (made == null) failed = true else onPlan(made.plan)
        value = made
    }
    if (failed) {
        // Памяти не хватило и на плоскую: проценты важнее рисунка.
        Text(
            digest.percents.joinToString("\n") { (m, p) -> "${m.title}\u00a0${percent(p)}" },
            style = DigestType.row,
            color = Palette.TextSecondary,
        )
        return
    }
    var played by rememberSaveable { mutableStateOf(!animationsOn(context)) }
    val time = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(picture != null) {
        if (picture == null || played) return@LaunchedEffect
        time.animateTo(1f, tween(1900, easing = LinearEasing))
        played = true
    }
    Canvas(Modifier.size(width, height + art.captionHeight.dp)) {
        val p = picture ?: return@Canvas
        drawIntoCanvas { art.draw(it.nativeCanvas, p, 0f, 0f, time.value) }
    }
}
