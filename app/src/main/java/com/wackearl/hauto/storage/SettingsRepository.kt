package com.wackearl.hauto.storage

import com.wackearl.hauto.text.ResourceTextSource
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.wackearl.hauto.config.MenuConfig
import com.wackearl.hauto.config.MenuConfigResult
import com.wackearl.hauto.config.MenuConfigValidator

data class AppSettingsSnapshot(
    val primaryUrl: String,
    val fallbackUrl: String,
    val hasToken: Boolean,
    val menuConfig: MenuConfig?,
    val showTestTab: Boolean,
) {
    val isConfigured: Boolean
        get() = primaryUrl.isNotBlank() && hasToken && menuConfig != null && menuConfig.tabs.isNotEmpty()
}

interface SettingsStore {
    fun loadSnapshot(): AppSettingsSnapshot
    fun saveUrlsAndTestTab(primaryUrl: String, fallbackUrl: String, showTestTab: Boolean)
    fun saveToken(token: String)
    fun getToken(): String?
    fun hasToken(): Boolean
    fun clearToken()
    fun saveMenuConfig(config: MenuConfig?)
    fun loadMenuConfig(): MenuConfig?
}

class EncryptedSettingsRepository(
    context: Context,
    private val crypto: KeystoreCrypto = KeystoreCrypto(),
) : SettingsStore {

    private val validator = MenuConfigValidator(ResourceTextSource(context.applicationContext))

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadSnapshot(): AppSettingsSnapshot = AppSettingsSnapshot(
        primaryUrl = prefs.getString(KEY_PRIMARY_URL, "").orEmpty(),
        fallbackUrl = prefs.getString(KEY_FALLBACK_URL, "").orEmpty(),
        hasToken = hasToken(),
        menuConfig = loadMenuConfig(),
        showTestTab = prefs.getBoolean(KEY_SHOW_TEST_TAB, false),
    )

    override fun saveUrlsAndTestTab(primaryUrl: String, fallbackUrl: String, showTestTab: Boolean) {
        prefs.edit()
            .putString(KEY_PRIMARY_URL, primaryUrl.trim())
            .putString(KEY_FALLBACK_URL, fallbackUrl.trim())
            .putBoolean(KEY_SHOW_TEST_TAB, showTestTab)
            .apply()
        notifySettingsChanged()
    }

    override fun saveToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        val encrypted = crypto.encrypt(clean)
        prefs.edit()
            .putString(KEY_TOKEN_ENC, encrypted)
            .apply()
        notifySettingsChanged()
    }

    override fun getToken(): String? {
        val encrypted = prefs.getString(KEY_TOKEN_ENC, null) ?: return null
        return crypto.decrypt(encrypted)
    }

    override fun hasToken(): Boolean = !prefs.getString(KEY_TOKEN_ENC, null).isNullOrBlank()

    override fun clearToken() {
        prefs.edit()
            .remove(KEY_TOKEN_ENC)
            .apply()
        notifySettingsChanged()
    }

    override fun saveMenuConfig(config: MenuConfig?) {
        val editor = prefs.edit()
        if (config == null) {
            editor.remove(KEY_MENU_CONFIG_JSON)
        } else {
            editor.putString(KEY_MENU_CONFIG_JSON, MenuConfigValidator.encode(config))
        }
        editor.apply()
        notifySettingsChanged()
    }

    override fun loadMenuConfig(): MenuConfig? {
        val raw = prefs.getString(KEY_MENU_CONFIG_JSON, null) ?: return null
        return when (val result = validator.parseAndValidate(raw)) {
            is MenuConfigResult.Valid -> result.config
            is MenuConfigResult.Invalid -> null
        }
    }

    private fun notifySettingsChanged() {
        appContext.sendBroadcast(
            Intent(ACTION_SETTINGS_CHANGED).setPackage(appContext.packageName),
        )
    }

    companion object {
        const val ACTION_SETTINGS_CHANGED = "com.wackearl.hauto.ACTION_SETTINGS_CHANGED"
        private const val PREFS_NAME = "hauto_settings"
        private const val KEY_PRIMARY_URL = "primary_url"
        private const val KEY_FALLBACK_URL = "fallback_url"
        private const val KEY_TOKEN_ENC = "token_enc"
        private const val KEY_MENU_CONFIG_JSON = "menu_config_json"
        private const val KEY_SHOW_TEST_TAB = "show_test_tab"
    }
}
