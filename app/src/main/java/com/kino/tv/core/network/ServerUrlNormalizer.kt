package com.kino.tv.core.network

import java.net.URI

/**
 * Normalizes user-entered Jellyfin server addresses into ordered, deduplicated candidate base URLs.
 * Supports bare IPs (`192.168.1.50`), explicit ports (`192.168.1.50:8096`), reverse proxy subpaths
 * (`media.home.arpa/jellyfin/`), and full URLs without producing duplicate slashes.
 */
object ServerUrlNormalizer {

    const val DEFAULT_HTTP_PORT = 8096
    const val DEFAULT_HTTPS_PORT = 8920

    fun candidateUrls(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)

        val candidates = LinkedHashSet<String>()

        if (hasScheme) {
            val cleaned = cleanUrl(trimmed)
            if (cleaned != null) {
                candidates += cleaned
                // If user entered http://host without explicit port, also try :8096 fallback
                val uri = runCatching { URI(cleaned) }.getOrNull()
                if (uri != null && uri.port == -1) {
                    val fallbackPort = if (uri.scheme.equals("https", true)) DEFAULT_HTTPS_PORT else DEFAULT_HTTP_PORT
                    buildWithPort(uri, fallbackPort)?.let { candidates += it }
                }
            }
            return candidates.toList()
        }

        // No scheme provided: parse using synthetic http:// prefix
        val synthetic = runCatching { URI("http://$trimmed") }.getOrNull() ?: return emptyList()
        val host = synthetic.host ?: return emptyList()
        val path = normalizePath(synthetic.rawPath)
        val explicitPort = synthetic.port

        if (explicitPort != -1) {
            val schemeOrder = if (explicitPort == DEFAULT_HTTPS_PORT || explicitPort == 443) {
                listOf("https", "http")
            } else {
                listOf("http", "https")
            }
            for (scheme in schemeOrder) {
                candidates += formatBase(scheme, host, explicitPort, path)
            }
        } else {
            val isIpOrLocal = isLocalOrIpAddress(host)
            if (isIpOrLocal) {
                // LAN IPs overwhelmingly run Jellyfin on http://ip:8096 first
                candidates += formatBase("http", host, DEFAULT_HTTP_PORT, path)
                candidates += formatBase("https", host, DEFAULT_HTTPS_PORT, path)
                candidates += formatBase("https", host, -1, path)
                candidates += formatBase("http", host, -1, path)
            } else {
                // Domain names typically sit behind HTTPS reverse proxies first
                candidates += formatBase("https", host, -1, path)
                candidates += formatBase("https", host, DEFAULT_HTTPS_PORT, path)
                candidates += formatBase("http", host, DEFAULT_HTTP_PORT, path)
                candidates += formatBase("http", host, -1, path)
            }
        }
        return candidates.toList()
    }

    fun cleanUrl(url: String): String? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host ?: return null
        val port = uri.port
        val path = normalizePath(uri.rawPath)
        return formatBase(scheme, host, port, path)
    }

    fun resolvePath(baseUrl: String, relativeOrAbsolute: String): String {
        val target = relativeOrAbsolute.trim()
        if (target.startsWith("http://", ignoreCase = true) ||
            target.startsWith("https://", ignoreCase = true)
        ) {
            return target
        }
        val cleanBase = baseUrl.trimEnd('/')
        val cleanRel = target.trimStart('/')
        return "$cleanBase/$cleanRel"
    }

    private fun buildWithPort(uri: URI, port: Int): String? {
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        return formatBase(scheme, host, port, normalizePath(uri.rawPath))
    }

    private fun formatBase(scheme: String, host: String, port: Int, normalizedPath: String): String {
        val hostPart = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        val isDefaultPort = (scheme == "http" && port == 80) || (scheme == "https" && port == 443)
        val portPart = if (port > 0 && !isDefaultPort) ":$port" else ""
        return "$scheme://$hostPart$portPart$normalizedPath"
    }

    private fun normalizePath(rawPath: String?): String {
        if (rawPath.isNullOrBlank() || rawPath == "/") return ""
        val collapsed = rawPath.replace(Regex("/+"), "/").trimEnd('/')
        return if (collapsed.startsWith("/")) collapsed else "/$collapsed"
    }

    private fun isLocalOrIpAddress(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true)) return true
        if (host.endsWith(".local", ignoreCase = true) || host.endsWith(".lan", ignoreCase = true)) return true
        if (host.contains(':')) return true // IPv6
        val ipv4Parts = host.split('.')
        return ipv4Parts.size == 4 && ipv4Parts.all { part ->
            part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }
}
