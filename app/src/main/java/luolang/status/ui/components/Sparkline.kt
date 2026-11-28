package luolang.status.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import luolang.status.data.SettingsStore
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * 一组趋势曲线（用于合并的温度图）。
 */
data class ChartSeries(
    val label: String,
    val color: Color,
    val values: List<Float>,
    val visible: Boolean = true,
)

/** 曲线窗口内的点数，与 [luolang.status.monitor.Monitor.POINTS] 保持一致。 */
private const val WINDOW = 60

/**
 * 一帧的绘制模型。
 *
 * 数据满窗后，新点到来时整条曲线匀速左移一格、新点从右侧滑入——
 * 而不是逐点做数值插值（那会让曲线「橡皮筋」式抽动）。
 */
private data class SlideFrame(
    val points: List<Float>,
    val incoming: Float?,
    val phase: Float,
) {
    val count: Int get() = points.size + if (incoming != null) 1 else 0
    val sliding: Boolean get() = incoming != null

    fun valueAt(i: Int): Float = if (i < points.size) points[i] else incoming ?: 0f

    /** 每一步的横向像素（由历史点数量决定，动画期间保持不变）。 */
    fun step(width: Float): Float {
        val slots = if (points.size > 1) points.size - 1 else 1
        return width / slots
    }

    fun x(i: Int, width: Float): Float = (i - phase) * step(width)
}

/** 滑动动画时长：跟随采样间隔，保证两次采样之间动画刚好走完，视觉上连续。 */
@Composable
private fun slideDurationMs(): Int =
    SettingsStore.state.intervalMs.coerceIn(180, 2500)

@Composable
private fun rememberSlideFrame(values: List<Float>, durationMs: Int): SlideFrame {
    val points = remember { mutableStateOf(values) }
    val incoming = remember { mutableStateOf<Float?>(null) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(values, durationMs) {
        val prevPoints = points.value
        val prevIncoming = incoming.value
        val prevFull = if (prevIncoming != null) prevPoints + prevIncoming else prevPoints
        when {
            // 还在填充窗口：不做滑动，直接显示
            values.size < WINDOW || prevFull.size < WINDOW -> {
                points.value = values
                incoming.value = null
                progress.snapTo(0f)
            }
            // 满窗：整体左移一格，新点滑入
            values != prevFull -> {
                points.value = prevFull.takeLast(WINDOW)
                incoming.value = values.last()
                progress.snapTo(0f)
                progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
                points.value = values
                incoming.value = null
                progress.snapTo(0f)
            }
        }
    }

    return SlideFrame(points.value, incoming.value, progress.value)
}

/**
 * 多序列共用一次滑动动画（同一帧里的曲线必须同步位移，否则会互相错位）。
 */
@Composable
private fun rememberSlideFrames(
    series: List<ChartSeries>,
    durationMs: Int,
): Map<String, SlideFrame> {
    val pointsMap = remember { mutableStateMapOf<String, List<Float>>() }
    val incomingMap = remember { mutableStateMapOf<String, Float?>() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(series, durationMs) {
        var sliding = false
        for (item in series) {
            val prevPoints = pointsMap[item.label] ?: item.values
            val prevIncoming = incomingMap[item.label]
            val prevFull = if (prevIncoming != null) prevPoints + prevIncoming else prevPoints
            when {
                item.values.size < WINDOW || prevFull.size < WINDOW -> {
                    pointsMap[item.label] = item.values
                    incomingMap[item.label] = null
                }

                item.values != prevFull -> {
                    pointsMap[item.label] = prevFull.takeLast(WINDOW)
                    incomingMap[item.label] = item.values.last()
                    sliding = true
                }
            }
        }
        if (sliding) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
            for (item in series) {
                val inc = incomingMap[item.label] ?: continue
                pointsMap[item.label] = (pointsMap[item.label].orEmpty() + inc).takeLast(WINDOW)
                incomingMap[item.label] = null
            }
            progress.snapTo(0f)
        }
    }

    val out = LinkedHashMap<String, SlideFrame>()
    for (item in series) {
        out[item.label] = SlideFrame(
            points = pointsMap[item.label] ?: item.values,
            incoming = incomingMap[item.label],
            phase = progress.value,
        )
    }
    return out
}

/**
 * MIUIX 风格柔滑折线：Catmull-Rom 平滑曲线 + 渐变填充 + 最右端呼吸灯。
 */
@Composable
fun Sparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    maxValue: Float = 100f,
    minValue: Float = 0f,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    val frame = rememberSlideFrame(values, slideDurationMs())

    Canvas(modifier = modifier) {
        if (frame.count == 0) return@Canvas
        val span = (maxValue - minValue).coerceAtLeast(1f)

        fun yOf(v: Float): Float {
            val ratio = ((v - minValue) / span).coerceIn(0f, 1f)
            return (1f - ratio) * size.height
        }

        val pts = (0 until frame.count).map { i ->
            Offset(frame.x(i, size.width), yOf(frame.valueAt(i)))
        }

        if (pts.size >= 2) {
            val line = smoothPath(pts)

            val fill = Path().apply {
                addPath(line)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0f)),
                    startY = 0f,
                    endY = size.height,
                ),
            )

            drawPath(
                path = line,
                color = color,
                style = Stroke(
                    width = 4f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        // 呼吸灯跟随最新点，滑入时贴住右边缘
        val last = pts.last()
        val dotX = last.x.coerceIn(0f, size.width)
        drawCircle(
            color = color.copy(alpha = 0.25f * pulse),
            radius = 12f,
            center = Offset(dotX, last.y),
        )
        drawCircle(color = color, radius = 4.5f, center = Offset(dotX, last.y))
    }
}

