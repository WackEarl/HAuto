package com.wackearl.hauto.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorAndRedactorTest {

    @Test
    fun urlValidatorRequiresHttpsAndNormalizesTrailingSlash() {
        val ok = UrlValidator.validateHttpsUrl("https://ha.example.com/")
        assertEquals(UrlValidationResult.Valid("https://ha.example.com"), ok)

        assertTrue(UrlValidator.validateHttpsUrl("http://ha.example.com") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsUrl("https://user:pass@ha.example.com") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsUrl("not a url") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsUrl("", allowEmpty = false) is UrlValidationResult.Invalid)
        assertEquals(UrlValidationResult.Valid(""), UrlValidator.validateHttpsUrl("", allowEmpty = true))
    }

    @Test
    fun logRedactorRemovesBearerTokensAndSecrets() {
        val secret = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.supersecret"
        val raw = "Failed request Authorization: Bearer $secret (raw=$secret)"
        val redacted = LogRedactor.redact(raw, secrets = listOf(secret))

        assertFalse(redacted.contains(secret))
        assertTrue(redacted.contains("[REDACTED]"))
    }
}
