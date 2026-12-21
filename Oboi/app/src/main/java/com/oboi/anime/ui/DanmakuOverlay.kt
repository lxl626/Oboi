package com.oboi.anime.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.Danmaku
import kotlinx.coroutines.isActive

private data class PreparedDanmaku(
    val timeMs: Long,
    val mode: Int,
    val color: Int,
    val text: String,
    val lane: Int,
)

private const val SCROLL_DURATION_MS = 8000L
private const val FIXED_DURATION_MS = 4000L

private fun prepareDanmaku(comments: List<Danmaku>): List<PreparedDanmaku> {
    if (comments.isEmpty()) return emptyList()
    val scrollLaneFree = LongArray(8) { Long.MIN_VALUE }
    val fixedLaneFree = LongArray(8) { Long.MIN_VALUE }
    val result = ArrayList<PreparedDanmaku>(comments.size)
    for (d in comments) {
        val isFixed = d.mode == 4 || d.mode == 5
        val lanes = if (isFixed) fixedLaneFree else scrollLaneFree
        var lane = 0
        for (i in lanes.indices) {
            if (lanes[i] <= d.timeMs) {
                lane = i
                break
            }
            if (i == lanes.lastIndex) lane = i
        }
        lanes[lane] = d.timeMs + if (isFixed) FIXED_DURATION_MS + 200 else SCROLL_DURATION_MS / 2
        result.add(PreparedDanmaku(d.timeMs, d.mode, d.color, d.text, lane))
    }
    return result
}

@Composable
fun DanmakuOverlay(
    comments: List<Danmaku>,
    visible: Boolean,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textSizePx = with(density) { 16.sp.toPx() }
    val laneHeightPx = with(density) { 27.sp.toPx() }
    val topInsetPx = with(density) { 48.sp.toPx() }
    val bottomInsetPx = with(density) { 76.sp.toPx() }

    val prepared = remember(comments) { prepareDanmaku(comments) }
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            style = Paint.Style.FILL
        }
    }
    val strokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0xAA000000.toInt()
        }
    }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(visible, prepared) {
        if (!visible || prepared.isEmpty()) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { tick = it }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!visible || prepared.isEmpty()) return@Canvas
        val frameTick = tick // 读取帧状态，驱动重绘
        if (frameTick == Long.MIN_VALUE) return@Canvas
        val nowMs = positionProvider()
        val width = size.width
        if (width <= 0f) return@Canvas
        val totalLanes = ((size.height - topInsetPx - bottomInsetPx) / laneHeightPx).toInt().coerceIn(1, 10)

        // 二分定位到当前时间窗口附近的第一条弹幕
        var lo = 0
        var hi = prepared.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (prepared[mid].timeMs < nowMs - SCROLL_DURATION_MS - 1000L) lo = mid + 1 else hi = mid
        }
        val native = drawContext.canvas.nativeCanvas
        var i = lo
        while (i < prepared.size) {
            val d = prepared[i]
            if (d.timeMs > nowMs) break
            val elapsed = nowMs - d.timeMs
            val isFixed = d.mode == 4 || d.mode == 5
            val duration = if (isFixed) FIXED_DURATION_MS else SCROLL_DURATION_MS
            if (elapsed in 0..duration) {
                val textWidth = textPaint.measureText(d.text)
                val x: Float
                val y: Float
                if (isFixed) {
                    x = (width - textWidth) / 2f
                    y = if (d.mode == 5) {
                        topInsetPx + (d.lane % totalLanes) * laneHeightPx + textSizePx
                    } else {
                        size.height - bottomInsetPx - (d.lane % totalLanes) * laneHeightPx
                    }
                } else {
                    val progress = elapsed.toFloat() / duration
                    x = width - progress * (width + textWidth)
                    y = topInsetPx + (d.lane % totalLanes) * laneHeightPx + textSizePx
                }
                native.drawText(d.text, x, y, strokePaint)
                textPaint.color = d.color
                native.drawText(d.text, x, y, textPaint)
            }
            i++
        }
    }
}
