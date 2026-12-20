package dev.mynk.waymark

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import dev.chrisbanes.haze.*
import kotlin.math.*

internal enum class Palette(val title: String, val deep: Color, val glow: Color, val edge: Color, val paper: Color) {
    OBSIDIAN("Obsidian", Color(0xff080f12), Color(0xff64f4c6), Color(0xff93f9e5), Color(0xff006b57)),
    NEBULA("Nebula", Color(0xff110e20), Color(0xffc3a4ff), Color(0xffffbadc), Color(0xff6137ac)),
    SOLAR("Solar", Color(0xff17100e), Color(0xffff995c), Color(0xffffd28f), Color(0xffa33808)),
    GLACIER("Glacier", Color(0xff081526), Color(0xff89c6ff), Color(0xffa7eaff), Color(0xff095dbe)),
    AURORA("Aurora", Color(0xff061522), Color(0xff54dcff), Color(0xff57f9af), Color(0xff006480))
}
internal val Options.palette get() =
    Palette.entries.getOrElse(if (appleUI) appleAccent else accent) { Palette.NEBULA }
internal val numberFont: FontFamily
    @Composable get() = if (LocalOptions.current.appleUI) FontFamily.SansSerif else Digits
internal val LocalAppDark = compositionLocalOf { false }
internal val LocalOptions = staticCompositionLocalOf<Options> { error("Missing preferences") }
internal val LocalGlass = compositionLocalOf<HazeState?> { null }

