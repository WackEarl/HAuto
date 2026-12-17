package com.wackearl.hauto.security

data class CallerInfo(
    val packageName: String,
    val uid: Int,
    val signingCertSha256Hex: Set<String>,
)

sealed interface CallerValidationResult {
    data class Allowed(val reason: String) : CallerValidationResult
    data class Denied(val reason: String) : CallerValidationResult
}

/**
 * Pure policy for validating MediaBrowserServiceCompat callers.
 *
 * Follows Google's UAMP PackageValidator model:
 * - Always allows own UID and Android SYSTEM_UID.
 * - Rejects unknown packages (returns Denied -> onGetRoot returns null).
 * - In release builds, requires both package name AND matching SHA-256 signing certificate digest.
 * - In debug builds, allows known Android Auto / Assistant / Media Controller Test packages
 *   so caller package names and certificate digests can be verified on target hardware.
 */
class CallerValidationPolicy(
    private val ownUid: Int,
    private val systemUid: Int = ANDROID_SYSTEM_UID,
    allowedPackages: Map<String, Set<String>> = DEFAULT_ALLOWED_PACKAGES,
) {
    private val allowedPackages: Map<String, Set<String>> =
        allowedPackages.mapValues { (_, certs) -> certs.map(::normalizeCertDigest).toSet() }

    fun validate(caller: CallerInfo, isDebugBuild: Boolean): CallerValidationResult {
        if (caller.uid == ownUid) {
            return CallerValidationResult.Allowed("own_uid")
        }
        if (caller.uid == systemUid) {
            return CallerValidationResult.Allowed("system_uid")
        }
        if (caller.packageName.isBlank()) {
            return CallerValidationResult.Denied("blank_package")
        }

        val expectedCerts = allowedPackages[caller.packageName]
            ?: return CallerValidationResult.Denied("unknown_package")

        val normalizedCallerCerts = caller.signingCertSha256Hex
            .map(::normalizeCertDigest)
            .toSet()

        if (expectedCerts.any { it in normalizedCallerCerts }) {
            return CallerValidationResult.Allowed("pinned_certificate")
        }

        if (isDebugBuild) {
            return CallerValidationResult.Allowed("debug_known_package")
        }

        return CallerValidationResult.Denied("certificate_mismatch")
    }

    companion object {
        const val ANDROID_SYSTEM_UID: Int = 1000

        /** Normalizes a SHA-256 digest to lowercase hex without separators. */
        fun normalizeCertDigest(digest: String): String =
            digest.trim().lowercase().replace(":", "").replace(" ", "")

        /**
         * Known Android Auto, Assistant, System UI, Bluetooth, and Media Controller Test packages.
         * Release certificate pins are populated after verifying signing digests on target devices.
         */
        val DEFAULT_ALLOWED_PACKAGES: Map<String, Set<String>> = mapOf(
            "com.google.android.projection.gearhead" to emptySet(),
            "com.google.android.googlequicksearchbox" to emptySet(),
            "com.google.android.gms" to emptySet(),
            "com.android.systemui" to emptySet(),
            "com.android.bluetooth" to emptySet(),
            "com.example.android.mediacontrollertest" to emptySet(),
        )
    }
}