/**
 * 双线趋势图：读 / 写两条曲线，共用同一纵轴。
 */
@Composable
fun DualSparkline(
    readValues: List<Float>,
    writeValues: List<Float>,
    readColor: Color,
    writeColor: Color,
    modifier: Modifier = Modifier,
    maxValue: Float = 0f,
) {
    val duration = slideDurationMs()
    val readFrame = rememberSlideFrame(readValues, duration)
    val writeFrame = rememberSlideFrame(writeValues, duration)

    Canvas(modifier = modifier) {
        val max = maxValue.coerceAtLeast(
            (readValues + writeValues).maxOrNull()?.coerceAtLeast(1f) ?: 1f,
        )
        if (readFrame.count == 0 && writeFrame.count == 0) return@Canvas

        fun ptsOf(frame: SlideFrame): List<Offset> {
            if (frame.count == 0) return emptyList()
            val step = frame.step(size.width)
            return (0 until frame.count).map { i ->
                Offset(
                    (i - frame.phase) * step,
                    (1f - (frame.valueAt(i) / max).coerceIn(0f, 1f)) * size.height,
                )
            }
        }

        val readPts = ptsOf(readFrame)
        if (readPts.size >= 2) {
            val line = smoothPath(readPts)
            val fill = Path().apply {
                addPath(line)
                lineTo(readPts.last().x, size.height)
                lineTo(readPts.first().x, size.height)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(readColor.copy(alpha = 0.18f), readColor.copy(alpha = 0f)),
                    startY = 0f,
                    endY = size.height,
                ),
            )
            drawPath(
                path = line,
                color = readColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        val writePts = ptsOf(writeFrame)
        if (writePts.size >= 2) {
            drawPath(
                path = smoothPath(writePts),
                color = writeColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        readPts.lastOrNull()?.let {
            drawCircle(color = readColor, radius = 3.5f, center = Offset(it.x.coerceIn(0f, size.width), it.y))
        }
        writePts.lastOrNull()?.let {
            drawCircle(color = writeColor, radius = 3.5f, center = Offset(it.x.coerceIn(0f, size.width), it.y))
        }
    }
}

/**
 * 多序列折线（温度合并图）。
 *
 * 所有曲线共用一次左移动画；纵轴按 10° 量化，避免每帧重算刻度造成上下抖。
 */
@Composable
fun MultiLineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    minSpan: Float = 8f,
) {
    val visible = series.filter { it.visible }
    val duration = slideDurationMs()
    val frames = rememberSlideFrames(series, duration)
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)

    Canvas(modifier = modifier) {
        val all = visible.flatMap { item ->
            val frame = frames[item.label] ?: return@flatMap emptyList()
            (0 until frame.count).map { frame.valueAt(it) }
        }
        if (all.isEmpty()) return@Canvas

        val rawMin = all.min()
        val rawMax = all.max()
        val span = max(rawMax - rawMin, minSpan)
        // 量化到 10°，刻度不会每帧抖动
        val yMin = floor((rawMin - span * 0.12f) / 10f) * 10f
        var yMax = ceil((rawMax + span * 0.12f) / 10f) * 10f
        if (yMax - yMin < 10f) yMax = yMin + 10f
        val ySpan = (yMax - yMin).coerceAtLeast(1f)

        val bottomInset = 14.sp.toPx()
        val leftInset = 30.sp.toPx()
        val chartHeight = (size.height - bottomInset).coerceAtLeast(1f)
        val chartWidth = (size.width - leftInset).coerceAtLeast(1f)

        // 网格与刻度（3 条）
        val step = ySpan / 2f
        var label = yMin
        while (label <= yMax + 0.01f) {
            val y = (1f - (label - yMin) / ySpan) * chartHeight
            drawLine(
                color = gridColor,
                start = Offset(leftInset, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5f,
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${label.toInt()}°",
                topLeft = Offset(2f, (y - 14.sp.toPx()).coerceAtLeast(0f)),
                style = TextStyle(color = axisColor, fontSize = 9.sp),
            )
            label += step
        }

        var maxCount = 0
        for (item in visible) {
            val frame = frames[item.label] ?: continue
            if (frame.count < 2) continue
            maxCount = max(maxCount, frame.points.size)
            val stepX = if (frame.points.size > 1) chartWidth / (frame.points.size - 1) else chartWidth
            val pts = (0 until frame.count).map { i ->
                Offset(
                    leftInset + (i - frame.phase) * stepX,
                    (1f - (frame.valueAt(i) - yMin) / ySpan).coerceIn(0f, 1f) * chartHeight,
                )
            }
            drawPath(
                path = smoothPath(pts),
                color = item.color,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            val last = pts.last()
            drawCircle(
                color = item.color,
                radius = 3.2f,
                center = Offset(min(last.x, size.width), last.y),
            )
        }

        drawText(
            textMeasurer = textMeasurer,
            text = if (luolang.status.ui.I18n.isEnglish()) {
                "Recent $maxCount samples"
            } else {
                "最近 $maxCount 个采样点"
            },
            topLeft = Offset(leftInset, size.height - bottomInset + 1f),
            style = TextStyle(color = axisColor, fontSize = 9.sp),
        )
    }
}

/** Catmull-Rom 转三次贝塞尔，得到柔滑曲线。 */
private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 0 until points.size - 1) {
        val p0 = points[(i - 1).coerceAtLeast(0)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[(i + 2).coerceAtMost(points.lastIndex)]

        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = p1.y + (p2.y - p0.y) / 6f
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = p2.y - (p3.y - p1.y) / 6f
        path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }
    return path
}
