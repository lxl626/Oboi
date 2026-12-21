package com.oboi.anime.data

import java.net.URLDecoder

object TextCodec {
    private const val HEX = "0123456789ABCDEF"

    fun encodeComponent(value: String): String {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val sb = StringBuilder(bytes.size * 3)
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            val ch = code.toChar()
            if (code < 128 && (ch.isLetterOrDigit() || ch in "-_.~")) {
                sb.append(ch)
            } else {
                sb.append('%').append(HEX[(code shr 4) and 0xF]).append(HEX[code and 0xF])
            }
        }
        return sb.toString()
    }

    fun decodeComponent(value: String): String {
        return try {
            URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
