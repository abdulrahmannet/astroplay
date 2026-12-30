package net.abdulrahman.astroplay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** Abdulrahman Studio brand: Warm Sandstone (light, default) / Desert Dusk (dark). */
data class Palette(
    val bg: Color, val surface: Color, val surfaceAlt: Color, val border: Color,
    val text: Color, val highlight: Color, val muted: Color,
    val accent: Color, val accentText: Color, val secondary: Color, val success: Color,
    val pressed: Color, val onPressed: Color, val dark: Boolean,
)

val LightPal = Palette(
    Color(0xFFF6F1E9), Color(0xFFFBF8F3), Color(0xFFE7D4B5), Color(0xFFD6C5AE),
    Color(0xFF2D221B), Color(0xFF5A3E2B), Color(0xFF786858),
    Color(0xFFC9794A), Color(0xFFFBF8F3), Color(0xFFA68B6B), Color(0xFF7A846A),
    Color(0xFF5A3E2B), Color(0xFFFBF8F3), false,
)
val DarkPal = Palette(
    Color(0xFF20212B), Color(0xFF292A36), Color(0xFF2D4354), Color(0xFF534145),
    Color(0xFFF5EFE6), Color(0xFFFED7A5), Color(0xFFB8B4AC),
    Color(0xFFFED7A5), Color(0xFF20212B), Color(0xFF9E6752), Color(0xFF8B9382),
    Color(0xFF9E6752), Color(0xFFF5EFE6), true,
)

val LocalPalette = staticCompositionLocalOf { LightPal }

val ExoFamily = FontFamily(Font(R.font.exo2_regular, FontWeight.Normal), Font(R.font.exo2_semibold, FontWeight.SemiBold))
val ArFamily = FontFamily(Font(R.font.scheherazade_regular, FontWeight.Normal), Font(R.font.scheherazade_bold, FontWeight.Bold))
val MonoFamily = FontFamily(Font(R.font.jbmono_regular, FontWeight.Normal))

@Composable
fun AstroPlayTheme(content: @Composable () -> Unit) {
    val dark = when (Settings.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val pal = if (dark) DarkPal else LightPal
    val dir = if (Settings.lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val w = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
    val scheme = if (dark) darkColorScheme(
        primary = pal.accent, onPrimary = pal.accentText, background = pal.bg, onBackground = pal.text,
        surface = pal.surface, onSurface = pal.text, surfaceVariant = pal.surfaceAlt, onSurfaceVariant = pal.muted,
        secondary = pal.secondary, outline = pal.border,
    ) else lightColorScheme(
        primary = pal.accent, onPrimary = pal.accentText, background = pal.bg, onBackground = pal.text,
        surface = pal.surface, onSurface = pal.text, surfaceVariant = pal.surfaceAlt, onSurfaceVariant = pal.muted,
        secondary = pal.secondary, outline = pal.border,
    )
    CompositionLocalProvider(LocalPalette provides pal, LocalLayoutDirection provides dir) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

enum class Ty { Title, Heading, Body, Label, Small, Tiny }

/**
 * Brand typography with a clear hierarchy: screen title 22sp, card title 17sp, body 14sp, label 13sp, small 11.5sp, tiny 10sp
 * (Arabic is drawn ~7% larger because Scheherazade New has a smaller x-height than Exo 2). Exo 2 (EN) / Scheherazade New (AR) /
 * JetBrains Mono (technical text, always left-to-right).
 */
@Composable
fun Txt(
    text: String, ty: Ty = Ty.Body, modifier: Modifier = Modifier, color: Color = LocalPalette.current.text,
    mono: Boolean = false, bold: Boolean = false, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null,
) {
    val ar = Settings.lang == "ar"
    val base = when (ty) { Ty.Title -> 22f; Ty.Heading -> 17f; Ty.Body -> 14f; Ty.Label -> 13f; Ty.Small -> 11.5f; Ty.Tiny -> 10f }
    val size = if (ar && !mono) base * 1.07f else base
    val family = if (mono) MonoFamily else if (ar) ArFamily else ExoFamily
    BasicText(
        text, modifier,
        style = TextStyle(
            color = color, fontFamily = family, fontSize = (if (mono) size * 0.9f else size).sp,
            lineHeight = (size * (if (ar && !mono) 1.7f else 1.45f)).sp,
            fontWeight = if (bold || ty == Ty.Title || ty == Ty.Heading) FontWeight.SemiBold else FontWeight.Normal,
            textDirection = if (mono) TextDirection.Ltr else TextDirection.Content, textAlign = align ?: TextAlign.Unspecified,
        ),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Ic(id: Int, modifier: Modifier = Modifier, tint: Color = LocalPalette.current.text, size: Dp = 22.dp) {
    Icon(painterResource(id), null, modifier.size(size), tint)
}

@Composable
fun PButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Int? = null, filled: Boolean = true, enabled: Boolean = true) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    val fg = if (filled) p.accentText else p.text
    Row(
        modifier.clip(shape)
            .then(if (filled) Modifier.background(if (enabled) p.accent else p.secondary) else Modifier.border(BorderStroke(1.dp, p.border), shape))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Ic(icon, tint = fg, size = 20.dp)
        Txt(text, Ty.Label, color = fg, bold = true)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, pad: Dp = 16.dp, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).background(p.surface).border(BorderStroke(1.dp, p.border), shape).padding(pad)) { content() }
}

@Composable
fun Seg(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, icons: Map<String, Int> = emptyMap()) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(999.dp)
    Row(Modifier.clip(shape).background(p.bg).border(BorderStroke(1.dp, p.border), shape).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            Row(
                Modifier.clip(shape).background(if (on) p.accent else Color.Transparent).clickable { onSelect(id) }.padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                icons[id]?.let { Ic(it, tint = if (on) p.accentText else p.muted, size = 18.dp) }
                Txt(label, Ty.Label, color = if (on) p.accentText else p.muted, bold = true)
            }
        }
    }
}

fun android.content.Context.findActivity(): android.app.Activity? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) { if (c is android.app.Activity) return c; c = c.baseContext }
    return null
}
