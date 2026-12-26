package com.hqzl.car

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Per-install Android Keystore key used for cloud attestation.
 * The private key never leaves the Keystore; tokens issued by moibox are bound
 * to the SHA-256 of this public key, so copying a token file to another device
 * does not pass native verification. v3 requests hardware Key Attestation: the
 * certificate chain carries the server challenge and app identity for verification.
 */
internal object HqDeviceKey {
    private const val ALIAS = "hq_attest_device_p256_v3"
    private const val LEGACY_ALIAS = "hq_attest_device_p256"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val SIG_ALG = "SHA256withECDSA"

    @Volatile
    private var cachedId: String? = null

    private fun existing(): KeyStore.PrivateKeyEntry? {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        return ks.getEntry(ALIAS, null) as? KeyStore.PrivateKeyEntry
    }

    private fun entry(): KeyStore.PrivateKeyEntry {
        existing()?.let { return it }
        synchronized(this) {
            existing()?.let { return it }
            try {
                generate(strongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P, challenge = null)
            } catch (_: Throwable) {
                generate(strongBox = false, challenge = null)
            }
            return existing() ?: throw IllegalStateException("keystore key unavailable")
        }
    }

    /** Ensures the v3 key exists, generating it with the fresh server challenge when possible. */
    @Synchronized
    fun prepare(challenge: String) {
        if (existing() != null) return
        cachedId = null
        try {
            generate(strongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P, challenge = challenge)
        } catch (_: Throwable) {
            generate(strongBox = false, challenge = challenge)
        }
        cachedId = null
    }

    /** Re-creates the key with a fresh attestation challenge after the server rejects the old chain. */
    @Synchronized
    fun resetForChallenge(challenge: String) {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        try { if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS) } catch (_: Throwable) {}
        try { if (ks.containsAlias(LEGACY_ALIAS)) ks.deleteEntry(LEGACY_ALIAS) } catch (_: Throwable) {}
        cachedId = null
        prepare(challenge)
    }

    private fun generate(strongBox: Boolean, challenge: String?) {
        val gen = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(false)
        if (challenge != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setAttestationChallenge(challenge.toByteArray(Charsets.UTF_8))
        }
        if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        gen.initialize(builder.build())
        gen.generateKeyPair()
    }

    fun publicKeyDer(): ByteArray = entry().certificate.publicKey.encoded

    fun publicKeyBase64(): String = Base64.encodeToString(publicKeyDer(), Base64.NO_WRAP)

    fun deviceId(): String {
        cachedId?.let { return it }
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyDer())
        val id = digest.joinToString("") { "%02x".format(it) }
        cachedId = id
        return id
    }

    /** Leaf-to-root certificate chain as a JSON array of base64 DER certificates. */
    fun attestationChainJson(): String {
        val array = JSONArray()
        try {
            val chain = entry().certificateChain
            for (cert in chain.take(8)) {
                array.put(Base64.encodeToString(cert.encoded, Base64.NO_WRAP))
            }
        } catch (_: Throwable) {
        }
        return array.toString()
    }

    /** Signs `hq-attest-device-v1|challenge|deviceId` with the Keystore private key. */
    fun signChallenge(challenge: String): String {
        val id = deviceId()
        val payload = "hq-attest-device-v1|$challenge|$id".toByteArray(Charsets.UTF_8)
        val signer = Signature.getInstance(SIG_ALG)
        signer.initSign(entry().privateKey)
        signer.update(payload)
        return Base64.encodeToString(signer.sign(), Base64.NO_WRAP)
    }

    @Suppress("unused")
    fun isAvailable(context: Context): Boolean = try {
        prepare("hq-attest-bootstrap-challenge-0001")
        deviceId().length == 64
    } catch (_: Throwable) {
        false
    }
}