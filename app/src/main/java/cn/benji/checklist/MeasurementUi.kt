package cn.benji.checklist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable
internal fun TargetInput(
    value: String, unit: String, next: () -> Unit,
    update: (String, String) -> Unit
) {
    val s = LocalStyle.current
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(s.radius + 2.dp)
    var choosing by rememberSaveable { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    val invalid = value.isNotEmpty() && Quantity.parse(value).let { it == null || it == Quantity.ZERO }
    BasicTextField(field, { change ->
        val measurement = splitMeasurement(change.text)
        if (measurement != null) {
            val (number, symbol) = measurement
            field = TextFieldValue(number, TextRange(number.length))
            update(number, symbol)
        } else if (change.text.length <= 18) {
            val changed = field.text != change.text
            field = change
            if (changed) update(change.text, unit)
        }
    }, Modifier.width(78.dp).background(s.well, shape).heightIn(min = 44.dp)
        .onFocusChanged { if (it.isFocused) field = field.copy(selection = TextRange(0, field.text.length)) }
        .semantics { contentDescription = "目标" },
        textStyle = TextStyle(color = if (invalid) MaterialTheme.colorScheme.error else s.ink,
            fontFamily = s.family, fontSize = if (field.text.length > 6) 14.sp else s.size,
            textAlign = TextAlign.Center),
        singleLine = true, cursorBrush = SolidColor(s.accent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { next() }),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 3.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                if (field.text.isEmpty()) Text("目标", color = s.sub, fontSize = 13.sp)
                inner()
            }
        })
    Spacer(Modifier.width(4.dp))
    Row(Modifier.width(57.dp).heightIn(min = 44.dp).clip(shape).background(s.well)
        .semantics { contentDescription = "选择单位"; stateDescription = unit.ifEmpty { "无单位" } }
        .clickable(role = Role.Button) { focus.clearFocus(); choosing = true }.padding(start = 3.dp, end = 1.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Text(unit.ifEmpty { "单位" }, Modifier.weight(1f, fill = false),
            color = if (unit.isEmpty()) s.sub else s.accent, fontSize = 14.sp,
            fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Default.ArrowDropDown, null, Modifier.size(15.dp), tint = s.sub)
    }
    if (choosing) UnitPicker(unit, { choosing = false }) {
        if (it != unit) update(value, it)
        choosing = false
    }
}

@Composable
private fun UnitPicker(current: String, dismiss: () -> Unit, choose: (String) -> Unit) {
    val s = LocalStyle.current
    val customUnit = unitGroups.none { current in it.second }
    var custom by rememberSaveable { mutableStateOf(if (customUnit) current else "") }
    val candidate = custom.trim()
    val valid = candidate.isNotEmpty() && validUnit(candidate)
    val columns = if (LocalDensity.current.fontScale > 1.25f) 4 else 5
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 26.dp).imePadding()
            .widthIn(max = 370.dp).fillMaxWidth().heightIn(max = 590.dp)
            .background(s.tile, RoundedCornerShape(s.radius + 10.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("计量单位", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 19.sp, color = s.ink)
                TextButton(onClick = { choose("") }) { Text("无单位", color = s.accent) }
            }
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())) {
                unitGroups.forEach { (label, options) ->
                    Text(label, Modifier.padding(top = 4.dp, bottom = 5.dp), color = s.sub, fontSize = 13.sp)
                    options.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { option ->
                                val active = current == option
                                Box(Modifier.weight(1f).heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(s.radius)).background(if (active) s.accent else s.well)
                                    .semantics { selected = active }
                                    .clickable(role = Role.RadioButton) { choose(option) },
                                    contentAlignment = Alignment.Center) {
                                    Text(option, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                        color = if (active) s.onAccent else s.ink)
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                OutlinedTextField(custom, { if (it.length <= 8) custom = it },
                    Modifier.fillMaxWidth().padding(top = 5.dp).semantics { contentDescription = "自定义单位" },
                    label = { Text("自定义单位") }, placeholder = { Text("例如 块、箱、m²") },
                    singleLine = true, isError = custom.isNotBlank() && !valid,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) choose(candidate) }))
                Text("切换单位只改标注，已有数量不会换算。", Modifier.padding(top = 8.dp),
                    color = s.sub, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp),horizontalArrangement = Arrangement.End) {
                TextButton(onClick = dismiss) { Text("取消") }
                TextButton(enabled = valid, onClick = { choose(candidate) }) { Text("使用自定义单位") }
            }
        }
    }
}
