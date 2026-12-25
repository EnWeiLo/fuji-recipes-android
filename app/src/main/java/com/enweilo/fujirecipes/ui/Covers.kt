package com.enweilo.fujirecipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.enweilo.fujirecipes.AppController
import com.enweilo.fujirecipes.data.Recipe
import com.enweilo.fujirecipes.data.Tables

/**
 * The flat colour-block cover a recipe gets when it has no photo. Two colours worked out from
 * the recipe itself: the light (white balance and shift: warm or cool) and the film (its colour,
 * darkened by the shadow tone). Black-and-white films give greys.
 */
class CoverColors(val light: Color, val band: Color, val shade: Color)

private val WARM = Color(0xFFC98B3E)
private val COOL = Color(0xFF2F4A6C)
private val NEUTRAL = Color(0xFFB8A58A)

fun coverColors(r: Recipe): CoverColors {
    if (r.filmSim in Tables.MONO) {
        val tone = (r.shadow.replace("+", "").toFloatOrNull() ?: 0f).coerceIn(-2f, 4f)
        val dark = lerp(Color(0xFF6E6E6E), Color(0xFF1F1F1F), (tone + 2f) / 6f)
        val light = if (r.filmSim == "Sepia") Color(0xFFB8956A) else Color(0xFFC9C5BE)
        return CoverColors(light, lerp(light, dark, 0.5f), dark)
    }
    val kelvin = if (r.wb == "色溫") r.kelvin.toFloatOrNull() ?: 5500f else when (r.wb) {
        "白熾燈" -> 3200f
        "陰影" -> 7000f
        "晴天" -> 5500f
        else -> 5500f
    }
    // A lower white-balance setting renders the scene cooler; a higher one warmer.
    val shiftR = r.shiftR.replace("+", "").toFloatOrNull() ?: 0f
    val shiftB = r.shiftB.replace("+", "").toFloatOrNull() ?: 0f
    val warmth = ((kelvin - 5500f) / 1500f + shiftR * 0.18f - shiftB * 0.18f).coerceIn(-1f, 1f)
    val light = if (warmth >= 0f) lerp(NEUTRAL, WARM, 0.35f + 0.65f * warmth) else lerp(NEUTRAL, COOL, 0.35f + 0.65f * -warmth)
    val film = Tables.simColor(r.filmSim)
    val shadowTone = (r.shadow.replace("+", "").toFloatOrNull() ?: 0f).coerceIn(-2f, 4f)
    val base = if (warmth >= 0f) lerp(film, Color(0xFF2F4A4C), 0.55f) else lerp(film, Color(0xFFD9763A), 0.55f)
    val shade = lerp(base, Color(0xFF101010), 0.15f + 0.08f * shadowTone)
    return CoverColors(light, lerp(light, shade, 0.45f), shade)
}

/** Wide cover: light | thin band | film, side by side. */
@Composable
fun CoverWide(r: Recipe, modifier: Modifier = Modifier) {
    val k = coverColors(r)
    Row(modifier) {
        Box(Modifier.weight(0.58f).fillMaxHeight().background(k.light))
        Box(Modifier.weight(0.12f).fillMaxHeight().background(k.band))
        Box(Modifier.weight(0.30f).fillMaxHeight().background(k.shade))
    }
}

/** Small cover: light on top, film below. */
@Composable
fun CoverStack(r: Recipe, modifier: Modifier = Modifier) {
    val k = coverColors(r)
    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth().background(k.light))
        Box(Modifier.weight(1f).fillMaxWidth().background(k.shade))
    }
}

/** The recipe's first photo when it has one, else the colour blocks. */
@Composable
fun RecipeCover(c: AppController, r: Recipe, modifier: Modifier, wide: Boolean, maxSide: Int = 900) {
    val first = r.photos.firstOrNull()
    if (first != null) {
        PhotoImage(c, first, maxSide, modifier)
    } else if (wide) {
        CoverWide(r, modifier)
    } else {
        CoverStack(r, modifier)
    }
}

@Composable
fun FillBox(modifier: Modifier = Modifier) = Box(modifier.fillMaxSize())
