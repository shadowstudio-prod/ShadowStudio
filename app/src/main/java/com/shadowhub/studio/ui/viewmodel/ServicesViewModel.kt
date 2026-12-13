package com.shadowhub.studio.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.AppDisplayInfo
import com.shadowhub.studio.data.model.AppStatus
import com.shadowhub.studio.data.model.AvailableServices
import com.shadowhub.studio.data.model.ConnectionResult
import com.shadowhub.studio.data.model.toDisplayInfo
import com.shadowhub.studio.data.repository.CustomAppRepository
import com.shadowhub.studio.data.repository.NetworkConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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
 * ViewModel for the Services screen.
 *
 * Merges built-in Service-type entries with user-created Service-type entries
 * into a flat list of [AppDisplayInfo]. User-created services with
 * [AppDisplayInfo.openInWebView] = true are tappable; others are status-only.
 */
@HiltViewModel
class ServicesViewModel @Inject constructor(
    application: Application,
    private val repository: NetworkConfigRepository,
    private val customAppRepository: CustomAppRepository
) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>()

    val services: StateFlow<List<AppDisplayInfo>> = combine(
        repository.getVisibleServicesFlow(),
        customAppRepository.getAllFlow()
    ) { configs, customEntries ->
        val customMap = customEntries.associateBy { it.id }
        configs.mapNotNull { config ->
            val builtin = AvailableServices.getServiceById(config.appId)
            if (builtin != null) return@mapNotNull builtin.toDisplayInfo(context)
            customMap[config.appId]?.toDisplayInfo()
        }
    }.stateIn(
        scope   = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _serviceStatuses = MutableStateFlow<Map<String, AppStatus>>(emptyMap())
    val serviceStatuses: StateFlow<Map<String, AppStatus>> = _serviceStatuses.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        viewModelScope.launch {
            services.collect { list ->
                if (list.isNotEmpty() && _serviceStatuses.value.isEmpty()) refreshStatuses()
            }
        }
    }

    fun refreshStatuses() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val results = services.value.map { info ->
                async {
                    val startTime  = System.currentTimeMillis()
                    val serviceUrl = repository.buildServiceUrlWithFailover(info.id)
                    if (!serviceUrl.isValid || serviceUrl.url.isBlank()) {
                        return@async info.id to AppStatus(
                            appId        = info.id,
                            isOnline     = false,
                            lastChecked  = System.currentTimeMillis(),
                            errorMessage = "Not configured"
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

            _serviceStatuses.value = results.toMap()
            _isRefreshing.value    = false
        }
    }
}
