package com.studyontv.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL





object ApkInstaller {

    private fun dir(ctx: Context): File = File(ctx.cacheDir, "updates").apply { mkdirs() }

    private fun apkFile(ctx: Context, release: OfferedTvUpdate): File =
        File(dir(ctx), release.cacheName())

    @Suppress("DEPRECATION")
    private fun validUpdate(ctx: Context, file: File, release: OfferedTvUpdate): Boolean = try {
        if (!file.isFile || file.length() <= 0L) false
        else {
            val archive = ctx.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            val current = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            archive != null && release.matchesArchive(ctx.packageName, current.versionCode,
                archive.packageName, archive.versionCode, archive.versionName)
        }
    } catch (_: Exception) { false }

    internal fun alreadyDownloaded(ctx: Context, release: OfferedTvUpdate): Boolean =
        release.available && validUpdate(ctx, apkFile(ctx, release), release)

    internal fun download(ctx: Context, release: OfferedTvUpdate, onProgress: (Int) -> Unit): Boolean {
        if (!release.available) return false
        val target = apkFile(ctx, release)
        val partial = try {
            File.createTempFile("pending-", ".apk", dir(ctx))
        } catch (_: Exception) { return false }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(release.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "StudyOnTV-Updater")
            }
            if (conn.responseCode !in 200..299) return false
            val total = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            conn.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buf).also { read = it } > 0) {
                        output.write(buf, 0, read)
                        done += read
                        if (total > 0) onProgress(((done * 100) / total).toInt())
                    }
                    output.flush()
                }
            }
            if (!validUpdate(ctx, partial, release)) return false
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) return false
            onProgress(100)
            return true
        } catch (e: Exception) {
            return false
        } finally {
            partial.delete()
            conn?.disconnect()
        }
    }

    
    /** Android 8+ grants installation permission per source app. Unknown OEM
     * behavior falls back to the same system installer as before. */
    fun canRequestInstall(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || try {
            ctx.packageManager.canRequestPackageInstalls()
        } catch (_: RuntimeException) { true }

    fun openInstallPermission(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appUri = Uri.fromParts("package", ctx.packageName, null)
        for (action in listOf(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)) {
            try {
                val intent = Intent(action, appUri)
                val target = ctx.packageManager.resolveActivity(intent,
                    PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY)?.activityInfo ?: continue
                intent.setClassName(target.packageName, target.name)
                GateService.openingSystemPage()
                ctx.startActivity(intent)
                return true
            } catch (_: RuntimeException) {
                // Don't leave the gate relaxed when no system page actually opens.
                GateService.onOwnActivityResumed()
            }
        }
        return false
    }

    internal fun install(ctx: Context, release: OfferedTvUpdate): Boolean {
        if (!release.available) return false
        val file = apkFile(ctx, release)
        // Check again after returning from settings; the APK may have expired,
        // been cleared, or stopped being newer. Android verifies the signer.
        if (!validUpdate(ctx, file, release)) return false
        return try {
            val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                ApkProvider.uriFor(ctx, file)
            } else {
                Uri.fromFile(file)
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            GateService.openingSystemPage()
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            GateService.onOwnActivityResumed()
            false
        }
    }
}
