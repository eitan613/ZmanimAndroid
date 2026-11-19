package com.example.zmanim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable fun ColorSetting(category: String, selected: Long, onChange: (Long) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = when(category) {
        "shabbat" -> tr("Shabbat", "שבת"); "holiday" -> tr("Yom Tov", "יום טוב"); "chol" -> tr("Chol Hamoed", "חול המועד")
        "fast" -> tr("Fast days", "תעניות"); "festive" -> tr("Chanukah / Purim", "חנוכה / פורים"); else -> tr("Candle-lighting accent", "הדגשת הדלקת נרות")
    }
    TextButton(onClick = { open = true }) {
        Box(Modifier.size(36.dp).background(Color(selected.toInt()), MaterialTheme.shapes.small))
        Spacer(Modifier.width(12.dp))
        Text(name)
    }
    if (open) {
        val initial = remember(selected) { FloatArray(3).also { android.graphics.Color.colorToHSV(selected.toInt(), it) } }
        var hue by rememberSaveable(selected) { mutableFloatStateOf(initial[0]) }
        var saturation by rememberSaveable(selected) { mutableFloatStateOf(initial[1]) }
        var brightness by rememberSaveable(selected) { mutableFloatStateOf(initial[2]) }
        val current = Color.hsv(hue, saturation, brightness)
        val squareLabel = tr("Saturation and brightness", "רוויה ובהירות")
        val hueLabel = tr("Hue", "גוון")
        AlertDialog(onDismissRequest = { open = false }, title = { Text(name) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1.35f).semantics { contentDescription = squareLabel }
                    .colorTouch { x, y -> saturation = x; brightness = 1f - y }) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val point = Offset(size.width * saturation, size.height * (1f - brightness))
                    drawCircle(Color.Black, 8.dp.toPx(), point, style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, 8.dp.toPx(), point, style = Stroke(2.dp.toPx()))
                }
                Canvas(Modifier.fillMaxWidth().height(32.dp).semantics { contentDescription = hueLabel }
                    .colorTouch { x, _ -> hue = x * 360f }) {
                    drawRect(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }))
                    val point = Offset(size.width * hue / 360f, size.height / 2)
                    drawCircle(Color.Black, 8.dp.toPx(), point, style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, 8.dp.toPx(), point, style = Stroke(2.dp.toPx()))
                }
                Box(Modifier.fillMaxWidth().height(32.dp).background(current, MaterialTheme.shapes.small))
            }
        }, confirmButton = { TextButton(onClick = { onChange(current.toArgb().toLong() and 0xffffffffL); open = false }) { Text(tr("Apply", "החלה")) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Cancel", "ביטול")) } })
    }
}

@Composable private fun Modifier.colorTouch(onChange: (Float, Float) -> Unit): Modifier {
    val update by rememberUpdatedState(onChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            var touch = awaitFirstDown()
            val pointer = touch.id
            while (true) {
                update((touch.position.x / size.width).coerceIn(0f, 1f), (touch.position.y / size.height).coerceIn(0f, 1f))
                touch.consume()
                if (!touch.pressed) break
                touch = awaitPointerEvent().changes.firstOrNull { it.id == pointer } ?: break
            }
        }
    }
}
