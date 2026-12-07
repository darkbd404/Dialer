package com.example

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Local privacy, App Lock PIN, Calculator/Decoy Lock PIN, and @tag profile cache.
 * All PINs are stored exclusively as random-salted SHA-256 digests and verified
 * in constant time via [MessageDigest.isEqual].
 */
object PrivacyLockStore {
    private const val PREFS = "salam_privacy_lock_v1"

    private const val KEY_LOCK_ENABLED = "lock_enabled"
    private const val KEY_CALCULATOR_DISGUISE = "calculator_disguise"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_DECOY_SALT = "decoy_salt"
    private const val KEY_DECOY_HASH = "decoy_hash"
    private const val KEY_AUTO_LOCK_MS = "auto_lock_ms"
    private const val KEY_HIDE_DIRECTORY = "hide_directory"
    private const val KEY_LOW_DATA_MODE = "low_data_mode"
    private const val KEY_CACHED_TAG = "cached_tag_handle"
    private const val KEY_CACHED_DISPLAY = "cached_tag_display"
    private const val KEY_CACHED_BIO = "cached_tag_bio"
    private const val KEY_LAST_BG_MS = "last_bg_ms"
    private const val KEY_BLOCKED_TAGS = "blocked_tags_csv"
    private const val KEY_TAG_PENDING_SYNC = "tag_pending_sync"

    enum class PinCheckResult {
        REAL_UNLOCK,
        DECOY_UNLOCK,
        INVALID
    }

    data class PrivacyConfig(
        val lockEnabled: Boolean = false,
        val calculatorDisguise: Boolean = false,
        val hasRealPin: Boolean = false,
        val hasDecoyPin: Boolean = false,
        val autoLockDelayMs: Long = 0L,
        val hideFromDirectory: Boolean = false,
        val lowDataMode: Boolean = false
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun hashPin(pin: String, saltB64: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(Base64.decode(saltB64, Base64.NO_WRAP))
        md.update(":salam_lock:".toByteArray(Charsets.UTF_8))
        md.update(pin.trim().toByteArray(Charsets.UTF_8))
        var digest = md.digest()
        // Lightweight key stretching (2000 rounds) — instant on device, hard to brute-force
        for (i in 0 until 2000) {
            md.reset()
            md.update(digest)
            md.update(saltB64.toByteArray(Charsets.UTF_8))
            digest = md.digest()
        }
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    private fun verifyHash(pin: String, salt: String, storedHash: String): Boolean {
        if (salt.isBlank() || storedHash.isBlank()) return false
        return try {
            val candidate = Base64.decode(hashPin(pin, salt), Base64.NO_WRAP)
            val expected = Base64.decode(storedHash, Base64.NO_WRAP)
            MessageDigest.isEqual(candidate, expected)
        } catch (_: Throwable) {
            false
        }
    }

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..8 && pin.all { it.isDigit() }

    fun getConfig(ctx: Context): PrivacyConfig {
        val p = prefs(ctx)
        val hasReal = !p.getString(KEY_PIN_HASH, "").isNullOrBlank()
        val hasDecoy = !p.getString(KEY_DECOY_HASH, "").isNullOrBlank()
        return PrivacyConfig(
            lockEnabled = hasReal && p.getBoolean(KEY_LOCK_ENABLED, false),
            calculatorDisguise = p.getBoolean(KEY_CALCULATOR_DISGUISE, false),
            hasRealPin = hasReal,
            hasDecoyPin = hasDecoy,
            autoLockDelayMs = p.getLong(KEY_AUTO_LOCK_MS, 0L),
            hideFromDirectory = p.getBoolean(KEY_HIDE_DIRECTORY, false),
            lowDataMode = p.getBoolean(KEY_LOW_DATA_MODE, false)
        )
    }

    fun setRealPin(ctx: Context, pin: String, enableLock: Boolean = true): Boolean {
        val clean = pin.trim()
        if (!isValidPinFormat(clean)) return false
        val salt = generateSalt()
        val hash = hashPin(clean, salt)
        prefs(ctx).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putBoolean(KEY_LOCK_ENABLED, enableLock)
            .apply()
        return true
    }

    fun setDecoyPin(ctx: Context, pin: String): Boolean {
        val clean = pin.trim()
        if (!isValidPinFormat(clean)) return false
        val p = prefs(ctx)
        // Decoy PIN must differ from Real PIN
        val realSalt = p.getString(KEY_PIN_SALT, "").orEmpty()
        val realHash = p.getString(KEY_PIN_HASH, "").orEmpty()
        if (verifyHash(clean, realSalt, realHash)) return false
        val salt = generateSalt()
        val hash = hashPin(clean, salt)
        p.edit()
            .putString(KEY_DECOY_SALT, salt)
            .putString(KEY_DECOY_HASH, hash)
            .apply()
        return true
    }

    fun clearDecoyPin(ctx: Context) {
        prefs(ctx).edit().remove(KEY_DECOY_SALT).remove(KEY_DECOY_HASH).apply()
    }

    fun setLockEnabled(ctx: Context, enabled: Boolean) {
        val p = prefs(ctx)
        val hasReal = !p.getString(KEY_PIN_HASH, "").isNullOrBlank()
        p.edit().putBoolean(KEY_LOCK_ENABLED, enabled && hasReal).apply()
    }

    fun disableAndClearLock(ctx: Context) {
        prefs(ctx).edit()
            .putBoolean(KEY_LOCK_ENABLED, false)
            .putBoolean(KEY_CALCULATOR_DISGUISE, false)
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_DECOY_SALT)
            .remove(KEY_DECOY_HASH)
            .apply()
    }

    fun setCalculatorDisguise(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_CALCULATOR_DISGUISE, enabled).apply()
    }

