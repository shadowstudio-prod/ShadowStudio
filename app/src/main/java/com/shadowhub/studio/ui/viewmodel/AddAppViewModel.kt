package com.shadowhub.studio.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.ALL_PICKABLE_ICONS
import com.shadowhub.studio.data.model.CustomAppEntry
import com.shadowhub.studio.data.repository.CustomAppRepository
import com.shadowhub.studio.data.repository.DeleteResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * ViewModel for the Add New app/service feature.
 *
 * v1.4.1: Deletion limit removed.
 * v1.8.0: new entries also store the picked icon's stable key ([CustomAppEntry.iconKey]),
 *         derived from [iconResId] via [ALL_PICKABLE_ICONS], so the icon survives
 *         resource-ID renumbering in future updates.
 * v9b:    [addEntry] now accepts [useCustomUrl] and [customUrl] and forwards them
 *         to [CustomAppRepository.createEntry] so the initial [AppNetworkConfig]
 *         row is seeded correctly. No separate save call is needed after creation.
 */
@HiltViewModel
class AddAppViewModel @Inject constructor(
    private val customAppRepository: CustomAppRepository
) : ViewModel() {

    private val _dialogState = MutableStateFlow<AddAppDialogState>(AddAppDialogState.Hidden)
    val dialogState: StateFlow<AddAppDialogState> = _dialogState.asStateFlow()

    private val _operationResult = MutableStateFlow<OperationResult?>(null)
    val operationResult: StateFlow<OperationResult?> = _operationResult.asStateFlow()

    // ── Dialog navigation ─────────────────────────────────────────────────────

    fun showTypeSelection() { _dialogState.value = AddAppDialogState.SelectingType }

    fun onTypeSelected(isService: Boolean) { _dialogState.value = AddAppDialogState.FillingForm(isService) }

    fun dismissDialog() { _dialogState.value = AddAppDialogState.Hidden }

    // ── Create ────────────────────────────────────────────────────────────────

    /**
     * Validates the form and creates the new entry.
     *
     * [useCustomUrl] and [customUrl] are forwarded to [createEntry] so the
     * paired [AppNetworkConfig] is seeded with the correct Custom URL state
     * from the moment of creation.
     */
    fun addEntry(
        name         : String,
        description  : String,
        iconResId    : Int,
        isService    : Boolean,
        openInWebView: Boolean,
        useCustomUrl : Boolean  = false,
        customUrl    : String   = ""
    ) {
        if (name.isBlank()) {
            _operationResult.value = OperationResult.Error("Name cannot be empty")
            return
        }
        if (iconResId == 0) {
            _operationResult.value = OperationResult.Error("Please select an icon")
            return
        }

        viewModelScope.launch {
            val entry = CustomAppEntry(
                id            = UUID.randomUUID().toString(),
                displayName   = name.trim(),
                description   = description.trim().ifBlank { name.trim() },
                iconResId     = iconResId,
                iconKey       = ALL_PICKABLE_ICONS.firstOrNull { it.resId == iconResId }?.key.orEmpty(),
                isService     = isService,
                openInWebView = openInWebView
            )
            customAppRepository.createEntry(
                entry        = entry,
                useCustomUrl = useCustomUrl,
                rawCustomUrl = customUrl
            )
            _operationResult.value = OperationResult.Added(entry.displayName)
            _dialogState.value     = AddAppDialogState.Hidden
        }
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    fun deleteEntry(appId: String) {
        viewModelScope.launch {
            when (customAppRepository.deleteEntry(appId)) {
                is DeleteResult.Success  -> _operationResult.value = OperationResult.Deleted
                is DeleteResult.NotFound -> _operationResult.value = OperationResult.Error("Entry not found")
            }
        }
    }

    fun clearResult() { _operationResult.value = null }
}

// ── Dialog state ──────────────────────────────────────────────────────────────

sealed class AddAppDialogState {
    data object Hidden        : AddAppDialogState()
    data object SelectingType : AddAppDialogState()
    data class  FillingForm(val isService: Boolean) : AddAppDialogState()
}

// ── Operation result ──────────────────────────────────────────────────────────

sealed class OperationResult {
    data class Added(val name: String) : OperationResult()
    data object Deleted                : OperationResult()
    data class Error(val message: String) : OperationResult()
}
