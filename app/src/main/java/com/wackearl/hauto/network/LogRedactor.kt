package com.wackearl.hauto.network

object LogRedactor {
    private const val REDACTED = "[REDACTED]"
    private val BEARER_REGEX = Regex("(?i)(Bearer\\s+)\\S+")
    private val AUTH_HEADER_REGEX = Regex("(?i)(Authorization\\s*[:=]\\s*)[^\\r\\n,;]+")

    fun redact(text: String, secrets: Collection<String> = emptyList()): String {
        var out = BEARER_REGEX.replace(text, "$1$REDACTED")
        out = AUTH_HEADER_REGEX.replace(out, "$1$REDACTED")
        for (secret in secrets) {
            if (secret.length >= 4) {
                out = out.replace(secret, REDACTED)
            }
        }
        return out
    }
}
