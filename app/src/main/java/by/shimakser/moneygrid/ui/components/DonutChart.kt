package by.shimakser.moneygrid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun DonutChart(
    slices: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF2A2C31),
    strokeWidth: androidx.compose.ui.unit.Dp = 18.dp,
) {
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val diameter = size.minDimension - stroke
        val topLeft = androidx.compose.ui.geometry.Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f,
        )
        val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
        val style = Stroke(width = stroke, cap = StrokeCap.Butt)
        val total = slices.sumOf { it.second.toDouble() }.toFloat()
        if (total <= 0f) {
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = style)
            return@Canvas
        }
        var start = -90f
        slices.forEach { (color, value) ->
            val sweep = 360f * (value / total)
            val gap = if (slices.size > 1) 1.6f else 0f
            drawArc(color, start, (sweep - gap).coerceAtLeast(0.4f), false, topLeft, arcSize, style = style)
            start += sweep
        }
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color,
    trackColor: Color = Color(0xFF2A2C31),
) {
    Canvas(modifier) {
        val stroke = 4.dp.toPx()
        val diameter = size.minDimension - stroke
        val topLeft = androidx.compose.ui.geometry.Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f,
        )
        val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
        val style = Stroke(width = stroke, cap = StrokeCap.Round)
        drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = style)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize, style = style)
    }
}
