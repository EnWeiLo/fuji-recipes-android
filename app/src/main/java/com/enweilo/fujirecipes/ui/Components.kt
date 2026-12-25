package com.enweilo.fujirecipes.ui

import androidx.compose.animation.core.animateFloat
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enweilo.fujirecipes.AppController
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------- basics ----------------

@Composable
fun Txt(
    text: String,
    size: Int = 16,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Pal.text,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Unspecified,
    serif: Boolean = size >= 22,
    tracking: Float = 0f,
) {
    BasicText(
        text,
        modifier,
        style = TextStyle(
            color = color, fontSize = size.sp, fontWeight = weight, textAlign = align,
            fontFamily = if (serif) Serif else null,
            letterSpacing = if (tracking != 0f) tracking.sp
            else if (serif) androidx.compose.ui.unit.TextUnit.Unspecified
            else if (size <= 12) 0.2.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun topInset(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun bottomInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * A screen: soft coloured background and the scrolling content live in one layer that the glass
 * controls (drawn afterwards, on top) bend and blur.
 */
@Composable
fun GlassScreen(
    bars: @Composable BoxScope.(Backdrop) -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val p = Pal
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(p.bg),
            content = content,
        )
        bars(backdrop)
    }
}

// ---------------- buttons ----------------

@Composable
fun GlassCircleButton(
    glyph: Glyph,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accent: Boolean = false,
    danger: Boolean = false,
) {
    val p = Pal
    Box(
        modifier
            .size(size)
            .glass(backdrop, tint = if (accent) p.accent else Color.Unspecified)
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphView(glyph, if (accent) p.onAccent else if (danger) p.danger else p.text, 22.dp)
    }
}

@Composable
fun GlassTextButton(
    text: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    sidePadding: Dp = 20.dp,
) {
    val p = Pal
    Box(
        modifier
            .height(height)
            .glass(backdrop, tint = if (accent) p.accent else Color.Unspecified)
            .tap(enabled, onClick)
            .padding(horizontal = sidePadding),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 16, FontWeight.Medium, if (accent) p.onAccent else p.text, maxLines = 1)
    }
}

/** Big full-width action button (glass, tinted with the accent colour). */
@Composable
fun BigAction(text: String, backdrop: Backdrop, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = Pal
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(p.accent)
            .tap(enabled, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 16, FontWeight.Medium, p.onAccent, maxLines = 1)
    }
}

/** Quiet button on a plain surface. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false) {
    val p = Pal
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, if (danger) p.danger else p.ink, RoundedCornerShape(4.dp))
            .tap(enabled, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 16, FontWeight.Medium, if (danger) p.danger else p.text, maxLines = 1)
    }
}

// ---------------- surfaces ----------------

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = Pal
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(p.ink, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                drawRect(
                    p.line,
                    topLeft = Offset(0f, size.height - 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()),
                )
            },
        content = content,
    )
}

@Composable
fun SectionLabel(text: String) {
    Txt(text, 11, FontWeight.Medium, Pal.sub, Modifier.padding(start = 2.dp, top = 26.dp, bottom = 8.dp), tracking = 2f)
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Pal.line))
}

/** One line in a panel: label on the left, value on the right, optional tiny meter. */
@Composable
fun ValueRow(label: String, value: String, meter: Float? = null) {
    val p = Pal
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, 15, color = p.sub, modifier = Modifier.weight(1f))
        if (meter != null) {
            Meter(meter)
            Box(Modifier.width(12.dp))
        }
        Txt(value, 17, FontWeight.Medium, p.text, maxLines = 1, serif = true)
    }
}

@Composable
fun PickRow(label: String, value: String, onClick: () -> Unit) {
    val p = Pal
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).tap(onClick = onClick).padding(horizontal = 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, 15, color = p.sub, modifier = Modifier.weight(1f))
        Txt(value, 17, FontWeight.Medium, p.text, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp), serif = true)
        GlyphView(Glyph.Chevron, p.sub, 16.dp)
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    number: Boolean = false,
    minHeight: Dp = 48.dp,
    size: Int = 16,
    transparent: Boolean = false,
) {
    val p = Pal
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        textStyle = TextStyle(color = p.text, fontSize = size.sp),
        cursorBrush = SolidColor(p.accent),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (transparent) Color.Transparent else p.field)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) Txt(placeholder, size, color = p.sub.copy(alpha = 0.7f))
                inner()
            }
        },
    )
}

@Composable
fun Tag(text: String) {
    val p = Pal
    Box(Modifier.clip(CircleShape).border(1.dp, p.line, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Txt(text, 12, FontWeight.Medium, p.sub, maxLines = 1)
    }
}

// ---------------- photos ----------------

@Composable
fun PhotoImage(controller: AppController, id: String, maxSide: Int, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, id, maxSide) {
        value = withContext(Dispatchers.IO) { controller.store.loadBitmap(id, maxSide) }
    }
    val b = bitmap
    if (b != null) {
        Image(b.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Pal.field))
    }
}

// ---------------- overlays ----------------

class SheetSpec(val title: String, val options: List<String>, val selected: Int, val onPick: (Int) -> Unit)

