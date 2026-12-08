package com.yengil.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** API kalitini Android Keystore (AES-GCM) bilan shifrlaydi. */
object Secure {
    private const val ALIAS = "yengil_key"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
        )
        return g.generateKey()
    }
    fun encrypt(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }
    fun decrypt(s: String): String? = try {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
        String(c.doFinal(b, 12, b.size - 12))
    } catch (e: Exception) { null }
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("yengil", Context.MODE_PRIVATE)
    var theme: Int get() = sp.getInt("theme", 1); set(v) = sp.edit().putInt("theme", v).apply() // 0 tizim,1 yorug',2 qorong'i
    var walkNotify: Boolean get() = sp.getBoolean("walk", true); set(v) = sp.edit().putBoolean("walk", v).apply()
    var remindFood: Boolean get() = sp.getBoolean("rfood", false); set(v) = sp.edit().putBoolean("rfood", v).apply()
    var remindWater: Boolean get() = sp.getBoolean("rwater", false); set(v) = sp.edit().putBoolean("rwater", v).apply()
    var remindWeigh: Boolean get() = sp.getBoolean("rweigh", false); set(v) = sp.edit().putBoolean("rweigh", v).apply()
    var model: String get() = sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL; set(v) = sp.edit().putString("model", v.trim()).apply()
    var apiKey: String?
        get() = sp.getString("key", null)?.let { Secure.decrypt(it) }
        set(v) { if (v.isNullOrBlank()) sp.edit().remove("key").apply() else sp.edit().putString("key", Secure.encrypt(v.trim())).apply() }
    /** Foydalanuvchi kiritgan kalit, bo'lmasa build vaqtida (GitHub secret) o'rnatilgani. */
    val effectiveKey: String? get() = apiKey?.takeIf { it.isNotBlank() } ?: BuildConfig.BUILTIN_KEY.takeIf { it.isNotBlank() }
    val hasBuiltinKey: Boolean get() = BuildConfig.BUILTIN_KEY.isNotBlank()
    var openDays: String get() = sp.getString("open", "") ?: ""; set(v) = sp.edit().putString("open", v).apply()
    var bestStreak: Int get() = sp.getInt("best", 0); set(v) = sp.edit().putInt("best", v).apply()
    /** Bugun ilova ochilganini yozadi, joriy seriyani qaytaradi. */
    fun touchOpen(day: Long): Int {
        val set = Streak.parse(openDays) + day
        openDays = Streak.format(set, day)
        val s = Streak.current(set, day)
        if (s > bestStreak) bestStreak = s
        return s
    }
    // qadam hisoblagich
    var stepLast: Float get() = sp.getFloat("s_last", -1f); set(v) = sp.edit().putFloat("s_last", v).apply()
    var stepDay: Long get() = sp.getLong("s_day", -1); set(v) = sp.edit().putLong("s_day", v).apply()
    var stepToday: Int get() = sp.getInt("s_today", 0); set(v) = sp.edit().putInt("s_today", v).apply()
    fun backupMap(): Map<String, Any> = mapOf("theme" to theme, "walk" to walkNotify, "rfood" to remindFood,
        "rwater" to remindWater, "rweigh" to remindWeigh, "model" to model) // API kalit kiritilmaydi
    fun clearAll() = sp.edit().clear().apply()
    companion object { const val DEFAULT_MODEL = "gemini-3.5-flash-lite" }
}
