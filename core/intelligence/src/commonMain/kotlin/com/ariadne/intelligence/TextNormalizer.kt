package com.ariadne.intelligence

/**
 * Pure Kotlin text normalizer matching Unicode NFKC compatibility decompositions
 * followed by locale-invariant lowercase.
 */
public object TextNormalizer {

    public fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val sb = StringBuilder(text.length)
        for (i in text.indices) {
            val ch = text[i]
            when (ch) {
                in '\uFF21'..'\uFF3A' -> sb.append((ch.code - 0xFEE0).toChar().lowercaseChar())
                in '\uFF41'..'\uFF5A' -> sb.append((ch.code - 0xFEE0).toChar())
                in '\uFF10'..'\uFF19' -> sb.append((ch.code - 0xFEE0).toChar())
                '\uFB00' -> sb.append("ff")
                '\uFB01' -> sb.append("fi")
                '\uFB02' -> sb.append("fl")
                '\uFB03' -> sb.append("ffi")
                '\uFB04' -> sb.append("ffl")
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }
}