@OptIn(ExperimentalTextApi::class)
private fun family(id: Int) = FontFamily(listOf(400,500,600,700).map { w ->
    Font(id, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
})
internal val Display = family(R.font.spacegrotesk)
internal val Digits = family(R.font.jetbrainsmono)
private val type = Typography(
    headlineLarge = TextStyle(fontFamily = Display, fontSize = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    titleLarge = TextStyle(fontFamily = Display, fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = Display, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelLarge = TextStyle(fontFamily = Display, fontSize = 14.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = Display, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = Display, fontSize = 16.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Display, fontSize = 15.sp, lineHeight = 20.sp)
)

@Composable
internal fun Studio(o: Options, dark: Boolean, body: @Composable () -> Unit) {
    val p = o.palette
    val phone = o.appleUI
    val ink = if (phone) { if (dark) Color.White else Color(0xff101014) } else if (dark) Color(0xfff4f8fb) else Color(0xff111b2a)
    val key = if (phone) p.appleTint(dark) else if (dark) p.glow else p.paper
    val bg = if (phone) {
        if (!dark) Color(0xfff2f2f7) else if (o.oled) Color.Black else Color(0xff0a0a0c)
    } else if (!dark) lerp(Color.White, p.paper, .052f) else if (o.oled) Color.Black else p.deep
    val panel = if (phone && dark) Color(0xff1c1c1e) else if (dark) lerp(bg, Color.White, .055f) else Color.White
    val raised = if (phone) { if (dark) Color(0xff303034) else Color(0xffe8e8ed) } else lerp(panel, ink, if (dark) .078f else .055f)
    val tint = lerp(panel, key, if (dark) .15f else .105f)
    val sub = if (phone) { if (dark) Color(0xffb6b6be) else Color(0xff62626c) } else lerp(ink, bg, if (dark) .27f else .32f)
    val onKey = if (dark) Color(0xff081318) else Color.White
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        background = bg, onBackground = ink, primary = key, onPrimary = onKey,
        primaryContainer = tint, onPrimaryContainer = key, secondaryContainer = tint, onSecondaryContainer = key,
        surface = panel, surfaceContainer = raised, surfaceContainerHigh = raised, surfaceContainerHighest = raised,
        surfaceTint = key, onSurface = ink, surfaceVariant = raised, onSurfaceVariant = sub,
        secondary = key, onSecondary = onKey, outline = sub.copy(alpha = .7f),
        outlineVariant = ink.copy(alpha = .12f), error = if (dark) Color(0xffff8988) else Color(0xffb22137))
    CompositionLocalProvider(LocalOptions provides o, LocalAppDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = if (phone) appleType else type,
            shapes = if (phone) Shapes(small = RoundedCornerShape(11.dp), medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(24.dp)) else Shapes(medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(30.dp)), content = body)
    }
}

@Composable
internal fun feedback(): () -> Unit {
    val options = LocalOptions.current
    val haptic = LocalHapticFeedback.current
    return { if (options.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
}

// Only the two large overlays sample the native map. Smaller tools use an edge highlight.
@OptIn(ExperimentalHazeApi::class)
@Composable
internal fun Glass(modifier: Modifier = Modifier, radius: Int = 26, blur: Boolean = false,
                   content: @Composable BoxScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val o = LocalOptions.current
    val dark = c.background.luminance() < .5f
    val source = LocalGlass.current
    val strength = (o.opacity.coerceIn(60,100) / 100f)
    val shape = RoundedCornerShape(if (o.appleUI && radius == 26) 17.dp else radius.dp)
    val base = if (o.appleUI) c.surface else if (dark) lerp(c.background, c.surface, .68f) else c.surface
    val fill = base.copy(alpha = strength)
    // When sampling the map isn't possible, keep sharp map labels behind the text subdued.
    val fallback = base.copy(alpha = .8f + strength * .2f)
    val panel = if (blur && source != null && Build.VERSION.SDK_INT >= 31 && o.frost > 0) {
        Modifier.hazeEffect(source, HazeStyle(backgroundColor = base, tint = HazeTint(fill),
            blurRadius = o.frost.dp, noiseFactor = .015f, fallbackTint = HazeTint(fallback))) {
            inputScale = HazeInputScale.Auto
        }
    } else Modifier.background(fallback)
    if (o.appleUI) {
        Box(modifier.shadow(8.dp, shape).clip(shape).then(panel)
            .border(.75.dp, Brush.verticalGradient(listOf(Color.White.copy(if (dark) .26f else .95f),
                c.onSurface.copy(.07f))), shape), content = content)
        return
    }
    val border = Brush.linearGradient(listOf(Color.White.copy(if (dark) .28f else .95f),
        c.onSurface.copy(.08f), c.primary.copy(.20f)))
    Box(modifier.shadow(9.dp, shape, ambientColor = Color.Black.copy(.38f),
        spotColor = Color.Black.copy(.4f)).clip(shape).then(panel)
        .background(Brush.linearGradient(listOf(c.primary.copy(.056f), Color.Transparent, c.onSurface.copy(.028f))))
        .border(1.dp, border, shape), content = content)
}

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier) {
    if (LocalOptions.current.appleUI) {
        Text(text.uppercase(), modifier, color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = .35.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        return
    }
    Text(text.uppercase(), modifier, color = MaterialTheme.colorScheme.primary, fontFamily = Digits,
        fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.35.sp, maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}

@Composable
fun Choices(labels: List<String>, selected: Int, icons: List<ImageVector> = emptyList(), change: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val o = LocalOptions.current
    val tick = feedback()
    if (o.appleUI) {
        PhoneSegments(labels, selected, icons, change)
        return
    }
    val index by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), tween(o.duration), label = "Selection")
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
        .background(c.onSurface.copy(.065f)).padding(4.dp)) {
        val width = maxWidth / labels.size
        if (selected >= 0) Box(Modifier.matchParentSize().drawBehind {
            val slot = size.width / labels.size
            val x = if (layoutDirection == LayoutDirection.Rtl) labels.lastIndex - index else index
            drawRoundRect(c.primary.copy(alpha = .18f), Offset(x * slot,0f),
                androidx.compose.ui.geometry.Size(slot, size.height),
                androidx.compose.ui.geometry.CornerRadius(13.dp.toPx()))
        })
        Row {
            labels.forEachIndexed { i, label ->
                val active = selected == i
                val color by animateColorAsState(if (active) c.primary else c.onSurfaceVariant,
                    tween(o.duration), label = "Tab ink")
                Row(Modifier.width(width).heightIn(min = 40.dp).clip(RoundedCornerShape(13.dp))
                    .semantics { this.selected = active; role = Role.Tab }
                    .clickable { if (!active) { tick(); change(i) } }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (i in icons.indices && width > 88.dp) {
                        WayIcon(icons[i], null, Modifier.size(17.dp), tint = color)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun Dock(m: Planner, playing: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tick = feedback()
    if (m.options.appleUI) {
        PhoneDock(m, playing, modifier)
        return
    }
    Glass(modifier.widthIn(max = 372.dp).fillMaxWidth(), radius = 32) {
        Row(Modifier.padding(5.dp)) {
            listOf("Map" to Icons.Rounded.Explore, "Saved" to Icons.Rounded.Bookmarks,
                "Settings" to Icons.Rounded.Tune).forEachIndexed { index, (title, icon) ->
                val active = m.tab == index
                val bg by animateColorAsState(if (active) c.primary.copy(.16f) else Color.Transparent,
                    tween(m.options.duration), label = "Navigation")
                val fg = if (active) c.primary else c.onSurfaceVariant
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(bg)
                    .semantics { selected = active; role = Role.Tab }.clickable {
                        if (!active) { tick(); m.tab = index }
                    }, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Box {
                        WayIcon(icon, null, Modifier.size(19.dp), tint = fg)
                        if (index == 0 && playing) Box(Modifier.align(Alignment.TopEnd).size(7.dp)
                            .background(c.primary, CircleShape))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(title, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun Contours() {
    if (LocalOptions.current.appleUI) return
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
        val origin = Offset(size.width * .83f, size.height * .14f)
        drawRect(Brush.radialGradient(listOf(c.primary.copy(.16f), Color.Transparent), origin, size.height))
        for (n in 1..18) {
            val path = Path()
            for (step in 0..100) {
                val a = step * 2f * PI.toFloat() / 100f
                val r = (n * 8 + 7).dp.toPx() * (1 + .12f * cos(3 * a + n * .045f) + .06f * sin(5 * a))
                val x = origin.x + 1.45f * r * cos(a)
                val y = origin.y + r * sin(a)
                if (step == 0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            drawPath(path, c.primary.copy(.14f - n * .007f), style = Stroke(.8.dp.toPx()))
        }
    }
}

@Composable
internal fun Action(title: String, icon: ImageVector, modifier: Modifier, enabled: Boolean = true,
                    danger: Boolean = false, secondary: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val palette = LocalOptions.current.palette
    val tick = feedback()
    val phone = LocalOptions.current.appleUI
    val base = when {
        !enabled -> c.onSurface.copy(.08f)
        phone && danger -> Color(0xffd92536)
        phone && !secondary -> palette.appleTint(false)
        danger -> c.error.copy(.18f)
        secondary -> c.primaryContainer
        else -> c.primary
    }
    val fg = when {
        !enabled -> c.onSurface.copy(.44f)
        phone && !secondary -> Color.White
        danger -> c.error
        secondary -> c.primary
        else -> c.onPrimary
    }
    val end = if (phone || base != c.primary) base else if (c.background.luminance() < .5f) palette.edge
        else lerp(base, Color.Black, .18f)
    Row(modifier.heightIn(min = if (phone) 50.dp else 54.dp).clip(RoundedCornerShape(if (phone) 15.dp else 18.dp))
        .background(Brush.horizontalGradient(listOf(base, end)))
        .clickable(enabled = enabled, role = Role.Button) { tick(); onClick() }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        WayIcon(icon, null, Modifier.size(if (secondary) 18.dp else 23.dp), tint = fg)
        Spacer(Modifier.width(6.dp))
        Text(title, color = fg, fontFamily = if (phone) FontFamily.SansSerif else Display,
            fontWeight = if (phone) FontWeight.SemiBold else FontWeight.Bold, fontSize = if (phone) 16.sp else 15.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
