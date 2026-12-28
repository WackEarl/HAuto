package com.wackearl.hauto.network

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
import java.net.URI

sealed interface UrlValidationResult {
    data class Valid(val normalizedUrl: String) : UrlValidationResult
    data class Invalid(val errorMessage: String) : UrlValidationResult
}

class UrlValidator(private val texts: TextSource) {

    fun validateHttpsUrl(raw: String, allowEmpty: Boolean = false): UrlValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (allowEmpty) {
                UrlValidationResult.Valid("")
            } else {
                UrlValidationResult.Invalid(texts.get(R.string.error_url_required))
            }
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Invalid(texts.get(R.string.error_url_invalid))
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return UrlValidationResult.Invalid(texts.get(R.string.error_url_not_https))
        }
        if (uri.host.isNullOrBlank()) {
            return UrlValidationResult.Invalid(texts.get(R.string.error_url_no_host))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return UrlValidationResult.Invalid(texts.get(R.string.error_url_user_info))
        }
        if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) {
            return UrlValidationResult.Invalid(texts.get(R.string.error_url_query))
        }

        val normalized = trimmed.trimEnd('/')
        return UrlValidationResult.Valid(normalized)
    }
}
