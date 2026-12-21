package com.studyontv.tv

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import org.json.JSONObject

/** The existing authenticated state sample; no recorder, app enumeration or extra polling. */
internal object ForegroundInfo {
    private data class CachedLabel(val label: String?, val until: Long)
    private val labels = LinkedHashMap<String, CachedLabel>()
    private val knownLabels = mapOf(
        "com.google.android.youtube.tv" to "YouTube",
        "com.google.android.youtube" to "YouTube",
        "com.netflix.ninja" to "Netflix",
        "com.netflix.mediaclient" to "Netflix"
    )

    @Synchronized
    private fun label(context: Context, pkg: String?): String? {
        if (pkg.isNullOrBlank()) return null
        val now = android.os.SystemClock.elapsedRealtime()
        labels[pkg]?.takeIf { it.until > now }?.let { return it.label }
        val value = try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                .trim().takeIf { it.isNotEmpty() }
        } catch (_: Exception) { knownLabels[pkg] }
        if (labels.size >= 32) labels.remove(labels.keys.first())
        labels[pkg] = CachedLabel(value, now + 300000)
        return value
    }

    fun monitoring(context: Context, adminAuthorized: Boolean): JSONObject {
        val usage = Foreground.hasUsageAccess(context)
        val accessibility = WatchAccessibilityService.connected
        val pkg = Foreground.current(context)
        val baseline = JSONObject().put("foregroundPackage", pkg ?: "")
            .put("usageAccess", usage).put("accessibilityConnected", accessibility)
        // The lesson WebView device token can retain baseline fields, not the new parent-only display.
        if (!adminAuthorized) return baseline
        val screenOn = try {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        } catch (_: Exception) { null }
        val locked = try {
            (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        } catch (_: Exception) { false }
        val home = Foreground.isLauncher(pkg) || try {
            pkg != null && pkg == context.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
            )?.activityInfo?.packageName
        } catch (_: Exception) { false }
        val display = foregroundDisplay(
            GateService.isRunning(), screenOn, locked, GateService.hasGate(),
            usage || accessibility, pkg, context.packageName, home,
            if (screenOn == true && !locked && (usage || accessibility)) label(context, pkg) else null
        )
        return baseline
            .put("foregroundState", display.state)
            .put("foregroundAppName", display.name)
            .put("screenOn", screenOn ?: JSONObject.NULL)
    }
}
