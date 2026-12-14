package com.congge.easytierpanel.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.congge.easytierpanel.data.ByteSize
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.data.TrafficSample
import com.congge.easytierpanel.ui.theme.PanelColors
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Lightweight Canvas chart with a configurable rolling window, optional upload/download
 * series, soft gradient fills and nice y-axis ticks. No chart library.
 */
@Composable
fun SpeedChart(
    samples: List<TrafficSample>,
    modifier: Modifier = Modifier,
    sampling: SamplingSettings = SamplingSettings(),
    showUpload: Boolean = true,
    showDownload: Boolean = true,
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PanelColors.TextMuted.toArgb()
            textAlign = Paint.Align.RIGHT
        }
    }
    val hintPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PanelColors.TextMuted.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }
    val captionPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PanelColors.TextMuted.toArgb()
            textAlign = Paint.Align.LEFT
        }
    }
    val rightCaptionPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PanelColors.TextMuted.toArgb()
            textAlign = Paint.Align.RIGHT
        }
    }

    Canvas(modifier = modifier) {
        val left = 54.dp.toPx()
        val right = 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottomInset = 22.dp.toPx()
        val chartWidth = (size.width - left - right).coerceAtLeast(1f)
        val chartBottom = (size.height - bottomInset).coerceAtLeast(top + 1f)
        val chartHeight = chartBottom - top
        labelPaint.textSize = 9.5.sp.toPx()
        hintPaint.textSize = 12.sp.toPx()
        captionPaint.textSize = 9.5.sp.toPx()
        rightCaptionPaint.textSize = 9.5.sp.toPx()

        val slots = sampling.maxPoints.coerceAtLeast(2)
        val visible = samples.takeLast(slots)
        val peak = visible.maxOfOrNull {
            max(
                if (showUpload) it.uploadBytesPerSec else 0.0,
                if (showDownload) it.downloadBytesPerSec else 0.0,
            )
        } ?: 0.0
        val axisMax = niceAxisMax(peak)

        // Horizontal grid + y labels.
        val divisions = 4
        for (i in 0..divisions) {
            val fraction = i.toFloat() / divisions
            val y = chartBottom - chartHeight * fraction
            drawLine(
                color = PanelColors.Border.copy(alpha = if (i == 0) 0.95f else 0.68f),
                start = Offset(left, y),
                end = Offset(left + chartWidth, y),
                strokeWidth = if (i == 0) 1.2.dp.toPx() else 1.dp.toPx(),
            )
            val value = axisMax * fraction
            drawContext.canvas.nativeCanvas.drawText(
                ByteSize.formatRateAxis(value),
                left - 7.dp.toPx(),
                y + 3.5.dp.toPx(),
                labelPaint,
            )
        }

        // Vertical guide at the right edge ("now").
        drawLine(
            color = PanelColors.Border.copy(alpha = 0.35f),
            start = Offset(left + chartWidth, top),
            end = Offset(left + chartWidth, chartBottom),
            strokeWidth = 1.dp.toPx(),
        )

        if (visible.isEmpty()) {
            drawContext.canvas.nativeCanvas.drawText(
                "正在采样 · 下一次刷新后显示实时速率",
                left + chartWidth / 2f,
                top + chartHeight / 2f + 4.dp.toPx(),
                hintPaint,
            )
        } else {
            val slotWidth = chartWidth / (slots - 1)
            fun pointsFor(selector: (TrafficSample) -> Double): List<Offset> {
                return visible.mapIndexed { index, sample ->
                    val slotsFromRight = visible.lastIndex - index
                    val x = left + chartWidth - slotsFromRight * slotWidth
                    val rate = selector(sample).coerceAtLeast(0.0).coerceAtMost(axisMax)
                    val y = chartBottom - (rate / axisMax).toFloat() * chartHeight
                    Offset(x, y)
                }
            }
            val uploadPoints = pointsFor { it.uploadBytesPerSec }
            val downloadPoints = pointsFor { it.downloadBytesPerSec }

            fun drawSeries(points: List<Offset>, color: Color, strokeWidth: Float, markerRadius: Float) {
                if (points.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(points.first().x, chartBottom)
                        points.forEach { lineTo(it.x, it.y) }
                        lineTo(points.last().x, chartBottom)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.0f)),
                            startY = top,
                            endY = chartBottom,
                        ),
                    )
                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                    }
                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
                val last = points.last()
                if (points.size == 1) {
                    drawCircle(color = color.copy(alpha = 0.16f), radius = (markerRadius + 4.dp.toPx()), center = last)
                }
                drawCircle(color = color.copy(alpha = 0.20f), radius = (markerRadius + 3.dp.toPx()), center = last)
                drawCircle(color = color, radius = markerRadius, center = last)
            }

            // Download is the slightly wider blue ribbon; upload is a brighter green core.
            if (showDownload) {
                drawSeries(downloadPoints, PanelColors.Download, strokeWidth = 3.4.dp.toPx(), markerRadius = 4.2.dp.toPx())
            }
            if (showUpload) {
                drawSeries(uploadPoints, PanelColors.Upload, strokeWidth = 1.9.dp.toPx(), markerRadius = 2.8.dp.toPx())
            }
        }

        val captionY = size.height - 4.dp.toPx()
        drawContext.canvas.nativeCanvas.drawText(sampling.windowLabel(), left, captionY, captionPaint)
        drawContext.canvas.nativeCanvas.drawText("现在", left + chartWidth, captionY, rightCaptionPaint)
    }
}

/** Round the axis in the displayed unit so a 10 KB/s peak produces 10.00 KB/s, not 9.77. */
private fun niceAxisMax(peakBytesPerSec: Double): Double {
    if (!peakBytesPerSec.isFinite() || peakBytesPerSec <= 0.0) return 1024.0
    var unit = 1.0
    while (unit * 1024.0 <= peakBytesPerSec * 1.15 && unit < 1024.0 * 1024.0 * 1024.0) {
        unit *= 1024.0
    }
    return niceCeiling(peakBytesPerSec * 1.15 / unit) * unit
}

private fun niceCeiling(value: Double): Double {
    if (!value.isFinite() || value <= 0.0) return 1.0
    val exponent = floor(log10(value))
    val base = 10.0.pow(exponent)
    val fraction = value / base
    val nice = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 2.5 -> 2.5
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * base
}
