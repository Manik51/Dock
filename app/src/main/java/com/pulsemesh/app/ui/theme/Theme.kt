package com.pulsemesh.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Fluid iOS-style spring & bezier motion specifications.
 */
object PulseMotion {
    val MechanicalEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> mechanicalTween(durationMillis: Int = 260): TweenSpec<T> = tween(
        durationMillis = durationMillis,
        easing = MechanicalEasing
    )

    fun <T> mechanicalSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

private val PulseDarkColorScheme = darkColorScheme(
    primary = PulseColors.IceCyan,
    onPrimary = PulseColors.ObsidianBg,
    secondary = PulseColors.TextSecondary,
    onSecondary = PulseColors.ObsidianBg,
    tertiary = PulseColors.SignalRed,
    onTertiary = PulseColors.TextPrimary,
    background = PulseColors.ObsidianBg,
    onBackground = PulseColors.TextPrimary,
    surface = PulseColors.GraphitePanel,
    onSurface = PulseColors.TextPrimary,
    surfaceVariant = PulseColors.GraphiteElevated,
    onSurfaceVariant = PulseColors.TextSecondary,
    outline = PulseColors.Hairline,
    outlineVariant = PulseColors.HairlineSubtle,
    error = PulseColors.SignalRed,
    onError = PulseColors.TextPrimary
)

private val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PulseMeshTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PulseDarkColorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}
