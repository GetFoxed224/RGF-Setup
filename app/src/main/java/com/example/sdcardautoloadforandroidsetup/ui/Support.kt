package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.foundation.layout.padding
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.sdcardautoloadforandroidsetup.R
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTextButton

/** Opens a page or the mail app; false if the handheld has nothing that can. */
private fun open(c: Context, link: String): Boolean = try {
    c.startActivity(Intent(if (link.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

private fun openOrSay(c: Context, link: String, shown: String) {
    if (!open(c, link)) android.widget.Toast.makeText(c, shown, android.widget.Toast.LENGTH_LONG).show()
}

/** One small line: the maker's picture and a way to say thanks, in words for people who don't know Ko-fi. Nothing opens unless it is pressed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportLine(text: String, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_link)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Image(painterResource(R.drawable.retrogodfox), contentDescription = "RetroGodFox", modifier = Modifier.size(34.dp).clip(CircleShape))
        FlowRow(verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GoldTextButton(onClick = { openOrSay(c, link, link.removePrefix("https://")) }) { Text("Buy me a Ko-fi") }
            Text("to support me, if you'd like (it's a small tip)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** RetroGodFox's Patreon: Patreon's mark (coral circle, black bar beside it) and "Support me on Patreon". Opens only when pressed. */
@Composable
fun PatreonLink(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_patreon)
    GoldTextButton(onClick = { openOrSay(c, link, link.removePrefix("https://")) }, modifier = modifier) {
        // Patreon's current mark (owner, 27 Nov): a white circle with a thin grey edge, the black mark at about 60 % inside.
        androidx.compose.foundation.Canvas(Modifier.size(26.dp)) {
            val r = size.minDimension / 2f
            val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            drawCircle(androidx.compose.ui.graphics.Color.White, radius = r * 0.94f, center = c)
            drawCircle(androidx.compose.ui.graphics.Color(0xFFBDBDBD), radius = r * 0.94f, center = c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.08f))
            // The mark on a 100x100 box, scaled to 60 % of the circle and centred (its own box is 18..96 x 10..93).
            val s = (r * 2f * 0.60f) / 100f
            val ox = c.x - 57f * s; val oy = c.y - 51.5f * s
            fun x(v: Float) = ox + v * s
            fun y(v: Float) = oy + v * s
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(x(30f), y(30f))
                cubicTo(x(38f), y(14f), x(70f), y(10f), x(84f), y(22f))
                cubicTo(x(96f), y(33f), x(92f), y(52f), x(76f), y(56f))
                cubicTo(x(64f), y(59f), x(56f), y(62f), x(50f), y(76f))
                cubicTo(x(45f), y(88f), x(38f), y(93f), x(31f), y(90f))
                cubicTo(x(22f), y(86f), x(18f), y(70f), x(20f), y(52f))
                cubicTo(x(21f), y(42f), x(24f), y(36f), x(30f), y(30f))
                close()
            }
            drawPath(p, androidx.compose.ui.graphics.Color.Black)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        Text("Support me on Patreon")
    }
}

/** RetroGodFox's YouTube channel: YouTube's play button (red rounded box, white triangle) and "@RetroGodFox". */
@Composable
fun YouTubeLink(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_youtube)
    GoldTextButton(onClick = { openOrSay(c, link, link.removePrefix("https://")) }, modifier = modifier) {
        androidx.compose.foundation.Canvas(Modifier.size(width = 28.dp, height = 20.dp)) {
            drawRoundRect(androidx.compose.ui.graphics.Color(0xFFFF0000), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height * 0.28f))
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.40f, size.height * 0.28f)
                lineTo(size.width * 0.66f, size.height * 0.50f)
                lineTo(size.width * 0.40f, size.height * 0.72f)
                close()
            }
            drawPath(p, androidx.compose.ui.graphics.Color.White)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        Text("@RetroGodFox")
    }
}

/** Where a log can be sent. The log itself is only shared from Export log. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactLine(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    // 1.0.0 (owner, 1 Dec): no email address in the app any more; Discord only.
    val discord = stringResource(R.string.support_discord)
    Column(modifier.fillMaxWidth()) {
        Text("Something went wrong? Press Export diagnostics, then send the file to RetroGodFox:", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldTextButton(onClick = { openOrSay(c, discord, "Discord: retrogodfox") }) { Text("Discord retrogodfox") }
        }
    }
}

/** 1.0.1 (owner, 1 Dec): a newer RGF Setup is out (UpdateCheck). One line with the way to get it; opens only when pressed. */
@Composable
fun UpdateBanner(version: String, url: String, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.primaryContainer, 14.dp, 0.dp, 2.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text("RGF Setup $version is available.", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        GoldTextButton(onClick = { openOrSay(c, url, url.removePrefix("https://")) }) { Text("Get it") }
    }
}
