package com.akash.desktopbrowser.viewmodel

import android.Manifest
import android.webkit.PermissionRequest
import com.akash.desktopbrowser.model.BrowserSettings
import com.akash.desktopbrowser.model.SitePermissionPolicy

/**
 * Pure, deterministic helpers for Android runtime permissions, WebView PermissionRequest resource
 * filtering, per-host cookie clearing, and FIFO permission prompt queuing.
 */
object SitePermissionLifecycleHelper {

    private val LOCATION_PERMISSIONS = setOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun mapSitePermsToAndroidPerms(sitePerms: List<String>): List<String> =
        sitePerms.flatMap { perm ->
            when (perm) {
                "CAMERA" -> listOf(Manifest.permission.CAMERA)
                "MICROPHONE" -> listOf(Manifest.permission.RECORD_AUDIO)
                "LOCATION" -> listOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
                else -> emptyList()
            }
        }.distinct()

    fun filterSupportedWebResources(
        requestedResources: Array<out String>?,
        approvedSitePerms: Collection<String>
    ): List<String> {
        if (requestedResources == null) return emptyList()
        return requestedResources.filter { res ->
            when (res) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "CAMERA" in approvedSitePerms
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "MICROPHONE" in approvedSitePerms
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> "PROTECTED_CONTENT" in approvedSitePerms
                else -> false
            }
        }.distinct()
    }

    /**
     * Evaluates a runtime permission grant result map while respecting Android 12+ Approximate
     * vs. Precise Location grants: if Location was requested, either FINE or COARSE suffices.
     */
    fun evaluateRuntimePermissionsResult(
        requestedPermissions: Collection<String>,
        grantResults: Map<String, Boolean>,
        alreadyGrantedLookup: (String) -> Boolean = { false }
    ): Boolean {
        if (grantResults.isEmpty()) return false
        val hasFineOrCoarseRequested = requestedPermissions.any { it in LOCATION_PERMISSIONS } ||
            grantResults.keys.any { it in LOCATION_PERMISSIONS }

        val nonLocationPerms = requestedPermissions
            .filter { it !in LOCATION_PERMISSIONS }
            .ifEmpty { grantResults.keys.filter { it !in LOCATION_PERMISSIONS } }

        val nonLocationOk = nonLocationPerms.all { perm ->
            grantResults[perm] == true || alreadyGrantedLookup(perm)
        }
        if (!nonLocationOk) return false

        if (hasFineOrCoarseRequested) {
            val fineOk = grantResults[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                alreadyGrantedLookup(Manifest.permission.ACCESS_FINE_LOCATION)
            val coarseOk = grantResults[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                alreadyGrantedLookup(Manifest.permission.ACCESS_COARSE_LOCATION)
            return fineOk || coarseOk
        }
        return true
    }

    fun isLocationSatisfied(hasFine: Boolean, hasCoarse: Boolean): Boolean = hasFine || hasCoarse

    fun resolveGeolocationEnabled(
        siteGrantedOverride: Boolean?,
        globalPolicy: SitePermissionPolicy
    ): Boolean {
        return when (siteGrantedOverride) {
            true -> true
            false -> false
            null -> globalPolicy != SitePermissionPolicy.BLOCK
        }
    }

    fun resolveThirdPartyCookiesEnabled(
        cookiesEnabledGlobally: Boolean,
        thirdPartyCookiesEnabledGlobally: Boolean,
        siteOverride: String?,
        isIncognito: Boolean
    ): Boolean {
        if (!cookiesEnabledGlobally || isIncognito) return false
        return when (siteOverride) {
            "ALLOW" -> true
            "BLOCK" -> false
            else -> thirdPartyCookiesEnabledGlobally
        }
    }

    fun extractCookieNames(cookieHeader: String?): List<String> {
        if (cookieHeader.isNullOrBlank()) return emptyList()
        val names = LinkedHashSet<String>()
        cookieHeader.split(';').forEach { segment ->
            val trimmed = segment.trim()
            val eqIdx = trimmed.indexOf('=')
            val name = if (eqIdx > 0) trimmed.substring(0, eqIdx).trim() else ""
            if (name.isNotBlank()) {
                names.add(name)
            }
        }
        return names.toList()
    }

    fun globalPolicyForPermissionKey(permKey: String, cur: BrowserSettings): SitePermissionPolicy =
        when (permKey) {
            "LOCATION" -> cur.locationPermissionPolicy
            "CAMERA" -> cur.cameraPermissionPolicy
            "MICROPHONE" -> cur.microphonePermissionPolicy
            "PROTECTED_CONTENT" -> cur.protectedContentPolicy
            else -> SitePermissionPolicy.ASK
        }
}
