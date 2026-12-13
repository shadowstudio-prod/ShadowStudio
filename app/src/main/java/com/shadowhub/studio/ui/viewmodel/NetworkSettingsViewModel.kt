package com.shadowhub.studio.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.AppNetworkConfig
import com.shadowhub.studio.data.model.ConnectionResult
import com.shadowhub.studio.data.model.GlobalNetworkConfig
import com.shadowhub.studio.data.repository.CustomAppRepository
import com.shadowhub.studio.data.repository.DeleteResult
import com.shadowhub.studio.data.repository.NetworkConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Network Settings screen.
 *
 * v1.4.1: Deletion limit removed.
 * v1.6.2: Path suffix immediate save; back button; pill repositioning.
 * v9:     Custom URL mode per app/service.
 * v1.8.0: Custom URL is no longer tied to a service's openInWebView flag, so the
 *         serviceWebViewFlags map that used to drive the greyed-out toggle is gone.
 * v9b:    Custom URL toggle and URL bar moved into the Advanced Settings dialog.
 *         The card now reflects [AppNetworkConfig.useCustomUrl] directly from the
 *         DB Flow. Custom URL settings are saved immediately via [saveCustomUrlSettings]
 *         when the user taps Save in the dialog — no pending state needed.
 *         Protocol and port changes remain batched with the global Save button.
 */
@HiltViewModel
class NetworkSettingsViewModel @Inject constructor(
    private val repository: NetworkConfigRepository,
    private val customAppRepository: CustomAppRepository
) : ViewModel() {

    val globalConfig: StateFlow<GlobalNetworkConfig?> = repository
        .getGlobalConfigFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val appConfigs: StateFlow<List<AppNetworkConfig>> = repository
        .getVisibleAppsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val serviceConfigs: StateFlow<List<AppNetworkConfig>> = repository
        .getVisibleServicesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customNames: StateFlow<Map<String, String>> = customAppRepository
        .getAllFlow()
        .map { entries -> entries.associate { it.id to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // ── Pending state (protocol + port only — flushed on global Save) ─────────

    private val _pendingProtocols = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _pendingPorts     = MutableStateFlow<Map<String, Int>>(emptyMap())

    private val _isSaving    = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saveResult  = MutableStateFlow<Boolean?>(null)
    val saveResult: StateFlow<Boolean?> = _saveResult.asStateFlow()

    private val _deleteResult = MutableStateFlow<DeleteResult?>(null)
    val deleteResult: StateFlow<DeleteResult?> = _deleteResult.asStateFlow()

    /** Emits the app name when a dialog save succeeds so the screen can show a snackbar. */
    private val _dialogSaved = MutableStateFlow<String?>(null)
    val dialogSaved: StateFlow<String?> = _dialogSaved.asStateFlow()

    init {
        viewModelScope.launch { repository.initializeDefaults() }
    }

    // ── Pending protocol / port changes (batched with global Save) ────────────

    fun updateAppProtocol(appId: String, protocol: String) {
        _pendingProtocols.value = _pendingProtocols.value + (appId to protocol)
    }

    fun updateAppPort(appId: String, port: Int) {
        _pendingPorts.value = _pendingPorts.value + (appId to port)
    }

    // ── Global Save (protocol + port + global hosts) ──────────────────────────

    fun saveConfiguration(primaryHost: String, backupHost: String) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                repository.updatePrimaryHost(primaryHost.trim())
                repository.updateBackupHost(backupHost.trim())

                val protocols = _pendingProtocols.value
                val ports     = _pendingPorts.value
                (protocols.keys + ports.keys).toSet().forEach { appId ->
                    val current  = repository.getAppConfig(appId) ?: return@forEach
                    val protocol = protocols[appId] ?: current.protocol
                    val port     = ports[appId]     ?: current.port
                    repository.updateAppProtocolAndPort(appId, protocol, port)
                }

                _pendingProtocols.value = emptyMap()
                _pendingPorts.value     = emptyMap()
                _saveResult.value       = true
            } catch (e: Exception) {
                _saveResult.value = false
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun clearSaveResult() { _saveResult.value = null }

    // ── Advanced Settings dialog — immediate save (path suffix + custom URL) ──

    /**
     * Saves both the path suffix and the Custom URL settings in a single dialog
     * Save action. Both writes are immediate (not batched with the global Save).
     *
     * [displayName] is used only for the snackbar confirmation.
     */
    fun saveAdvancedSettings(
        appId        : String,
        rawPath      : String,
        useCustomUrl : Boolean,
        rawCustomUrl : String,
        displayName  : String
    ) {
        viewModelScope.launch {
            try {
                repository.updateAppCustomPath(appId, rawPath)
                repository.saveCustomUrlSettings(appId, useCustomUrl, rawCustomUrl)
                _dialogSaved.value = displayName
            } catch (_: Exception) { }
        }
    }

    fun clearDialogSaved() { _dialogSaved.value = null }

    // ── Delete custom entry ───────────────────────────────────────────────────

    fun deleteApp(appId: String) {
        viewModelScope.launch {
            _deleteResult.value = customAppRepository.deleteEntry(appId)
        }
    }

    fun clearDeleteResult() { _deleteResult.value = null }

    // ── Connection test ───────────────────────────────────────────────────────

    suspend fun testConnection(appId: String): ConnectionResult {
        val serviceUrl = repository.buildServiceUrlWithFailover(appId)
        if (!serviceUrl.isValid || serviceUrl.url.isBlank()) {
            return ConnectionResult.Error(
                Exception("No URL configured"),
                "Configure a host and port first"
            )
        }
        return repository.testConnection(serviceUrl.url)
    }
}
