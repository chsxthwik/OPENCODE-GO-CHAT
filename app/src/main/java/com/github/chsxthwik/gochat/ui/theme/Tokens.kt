package com.github.chsxthwik.gochat.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * GoChat design tokens. Dark-only. Depth comes from stepped neutral surfaces,
 * not outlines; amber is reserved for the primary action and active state.
 */
object GoColors {
    // surfaces, deepest to most raised
    val Bg = Color(0xFF0E0E10)          // app canvas
    val Surface = Color(0xFF17171A)     // sheets, composer, drawer rows
    val SurfaceHigh = Color(0xFF212125) // fields, user bubble, chips
    val SurfaceTop = Color(0xFF2B2B30)  // pressed / raised on raised

    // hairlines, used sparingly (code blocks, tables, dividers)
    val Line = Color(0x14FFFFFF)
    val LineStrong = Color(0x24FFFFFF)

    // text
    val Text = Color(0xFFEDEDEF)
    val TextDim = Color(0xFFA0A0A8)
    val TextFaint = Color(0xFF6C6C75)

    // accent
    val Accent = Color(0xFFF0A63A)
    val AccentSoft = Color(0x1FF0A63A)
    val OnAccent = Color(0xFF1C1305)

    // semantic
    val Error = Color(0xFFEF5B5B)
    val ErrorSoft = Color(0x1FEF5B5B)
    val Warn = Color(0xFFE3B341)
    val WarnSoft = Color(0x1AE3B341)
    val Ok = Color(0xFF4CC38A)
    val Info = Color(0xFF6AA6F8)

    // code
    val CodeBg = Color(0xFF141417)
    val CodeText = Color(0xFFD6D6DE)

    // message roles
    val UserBubble = SurfaceHigh
}

/** Type scale. Sans for interface text; mono only for code and model ids. */
object GoType {
    private val sans = FontFamily.SansSerif
    private val mono = FontFamily.Monospace

    val Display = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.02).em, color = GoColors.Text)
    val Headline = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.01).em, color = GoColors.Text)
    val Title = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = GoColors.Text)
    val TitleSmall = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, color = GoColors.Text)

    val Body = TextStyle(fontFamily = sans, fontSize = 16.sp, lineHeight = 24.sp, color = GoColors.Text)
    val BodyDim = TextStyle(fontFamily = sans, fontSize = 15.sp, lineHeight = 21.sp, color = GoColors.TextDim)
    val BodySmall = TextStyle(fontFamily = sans, fontSize = 13.sp, lineHeight = 18.sp, color = GoColors.TextDim)

    // labels and meta: sans, tabular figures so times and counts don't jitter
    val Label = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, color = GoColors.Text)
    val LabelStrong = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, color = GoColors.Accent)
    val Caption = TextStyle(fontFamily = sans, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum", color = GoColors.TextFaint)
    val CaptionStrong = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum", color = GoColors.TextDim)
    val Overline = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.04.em, color = GoColors.TextFaint)

    val Mono = TextStyle(fontFamily = mono, fontSize = 14.sp, lineHeight = 20.sp, color = GoColors.Text)
    val MonoDim = TextStyle(fontFamily = mono, fontSize = 12.5.sp, lineHeight = 17.sp, color = GoColors.TextDim)
    val MonoAccent = TextStyle(fontFamily = mono, fontSize = 14.sp, lineHeight = 20.sp, color = GoColors.Accent)
    val Code = TextStyle(fontFamily = mono, fontSize = 13.sp, lineHeight = 20.sp, color = GoColors.CodeText)
    val Mark = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = GoColors.Accent)
}

/** Spacing grid; pick the nearest step instead of inventing a value. */
object GoSpace {
    val Xxs = 2.dp
    val Xs = 4.dp
    val S = 8.dp
    val Sm = 10.dp
    val M = 12.dp
    val L = 16.dp
    val Xl = 20.dp
    val Xxl = 28.dp
    val Huge = 36.dp
}

/** Corner radii. */
object GoShape {
    val Xs = 6.dp   // tags, inline chips
    val S = 10.dp   // small buttons
    val M = 14.dp   // fields, cards, code
    val L = 18.dp   // grouped settings, dialogs
    val Xl = 22.dp  // bubbles, composer
    val Pill = 100  // percent
}
