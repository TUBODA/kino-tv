package com.kino.tv.core.network

/**
 * Formats RFC-compliant Jellyfin `Authorization: MediaBrowser ...` headers.
 * Handles special characters, quotes, and control characters in Android TV device model names
 * so authentication never fails with HTTP 400/401 on Jellyfin 10.9–10.11+.
 */
object JellyfinAuthHeader {

    const val CLIENT_NAME = "Kino"

    fun build(
        deviceName: String,
        deviceId: String,
        version: String,
        accessToken: String? = null
    ): String {
        val parts = mutableListOf(
            "Client=\"${sanitize(CLIENT_NAME)}\"",
            "Device=\"${sanitize(deviceName.ifBlank { "Android TV" })}\"",
            "DeviceId=\"${sanitize(deviceId.ifBlank { "kino-tv-unknown" })}\"",
            "Version=\"${sanitize(version.ifBlank { "0.1.0" })}\""
        )
        if (!accessToken.isNullOrBlank()) {
            parts += "Token=\"${sanitize(accessToken)}\""
        }
        return "MediaBrowser ${parts.joinToString(", ")}"
    }

    internal fun sanitize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when {
                ch == '"' || ch == '\\' || ch == ',' -> sb.append(' ')
                ch.code < 0x20 || ch.code == 0x7F -> continue
                ch.code > 0x7E -> {
                    // Percent-encode non-ASCII bytes for strict HTTP header compatibility
                    val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                    for (b in bytes) {
                        sb.append('%')
                        sb.append(((b.toInt() shr 4) and 0xF).toString(16).uppercase())
                        sb.append((b.toInt() and 0xF).toString(16).uppercase())
                    }
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }
}
