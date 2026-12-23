@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cn.benji.checklist

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

// Compact vector paths from the approved prototype. No icon fonts or downloaded assets.
private enum class Glyph(val path: String) {
    Search("M18 10.5a7.5 7.5 0 1 1-15 0 7.5 7.5 0 1 1 15 0M16 16l5 5"),
    Lists("M7 3h10q3 0 3 3v12q0 3-3 3H7q-3 0-3-3V6q0-3 3-3ZM8 8h8m-8 4h8m-8 4h4"),
    Settings("M9.6 2.5h4.8l.6 2.3 2.1 1.3 2.3-.7 2.4 4.1-1.8 1.6v2l1.8 1.6-2.4 4.1-2.3-.7-2.1 1.2-.6 2.2H9.6L9 19.3l-2.1-1.2-2.3.7-2.4-4.1L4 13v-2L2.2 9.5l2.4-4.1 2.3.7L9 4.8ZM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0"),
    Check("M4 12l5 5L20 6"),
    Close("M6 6l12 12M6 18 18 6"),
    Add("M12 4v16M4 12h16"),
    Arrow("M6 18 18 6m-11 0h11v11"),
    Next("M9 6l6 6-6 6"),
    Bike("M9 16a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM23 16a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM5 16l4-8 4 8H5m7 0 4-8H9L8 6H6m13 10L15 5h3"),
    Bag("M4 7h16l1 14H3ZM8 10V6a4 4 0 0 1 8 0v4"),
    Tent("M3 20 14 3m-4 0 11 17H3m5 0 4-7 4 7"),
    Camera("M2 9q0-2 2-2h3l2-3h6l2 3h3q2 0 2 2v9q0 2-2 2H4q-2 0-2-2ZM16 13a4 4 0 1 1-8 0 4 4 0 1 1 8 0"),
    Case("M6 6h12q3 0 3 3v8q0 3-3 3H6q-3 0-3-3V9q0-3 3-3ZM9 6V3h6v3m-8 0v14M17 6v14"),
    Plant("M12 21v-6C2 15 3 6 3 6c9 0 9 7 9 7 0-10 9-10 9-10s1 11-9 11"),
    Moon("M20.7 14A9 9 0 0 1 10 3.3 9 9 0 1 0 20.7 14Z"),
    Sun("M16.6 12a4.6 4.6 0 1 1-9.2 0 4.6 4.6 0 1 1 9.2 0M12 1.4v2.2m0 16.8v2.2M1.4 12h2.2m16.8 0h2.2M4.5 4.5 6 6m12 12 1.5 1.5m0-15L18 6M6 18l-1.5 1.5"),
    System("M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM12 3v18"),
    History("M3 4v5h5M3.6 9a8.6 8.6 0 1 1 .4 7M12 7v5l3 2"),
    Trash("M3 6h18M9 6V3h6v3M5 6l1 14q0 1 2 1h8q2 0 2-1l1-14m-9 4v7m4-7v7"),
    Summary("M3 5h18M3 10h12m-12 5h18M3 20h9"),
    Item("M7 3h10q4 0 4 4v10q0 4-4 4H7q-4 0-4-4V7q0-4 4-4ZM7.5 12l3 3 6-6"),
    Restore("M4 4v6h6M4 10a8.4 8.4 0 1 1 2 8"),
    Tint("M3 7h4m5 0h9M3 17h9m5 0h4M12 7a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0M17 17a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0");

    val outline by lazy { PathParser().parsePathString(path).toPath() }
}

@Composable
private fun Mark(glyph: Glyph, color: Color, side: Int = 20) {
    Canvas(Modifier.size(side.dp)) {
        scale(size.width / 24f, Offset.Zero) {
            drawPath(glyph.outline, color, style = Stroke(
                if (glyph == Glyph.Check) 2.7f else 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round
            ))
            if (glyph == Glyph.System) drawArc(color, 90f, 180f, true, Offset(3f, 3f), Size(18f, 18f))
        }
    }
}

private fun glyphFor(icon: String) = when (icon) {
    "bike" -> Glyph.Bike
    "tent" -> Glyph.Tent
    "bag" -> Glyph.Bag
    "camera" -> Glyph.Camera
    "case" -> Glyph.Case
    "plant" -> Glyph.Plant
    else -> Glyph.Lists
}

private fun Modifier.stripes(): Modifier = drawBehind {
    val step = 12.dp.toPx()
    var x = size.width
    while (x > size.width * .31f) {
        val fade = ((x / size.width - .31f) / .69f).coerceIn(0f, 1f)
        drawLine(
            Brush.verticalGradient(listOf(Color.White.copy(.14f * fade), Color.Transparent)),
            Offset(x, 0f), Offset(x - size.height * .46f, size.height), 3.dp.toPx()
        )
        x -= step
    }
}

private val highlightWeight = FontWeight.Bold

@Composable
private fun IconKey(icon: Glyph, label: String, color: Color, modifier: Modifier = Modifier,
                    side: Int = 20, onClick: () -> Unit) {
    Box(modifier.semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) { Mark(icon, color, side) }
}

