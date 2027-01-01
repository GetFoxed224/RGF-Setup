package com.example.sdcardautoloadforandroidsetup.ui.theme

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Controller / D-pad focus. These handhelds are mostly used with no touch, and Material's own
 * focus state (a 10% tint) is close to invisible (about 1.2:1). So every focusable thing here
 * shows a strong highlight:
 *  - buttons and chips swap to a solid colour while focused (like a console menu selection);
 *  - rows, cards and the log draw a 3dp ring in the focus colour.
 */

/** Draws a [width] ring [outset] outside the element while it has focus (negative = inside). */
fun Modifier.focusRing(
    shape: Shape = RoundedCornerShape(10.dp),
    outset: Dp = 2.dp,
    width: Dp = 3.dp,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = GoldenTheme.status.focus
    this
        .onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focused) {
                val o = outset.toPx()
                val outline = shape.createOutline(Size(size.width + 2 * o, size.height + 2 * o), layoutDirection, this)
                translate(-o, -o) { drawOutline(outline, color, style = Stroke(width.toPx())) }
            }
        }
}

/** Filled gold button; while focused it inverts to the text colour so it stands out from gold. */
@Composable
fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val c = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        interactionSource = source,
        colors = if (focused) ButtonDefaults.buttonColors(containerColor = c.onSurface, contentColor = c.surface)
            else ButtonDefaults.buttonColors(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.5.dp, if (focused) GoldenTheme.status.focus else Ink),
        content = content,
    )
}

/** 23 Dec (owner): a soft-filled button (the donate buttons on the front page): clearly a button, quieter than GoldButton. */
@Composable
fun GoldTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val c = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        interactionSource = source,
        colors = if (focused) ButtonDefaults.buttonColors(containerColor = c.onSurface, contentColor = c.surface)
            else ButtonDefaults.buttonColors(containerColor = c.primary.copy(alpha = 0.22f), contentColor = c.onSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, if (focused) GoldenTheme.status.focus else if (enabled) c.primary.copy(alpha = 0.6f) else c.outlineVariant),
        content = content,
    )
}

@Composable
fun GoldOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val c = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        interactionSource = source,
        colors = if (focused) ButtonDefaults.outlinedButtonColors(containerColor = c.primary, contentColor = c.onPrimary)
            else ButtonDefaults.outlinedButtonColors(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, if (focused) GoldenTheme.status.focus else c.outline),
        content = content,
    )
}

/**
 * The small buttons (Change, Cancel, Open ...). 1 Jan 2027 (owner, RG 47G1: "not really buttons, just highlighted words"): a filled
 * box with an edge, like the donate buttons; bare orange words looked the same as the orange titles. Orange is for buttons only.
 */
@Composable
fun GoldTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GoldTonalButton(onClick, modifier, enabled, content)

/** The button shape for a word inside a row that is itself the button (Show / Hide): same look as [GoldTextButton], the row takes the press. */
@Composable
fun ButtonLook(text: String) {
    val c = MaterialTheme.colorScheme
    Text(text, style = MaterialTheme.typography.labelLarge, color = c.onSurface, modifier = Modifier
        .border(2.dp, c.primary.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
fun GoldIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val c = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = modifier,
        interactionSource = source,
        colors = if (focused) IconButtonDefaults.iconButtonColors(containerColor = c.primary, contentColor = c.onPrimary)
            else IconButtonDefaults.iconButtonColors(),
        content = content,
    )
}

/**
 * Filter chip with a tick when selected (so the choice isn't shown by colour alone) and a
 * solid gold highlight while focused.
 */
@Composable
fun GoldChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val c = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        interactionSource = source,
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
        colors = if (focused) FilterChipDefaults.filterChipColors(
            containerColor = c.primary,
            labelColor = c.onPrimary,
            selectedContainerColor = c.primary,
            selectedLabelColor = c.onPrimary,
            selectedLeadingIconColor = c.onPrimary,
        ) else FilterChipDefaults.filterChipColors(
            containerColor = c.surfaceContainer,
            selectedLeadingIconColor = c.onSecondaryContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = if (focused) GoldenTheme.status.focus else c.outline,
            selectedBorderColor = if (focused) GoldenTheme.status.focus else c.secondary,
            borderWidth = if (focused) 2.dp else 1.dp,
            selectedBorderWidth = if (focused) 2.dp else 1.dp,
        ),
    )
}
