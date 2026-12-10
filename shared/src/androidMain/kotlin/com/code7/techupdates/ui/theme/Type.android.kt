@file:OptIn(ExperimentalTextApi::class)

package com.code7.techupdates.ui.theme

import androidx.annotation.FontRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.code7.techupdates.shared.R

private fun variableFamily(
    @FontRes font: Int,
) = FontFamily(
    FontWeights.map {
        Font(font, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

private val Inter = variableFamily(R.font.inter)
private val Mono = variableFamily(R.font.jetbrains_mono)

actual val InterFamily: FontFamily
    @Composable get() = Inter

actual val MonoFamily: FontFamily
    @Composable get() = Mono