@Composable
fun HomeUi(
    notes: List<Note>, prefs: Prefs, searches: List<String>, recent: List<Long>,
    onPrefs: (Prefs) -> Unit, onSearches: (List<String>) -> Unit, onRecent: (List<Long>) -> Unit,
    onOpen: (Long, Int, Int) -> Unit, onNew: () -> Unit,
    onBackup: () -> Unit, onRestore: () -> Unit
) {
    val pager = rememberPagerState(initialPage = 1) { 3 }
    val focus = LocalFocusManager.current
    val s = LocalStyle.current
    var input by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var section by rememberSaveable { mutableIntStateOf(0) }
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo: (String, () -> Unit) -> Unit = { message, restore ->
        messages.currentSnackbarData?.dismiss()
        scope.launch {
            val result = messages.showSnackbar(message, "撤销", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) restore()
        }
    }
    LaunchedEffect(pager.currentPage) {
        focus.clearFocus()
        messages.currentSnackbarData?.dismiss()
    }
    val sorted = remember(notes, prefs.sort) {
        when (prefs.sort) {
            1 -> notes.sortedByDescending { it.created }
            2 -> {
                val order = java.text.Collator.getInstance(Locale.CHINA)
                notes.sortedWith { a, b -> order.compare(a.title, b.title) }
            }
            else -> notes.sortedByDescending { it.updated }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(s.bg)) {
        val margin = if (maxWidth < 352.dp) 10.dp else 15.dp
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                HorizontalPager(
                    state = pager, modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) { index ->
                    Column(Modifier.fillMaxSize().padding(horizontal = margin)) {
                        Spacer(Modifier.height(11.dp))
                        when (index) {
                            0 -> SearchPage(
                                sorted, prefs, input, { input = it }, searches, recent,
                                onSearches, onRecent, onOpen, undo
                            )
                            1 -> NoteGrid(sorted, filter, { filter = it }, onOpen, onNew,
                                { onPrefs(prefs.copy(mode = if (s.dark) 1 else 2)) })
                            2 -> PreferencePage(
                                sorted.firstOrNull(), prefs, onPrefs, section, { section = it },
                                onOpen, onBackup, onRestore, undo
                            )
                        }
                    }
                }
                SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
            BottomSlider(pager, margin, prefs.labels)
        }
    }
}

