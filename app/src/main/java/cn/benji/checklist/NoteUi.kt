package cn.benji.checklist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NoteUi(
    note: Note,
    records: List<Record>,
    initialGroup: Int,
    initialItem: Int,
    animate: Boolean,
    onSave: (Note) -> Unit,
    onProgress: (Note) -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    onTheme: () -> Unit
) {
    var editing by rememberSaveable(note.id) { mutableStateOf(note.id == 0L) }
    var history by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    val record = records.firstOrNull { it.id == selected }
    val screens = rememberSaveableStateHolder()
    when {
        editing -> NoteEditor(note, onDelete,
            cancel = { if (note.id == 0L) onBack() else editing = false },
            save = {
                onSave(it)
                if (note.id != 0L) editing = false
            }
        )
        history && record != null -> key(record.id) {
            val back = { selected = null }
            BackHandler(onBack = back)
            UseSheet(record.note, dateTime(record.time), onBack = back, onTheme = onTheme)
        }
        history -> screens.SaveableStateProvider("history") {
            val back = { history = false }
            BackHandler(onBack = back)
            Records(note.title, records, back) { selected = it }
        }
        else -> screens.SaveableStateProvider("use") {
            BackHandler(onBack = onBack)
            UseSheet(note, null, initialGroup, initialItem, animate, onBack, onTheme,
                onEdit = { editing = true }, onHistory = { history = true },
                onProgress = onProgress, onReset = onReset)
        }
    }
}

@Composable
private fun NavRow(title: String, back: () -> Unit, buttons: @Composable RowScope.() -> Unit = {}) {
    val s = LocalStyle.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 15.dp).heightIn(min = 51.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", Modifier.size(22.dp), tint = s.ink)
        }
        Text(title, Modifier.weight(1f).padding(horizontal = 5.dp), color = s.ink,
            fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        buttons()
    }
}

