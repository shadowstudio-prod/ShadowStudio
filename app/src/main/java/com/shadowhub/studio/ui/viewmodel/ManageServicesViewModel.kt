package com.shadowhub.studio.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.AppDisplayInfo
import com.shadowhub.studio.data.model.AppNetworkConfig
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
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Pairs an [AppDisplayInfo] with its persisted [AppNetworkConfig].
 * Works for both built-in and custom entries.
 */
data class ServiceManageItem(
    val displayInfo: AppDisplayInfo,
    val config: AppNetworkConfig
)

/**
 * ViewModel for the Visibility Manager screen.
 *
 * Exposes two independent lists split by serviceType:
 *   [apps]         — serviceType == "APP"  (shown in the Apps dropdown tile)
 *   [serviceItems] — serviceType == "SERVICE" (shown in the Services dropdown tile)
 *
 * Sort order is independent per section. Every query filters by serviceType before
 * sorting by sortIndex, so the two sections never compete and the absolute values do not
 * matter: [NetworkConfigRepository.updateSortOrder] simply re-indexes the reordered
 * list from 0.
 */
@HiltViewModel
class ManageServicesViewModel @Inject constructor(
    application: Application,
    private val repository: NetworkConfigRepository,
    private val customAppRepository: CustomAppRepository
) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>()

    /** All entries (visible + hidden, built-in + custom), combined from DB. */
    private val allItems = combine(
        repository.getAllAppConfigsFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries ->
        val customMap = customEntries.associateBy { it.id }
        configs.mapNotNull { config ->
            val displayInfo = AvailableServices.getServiceById(config.appId)?.toDisplayInfo(context)
                ?: customMap[config.appId]?.toDisplayInfo()
                ?: return@mapNotNull null
            ServiceManageItem(displayInfo = displayInfo, config = config)
        }
    }

    /** App-type entries only — shown in the Apps collapsible tile. */
    val apps: StateFlow<List<ServiceManageItem>> = allItems
        .map { list -> list.filter { it.config.serviceType == "APP" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Service-type entries only — shown in the Services collapsible tile. */
    val serviceItems: StateFlow<List<ServiceManageItem>> = allItems
        .map { list -> list.filter { it.config.serviceType == "SERVICE" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ── Visibility ────────────────────────────────────────────────────────────

    fun setHidden(appId: String, isHidden: Boolean) {
        viewModelScope.launch { repository.setAppHidden(appId, isHidden) }
    }

    // ── Sort Order — Apps ─────────────────────────────────────────────────────

    fun moveAppUp(index: Int) {
        if (index <= 0) return
        val list = apps.value.toMutableList()
        val item = list.removeAt(index)
        list.add(index - 1, item)
        viewModelScope.launch {
            repository.updateSortOrder(
                list.mapIndexed { i, it -> it.config.copy(sortIndex = i) }
            )
        }
    }

    fun moveAppDown(index: Int) {
        val list = apps.value.toMutableList()
        if (index >= list.lastIndex) return
        val item = list.removeAt(index)
        list.add(index + 1, item)
        viewModelScope.launch {
            repository.updateSortOrder(
                list.mapIndexed { i, it -> it.config.copy(sortIndex = i) }
            )
        }
    }

    // ── Sort Order — Services ─────────────────────────────────────────────────

    fun moveServiceUp(index: Int) {
        if (index <= 0) return
        val list = serviceItems.value.toMutableList()
        val item = list.removeAt(index)
        list.add(index - 1, item)
        viewModelScope.launch {
            repository.updateSortOrder(
                list.mapIndexed { i, it -> it.config.copy(sortIndex = i) }
            )
        }
    }

    fun moveServiceDown(index: Int) {
        val list = serviceItems.value.toMutableList()
        if (index >= list.lastIndex) return
        val item = list.removeAt(index)
        list.add(index + 1, item)
        viewModelScope.launch {
            repository.updateSortOrder(
                list.mapIndexed { i, it -> it.config.copy(sortIndex = i) }
            )
        }
    }
}
