package com.example.appblocker.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN handling. The stored token is "saltB64:hashB64", where the hash is PBKDF2
 * (HMAC-SHA256, many iterations) of the PIN with a per-install random salt.
 *
 * The salt defeats precomputed / rainbow tables across installs (same PIN no longer
 * maps to the same digest), and the iteration count raises the per-guess cost of
 * brute-forcing the small 4–6 digit keyspace. Verification is constant-time.
 */
object Pin {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    /** Produces the storable token for a freshly chosen PIN. */
    fun create(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return encode(salt) + ":" + encode(pbkdf2(pin, salt))
    }

    /** Constant-time check of a PIN against a stored token from [create]. */
    fun matches(pin: String, stored: String?): Boolean {
        if (stored == null) return false
        // Legacy tokens (pre-hardening) were a bare SHA-256 hex digest with no ':'. Accept
        // them so an existing PIN keeps working; it upgrades to a salted token the next time
        // the PIN is set. (The old digest is no longer backed up off-device.)
        if (!stored.contains(':')) {
            val legacy = hexToBytes(stored) ?: return false
            return MessageDigest.isEqual(sha256(pin), legacy)
        }
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = decode(parts[0]) ?: return false
        val expected = decode(parts[1]) ?: return false
        return MessageDigest.isEqual(pbkdf2(pin, salt), expected)
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
    }

    private fun sha256(pin: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())

    private fun hexToBytes(hex: String): ByteArray? = runCatching {
        require(hex.length % 2 == 0)
        ByteArray(hex.length / 2) {
            ((hex[it * 2].digitToInt(16) shl 4) or hex[it * 2 + 1].digitToInt(16)).toByte()
        }
    }.getOrNull()

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(value: String): ByteArray? =
        runCatching { Base64.decode(value, Base64.NO_WRAP) }.getOrNull()
}
