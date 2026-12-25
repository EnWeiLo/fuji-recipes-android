package com.enweilo.fujirecipes.data

/**
 * The plain-text recipe format Claude (and anyone) can paste in:
 *
 * 【富士食堂食譜】
 * 名稱：DAY ETERNA
 * 底片模擬：Eterna
 * 高光：-1
 * …
 * 【結束】
 *
 * Several blocks may follow each other. Unknown lines are ignored and missing fields keep their defaults,
 * so a half-filled block still imports.
 */
object RecipeText {
    const val START = "【富士食堂食譜】"
    const val END = "【結束】"

    /** True when [text] holds at least one block (cheap check for the clipboard). */
    fun looksLikeRecipe(text: String?): Boolean = text != null && text.contains(START)

    fun parse(text: String): List<Recipe> {
        val out = mutableListOf<Recipe>()
        var rest = text
        while (true) {
            val s = rest.indexOf(START)
            if (s < 0) break
            val afterStart = s + START.length
            val e = rest.indexOf(END, afterStart)
            val body = if (e < 0) rest.substring(afterStart) else rest.substring(afterStart, e)
            parseBlock(body)?.let(out::add)
            if (e < 0) break
            rest = rest.substring(e + END.length)
        }
        return out
    }

    private fun parseBlock(body: String): Recipe? {
        val fields = LinkedHashMap<String, String>()
        for (raw in body.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val i = line.indexOfFirst { it == '：' || it == ':' }
            if (i <= 0) continue
            val key = line.substring(0, i).trim().replace(" ", "")
            val value = line.substring(i + 1).trim()
            if (value.isNotEmpty()) fields[key] = value
        }
        if (fields.isEmpty()) return null
        var r = emptyRecipe()

        fun get(vararg keys: String): String? = keys.firstNotNullOfOrNull { fields[it] }

        get("名稱", "名字", "食譜")?.let { r = r.copy(name = it) }
        get("底片模擬", "底片")?.let { r = r.copy(filmSim = film(it)) }
        get("動態範圍", "DR")?.let { r = r.copy(dr = dr(it)) }
        get("高光", "亮部", "亮部色調")?.let { r = r.copy(highlight = num(it)) }
        get("暗部", "陰影", "陰影色調")?.let { r = r.copy(shadow = num(it)) }
        get("色彩")?.let { r = r.copy(color = num(it)) }
        get("銳利度", "銳利")?.let { r = r.copy(sharpness = num(it)) }
        get("清晰度", "清晰")?.let { r = r.copy(clarity = num(it)) }
        get("降噪", "高ISO降噪")?.let { r = r.copy(nr = num(it)) }
        get("顆粒", "顆粒效果")?.let { r = r.copy(grain = grain(it)) }
        get("色彩效果")?.let { r = r.copy(colorChrome = fx(it)) }
        get("色彩效果藍", "藍色色彩效果", "效果藍")?.let { r = r.copy(colorChromeBlue = fx(it)) }
        get("白平衡")?.let { v ->
            val (wb, k) = wb(v)
            r = r.copy(wb = wb, kelvin = k ?: r.kelvin)
        }
        get("白平衡偏移", "偏移")?.let { v ->
            shift(v, 'R')?.let { r = r.copy(shiftR = it) }
            shift(v, 'B')?.let { r = r.copy(shiftB = it) }
        }
        get("ISO")?.let { r = r.copy(iso = iso(it)) }
        get("曝光補償", "曝光", "曝光建議")?.let { r = r.copy(ev = it.replace('−', '-').replace('－', '-')) }
        get("說明", "備註", "筆記")?.let { r = r.copy(notes = it) }
        return r
    }

    /** One block for [r], in the same format, so it can be pasted anywhere and imported back. */
    fun format(r: Recipe): String = buildString {
        appendLine(START)
        appendLine("名稱：${r.name}")
        appendLine("底片模擬：${r.filmSim}")
        appendLine("動態範圍：${r.dr}")
        appendLine("高光：${r.highlight}")
        appendLine("暗部：${r.shadow}")
        appendLine("色彩：${r.color}")
        appendLine("銳利度：${r.sharpness}")
        appendLine("清晰度：${r.clarity}")
        appendLine("降噪：${r.nr}")
        appendLine("顆粒：${r.grain.replace('／', '/')}")
        appendLine("色彩效果：${r.colorChrome}")
        appendLine("色彩效果藍：${r.colorChromeBlue}")
        appendLine("白平衡：${if (r.wb == "色溫") "${r.kelvin}K" else r.wb}")
        appendLine("白平衡偏移：R${signed(r.shiftR)} B${signed(r.shiftB)}")
        if (r.iso.isNotBlank()) appendLine("ISO：${r.iso}")
        if (r.ev.isNotBlank()) appendLine("曝光補償：${r.ev}")
        if (r.notes.isNotBlank()) appendLine("說明：${r.notes.replace("\n", " ")}")
        append(END)
    }

    // ---------------- value cleanup ----------------

    private fun signed(v: String): String {
        val n = v.replace("+", "").toFloatOrNull() ?: return v
        return if (n > 0) "+$v".replace("++", "+") else v
    }

