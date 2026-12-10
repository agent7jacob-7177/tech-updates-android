package com.code7.techupdates.domain

private object Percent {
    const val BYTE_MASK = 0xFF
    const val HEX_SHIFT = 4
    const val HEX_MASK = 0x0F
    const val HEX_DIGITS = "0123456789ABCDEF"
}

/**
 * `java.net.URLEncoder.encode(value, "UTF-8")` in pure Kotlin: keeps `A-Z a-z 0-9 . - * _`, turns
 * spaces into `+` and every other UTF-8 byte into `%XX` (upper-case hex). Locked by a parity test.
 */
fun urlEncode(value: String): String =
    buildString {
        for (byte in value.encodeToByteArray()) {
            val c = byte.toInt() and Percent.BYTE_MASK
            val ch = c.toChar()
            when {
                ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch in ".-*_" -> append(ch)
                ch == ' ' -> append('+')
                else -> append('%').append(hexDigit(c shr Percent.HEX_SHIFT)).append(hexDigit(c and Percent.HEX_MASK))
            }
        }
    }

private fun hexDigit(nibble: Int): Char = Percent.HEX_DIGITS[nibble]
