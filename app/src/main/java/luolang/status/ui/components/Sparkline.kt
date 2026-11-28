package luolang.status.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * 一组趋势曲线（用于合并的温度图）。
 */
data class ChartSeries(
    val label: String,
    val color: Color,
    val values: List<Float>,
    val visible: Boolean = true,
)

private val ChartEasing = CubicBezierEasing(0.22f, 0f, 0.15f, 1f)

/**
 * 让数据变化时曲线平滑过渡：新点从右侧滑入，整体不再「跳变」。
 */
@Composable
private fun rememberAnimatedSeries(values: List<Float>, durationMs: Int = 380): List<Float> {
    val from = remember { mutableStateOf(values) }
    val to = remember { mutableStateOf(values) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(values) {
        if (values != to.value) {
            val mid = lerpSeries(from.value, to.value, progress.value)
            from.value = mid
            to.value = values
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMs, easing = ChartEasing))
        }
    }
    return lerpSeries(from.value, to.value, progress.value)
}


/**
 * 多序列同时插值：返回 label → 当前插值后的序列。
 */
@Composable
private fun rememberAnimatedSeriesMap(series: List<ChartSeries>): Map<String, List<Float>> {
    val fromMap = remember { mutableStateMapOf<String, List<Float>>() }
    val toMap = remember { mutableStateMapOf<String, List<Float>>() }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(series) {
        var changed = false
        for (item in series) {
            val prevTo = toMap[item.label] ?: item.values
            if (item.values != prevTo) changed = true
            val currentFrom = fromMap[item.label] ?: prevTo
            fromMap[item.label] = lerpSeries(currentFrom, prevTo, progress.value)
            toMap[item.label] = item.values
        }
        if (changed) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(380, easing = ChartEasing))
        }
    }
    val out = LinkedHashMap<String, List<Float>>()
    for (item in series) {
        out[item.label] = lerpSeries(
            fromMap[item.label] ?: item.values,
            toMap[item.label] ?: item.values,
            progress.value,
        )
    }
    return out
}

private fun lerpSeries(a: List<Float>, b: List<Float>, t: Float): List<Float> {
    val n = max(a.size, b.size)
    if (n == 0) return emptyList()
    if (a.size == n && b.size == n) {
        return List(n) { i -> a[i] + (b[i] - a[i]) * t }
    }
    fun pad(list: List<Float>): List<Float> {
        if (list.size == n) return list
        val head = list.firstOrNull() ?: 0f
        return List(n - list.size) { head } + list
    }
    val pa = pad(a)
    val pb = pad(b)
    return List(n) { i -> pa[i] + (pb[i] - pa[i]) * t }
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
    val animated = rememberAnimatedSeries(values)

    Canvas(modifier = modifier) {
        if (animated.isEmpty()) return@Canvas

        val span = (maxValue - minValue).coerceAtLeast(1f)
        val stepX = if (animated.size == 1) 0f else size.width / (animated.size - 1).toFloat()
        val points = animated.mapIndexed { i, v ->
            val ratio = ((v - minValue) / span).coerceIn(0f, 1f)
            Offset(i * stepX, (1f - ratio) * size.height)
        }

        if (points.size >= 2) {
            val line = smoothPath(points)

            val fill = Path().apply {
                addPath(line)
                lineTo(points.last().x, size.height)
                lineTo(points.first().x, size.height)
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

        val last = points.last()
        drawCircle(color = color.copy(alpha = 0.25f * pulse), radius = 12f, center = last)
        drawCircle(color = color, radius = 4.5f, center = last)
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
    val read = rememberAnimatedSeries(readValues)
    val write = rememberAnimatedSeries(writeValues)
    Canvas(modifier = modifier) {
        val n = max(read.size, write.size)
        if (n == 0) return@Canvas
        val max = maxValue.coerceAtLeast(
            (read + write).maxOrNull()?.coerceAtLeast(1f) ?: 1f,
        )
        val stepX = if (n == 1) 0f else size.width / (n - 1).toFloat()
        fun pointsOf(values: List<Float>): List<Offset> {
            val offset = n - values.size
            return values.mapIndexed { i, v ->
                Offset((i + offset) * stepX, (1f - (v / max).coerceIn(0f, 1f)) * size.height)
            }
        }

        val readPts = pointsOf(read)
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

        val writePts = pointsOf(write)
        if (writePts.size >= 2) {
            drawPath(
                path = smoothPath(writePts),
                color = writeColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        readPts.lastOrNull()?.let { drawCircle(color = readColor, radius = 3.5f, center = it) }
        writePts.lastOrNull()?.let { drawCircle(color = writeColor, radius = 3.5f, center = it) }
    }
}

/**
 * 多序列折线（温度合并图）。
 *
 * 自动纵轴、水平网格、右侧当前值圆点；进入时曲线整体淡入。
 */
@Composable
fun MultiLineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    minSpan: Float = 8f,
) {
    val visible = series.filter { it.visible && it.values.isNotEmpty() }
    val animatedMap = rememberAnimatedSeriesMap(visible)
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)

    val appear = remember { Animatable(0f) }
    LaunchedEffect(visible.map { it.label }) {
        appear.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = modifier) {
        if (visible.isEmpty()) return@Canvas

        val all = visible.flatMap { animatedMap[it.label].orEmpty() }
        if (all.isEmpty()) return@Canvas
        val rawMin = all.min()
        val rawMax = all.max()
        val span = max(rawMax - rawMin, minSpan)
        val pad = span * 0.15f
        val yMin = floor(rawMin - pad)
        val yMax = ceil(rawMax + pad)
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

        val n = visible.maxOf { animatedMap[it.label].orEmpty().size }
        val stepX = if (n <= 1) 0f else chartWidth / (n - 1).toFloat()

        for (item in visible) {
            val vals = animatedMap[item.label].orEmpty()
            if (vals.size < 2) continue
            val alpha = appear.value.coerceIn(0f, 1f)
            val offset = n - vals.size
            val pts = vals.mapIndexed { i, v ->
                Offset(
                    leftInset + (i + offset) * stepX,
                    (1f - (v - yMin) / ySpan).coerceIn(0f, 1f) * chartHeight,
                )
            }
            drawPath(
                path = smoothPath(pts),
                color = item.color.copy(alpha = 0.35f + 0.65f * alpha),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(color = item.color, radius = 3.2f, center = pts.last())
        }

        drawText(
            textMeasurer = textMeasurer,
            text = "最近 $n 个采样点",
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
