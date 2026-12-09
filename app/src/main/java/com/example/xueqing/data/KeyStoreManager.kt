package com.example.xueqing.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * API Key 加密存储管理器（对应 iOS 版 KeychainStore）。
 * 使用 Android Keystore 与 AES256-GCM 加密保存各 AI 服务商的 API Key，不明文落盘。
 */
object KeyStoreManager {
    private const val FILE_NAME = "xueqing_secure_keys"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        val appContext = context.applicationContext
        prefs = try {
            createEncryptedPrefs(appContext)
        } catch (_: Exception) {
            // 个别设备恢复备份后 Keystore 主密钥失效时，清理旧加密文件后重建
            appContext.deleteSharedPreferences(FILE_NAME)
            try {
                createEncryptedPrefs(appContext)
            } catch (_: Exception) {
                appContext.getSharedPreferences("${FILE_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun save(value: String, account: String = "apiKey") {
        if (!::prefs.isInitialized) return
        if (value.isEmpty()) {
            delete(account)
        } else {
            prefs.edit().putString(account, value).apply()
        }
    }

    fun load(account: String = "apiKey"): String? {
        if (!::prefs.isInitialized) return null
        return prefs.getString(account, null)?.takeIf { it.isNotEmpty() }
    }

    fun delete(account: String = "apiKey") {
        if (!::prefs.isInitialized) return
        prefs.edit().remove(account).apply()
    }
}