@Composable
private fun Action(
    text: String, icon: ImageVector, modifier: Modifier = Modifier,
    primary: Boolean = false, compact: Boolean = false, click: () -> Unit
) {
    val s = LocalStyle.current
    val color = if (primary) s.onAccent else s.ink
    val shape = RoundedCornerShape(s.radius + 2.dp)
    Row(modifier.clip(shape).background(if (primary) s.accent else s.tile)
        .clickable(role = Role.Button, onClick = click)
        .heightIn(min = if (compact) 40.dp else 48.dp)
        .padding(horizontal = if (compact) 12.dp else 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(if (compact) 16.dp else 18.dp), tint = color)
        Text(text, color = color, fontSize = if (compact) 13.sp else 14.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Ask(
    question: String, body: String, verb: String,
    cancel: () -> Unit, accept: () -> Unit
) {
    val s = LocalStyle.current
    AlertDialog(
        onDismissRequest = cancel, containerColor = s.tile, shape = RoundedCornerShape(s.radius + 10.dp),
        title = { Text(question, color = s.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = s.sub) },
        confirmButton = { TextButton(onClick = accept) { Text(verb, color = s.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = cancel) { Text("取消", color = s.sub) } }
    )
}

@Composable
private fun Summary(note: Note, animate: Boolean) {
    val s = LocalStyle.current
    val fraction by animateFloatAsState(
        note.done.toFloat() / note.total.coerceAtLeast(1), if (animate) tween(200) else snap(),
        label = "清单进度"
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(s.radius))
        .background(Brush.linearGradient(listOf(s.feature, s.featureEnd))).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(note.title, fontWeight = FontWeight.Bold, fontSize = (s.size.value + 9).sp,
            lineHeight = (s.size.value + 15).sp, color = Color.White)
        if (note.description.isNotBlank()) {
            Text(note.description, Modifier.padding(top = 4.dp), fontSize = (s.size.value - 3).sp,
                lineHeight = (s.size.value + 3).sp, color = Color.White.copy(alpha = .85f))
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(6.dp).background(Color.White.copy(alpha = .22f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(s.featureInk))
            }
            Text("${note.done} / ${note.total} 项", Modifier.padding(start = 16.dp), fontSize = 13.sp,
                fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun UseSheet(
    note: Note,
    snapshotTime: String?,
    initialGroup: Int = -1,
    initialItem: Int = -1,
    animate: Boolean = false,
    onBack: () -> Unit,
    onTheme: () -> Unit,
    onEdit: () -> Unit = {},
    onHistory: () -> Unit = {},
    onProgress: (Note) -> Unit = {},
    onReset: () -> Unit = {}
) {
    val s = LocalStyle.current
    val readOnly = snapshotTime != null
    val latestNote by rememberUpdatedState(note)
    var collapsed by rememberSaveable { mutableStateOf(intArrayOf()) }
    var askReset by rememberSaveable { mutableStateOf(false) }
    var focused by rememberSaveable { mutableStateOf(initialItem >= 0 && initialGroup >= 0) }
    val initialIndex = if (focused && initialGroup in note.groups.indices) {
        1 + initialGroup + note.groups.take(initialGroup).sumOf { it.items.size } + initialItem
    } else 0
    val scroll = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    LaunchedEffect(focused) {
        if (focused) { delay(2400); focused = false }
    }
    Column(Modifier.fillMaxSize()) {
        NavRow(snapshotTime.orEmpty(), onBack) {
            IconButton(onClick = onTheme) {
                Icon(if (s.dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    "切换明暗模式", Modifier.size(21.dp), tint = s.ink)
            }
            if (!readOnly) Action("编辑", Icons.Outlined.Edit, compact = true, click = onEdit)
        }
        LazyColumn(
            state = scroll, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 4.dp)
        ) {
            item { Summary(note, animate) }
            note.groups.forEachIndexed { g, group ->
                val folded = g in collapsed
                item(key = "group-$g") {
                    Row(Modifier.fillMaxWidth().clickable {
                        collapsed = if (folded) collapsed.filter { it != g }.toIntArray() else collapsed + g
                    }.heightIn(min = 46.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (folded) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                            if (folded) "展开" else "折叠", Modifier.size(18.dp), tint = s.sub)
                        Text(group.name, Modifier.weight(1f).padding(horizontal = 6.dp), color = s.sub,
                            fontWeight = FontWeight.Bold, fontSize = (s.size.value - 2).sp)
                        Text("${group.items.count { it.done }} / ${group.items.size}", color = s.sub, fontSize = 12.sp)
                    }
                }
                if (!folded) items(group.items.size, key = { "row-$g-$it" }) { i ->
                    val top = if (i == 0) s.radius else 0.dp
                    val bottom = if (i == group.items.lastIndex) s.radius else 0.dp
                    val highlight = focused && initialGroup == g && initialItem == i
                    Column(Modifier.fillMaxWidth()
                        .background(s.tile, RoundedCornerShape(top, top, bottom, bottom))
                        .padding(horizontal = 11.dp)) {
                        if (i != 0) HorizontalDivider(color = s.line, thickness = .7.dp)
                        CheckLine(group.items[i], animate, readOnly, highlight) { transform ->
                            val n = latestNote
                            val current = n.groups[g]
                            val changed = current.items.toMutableList().also { it[i] = transform(it[i]) }
                            val groups = n.groups.toMutableList().also { it[g] = current.copy(items = changed) }
                            onProgress(n.copy(groups = groups))
                        }
                    }
                }
            }
        }
        if (!readOnly) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("使用历史", Icons.Outlined.History, Modifier.weight(1f), click = onHistory)
                Action("重置便签", Icons.Default.RestartAlt, Modifier.weight(1f), primary = true) { askReset = true }
            }
        }
    }
    if (askReset) Ask(
        "开始新一轮？", "本轮完整内容将保存到使用历史。保留最新的分组、物品和目标数量，所有已办数量归零。",
        "保存并重置", { askReset = false }
    ) {
        askReset = false
        collapsed = intArrayOf()
        onReset()
    }
}

@Composable
private fun Records(title: String, records: List<Record>, back: () -> Unit, open: (Long) -> Unit) {
    val s = LocalStyle.current
    Column(Modifier.fillMaxSize()) {
        NavRow("使用历史", back)
        LazyColumn(contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            item { Text(title, color = s.sub, fontSize = s.size, fontWeight = FontWeight.Bold) }
            if (records.isEmpty()) item {
                Text("重置便签后，可在这里查看每一轮的完整记录。", Modifier.fillMaxWidth()
                    .background(s.tile, RoundedCornerShape(s.radius)).padding(16.dp), color = s.sub)
            }
            items(records, key = { it.id }) { record ->
                val n = record.note
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(s.radius)).background(s.tile)
                    .clickable { open(record.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dateTime(record.time), color = s.ink, fontWeight = FontWeight.SemiBold)
                        Text(n.title, color = s.sub, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${n.done} / ${n.total} 项", color = s.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "查看记录", tint = s.sub)
                }
            }
        }
    }
}

@Composable
private fun Step(add: Boolean, enabled: Boolean, label: String, step: () -> Unit) {
    val s = LocalStyle.current
    val latest by rememberUpdatedState(step)
    val intent = if (add) "加一" else "减一"
    Box(
        Modifier.size(44.dp).semantics {
            contentDescription = "$label$intent"
            role = Role.Button
            if (!enabled) disabled()
            onClick { if (enabled) latest(); enabled }
        }.pointerInput(enabled) {
            if (enabled) detectTapGestures(onPress = {
                coroutineScope {
                    var repeated = false
                    val job = launch {
                        delay(410)
                        repeated = true
                        while (true) {
                            latest()
                            delay(105)
                        }
                    }
                    val released = tryAwaitRelease()
                    job.cancel()
                    if (released && !repeated) latest()
                }
            })
        }, contentAlignment = Alignment.Center
    ) {
        Icon(if (add) Icons.Default.Add else Icons.Default.Remove, null, Modifier.size(18.dp),
            tint = if (enabled) s.accent else s.sub.copy(alpha = .4f))
    }
}

@Composable
private fun CheckLine(
    item: Item,
    animate: Boolean,
    readOnly: Boolean,
    highlight: Boolean,
    change: ((Item) -> Item) -> Unit
) {
    val s = LocalStyle.current
    val shape = RoundedCornerShape(s.radius + 2.dp)
    var input by remember { mutableStateOf<String?>(null) }
    val checked = item.done
    val labelControl = if (readOnly) Modifier else Modifier.toggleable(
        value = checked, role = Role.Checkbox, onValueChange = { change { it.toggle() } }
    )
    val label: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.then(labelControl).heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp)
                .background(if (checked) s.accent else Color.Transparent, shape)
                .border(1.5.dp, if (checked) s.accent else s.sub.copy(alpha = .65f), shape),
                contentAlignment = Alignment.Center) {
                if (checked) Icon(Icons.Default.Check, if (readOnly) "已完成" else null,
                    Modifier.size(16.dp), tint = s.onAccent)
            }
            Text(item.name, Modifier.padding(start = 9.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
                color = if (checked) s.sub else s.ink, fontSize = s.size, lineHeight = (s.size.value + 5).sp)
        }
    }
    val counter: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            if (!readOnly) Box(Modifier.matchParentSize().padding(vertical = 4.dp).background(s.well, shape))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!readOnly) Step(false, item.amount > 0, item.name) { change { it.change(it.amount - 1) } }
                val edit = if (readOnly) Modifier else Modifier.clickable(
                    role = Role.Button, onClickLabel = "输入已办数量", onClick = { input = item.amount.toString() })
                Row(Modifier.widthIn(min = 43.dp).heightIn(min = 44.dp).then(edit)
                    .clearAndSetSemantics {
                        contentDescription = "已办 ${item.amount}，目标 ${item.target}"
                        if (!readOnly) {
                            role = Role.Button
                            onClick("修改已办数量") { input = item.amount.toString(); true }
                        }
                    }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    val actual: @Composable (Int) -> Unit = { n ->
                        Text(n.toString(), color = s.ink, fontWeight = FontWeight.Bold,
                            fontSize = (s.size.value + 2).sp, fontStyle = FontStyle.Italic)
                    }
                    if (animate) AnimatedContent(targetState = item.amount, transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        slideInVertically(tween(155)) { it * dir } togetherWith
                            slideOutVertically(tween(155)) { -it * dir }
                    }, label = "已办数量") { actual(it) } else actual(item.amount)
                    Text("/${item.target}", color = s.sub, fontSize = 13.sp)
                }
                if (!readOnly) Step(true, !item.done, item.name) { change { it.change(it.amount + 1) } }
            }
        }
    }
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().background(
        if (highlight) s.accent.copy(alpha = .15f) else Color.Transparent, shape)) {
        val stack = !readOnly && (maxWidth < 246.dp || scale > 1.35f ||
            (maxWidth < 290.dp && (scale > 1.14f || item.target > 99)))
        if (stack) {
            Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalAlignment = Alignment.End) {
                label(Modifier.fillMaxWidth())
                counter()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                label(Modifier.weight(1f))
                counter()
            }
        }
    }
    input?.let { value ->
        val amount = value.toIntOrNull()?.takeIf { it in 0..item.target }
        val submit: () -> Unit = {
            if (amount != null) {
                input = null
                change { it.change(amount) }
            }
        }
        AlertDialog(
            onDismissRequest = { input = null }, containerColor = s.tile,
            shape = RoundedCornerShape(s.radius + 10.dp),
            title = { Text(item.name, color = s.ink, fontSize = s.size) },
            text = {
                OutlinedTextField(value, { if (it.length <= 3 && it.all(Char::isDigit)) input = it },
                    singleLine = true, isError = amount == null, label = { Text("已办数量（0–${item.target}）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }))
            },
            confirmButton = { TextButton(onClick = submit, enabled = amount != null) { Text("确定") } },
            dismissButton = { TextButton(onClick = { input = null }) { Text("取消") } }
        )
    }
}

private class EditItem(val initial: Item = Item()) {
    var name by mutableStateOf(initial.name)
    var target by mutableStateOf(initial.target.toString())
    val focus = FocusRequester()
}

private class EditGroup(group: Group) {
    var name by mutableStateOf(group.name)
    val rows = group.items.map { EditItem(it) }.toMutableStateList()
    val focus = FocusRequester()
}

private class EditDraft(note: Note) {
    var title by mutableStateOf(note.title)
    var description by mutableStateOf(note.description)
    var icon by mutableStateOf(note.icon)
    val groups = note.groups.ifEmpty { listOf(Group(items = listOf(Item()))) }
        .map { EditGroup(it) }.toMutableStateList()

    // Keep incomplete input (including a temporarily empty numeric field) across rotation.
    companion object {
        val saver = listSaver<EditDraft, Any>(
            save = { d ->
                buildList {
                    add(d.title); add(d.description); add(d.icon)
                    for (group in d.groups) {
                        add(group.name); add(group.rows.size)
                        for (row in group.rows) {
                            add(row.name); add(row.target)
                            add(row.initial.target); add(row.initial.amount); add(row.initial.previous)
                        }
                    }
                }
            },
            restore = { data ->
                var at = 0
                fun text() = data[at++] as String
                fun number() = data[at++] as Int
                val d = EditDraft(Note(title = text(), description = text(), icon = text()))
                d.groups.clear()
                while (at < data.size) {
                    val group = EditGroup(Group(name = text()))
                    repeat(number()) {
                        val name = text()
                        val target = text()
                        val row = EditItem(Item(name, number(), number(), number()))
                        row.target = target
                        group.rows.add(row)
                    }
                    d.groups.add(group)
                }
                d
            }
        )
    }
}

@Composable
private fun EditField(
    value: String, label: String, modifier: Modifier = Modifier,
    max: Int, numeric: Boolean = false, bold: Boolean = false, nested: Boolean = false,
    next: (() -> Unit)? = null, changed: (String) -> Unit
) {
    val s = LocalStyle.current
    val shape = RoundedCornerShape(s.radius + 2.dp)
    val style = TextStyle(
        color = s.ink, fontFamily = s.family, fontSize = s.size,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = if (numeric) TextAlign.Center else TextAlign.Start
    )
    BasicTextField(
        value = value,
        onValueChange = {
            if ((it.length <= max || it.length < value.length) && (!numeric || it.all(Char::isDigit))) changed(it)
        },
        modifier = modifier.background(if (nested) s.well else s.tile, shape)
            .heightIn(min = 44.dp).semantics { contentDescription = label },
        textStyle = style, singleLine = true, cursorBrush = SolidColor(s.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
            imeAction = ImeAction.Next
        ),
        keyboardActions = if (next == null) KeyboardActions() else KeyboardActions(onNext = { next() }),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = if (numeric) 4.dp else 9.dp, vertical = 8.dp),
                contentAlignment = if (numeric) Alignment.Center else Alignment.CenterStart) {
                if (value.isEmpty()) Text(label, style = style, color = s.sub, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                inner()
            }
        }
    )
}

