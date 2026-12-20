package com.labix.navirom.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val PlaceholderWaveform: List<Float> = List(96) { i ->
    0.22f + 0.16f * abs(sin(i * 0.61f)) + 0.08f * abs(cos(i * 1.73f))
}

/**
 * Draggable seekbar that draws the waveform of the current track.
 * When [waveform] is null, a low placeholder shape keeps the control usable.
 */
@Composable
fun WaveformSeekBar(
    waveform: List<Float>?,
    currentPositionMs: Long,
    durationMs: Long,
    activeColor: Color,
    inactiveColor: Color,
    onPositionChange: (Long) -> Unit,
    onPositionChangeFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDurationMs = durationMs.coerceAtLeast(0L)
    val progress = if (safeDurationMs > 0L) {
        (currentPositionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val latestOnChange by rememberUpdatedState(onPositionChange)
    val latestOnFinished by rememberUpdatedState(onPositionChangeFinished)
    val latestDurationMs by rememberUpdatedState(safeDurationMs)

    Canvas(
        modifier = modifier
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat()
                    val duration = latestDurationMs
                    if (width <= 0f || duration <= 0L) return@awaitEachGesture

                    fun fractionAt(x: Float): Float = (x / width).coerceIn(0f, 1f)

                    var fraction = fractionAt(down.position.x)
                    latestOnChange((fraction * duration).toLong())
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val newFraction = fractionAt(change.position.x)
                        if (newFraction != fraction) {
                            fraction = newFraction
                            latestOnChange((fraction * duration).toLong())
                        }
                        change.consume()
                    }
                    latestOnFinished((fraction * duration).toLong())
                }
            }
    ) {
        val bars = waveform?.takeIf { it.isNotEmpty() } ?: PlaceholderWaveform
        val barCount = bars.size
        if (barCount == 0) return@Canvas

        val centerY = size.height / 2f
        val slotWidth = size.width / barCount
        val strokeWidth = (slotWidth * 0.58f).coerceIn(1.5.dp.toPx(), 5.dp.toPx())
        val minHalfHeight = 1.dp.toPx()
        val maxHalfHeight = size.height * 0.46f
        val playheadX = size.width * progress

        for (i in bars.indices) {
            val x = slotWidth * (i + 0.5f)
            val amplitude = bars[i].coerceIn(0f, 1f)
            val halfHeight = (minHalfHeight + (maxHalfHeight - minHalfHeight) * amplitude)
                .coerceAtMost(maxHalfHeight)
            val color = if (x <= playheadX) activeColor else inactiveColor
            drawLine(
                color = color,
                start = Offset(x, centerY - halfHeight),
                end = Offset(x, centerY + halfHeight),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        if (progress > 0f) {
            val playheadHalf = size.height * 0.44f
            drawLine(
                color = activeColor,
                start = Offset(playheadX, centerY - playheadHalf),
                end = Offset(playheadX, centerY + playheadHalf),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
