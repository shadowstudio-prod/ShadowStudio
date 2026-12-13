package com.shadowhub.studio.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadowhub.studio.data.model.ServiceUrl
import com.shadowhub.studio.data.repository.NetworkConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Service WebView screen.
 *
 * v1.7.0:
 *  - [initialUrl] holds the resolved entry URL for the service. It is resolved once
 *    (via [NetworkConfigRepository.buildServiceUrlWithFailover]) instead of being
 *    rebuilt on every recomposition, and it is what the bottom bar's Home button
 *    returns to.
 *  - [isBottomBarVisible] / [toggleBottomBar] drive the collapsible bottom
 *    navigation bar.
 *  - [refreshUrl] now actually updates [initialUrl]. Previously it wrote to a map
 *    that nothing observed, so the "URL not configured" Retry button did nothing.
 */
@HiltViewModel
class ServiceWebViewViewModel @Inject constructor(
    private val networkConfigRepository: NetworkConfigRepository
) : ViewModel() {

    private val _initialUrl = MutableStateFlow<ServiceUrl?>(null)

    /**
     * The service's entry URL. `null` while it is still being resolved; once
     * non-null, check [ServiceUrl.isValid] / [ServiceUrl.url] to see whether the
     * service is actually configured.
     */
    val initialUrl: StateFlow<ServiceUrl?> = _initialUrl.asStateFlow()

    private val _isBottomBarVisible = MutableStateFlow(true)

    /** Whether the bottom navigation bar is shown. Defaults to visible. */
    val isBottomBarVisible: StateFlow<Boolean> = _isBottomBarVisible.asStateFlow()

    private var resolvedServiceId: String? = null
    private var resolveJob: Job? = null

    init {
        viewModelScope.launch {
            networkConfigRepository.initializeDefaults()
        }
    }

    /** Resolves [initialUrl] for [serviceId]. No-op if it is already resolved or resolving. */
    fun loadInitialUrl(serviceId: String) {
        if (resolvedServiceId == serviceId) return
        resolve(serviceId)
    }

    /** Re-resolves [initialUrl], e.g. after the user fixed the host/port in Network Settings. */
    fun refreshUrl(serviceId: String) {
        _initialUrl.value = null
        resolve(serviceId)
    }

    fun toggleBottomBar() {
        _isBottomBarVisible.update { !it }
    }

    private fun resolve(serviceId: String) {
        resolvedServiceId = serviceId
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            _initialUrl.value = networkConfigRepository.buildServiceUrlWithFailover(serviceId)
        }
    }
}
