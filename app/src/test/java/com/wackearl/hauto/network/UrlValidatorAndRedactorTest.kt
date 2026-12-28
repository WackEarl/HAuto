package com.wackearl.hauto.network

import com.wackearl.hauto.text.XmlTextSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorAndRedactorTest {

    private val texts = XmlTextSource()
    private val urlValidator = UrlValidator(texts)

    @Test
    fun urlValidatorRequiresHttpsAndNormalizesTrailingSlash() {
        val ok = urlValidator.validateHttpsUrl("https://ha.example.com/")
        assertEquals(UrlValidationResult.Valid("https://ha.example.com"), ok)

        assertTrue(urlValidator.validateHttpsUrl("http://ha.example.com") is UrlValidationResult.Invalid)
        assertTrue(urlValidator.validateHttpsUrl("https://user:pass@ha.example.com") is UrlValidationResult.Invalid)
        assertTrue(urlValidator.validateHttpsUrl("not a url") is UrlValidationResult.Invalid)
        assertTrue(urlValidator.validateHttpsUrl("", allowEmpty = false) is UrlValidationResult.Invalid)
        assertEquals(UrlValidationResult.Valid(""), urlValidator.validateHttpsUrl("", allowEmpty = true))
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
