@file:OptIn(ExperimentalTextApi::class)

package com.code7.techupdates.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.inter
import com.code7.techupdates.resources.jetbrains_mono
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

@Composable
private fun variableFamily(font: FontResource) =
    FontFamily(
        FontWeights.map {
            Font(font, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        },
    )

actual val InterFamily: FontFamily
    @Composable get() = variableFamily(Res.font.inter)

actual val MonoFamily: FontFamily
    @Composable get() = variableFamily(Res.font.jetbrains_mono)
