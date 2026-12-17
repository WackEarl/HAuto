package com.wackearl.hauto.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import com.wackearl.hauto.BuildConfig
import java.security.MessageDigest

class PackageValidator(
    private val context: Context,
    private val policy: CallerValidationPolicy = CallerValidationPolicy(
        ownUid = Process.myUid(),
        systemUid = Process.SYSTEM_UID,
    ),
) {
    fun isCallerAllowed(clientPackageName: String, clientUid: Int): Boolean {
        val certs = readSigningCertSha256(clientPackageName)
        val caller = CallerInfo(
            packageName = clientPackageName,
            uid = clientUid,
            signingCertSha256Hex = certs,
        )
        val result = policy.validate(caller, isDebugBuild = BuildConfig.DEBUG)
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "onGetRoot caller=$clientPackageName uid=$clientUid certs=$certs -> $result",
            )
        }
        return result is CallerValidationResult.Allowed
    }

    @Suppress("DEPRECATION")
    private fun readSigningCertSha256(packageName: String): Set<String> {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return emptySet()
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                info.signatures
            } ?: return emptySet()

            val digest = MessageDigest.getInstance("SHA-256")
            signatures.map { sig ->
                digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.toSet()
        } catch (e: PackageManager.NameNotFoundException) {
            if (BuildConfig.DEBUG) Log.d(TAG, "package not found: $packageName", e)
            emptySet()
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "reading signing certificates failed: $packageName", e)
            emptySet()
        }
    }

    companion object {
        private const val TAG = "HAutoPkgValidator"
    }
}
