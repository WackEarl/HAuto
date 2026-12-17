package com.wackearl.hauto.security

import org.junit.Assert.assertTrue
import org.junit.Test

class CallerValidationPolicyTest {

    private val policy = CallerValidationPolicy(
        ownUid = 10200,
        systemUid = 1000,
        allowedPackages = mapOf(
            "com.google.android.projection.gearhead" to setOf("aabbccdd"),
            "com.example.android.mediacontrollertest" to emptySet(),
        ),
    )

    @Test
    fun ownUidAndSystemUidAreAlwaysAllowed() {
        val own = CallerInfo("com.wackearl.hauto", 10200, emptySet())
        val sys = CallerInfo("android", 1000, emptySet())

        assertTrue(policy.validate(own, isDebugBuild = false) is CallerValidationResult.Allowed)
        assertTrue(policy.validate(sys, isDebugBuild = false) is CallerValidationResult.Allowed)
    }

    @Test
    fun unknownCallerIsDeniedInBothDebugAndRelease() {
        val unknown = CallerInfo("com.malicious.app", 10999, setOf("aabbccdd"))

        assertTrue(policy.validate(unknown, isDebugBuild = true) is CallerValidationResult.Denied)
        assertTrue(policy.validate(unknown, isDebugBuild = false) is CallerValidationResult.Denied)
    }

    @Test
    fun pinnedCertificateAllowsCallerInRelease() {
        val gearhead = CallerInfo(
            packageName = "com.google.android.projection.gearhead",
            uid = 10300,
            signingCertSha256Hex = setOf("AA:BB:CC:DD"),
        )

        assertTrue(policy.validate(gearhead, isDebugBuild = false) is CallerValidationResult.Allowed)
    }

    @Test
    fun knownPackageWithoutMatchingCertAllowedInDebugButDeniedInRelease() {
        val mct = CallerInfo(
            packageName = "com.example.android.mediacontrollertest",
            uid = 10301,
            signingCertSha256Hex = setOf("11223344"),
        )

        assertTrue(policy.validate(mct, isDebugBuild = true) is CallerValidationResult.Allowed)
        assertTrue(policy.validate(mct, isDebugBuild = false) is CallerValidationResult.Denied)
    }

    @Test
    fun blankPackageIsDenied() {
        val blank = CallerInfo("   ", 10302, emptySet())

        assertTrue(policy.validate(blank, isDebugBuild = true) is CallerValidationResult.Denied)
    }

    @Test
    fun pinnedCertificateInUppercaseWithColonsMatchesLowercaseCallerDigest() {
        val pinnedUpper = CallerValidationPolicy(
            ownUid = 10200,
            systemUid = 1000,
            allowedPackages = mapOf(
                "com.google.android.projection.gearhead" to setOf("AA:BB:CC:DD"),
            ),
        )
        val gearhead = CallerInfo(
            packageName = "com.google.android.projection.gearhead",
            uid = 10300,
            signingCertSha256Hex = setOf("aabbccdd"),
        )

        assertTrue(pinnedUpper.validate(gearhead, isDebugBuild = false) is CallerValidationResult.Allowed)
    }
}
