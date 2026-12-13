package com.androidremote.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * The "inverted" look used to make a button stand out: the base style's icon colour becomes the
 * fill and its fill becomes the icon, each pulled [shift] of the way off an exact swap so it reads
 * as related rather than identical. The pressed overlay flips too (dark on a light fill), so presses
 * stay visible. Because it is computed from [base], it follows any palette or theme.
 */
fun invertedStyle(base: ButtonStyle, shift: Float): ButtonStyle {
    val fill = lerp(base.icon, base.fill, shift)
    val icon = lerp(base.fill, if (fill.luminance() > 0.5f) Color.Black else Color.White, shift)
    val overlay = if (fill.luminance() > 0.5f) Color.Black else Color.White
    return ButtonStyle(fill = fill, stroke = base.stroke, icon = icon, pressed = overlay.copy(alpha = base.pressed.alpha))
}
