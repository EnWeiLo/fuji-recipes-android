package com.enweilo.fujirecipes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.enweilo.fujirecipes.AppController
import com.enweilo.fujirecipes.Tab
import com.enweilo.fujirecipes.data.Recipe
import com.enweilo.fujirecipes.data.Tables
import com.enweilo.fujirecipes.data.toneFraction
import com.kyant.backdrop.Backdrop
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

// ---------------- main (five tabs, swipe sideways) ----------------

@Composable
fun MainScreen(c: AppController, listState: LazyListState, pager: PagerState) {
    var sheet by remember { mutableStateOf<SheetSpec?>(null) }
    var askWrite by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = sheet != null || askWrite) { sheet = null; askWrite = false }
    androidx.activity.compose.BackHandler(enabled = c.pendingImport != null) { c.dismissImport() }

    // The tab bar, the buttons and a swipe all move the same pager.
    var firstSync by remember { mutableStateOf(true) }
    LaunchedEffect(c.tab) {
        val instant = firstSync
        firstSync = false
        val want = c.tab.ordinal
        if (pager.currentPage != want) {
            if (instant) pager.scrollToPage(want) else pager.animateScrollToPage(want)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            if (page != c.tab.ordinal) c.tab = Tab.entries[page]
        }
    }

    GlassScreen(
        bars = { backdrop ->
            val pos = { pager.currentPage + pager.currentPageOffsetFraction }
            val fabVisible by remember { derivedStateOf { pos() < 1f } }
            if (fabVisible) {
                GlassCircleButton(
                    Glyph.Plus, backdrop, onClick = { if (pos() < 0.5f) c.startNew() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 96.dp)
                        .graphicsLayer {
                            val k = (1f - pos()).coerceIn(0f, 1f)
                            alpha = k
                            scaleX = 0.8f + 0.2f * k
                            scaleY = 0.8f + 0.2f * k
                        },
                    size = 56.dp, accent = true,
                )
            }
            val polaroidVisible by remember { derivedStateOf { abs(pos() - Tab.Polaroid.ordinal) < 1f } }
            if (polaroidVisible) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = (1f - abs(pos() - Tab.Polaroid.ordinal)).coerceIn(0f, 1f) },
                ) { PolaroidActions(c, backdrop) }
            }
            if (c.updateStatus.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topInset() + 12.dp)
                        .clip(CircleShape)
                        .background(Color(0xE61C1C1E))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Txt(c.updateStatus, 15, FontWeight.Medium, Color.White) }
            }
            ConfirmDialog(
                c.updatePrompt, "有新版本可以更新",
                "目前 build ${c.installedBuild}，最新 build ${c.latest?.build ?: ""}" +
                    (c.latest?.size?.takeIf { it > 0 }?.let { "（約 ${it / 1_000_000} MB）" } ?: "") +
                    "。更新後會保留你的食譜。",
                "更新",
                onConfirm = { c.startUpdate() }, onDismiss = { c.dismissUpdatePrompt() },
            )
            TabBar(c, pager, backdrop, Modifier.align(Alignment.BottomCenter))
            PickerSheet(sheet, backdrop) { sheet = null }
            ImportSheet(c)
            val target = c.recipes.firstOrNull { it.id == c.camRecipeId }
            ConfirmDialog(
                askWrite, "寫入 C${c.camSlot}？", "相機 C${c.camSlot} 目前的設定會被「${target?.name ?: ""}」覆蓋。", "寫入",
                onConfirm = { c.writeToCamera() }, onDismiss = { askWrite = false },
            )
        },
        content = {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction)
                        alpha = 1f - 0.45f * off.coerceIn(0f, 1f)
                        val k = 1f - 0.05f * off.coerceIn(0f, 1f)
                        scaleX = k
                        scaleY = k
                    },
                ) {
                    when (Tab.entries[page]) {
                        Tab.Recipes -> RecipeListTab(c, listState)
                        Tab.Camera -> CameraTab(c, onPickRecipe = { sheet = it }, onAskWrite = { askWrite = true })
                        Tab.Bake -> BakeTab(c)
                        Tab.Polaroid -> PolaroidTab(c, onSheet = { sheet = it })
                        Tab.Settings -> SettingsTab(c)
                    }
                }
            }
        },
    )
}

