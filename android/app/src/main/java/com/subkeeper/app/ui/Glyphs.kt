package com.subkeeper.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/** The few symbols that appear on almost every page, drawn with the even, round strokes of iOS. */
object Glyphs {
    private const val LINE = 2f

    private fun glyph(name: String, build: ImageVector.Builder.() -> Unit) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.line(width: Float = LINE, build: PathBuilder.() -> Unit) =
        path(stroke = SolidColor(Color.Black), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = build)

    private fun ImageVector.Builder.solid(type: PathFillType = PathFillType.NonZero, build: PathBuilder.() -> Unit) =
        path(fill = SolidColor(Color.Black), pathFillType = type, pathBuilder = build)

    private fun PathBuilder.box(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y); lineTo(x + w - r, y); arcTo(r, r, 0f, false, true, x + w, y + r)
        lineTo(x + w, y + h - r); arcTo(r, r, 0f, false, true, x + w - r, y + h)
        lineTo(x + r, y + h); arcTo(r, r, 0f, false, true, x, y + h - r)
        lineTo(x, y + r); arcTo(r, r, 0f, false, true, x + r, y); close()
    }

    private fun PathBuilder.circle(x: Float, y: Float, r: Float) {
        moveTo(x - r, y); arcTo(r, r, 0f, true, true, x + r, y); arcTo(r, r, 0f, true, true, x - r, y); close()
    }

    val plus by lazy { glyph("plus") { line { moveTo(12f, 4.5f); lineTo(12f, 19.5f); moveTo(4.5f, 12f); lineTo(19.5f, 12f) } } }
    val minus by lazy { glyph("minus") { line { moveTo(4.5f, 12f); lineTo(19.5f, 12f) } } }
    val close by lazy { glyph("close") { line(2.1f) { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) } } }
    val check by lazy { glyph("check") { line(2.3f) { moveTo(4.8f, 12.8f); lineTo(9.7f, 18f); lineTo(19.2f, 6.2f) } } }
    val search by lazy { glyph("search") { line(2.1f) { circle(10.4f, 10.4f, 6.4f); moveTo(15.2f, 15.2f); lineTo(20.4f, 20.4f) } } }
    val back by lazy { glyph("back") { line(2.3f) { moveTo(15.2f, 4.2f); lineTo(7.6f, 12f); lineTo(15.2f, 19.8f) } } }
    val forward by lazy { glyph("forward") { line(2.3f) { moveTo(8.8f, 4.2f); lineTo(16.4f, 12f); lineTo(8.8f, 19.8f) } } }
    val upDown by lazy { glyph("upDown") { line(2.2f) { moveTo(7f, 9f); lineTo(12f, 4f); lineTo(17f, 9f); moveTo(7f, 15f); lineTo(12f, 20f); lineTo(17f, 15f) } } }
    val sort by lazy {
        glyph("sort") {
            line { moveTo(8f, 19.6f); lineTo(8f, 4.8f); moveTo(3.9f, 8.8f); lineTo(8f, 4.5f); lineTo(12.1f, 8.8f) }
            line { moveTo(16f, 4.4f); lineTo(16f, 19.2f); moveTo(11.9f, 15.2f); lineTo(16f, 19.5f); lineTo(20.1f, 15.2f) }
        }
    }
    val swap by lazy {
        glyph("swap") {
            line { moveTo(4.6f, 8.2f); lineTo(19.2f, 8.2f); moveTo(8.4f, 4.4f); lineTo(4.4f, 8.2f); lineTo(8.4f, 12f) }
            line { moveTo(19.4f, 15.8f); lineTo(4.8f, 15.8f); moveTo(15.6f, 12f); lineTo(19.6f, 15.8f); lineTo(15.6f, 19.6f) }
        }
    }
    val refresh by lazy {
        glyph("refresh") { line(2.1f) { moveTo(19.4f, 12f); arcTo(7.4f, 7.4f, 0f, true, true, 16.6f, 6.2f); moveTo(17.1f, 2.6f); lineTo(17.1f, 6.7f); lineTo(13f, 6.7f) } }
    }
    val trash by lazy {
        glyph("trash") {
            line(1.8f) { moveTo(4.4f, 6.6f); lineTo(19.6f, 6.6f); moveTo(9f, 6.2f); lineTo(9.4f, 4.4f); arcTo(1.4f, 1.4f, 0f, false, true, 10.7f, 3.4f); lineTo(13.3f, 3.4f); arcTo(1.4f, 1.4f, 0f, false, true, 14.6f, 4.4f); lineTo(15f, 6.2f) }
            line(1.8f) { moveTo(6.1f, 6.8f); lineTo(6.9f, 18.8f); arcTo(1.9f, 1.9f, 0f, false, false, 8.8f, 20.6f); lineTo(15.2f, 20.6f); arcTo(1.9f, 1.9f, 0f, false, false, 17.1f, 18.8f); lineTo(17.9f, 6.8f) }
            line(1.6f) { moveTo(10f, 10f); lineTo(10.3f, 17f); moveTo(14f, 10f); lineTo(13.7f, 17f) }
        }
    }
    val pause by lazy { glyph("pause") { line(1.8f) { box(5.6f, 4.6f, 4.4f, 14.8f, 1.4f); box(14f, 4.6f, 4.4f, 14.8f, 1.4f) } } }
    val play by lazy { glyph("play") { line(1.8f) { moveTo(7f, 5.4f); lineTo(7f, 18.6f); lineTo(18.6f, 12f); close() } } }
    val pencil by lazy { glyph("pencil") { line(1.8f) { moveTo(5f, 19f); lineTo(5.9f, 15.2f); lineTo(16.4f, 4.7f); lineTo(19.3f, 7.6f); lineTo(8.8f, 18.1f); close(); moveTo(14.3f, 6.8f); lineTo(17.2f, 9.7f) } } }

    /** A round gear with eight soft teeth. */
    val gear by lazy {
        glyph("gear") {
            line(1.8f) {
                val steps = 160
                for (i in 0 until steps) {
                    val angle = i * 2 * PI / steps
                    val r = 8.55 + 0.95 * tanh(2.6 * cos(8 * angle)) / tanh(2.6)
                    val (x, y) = (12 + r * cos(angle)).toFloat() to (12 + r * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            line(1.8f) { circle(12f, 12f, 3.1f) }
        }
    }

    // Bar at the bottom of the screen

    val bars by lazy { glyph("bars") { solid { box(2.6f, 13.2f, 5.2f, 6.6f, 1.5f); box(9.4f, 8.8f, 5.2f, 11f, 1.5f); box(16.2f, 4.2f, 5.2f, 15.6f, 1.5f) } } }
    val calendar by lazy {
        glyph("calendar") {
            line(1.9f) { box(3.2f, 4.2f, 17.6f, 15.8f, 3.6f); moveTo(3.4f, 8.9f); lineTo(20.6f, 8.9f) }
            solid {
                for (x in listOf(10.7f, 14.5f)) box(x, 11f, 2.2f, 2.2f, 0.5f)
                for (x in listOf(6.9f, 10.7f, 14.5f)) box(x, 14.8f, 2.2f, 2.2f, 0.5f)
            }
        }
    }
    val stack by lazy {
        glyph("stack") {
            solid { box(3f, 9f, 18f, 12f, 3f) }
            line(1.7f) { moveTo(5.6f, 6.4f); lineTo(18.4f, 6.4f); moveTo(7.8f, 3.4f); lineTo(16.2f, 3.4f) }
        }
    }

    // Settings

    val palette by lazy {
        glyph("palette") {
            solid(PathFillType.EvenOdd) {
                moveTo(12f, 3.4f); curveTo(6.8f, 3.4f, 2.6f, 7.2f, 2.6f, 12f); curveTo(2.6f, 16.8f, 6.8f, 20.6f, 11.4f, 20.6f)
                curveTo(12.9f, 20.6f, 13.6f, 19.6f, 13.4f, 18.4f); curveTo(13.1f, 16.8f, 14f, 15.6f, 15.8f, 15.6f); lineTo(18f, 15.6f)
                curveTo(20.2f, 15.6f, 21.4f, 14.2f, 21.4f, 11.9f); curveTo(21.4f, 7.2f, 17.2f, 3.4f, 12f, 3.4f); close()
                circle(7f, 12.4f, 1.5f); circle(9.6f, 7.9f, 1.5f); circle(14.6f, 7.7f, 1.5f); circle(17.6f, 11.3f, 1.5f)
            }
        }
    }
    val note by lazy {
        glyph("note") {
            solid(PathFillType.EvenOdd) { box(2.4f, 6f, 19.2f, 12f, 2.4f); circle(12f, 12f, 3f) }
            solid { circle(5.8f, 12f, 1f); circle(18.2f, 12f, 1f) }
        }
    }
    val bell by lazy {
        glyph("bell") {
            solid {
                moveTo(12f, 3f); curveTo(8.4f, 3f, 6.4f, 5.6f, 6.4f, 9f); curveTo(6.4f, 13f, 5.2f, 14.2f, 4.2f, 15.4f); curveTo(3.6f, 16.2f, 4f, 17.2f, 5f, 17.2f)
                lineTo(19f, 17.2f); curveTo(20f, 17.2f, 20.4f, 16.2f, 19.8f, 15.4f); curveTo(18.8f, 14.2f, 17.6f, 13f, 17.6f, 9f); curveTo(17.6f, 5.6f, 15.6f, 3f, 12f, 3f); close()
                moveTo(9.4f, 18.6f); lineTo(14.6f, 18.6f); curveTo(14.4f, 20.2f, 13.4f, 21f, 12f, 21f); curveTo(10.6f, 21f, 9.6f, 20.2f, 9.4f, 18.6f); close()
            }
        }
    }
    val clock by lazy { glyph("clock") { line(1.9f) { circle(12f, 12f, 8.8f); moveTo(12f, 7f); lineTo(12f, 12.2f); lineTo(15.6f, 14f) } } }
    val globe by lazy {
        glyph("globe") {
            line(1.7f) {
                circle(12f, 12f, 8.8f); moveTo(3.4f, 12f); lineTo(20.6f, 12f); moveTo(12f, 3.2f); curveTo(6.8f, 8f, 6.8f, 16f, 12f, 20.8f)
                moveTo(12f, 3.2f); curveTo(17.2f, 8f, 17.2f, 16f, 12f, 20.8f)
            }
        }
    }
    val share by lazy {
        glyph("share") {
            line(1.9f) { moveTo(12f, 15f); lineTo(12f, 3.6f); moveTo(8.2f, 7.2f); lineTo(12f, 3.3f); lineTo(15.8f, 7.2f) }
            line(1.9f) { moveTo(8f, 10f); lineTo(6.6f, 10f); arcTo(2f, 2f, 0f, false, false, 4.6f, 12f); lineTo(4.6f, 18.6f); arcTo(2f, 2f, 0f, false, false, 6.6f, 20.6f); lineTo(17.4f, 20.6f); arcTo(2f, 2f, 0f, false, false, 19.4f, 18.6f); lineTo(19.4f, 12f); arcTo(2f, 2f, 0f, false, false, 17.4f, 10f); lineTo(16f, 10f) }
        }
    }
    val sparkles by lazy {
        glyph("sparkles") {
            solid {
                fun star(x: Float, y: Float, r: Float) {
                    moveTo(x, y - r); curveTo(x + r * 0.16f, y - r * 0.3f, x + r * 0.3f, y - r * 0.16f, x + r, y); curveTo(x + r * 0.3f, y + r * 0.16f, x + r * 0.16f, y + r * 0.3f, x, y + r)
                    curveTo(x - r * 0.16f, y + r * 0.3f, x - r * 0.3f, y + r * 0.16f, x - r, y); curveTo(x - r * 0.3f, y - r * 0.16f, x - r * 0.16f, y - r * 0.3f, x, y - r); close()
                }
                star(10.2f, 13.4f, 7.4f); star(17.9f, 6.3f, 3.6f)
            }
        }
    }
}
