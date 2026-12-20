package dev.mynk.waymark

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

internal val appleType = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-.25).sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-.15).sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.2).sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
)

internal fun Palette.appleTint(dark: Boolean) = when (this) {
    Palette.GLACIER -> if (dark) Color(0xff55aaff) else Color(0xff0069da)
    Palette.NEBULA -> if (dark) Color(0xffc69cff) else Color(0xff8842cc)
    Palette.AURORA -> if (dark) Color(0xff52d6f3) else Color(0xff007894)
    Palette.SOLAR -> if (dark) Color(0xffffa54e) else Color(0xffb14700)
    Palette.OBSIDIAN -> if (dark) Color(0xff49d994) else Color(0xff007950)
}

@Composable
internal fun PhoneSegments(labels: List<String>, selectedIndex: Int, icons: List<ImageVector>,
                           change: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val tick = feedback()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val duration = LocalOptions.current.duration
    var hover by remember(labels) { mutableIntStateOf(-1) }
    val index = if (hover >= 0) hover else selectedIndex
    val position by animateFloatAsState(index.coerceAtLeast(0).toFloat(),
        if (duration == 0) snap() else spring(.87f, if (duration < 200) 1200f else 660f), label = "Segment")
    val onChoice by rememberUpdatedState(change)
    val onTick by rememberUpdatedState(tick)
    val current by rememberUpdatedState(selectedIndex)
    val shape = RoundedCornerShape(10.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
        .background(c.onSurface.copy(.105f)).padding(3.dp)
        .pointerInput(labels, rtl) {
            fun select(x: Float) {
                val slot = (x * labels.size / size.width.coerceAtLeast(1)).toInt().coerceIn(labels.indices)
                hover = if (rtl) labels.lastIndex - slot else slot
            }
            detectHorizontalDragGestures(onDragStart = { select(it.x) }, onDragCancel = { hover = -1 },
                onDragEnd = {
                    val target = hover
                    hover = -1
                    if (target in labels.indices && target != current) { onTick(); onChoice(target) }
                }) { event, _ -> event.consume(); select(event.position.x) }
        }) {
        val width = maxWidth / labels.size
        if (index >= 0) Box(Modifier.matchParentSize().wrapContentWidth(Alignment.Start)
            .offset { IntOffset((position * width.toPx()).roundToInt(), 0) }
            .width(width).fillMaxHeight().shadow(2.dp, shape)
            .background(if (LocalAppDark.current) Color(0xff5a5a60) else Color.White, shape))
        Row {
            labels.forEachIndexed { i, text ->
                Row(Modifier.width(width).heightIn(min = 36.dp).clip(shape)
                    .semantics { selected = selectedIndex == i; role = Role.Tab }
                    .clickable { if (selectedIndex != i) { tick(); change(i) } }.padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (i in icons.indices && width > 94.dp && text.length <= 6) {
                        WayIcon(icons[i], null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(text, color = c.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (index == i) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun PhoneDock(m: Planner, playing: Boolean, modifier: Modifier) {
    val tick = feedback()
    val c = MaterialTheme.colorScheme
    val items = listOf("Map" to Icons.Rounded.Explore, "Saved" to Icons.Rounded.Bookmarks,
        "Settings" to Icons.Rounded.Tune)
    Glass(modifier.widthIn(max = 375.dp).fillMaxWidth(), radius = 34) {
        Row(Modifier.padding(5.dp)) {
            items.forEachIndexed { i, (name, icon) ->
                val active = m.tab == i
                val color = if (active) c.primary else c.onSurfaceVariant
                Column(Modifier.weight(1f).clip(CircleShape)
                    .background(if (active) c.primary.copy(.14f) else Color.Transparent)
                    .semantics { selected = active; role = Role.Tab }
                    .clickable { if (!active) { tick(); m.tab = i } }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        WayIcon(icon, null, Modifier.size(24.dp), tint = color)
                        if (i == 0 && playing) Box(Modifier.size(7.dp).align(Alignment.TopEnd)
                            .background(Color(0xff34c759), CircleShape))
                    }
                    Text(name, color = color, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun PhoneSearch(enabled: Boolean, open: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.onSurface.copy(.095f))
        .clickable(enabled = enabled, role = Role.Button, onClick = open)
        .heightIn(min = 45.dp).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WayIcon(Icons.Rounded.Search, "Place or coordinates", Modifier.size(21.dp), tint = c.onSurfaceVariant)
        Text("Search places", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun PhoneBadge(image: ImageVector, color: Color) {
    Box(Modifier.size(30.dp).background(color, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        WayIcon(image, null, Modifier.size(20.dp), Color.White)
    }
}

// Horizontal drag reveals the same confirmed deletion as the accessible action.
@Composable
internal fun PhoneSavedRow(item: Entry, subtitle: String, title: String, enabled: Boolean,
                           delete: (() -> Unit)?, load: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var revealed by remember(item) { mutableStateOf(false) }
    var drag by remember(item) { mutableFloatStateOf(0f) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val slide by animateFloatAsState(if (revealed) 1f else 0f, tween(LocalOptions.current.duration), label = "Reveal")
    val onDelete by rememberUpdatedState(delete)
    val remove = "Delete " + item.name
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))) {
        if (delete != null && (revealed || slide > 0f || drag != 0f)) {
            Box(Modifier.matchParentSize().background(Color(0xffda3038)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.width(84.dp).fillMaxHeight().clickable { revealed = false; delete() },
                    contentAlignment = Alignment.Center) { Text("Delete", color = Color.White) }
            }
        }
        val swipe = if (delete == null) Modifier else Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(remove) { onDelete?.invoke(); true })
        }.pointerInput(item, rtl, revealed) {
            detectHorizontalDragGestures(onDragCancel = { drag = 0f }, onDragEnd = {
                val open = (if (revealed) 1f else 0f) + drag
                drag = 0f
                revealed = open >= .45f
            }) { event, delta ->
                event.consume()
                drag = (drag + (if (rtl) delta else -delta) / 84.dp.toPx())
                    .coerceIn(if (revealed) -1f else 0f, if (revealed) 0f else 1f)
            }
        }
        Row(Modifier.fillMaxWidth().offset { IntOffset((-84.dp.toPx() * (slide + drag).coerceIn(0f,1f)).roundToInt(),0) }
            .background(c.surface).then(swipe).clickable(enabled = enabled || revealed) {
                if (revealed) revealed = false else load()
            }.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PhoneBadge(if (item.route) Icons.Rounded.Route else Icons.Rounded.Place,
                if (item.route) Color(0xff7655d6) else Color(0xff007aff))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, fontSize = 13.sp, color = c.onSurfaceVariant)
            }
            WayIcon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp), c.outline)
        }
    }
}

@Composable
internal fun WayDialog(onDismissRequest: () -> Unit, title: @Composable () -> Unit,
                       text: @Composable () -> Unit, confirmButton: @Composable () -> Unit,
                       dismissButton: (@Composable () -> Unit)? = null, sheet: Boolean = false, scrolls: Boolean = false) {
    if (!LocalOptions.current.appleUI) {
        AlertDialog(onDismissRequest, confirmButton, title = title, text = text, dismissButton = dismissButton)
        return
    }
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var distance by remember { mutableFloatStateOf(0f) }
        val offset by animateFloatAsState(distance, if (LocalOptions.current.duration == 0) snap()
            else spring(.9f, 1000f), label = "Sheet")
        val close by rememberUpdatedState(onDismissRequest)
        Box(Modifier.fillMaxSize().imePadding().padding(14.dp),
            contentAlignment = if (sheet) Alignment.BottomCenter else Alignment.Center) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { close() } })
            Surface(Modifier.widthIn(max = if (sheet) 510.dp else 325.dp).fillMaxWidth()
                .offset { IntOffset(0, offset.roundToInt()) }
                .then(if (sheet) Modifier.fillMaxHeight(.88f) else Modifier),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(if (sheet) 28.dp else 23.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val handle = if (!sheet) Modifier else Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures(onDragCancel = { distance = 0f }, onDragEnd = {
                            if (distance > 66.dp.toPx()) close()
                            distance = 0f
                        }) { event, amount ->
                            event.consume()
                            distance = (distance + amount).coerceAtLeast(0f)
                        }
                    }
                    Column(Modifier.fillMaxWidth().then(handle), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (sheet) Box(Modifier.padding(top = 10.dp).size(38.dp, 5.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(.24f), CircleShape))
                        Box(Modifier.padding(top = 18.dp, bottom = 10.dp, start = 18.dp, end = 18.dp)) {
                            ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center), title)
                        }
                    }
                    val scroll = if (sheet || scrolls) Modifier else Modifier.verticalScroll(rememberScrollState())
                    Box(Modifier.weight(1f, fill = false).then(scroll).padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                    }
                    HorizontalDivider()
                    Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                        if (dismissButton != null) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { dismissButton() }
                            VerticalDivider(Modifier.fillMaxHeight())
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { confirmButton() }
                    }
                }
            }
        }
    }
}
