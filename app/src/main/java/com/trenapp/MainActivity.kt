package com.trenapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.content.Intent
import androidx.lifecycle.lifecycleScope
import com.trenapp.domain.AppVisibility
import com.trenapp.domain.WorkoutLive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.trenapp.ui.AppRoot
import com.trenapp.ui.theme.TrenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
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
    }
}
