package com.trenapp.ui

import com.trenapp.ui.screens.profile.SignalStatus
import com.trenapp.ui.screens.profile.pulseText
import com.trenapp.ui.screens.profile.restLabel
import com.trenapp.ui.screens.profile.signalProblem
import com.trenapp.ui.screens.profile.signalsText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Строки «Профиля»: под каждым пунктом сказано, как он настроен. */
class ProfileRowsTest {
    private val ok = SignalStatus(
        notifications = true, restChannel = true, liveChannel = true, promoted = null, battery = true, overlay = false,
    )

    @Test
    fun problemOnlyWhenSignalMayNotCome() {
        assertNull(signalProblem(ok))
        // Капсула и значок не влияют на сигнал об отдыхе: предупреждать не о чем.
        assertNull(signalProblem(ok.copy(liveChannel = false, promoted = false)))
        assertTrue(signalProblem(ok.copy(notifications = false))!!.startsWith("Уведомления выключены"))
        assertTrue(signalProblem(ok.copy(restChannel = false))!!.startsWith("Сигнал конца отдыха"))
        assertTrue(signalProblem(ok.copy(battery = false))!!.startsWith("Телефон может"))
        // «Уже разрешил» снимает предупреждение: у vivo система своё разрешение не показывает.
        assertNull(signalProblem(ok.copy(battery = false, marked = setOf(SignalStatus.MARK_BATTERY))))
    }

    @Test
    fun rowsSayWhatIsSet() {
        assertEquals("звук и вибрация", signalsText(sound = true, vibration = true))
        assertEquals("вибрация без звука", signalsText(sound = false, vibration = true))
        assertEquals("без звука и вибрации", signalsText(sound = false, vibration = false))
        assertEquals("Подключить часы или нагрудный датчик", pulseText("", watch = false))
        assertEquals("Polar H10 и часы", pulseText("Polar H10", watch = true))
        assertEquals("1:30", restLabel(90))
        assertEquals("2 мин", restLabel(120))
    }
}
