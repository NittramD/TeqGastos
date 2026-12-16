package com.example.teqgastos.ui.screens.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.teqgastos.ui.components.TeqGastosBrandLogo
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqPaper
import com.example.teqgastos.ui.theme.TeqPrimary
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
    splashDurationMillis: Long = 550L
) {
    val avanzar by rememberUpdatedState(onSplashFinished)
    LaunchedEffect(splashDurationMillis) {
        delay(splashDurationMillis)
        avanzar()
    }
    Column(
        modifier = modifier.fillMaxSize().background(TeqPrimary).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        TeqGastosBrandLogo(88.dp)
        Text("TeqGastos", style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Serif, color = TeqPaper)
        Text("TEQMED SpA", style = MaterialTheme.typography.labelLarge, color = TeqLime)
    }
}