@Composable
private fun EditMenu(label: String, canUp: Boolean, canDown: Boolean, move: (Int) -> Unit, remove: () -> Unit) {
    val s = LocalStyle.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Default.MoreVert, label, tint = s.sub)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("上移") }, enabled = canUp, onClick = { expanded = false; move(-1) })
            DropdownMenuItem(text = { Text("下移") }, enabled = canDown, onClick = { expanded = false; move(1) })
            DropdownMenuItem(text = { Text("删除") }, onClick = { expanded = false; remove() })
        }
    }
}

@Composable
private fun IconChooser(picked: String, close: () -> Unit, select: (String) -> Unit) {
    val s = LocalStyle.current
    val choices = listOf("notes" to "便签", "bike" to "骑行", "bag" to "购物", "tent" to "露营",
        "camera" to "摄影", "case" to "出差", "plant" to "植物")
    AlertDialog(onDismissRequest = close, containerColor = s.tile, shape = RoundedCornerShape(s.radius + 8.dp),
        title = { Text("便签图标", color = s.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                choices.chunked(4).forEach { group ->
                    Row(Modifier.fillMaxWidth()) {
                        group.forEach { (id, label) ->
                            val chosen = id == picked
                            IconButton(onClick = { select(id) }, modifier = Modifier.weight(1f)
                                .background(if (chosen) s.accent else s.well, RoundedCornerShape(s.radius))
                                .semantics { contentDescription = label; selected = chosen }) {
                                NoteIcon(id, Modifier.size(23.dp), if (chosen) s.onAccent else s.ink)
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        if (group.size < 4) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(5.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("取消") } })
}

@Composable
private fun NoteEditor(note: Note, delete: () -> Unit, cancel: () -> Unit, save: (Note) -> Unit) {
    val s = LocalStyle.current
    val d = rememberSaveable(note.id, saver = EditDraft.saver) { EditDraft(note) }
    val isNew = note.id == 0L
    var dirty by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<FocusRequester?>(null) }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf<(() -> Unit)?>(null) }
    var choosing by remember { mutableStateOf(false) }
    fun edited() { dirty = true; error = "" }
    fun close() { if (dirty) confirm = "discard" else cancel() }
    BackHandler { close() }
    LaunchedEffect(pending) {
        pending?.requestFocus()
        pending = null
    }
    fun addRow(group: EditGroup) {
        val item = EditItem()
        group.rows.add(item)
        pending = item.focus
        edited()
    }
    fun submit() {
        if (d.title.isBlank()) { error = "请填写便签标题"; return }
        val groups = mutableListOf<Group>()
        for ((g, group) in d.groups.withIndex()) {
            val items = mutableListOf<Item>()
            for ((i, row) in group.rows.withIndex()) {
                if (row.name.isBlank()) {
                    if (row.initial.name.isBlank() && row.target == "1") continue
                    error = "请填写第 ${g + 1} 组第 ${i + 1} 个子项的名称"
                    pending = row.focus
                    return
                }
                val target = row.target.toIntOrNull()
                if (target == null || target !in 1..999) {
                    error = "「${row.name}」的目标数量应为 1 到 999 的整数"
                    return
                }
                items.add(row.initial.retarget(target).copy(name = row.name.trim()))
            }
            if (items.isNotEmpty()) groups.add(Group(group.name.trim().ifEmpty { "清单" }, items))
        }
        if (groups.isEmpty()) { error = "请至少填写一个子项"; return }
        save(note.copy(title = d.title.trim(), description = d.description.trim(), icon = d.icon, groups = groups))
    }
    Column(Modifier.fillMaxSize()) {
        NavRow(if (isNew) "新建便签" else "编辑便签", ::close) {
            Action("保存", Icons.Default.Check, compact = true, click = ::submit)
        }
        if (error.isNotBlank()) Text(error, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("标题", color = s.sub, fontSize = 13.sp, modifier = Modifier.padding(bottom = 5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                IconButton(onClick = { choosing = true }, modifier = Modifier.size(44.dp)
                    .background(s.tile, RoundedCornerShape(s.radius + 2.dp))
                    .semantics { contentDescription = "选择便签图标" }) {
                    NoteIcon(d.icon, Modifier.size(23.dp), s.ink)
                }
                EditField(d.title, "便签题目", Modifier.weight(1f), 42) { d.title = it; edited() }
            }
            Text("简介", color = s.sub, fontSize = 13.sp,
                modifier = Modifier.padding(top = 11.dp, bottom = 5.dp))
            EditField(d.description, "选填", Modifier.fillMaxWidth(), 96) { d.description = it; edited() }
            d.groups.forEachIndexed { g, group ->
                key(group) {
                    Spacer(Modifier.height(15.dp))
                    Column(Modifier.fillMaxWidth().background(s.tile, RoundedCornerShape(s.radius))
                        .padding(start = 10.dp, end = 3.dp, top = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EditField(group.name, "分组名称", Modifier.weight(1f).focusRequester(group.focus),
                                20, bold = true) { group.name = it; edited() }
                            Text("目标数量", Modifier.width(66.dp), fontSize = 12.sp, maxLines = 1,
                                textAlign = TextAlign.Center, color = s.sub)
                            EditMenu("分组操作", g > 0, g < d.groups.lastIndex, move = {
                                d.groups.add(g + it, d.groups.removeAt(g)); edited()
                            }) {
                                if (d.groups.size == 1) error = "至少保留一个分组"
                                else {
                                    remove = { d.groups.remove(group); edited() }
                                    confirm = "group"
                                }
                            }
                        }
                        group.rows.forEachIndexed { i, row ->
                            key(row) {
                                val next: () -> Unit = {
                                    val after = group.rows.getOrNull(i + 1)
                                    if (after != null) pending = after.focus
                                    else if (row.name.isNotBlank()) addRow(group)
                                }
                                Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    EditField(row.name, "物品名称", Modifier.weight(1f).focusRequester(row.focus), 30,
                                        nested = true, next = next) { row.name = it; edited() }
                                    Spacer(Modifier.width(6.dp))
                                    EditField(row.target, "目标", Modifier.width(66.dp), 3,
                                        numeric = true, nested = true, next = next) { row.target = it; edited() }
                                    EditMenu("子项操作", i > 0, i < group.rows.lastIndex, move = {
                                        group.rows.add(i + it, group.rows.removeAt(i)); edited()
                                    }) {
                                        if (row.name.isBlank() && row.initial.name.isBlank()) {
                                            group.rows.remove(row); edited()
                                        } else {
                                            remove = { group.rows.remove(row); edited() }
                                            confirm = "row"
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(onClick = { addRow(group) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = s.accent)
                            Text(" 添加子项", color = s.accent)
                        }
                    }
                }
            }
            TextButton(onClick = {
                val next = EditGroup(Group("", listOf(Item())))
                d.groups.add(next); pending = next.focus; edited()
            }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp), tint = s.accent)
                Text(" 添加分组", color = s.accent)
            }
            if (!isNew) TextButton(onClick = { confirm = "note" },
                modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("删除便签", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (choosing) IconChooser(d.icon, { choosing = false }) { d.icon = it; edited(); choosing = false }
    val dismiss = { confirm = ""; remove = null }
    when (confirm) {
        "discard" -> Ask("放弃修改？", "尚未保存的内容将丢失。", "放弃", dismiss, cancel)
        "note" -> Ask("删除这张便签？", "便签和全部使用历史将被永久删除。", "删除", dismiss, delete)
        "group", "row" -> Ask(if (confirm == "group") "删除这个分组和全部子项？" else "删除这个子项？",
            "保存后生效，已有的使用历史不受影响。", "删除", dismiss) {
            remove?.invoke()
            dismiss()
        }
    }
}
