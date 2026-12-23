package com.example.sdcardautoloadforandroidsetup.ui

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 23 Dec 2026 (owner: trim app size): the three icons RGF Setup used from material-icons-extended (a library of thousands of
 * icons, most of the app's code size). Same Material shapes (Apache 2.0), drawn here so that library isn't shipped.
 * The other icons RGF uses are in material-icons-core.
 */
private fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name = "Filled.$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black)).build()

val Icons.Filled.Error: ImageVector by lazy {
    icon("Error", "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM13,17h-2v-2h2v2zM13,13h-2L11,7h2v6z")
}

val Icons.Filled.RadioButtonUnchecked: ImageVector by lazy {
    icon("RadioButtonUnchecked", "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z")
}

val Icons.Filled.RemoveCircleOutline: ImageVector by lazy {
    icon("RemoveCircleOutline", "M7,11v2h10v-2L7,11zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z")
}
