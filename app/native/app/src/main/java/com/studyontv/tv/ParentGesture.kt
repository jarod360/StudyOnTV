package com.studyontv.tv

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A second, explicitly enrolled LOCAL parent credential. Never exported to the LAN. */
internal object ParentGesture {
    private const val PREFS = "parent_gesture"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun hash(value: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(value.toCharArray(), salt, 60000, 256)).encoded

    fun configured(context: Context): Boolean = prefs(context).contains("hash")
    fun length(context: Context): Int {
        val p = prefs(context)
        return if (AdminAuth.configured(context) && p.contains("hash"))
            p.getInt("length", 0).takeIf { it in 8..16 } ?: 0 else 0
    }

    fun canAttempt(context: Context): Boolean =
        prefs(context).getLong("blocked_until", 0) <= System.currentTimeMillis()

    /** Called only by the existing native password-verified settings screen. */
    @Synchronized fun enroll(context: Context, sequence: String) {
        require(sequence.length in 8..16 && sequence.all { it in '1'..'4' })
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        check(prefs(context).edit().clear()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash(sequence, salt), Base64.NO_WRAP))
            .putInt("length", sequence.length).commit()) { "保存失败" }
    }

    @Synchronized fun clear(context: Context) { prefs(context).edit().clear().commit() }

    /** One comparison per complete sequence; no prefix oracle, logs or feedback. */
    @Synchronized fun activate(context: Context, sequence: String): Boolean {
        val n = length(context)
        if (!canAttempt(context) || n == 0 || sequence.length != n || !sequence.all { it in '1'..'4' }) return false
        val p = prefs(context)
        val ok = try {
            MessageDigest.isEqual(Base64.decode(p.getString("hash", ""), Base64.NO_WRAP),
                hash(sequence, Base64.decode(p.getString("salt", ""), Base64.NO_WRAP)))
        } catch (_: Exception) { false }
        if (ok) {
            p.edit().remove("failures").remove("blocked_until").commit()
            ParentMode.enableFromGesture(DeviceRuntime.store)
        } else {
            val next = ParentGestureThrottle(p.getInt("failures", 0), p.getLong("blocked_until", 0))
                .failed(System.currentTimeMillis())
            p.edit().putInt("failures", next.failures).putLong("blocked_until", next.blockedUntil).commit()
        }
        return ok
    }
}
