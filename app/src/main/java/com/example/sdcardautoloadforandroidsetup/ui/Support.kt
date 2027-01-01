package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.foundation.layout.padding
import com.example.sdcardautoloadforandroidsetup.ui.theme.ink
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import com.example.sdcardautoloadforandroidsetup.ui.theme.GoldOutlinedButton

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
            GoldTextButton(onClick = { openOrSay(c, link, link.removePrefix("https://")) }) { Text(stringResource(R.string.ui_buy_me_a_ko_fi)) }
            Text(stringResource(R.string.ui_to_support_me_if_you_d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** RetroGodFox's Patreon: Patreon's mark (coral circle, black bar beside it) and "Support me on Patreon". Opens only when pressed. */
@Composable
fun PatreonLink(modifier: Modifier = Modifier, look: Int = 0) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_patreon)
    DonateButton(look, onClick = { openOrSay(c, link, link.removePrefix("https://")) }, modifier = modifier) {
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
        Text(stringResource(R.string.ui_support_me_on_patreon))
    }
}

/** RetroGodFox's YouTube channel: YouTube's play button (red rounded box, white triangle) and "@RetroGodFox". */
@Composable
fun YouTubeLink(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_youtube)
    GoldOutlinedButton(onClick = { openOrSay(c, link, link.removePrefix("https://")) }, modifier = modifier) {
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
        Text(stringResource(R.string.ui_something_went_wrong_press_export_diagnostics), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoldTextButton(onClick = { openOrSay(c, discord, "Discord: retrogodfox") }) { Text(stringResource(R.string.ui_discord_retrogodfox)) }
        }
    }
}

/** 1.0.1 (owner, 1 Dec): a newer RGF Setup is out (UpdateCheck). One line with the way to get it; opens only when pressed. */
@Composable
fun UpdateBanner(version: String, url: String, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.primaryContainer, 14.dp, 0.dp, 2.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.ui_rgf_setup_x_is_available, version), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        GoldTextButton(onClick = { openOrSay(c, url, url.removePrefix("https://")) }) { Text(stringResource(R.string.ui_get_it)) }
    }
}

/** Ko-fi's cup (white cup, red heart) drawn small, beside "Buy me a Ko-fi". */
@Composable
private fun KofiMark(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(26.dp)) {
        val w = size.width; val h = size.height
        drawCircle(androidx.compose.ui.graphics.Color(0xFF29ABE0), radius = w / 2f)
        // Cup body and handle.
        drawRoundRect(androidx.compose.ui.graphics.Color.White, topLeft = androidx.compose.ui.geometry.Offset(w * 0.20f, h * 0.30f),
            size = androidx.compose.ui.geometry.Size(w * 0.46f, h * 0.40f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
        drawCircle(androidx.compose.ui.graphics.Color.White, radius = w * 0.11f, center = androidx.compose.ui.geometry.Offset(w * 0.68f, h * 0.46f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.06f))
        // Heart on the cup.
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.43f, h * 0.62f)
            cubicTo(w * 0.30f, h * 0.53f, w * 0.31f, h * 0.38f, w * 0.43f, h * 0.44f)
            cubicTo(w * 0.55f, h * 0.38f, w * 0.56f, h * 0.53f, w * 0.43f, h * 0.62f)
            close()
        }
        drawPath(p, androidx.compose.ui.graphics.Color(0xFFFF5E5B))
    }
}

/** 23 Dec (owner): 0 outlined (Info page), 1 soft fill (front page), 2 solid (results, right after Set Up). */
@Composable
private fun DonateButton(look: Int, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = when (look) {
    2 -> com.example.sdcardautoloadforandroidsetup.ui.theme.GoldButton(onClick = onClick, modifier = modifier, content = content)
    1 -> com.example.sdcardautoloadforandroidsetup.ui.theme.GoldTonalButton(onClick = onClick, modifier = modifier, content = content)
    else -> GoldOutlinedButton(onClick = onClick, modifier = modifier, content = content)
}

/** Ko-fi's cup and "Buy me a Ko-fi". Opens only when pressed. */
@Composable
fun KofiLink(modifier: Modifier = Modifier, look: Int = 0) {
    val c = LocalContext.current
    val link = stringResource(R.string.support_link)
    DonateButton(look, onClick = { openOrSay(c, link, link.removePrefix("https://")) }, modifier = modifier) {
        KofiMark()
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.ui_buy_me_a_ko_fi))
    }
}

/** Supporters thanked by name (owner's OK each). The first one's words go on the support card. */
data class Supporter(val name: String, val role: Int, val quote: String? = null)
val SUPPORTERS = listOf(
    Supporter("eXo173", R.string.ui_first_patreon_supporter,
        "I used RGF Setup on my Retroid Pocket Duo Lite and my AYN Odin 3 Portal, and it saved me a lot of time.")
)

/**
 * 23 Dec (owner): the support card at the top of the results, after every run (failures too: apps update every day, so there
 * is always something to fix, and a tip keeps it going). Maker's picture, one honest line, Ko-fi and Patreon side by side,
 * and the first supporter's words. Nothing opens unless pressed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportCard(modifier: Modifier = Modifier, solid: Boolean = false) {
    Column(modifier.fillMaxWidth().ink(MaterialTheme.colorScheme.surfaceVariant, 14.dp, 0.dp, 2.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.retrogodfox), contentDescription = "RetroGodFox", modifier = Modifier.size(48.dp).clip(CircleShape))
            Column(Modifier.weight(1f)) {
                // 23 Dec (owner): "made by @RetroGodFox", the name opening the YouTube channel.
                val yt = stringResource(R.string.support_youtube)
                val ctx = LocalContext.current
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_support_card_title) + " ", style = MaterialTheme.typography.titleMedium)
                    Text("@RetroGodFox", style = MaterialTheme.typography.titleMedium.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { openOrSay(ctx, yt, yt.removePrefix("https://")) })
                }
                Text(stringResource(R.string.ui_support_card_why), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KofiLink(look = if (solid) 2 else 1)
            PatreonLink(look = if (solid) 2 else 1)
            Text(stringResource(R.string.ui_patreon_early_access), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 23 Dec (owner): no quote here; people have the app already. The quote is on GitHub and Patreon, where people decide.
    }
}

/** Info page: thank you, by name. */
@Composable
fun SupportersList() {
    Text(stringResource(R.string.ui_thank_you_supporters), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp))
    SUPPORTERS.forEach { s -> Text("\u2022  " + s.name + " \u2014 " + stringResource(s.role), style = MaterialTheme.typography.bodyMedium) }
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { KofiLink(); PatreonLink() }
    Text(stringResource(R.string.ui_patreon_languages), style = MaterialTheme.typography.bodyMedium)
}