    /** "−1", "－1", "-1.0", "1" → "-1", "+1"; keeps halves ("+1.5"). */
    fun num(v: String): String {
        val cleaned = v.replace('−', '-').replace('－', '-').replace('＋', '+').trim()
        val m = Regex("""[+\-]?\d+(\.\d+)?""").find(cleaned) ?: return cleaned
        val n = m.value.toFloatOrNull() ?: return cleaned
        val text = if (n == n.toInt().toFloat()) n.toInt().toString() else n.toString()
        return if (n > 0) "+$text" else text
    }

    private fun key(v: String) = v.lowercase().replace(Regex("""[\s./／·・()（）\-_]"""), "")

    fun film(v: String): String {
        Tables.FILM.firstOrNull { it.label.equals(v.trim(), ignoreCase = true) }?.let { return it.label }
        val normalized = Tables.normalizeFilm(v.trim())
        if (Tables.FILM.any { it.label == normalized }) return normalized
        val k = key(v)
        return when {
            k.contains("bleach") || k.contains("漂白") -> "ETERNA Bleach Bypass"
            k.contains("eterna") || k.contains("cinema") || k.contains("電影") -> "ETERNA / Cinema"
            k.contains("classicchrome") || k.contains("經典正片") -> "Classic Chrome"
            k.contains("classicneg") || k.contains("經典負片") -> "Classic Neg."
            k.contains("nostalgic") || k.contains("懷舊") -> "Nostalgic Neg."
            k.contains("reala") -> "REALA ACE"
            k.contains("proneghi") || k.contains("negativehi") -> "PRO Neg. Hi"
            k.contains("proneg") -> "PRO Neg. Std"
            k.contains("velvia") || k.contains("鮮豔") -> "Velvia / Vivid"
            k.contains("astia") || k.contains("柔和") -> "ASTIA / Soft"
            k.contains("provia") || k.contains("standard") || k.contains("標準") -> "PROVIA / Standard"
            k.contains("acros") -> "ACROS" + monoFilter(k)
            k.contains("sepia") || k.contains("棕褐") -> "Sepia"
            k.contains("mono") || k.contains("黑白") -> "Monochrome" + monoFilter(k)
            else -> v.trim()
        }
    }

    private fun monoFilter(k: String) = when {
        k.endsWith("ye") || k.endsWith("y") || k.contains("黃") -> "+Ye"
        k.endsWith("r") || k.contains("紅") -> "+R"
        k.endsWith("g") || k.contains("綠") -> "+G"
        else -> ""
    }

    private fun dr(v: String): String {
        val k = key(v)
        if (k.contains("auto") || k.contains("自動")) return "自動"
        val n = Regex("""\d{3}""").find(v)?.value ?: return v.uppercase()
        return "DR$n"
    }

    private fun strength(v: String): String? {
        val k = key(v)
        return when {
            k.contains("強") || k.contains("strong") -> "強"
            k.contains("弱") || k.contains("weak") -> "弱"
            k.contains("關") || k.contains("off") || k == "無" || k == "0" -> "關"
            else -> null
        }
    }

    private fun fx(v: String): String = strength(v) ?: v

    private fun grain(v: String): String {
        val s = strength(v) ?: return v
        if (s == "關") return "關"
        val k = key(v)
        val big = k.contains("大") || k.contains("large")
        return s + "／" + if (big) "大" else "小"
    }

    /** Returns (wb label, kelvin or null). */
    private fun wb(v: String): Pair<String, String?> {
        val k = key(v)
        Regex("""(\d{4,5})\s*[kK]?""").find(v)?.let { m ->
            val n = m.groupValues[1].toIntOrNull()
            if (n != null && n in 2500..10000) return "色溫" to n.toString()
        }
        return when {
            k.contains("氣氛") || k.contains("ambience") -> "自動（氣氛優先）" to null
            k.contains("auto") || k.contains("自動") -> "自動" to null
            k.contains("晴") || k.contains("日光") || k.contains("daylight") -> "晴天" to null
            k.contains("陰") || k.contains("shade") || k.contains("cloud") -> "陰影" to null
            k.contains("白熾") || k.contains("incandescent") || k.contains("鎢絲") -> "白熾燈" to null
            k.contains("水中") || k.contains("underwater") -> "水中" to null
            k.contains("螢光") || k.contains("fluorescent") -> {
                val n = Regex("""[123]""").find(v)?.value ?: "1"
                "螢光燈$n" to null
            }
            else -> Tables.normalizeLabel(v.trim()) to null
        }
    }

    private fun shift(v: String, letter: Char): String? {
        val cleaned = v.replace('−', '-').replace('－', '-').replace('＋', '+')
        val m = Regex("""[$letter${letter.lowercaseChar()}]\s*([+\-]?\d+)""").find(cleaned) ?: return null
        return num(m.groupValues[1])
    }

    private fun iso(v: String): String {
        val cleaned = v.trim()
        val auto = Regex("""(自動|auto|AUTO|Auto)\D*(\d{3,5})""").find(cleaned)
        if (auto != null) return "Auto 至 ${auto.groupValues[2]}"
        return cleaned
    }
}