    fun setAutoLockDelayMs(ctx: Context, delayMs: Long) {
        prefs(ctx).edit().putLong(KEY_AUTO_LOCK_MS, delayMs.coerceAtLeast(0L)).apply()
    }

    fun verifyPin(ctx: Context, candidatePin: String): PinCheckResult {
        val clean = candidatePin.trim()
        if (clean.isEmpty()) return PinCheckResult.INVALID
        val p = prefs(ctx)
        val realSalt = p.getString(KEY_PIN_SALT, "").orEmpty()
        val realHash = p.getString(KEY_PIN_HASH, "").orEmpty()
        if (verifyHash(clean, realSalt, realHash)) return PinCheckResult.REAL_UNLOCK
        val decoySalt = p.getString(KEY_DECOY_SALT, "").orEmpty()
        val decoyHash = p.getString(KEY_DECOY_HASH, "").orEmpty()
        if (verifyHash(clean, decoySalt, decoyHash)) return PinCheckResult.DECOY_UNLOCK
        return PinCheckResult.INVALID
    }

    fun recordBackgroundTimestamp(ctx: Context) {
        prefs(ctx).edit().putLong(KEY_LAST_BG_MS, System.currentTimeMillis()).apply()
    }

    fun shouldAutoLockOnForeground(ctx: Context): Boolean {
        val cfg = getConfig(ctx)
        if (!cfg.lockEnabled) return false
        val lastBg = prefs(ctx).getLong(KEY_LAST_BG_MS, 0L)
        if (lastBg <= 0L) return false
        if (cfg.autoLockDelayMs == Long.MAX_VALUE) return false
        return (System.currentTimeMillis() - lastBg) >= cfg.autoLockDelayMs
    }

    fun setHideFromDirectory(ctx: Context, hide: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_HIDE_DIRECTORY, hide).apply()
    }

    fun setLowDataMode(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_LOW_DATA_MODE, enabled).apply()
    }

    fun isLowDataMode(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_LOW_DATA_MODE, false)

    fun saveCachedProfile(ctx: Context, handle: String, displayName: String, bio: String, hideDir: Boolean) {
        prefs(ctx).edit()
            .putString(KEY_CACHED_TAG, handle.trim().lowercase())
            .putString(KEY_CACHED_DISPLAY, displayName.trim())
            .putString(KEY_CACHED_BIO, bio.trim())
            .putBoolean(KEY_HIDE_DIRECTORY, hideDir)
            .apply()
    }

    fun getCachedTagHandle(ctx: Context): String =
        prefs(ctx).getString(KEY_CACHED_TAG, "").orEmpty().trim()

    fun getCachedDisplayName(ctx: Context): String =
        prefs(ctx).getString(KEY_CACHED_DISPLAY, "").orEmpty().trim()

    fun getCachedBio(ctx: Context): String =
        prefs(ctx).getString(KEY_CACHED_BIO, "").orEmpty().trim()

    fun setTagPendingSync(ctx: Context, pending: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_TAG_PENDING_SYNC, pending).apply()
    }

    fun isTagPendingSync(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_TAG_PENDING_SYNC, false)

    fun getLocalBlockedTags(ctx: Context): Set<String> {
        val csv = prefs(ctx).getString(KEY_BLOCKED_TAGS, "").orEmpty()
        if (csv.isBlank()) return emptySet()
        return csv.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    }

    fun saveLocalBlockedTags(ctx: Context, tags: Collection<String>) {
        val normalized = tags.map { it.trim().lowercase().removePrefix("@") }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        prefs(ctx).edit().putString(KEY_BLOCKED_TAGS, normalized).apply()
    }
}
