package com.example.sdcardautoloadforandroidsetup.ui.theme

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Widest the content column gets, so lines stay readable on 1080p landscape screens. */
val ContentMaxWidth = 880.dp

/** Centres the content and caps its width on wide screens; no effect on narrow ones. */
fun Modifier.contentColumn(): Modifier = this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = ContentMaxWidth)

/**
 * For rows that only show information (steps, BIOS, apps). With a controller, focus only lands
 * on focusable things, so a list with no buttons would be skipped and never scrolled into view.
 * This makes the row a focus stop with the focus ring, read as one item by TalkBack.
 */
fun Modifier.readableRow(): Modifier =
    this.focusRing(outset = 2.dp).focusable().semantics(mergeDescendants = true) {}

/** Small non-interactive status tag (replaces AssistChips with empty onClicks, which took focus). */
@Composable
fun GoldTag(text: String, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.small) {
        Text(com.example.sdcardautoloadforandroidsetup.ui.tr(text), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}
