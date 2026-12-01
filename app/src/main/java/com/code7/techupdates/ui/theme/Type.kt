@file:OptIn(ExperimentalTextApi::class)

package com.code7.techupdates.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.code7.techupdates.R

private val Weights =
    listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
        FontWeight.ExtraBold,
    )

private fun variableFamily(
    @FontRes font: Int,
) = FontFamily(
    Weights.map {
        Font(font, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

/** UI text. */
val InterFamily = variableFamily(R.font.inter)

/** Metadata and code. */
val MonoFamily = variableFamily(R.font.jetbrains_mono)

private fun inter(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit,
    letterSpacing: TextUnit = 0.sp,
) = TextStyle(
    fontFamily = InterFamily,
    fontSize = size,
    fontWeight = weight,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

val Typography =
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

private val Meta = mono(11.sp, FontWeight.Medium)
private val MetaStrong = mono(11.sp, FontWeight.SemiBold)
private val Code = mono(12.5.sp, FontWeight.Medium, lineHeight = 1.5.em)
private val Rank = mono(12.sp, FontWeight.SemiBold)
private val Tag = mono(10.sp, FontWeight.SemiBold)

/** Metadata: domains, points, ages. */
val Typography.meta: TextStyle get() = Meta

/** Emphasised metadata. */
val Typography.metaStrong: TextStyle get() = MetaStrong

/** Code, inline and in blocks. */
val Typography.code: TextStyle get() = Code

/** The number in a story row's rank column. */
internal val Typography.rank: TextStyle get() = Rank

/** Topic tags. */
internal val Typography.tag: TextStyle get() = Tag
