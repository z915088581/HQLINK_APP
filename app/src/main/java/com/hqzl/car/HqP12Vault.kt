package com.hqzl.car

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.MGF1ParameterSpec
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/**
 * Official gateway client certificate vault (v3).
 * The APK no longer ships assets/client.p12. During cloud attestation an
 * AndroidKeyStore RSA key pair is created locally; moibox wraps a random
 * AES-256-GCM key to that RSA public key and encrypts the PKCS#12 bundle with
 * it. Only this install can unwrap/decrypt the cached envelope, and plaintext
 * bytes are never written to disk.
 */
internal object HqP12Vault {
    private const val ALIAS = "hq_p12_wrap_v1"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val PREFS = "hq_p12_vault"
    private const val KEY_WRAPPED = "wrapped_p12"

    @Volatile
    private var cachedPlain: ByteArray? = null

    @Synchronized
    private fun ensureKey() {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        if (ks.containsAlias(ALIAS)) return
        val gen = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try { builder.setIsStrongBoxBacked(true) } catch (_: Throwable) {}
        }
        try {
            gen.initialize(builder.build())
            gen.generateKeyPair()
            return
        } catch (_: Throwable) {
        }
        val fallback = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(false)
            .build()
        gen.initialize(fallback)
        gen.generateKeyPair()
    }

    @Synchronized
    fun publicKeyBase64(): String {
        ensureKey()
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val entry = ks.getEntry(ALIAS, null) as? KeyStore.PrivateKeyEntry
            ?: throw IllegalStateException("p12 wrap key unavailable")
        return Base64.encodeToString(entry.certificate.publicKey.encoded, Base64.NO_WRAP)
    }

    @Synchronized
    fun storeWrapped(ctx: Context, wrappedBase64: String?) {
        val value = wrappedBase64?.trim().orEmpty()
        if (value.isEmpty()) return
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_WRAPPED, value).apply()
        cachedPlain = null
        try { Api.resetClient() } catch (_: Throwable) {}
    }

    @Synchronized
    fun loadP12Bytes(ctx: Context): ByteArray? {
        cachedPlain?.let { return it }
        val wrapped = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_WRAPPED, "").orEmpty().trim()
        if (wrapped.isEmpty()) return null
        return try {
            val parts = wrapped.split('.')
            if (parts.size != 5 || parts[0] != "hqwrap1") return null
            val wrappedKey = Base64.decode(parts[1], Base64.NO_WRAP)
            val iv = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[3], Base64.NO_WRAP)
            val tag = Base64.decode(parts[4], Base64.NO_WRAP)
            if (wrappedKey.isEmpty() || iv.size != 12 || cipherBytes.isEmpty() || tag.size != 16) return null
            ensureKey()
            val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            val entry = ks.getEntry(ALIAS, null) as? KeyStore.PrivateKeyEntry ?: return null
            val rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
            val spec = OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT,
            )
            rsa.init(Cipher.DECRYPT_MODE, entry.privateKey, spec)
            val aesKey = rsa.doFinal(wrappedKey)
            if (aesKey.size != 32) return null
            val aes = Cipher.getInstance("AES/GCM/NoPadding")
            aes.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
            val plain = aes.doFinal(cipherBytes + tag)
            cachedPlain = plain
            plain
        } catch (_: Throwable) {
            null
        }
    }

    fun clear(ctx: Context) {
        cachedPlain = null
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_WRAPPED).remove("legacy").apply()
    }
}