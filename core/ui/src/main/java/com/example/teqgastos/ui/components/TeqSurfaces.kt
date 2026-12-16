package com.example.teqgastos.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.teqgastos.ui.theme.LocalIsDarkTheme
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqPrimary

/**
 * Modificador Neumorphism (Soft UI) con sistema de doble sombra:
 * - Luz cenital superior izquierda (highlight).
 * - Oclusión ambiental suave inferior derecha (shadow).
 * Armonizado con la paleta clara (TeqLinen) y oscura (TeqNight) de TeqGastos.
 */
fun Modifier.neumorphicShadow(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
    isDark: Boolean = false
): Modifier = this.drawBehind {
    val elevationPx = elevation.toPx()
    if (elevationPx <= 0.5f) return@drawBehind

    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
    val offsetPx = elevationPx * 0.65f
    val blurPx = (elevationPx * 1.45f).coerceAtLeast(1f)

    val lightColor = if (isDark) {
        Color(0xFF2D5B51).copy(alpha = 0.52f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }
    val darkColor = if (isDark) {
        Color(0xFF040C0A).copy(alpha = 0.82f)
    } else {
        Color(0xFFB5AC9B).copy(alpha = 0.62f)
    }

    drawIntoCanvas { canvas ->
        val lightPaint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            color = lightColor.toArgb()
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.nativeCanvas.drawRoundRect(
            -offsetPx,
            -offsetPx,
            size.width - offsetPx,
            size.height - offsetPx,
            radiusPx,
            radiusPx,
            lightPaint
        )

        val darkPaint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            color = darkColor.toArgb()
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.nativeCanvas.drawRoundRect(
            offsetPx,
            offsetPx,
            size.width + offsetPx,
            size.height + offsetPx,
            radiusPx,
            radiusPx,
            darkPaint
        )
    }
}

@Composable
private fun neumorphicBevelBorder(isDark: Boolean, pressed: Boolean = false): BorderStroke {
    val topLeft = if (isDark) {
        Color(0xFF3A6F63).copy(alpha = if (pressed) 0.25f else 0.58f)
    } else {
        Color.White.copy(alpha = if (pressed) 0.45f else 0.90f)
    }
    val bottomRight = if (isDark) {
        Color(0xFF06110F).copy(alpha = if (pressed) 0.70f else 0.55f)
    } else {
        Color(0xFFC0B8A8).copy(alpha = if (pressed) 0.55f else 0.42f)
    }
    return BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(topLeft, Color.Transparent, bottomRight)
        )
    )
}

@Composable
fun TeqCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedElevation by animateDpAsState(
        targetValue = if (onClick != null && isPressed) 1.5.dp else elevation,
        animationSpec = tween(durationMillis = 120),
        label = "neuCardElevation"
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "neuCardScale"
    )

    val border = neumorphicBevelBorder(isDark = isDark, pressed = onClick != null && isPressed)
    val neuModifier = modifier
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
        .neumorphicShadow(
            cornerRadius = cornerRadius,
            elevation = animatedElevation,
            isDark = isDark
        )
    val body: @Composable () -> Unit = { Column(Modifier.padding(16.dp), content = content) }

    if (onClick == null) {
        Surface(
            modifier = neuModifier,
            shape = shape,
            color = backgroundColor,
            border = border,
            content = body
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = neuModifier,
            shape = shape,
            color = backgroundColor,
            border = border,
            interactionSource = interactionSource,
            content = body
        )
    }
}

@Composable
fun TeqButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedElevation by animateDpAsState(
        targetValue = when {
            !enabled -> 0.dp
            isPressed -> 1.dp
            else -> 5.dp
        },
        animationSpec = tween(durationMillis = 110),
        label = "neuButtonElevation"
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.975f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "neuButtonScale"
    )

    val pillShape = RoundedCornerShape(50)
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .neumorphicShadow(
                cornerRadius = 28.dp,
                elevation = animatedElevation,
                isDark = isDark
            ),
        shape = pillShape,
        border = if (enabled) {
            BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isPressed) 0.15f else 0.38f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.22f)
                    )
                )
            )
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        content = content
    )
}

@Composable
fun TeqExtendedFab(
    onClick: () -> Unit,
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    expanded: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedElevation by animateDpAsState(
        targetValue = if (isPressed) 1.5.dp else 6.dp,
        animationSpec = tween(durationMillis = 110),
        label = "neuFabElevation"
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "neuFabScale"
    )

    ExtendedFloatingActionButton(
        onClick = onClick,
        text = { Text(text, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleSmall) },
        icon = { Icon(icon, contentDescription = null) },
        interactionSource = interactionSource,
        modifier = modifier
            .semantics { contentDescription = text }
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .neumorphicShadow(
                cornerRadius = 28.dp,
                elevation = animatedElevation,
                isDark = isDark
            ),
        expanded = expanded,
        shape = RoundedCornerShape(50),
        containerColor = TeqLime,
        contentColor = TeqPrimary,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        )
    )
}

/**
 * Contenedor hundido (inset) para secciones de resumen o campos bajo relieve.
 */
@Composable
fun NeumorphicInset(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val insetBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val insetBorder = BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                Color.Transparent,
                Color.White.copy(alpha = if (isDark) 0.12f else 0.70f)
            )
        )
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = insetBg,
        border = insetBorder
    ) {
        Column(Modifier.padding(14.dp), content = content)
    }
}
