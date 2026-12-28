package com.wackearl.hauto.ui

import com.wackearl.hauto.text.ResourceTextSource
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.wackearl.hauto.R
import com.wackearl.hauto.config.EntityPickerFilter
import com.wackearl.hauto.config.EntitySelectionConfigBuilder
import com.wackearl.hauto.config.HaEntitySummary
import com.wackearl.hauto.config.MenuConfigResult
import com.wackearl.hauto.config.MenuConfigValidator
import com.wackearl.hauto.config.PickerDomain
import com.wackearl.hauto.config.SelectedEntity
import com.wackearl.hauto.network.HaResult
import com.wackearl.hauto.network.HomeAssistantClient
import com.wackearl.hauto.storage.EncryptedSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class EntityPickerActivity : Activity() {

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var settingsRepository: EncryptedSettingsRepository
    private lateinit var haClient: HomeAssistantClient
    private lateinit var adapter: EntityPickerAdapter
    private lateinit var pickerFilter: EntityPickerFilter
    private lateinit var selectionBuilder: EntitySelectionConfigBuilder

    private lateinit var inputSearch: EditText
    private lateinit var chipsContainer: LinearLayout
    private lateinit var checkboxOnlySelected: CheckBox
    private lateinit var checkboxHideUnavailable: CheckBox
    private lateinit var textCount: TextView
    private lateinit var progressLoading: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var textError: TextView
    private lateinit var textEmpty: TextView
    private lateinit var recyclerView: RecyclerView

    private var allEntities: List<HaEntitySummary> = emptyList()
    private var entitiesById: Map<String, HaEntitySummary> = emptyMap()
    private var selected: MutableList<SelectedEntity> = mutableListOf()
    private val activeDomains: MutableSet<PickerDomain> = PickerDomain.defaultFilterSet().toMutableSet()
    private var currentQuery: String = ""
    private var searchDebounceJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarInsets.setContentViewWithInsets(this, R.layout.activity_entity_picker, R.id.picker_content)

        settingsRepository = EncryptedSettingsRepository(applicationContext)
        val texts = ResourceTextSource(applicationContext)
        pickerFilter = EntityPickerFilter(texts)
        selectionBuilder = EntitySelectionConfigBuilder(texts)
        haClient = HomeAssistantClient(texts)

        inputSearch = findViewById(R.id.input_search)
        chipsContainer = findViewById(R.id.container_domain_chips)
        checkboxOnlySelected = findViewById(R.id.checkbox_only_selected)
        checkboxHideUnavailable = findViewById(R.id.checkbox_hide_unavailable)
        textCount = findViewById(R.id.text_picker_count)
        progressLoading = findViewById(R.id.progress_loading)
        errorContainer = findViewById(R.id.container_error)
        textError = findViewById(R.id.text_error)
        textEmpty = findViewById(R.id.text_empty)
        recyclerView = findViewById(R.id.recycler_entities)

        selected = selectionBuilder
            .extractSelections(settingsRepository.loadMenuConfig())
            .toMutableList()

        adapter = EntityPickerAdapter(
            onToggle = ::handleToggle,
            onMoveUp = ::handleMoveUp,
            onMoveDown = ::handleMoveDown,
            onRename = ::showRenameDialog,
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        buildDomainChips()
        setupListeners()
        loadStates()
    }

    override fun onDestroy() {
        activityScope.cancel()
        super.onDestroy()
    }

    private fun buildDomainChips() {
        chipsContainer.removeAllViews()
        for (domain in PickerDomain.entries) {
            val chip = ToggleButton(this).apply {
                textOn = getString(domain.labelRes)
                textOff = getString(domain.labelRes)
                isChecked = domain in activeDomains
                isAllCaps = false
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        activeDomains += domain
                    } else {
                        activeDomains -= domain
                    }
                    applyFilter()
                }
            }
            chipsContainer.addView(chip)
        }
    }

    private fun setupListeners() {
        inputSearch.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val next = s?.toString().orEmpty()
                    searchDebounceJob?.cancel()
                    searchDebounceJob = activityScope.launch {
                        delay(SEARCH_DEBOUNCE_MS)
                        currentQuery = next
                        applyFilter()
                    }
                }
            },
        )

        checkboxOnlySelected.setOnCheckedChangeListener { _, _ -> applyFilter() }
        checkboxHideUnavailable.setOnCheckedChangeListener { _, _ -> applyFilter() }
        findViewById<Button>(R.id.button_retry).setOnClickListener { loadStates() }
        findViewById<Button>(R.id.button_save_selection).setOnClickListener { saveSelection() }
    }

    private fun loadStates() {
        val snapshot = settingsRepository.loadSnapshot()
        val token = settingsRepository.getToken().orEmpty()
        if (snapshot.primaryUrl.isBlank() || token.isBlank()) {
            showError(getString(R.string.settings_need_url_and_token))
            return
        }

        progressLoading.visibility = View.VISIBLE
        errorContainer.visibility = View.GONE
        textEmpty.visibility = View.GONE
        recyclerView.visibility = View.GONE

        activityScope.launch {
            val result = haClient.getAllStates(
                primaryUrl = snapshot.primaryUrl,
                fallbackUrl = snapshot.fallbackUrl,
                token = token,
            )
            progressLoading.visibility = View.GONE
            when (result) {
                is HaResult.Success -> {
                    allEntities = result.data
                    entitiesById = result.data.associateBy { it.entityId }
                    recyclerView.visibility = View.VISIBLE
                    applyFilter()
                }

                is HaResult.Error -> showError(result.message)
            }
        }
    }

    private fun showError(message: String) {
        progressLoading.visibility = View.GONE
        recyclerView.visibility = View.GONE
        textEmpty.visibility = View.GONE
        errorContainer.visibility = View.VISIBLE
        textError.text = message
    }

    private fun applyFilter() {
        val rows = pickerFilter.filter(
            allEntities = allEntities,
            selected = selected,
            query = currentQuery,
            activeDomains = activeDomains,
            onlySelected = checkboxOnlySelected.isChecked,
            hideUnavailable = checkboxHideUnavailable.isChecked,
        )
        adapter.submitList(rows)
        textCount.text = getString(R.string.picker_count_info, rows.size, selected.size)
        textEmpty.visibility = if (rows.isEmpty() && errorContainer.visibility != View.VISIBLE) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun handleToggle(entityId: String, checked: Boolean) {
        if (checked) {
            if (selected.none { it.entityId == entityId }) {
                val summary = entitiesById[entityId]
                val domain = summary?.domain ?: entityId.substringBefore('.')
                selected.add(
                    SelectedEntity(
                        entityId = entityId,
                        domain = domain,
                        displayTitle = summary?.friendlyName ?: entityId,
                        deviceClass = summary?.deviceClass,
                        unit = summary?.unit,
                    ),
                )
            }
        } else {
            selected.removeAll { it.entityId == entityId }
        }
        applyFilter()
    }

    private fun handleMoveUp(selectedIndex: Int) {
        selected = EntityPickerFilter.moveUp(selected, selectedIndex).toMutableList()
        applyFilter()
    }

    private fun handleMoveDown(selectedIndex: Int) {
        selected = EntityPickerFilter.moveDown(selected, selectedIndex).toMutableList()
        applyFilter()
    }

    private fun showRenameDialog(entityId: String, currentTitle: String) {
        val editText = EditText(this).apply {
            setText(currentTitle)
            setSelection(currentTitle.length)
            isSingleLine = true
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.picker_rename_title)
            .setView(editText)
            .setPositiveButton(R.string.picker_rename_ok) { _, _ ->
                val newTitle = editText.text?.toString()?.trim().orEmpty()
                if (newTitle.isNotEmpty()) {
                    val idx = selected.indexOfFirst { it.entityId == entityId }
                    if (idx >= 0) {
                        selected[idx] = selected[idx].copy(displayTitle = newTitle)
                        applyFilter()
                    }
                }
            }
            .setNegativeButton(R.string.picker_rename_cancel, null)
            .show()
    }

    private fun saveSelection() {
        val config = selectionBuilder.buildConfig(selected)
        if (config == null) {
            settingsRepository.saveMenuConfig(null)
            finish()
            return
        }
        when (val validation = MenuConfigValidator(ResourceTextSource(applicationContext)).validate(config)) {
            is MenuConfigResult.Valid -> {
                settingsRepository.saveMenuConfig(validation.config)
                Toast.makeText(this, R.string.settings_saved_ok, Toast.LENGTH_SHORT).show()
                finish()
            }

            is MenuConfigResult.Invalid -> {
                AlertDialog.Builder(this)
                    .setTitle(R.string.picker_invalid_selection)
                    .setMessage(validation.message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 200L
    }
}
