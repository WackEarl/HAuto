package com.wackearl.hauto.ui

import com.wackearl.hauto.text.ResourceTextSource
import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import com.wackearl.hauto.R
import com.wackearl.hauto.config.EntitySelectionConfigBuilder
import com.wackearl.hauto.network.HaResult
import com.wackearl.hauto.network.HomeAssistantClient
import com.wackearl.hauto.network.UrlValidationResult
import com.wackearl.hauto.network.UrlValidator
import com.wackearl.hauto.storage.EncryptedSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SettingsActivity : Activity() {

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var settingsRepository: EncryptedSettingsRepository
    private lateinit var haClient: HomeAssistantClient
    private lateinit var urlValidator: UrlValidator
    private lateinit var selectionBuilder: EntitySelectionConfigBuilder

    private lateinit var inputPrimaryUrl: EditText
    private lateinit var inputFallbackUrl: EditText
    private lateinit var inputToken: EditText
    private lateinit var textTokenStatus: TextView
    private lateinit var checkboxShowTestTab: CheckBox
    private lateinit var textStatusMessage: TextView
    private lateinit var textEntriesSummary: TextView
    private lateinit var buttonChooseEntries: Button
    private lateinit var buttonClearToken: Button
    private lateinit var buttonTestConnection: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarInsets.setContentViewWithInsets(this, R.layout.activity_settings, R.id.settings_scroll)

        settingsRepository = EncryptedSettingsRepository(applicationContext)
        val texts = ResourceTextSource(applicationContext)
        haClient = HomeAssistantClient(texts)
        urlValidator = UrlValidator(texts)
        selectionBuilder = EntitySelectionConfigBuilder(texts)

        inputPrimaryUrl = findViewById(R.id.input_primary_url)
        inputFallbackUrl = findViewById(R.id.input_fallback_url)
        inputToken = findViewById(R.id.input_token)
        // Password input switches the field to a monospace font; keep the
        // normal UI font for both the hint and the entered token.
        inputToken.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        inputToken.typeface = Typeface.SANS_SERIF
        textTokenStatus = findViewById(R.id.text_token_status)
        checkboxShowTestTab = findViewById(R.id.checkbox_show_test_tab)
        textStatusMessage = findViewById(R.id.text_status_message)
        textEntriesSummary = findViewById(R.id.text_entries_summary)
        buttonChooseEntries = findViewById(R.id.button_choose_entries)
        buttonClearToken = findViewById(R.id.button_clear_token)
        buttonTestConnection = findViewById(R.id.button_test_connection)

        findViewById<Button>(R.id.button_save).setOnClickListener { saveSettings() }
        buttonTestConnection.setOnClickListener { testConnection() }
        buttonChooseEntries.setOnClickListener { openEntityPicker() }
        buttonClearToken.setOnClickListener { clearToken() }

        refreshUiFromStore()
    }

    override fun onResume() {
        super.onResume()
        refreshUiFromStore()
    }

    override fun onDestroy() {
        activityScope.cancel()
        super.onDestroy()
    }

    private fun refreshUiFromStore() {
        val snapshot = settingsRepository.loadSnapshot()
        if (inputPrimaryUrl.text.isNullOrEmpty() && snapshot.primaryUrl.isNotEmpty()) {
            inputPrimaryUrl.setText(snapshot.primaryUrl)
        }
        if (inputFallbackUrl.text.isNullOrEmpty() && snapshot.fallbackUrl.isNotEmpty()) {
            inputFallbackUrl.setText(snapshot.fallbackUrl)
        }
        checkboxShowTestTab.isChecked = snapshot.showTestTab

        if (snapshot.hasToken) {
            textTokenStatus.setText(R.string.settings_token_saved)
            inputToken.setHint(R.string.settings_token_hint_saved)
            buttonClearToken.isEnabled = true
        } else {
            textTokenStatus.setText(R.string.settings_token_missing)
            inputToken.setHint(R.string.settings_token_hint_empty)
            buttonClearToken.isEnabled = false
        }

        val selectedCount = selectionBuilder.extractSelections(snapshot.menuConfig).size
        textEntriesSummary.text = if (selectedCount == 0) {
            getString(R.string.settings_entries_summary_none)
        } else {
            getString(R.string.settings_entries_summary_count, selectedCount)
        }

        val readyForHa = snapshot.primaryUrl.isNotBlank() && snapshot.hasToken
        buttonChooseEntries.isEnabled = readyForHa
    }

    private fun saveSettings(): Boolean {
        val primaryValidation = urlValidator.validateHttpsUrl(
            inputPrimaryUrl.text?.toString().orEmpty(),
            allowEmpty = false,
        )
        if (primaryValidation is UrlValidationResult.Invalid) {
            textStatusMessage.text = primaryValidation.errorMessage
            return false
        }

        val fallbackValidation = urlValidator.validateHttpsUrl(
            inputFallbackUrl.text?.toString().orEmpty(),
            allowEmpty = true,
        )
        if (fallbackValidation is UrlValidationResult.Invalid) {
            textStatusMessage.text = getString(R.string.settings_fallback_url_error, fallbackValidation.errorMessage)
            return false
        }

        val normalizedPrimary = (primaryValidation as UrlValidationResult.Valid).normalizedUrl
        val normalizedFallback = (fallbackValidation as UrlValidationResult.Valid).normalizedUrl

        settingsRepository.saveUrlsAndTestTab(
            primaryUrl = normalizedPrimary,
            fallbackUrl = normalizedFallback,
            showTestTab = checkboxShowTestTab.isChecked,
        )
        inputPrimaryUrl.setText(normalizedPrimary)
        inputFallbackUrl.setText(normalizedFallback)

        val newToken = inputToken.text?.toString()?.trim().orEmpty()
        if (newToken.isNotEmpty()) {
            settingsRepository.saveToken(newToken)
            inputToken.setText("")
        }

        textStatusMessage.setText(R.string.settings_saved_ok)
        refreshUiFromStore()
        return true
    }

    private fun testConnection() {
        if (!saveSettings()) return

        val snapshot = settingsRepository.loadSnapshot()
        val token = settingsRepository.getToken().orEmpty()
        if (snapshot.primaryUrl.isBlank() || token.isBlank()) {
            textStatusMessage.setText(R.string.settings_need_url_and_token)
            return
        }

        buttonTestConnection.isEnabled = false
        textStatusMessage.setText(R.string.settings_testing)

        activityScope.launch {
            val result = haClient.testConnection(
                primaryUrl = snapshot.primaryUrl,
                fallbackUrl = snapshot.fallbackUrl,
                token = token,
            )
            buttonTestConnection.isEnabled = true
            textStatusMessage.text = when (result) {
                is HaResult.Success -> getString(R.string.settings_connection_ok)
                is HaResult.Error -> result.message
            }
        }
    }

    private fun openEntityPicker() {
        val snapshot = settingsRepository.loadSnapshot()
        if (snapshot.primaryUrl.isBlank() || !snapshot.hasToken) {
            textStatusMessage.setText(R.string.settings_need_url_and_token)
            return
        }
        startActivity(Intent(this, EntityPickerActivity::class.java))
    }

    private fun clearToken() {
        settingsRepository.clearToken()
        inputToken.setText("")
        textStatusMessage.setText(R.string.settings_token_cleared)
        refreshUiFromStore()
    }
}
