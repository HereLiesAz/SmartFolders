package com.hereliesaz.smartfolders.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt

/**
 * The stand-in for the real home-screen widget. Placed over the widget's own spot ([origin], the screen bounds the
 * launcher reports when the widget is tapped) and expanded out of it; without bounds it simply centers.
 * Clamped to the space it is given, so it never slides under the drawer sheet.
 */
@Composable
fun StandIn(origin: android.graphics.Rect?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (origin == null) 1f else 0f) }
    LaunchedEffect(Unit) { if (p.value < 1f) p.animateTo(1f, tween(240)) }
    Layout(content, modifier) { measurables, c ->
        val pl = measurables.first().measure(c.copy(minWidth = 0, minHeight = 0))
        val w = c.maxWidth; val h = c.maxHeight
        val cx = origin?.exactCenterX() ?: (w / 2f)
        val cy = origin?.exactCenterY() ?: (h / 2f)
        val x = (cx - pl.width / 2f).coerceIn(0f, (w - pl.width).coerceAtLeast(0).toFloat())
        val y = (cy - pl.height / 2f).coerceIn(0f, (h - pl.height).coerceAtLeast(0).toFloat())
        val origin01 = TransformOrigin(((cx - x) / pl.width.coerceAtLeast(1)).coerceIn(0f, 1f), ((cy - y) / pl.height.coerceAtLeast(1)).coerceIn(0f, 1f))
        layout(w, h) {
            pl.placeWithLayer(x.roundToInt(), y.roundToInt()) {
                transformOrigin = origin01
                val s = 0.25f + 0.75f * p.value
                scaleX = s; scaleY = s; alpha = p.value
            }
        }
    }
}
