package com.enweilo.fujirecipes.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop

/**
 * Magazine look: warm paper, black ink, one serif for headings and values.
 * The names of the old liquid-glass palette are kept so every screen keeps compiling;
 * the glass entries are now plain paper.
 */
@Immutable
class Palette(
    val dark: Boolean,
    val bg: Color,
    val blobA: Color,
    val blobB: Color,
    val text: Color,
    val sub: Color,
    val card: Color,
    val line: Color,
    val field: Color,
    val accent: Color,
    val glassFill: Color,
    val glassFallback: Color,
    val sheet: Color,
    val danger: Color,
    /** Text and icons on an [accent] (ink) fill. */
    val onAccent: Color = Color.White,
    /** Behind a photo or card being edited, a step darker than the paper. */
    val stage: Color = bg,
    /** Strong rule under a masthead or above a table. */
    val ink: Color = text,
    val ok: Color = Color(0xFF3B6D11),
    val okBg: Color = Color(0xFFE8EDDD),
)

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF6F4EF),
    blobA = Color.Transparent,
    blobB = Color.Transparent,
    text = Color(0xFF1A1A1A),
    sub = Color(0xFF6B6862),
    card = Color(0xFFEFEBE4),
    line = Color(0xFFDDD8CE),
    field = Color(0xFFECE8E0),
    accent = Color(0xFF1A1A1A),
    glassFill = Color(0xFFF6F4EF),
    glassFallback = Color(0xFFF6F4EF),
    sheet = Color(0xFFF6F4EF),
    danger = Color(0xFFB3261E),
    onAccent = Color(0xFFF6F4EF),
    stage = Color(0xFFECE8E0),
    ink = Color(0xFF1A1A1A),
    ok = Color(0xFF3B6D11),
    okBg = Color(0xFFE8EDDD),
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF141413),
    blobA = Color.Transparent,
    blobB = Color.Transparent,
    text = Color(0xFFEDEAE4),
    sub = Color(0xFFA39F97),
    card = Color(0xFF1E1D1B),
    line = Color(0xFF2E2C29),
    field = Color(0xFF24231F),
    accent = Color(0xFFEDEAE4),
    glassFill = Color(0xFF141413),
    glassFallback = Color(0xFF141413),
    sheet = Color(0xFF1C1B19),
    danger = Color(0xFFFF7B70),
    onAccent = Color(0xFF141413),
    stage = Color(0xFF1E1D1B),
    ink = Color(0xFFEDEAE4),
    ok = Color(0xFF97C459),
    okBg = Color(0xFF1F2A16),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val Pal: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** The serif for titles and values: 源流明體 (already bundled for the 拍立得 cards), else the system serif. */
val LocalSerif = staticCompositionLocalOf<FontFamily> { FontFamily.Serif }

val Serif: FontFamily
    @Composable @ReadOnlyComposable get() = LocalSerif.current

fun loadSerif(context: Context): FontFamily {
    val files = runCatching { context.assets.list("polaroid/fonts")?.toSet() }.getOrNull() ?: emptySet()
    val fonts = buildList {
        if ("genryu_m.otf" in files) {
            add(Font("polaroid/fonts/genryu_m.otf", context.assets, FontWeight.Normal))
            add(Font("polaroid/fonts/genryu_m.otf", context.assets, FontWeight.Medium))
        }
        if ("genryu_sb.otf" in files) {
            add(Font("polaroid/fonts/genryu_sb.otf", context.assets, FontWeight.SemiBold))
        }
        if ("genryu_b.otf" in files) {
            add(Font("polaroid/fonts/genryu_b.otf", context.assets, FontWeight.Bold))
        }
    }
    return if (fonts.isEmpty()) FontFamily.Serif else runCatching { FontFamily(fonts) }.getOrElse { FontFamily.Serif }
}

/**
 * Was the liquid glass surface. Now a flat paper surface with a hairline, in the same shapes,
 * so the controls read like printed buttons on a page. [tint] fills it solid (an ink button).
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(
    backdrop: Backdrop,
    radius: Dp? = null,
    tint: Color = Color.Unspecified,
    fill: Color = Pal.glassFill,
): Modifier {
    val p = Pal
    val shape: Shape = if (radius == null) RoundedCornerShape(percent = 50) else RoundedCornerShape(radius)
    return if (tint.isSpecified) {
        this.clip(shape).background(tint)
    } else {
        this.clip(shape).background(fill).border(1.dp, p.line, shape)
    }
}

/** Clickable without ripple; dims slightly while pressed. */
@Composable
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 0.97f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "press",
    )
    return this
        .graphicsLayer {
            alpha = if (!enabled) 0.4f else if (pressed) 0.7f else 1f
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}
