package com.enweilo.fujirecipes.polaroid

import com.enweilo.fujirecipes.data.Recipe
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Reads the shooting settings a Fujifilm camera writes into its own block of the EXIF data (the MakerNote):
 * film simulation, dynamic range, tones, colour, sharpness, noise reduction, clarity, grain, colour chrome,
 * white balance and its shift. Tag numbers and codes follow ExifTool's FujiFilm table.
 *
 * Layout: "FUJIFILM" + 4-byte offset (little endian) to an IFD; the IFD is always little endian and
 * value offsets count from the start of the MakerNote.
 */
object FujiMakerNote {

    fun parse(note: ByteArray?): Recipe? {
        if (note == null || note.size < 14) return null
        if (String(note, 0, 8, Charsets.US_ASCII) != "FUJIFILM") return null
        val bb = ByteBuffer.wrap(note).order(ByteOrder.LITTLE_ENDIAN)
        val ifd = bb.getInt(8)
        if (ifd < 12 || ifd + 2 > note.size) return null
        val count = bb.getShort(ifd).toInt() and 0xFFFF
        val ints = HashMap<Int, IntArray>()
        for (i in 0 until count) {
            val e = ifd + 2 + i * 12
            if (e + 12 > note.size) break
            val tag = bb.getShort(e).toInt() and 0xFFFF
            val type = bb.getShort(e + 2).toInt() and 0xFFFF
            val n = bb.getInt(e + 4)
            if (n <= 0 || n > 64) continue
            val size = when (type) {
                1, 6, 7 -> 1
                3, 8 -> 2
                4, 9 -> 4
                else -> continue
            }
            val dataAt = if (size * n <= 4) e + 8 else bb.getInt(e + 8)
            if (dataAt < 0 || dataAt + size * n > note.size) continue
            ints[tag] = IntArray(n) { k ->
                val at = dataAt + k * size
                when (type) {
                    1, 7 -> note[at].toInt() and 0xFF
                    6 -> note[at].toInt()
                    3 -> bb.getShort(at).toInt() and 0xFFFF
                    8 -> bb.getShort(at).toInt()
                    else -> bb.getInt(at)
                }
            }
        }
        if (ints.isEmpty()) return null
        fun v(tag: Int): Int? = ints[tag]?.firstOrNull()

        val saturation = v(0x1003)
        val film = mono(saturation) ?: film(v(0x1401)) ?: return null
        val isMono = mono(saturation) != null

        val wbCode = v(0x1002)
        val kelvin = v(0x1005)
        val (wb, k) = when (wbCode) {
            0xFF0 -> "色溫" to (kelvin?.toString() ?: "5500")
            0x0, 0x1 -> "自動" to "5500"
            0x2 -> "自動（氣氛優先）" to "5500"
            0x100 -> "晴天" to "5500"
            0x200 -> "陰影" to "5500"
            0x300, 0x301 -> "螢光燈1" to "5500"
            0x302 -> "螢光燈2" to "5500"
            0x303, 0x304 -> "螢光燈3" to "5500"
            0x400 -> "白熾燈" to "5500"
            0x600 -> "水中" to "5500"
            null -> "自動" to "5500"
            else -> (if (kelvin != null && kelvin in 2500..10000) "色溫" to kelvin.toString() else "自動" to "5500")
        }
        val fine = ints[0x100A]
        val shiftR = fine?.getOrNull(0)?.let { signed((it / 20f).roundToInt()) } ?: "0"
        val shiftB = fine?.getOrNull(1)?.let { signed((it / 20f).roundToInt()) } ?: "0"

        val drDev = v(0x1403)
        val drSetting = v(0x1402)
        val dr = when {
            drDev == 100 || drDev == 200 || drDev == 400 -> if (drSetting == 0) "自動" else "DR$drDev"
            drSetting == 0x100 -> "DR100"
            drSetting == 0x200 -> "DR200"
            drSetting == 0x201 -> "DR400"
            drSetting == 0 -> "自動"
            else -> "DR100"
        }

        val roughness = v(0x1047)
        val grainSize = v(0x104C)
        val grain = when {
            roughness == null || roughness == 0 -> "關"
            else -> (if (roughness >= 64) "強" else "弱") + "／" + (if (grainSize != null && grainSize >= 32) "大" else "小")
        }

        return Recipe(
            id = "",
            name = "",
            filmSim = film,
            dr = dr,
            grain = grain,
            colorChrome = fx(v(0x1048)),
            colorChromeBlue = fx(v(0x104E)),
            wb = wb,
            kelvin = k,
            shiftR = shiftR,
            shiftB = shiftB,
            highlight = tone(v(0x1041)),
            shadow = tone(v(0x1040)),
            color = if (isMono) "0" else color(saturation),
            sharpness = sharpness(v(0x1001)),
            nr = nr(v(0x100E)),
            clarity = v(0x100F)?.let { signed((it / 1000f).roundToInt()) } ?: "0",
            iso = "",
            ev = "",
        )
    }

