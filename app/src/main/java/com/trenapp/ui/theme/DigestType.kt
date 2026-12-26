package com.trenapp.ui.theme

import com.trenapp.i18n.I18n
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.sp
import com.trenapp.R

@OptIn(ExperimentalTextApi::class)
private fun sofia(weight: Int) = Font(
    R.font.sofia_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Тонкий технический шрифт: только дайджест тренировки и картинки, которыми делятся. Остальной интерфейс — SofiaSemi. */
val Sofia = FontFamily(sofia(300), sofia(400), sofia(500))

/** Подписи вокруг фигуры рисует DigestArt, здесь — текст над ней и под ней. */
object DigestType {
    val title = style(27, 300, 32)
    val date = style(13, 400, 18)
    val stat = style(20, 300, 26)
    val unit = style(13, 400, 18)
    val row = style(14, 400, 20)
    val value = style(14, 500, 20)
    val note = style(12, 400, 17)

    private fun style(size: Int, weight: Int, line: Int) = TextStyle(
        fontFamily = Sofia,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        // Без языка этот шрифт рисует кириллицу по-болгарски.
        localeList = LocaleList(I18n.lang.tag),
    )
}
