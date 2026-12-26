package com.trenapp

import com.trenapp.i18n.t
import android.content.Context
import android.os.Bundle
import com.trenapp.i18n.I18n
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.domain.AppVisibility
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.screens.profile.PolicyText
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import com.trenapp.ui.theme.TrenTheme
import com.trenapp.ui.theme.dress

/** Health Connect показывает это окно, когда человек спрашивает, зачем приложению пульс. */
class HealthRationaleActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(I18n.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        Look.follow(resources.configuration)
        dress()
        super.onCreate(savedInstanceState)
        setContent {
            TrenTheme {
                Column(
                    Modifier.fillMaxSize().background(Palette.Ground).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(t("Зачем KuwatUp пульс"), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Text(
                        t("KuwatUp читает только пульс и использует его только за время кардио: ходьбы, бега, велотренажёра. " +
                            "По нему у подхода появляются средний и максимальный пульс, они видны в истории тренировок и в выгрузке."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                    )
                    Text(
                        t("Пульс хранится вместе с тренировками на этом телефоне. Если вы вошли в аккаунт KuwatUp, он вместе с ними уходит на сервер Google в Европе, " +
                            "чтобы записи были на всех ваших телефонах. Другим людям и компаниям приложение его не передаёт. В Health Connect приложение ничего не пишет. " +
                            "Если в телефоне включено резервное копирование, он попадёт и в копию вашего аккаунта Google. " +
                            "Доступ можно отозвать в любой момент в настройках Health Connect."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                    )
                    TonalButton(t("Понятно"), { finish() })
                    Text(t("Политика конфиденциальности"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(top = 20.dp))
                    PolicyText()
                }
            }
        }
    }

    // Это тоже экран приложения: капсула у камеры над ним не нужна.
    override fun onStart() {
        super.onStart()
        AppVisibility.started++
    }

    override fun onStop() {
        super.onStop()
        AppVisibility.started = (AppVisibility.started - 1).coerceAtLeast(0)
    }
}
