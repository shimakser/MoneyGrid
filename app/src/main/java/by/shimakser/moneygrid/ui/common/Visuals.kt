package by.shimakser.moneygrid.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Train
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import by.shimakser.moneygrid.data.local.entity.CategoryEntity

object Visuals {

    val palette: List<String> = listOf(
        "#FFCA28", "#26A69A", "#00ACC1", "#42A5F5", "#7E57C2", "#EC407A",
        "#EF5350", "#8D6E63", "#78909C", "#9CCC65", "#FFA726", "#5C6BC0",
    )

    val accountIcons: List<String> = listOf("card", "wallet", "safe", "cash", "bank")

    val accountPickerIcons: List<String> = IconCatalog.keys

    val accountColors: List<String> = buildAccountColors()

    val categoryIcons: List<String> = IconCatalog.keys

    fun color(hex: String): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        Color(0xFF607D8B)
    }

    fun icon(key: String): ImageVector = IconCatalog.icon(key)

    fun iconFor(category: CategoryEntity): ImageVector = iconForName(category.name, category.iconKey)

    fun iconForName(name: String, iconKey: String): ImageVector = when (name) {
        "Такси" -> Icons.Filled.LocalTaxi
        "Общ" -> Icons.Filled.DirectionsBus
        "Самокат" -> Icons.Filled.DirectionsBus
        "Трансфер" -> Icons.Filled.Train
        else -> icon(iconKey)
    }
}

private fun buildAccountColors(): List<String> {
    val hues = listOf(
        2f, 8f, 350f, 340f, 328f, 312f, 296f, 280f, 264f, 248f,
        232f, 216f, 204f, 192f, 178f, 164f, 148f, 128f, 108f, 88f, 68f, 52f, 36f, 22f,
    )
    val soft = listOf(
        0.42f to 0.80f, 0.50f to 0.70f, 0.58f to 0.60f, 0.62f to 0.50f, 0.48f to 0.40f, 0.35f to 0.32f,
    )
    val vivid = listOf(
        0.78f to 0.66f, 0.88f to 0.56f, 0.92f to 0.46f, 0.85f to 0.36f, 0.96f to 0.58f, 0.72f to 0.74f,
    )
    val colors = mutableListOf<String>()
    hues.forEach { hue ->
        soft.forEach { (saturation, light) -> colors += colorHex(Color.hsl(hue, saturation, light)) }
        vivid.forEach { (saturation, light) -> colors += colorHex(Color.hsl(hue, saturation, light)) }
    }
    listOf(0.76f, 0.64f, 0.52f, 0.40f, 0.30f, 0.22f).forEach { light ->
        colors += colorHex(Color.hsl(28f, 0.40f, light))
    }
    listOf(0.84f, 0.72f, 0.60f, 0.48f, 0.36f, 0.58f).forEach { light ->
        colors += colorHex(Color.hsl(36f, 0.22f, light))
    }
    listOf(0.96f, 0.84f, 0.70f, 0.54f, 0.36f, 0.18f, 0.92f, 0.08f, 0.62f, 0.48f, 0.28f, 0.76f).forEach { light ->
        colors += colorHex(Color.hsl(0f, 0f, light))
    }
    listOf(0.72f, 0.58f, 0.46f, 0.34f, 0.64f, 0.42f).forEach { light ->
        colors += colorHex(Color.hsl(210f, 0.14f, light))
    }
    return colors.distinct()
}

private fun colorHex(color: Color): String {
    val red = (color.red * 255).toInt().coerceIn(0, 255)
    val green = (color.green * 255).toInt().coerceIn(0, 255)
    val blue = (color.blue * 255).toInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", red, green, blue)
}