@Composable
private fun BottomSlider(pager: PagerState, margin: Dp, labels: Boolean) {
    val s = LocalStyle.current
    val scope = rememberCoroutineScope()
    val icons = listOf(Glyph.Search, Glyph.Lists, Glyph.Settings)
    val names = listOf("搜索", "便签", "设置")
    val density = LocalDensity.current
    val thumbShape = RoundedCornerShape((s.radius + 7.dp).coerceAtMost(26.dp))
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = margin, vertical = 8.dp)
        .heightIn(min = 62.dp)
        .clip(RoundedCornerShape((s.radius + 11.dp).coerceAtMost(31.dp)))
        .background(s.band).padding(5.dp)) {
        val cell = maxWidth / 3
        val cellPx = with(density) { cell.toPx() }
        val drag = rememberDraggableState { offset ->
            // Map a drag across one icon's width onto one full page of the pager.
            pager.dispatchRawDelta(offset * pager.layoutInfo.pageSize / cellPx.coerceAtLeast(1f))
        }
        Box(Modifier.fillMaxWidth().height(52.dp).draggable(
            state = drag, orientation = Orientation.Horizontal,
            onDragStopped = { velocity ->
                val x = pager.currentPage + pager.currentPageOffsetFraction
                val target = (x + (velocity / cellPx.coerceAtLeast(1f) * .12f)
                    .coerceIn(-.4f, .4f)).roundToInt().coerceIn(0, 2)
                pager.animateScrollToPage(target)
            }
        )) {
            Box(Modifier.offset {
                val x = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 2f)
                IntOffset((x * cellPx).roundToInt(), 0)
            }.width(cell).fillMaxHeight().clip(thumbShape).background(Color(0xfffafafa)))
            Row(Modifier.fillMaxSize()) {
                names.forEachIndexed { i, name ->
                    val active = pager.currentPage == i
                    val color = if (active) Color(0xff101010) else Color(0xffdddddd)
                    Row(
                        Modifier.weight(1f).fillMaxHeight().clip(thumbShape)
                            .semantics { selected = active; if (!labels) contentDescription = name }
                            .clickable(role = Role.Tab) { scope.launch { pager.animateScrollToPage(i) } },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Mark(icons[i], color)
                        if (labels) Text(name, Modifier.padding(start = 5.dp), color, 13.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnderlineTab(
    label: String, active: Boolean, modifier: Modifier = Modifier,
    number: Int? = null, onClick: () -> Unit
) {
    val s = LocalStyle.current
    val color = if (active) s.ink else s.sub
    Row(
        modifier.heightIn(min = 44.dp).semantics { selected = active }
            .clickable(role = Role.Tab, onClick = onClick)
            .drawBehind {
                if (active) {
                    val h = 3.dp.toPx()
                    drawRect(s.accent, Offset(0f, size.height - h), Size(size.width, h))
                }
            },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Text(label, color = color, fontSize = if (number == null) s.size else 14.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        if (number != null) Text("$number", Modifier.padding(start = 4.dp), color, 12.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ColumnScope.NoteGrid(
    notes: List<Note>, filter: Int, choose: (Int) -> Unit,
    open: (Long, Int, Int) -> Unit, create: () -> Unit, night: () -> Unit
) {
    val s = LocalStyle.current
    val doneCount = notes.count { it.finished }
    val counts = listOf(notes.size, notes.size - doneCount, doneCount)
    val displayed = when (filter) {
        1 -> notes.filterNot { it.finished }
        2 -> notes.filter { it.finished }
        else -> notes
    }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 334.dp || fontScale > 1.09f || notes.size >= 100
        val stack = maxWidth < 285.dp || fontScale > 1.36f
        val tabs: @Composable () -> Unit = {
            Row(Modifier.widthIn(max = if (compact) 248.dp else 205.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("全部", "进行中", "已完成").forEachIndexed { i, label ->
                    UnderlineTab(label, filter == i, number = counts[i]) { choose(i) }
                }
            }
        }
        val buttons: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconKey(if (s.dark) Glyph.Sun else Glyph.Moon,
                    if (s.dark) "切换到浅色模式" else "切换到暗色模式", s.ink,
                    Modifier.size(44.dp).clip(RoundedCornerShape(s.radius + 5.dp)).background(s.tile),
                    onClick = night)
                Row(Modifier.height(44.dp).widthIn(min = 44.dp)
                    .clip(RoundedCornerShape(s.radius + 4.dp)).background(s.accent)
                    .semantics { contentDescription = "新建便签" }
                    .clickable(role = Role.Button, onClick = create)
                    .padding(horizontal = if (compact) 10.dp else 12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Mark(Glyph.Add, s.onAccent, if (compact) 23 else 19)
                    if (!compact) Text("新建", Modifier.padding(start = 4.dp), s.onAccent,
                        14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (stack) Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { buttons() }
            tabs()
        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 9.dp)) { tabs() }
            buttons()
        }
    }
    Spacer(Modifier.height(14.dp))
    if (displayed.isEmpty()) {
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Mark(Glyph.Lists, s.sub, 36)
            Spacer(Modifier.height(12.dp))
            Text(if (notes.isEmpty()) "还没有便签" else if (filter == 1) "全部完成" else "还没有已完成的便签",
                color = s.sub, fontSize = s.size)
            if (notes.isEmpty()) TextButton(onClick = create) { Text("创建第一张便签", color = s.accent) }
        }
    } else BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val h = ((maxHeight - 28.dp) / 3).coerceIn(150.dp, 190.dp)
        key(filter) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(displayed, key = { it.id }) { note ->
                    TaskCard(note, note.id == notes.firstOrNull()?.id,
                        Modifier.fillMaxWidth().heightIn(min = h)) { open(note.id, -1, -1) }
                }
            }
        }
    }
}

@Composable
private fun Dial(done: Int, total: Int, color: Color, width: Dp = 42.dp) {
    Box(Modifier.size(width), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val thick = size.minDimension * .124f
            val radius = (size.minDimension - thick) / 2f
            drawCircle(color.copy(alpha = .17f), radius = radius, style = Stroke(thick))
            if (done > 0 && total > 0) drawArc(
                color, -90f, 360f * done / total, useCenter = false,
                topLeft = Offset(thick / 2, thick / 2),
                size = Size(2 * radius, 2 * radius), style = Stroke(thick, cap = StrokeCap.Round)
            )
        }
        if (done == total && total != 0) Mark(Glyph.Check, color, 21)
    }
}

private fun Modifier.featured(s: Style, invert: Boolean): Modifier =
    if (invert) background(Brush.linearGradient(listOf(s.feature, s.featureEnd))).stripes()
    else background(s.tile)

@Composable
private fun TaskCard(note: Note, featured: Boolean, modifier: Modifier, open: () -> Unit) {
    val s = LocalStyle.current
    val ink = if (featured) Color.White else s.ink
    val muted = if (featured) Color(0xffd2d2d2) else s.sub
    val ratio = if (featured) s.featureInk else s.accent
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.clip(RoundedCornerShape(s.radius)).featured(s, featured)
        .clickable(role = Role.Button, onClick = open)) {
        val small = maxWidth < 158.dp || scale > 1.15f
        val inset = if (small) 10.dp else 13.dp
        val stack = maxWidth < 144.dp || scale > 1.18f || s.family == FontFamily.Monospace
        val largeNumber = note.total > 99 || note.done > 99 || scale > 1.18f
        val cap = maxWidth
        Column(
            Modifier.fillMaxWidth().heightIn(min = minHeight).padding(horizontal = inset, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Mark(glyphFor(note.icon), ink, 23)
                Mark(Glyph.Arrow, ink, 18)
            }
            Text(note.title, Modifier.padding(vertical = 4.dp), ink, s.size, maxLines = 2,
                overflow = TextOverflow.Ellipsis, fontWeight = highlightWeight, fontFamily = s.family,
                lineHeight = s.size * 1.28f)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(note.done.toString(), color = ink,
                        fontSize = (if (largeNumber) 20 else if (small) 28 else 33).sp,
                        fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(" / " + note.total, Modifier.align(Alignment.Bottom).padding(bottom = 4.dp), muted,
                        (if (largeNumber) 12 else 14).sp, fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (cap >= 130.dp || !largeNumber) Dial(note.done, note.total, ratio,
                    if (small || largeNumber) 34.dp else 42.dp)
            }
            val created = "创建 " + dateText(note.created)
            val edited = "编辑 " + dateText(note.updated)
            if (stack) Text(created + "\n" + edited, Modifier.padding(top = 4.dp), muted, 11.sp,
                lineHeight = 16.sp, fontFamily = FontFamily.SansSerif)
            else Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(created, color = muted, fontSize = 11.sp, maxLines = 1, fontFamily = FontFamily.SansSerif)
                Text(edited, color = muted, fontSize = 11.sp, maxLines = 1, fontFamily = FontFamily.SansSerif)
            }
        }
    }
}

private data class SearchHit(
    val note: Note,
    val value: String,
    val group: Int = -1,
    val index: Int = -1
)

// Each source is scanned in the same order; completion is never a rank or a filter.
private fun findMatches(notes: List<Note>, term: String): List<List<SearchHit>> {
    val matches = List(3) { mutableListOf<SearchHit>() }
    if (term.isBlank()) return matches
    notes.forEach { n ->
        if (n.title.contains(term, true)) matches[0].add(SearchHit(n, n.title))
        if (n.description.contains(term, true)) matches[1].add(SearchHit(n, n.description))
        n.groups.forEachIndexed { group, section ->
            section.items.forEachIndexed { index, item ->
                if (item.name.contains(term, true)) matches[2].add(SearchHit(n, item.name, group, index))
            }
        }
    }
    return matches
}

@Composable
private fun SearchHeading(title: String, onClear: (() -> Unit)? = null) {
    val s = LocalStyle.current
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), s.ink, (s.size.value - 2f).coerceAtLeast(14f).sp,
            fontWeight = FontWeight.Bold)
        if (onClear != null) Row(
            Modifier.heightIn(min = 44.dp).semantics { contentDescription = "清空$title" }
                .clickable(role = Role.Button, onClick = onClear),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Mark(Glyph.Trash, s.sub, 16)
            Text("清空", color = s.sub, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SearchBlank(title: String) {
    val s = LocalStyle.current
    Box(Modifier.fillMaxWidth().background(s.tile, RoundedCornerShape(s.radius))
        .padding(horizontal = 12.dp, vertical = 18.dp), contentAlignment = Alignment.Center) {
        Text(title, color = s.sub, fontSize = 14.sp)
    }
}

@Composable
private fun ColumnScope.SearchPage(
    notes: List<Note>, prefs: Prefs, text: String, change: (String) -> Unit,
    searches: List<String>, recent: List<Long>, onSearches: (List<String>) -> Unit,
    onRecent: (List<Long>) -> Unit, open: (Long, Int, Int) -> Unit,
    undo: (String, () -> Unit) -> Unit
) {
    val focus = LocalFocusManager.current
    val s = LocalStyle.current
    val term = text.trim()
    val hits = remember(notes, term) { findMatches(notes, term) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val visits = remember(notes, recent) {
        val byId = notes.associateBy { it.id }
        recent.distinct().mapNotNull { byId[it] }.take(4)
    }
    val input: (String) -> Unit = { new ->
        change(new.take(64))
        scope.launch { listState.scrollToItem(0) }
    }
    fun search(key: String = term) {
        focus.clearFocus()
        if (prefs.logSearch && key.isNotBlank()) {
            onSearches((listOf(key) + searches.filterNot { it.equals(key, true) }).take(12))
        }
    }
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp)
                .background(s.tile, RoundedCornerShape(s.radius + 2.dp)).padding(start = 11.dp, end = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Mark(Glyph.Search, s.sub, 20)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = text, onValueChange = input, singleLine = true,
                modifier = Modifier.weight(1f).semantics { contentDescription = "搜索便签" }
                    .padding(vertical = 10.dp),
                textStyle = TextStyle(color = s.ink, fontFamily = s.family, fontSize = s.size),
                cursorBrush = SolidColor(s.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                decorationBox = { field ->
                    Box {
                        if (text.isEmpty()) Text("搜索题目、简介或子项", color = s.sub, fontSize = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        field()
                    }
                }
            )
            if (text.isNotEmpty()) IconKey(Glyph.Close, "清除输入", s.sub, Modifier.size(42.dp), 18) {
                input("")
            }
        }
        Box(
            Modifier.heightIn(min = 48.dp).widthIn(min = 66.dp)
                .clip(RoundedCornerShape(s.radius + 2.dp)).background(s.accent)
                .clickable(role = Role.Button) { search() }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text("搜索", color = s.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    }
    Spacer(Modifier.height(8.dp))
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        state = listState, contentPadding = PaddingValues(bottom = 10.dp)
    ) {
        if (term.isEmpty()) {
            if (prefs.logSearch) {
                item {
                    SearchHeading("搜索历史", if (searches.isEmpty()) null else ({
                        onSearches(emptyList())
                        undo("已清空搜索历史") { onSearches(searches) }
                    }))
                    if (searches.isEmpty()) SearchBlank("暂无搜索记录")
                    else FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        searches.forEach { key ->
                            Row(Modifier.clip(RoundedCornerShape(s.radius)).background(s.tile),
                                verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.widthIn(max = 208.dp).heightIn(min = 42.dp)
                                    .clickable(role = Role.Button) {
                                        input(key)
                                        search(key)
                                    }.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Mark(Glyph.History, s.sub, 15)
                                    Text(key, Modifier.padding(start = 6.dp), s.ink, 14.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                IconKey(Glyph.Close, "删除搜索词$key", s.sub,
                                    Modifier.width(31.dp).height(42.dp), 15) {
                                    onSearches(searches - key)
                                    undo("已删除搜索词") { onSearches(searches) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                }
            }
            if (prefs.logRecent) {
                item {
                    SearchHeading("最近查看", if (visits.isEmpty()) null else ({
                        onRecent(emptyList())
                        undo("已清空最近查看") { onRecent(recent) }
                    }))
                    if (visits.isEmpty()) SearchBlank("暂无浏览记录")
                }
                itemsIndexed(visits.chunked(2)) { _, pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { n ->
                            TaskCard(n, n.id == notes.firstOrNull()?.id,
                                Modifier.weight(1f).heightIn(min = 148.dp)) { open(n.id, -1, -1) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (!prefs.logRecent && !prefs.logSearch) item {
                Spacer(Modifier.height(22.dp))
                SearchBlank("搜索历史和最近查看均已关闭")
            }
        } else {
            val count = hits.sumOf { it.size }
            item {
                Text(if (count > 0) "共找到 $count 处匹配" else "没有匹配的便签，试试更短的关键词",
                    Modifier.padding(vertical = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    s.sub, 13.sp)
            }
            hits.forEachIndexed { section, results ->
                item {
                    Row(Modifier.heightIn(min = 41.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Mark(listOf(Glyph.Lists, Glyph.Summary, Glyph.Item)[section], s.ink, 17)
                        Text(listOf("便签题目", "简介", "子项")[section], color = s.ink, fontSize = 15.sp,
                            fontWeight = FontWeight.Bold)
                        Text(results.size.toString(), color = s.sub, fontSize = 13.sp)
                    }
                    if (results.isEmpty()) Text("无", Modifier.fillMaxWidth()
                        .background(s.tile, RoundedCornerShape(s.radius)).padding(13.dp), s.sub, 14.sp)
                }
                itemsIndexed(results) { i, match ->
                    val top = if (i == 0) s.radius else 0.dp
                    val bottom = if (i == results.lastIndex) s.radius else 0.dp
                    val shape = RoundedCornerShape(top, top, bottom, bottom)
                    FoundRow(term, section, match, Modifier.fillMaxWidth().clip(shape).background(s.tile)
                        .clickable(role = Role.Button) {
                            search()
                            open(match.note.id, match.group, match.index)
                        }.padding(horizontal = 12.dp), i > 0)
                }
            }
        }
    }
}

@Composable
private fun FoundRow(term: String, section: Int, hit: SearchHit, modifier: Modifier, divided: Boolean) {
    val s = LocalStyle.current
    val note = hit.note
    val line = note.groups.getOrNull(hit.group)?.items?.getOrNull(hit.index)
    val amount = line?.amountText ?: note.done.toString()
    val progress = line?.progressText ?: "${note.done}/${note.total}"
    val complete = line?.done ?: note.finished
    val highlight = SpanStyle(background = s.accent.copy(alpha = .15f),
        fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
    val value = buildAnnotatedString {
        append(hit.value)
        if (term.isNotEmpty()) {
            var position = hit.value.indexOf(term, ignoreCase = true)
            while (position >= 0) {
                addStyle(highlight, position, position + term.length)
                position = hit.value.indexOf(term, position + term.length, ignoreCase = true)
            }
        }
    }
    Column(modifier) {
        if (divided) HorizontalDivider(color = s.line)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Give long measurements the full text column instead of squeezing the item name.
            val scale = LocalDensity.current.fontScale
            val compact = maxWidth < 294.dp || scale > 1.2f
            val stacked = progress.length * scale > (if (compact) 6f else 10f) ||
                (compact && !line?.unit.isNullOrBlank())
            val progressLabel: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (complete) Mark(Glyph.Check, s.accent, 15)
                    Text(buildAnnotatedString {
                        append(progress)
                        addStyle(SpanStyle(color = s.ink, fontWeight = FontWeight.Bold,
                            fontSize = if (stacked) 16.sp else 18.sp), 0, amount.length)
                    }, modifier = if (line == null) Modifier else Modifier.semantics {
                        contentDescription = line.spokenProgress
                    }, color = s.sub, fontWeight = FontWeight.SemiBold, fontSize = if (stacked) 14.sp else 12.sp,
                        fontStyle = FontStyle.Italic, lineHeight = 21.sp)
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(37.dp).background(s.well, RoundedCornerShape(s.radius)),
                    contentAlignment = Alignment.Center) {
                    Mark(glyphFor(note.icon), s.ink, 21)
                }
                Column(Modifier.weight(1f)) {
                    Text(value, color = s.ink, fontSize = (s.size.value - 1).sp, fontWeight = FontWeight.Medium,
                        lineHeight = s.size * 1.32f)
                    if (section != 0) Text(note.title, Modifier.padding(top = 3.dp), s.sub, 12.sp)
                    if (stacked) progressLabel()
                }
                if (!stacked) progressLabel()
                Mark(Glyph.Arrow, s.sub, 16)
            }
        }
    }
}

private val styleNames = listOf("纯黑白", "竞速橙", "湖蓝", "松绿", "鸢尾紫", "自定义")
private val pigments = listOf(0xff161616, 0xfff56626, 0xff3874ee, 0xff138563, 0xff8855d8).map { Color(it) }
private val typeNames = listOf("系统", "宋体", "楷体", "等宽")

@Composable
private fun ColumnScope.PreferencePage(
    note: Note?, prefs: Prefs, apply: (Prefs) -> Unit, section: Int, choose: (Int) -> Unit,
    open: (Long, Int, Int) -> Unit, backup: () -> Unit, restore: () -> Unit,
    undo: (String, () -> Unit) -> Unit
) {
    val s = LocalStyle.current
    var picking by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val otherScroll = rememberScrollState()
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        UnderlineTab("外观", section == 0, Modifier.widthIn(min = 42.dp)) { choose(0) }
        Spacer(Modifier.width(13.dp))
        UnderlineTab("偏好", section == 1, Modifier.widthIn(min = 42.dp)) { choose(1) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(s.radius)).background(s.tile)
            .clickable(role = Role.Button) {
                if (section == 0) {
                    apply(Prefs().copy(labels = prefs.labels, animate = prefs.animate, sort = prefs.sort,
                        logSearch = prefs.logSearch, logRecent = prefs.logRecent))
                    undo("已恢复默认外观") { apply(prefs) }
                } else {
                    apply(prefs.copy(labels = false, animate = true, sort = 0,
                        logSearch = true, logRecent = true))
                    undo("已恢复默认偏好") { apply(prefs) }
                }
            }.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Mark(Glyph.Restore, s.ink, 16)
            Text("恢复默认", color = s.ink, fontSize = 13.sp)
        }
    }
    if (section == 0) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StylePreview(note) { if (note != null) open(note.id, -1, -1) }
            SettingsBlock {
                Spacer(Modifier.height(10.dp))
                Segments(listOf("跟随系统", "浅色", "暗色"), prefs.mode,
                    symbols = listOf(Glyph.System, Glyph.Sun, Glyph.Moon)) {
                    apply(prefs.copy(mode = it))
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 43.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Label("主题配色", Modifier.weight(1f))
                    Row(Modifier.heightIn(min = 42.dp).clickable(role = Role.Button) { picking = true }
                        .semantics { contentDescription = "自定义配色" },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(styleNames.getOrElse(prefs.tone) { "纯黑白" }, color = s.accent, fontSize = 13.sp)
                        Mark(Glyph.Next, s.accent, 15)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    styleNames.forEachIndexed { i, title ->
                        val active = i == prefs.tone
                        val pigment = when (i) {
                            0 -> s.ink
                            5 -> s.accent
                            else -> pigments[i]
                        }
                        Box(Modifier.weight(1f).height(45.dp).semantics {
                            selected = active
                            contentDescription = title
                        }.clickable(role = Role.RadioButton) {
                            if (i == 5) picking = true else apply(prefs.copy(tone = i))
                        }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(41.dp).then(if (active) Modifier.border(1.5.dp, s.ink, CircleShape)
                            else Modifier).padding(5.dp).clip(CircleShape).then(
                                if (i == 5) Modifier.background(Brush.sweepGradient(listOf(
                                    Color(0xff7a76e8), Color(0xff399dee), Color(0xff2cb797),
                                    Color(0xfff4d965), Color(0xffff8857), Color(0xffe8557a), Color(0xff7a76e8)
                                ))) else Modifier.background(pigment)
                            ), contentAlignment = Alignment.Center) {
                                if (i == 5) Box(Modifier.size(22.dp).background(Color.White, CircleShape),
                                    contentAlignment = Alignment.Center) { Mark(Glyph.Tint, Color.Black, 16) }
                                else if (active) Mark(Glyph.Check,
                                    if (pigment.luminance() > .26f) Color.Black else Color.White, 17)
                            }
                        }
                    }
                }
            }
            SettingsBlock {
                Ruler("圆角", prefs.radius, 0..26, "dp") { apply(prefs.copy(radius = it)) }
            }
            SettingsBlock {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label("字体", Modifier.weight(1f))
                    Text(typeNames.getOrElse(prefs.font) { "系统" }, color = s.sub, fontSize = 13.sp)
                }
                Segments(typeNames, prefs.font, sampleFonts = true) { apply(prefs.copy(font = it)) }
                Ruler("字号", prefs.size, 14..21, "sp") { apply(prefs.copy(size = it)) }
            }
        }
    } else {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(otherScroll).padding(bottom = 10.dp)) {
            SearchHeading("便签排序")
            SettingsBlock {
                listOf("最近编辑在前", "最近创建在前", "按标题排序").forEachIndexed { i, name ->
                    if (i > 0) HorizontalDivider(color = s.line)
                    SettingRow(name, selected = prefs.sort == i, action = { apply(prefs.copy(sort = i)) }) {
                        if (prefs.sort == i) Mark(Glyph.Check, s.accent, 18)
                    }
                }
            }
            SearchHeading("显示与操作")
            SettingsBlock {
                ToggleLine("底部导航文字", prefs.labels) { apply(prefs.copy(labels = !prefs.labels)) }
                HorizontalDivider(color = s.line)
                ToggleLine("数字滚动动画", prefs.animate) { apply(prefs.copy(animate = !prefs.animate)) }
            }
            SearchHeading("搜索与隐私")
            SettingsBlock {
                ToggleLine("记录搜索历史", prefs.logSearch) { apply(prefs.copy(logSearch = !prefs.logSearch)) }
                HorizontalDivider(color = s.line)
                ToggleLine("记录最近查看", prefs.logRecent) { apply(prefs.copy(logRecent = !prefs.logRecent)) }
            }
            Text("关闭记录后，已保存的对应记录会一并清除。", Modifier.padding(top = 8.dp),
                color = s.sub, fontSize = 12.sp)
            SearchHeading("本地备份")
            SettingsBlock {
                SettingRow("导出备份", action = backup) { Mark(Glyph.Next, s.sub, 17) }
                HorizontalDivider(color = s.line)
                SettingRow("从备份恢复", action = restore) { Mark(Glyph.Next, s.sub, 17) }
            }
        }
    }
    if (picking) ColorPicker(prefs.primary, prefs.tint, { picking = false }) { primary, tint ->
        picking = false
        apply(prefs.copy(tone = 5, primary = primary, tint = tint))
    }
}

@Composable
private fun SettingsBlock(content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStyle.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(s.radius)).background(s.tile)
        .padding(horizontal = 12.dp), content = content)
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    val s = LocalStyle.current
    Text(text, modifier, s.ink, (s.size.value - 2).coerceAtLeast(14f).sp,
        fontFamily = s.family, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

@Composable
private fun SettingRow(
    name: String, selected: Boolean? = null, action: () -> Unit, indicator: @Composable () -> Unit
) {
    val s = LocalStyle.current
    Row(Modifier.fillMaxWidth().heightIn(min = 51.dp)
        .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
        .clickable(role = if (selected == null) Role.Button else Role.RadioButton, onClick = action),
        verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), s.ink, (s.size.value - 2).coerceAtLeast(14f).sp,
            fontWeight = if (selected == true) FontWeight.SemiBold else FontWeight.Normal)
        indicator()
    }
}

@Composable
private fun ToggleLine(name: String, value: Boolean, update: () -> Unit) {
    val s = LocalStyle.current
    Row(Modifier.fillMaxWidth().heightIn(min = 51.dp)
        .semantics { stateDescription = if (value) "开启" else "关闭" }
        .clickable(role = Role.Switch, onClick = update), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), s.ink, (s.size.value - 2).coerceAtLeast(14f).sp)
        Box(Modifier.size(44.dp, 26.dp)
            .background(if (value) s.accent else s.line, CircleShape).padding(3.dp),
            contentAlignment = if (value) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(20.dp).background(if (value) s.onAccent else s.tile, CircleShape))
        }
    }
}

@Composable
private fun Ruler(
    title: String, value: Int, range: IntRange, unit: String, update: (Int) -> Unit
) {
    val s = LocalStyle.current
    var current by remember(value) { mutableIntStateOf(value) }
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(title)
        Slider(
            value = current.toFloat(),
            onValueChange = {
                val n = it.roundToInt().coerceIn(range)
                if (n != current) { current = n; update(n) }
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = range.last - range.first - 1,
            modifier = Modifier.weight(1f).semantics { contentDescription = title },
            colors = SliderDefaults.colors(
                thumbColor = s.accent, activeTrackColor = s.accent, inactiveTrackColor = s.line,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent
            )
        )
        Text("$current $unit", color = s.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Segments(
    labels: List<String>, active: Int, symbols: List<Glyph> = emptyList(),
    sampleFonts: Boolean = false, choose: (Int) -> Unit
) {
    val s = LocalStyle.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(s.radius + 2.dp))
        .background(s.well).padding(4.dp)) {
        val showGlyph = maxWidth >= 278.dp && LocalDensity.current.fontScale < 1.17f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { index, title ->
                val picked = index == active
                val tint = if (picked) s.onAccent else s.sub
                Row(
                    Modifier.weight(1f).heightIn(min = 40.dp)
                        .clip(RoundedCornerShape((s.radius - 1.dp).coerceAtLeast(1.dp)))
                        .background(if (picked) s.accent else Color.Transparent)
                        .semantics { selected = picked }
                        .clickable(role = Role.RadioButton) { choose(index) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    if (showGlyph && symbols.isNotEmpty()) {
                        Mark(symbols[index], tint, 16)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(title, color = tint, fontSize = if (showGlyph) 14.sp else 13.sp,
                        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                        fontFamily = if (sampleFonts) fontFor(index) else s.family,
                        maxLines = 2, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
private fun StylePreview(note: Note?, open: () -> Unit) {
    val s = LocalStyle.current
    val fraction = if (note == null) .5f else if (note.total > 0) note.done.toFloat() / note.total else 0f
    val caption = if (note == null) "已完成 3 / 6 项" else "已完成 ${note.done} / ${note.total} 项"
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(s.radius)).featured(s, true)
            .then(if (note != null) Modifier.clickable(role = Role.Button, onClick = open) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mark(glyphFor(note?.icon ?: "bike"), Color.White, 23)
                    Text(note?.title ?: "自行车比赛", color = Color.White, fontSize = s.size,
                        fontFamily = s.family, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold)
                }
                Text(caption, Modifier.padding(top = 3.dp), Color(0xffdddddd), 12.sp)
            }
            Text((fraction * 100).roundToInt().toString(), color = s.featureInk, fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)
            Text("%", Modifier.align(Alignment.Bottom).padding(bottom = 6.dp), s.featureInk, 17.sp,
                fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(.2f))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .background(s.featureInk, CircleShape))
        }
    }
}

private val hexFormat = Regex("^#[A-Fa-f0-9]{6}$")
private fun asColor(hex: String): Color? = if (hexFormat.matches(hex)) {
    Color(android.graphics.Color.parseColor(hex))
} else null

private val colorPicks = listOf("#DE5623", "#D69522", "#288154", "#13959E",
    "#235DDE", "#6A47CD", "#C13580", "#5C6576")

@Composable
private fun ColorPicker(
    initialPrimary: String, initialTint: String, close: () -> Unit, save: (String, String) -> Unit
) {
    val s = LocalStyle.current
    var primary by rememberSaveable { mutableStateOf(initialPrimary) }
    var tint by rememberSaveable { mutableStateOf(initialTint) }
    var editing by rememberSaveable { mutableIntStateOf(0) }
    val accent = asColor(primary)
    val background = asColor(tint)
    val valid = accent != null && background != null
    val surface = lerp(if (s.dark) Color(0xff060608) else Color(0xfff9f9fa),
        background ?: s.bg, if (s.dark) .11f else .145f)
    val sample = accent ?: s.accent
    val focus = LocalFocusManager.current
    fun change(value: String, index: Int) {
        editing = index
        val hex = "#" + value.removePrefix("#").uppercase(Locale.ROOT).take(6)
        if (index == 0) primary = hex else tint = hex
    }
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(
        usePlatformDefaultWidth = false
    )) {
        Box(Modifier.fillMaxSize().imePadding().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 540.dp)
                    .clip(RoundedCornerShape(topStart = s.radius + 14.dp, topEnd = s.radius + 14.dp))
                    .background(s.tile).verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("自定义配色", Modifier.weight(1f), s.ink, 18.sp, fontWeight = FontWeight.Bold)
                    IconKey(Glyph.Close, "取消", s.ink, Modifier.size(44.dp), onClick = close)
                }
                Column(Modifier.fillMaxWidth().background(surface, RoundedCornerShape(s.radius)).padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mark(Glyph.Bike, sample, 23)
                        Text("自行车比赛", color = s.ink, fontSize = s.size, fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).background(s.line, CircleShape)) {
                        Box(Modifier.fillMaxWidth(.5f).fillMaxHeight().background(sample, CircleShape))
                    }
                }
                listOf("主色", "背景色调").forEachIndexed { index, title ->
                    val value = if (index == 0) primary else tint
                    val color = asColor(value)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Label(title, Modifier.weight(1f))
                        BasicTextField(
                            value = value, onValueChange = { change(it, index) }, singleLine = true,
                            modifier = Modifier.width(110.dp).clip(RoundedCornerShape(s.radius))
                                .background(s.well).semantics { contentDescription = title + "十六进制色值" }
                                .onFocusChanged { if (it.hasFocus) editing = index }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            textStyle = TextStyle(fontSize = 16.sp, fontFamily = FontFamily.Monospace,
                                color = if (color != null) s.ink else MaterialTheme.colorScheme.error),
                            cursorBrush = SolidColor(s.accent),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done)
                        )
                        Box(Modifier.size(46.dp).clip(RoundedCornerShape(s.radius))
                            .then(if (editing == index) Modifier.border(2.dp, s.ink, RoundedCornerShape(s.radius))
                            else Modifier)
                            .clickable(role = Role.Button) {
                                focus.clearFocus()
                                editing = index
                            }.semantics { contentDescription = "调整" + title; selected = editing == index }
                            .padding(4.dp).background(color ?: s.well, RoundedCornerShape(s.radius))) {
                            if (editing == index) Box(Modifier.align(Alignment.Center)) {
                                Mark(Glyph.Check, if ((color ?: s.well).luminance() > .25f) Color.Black
                                    else Color.White, 18)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    colorPicks.forEach { hex ->
                        Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(s.radius.coerceAtMost(11.dp)))
                            .background(asColor(hex)!!).clickable(role = Role.Button) {
                                focus.clearFocus()
                                change(hex, editing)
                            }.semantics { contentDescription = hex })
                    }
                }
                Text(if (valid) "选择右侧色块后，可用下方颜色或输入色值调整。文字对比度会随明暗模式调整。"
                    else "请填入六位十六进制色值，例如 #147D87。", color = s.sub,
                    fontSize = 13.sp, lineHeight = 19.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(s.radius + 2.dp))
                        .background(s.well).clickable(role = Role.Button, onClick = close),
                        contentAlignment = Alignment.Center) {
                        Text("取消", color = s.ink, fontWeight = FontWeight.Medium)
                    }
                    Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(s.radius + 2.dp))
                        .background(if (valid) s.accent else s.line)
                        .clickable(enabled = valid, role = Role.Button) { save(primary, tint) },
                        contentAlignment = Alignment.Center) {
                        Text("应用配色", color = if (valid) s.onAccent else s.sub, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
