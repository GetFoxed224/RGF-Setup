package com.example.sdcardautoloadforandroidsetup.ui.theme

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlin.random.Random

/** A thick ink outline with a hard shadow: things that are objects (buttons, tiles, cards that matter). */
fun Modifier.ink(fill: Color, radius: Dp = 14.dp, shadow: Dp = 4.dp, line: Dp = 2.5.dp): Modifier = this
    .drawBehind {
        if (shadow.value > 0f) drawRoundRect(Ink, Offset(shadow.toPx(), shadow.toPx()), size, CornerRadius(radius.toPx()))
    }
    .background(fill, RoundedCornerShape(radius))
    .border(line, Ink, RoundedCornerShape(radius))

/** The night behind every page: stars and two ridges, drawn (no picture), the same on any screen shape. */
@Composable
fun NightSky(modifier: Modifier = Modifier) {
    val stars = remember { Random(7).let { r -> List(70) { floatArrayOf(r.nextFloat(), r.nextFloat() * 0.72f, 0.5f + r.nextFloat() * 1.3f, 0.15f + r.nextFloat() * 0.45f) } } }
    val bumps = remember { Random(11).let { r -> List(18) { 0.6f + r.nextFloat() * 0.7f } } }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A2A32), Color(0xFF15474F))))
        stars.forEach { drawCircle(Color(0xFFF3EAD9), it[2] * density, Offset(it[0] * size.width, it[1] * size.height), it[3]) }
        fun ridge(y: Float, k: Float, color: Color, from: Int) {
            val p = Path().apply {
                moveTo(-20f, size.height + 20f)
                for (i in 0..8) lineTo(size.width * i / 8f, size.height * (y + (if (i % 2 == 1) -k else k) * bumps[from + i]))
                lineTo(size.width + 20f, size.height + 20f); close()
            }
            drawPath(p, color)
            drawPath(p, Ink, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))
        }
        ridge(0.76f, 0.06f, Color(0xFF123F48), 0)
        ridge(0.845f, 0.02f, Color(0xFF0E333B), 9)
    }
}

/** How far a run is: a glowing green line in an ink trough. */
@Composable
fun GlowBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), label = "run")
    val ok = GoldenTheme.status.ok
    Box(modifier.fillMaxWidth().height(20.dp).ink(MaterialTheme.colorScheme.surfaceContainerLowest, 10.dp, 3.dp).clip(RoundedCornerShape(10.dp))) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF3FAE4E), ok))))
        Box(Modifier.fillMaxWidth().fillMaxHeight().border(2.5.dp, Ink, RoundedCornerShape(10.dp)))
    }
}

/** An app's own icon when it is on this handheld, else a plain tile with its first letters. */
@Composable
fun AppIcon(pkg: String, name: String, size: Dp = 34.dp) {
    val context = LocalContext.current
    val icon = remember(pkg) {
        try { (context.packageManager.getApplicationIcon(pkg) as Drawable).toBitmap(96, 96).asImageBitmap() } catch (_: Exception) { null }
            // Not installed: the app's own icon, kept in the app (assets/icons).
            ?: try { context.assets.open("icons/$pkg.png").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() } catch (_: Exception) { null }
    }
    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(9.dp)))
    else Box(Modifier.size(size).ink(MaterialTheme.colorScheme.surfaceContainerLowest, 9.dp, 0.dp, 2.dp), contentAlignment = Alignment.Center) {
        Text(name.filter { it.isLetterOrDigit() }.take(2).uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The dip under a lit tile: on. */
@Composable
fun GlowLine(on: Boolean, modifier: Modifier = Modifier) {
    val ok = GoldenTheme.status.ok
    Box(modifier.fillMaxWidth().height(5.dp).drawBehind {
        if (on) {
            drawRoundRect(ok.copy(alpha = 0.25f), Offset(-2.dp.toPx(), -2.dp.toPx()), Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()), CornerRadius(6.dp.toPx()))
            drawRoundRect(ok, cornerRadius = CornerRadius(3.dp.toPx()))
        } else drawRoundRect(Ink, cornerRadius = CornerRadius(3.dp.toPx()))
    })
}