/** Bottom sheet made of glass with a list of choices. Slides up, and slides back down when closed. */
@Composable
fun BoxScope.PickerSheet(spec: SheetSpec?, backdrop: Backdrop, onDismiss: () -> Unit) {
    val p = Pal
    val none = remember { MutableInteractionSource() }
    var last by remember { mutableStateOf(spec) }
    if (spec != null) last = spec
    val visible = spec != null
    val scrim by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, androidx.compose.animation.core.tween(240), label = "scrim")
    if (scrim > 0.001f) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (if (p.dark) 0.5f else 0.28f) * scrim))
                .clickable(interactionSource = none, indication = null, enabled = visible, onClick = onDismiss),
        )
    }
    androidx.compose.animation.AnimatedVisibility(
        visible,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 380f)) { it } +
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)),
        exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(220)) { it } +
            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
    ) {
        val s = last ?: return@AnimatedVisibility
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = (s.selected - 3).coerceAtLeast(0))
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .fillMaxWidth()
                .glass(backdrop, radius = 10.dp, fill = p.sheet)
                .clickable(interactionSource = none, indication = null, onClick = {}),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                    .width(36.dp).height(4.dp).clip(CircleShape).background(p.sub.copy(alpha = 0.35f)),
            )
            Txt(s.title, 22, FontWeight.SemiBold, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 8.dp, end = 24.dp))
            LazyColumn(Modifier.heightIn(max = 400.dp), state = listState, contentPadding = PaddingValues(bottom = 12.dp)) {
                itemsIndexed(s.options) { index, label ->
                    val chosen = index == s.selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .tap { s.onPick(index); onDismiss() }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(label, 17, if (chosen) FontWeight.Medium else FontWeight.Normal, p.text, Modifier.weight(1f), serif = chosen)
                        if (chosen) GlyphView(Glyph.Check, p.accent, 20.dp)
                    }
                }
            }
        }
    }
}

/** Centered question with two buttons. Fades in with a small pop. */
@Composable
fun BoxScope.ConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    confirmText: String,
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = Pal
    val none = remember { MutableInteractionSource() }
    val scrim by androidx.compose.animation.core.animateFloatAsState(if (show) 1f else 0f, androidx.compose.animation.core.tween(200), label = "dlgScrim")
    if (scrim <= 0.001f) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f * scrim))
            .clickable(interactionSource = none, indication = null, enabled = show, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(32.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = scrim
                    val k = 0.9f + 0.1f * scrim
                    scaleX = k
                    scaleY = k
                }
                .clip(RoundedCornerShape(6.dp))
                .background(p.sheet)
                .clickable(interactionSource = none, indication = null, onClick = {})
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Txt(title, 22, FontWeight.SemiBold)
            Txt(message, 15, color = p.sub)
            Box(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("取消", onDismiss, Modifier.weight(1f))
                if (danger) SoftButton(confirmText, { onConfirm(); onDismiss() }, Modifier.weight(1f), danger = true)
                else InkButton(confirmText, { onConfirm(); onDismiss() }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun BoxScope.ToastPill(text: String) {
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = topInset() + 12.dp)
            .clip(CircleShape)
            .background(Pal.ink)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Txt(text, 15, FontWeight.Medium, Pal.onAccent)
    }
}

/** Solid black (in dark mode: paper-white) button, the main action of a section. */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 48.dp) {
    val p = Pal
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(p.accent)
            .tap(enabled, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 16, FontWeight.Medium, p.onAccent, maxLines = 1)
    }
}

/** Small round choice, filled when chosen (filters, recipe pick, print style). */
@Composable
fun Chip(text: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Pal
    Box(
        modifier
            .height(34.dp)
            .clip(CircleShape)
            .then(if (chosen) Modifier.background(p.accent) else Modifier.border(1.dp, p.line, CircleShape))
            .tap(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 13, if (chosen) FontWeight.Medium else FontWeight.Normal, if (chosen) p.onAccent else p.text, maxLines = 1)
    }
}

/** Ink switch. */
@Composable
fun InkSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val p = Pal
    val x by androidx.compose.animation.core.animateDpAsState(if (on) 23.dp else 3.dp, label = "sw")
    Box(
        Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(if (on) p.accent else p.line)
            .tap { onChange(!on) },
    ) {
        Box(
            Modifier
                .padding(start = x, top = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (on) p.onAccent else p.bg),
        )
    }
}

/** Small letter-spaced caption above a title, e.g. "NO.12 · 冬日光影". */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = Pal.sub) {
    Txt(text, 11, FontWeight.Normal, color, modifier, maxLines = 1, tracking = 2f)
}

/** Page header: small caption, big serif title, a line of explanation, an ink rule underneath. */
@Composable
fun Masthead(kicker: String, title: String, subtitle: String = "", modifier: Modifier = Modifier) {
    val p = Pal
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(p.ink, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            }
            .padding(bottom = 12.dp),
    ) {
        Kicker(kicker)
        Txt(title, 34, FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        if (subtitle.isNotEmpty()) Txt(subtitle, 14, color = p.sub, modifier = Modifier.padding(top = 4.dp))
    }
}
