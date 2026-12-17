package com.wackearl.hauto.network

import java.net.URI

sealed interface UrlValidationResult {
    data class Valid(val normalizedUrl: String) : UrlValidationResult
    data class Invalid(val errorMessage: String) : UrlValidationResult
}

object UrlValidator {

    fun validateHttpsUrl(raw: String, allowEmpty: Boolean = false): UrlValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (allowEmpty) {
                UrlValidationResult.Valid("")
            } else {
                UrlValidationResult.Invalid("Bitte eine HTTPS-URL eingeben.")
            }
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid("Ungültige URL.")
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return UrlValidationResult.Invalid("Nur HTTPS-URLs sind erlaubt (kein unverschlüsseltes HTTP).")
        }
        if (uri.host.isNullOrBlank()) {
            return UrlValidationResult.Invalid("URL enthält keinen gültigen Hostnamen.")
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return UrlValidationResult.Invalid("URL darf keine Zugangsdaten enthalten.")
        }
        if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) {
            return UrlValidationResult.Invalid("Basis-URL darf keine Query-Parameter oder Fragmente enthalten.")
        }

        val normalized = trimmed.trimEnd('/')
        return UrlValidationResult.Valid(normalized)
    }
}
