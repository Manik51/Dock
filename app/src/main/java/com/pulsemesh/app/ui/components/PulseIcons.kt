package com.pulsemesh.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsemesh.app.ui.theme.PulseColors

object PulseIcons {
    @Composable
    fun KeyIcon(tint: Color = PulseColors.TextSecondary, size: Dp = 14.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val s = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(
                color = tint,
                radius = this.size.minDimension * 0.22f,
                center = Offset(this.size.width * 0.3f, this.size.height * 0.5f),
                style = s
            )
            drawLine(
                color = tint,
                start = Offset(this.size.width * 0.52f, this.size.height * 0.5f),
                end = Offset(this.size.width * 0.9f, this.size.height * 0.5f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(this.size.width * 0.78f, this.size.height * 0.5f),
                end = Offset(this.size.width * 0.78f, this.size.height * 0.74f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    @Composable
    fun MenuLinesIcon(tint: Color = PulseColors.ObsidianBg, size: Dp = 16.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 2.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawLine(tint, Offset(w * 0.18f, h * 0.30f), Offset(w * 0.82f, h * 0.30f), sw, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.66f, h * 0.50f), sw, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.18f, h * 0.70f), Offset(w * 0.48f, h * 0.70f), sw, StrokeCap.Round)
        }
    }

    @Composable
    fun MicIcon(tint: Color = Color.White, size: Dp = 22.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 1.8.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.36f, h * 0.12f),
                size = Size(w * 0.28f, h * 0.46f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(sw)
            )
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.22f, h * 0.28f),
                size = Size(w * 0.56f, h * 0.42f),
                style = Stroke(sw, cap = StrokeCap.Round)
            )
            drawLine(tint, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.88f), sw, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), sw, StrokeCap.Round)
        }
    }

    @Composable
    fun MapPinIcon(tint: Color, size: Dp = 20.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 1.7.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawCircle(tint, radius = w * 0.26f, center = Offset(w * 0.5f, h * 0.40f), style = Stroke(sw))
            drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.40f))
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.54f)
                lineTo(w * 0.5f, h * 0.86f)
                lineTo(w * 0.72f, h * 0.54f)
            }
            drawPath(path, color = tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun ChatBubbleIcon(tint: Color, size: Dp = 20.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 1.7.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.16f, h * 0.20f),
                size = Size(w * 0.68f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(sw)
            )
            drawLine(tint, Offset(w * 0.32f, h * 0.40f), Offset(w * 0.68f, h * 0.40f), sw * 0.8f, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.32f, h * 0.54f), Offset(w * 0.54f, h * 0.54f), sw * 0.8f, StrokeCap.Round)
        }
    }

    @Composable
    fun UsersIcon(tint: Color, size: Dp = 20.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 1.7.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.42f, h * 0.34f), style = Stroke(sw))
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.18f, h * 0.58f),
                size = Size(w * 0.48f, h * 0.44f),
                style = Stroke(sw, cap = StrokeCap.Round)
            )
            drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.72f, h * 0.38f), style = Stroke(sw))
        }
    }

    @Composable
    fun SosAlertIcon(tint: Color, size: Dp = 20.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val sw = 1.7.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            drawCircle(tint, radius = w * 0.36f, style = Stroke(sw))
            drawLine(tint, Offset(w * 0.5f, h * 0.32f), Offset(w * 0.5f, h * 0.54f), sw, StrokeCap.Round)
            drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.67f))
        }
    }

    @Composable
    fun PlusIcon(tint: Color = PulseColors.TextPrimary, size: Dp = 15.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val sw = 1.5.dp.toPx()
            drawLine(tint, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.8f), strokeWidth = sw)
        }
    }

    @Composable
    fun MinusIcon(tint: Color = PulseColors.TextPrimary, size: Dp = 15.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            drawLine(tint, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), strokeWidth = 1.5.dp.toPx())
        }
    }

    @Composable
    fun CrosshairIcon(tint: Color = PulseColors.TextPrimary, size: Dp = 15.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val sw = 1.3.dp.toPx()
            drawCircle(tint, radius = w * 0.28f, style = Stroke(sw))
            drawLine(tint, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.25f), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.5f, h * 0.75f), Offset(w * 0.5f, h * 0.92f), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.25f, h * 0.5f), strokeWidth = sw)
            drawLine(tint, Offset(w * 0.75f, h * 0.5f), Offset(w * 0.92f, h * 0.5f), strokeWidth = sw)
        }
    }

    @Composable
    fun CompassIcon(tint: Color = PulseColors.TextSecondary, size: Dp = 15.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val sw = 1.3.dp.toPx()
            drawCircle(tint, radius = w * 0.4f, style = Stroke(sw))
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.22f)
                lineTo(w * 0.62f, h * 0.55f)
                lineTo(w * 0.5f, h * 0.48f)
                lineTo(w * 0.38f, h * 0.55f)
                close()
            }
            drawPath(path, color = tint)
        }
    }

    @Composable
    fun ChevronIcon(up: Boolean, tint: Color = PulseColors.TextSecondary, size: Dp = 14.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                if (up) {
                    moveTo(w * 0.2f, h * 0.65f)
                    lineTo(w * 0.5f, h * 0.35f)
                    lineTo(w * 0.8f, h * 0.65f)
                } else {
                    moveTo(w * 0.2f, h * 0.35f)
                    lineTo(w * 0.5f, h * 0.65f)
                    lineTo(w * 0.8f, h * 0.35f)
                }
            }
            drawPath(path, color = tint, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter))
        }
    }

    @Composable
    fun BackArrowIcon(tint: Color = PulseColors.TextPrimary, size: Dp = 16.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val sw = 1.5.dp.toPx()
            drawLine(tint, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.22f, h * 0.5f), strokeWidth = sw)
            val path = Path().apply {
                moveTo(w * 0.46f, h * 0.24f)
                lineTo(w * 0.2f, h * 0.5f)
                lineTo(w * 0.46f, h * 0.76f)
            }
            drawPath(path, color = tint, style = Stroke(sw, cap = StrokeCap.Square, join = StrokeJoin.Miter))
        }
    }

    @Composable
    fun PlayPauseIcon(isPlaying: Boolean, tint: Color = PulseColors.TextPrimary, size: Dp = 14.dp) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            if (isPlaying) {
                val sw = 2.dp.toPx()
                drawLine(tint, Offset(w * 0.34f, h * 0.22f), Offset(w * 0.34f, h * 0.78f), strokeWidth = sw)
                drawLine(tint, Offset(w * 0.66f, h * 0.22f), Offset(w * 0.66f, h * 0.78f), strokeWidth = sw)
            } else {
                val path = Path().apply {
                    moveTo(w * 0.28f, h * 0.2f)
                    lineTo(w * 0.8f, h * 0.5f)
                    lineTo(w * 0.28f, h * 0.8f)
                    close()
                }
                drawPath(path, color = tint)
            }
        }
    }
}
