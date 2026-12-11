package com.example.offlineplayer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Ic {
    PLAY, PAUSE, NEXT, PREV, SHUFFLE, REPEAT_ALL, REPEAT_ONE, SEQUENTIAL,
    HEART, HEART_OUTLINE, CHEVRON_DOWN, CHEVRON_UP, CHEVRON_LEFT, CHEVRON_RIGHT,
    NOTE, LIST, GEAR, PLUS, CHECK, LYRICS, PALETTE, COLOR, IMAGE, USER, BELL, BATTERY, GRID, BIGLIST, CLOSE, EDIT, SEARCH, LOCK, UNLOCK
}

/** Значки нарисованы кодом, без внешних библиотек иконок. */
@Composable
fun AppIcon(
    kind: Ic,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    iconSize: Dp = 24.dp
) {
    Canvas(modifier.size(iconSize)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun pt(x: Float, y: Float) = Offset(x * s, y * s)

        fun poly(close: Boolean, vararg pts: Pair<Float, Float>): Path {
            val path = Path()
            pts.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.first * s, p.second * s) else path.lineTo(p.first * s, p.second * s)
            }
            if (close) path.close()
            return path
        }

        fun heartPath(): Path = Path().apply {
            moveTo(12f * s, 21f * s)
            lineTo(10.6f * s, 19.8f * s)
            cubicTo(5.4f * s, 15.1f * s, 2f * s, 12f * s, 2f * s, 8.5f * s)
            cubicTo(2f * s, 5.4f * s, 4.4f * s, 3f * s, 7.5f * s, 3f * s)
            cubicTo(9.2f * s, 3f * s, 10.9f * s, 3.8f * s, 12f * s, 5.1f * s)
            cubicTo(13.1f * s, 3.8f * s, 14.8f * s, 3f * s, 16.5f * s, 3f * s)
            cubicTo(19.6f * s, 3f * s, 22f * s, 5.4f * s, 22f * s, 8.5f * s)
            cubicTo(22f * s, 12f * s, 18.6f * s, 15.1f * s, 13.4f * s, 19.8f * s)
            close()
        }

        fun bar(x: Float, y: Float, w: Float, h: Float) {
            drawRoundRect(
                color = tint,
                topLeft = pt(x, y),
                size = Size(w * s, h * s),
                cornerRadius = CornerRadius(1f * s)
            )
        }

        when (kind) {
            Ic.PLAY -> drawPath(poly(true, 7f to 4.5f, 7f to 19.5f, 19.5f to 12f), tint)
            Ic.PAUSE -> {
                bar(6f, 5f, 4f, 14f)
                bar(14f, 5f, 4f, 14f)
            }
            Ic.NEXT -> {
                drawPath(poly(true, 5f to 5f, 5f to 19f, 15f to 12f), tint)
                bar(16.5f, 5f, 2.8f, 14f)
            }
            Ic.PREV -> {
                drawPath(poly(true, 19f to 5f, 19f to 19f, 9f to 12f), tint)
                bar(4.7f, 5f, 2.8f, 14f)
            }
            Ic.SHUFFLE -> {
                drawPath(poly(false, 3f to 7f, 7f to 7f, 15f to 17f, 18f to 17f), tint, style = stroke)
                drawPath(poly(false, 3f to 17f, 7f to 17f, 10f to 13.6f), tint, style = stroke)
                drawPath(poly(false, 12.6f to 10.4f, 15f to 7f, 18f to 7f), tint, style = stroke)
                drawPath(poly(true, 17.5f to 14f, 21.5f to 17f, 17.5f to 20f), tint)
                drawPath(poly(true, 17.5f to 4f, 21.5f to 7f, 17.5f to 10f), tint)
            }
            Ic.REPEAT_ALL, Ic.REPEAT_ONE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3.5f, 6.5f),
                    size = Size(17f * s, 11f * s),
                    cornerRadius = CornerRadius(3.5f * s),
                    style = stroke
                )
                drawPath(poly(true, 14f to 3f, 14f to 10f, 18.5f to 6.5f), tint)
                drawPath(poly(true, 10f to 14f, 10f to 21f, 5.5f to 17.5f), tint)
                if (kind == Ic.REPEAT_ONE) {
                    drawLine(tint, pt(12f, 9.8f), pt(12f, 14.4f), strokeWidth = 2f * s, cap = StrokeCap.Round)
                    drawLine(tint, pt(10.6f, 10.9f), pt(12f, 9.8f), strokeWidth = 2f * s, cap = StrokeCap.Round)
                }
            }
            Ic.SEQUENTIAL -> {
                bar(4f, 5.5f, 16f, 2.2f)
                bar(4f, 10.9f, 12f, 2.2f)
                bar(4f, 16.3f, 8f, 2.2f)
            }
            Ic.HEART -> drawPath(heartPath(), tint)
            Ic.HEART_OUTLINE -> drawPath(heartPath(), tint, style = Stroke(width = 2f * s, join = StrokeJoin.Round))
            Ic.CHEVRON_DOWN -> drawPath(poly(false, 5f to 9f, 12f to 16f, 19f to 9f), tint, style = stroke)
            Ic.CHEVRON_UP -> drawPath(poly(false, 5f to 15f, 12f to 8f, 19f to 15f), tint, style = stroke)
            Ic.CHEVRON_LEFT -> drawPath(poly(false, 15f to 5f, 8f to 12f, 15f to 19f), tint, style = stroke)
            Ic.CHEVRON_RIGHT -> drawPath(poly(false, 9f to 5f, 16f to 12f, 9f to 19f), tint, style = stroke)
            Ic.NOTE -> {
                drawCircle(tint, radius = 3.4f * s, center = pt(8f, 17f))
                drawRect(tint, topLeft = pt(10.4f, 4f), size = Size(2.2f * s, 13f * s))
                drawPath(poly(true, 12.6f to 4f, 19f to 7f, 19f to 10.5f, 12.6f to 7.6f), tint)
            }
            Ic.LIST -> {
                for (y in listOf(6f, 12f, 18f)) {
                    bar(9f, y - 1f, 12f, 2f)
                    drawCircle(tint, radius = 1.4f * s, center = pt(4.8f, y))
                }
            }
            Ic.GEAR -> {
                for (i in 0 until 8) {
                    rotate(i * 45f, pivot = pt(12f, 12f)) {
                        drawRoundRect(
                            color = tint,
                            topLeft = pt(10.4f, 2f),
                            size = Size(3.2f * s, 4.6f * s),
                            cornerRadius = CornerRadius(0.8f * s)
                        )
                    }
                }
                drawCircle(tint, radius = 6f * s, center = pt(12f, 12f), style = Stroke(width = 2.6f * s))
            }
            Ic.PLUS -> {
                drawLine(tint, pt(12f, 5f), pt(12f, 19f), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                drawLine(tint, pt(5f, 12f), pt(19f, 12f), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
            }
            Ic.CHECK -> drawPath(poly(false, 5f to 12.5f, 10f to 17.5f, 19f to 7f), tint, style = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
            Ic.LYRICS -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3f, 5f),
                    size = Size(18f * s, 14f * s),
                    cornerRadius = CornerRadius(3f * s),
                    style = stroke
                )
                bar(6.5f, 9.5f, 11f, 1.8f)
                bar(6.5f, 13.2f, 7f, 1.8f)
            }
            Ic.PALETTE -> {
                drawCircle(tint, radius = 9f * s, center = pt(12f, 12f), style = stroke)
                drawCircle(tint, radius = 1.6f * s, center = pt(8f, 10f))
                drawCircle(tint, radius = 1.6f * s, center = pt(12f, 7.5f))
                drawCircle(tint, radius = 1.6f * s, center = pt(16f, 10f))
                drawCircle(tint, radius = 1.6f * s, center = pt(10f, 15.5f))
            }
            Ic.COLOR -> {
                drawCircle(Color(0xFFFF4D4D).copy(alpha = 0.8f), radius = 5.5f * s, center = pt(9f, 9f))
                drawCircle(Color(0xFF3DDC84).copy(alpha = 0.8f), radius = 5.5f * s, center = pt(15f, 9f))
                drawCircle(Color(0xFF4D7CFF).copy(alpha = 0.8f), radius = 5.5f * s, center = pt(12f, 15f))
            }
            Ic.IMAGE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3f, 4f),
                    size = Size(18f * s, 16f * s),
                    cornerRadius = CornerRadius(3f * s),
                    style = stroke
                )
                drawPath(poly(true, 5.5f to 17.5f, 10f to 11f, 13f to 15f, 15f to 12.5f, 18.5f to 17.5f), tint)
                drawCircle(tint, radius = 1.6f * s, center = pt(16f, 8.5f))
            }
            Ic.USER -> {
                drawCircle(tint, radius = 3.8f * s, center = pt(12f, 8f))
                val body = Path().apply {
                    moveTo(4.5f * s, 20f * s)
                    cubicTo(4.5f * s, 15.5f * s, 8f * s, 13.5f * s, 12f * s, 13.5f * s)
                    cubicTo(16f * s, 13.5f * s, 19.5f * s, 15.5f * s, 19.5f * s, 20f * s)
                    close()
                }
                drawPath(body, tint)
            }
            Ic.BELL -> {
                val bell = Path().apply {
                    moveTo(12f * s, 3f * s)
                    cubicTo(8.5f * s, 3f * s, 6.5f * s, 5.8f * s, 6.5f * s, 9f * s)
                    lineTo(6.5f * s, 13f * s)
                    lineTo(4.5f * s, 16f * s)
                    lineTo(19.5f * s, 16f * s)
                    lineTo(17.5f * s, 13f * s)
                    lineTo(17.5f * s, 9f * s)
                    cubicTo(17.5f * s, 5.8f * s, 15.5f * s, 3f * s, 12f * s, 3f * s)
                    close()
                }
                drawPath(bell, tint)
                drawCircle(tint, radius = 1.9f * s, center = pt(12f, 19.2f))
            }
            Ic.BATTERY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(2.5f, 7f),
                    size = Size(16f * s, 10f * s),
                    cornerRadius = CornerRadius(2.5f * s),
                    style = stroke
                )
                bar(19.5f, 10.5f, 2f, 3f)
                bar(5f, 9.5f, 7f, 5f)
            }
            Ic.GRID -> {
                bar(4f, 4f, 7f, 7f)
                bar(13f, 4f, 7f, 7f)
                bar(4f, 13f, 7f, 7f)
                bar(13f, 13f, 7f, 7f)
            }
            Ic.BIGLIST -> {
                drawRoundRect(color = tint, topLeft = pt(3.5f, 4f), size = Size(17f * s, 6.5f * s), cornerRadius = CornerRadius(2f * s), style = stroke)
                drawRoundRect(color = tint, topLeft = pt(3.5f, 13.5f), size = Size(17f * s, 6.5f * s), cornerRadius = CornerRadius(2f * s), style = stroke)
                bar(7f, 6.3f, 7f, 1.8f)
                bar(7f, 15.8f, 7f, 1.8f)
            }
            Ic.CLOSE -> {
                drawLine(tint, pt(6f, 6f), pt(18f, 18f), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                drawLine(tint, pt(18f, 6f), pt(6f, 18f), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
            }
            Ic.EDIT -> {
                drawPath(poly(true, 4f to 20f, 5.2f to 15.2f, 15.4f to 5f, 19f to 8.6f, 8.8f to 18.8f), tint)
                drawPath(poly(true, 16.6f to 3.8f, 18f to 2.4f, 21.6f to 6f, 20.2f to 7.4f), tint)
            }
            Ic.SEARCH -> {
                drawCircle(tint, radius = 6.2f * s, center = pt(10.5f, 10.5f), style = stroke)
                drawLine(tint, pt(15.2f, 15.2f), pt(20.5f, 20.5f), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
            }
            Ic.LOCK -> {
                drawRoundRect(color = tint, topLeft = pt(5f, 10.5f), size = Size(14f * s, 10f * s), cornerRadius = CornerRadius(2.2f * s))
                drawArc(
                    color = tint, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = pt(7.5f, 3.5f), size = Size(9f * s, 9f * s), style = stroke
                )
                drawLine(tint, pt(7.5f, 8f), pt(7.5f, 10.8f), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(tint, pt(16.5f, 8f), pt(16.5f, 10.8f), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }
            Ic.UNLOCK -> {
                drawRoundRect(color = tint, topLeft = pt(5f, 10.5f), size = Size(14f * s, 10f * s), cornerRadius = CornerRadius(2.2f * s))
                drawArc(
                    color = tint, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = pt(7.5f, 1.5f), size = Size(9f * s, 9f * s), style = stroke
                )
                drawLine(tint, pt(7.5f, 6f), pt(7.5f, 10.8f), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(tint, pt(16.5f, 6f), pt(16.5f, 7.2f), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }
            else -> {}
        }
    }
}
