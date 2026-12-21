package com.studyontv.tv

import java.security.MessageDigest

/** Bound to the selected asset from the configured update feed. */
internal data class OfferedTvUpdate(val version: String, val url: String) {
    private val normalizedVersion = version.trim().removePrefix("v")
    val available get() = normalizedVersion.isNotEmpty() && url.isNotBlank()

    fun cacheName(): String {
        val key = (normalizedVersion + "\n" + url).toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(key)
        return "update-" + digest.joinToString("") { "%02x".format(it.toInt() and 0xff) } + ".apk"
    }

    fun matchesArchive(
        appPackage: String, installedCode: Int, archivePackage: String?, archiveCode: Int, archiveVersion: String?
    ): Boolean = available && archivePackage == appPackage && archiveCode > installedCode &&
        archiveVersion == normalizedVersion
}
