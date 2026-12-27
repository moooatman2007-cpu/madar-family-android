package com.example.presentation.screens.student

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

private fun JsonObject.number(key: String, fallback: Double = 0.0): Double {
    val value = (this[key] as? JsonPrimitive)?.doubleOrNull ?: return fallback
    return value.takeIf { it.isFinite() } ?: fallback
}

private fun JsonObject.string(key: String, fallback: String = ""): String =
    (this[key] as? JsonPrimitive)?.contentOrNull ?: fallback

private fun JsonObject.normalized(key: String, fallback: Double = 0.0): Float =
    number(key, fallback).coerceIn(0.0, 1.0).toFloat()

internal fun JsonObject.safeDiagramElements(): List<JsonObject> =
    (this["elements"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

internal fun JsonObject.isSupportedVectorDiagram(): Boolean {
    val version = if ("version" in this) {
        (this["version"] as? JsonPrimitive)?.intOrNull ?: return false
    } else {
        1
    }
    val coordinateSpace = if ("coordinate_space" in this) {
        (this["coordinate_space"] as? JsonPrimitive)?.contentOrNull ?: return false
    } else {
        "normalized"
    }
    return version == 1 && coordinateSpace == "normalized"
}

private fun Color.Companion.fromHex(raw: String, fallback: Color = Color.Black): Color =
    runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrDefault(fallback)

@Composable
fun QuestionDiagramCanvas(diagram: JsonObject, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.heightIn(min = 180.dp, max = 360.dp)) {
        drawRect(
            color = Color.fromHex(diagram.string("background", "#FFFFFF"), Color.White),
            topLeft = Offset.Zero,
            size = size,
        )
        if (!diagram.isSupportedVectorDiagram()) return@Canvas

        val width = size.width
        val height = size.height
        diagram.safeDiagramElements().forEach { el ->
            val type = el.string("type")
            val stroke = Color.fromHex(el.string("stroke", "#000000"))
            val fill = Color.fromHex(el.string("fill", "#FFFFFF"))
            val strokeWidth = (el.number("strokeWidth", .004).coerceIn(0.0, .05) * width).toFloat()

            fun point(obj: JsonObject): Offset = Offset(
                obj.normalized("x") * width,
                obj.normalized("y") * height,
            )

            when (type) {
                "circle" -> {
                    val radius = (el.number("r").coerceIn(0.0, 1.0) * width).toFloat()
                    val center = Offset(el.normalized("cx") * width, el.normalized("cy") * height)
                    if (radius > 0f) {
                        drawCircle(fill, radius, center)
                        drawCircle(stroke, radius, center, style = Stroke(strokeWidth))
                    }
                }
                "rect" -> {
                    val left = el.normalized("x") * width
                    val top = el.normalized("y") * height
                    val right = (el.number("x") + el.number("width")).coerceIn(0.0, 1.0).toFloat() * width
                    val bottom = (el.number("y") + el.number("height")).coerceIn(0.0, 1.0).toFloat() * height
                    if (right > left && bottom > top) {
                        val rect = Rect(left, top, right, bottom)
                        val radius = (el.number("radius").coerceIn(0.0, 0.5) * width).toFloat()
                        drawRoundRect(fill, topLeft = rect.topLeft, size = rect.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius))
                        drawRoundRect(stroke, topLeft = rect.topLeft, size = rect.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius), style = Stroke(strokeWidth))
                    }
                }
                "line", "arrow" -> {
                    val from = el["from"] as? JsonObject ?: return@forEach
                    val to = el["to"] as? JsonObject ?: return@forEach
                    val a = point(from)
                    val b = point(to)
                    drawLine(stroke, a, b, strokeWidth)
                    if (type == "arrow") {
                        val angle = kotlin.math.atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
                        val head = (el.number("headSize", .018).coerceIn(0.0, .15) * width).toFloat()
                        val path = Path().apply {
                            moveTo(b.x, b.y)
                            lineTo(b.x - (head * kotlin.math.cos(angle - Math.PI / 6)).toFloat(), b.y - (head * kotlin.math.sin(angle - Math.PI / 6)).toFloat())
                            lineTo(b.x - (head * kotlin.math.cos(angle + Math.PI / 6)).toFloat(), b.y - (head * kotlin.math.sin(angle + Math.PI / 6)).toFloat())
                            close()
                        }
                        drawPath(path, stroke)
                    }
                }
                "connector" -> {
                    val rawPoints = el["points"] as? JsonArray ?: return@forEach
                    val points = rawPoints.mapNotNull { it as? JsonObject }.map(::point)
                    if (points.size >= 2) {
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, stroke, style = Stroke(strokeWidth))
                    }
                }
                "text", "label" -> {
                    val label = el.string("text")
                    if (label.isNotEmpty()) {
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = stroke.toArgb()
                            textSize = (el.number("fontSize", .035).coerceIn(.005, .15) * width).toFloat()
                            textAlign = when (el.string("align", "center")) {
                                "left" -> Paint.Align.LEFT
                                "right" -> Paint.Align.RIGHT
                                else -> Paint.Align.CENTER
                            }
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            el.normalized("x") * width,
                            el.normalized("y") * height,
                            paint,
                        )
                    }
                }
            }
        }
    }
}
