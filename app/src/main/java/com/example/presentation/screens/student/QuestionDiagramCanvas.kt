package com.example.presentation.screens.student

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.contentOrNull

private fun JsonObject.number(key: String, fallback: Double = 0.0) = this[key]?.jsonPrimitive?.doubleOrNull ?: fallback
private fun JsonObject.string(key: String, fallback: String = "") = this[key]?.jsonPrimitive?.contentOrNull ?: fallback
private fun Color.Companion.fromHex(raw: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(raw))
}.getOrDefault(Color.Black)

@Composable
fun QuestionDiagramCanvas(diagram: JsonObject, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.heightIn(min = 180.dp, max = 360.dp)) {
        drawRect(color = Color.White, topLeft = Offset.Zero, size = size)
        val elements = diagram["elements"]?.jsonArray ?: return@Canvas
        elements.forEach { raw ->
            val el = raw.jsonObject
            val type = el.string("type")
            val stroke = Color.fromHex(el.string("stroke", "#000000"))
            val fill = Color.fromHex(el.string("fill", "#FFFFFF"))
            val width = size.width
            val height = size.height
            fun point(obj: JsonObject): Offset = Offset(
                (obj.number("x") * width).toFloat(),
                (obj.number("y") * height).toFloat(),
            )
            when (type) {
                "circle" -> {
                    drawCircle(fill, el.number("r").toFloat() * width, Offset(el.number("cx").toFloat() * width, el.number("cy").toFloat() * height))
                    drawCircle(stroke, el.number("r").toFloat() * width, Offset(el.number("cx").toFloat() * width, el.number("cy").toFloat() * height), style = Stroke((el.number("strokeWidth", .004) * width).toFloat()))
                }
                "rect" -> {
                    val rect = Rect(el.number("x").toFloat() * width, el.number("y").toFloat() * height, (el.number("x") + el.number("width")).toFloat() * width, (el.number("y") + el.number("height")).toFloat() * height)
                    drawRoundRect(fill, topLeft = rect.topLeft, size = rect.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius((el.number("radius") * width).toFloat()))
                    drawRoundRect(stroke, topLeft = rect.topLeft, size = rect.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius((el.number("radius") * width).toFloat()), style = Stroke((el.number("strokeWidth", .004) * width).toFloat()))
                }
                "line", "arrow" -> {
                    val from = el["from"]?.jsonObject ?: return@forEach
                    val to = el["to"]?.jsonObject ?: return@forEach
                    val a = point(from); val b = point(to); val sw = (el.number("strokeWidth", .004) * width).toFloat()
                    drawLine(stroke, a, b, sw)
                    if (type == "arrow") {
                        val angle = kotlin.math.atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
                        val head = el.number("headSize", .018) * width
                        val p = Path().apply { moveTo(b.x, b.y); lineTo(b.x - (head * kotlin.math.cos(angle - Math.PI / 6)).toFloat(), b.y - (head * kotlin.math.sin(angle - Math.PI / 6)).toFloat()); lineTo(b.x - (head * kotlin.math.cos(angle + Math.PI / 6)).toFloat(), b.y - (head * kotlin.math.sin(angle + Math.PI / 6)).toFloat()); close() }
                        drawPath(p, stroke)
                    }
                }
                "connector" -> {
                    val points = el["points"]?.jsonArray ?: return@forEach
                    val path = Path()
                    points.forEachIndexed { index, p -> if (index == 0) path.moveTo(point(p.jsonObject).x, point(p.jsonObject).y) else path.lineTo(point(p.jsonObject).x, point(p.jsonObject).y) }
                    drawPath(path, stroke, style = Stroke((el.number("strokeWidth", .004) * width).toFloat()))
                }
                "text", "label" -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stroke.toArgb(); textSize = (el.number("fontSize", .035) * width).toFloat(); textAlign = when (el.string("align", "center")) { "left" -> Paint.Align.LEFT; "right" -> Paint.Align.RIGHT; else -> Paint.Align.CENTER } }
                    drawContext.canvas.nativeCanvas.drawText(el.string("text"), (el.number("x") * width).toFloat(), (el.number("y") * height).toFloat(), paint)
                }
            }
        }
    }
}