@Composable
private fun TabBar(c: AppController, pager: PagerState, backdrop: Backdrop, modifier: Modifier) {
    val p = Pal
    val haptic = LocalHapticFeedback.current
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    Column(modifier.fillMaxWidth().background(p.bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.ink))
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 6.dp)) {
            val items = listOf(
                Triple(Tab.Recipes, Glyph.Recipes, "食譜"),
                Triple(Tab.Camera, Glyph.Link, "連線"),
                Triple(Tab.Bake, Glyph.Oven, "烘焙"),
                Triple(Tab.Polaroid, Glyph.Polaroid, "拍立得"),
                Triple(Tab.Settings, Glyph.Gear, "設定"),
            )
            for ((i, item) in items.withIndex()) {
                val (tab, glyph, label) = item
                val near = (1f - abs(pos - i)).coerceIn(0f, 1f)
                val tint = lerp(p.sub.copy(alpha = 0.8f), p.text, near)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .tap {
                            if (c.tab != tab) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            c.tab = tab
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    GlyphView(glyph, tint, 22.dp)
                    Txt(label, 11, if (near > 0.5f) FontWeight.Medium else FontWeight.Normal, tint, Modifier.padding(top = 2.dp))
                    Box(
                        Modifier
                            .padding(top = 3.dp)
                            .width(18.dp)
                            .height(2.dp)
                            .graphicsLayer { alpha = near }
                            .background(p.ink),
                    )
                }
            }
        }
        Box(Modifier.navigationBarsPadding())
    }
}

// ---------------- recipe list ----------------

private fun issueLine(count: Int): String {
    val cal = java.util.Calendar.getInstance()
    val month = cal.get(java.util.Calendar.MONTH) + 1
    val season = when (month) {
        12, 1, 2 -> "冬日光影"
        3, 4, 5 -> "春日微光"
        6, 7, 8 -> "盛夏日光"
        else -> "秋日暖光"
    }
    return "NO.$count · $season"
}

