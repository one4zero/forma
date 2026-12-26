package com.trenapp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.content.Intent
import androidx.lifecycle.lifecycleScope
import com.trenapp.domain.AppVisibility
import com.trenapp.domain.WorkoutLive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.trenapp.i18n.I18n
import com.trenapp.ui.AppRoot
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.TrenTheme
import com.trenapp.ui.theme.dress

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(I18n.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        Look.follow(resources.configuration)
        dress()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readOpenWorkout(intent)
        setContent {
            TrenTheme {
                AppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readOpenWorkout(intent)
    }

    /** Нажали на уведомление тренировки: открыть её экран. */
    private fun readOpenWorkout(intent: Intent?) {
        val id = intent?.getLongExtra(WorkoutLive.EXTRA_OPEN_WORKOUT, -1L) ?: -1L
        if (id > 0) openWorkout.value = id
    }

    override fun onStart() {
        super.onStart()
        AppVisibility.started++
        // Тренировка шла, а приложение выгружали: возвращаем живое уведомление.
        val container = (application as TrenApp).container
        lifecycleScope.launch {
            if (container.workouts.unfinished.first() != null) WorkoutLive.start(this@MainActivity)
        }
        container.heartRate.retry()
        container.account.onOpen()
        // Часы выгружают пульс в Health Connect с задержкой: подтягиваем его к прошлым кардио.
        container.appScope.launch { container.pulse.fillMissing() }
    }

    companion object {
        /** Какую тренировку открыть по нажатию на уведомление; null — ничего. */
        val openWorkout = MutableStateFlow<Long?>(null)
    }

    override fun onStop() {
        super.onStop()
        AppVisibility.started = (AppVisibility.started - 1).coerceAtLeast(0)
        (application as TrenApp).container.account.onClose()
    }
}
