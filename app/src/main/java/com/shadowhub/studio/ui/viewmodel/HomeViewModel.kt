package com.shadowhub.studio.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.AppDisplayInfo
import com.shadowhub.studio.data.model.AppNetworkConfig
import com.shadowhub.studio.data.model.AppStatus
import com.shadowhub.studio.data.model.AvailableServices
import com.shadowhub.studio.data.model.ConnectionResult
import com.shadowhub.studio.data.model.CustomAppEntry
import com.shadowhub.studio.data.model.toDisplayInfo
import com.shadowhub.studio.data.repository.CustomAppRepository
import com.shadowhub.studio.data.repository.NetworkConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Home dashboard.
 *
 * Exposes the visible App-type entries ([apps]) and Service-type entries ([services]) as
 * [AppDisplayInfo] lists, plus one [statuses] map that covers both, so Home can show
 * "online / total" for each group. The entry lists themselves are shown on the Apps and
 * Services screens, which run their own status checks.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    application: Application,
    private val repository: NetworkConfigRepository,
    private val customAppRepository: CustomAppRepository
) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>()

    val apps: StateFlow<List<AppDisplayInfo>> = combine(
        repository.getVisibleAppsFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries -> resolve(configs, customEntries) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val services: StateFlow<List<AppDisplayInfo>> = combine(
        repository.getVisibleServicesFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries -> resolve(configs, customEntries) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _statuses = MutableStateFlow<Map<String, AppStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, AppStatus>> = _statuses.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            combine(apps, services) { a, s -> a + s }.collect { all ->
                // Check whenever an entry has no status yet: first load, or one that just appeared.
                // Apps and services arrive from separate flows, so a single "is empty" test would
                // miss whichever group loads second.
                if (all.any { it.id !in _statuses.value }) refreshStatuses()
            }
        }
    }

    /** Built-in entry first, then the user's custom entry with the same id. */
    private fun resolve(
        configs: List<AppNetworkConfig>,
        customEntries: List<CustomAppEntry>
    ): List<AppDisplayInfo> {
        val customMap = customEntries.associateBy { it.id }
        return configs.mapNotNull { config ->
            val builtin = AvailableServices.getServiceById(config.appId)
            if (builtin != null) return@mapNotNull builtin.toDisplayInfo(context)
            customMap[config.appId]?.toDisplayInfo()
        }
    }

    /** Re-checks every visible app and service. A newer call replaces one still running. */
    fun refreshStatuses() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _isRefreshing.value = true
            val results = (apps.value + services.value).map { info ->
                async {
                    val startTime  = System.currentTimeMillis()
                    val serviceUrl = repository.buildServiceUrlWithFailover(info.id)
                    if (!serviceUrl.isValid || serviceUrl.url.isBlank()) {
                        return@async info.id to AppStatus(
                            appId        = info.id,
                            isOnline     = false,
                            lastChecked  = System.currentTimeMillis(),
                            errorMessage = "No URL configured"
                        )
                    }
                    val result       = repository.testConnection(serviceUrl.url)
                    val responseTime = System.currentTimeMillis() - startTime
                    info.id to AppStatus(
                        appId          = info.id,
                        isOnline       = result is ConnectionResult.Success,
                        lastChecked    = System.currentTimeMillis(),
                        responseTimeMs = responseTime
                    )
                }
            }.awaitAll()

            _statuses.value     = results.toMap()
            _isRefreshing.value = false
        }
    }
}
