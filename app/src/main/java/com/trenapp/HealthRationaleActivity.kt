package com.trenapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.domain.AppVisibility
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import com.trenapp.ui.theme.TrenTheme

/** Health Connect показывает это окно, когда человек спрашивает, зачем приложению пульс. */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            TrenTheme {
                Column(
                    Modifier.fillMaxSize().background(Palette.Ground).safeDrawingPadding().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Зачем FORMA пульс", style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Text(
                        "FORMA читает только пульс и только за время кардио: ходьбы, бега, велотренажёра. " +
                            "По нему у подхода появляются средний и максимальный пульс, они видны в истории тренировок и в выгрузке.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                    )
                    Text(
                        "Пульс хранится вместе с тренировками на этом телефоне, в интернет FORMA его не отправляет и в Health Connect ничего не пишет. " +
                            "Если в телефоне включено резервное копирование, он попадёт и в копию вашего аккаунта Google. " +
                            "Доступ можно отозвать в любой момент в настройках Health Connect.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.TextSecondary,
                    )
                    TonalButton("Понятно", { finish() })
                }
            }
        }
    }

    // Это тоже экран FORMA: капсула у камеры над ним не нужна.
    override fun onStart() {
        super.onStart()
        AppVisibility.started++
    }

    override fun onStop() {
        super.onStop()
        AppVisibility.started = (AppVisibility.started - 1).coerceAtLeast(0)
    }
}
