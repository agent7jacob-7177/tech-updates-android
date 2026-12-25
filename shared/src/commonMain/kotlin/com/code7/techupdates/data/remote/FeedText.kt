package com.code7.techupdates.data.remote

import com.code7.techupdates.domain.decodeHtmlEntities

// Bytes and entities of a feed to text. Kotlin has no common charset library, so the few encodings feeds use
// are decoded here.

private val Entity = Regex("""&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[a-zA-Z][a-zA-Z0-9]{1,8});""")

/** The HTML names of U+00A0 to U+00FF, in order. */
private val Latin1Names =
    (
        "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 " +
            "acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde " +
            "Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve Oacute " +
            "Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute acirc atilde " +
            "auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute " +
            "ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml"
    ).split(' ')

/** HTML names outside Latin-1 that headlines use, each with its code point. */
private val PunctuationEntities =
    (
        "OElig=152 oelig=153 Scaron=160 scaron=161 ensp=2002 emsp=2003 thinsp=2009 ndash=2013 mdash=2014 " +
            "lsquo=2018 rsquo=2019 sbquo=201a ldquo=201c rdquo=201d bdquo=201e dagger=2020 Dagger=2021 " +
            "bull=2022 hellip=2026 permil=2030 prime=2032 Prime=2033 lsaquo=2039 rsaquo=203a euro=20ac " +
            "trade=2122 larr=2190 rarr=2192 minus=2212"
    ).split(' ').associate { it.substringBefore('=') to it.substringAfter('=').toInt(radix = 16) }

private object Code {
    /** windows-1252 for the bytes 0x80 to 0x9F; its five unused bytes keep their own value. */
    const val WINDOWS_1252 =
        "\u20AC\u0081\u201A\u0192\u201E\u2026\u2020\u2021\u02C6\u2030\u0160\u2039\u0152\u008D\u017D\u008F" +
            "\u0090\u2018\u2019\u201C\u201D\u2022\u2013\u2014\u02DC\u2122\u0161\u203A\u0153\u009D\u017E\u0178"

    const val C1_FIRST = 0x80
    const val C1_LAST = 0x9F
    const val LATIN1_FIRST = 0xA0
    const val BYTE_MASK = 0xFF
    const val BYTE_BITS = 8
    const val HEX = 16
}

/**
 * [text] with XML, numeric and HTML named entities resolved, once; unknown ones stay as written. Numbers
 * 128 to 159 are read as windows-1252, as browsers do.
 */
internal fun decodeFeedEntities(text: String): String =
    if ('&' !in text) {
        text
    } else {
        Entity.replace(text) { match -> decodeOne(match.groupValues[1]) ?: decodeHtmlEntities(match.value) }
    }

/** The entities [decodeHtmlEntities] does not know, or null. */
private fun decodeOne(body: String): String? {
    val number =
        when {
            body.startsWith("#x", ignoreCase = true) -> body.drop(2).toIntOrNull(Code.HEX)
            body.startsWith("#") -> body.drop(1).toIntOrNull()
            else -> null
        }
    val code =
        when {
            number != null -> Code.WINDOWS_1252.getOrNull(number - Code.C1_FIRST)?.code

            // Plain space for &nbsp;, like the rest of the app.
            body == "nbsp" -> null

            else -> PunctuationEntities[body] ?: latin1(body)
        }
    return code?.toChar()?.toString()
}

private fun latin1(name: String): Int? = Latin1Names.indexOf(name).takeIf { it >= 0 }?.plus(Code.LATIN1_FIRST)

private val HeaderCharset = Regex("""charset\s*=\s*["']?([A-Za-z0-9._:-]+)""", RegexOption.IGNORE_CASE)
private val DeclaredCharset = Regex("""^\s*<\?xml[^>]*?encoding\s*=\s*["']([A-Za-z0-9._:-]+)""")

private object Declaration {
    /** The XML declaration is looked for in this much of the document. */
    const val BYTES = 200
}

private val Utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
private val Utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
private val Utf16BeBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte())

private val SingleByte = setOf("iso-8859-1", "latin1", "windows-1252", "cp1252", "us-ascii")

/**
 * The text of a feed. The encoding is taken from the byte order mark, else [contentType], else the XML
 * declaration, else UTF-8. UTF-8, UTF-16 and windows-1252 (also for ISO-8859-1 and ASCII) are known; any
 * other label is read as UTF-8.
 */
internal fun decodeFeedBytes(
    body: ByteArray,
    contentType: String?,
): String {
    fun starts(prefix: ByteArray) = body.size >= prefix.size && prefix.indices.all { body[it] == prefix[it] }
    return when {
        starts(Utf8Bom) -> body.decodeToString(Utf8Bom.size)
        starts(Utf16LeBom) -> decodeUtf16(body, Utf16LeBom.size, bigEndian = false)
        starts(Utf16BeBom) -> decodeUtf16(body, Utf16BeBom.size, bigEndian = true)
        else -> decodeLabelled(body, labelOf(body, contentType))
    }
}

private fun labelOf(
    body: ByteArray,
    contentType: String?,
): String {
    val fromHeader = contentType?.let { HeaderCharset.find(it) }
    val match = fromHeader ?: DeclaredCharset.find(body.decodeToString(0, minOf(body.size, Declaration.BYTES)))
    return match
        ?.groupValues
        ?.get(1)
        ?.lowercase()
        .orEmpty()
}

private fun decodeLabelled(
    body: ByteArray,
    label: String,
): String =
    when (label) {
        in SingleByte -> decodeWindows1252(body)
        "utf-16le" -> decodeUtf16(body, 0, bigEndian = false)
        "utf-16be" -> decodeUtf16(body, 0, bigEndian = true)
        else -> body.decodeToString()
    }

private fun decodeWindows1252(body: ByteArray): String =
    CharArray(body.size) { i ->
        val byte = body[i].toInt() and Code.BYTE_MASK
        Code.WINDOWS_1252.getOrNull(byte - Code.C1_FIRST) ?: byte.toChar()
    }.concatToString()

private fun decodeUtf16(
    body: ByteArray,
    from: Int,
    bigEndian: Boolean,
): String =
    CharArray((body.size - from) / 2) { i ->
        val first = body[from + 2 * i].toInt() and Code.BYTE_MASK
        val second = body[from + 2 * i + 1].toInt() and Code.BYTE_MASK
        val high = if (bigEndian) first else second
        val low = if (bigEndian) second else first
        ((high shl Code.BYTE_BITS) or low).toChar()
    }.concatToString()
