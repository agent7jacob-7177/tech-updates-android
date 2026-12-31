package com.code7.techupdates.ui.theme

import androidx.compose.ui.graphics.Color

// Brand
val Indigo600 = Color(0xFF4F46E5)
val Indigo100 = Color(0xFFE0E7FF)
val Indigo200 = Color(0xFFC7D2FE)
val Indigo900 = Color(0xFF1E1B4B)
val IndigoLight = Color(0xFF8B85FF)
val IndigoDeep = Color(0xFF1E1A6B)
val Indigo50 = Color(0xFFEEF2FF)

// Light neutrals (`.phone.light` in docs/design/redesign/main.html)
val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurface2 = Color(0xFFF1F5F9)
val LightLine = Color(0xFFE2E8F0)
val LightText = Color(0xFF0F172A)
val LightMuted = Color(0xFF55627A)
val LightFaint = Color(0xFF7A879C)

// Dark neutrals (`.phone`)
val DarkBackground = Color(0xFF0B0D12)
val DarkSurface = Color(0xFF12151C)
val DarkSurface2 = Color(0xFF191D27)
val DarkLine = Color(0xFF232836)
val DarkText = Color(0xFFE8EAF0)
val DarkMuted = Color(0xFF9BA3B7)
val DarkFaint = Color(0xFF737B91)

// Tertiary (teal)
val Teal50 = Color(0xFFF0FDFA)
val Teal100 = Color(0xFFCCFBF1)
val Teal200 = Color(0xFF99F6E4)
val Teal400 = Color(0xFF2DD4BF)
val Teal700 = Color(0xFF0F766E)
val Teal900 = Color(0xFF134E4A)
val Teal950 = Color(0xFF042F2E)

// Error (rose)
val Rose50 = Color(0xFFFFF1F2)
val Rose100 = Color(0xFFFFE4E6)
val Rose400 = Color(0xFFFB7185)
val Rose700 = Color(0xFFBE123C)
val Rose900 = Color(0xFF881337)
val Rose950 = Color(0xFF4C0519)

val Ink = Color(0xFF020617)
val Black = Color(0xFF000000)

// "Hot" story points (web `--hot`)
val HotLight = Color(0xFFC2410C)
val HotDark = Color(0xFFFB923C)

// Comment thread rails, one per nesting level (indigo, teal, amber, rose, sky, lime)
val RailsLight =
    listOf(
        Color(0xFF6366F1),
        Color(0xFF0D9488),
        Color(0xFFD97706),
        Color(0xFFE11D48),
        Color(0xFF0284C7),
        Color(0xFF65A30D),
    )
val RailsDark =
    listOf(
        Color(0xFF818CF8),
        Color(0xFF2DD4BF),
        Color(0xFFFBBF24),
        Color(0xFFFB7185),
        Color(0xFF38BDF8),
        Color(0xFFA3E635),
    )

// Own topics (docs/TOPICS_PLAN.md, rule 9), taking turns in the order they were added
val OwnTopicsLight = listOf(Color(0xFF9333EA), Color(0xFFBE185D))
val OwnTopicsDark = listOf(Color(0xFFC084FC), Color(0xFFF472B6))
