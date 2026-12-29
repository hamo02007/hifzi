package com.m7mdov.hifzi.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** أيقونات خطية بعرض 1.8 وأطراف دائرية (أسلوب SF Symbols). */
object HIcons {
    private fun line(name: String, width: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    val Sunrise = line("sunrise") {
        moveTo(3f, 18f); horizontalLineTo(21f)
        moveTo(7f, 18f); arcTo(5f, 5f, 0f, false, true, 17f, 18f)
        moveTo(12f, 5f); verticalLineTo(8f)
        moveTo(5.2f, 9.6f); lineTo(6.8f, 11.2f)
        moveTo(18.8f, 9.6f); lineTo(17.2f, 11.2f)
        moveTo(8f, 21f); horizontalLineTo(16f)
    }
    val Book = line("book") {
        moveTo(12f, 6.5f)
        curveTo(10f, 5f, 7f, 4.5f, 3.5f, 5f); verticalLineTo(18.5f)
        curveTo(7f, 18f, 10f, 18.5f, 12f, 20f)
        curveTo(14f, 18.5f, 17f, 18f, 20.5f, 18.5f); verticalLineTo(5f)
        curveTo(17f, 4.5f, 14f, 5f, 12f, 6.5f); close()
        moveTo(12f, 6.5f); verticalLineTo(20f)
    }
    val Bookmark = line("bookmark") {
        moveTo(7f, 3.5f); horizontalLineTo(17f)
        arcTo(1f, 1f, 0f, false, true, 18f, 4.5f)
        verticalLineTo(20.5f); lineTo(12f, 16.5f); lineTo(6f, 20.5f); verticalLineTo(4.5f)
        arcTo(1f, 1f, 0f, false, true, 7f, 3.5f); close()
    }
    val More = line("more") {
        moveTo(3f, 12f)
        arcTo(9f, 9f, 0f, true, true, 21f, 12f)
        arcTo(9f, 9f, 0f, true, true, 3f, 12f)
        moveTo(8f, 12f); lineTo(8.01f, 12f)
        moveTo(12f, 12f); lineTo(12.01f, 12f)
        moveTo(16f, 12f); lineTo(16.01f, 12f)
    }
    val Close = line("close") { moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f); moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f) }
    val Plus = line("plus") { moveTo(12f, 5f); verticalLineTo(19f); moveTo(5f, 12f); horizontalLineTo(19f) }
    val Minus = line("minus") { moveTo(5f, 12f); horizontalLineTo(19f) }
    val Check = line("check", 2.2f) { moveTo(5f, 12.5f); lineTo(10f, 17f); lineTo(19f, 7.5f) }
    val Trash = line("trash") {
        moveTo(4f, 7f); horizontalLineTo(20f)
        moveTo(9.5f, 7f); verticalLineTo(4.5f); horizontalLineTo(14.5f); verticalLineTo(7f)
        moveTo(6.5f, 7f); lineTo(7.5f, 20f); horizontalLineTo(16.5f); lineTo(17.5f, 7f)
    }
    val Chevron = line("chevron") { moveTo(14.5f, 6f); lineTo(8.5f, 12f); lineTo(14.5f, 18f) }
    val List = line("list") {
        moveTo(8f, 6f); horizontalLineTo(20f); moveTo(8f, 12f); horizontalLineTo(20f); moveTo(8f, 18f); horizontalLineTo(20f)
        moveTo(4f, 6f); lineTo(4.01f, 6f); moveTo(4f, 12f); lineTo(4.01f, 12f); moveTo(4f, 18f); lineTo(4.01f, 18f)
    }
    val Undo = line("undo") {
        moveTo(15f, 7f); lineTo(19f, 11f); lineTo(15f, 15f)
        moveTo(19f, 11f); horizontalLineTo(9f)
        arcTo(4f, 4f, 0f, false, false, 9f, 19f); horizontalLineTo(11f)
    }
    val Sparkle = line("sparkle") {
        moveTo(12f, 3f); lineTo(13.8f, 10.2f); lineTo(21f, 12f); lineTo(13.8f, 13.8f)
        lineTo(12f, 21f); lineTo(10.2f, 13.8f); lineTo(3f, 12f); lineTo(10.2f, 10.2f); close()
    }
}
