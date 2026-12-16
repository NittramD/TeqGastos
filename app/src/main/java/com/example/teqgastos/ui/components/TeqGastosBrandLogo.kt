package com.example.teqgastos.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.teqgastos.R

@Composable
fun TeqGastosBrandLogo(size: Dp = 64.dp) {
    Image(
        painter = painterResource(R.drawable.ic_teqgastos_logo),
        contentDescription = null,
        modifier = Modifier.size(size)
    )
}
