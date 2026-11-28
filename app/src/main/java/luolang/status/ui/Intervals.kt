package luolang.status.ui

import java.util.Locale

/** 可选采样间隔（毫秒）：0.1s ~ 5s。 */
val SAMPLE_INTERVALS = listOf(100, 200, 500, 1000, 2000, 5000)

fun formatInterval(ms: Int): String = String.format(Locale.US, "%.1fs", ms / 1000.0)