    private fun signed(n: Int) = if (n > 0) "+$n" else "$n"

    private fun signedHalf(x: Float): String {
        val r = (x * 2f).roundToInt() / 2f
        val text = if (r == r.toInt().toFloat()) r.toInt().toString() else r.toString()
        return if (r > 0) "+$text" else text
    }

    /** Highlight / shadow tone: -16 per step towards harder. */
    private fun tone(raw: Int?): String = if (raw == null) "0" else signedHalf(-raw / 16f)

    private fun film(code: Int?): String? = when (code) {
        0x000 -> "PROVIA / Standard"
        0x120 -> "ASTIA / Soft"
        0x200, 0x400 -> "Velvia / Vivid"
        0x500 -> "PRO Neg. Std"
        0x501 -> "PRO Neg. Hi"
        0x600 -> "Classic Chrome"
        0x700 -> "ETERNA / Cinema"
        0x800 -> "Classic Neg."
        0x900 -> "ETERNA Bleach Bypass"
        0xA00 -> "Nostalgic Neg."
        0xB00 -> "REALA ACE"
        null -> null
        else -> "PROVIA / Standard"
    }

    private fun mono(sat: Int?): String? = when (sat) {
        0x300 -> "Monochrome"
        0x301 -> "Monochrome+R"
        0x302 -> "Monochrome+Ye"
        0x303 -> "Monochrome+G"
        0x310 -> "Sepia"
        0x500 -> "ACROS"
        0x501 -> "ACROS+R"
        0x502 -> "ACROS+Ye"
        0x503 -> "ACROS+G"
        else -> null
    }

    private fun color(sat: Int?): String = when (sat) {
        0x0 -> "0"
        0x80 -> "+1"
        0x100 -> "+2"
        0xC0 -> "+3"
        0xE0 -> "+4"
        0x180 -> "-1"
        0x200, 0x400 -> "-2"
        0x4C0 -> "-3"
        0x4E0 -> "-4"
        else -> "0"
    }

    private fun sharpness(code: Int?): String = when (code) {
        0x0 -> "-4"
        0x1 -> "-3"
        0x2 -> "-2"
        0x82 -> "-1"
        0x3 -> "0"
        0x84 -> "+1"
        0x4 -> "+2"
        0x5 -> "+3"
        0x6 -> "+4"
        else -> "0"
    }

    private fun nr(code: Int?): String = when (code) {
        0x0 -> "0"
        0x180 -> "+1"
        0x100 -> "+2"
        0x1C0 -> "+3"
        0x1E0 -> "+4"
        0x280 -> "-1"
        0x200 -> "-2"
        0x2C0 -> "-3"
        0x2E0 -> "-4"
        else -> "0"
    }

    private fun fx(code: Int?): String = when {
        code == null || code == 0 -> "關"
        code >= 64 -> "強"
        else -> "弱"
    }

    /** "-0.67" EV → "-2/3", "1.0" → "+1", "0" → "". */
    fun evText(ev: Double): String {
        if (ev.isNaN() || kotlin.math.abs(ev) < 0.01) return ""
        val thirds = (ev * 3).roundToInt()
        val sign = if (thirds > 0) "+" else "−"
        val a = kotlin.math.abs(thirds)
        val whole = a / 3
        val rest = a % 3
        val text = when {
            rest == 0 -> "$whole"
            whole == 0 -> "$rest/3"
            else -> "$whole $rest/3"
        }
        return sign + text
    }

    /** True when [a] (read from a photo) has the same settings as the saved recipe [b]. */
    fun sameSettings(a: Recipe, b: Recipe): Boolean {
        fun n(s: String) = s.replace("+", "").replace("−", "-").toFloatOrNull()
        fun eq(x: String, y: String) = (n(x) != null && n(x) == n(y)) || x == y
        val wbSame = if (a.wb == "色溫" || b.wb == "色溫") a.wb == b.wb && eq(a.kelvin, b.kelvin) else a.wb == b.wb
        return a.filmSim == b.filmSim && wbSame &&
            eq(a.shiftR, b.shiftR) && eq(a.shiftB, b.shiftB) &&
            eq(a.highlight, b.highlight) && eq(a.shadow, b.shadow) &&
            (a.filmSim in com.enweilo.fujirecipes.data.Tables.MONO || eq(a.color, b.color)) &&
            eq(a.sharpness, b.sharpness) && eq(a.nr, b.nr) && eq(a.clarity, b.clarity) &&
            a.grain == b.grain && a.colorChrome == b.colorChrome && a.colorChromeBlue == b.colorChromeBlue
    }
}