@Composable
private fun RecipeListTab(c: AppController, listState: LazyListState) {
    val p = Pal
    var filmFilter by remember { mutableStateOf<String?>(null) }
    val q = c.query.trim().lowercase()
    val searched = if (q.isEmpty()) c.recipes else c.recipes.filter {
        it.name.lowercase().contains(q) || it.filmSim.lowercase().contains(q) || it.notes.lowercase().contains(q)
    }
    val shownRecipes = filmFilter?.let { f -> searched.filter { it.filmSim == f } } ?: searched
    // the films used most, as quick filters
    val films = c.recipes.groupingBy { it.filmSim }.eachCount().entries.sortedByDescending { it.value }.take(4).map { it.key }
    val featured = c.recipes.maxByOrNull { it.updatedAt }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset() + 18.dp, bottom = 190.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().drawBehind {
                    drawRect(p.ink, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                }.padding(bottom = 10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    Kicker(issueLine(c.recipes.size))
                    Txt("富士食堂", 34, FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                }
                Box(
                    Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, p.ink, CircleShape)
                        .tap { c.importFromClipboard(manual = true) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt("＋ 貼上匯入", 13, color = p.text, maxLines = 1) }
            }
        }
        if (featured != null && q.isEmpty() && filmFilter == null) {
            item {
                Column(
                    Modifier
                        .padding(top = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .tap { c.openDetail(featured.id) },
                ) {
                    RecipeCover(c, featured, Modifier.fillMaxWidth().height(150.dp), wide = true)
                    Column(Modifier.fillMaxWidth().background(p.ink).padding(16.dp)) {
                        Kicker("本期主打 · ${featured.filmSim.uppercase()}", color = p.onAccent.copy(alpha = 0.7f))
                        Txt(featured.name.ifEmpty { "未命名" }, 24, FontWeight.Medium, p.onAccent, Modifier.padding(top = 2.dp), maxLines = 1)
                        if (featured.notes.isNotBlank()) {
                            Txt(featured.notes, 13, color = p.onAccent.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp), maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.Bottom) {
                Txt("全部食譜", 22, FontWeight.Medium, modifier = Modifier.weight(1f))
                Txt("${shownRecipes.size} 道", 12, color = p.sub)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).drawBehind {
                    drawRect(p.line, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphView(Glyph.Search, p.sub, 18.dp)
                Box(Modifier.width(4.dp))
                Field(c.query, { c.query = it }, "搜尋名稱或底片模擬", Modifier.weight(1f), minHeight = 44.dp, transparent = true)
            }
        }
        if (films.size > 1) {
            item {
                LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Chip("全部", filmFilter == null, { filmFilter = null }) }
                    items(films) { f -> Chip(shortFilm(f), filmFilter == f, { filmFilter = if (filmFilter == f) null else f }) }
                }
            }
        }
        if (shownRecipes.isEmpty()) {
            item {
                Txt(
                    if (c.recipes.isEmpty()) "還沒有食譜。按右下角的 + 新增，或複製一段食譜文字後按「貼上匯入」。" else "找不到符合的食譜",
                    15, color = p.sub, modifier = Modifier.padding(top = 32.dp),
                )
            }
        }
        itemsIndexed(shownRecipes, key = { _, r -> r.id }) { index, recipe ->
            RecipeCard(c, recipe, Modifier.animateItem().appear(recipe.id, index))
        }
    }
}

/** "ETERNA / Cinema" → "ETERNA", for chips and small labels. */
fun shortFilm(f: String): String = f.substringBefore(" / ").trim()

@Composable
private fun RecipeCard(c: AppController, r: Recipe, modifier: Modifier = Modifier) {
    val p = Pal
    val slot = c.slotInfos.firstOrNull { it.name.isNotBlank() && it.name == r.name }?.slot
    Row(
        modifier
            .fillMaxWidth()
            .tap { c.openDetail(r.id) }
            .drawBehind {
                drawRect(p.line, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecipeCover(c, r, Modifier.width(56.dp).height(70.dp).clip(RoundedCornerShape(3.dp)), wide = false, maxSide = 240)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(r.name.ifEmpty { "未命名" }, 18, FontWeight.Medium, maxLines = 1, serif = true)
            Txt(listOf(shortFilm(r.filmSim), wbShort(r), r.dr).joinToString(" · "), 12, color = p.sub, maxLines = 1)
        }
        if (slot != null) {
            Box(Modifier.clip(CircleShape).border(1.dp, p.line, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Txt("C$slot", 11, color = p.sub)
            }
        }
    }
}

fun wbShort(r: Recipe): String = if (r.wb == "色溫") "${r.kelvin}K" else r.wb

// ---------------- detail ----------------

@Composable
fun DetailScreen(c: AppController, id: String) {
    val r = c.recipes.firstOrNull { it.id == id } ?: return
    val p = Pal
    var askDelete by remember { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    GlassScreen(
        bars = { backdrop ->
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = topInset() + 8.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(Glyph.Back, backdrop, { c.back() })
                Box(Modifier.weight(1f))
                GlassCircleButton(Glyph.Trash, backdrop, { askDelete = true }, danger = true)
                GlassCircleButton(Glyph.Edit, backdrop, { c.startEdit(r.id) })
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(p.bg)
                    .drawBehind { drawRect(p.line, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }
                    .navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BigAction("寫入相機", backdrop, onClick = { c.camRecipeId = r.id; c.stack.clear(); c.tab = Tab.Camera })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("用這個烘焙", { c.bake.chooseRecipe(r.id); c.stack.clear(); c.tab = Tab.Bake }, Modifier.weight(1f))
                    SoftButton("複製文字", {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(com.enweilo.fujirecipes.data.RecipeText.format(r)))
                        c.ignoreClipboardOnce()
                        c.showToast("已複製，貼給別人就能匯入")
                    }, Modifier.weight(1f))
                }
            }
            ConfirmDialog(askDelete, "刪除「${r.name}」？", "這道食譜和它的照片會從手機移除，無法復原。", "刪除", danger = true,
                onConfirm = { c.deleteRecipe(r.id) }, onDismiss = { askDelete = false })
        },
        content = {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 170.dp),
            ) {
                item {
                    Column {
                        RecipeCover(c, r, Modifier.fillMaxWidth().height(topInset() + 260.dp), wide = true, maxSide = 1400)
                        Column(Modifier.fillMaxWidth().background(p.ink).padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Kicker(listOf(r.filmSim.uppercase(), r.dr).joinToString(" · "), color = p.onAccent.copy(alpha = 0.7f))
                            Txt(r.name.ifEmpty { "未命名" }, 32, FontWeight.Bold, p.onAccent, Modifier.padding(top = 4.dp))
                        }
                    }
                }
                if (r.notes.isNotBlank()) {
                    item {
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(p.ink))
                            Txt(r.notes, 18, color = p.text, serif = true, modifier = Modifier.padding(vertical = 14.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(p.ink))
                        }
                    }
                }
                if (r.photos.size > 1) {
                    item {
                        LazyRow(
                            Modifier.padding(top = 18.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(r.photos.drop(1)) { photo ->
                                PhotoImage(c, photo, 900, Modifier.height(200.dp).width(160.dp).clip(RoundedCornerShape(3.dp)))
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        SectionLabel("影像參數")
                        val cells = listOf(
                            "底片模擬" to shortFilm(r.filmSim), "動態範圍" to r.dr,
                            "高光" to r.highlight, "暗部" to r.shadow,
                            "色彩" to r.color, "銳利度" to r.sharpness,
                            "清晰度" to r.clarity, "降噪" to r.nr,
                            "顆粒" to r.grain, "色彩效果" to r.colorChrome,
                            "效果藍" to r.colorChromeBlue, "ISO" to r.iso.ifBlank { "—" },
                        ) + (if (r.ev.isNotBlank()) listOf("曝光建議" to r.ev, "" to "") else emptyList())
                        Column(Modifier.fillMaxWidth().drawBehind { drawRect(p.ink, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }) {
                            cells.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    pair.forEach { (label, value) -> ParamCell(label, value, Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        SectionLabel("白平衡")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            ShiftGrid(r.shiftR, r.shiftB)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Txt(wbShort(r), 28, FontWeight.Medium)
                                Txt("偏移 R ${r.shiftR}　B ${r.shiftB}", 14, color = p.text)
                                Txt(
                                    if (r.wb == "色溫") "固定色溫，保留現場光的顏色" else "白平衡交給相機，偏移決定整體色調",
                                    12, color = p.sub,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun ParamCell(label: String, value: String, modifier: Modifier) {
    val p = Pal
    if (label.isEmpty()) {
        Box(modifier)
        return
    }
    Row(
        modifier
            .drawBehind {
                drawRect(p.line, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            }
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, 13, color = p.sub, modifier = Modifier.weight(1f), maxLines = 1)
        Txt(value.replace("-", "−"), 15, color = p.text, maxLines = 1, serif = true)
    }
}

/** The R/B shift as a dot on a small four-colour square (R to the right, B up). */
@Composable
fun ShiftGrid(shiftR: String, shiftB: String, size: androidx.compose.ui.unit.Dp = 120.dp) {
    val p = Pal
    val r = (shiftR.replace("+", "").toFloatOrNull() ?: 0f).coerceIn(-9f, 9f)
    val b = (shiftB.replace("+", "").toFloatOrNull() ?: 0f).coerceIn(-9f, 9f)
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val tints = if (p.dark) listOf(0xFF1F2A33, 0xFF2E2430, 0xFF25301F, 0xFF33291C) else listOf(0xFFE7EEF0, 0xFFEFE3EC, 0xFFE8EDDD, 0xFFF3E6D2)
        drawRect(Color(tints[0]), size = androidx.compose.ui.geometry.Size(w / 2, h / 2))
        drawRect(Color(tints[1]), topLeft = androidx.compose.ui.geometry.Offset(w / 2, 0f), size = androidx.compose.ui.geometry.Size(w / 2, h / 2))
        drawRect(Color(tints[2]), topLeft = androidx.compose.ui.geometry.Offset(0f, h / 2), size = androidx.compose.ui.geometry.Size(w / 2, h / 2))
        drawRect(Color(tints[3]), topLeft = androidx.compose.ui.geometry.Offset(w / 2, h / 2), size = androidx.compose.ui.geometry.Size(w / 2, h / 2))
        val stroke = 1.dp.toPx()
        drawRect(p.ink, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawLine(p.ink, androidx.compose.ui.geometry.Offset(w / 2, 0f), androidx.compose.ui.geometry.Offset(w / 2, h), stroke)
        drawLine(p.ink, androidx.compose.ui.geometry.Offset(0f, h / 2), androidx.compose.ui.geometry.Offset(w, h / 2), stroke)
        val cx = w / 2 + (r / 9f) * (w / 2 - 8.dp.toPx())
        val cy = h / 2 - (b / 9f) * (h / 2 - 8.dp.toPx())
        drawCircle(Color(0xFFB3261E), radius = 5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(cx, cy))
    }
}


// ---------------- paste import ----------------

/** "從剪貼簿偵測到 2 道新食譜": tick the ones to keep. */
@Composable
private fun BoxScope.ImportSheet(c: AppController) {
    val p = Pal
    val pending = c.pendingImport
    var last by remember { mutableStateOf(pending) }
    if (pending != null) last = pending
    val visible = pending != null
    val none = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scrim by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, tween(220), label = "impScrim")
    if (scrim > 0.001f) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f * scrim))
                .clickable(interactionSource = none, indication = null, enabled = visible) { c.dismissImport() },
        )
    }
    androidx.compose.animation.AnimatedVisibility(
        visible,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 380f)) { it },
        exit = androidx.compose.animation.slideOutVertically(tween(200)) { it },
    ) {
        val imp = last ?: return@AnimatedVisibility
        var chosen by remember(imp) { mutableStateOf(imp.recipes.indices.toSet()) }
        val existing = c.recipes.map { it.name.lowercase() }.toSet()
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(p.sheet)
                .clickable(interactionSource = none, indication = null) {}
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(p.line))
            Column {
                Kicker("從${imp.source}偵測到")
                Txt("${imp.recipes.size} 道食譜", 26, FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())
                    .drawBehind { drawRect(p.ink, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) },
            ) {
                imp.recipes.forEachIndexed { i, r ->
                    val on = i in chosen
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap { chosen = if (on) chosen - i else chosen + i }
                            .drawBehind {
                                drawRect(p.line, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(3.dp))
                                .then(if (on) Modifier.background(p.accent) else Modifier.border(1.5.dp, p.sub, RoundedCornerShape(3.dp))),
                            contentAlignment = Alignment.Center,
                        ) { if (on) GlyphView(Glyph.Check, p.onAccent, 16.dp) }
                        CoverStack(r, Modifier.width(48.dp).height(60.dp).clip(RoundedCornerShape(3.dp)))
                        Column(Modifier.weight(1f)) {
                            Txt(r.name.ifEmpty { "未命名" }, 17, FontWeight.Medium, maxLines = 1, serif = true)
                            Txt(
                                listOf(shortFilm(r.filmSim), wbShort(r), "暗部 ${r.shadow}").joinToString(" · "),
                                12, color = p.sub, maxLines = 1,
                            )
                        }
                        if (r.name.lowercase() in existing) {
                            Box(Modifier.clip(CircleShape).border(1.dp, p.line, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Txt("會更新", 11, color = p.sub)
                            }
                        }
                    }
                }
            }
            Txt("封面色塊會依食譜的白平衡和底片模擬自動產生，之後加上照片就會改用照片。", 12, color = p.sub,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(p.field).padding(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("取消", { c.dismissImport() }, Modifier.weight(1f))
                InkButton(
                    if (chosen.isEmpty()) "匯入" else "匯入 ${chosen.size} 道",
                    { c.confirmImport(imp.recipes.filterIndexed { i, _ -> i in chosen }) },
                    Modifier.weight(2f), enabled = chosen.isNotEmpty(),
                )
            }
        }
    }
}
