package com.trenapp.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.data.model.BodyPart
import com.trenapp.ui.theme.Palette

/** Выбор упражнения для замены или добавления. */
@Composable
fun ExercisePickerScreen(title: String, initialPart: String?, onBack: () -> Unit, onPick: (String) -> Unit) {
    val part = BodyPart.entries.firstOrNull { it.name == initialPart }
    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = Palette.Ivory,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        )
        ExerciseLibrary(onSelect = onPick, initialPart = part)
    }
}
