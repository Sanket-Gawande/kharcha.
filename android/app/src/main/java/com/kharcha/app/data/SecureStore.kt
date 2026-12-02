package com.kharcha.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small encrypted store. Values are sealed with an AES key that lives inside
 * Android Keystore (it can't be copied off the phone) and the ciphertext sits
 * in SharedPreferences, which is excluded from backups.
 *
 * Holds: this phone's login credential (device id + secret from setup) and,
 * if fingerprint/face unlock is on, the PIN so biometrics can sign in.
 */
class SecureStore(context: Context) {

    private val prefs = context.getSharedPreferences("kharcha", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun seal(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return b64(cipher.iv) + ":" + b64(ct)
    }

    private fun open(sealed: String): String? = runCatching {
        val (iv, ct) = sealed.split(":").let { it[0] to it[1] }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, unb64(iv)))
        String(cipher.doFinal(unb64(ct)), Charsets.UTF_8)
    }.getOrNull()

    private fun putSealed(name: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(name) else putString(name, seal(value)) }.apply()
    }

    private fun getSealed(name: String): String? = prefs.getString(name, null)?.let(::open)

    fun saveDevice(id: String, secret: String) {
        putSealed("deviceId", id)
        putSealed("deviceSecret", secret)
    }

    fun device(): Pair<String, String>? {
        val id = getSealed("deviceId") ?: return null
        val secret = getSealed("deviceSecret") ?: return null
        return id to secret
    }

    fun clearDevice() {
        putSealed("deviceId", null)
        putSealed("deviceSecret", null)
        disableBiometric()
    }

    val biometricEnabled: Boolean get() = prefs.contains("bioPin")

    fun enableBiometric(pin: String) = putSealed("bioPin", pin)

    fun biometricPin(): String? = getSealed("bioPin")

    fun disableBiometric() = putSealed("bioPin", null)

    var biometricOffered: Boolean
        get() = prefs.getBoolean("bioOffered", false)
        set(v) = prefs.edit().putBoolean("bioOffered", v).apply()

    var lastCategory: String?
        get() = prefs.getString("lastCategory", null)
        set(v) = prefs.edit().putString("lastCategory", v).apply()

    private companion object {
        const val ALIAS = "kharcha_store_v1"
        fun b64(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)
        fun unb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)
    }
}
