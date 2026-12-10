package com.code7.techupdates.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The weights the app uses, each an instance of the variable fonts (shared by both platforms' families). */
internal val FontWeights =
    listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
        FontWeight.ExtraBold,
    )

/** UI text (Inter). Android: font resource; iOS: Compose resource, loaded in composition. */
expect val InterFamily: FontFamily
    @Composable get

/** Metadata and code (JetBrains Mono). */
expect val MonoFamily: FontFamily
    @Composable get

private fun FontFamily.inter(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit,
    letterSpacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = this,
    fontSize = size,
    fontWeight = weight,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

/** The app's type scale (Inter), built once per font family. */
@Composable
fun rememberTypography(): Typography {
    val inter = InterFamily
    return remember(inter) { typography(inter) }
}

private fun typography(family: FontFamily) =
    with(family) {
        Typography(
            displayLarge = inter(48.sp, FontWeight.ExtraBold, 1.12.em, (-1).sp),
            displayMedium = inter(40.sp, FontWeight.ExtraBold, 1.14.em, (-0.8).sp),
            displaySmall = inter(34.sp, FontWeight.ExtraBold, 1.16.em, (-0.7).sp),
            headlineLarge = inter(30.sp, FontWeight.ExtraBold, 1.18.em, (-0.6).sp),
            headlineMedium = inter(27.sp, FontWeight.ExtraBold, 1.18.em, (-0.55).sp),
            // Reader title.
            headlineSmall = inter(24.sp, FontWeight.ExtraBold, 1.18.em, (-0.5).sp),
            // Screen titles.
            titleLarge = inter(20.sp, FontWeight.ExtraBold, 1.3.em, (-0.4).sp),
            // Story title.
            titleMedium = inter(15.sp, FontWeight.SemiBold, 1.32.em, (-0.15).sp),
            titleSmall = inter(14.sp, FontWeight.SemiBold, 1.35.em),
            // Reader body.
            bodyLarge = inter(15.5.sp, FontWeight.Normal, 1.62.em),
            // Comment body.
            bodyMedium = inter(13.5.sp, FontWeight.Normal, 1.5.em),
            bodySmall = inter(12.sp, FontWeight.Normal, 1.4.em),
            // Segments and buttons.
            labelLarge = inter(13.sp, FontWeight.SemiBold, 1.35.em),
            // Chips.
            labelMedium = inter(12.sp, FontWeight.SemiBold, 1.35.em),
            // Bottom bar.
            labelSmall = inter(10.5.sp, FontWeight.SemiBold, 1.35.em),
        )
    }

@Composable
private fun mono(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit = 1.32.em,
    letterSpacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = MonoFamily,
    fontSize = size,
    fontWeight = weight,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

/** Metadata: domains, points, ages. */
val Typography.meta: TextStyle
    @Composable get() = mono(11.sp, FontWeight.Medium)

/** Emphasised metadata. */
val Typography.metaStrong: TextStyle
    @Composable get() = mono(11.sp, FontWeight.SemiBold)

/** Code, inline and in blocks. */
val Typography.code: TextStyle
    @Composable get() = mono(12.5.sp, FontWeight.Medium, lineHeight = 1.5.em)

/** The number in a story row's rank column. */
internal val Typography.rank: TextStyle
    @Composable get() = mono(12.sp, FontWeight.SemiBold)

/** Topic tags. */
internal val Typography.tag: TextStyle
    @Composable get() = mono(10.sp, FontWeight.SemiBold)
