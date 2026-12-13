package com.shadowhub.studio.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.AppDisplayInfo
import com.shadowhub.studio.data.model.AvailableServices
import com.shadowhub.studio.data.model.toDisplayInfo
import com.shadowhub.studio.data.repository.CustomAppRepository
import com.shadowhub.studio.data.repository.NetworkConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Provides the navigation drawer with visible, sorted entries as [AppDisplayInfo]:
 * [visibleApps] (App-type) and [visibleWebServices] (Service-type entries that have
 * "Opens in WebView" on; status-only services are not listed). Merges built-in entries
 * (resolved via [AvailableServices]) with user-created entries (from [CustomAppRepository]).
 *
 * Also exposes [customDisplayNames] — a flat map of ALL custom entry IDs
 * (both App-type and Service-type) to their user-supplied display names.
 * This is used by [MainActivity] to resolve the TopAppBar title for custom
 * entries when the WebView is open, covering cases that [visibleApps]
 * cannot handle (Service-type custom entries, or App-type entries before the
 * first Flow emission reaches the UI).
 */
@HiltViewModel
class DrawerViewModel @Inject constructor(
    application: Application,
    private val repository: NetworkConfigRepository,
    private val customAppRepository: CustomAppRepository
) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>()

    /** Visible App-type entries for the drawer's Apps section. */
    val visibleApps: StateFlow<List<AppDisplayInfo>> = combine(
        repository.getVisibleAppsFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries ->
        val customMap = customEntries.associateBy { it.id }
        configs.mapNotNull { config ->
            val builtin = AvailableServices.getServiceById(config.appId)
            if (builtin != null) return@mapNotNull builtin.toDisplayInfo(context)
            customMap[config.appId]?.toDisplayInfo()
        }
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    /** Visible Service-type entries that open a WebView, for the drawer's Services section. */
    val visibleWebServices: StateFlow<List<AppDisplayInfo>> = combine(
        repository.getVisibleServicesFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries ->
        val customMap = customEntries.associateBy { it.id }
        configs.mapNotNull { config ->
            val builtin = AvailableServices.getServiceById(config.appId)
            if (builtin != null) return@mapNotNull builtin.toDisplayInfo(context)
            customMap[config.appId]?.toDisplayInfo()
        }.filter { it.openInWebView }
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    /**
     * Maps every custom entry's UUID to its display name, regardless of type.
     *
     * Covers:
     *   - Custom App entries  — also present in [visibleApps], but this
     *     map resolves correctly even before the first combined Flow emission.
     *   - Custom Service entries — absent from [visibleApps] (which is
     *     App-type only), so without this map they would fall through to the
     *     app-name string in the WebView title fallback.
     *
     * Built-in entries are NOT included — their names come from string
     * resources via [AvailableServices] and are always resolved first.
     */
    val customDisplayNames: StateFlow<Map<String, String>> = customAppRepository
        .getAllFlow()
        .map { entries -> entries.associate { it.id to it.displayName } }
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )
}
