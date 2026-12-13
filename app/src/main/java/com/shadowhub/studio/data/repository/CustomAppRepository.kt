package com.shadowhub.studio.data.repository

import com.shadowhub.studio.data.local.CustomAppDao
import com.shadowhub.studio.data.local.NetworkConfigDao
import com.shadowhub.studio.data.model.AppNetworkConfig
import com.shadowhub.studio.data.model.CustomAppEntry
import com.shadowhub.studio.data.model.toDisplayInfo
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for user-created app/service entries.
 *
 * v1.4.1: Deletion limit removed.
 * v9b:    [createEntry] now accepts [useCustomUrl] and [rawCustomUrl] so the
 *         paired [AppNetworkConfig] is seeded with the correct Custom URL state
 *         from the moment of creation. Both default to off/empty so existing
 *         call sites that don't pass them are unaffected.
 */
@Singleton
class CustomAppRepository @Inject constructor(
    private val customAppDao    : CustomAppDao,
    private val networkConfigDao: NetworkConfigDao
) {

    // ── Reads ─────────────────────────────────────────────────────────────────

    fun getAllFlow(): Flow<List<CustomAppEntry>> = customAppDao.getAllFlow()

    suspend fun getAll(): List<CustomAppEntry> = customAppDao.getAll()

    suspend fun getById(id: String): CustomAppEntry? = customAppDao.getById(id)

    // ── Create ────────────────────────────────────────────────────────────────

    /**
     * Creates a new custom entry and its paired [AppNetworkConfig] row.
     *
     * [AppNetworkConfig] is inserted with:
     *   - port = 0 (user configures in Network Settings)
     *   - serviceType matching [entry.isService]
     *   - sortIndex = 999 (end of section)
     *   - isHidden = false (visible immediately)
     *   - useCustomUrl / customUrl seeded from the Add New dialog (both default
     *     to off/empty for back-compat with any call site that omits them)
     */
    suspend fun createEntry(
        entry        : CustomAppEntry,
        useCustomUrl : Boolean = false,
        rawCustomUrl : String  = ""
    ): CustomAppEntry {
        customAppDao.insert(entry)

        val normUrl = rawCustomUrl.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')

        val config = AppNetworkConfig(
            appId        = entry.id,
            protocol     = "HTTP",
            port         = 0,
            sortIndex    = 999,
            isHidden     = false,
            serviceType  = if (entry.isService) "SERVICE" else "APP",
            useCustomUrl = useCustomUrl,
            customUrl    = normUrl
        )
        networkConfigDao.insertAppConfig(config)

        return entry
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    suspend fun deleteEntry(id: String): DeleteResult {
        customAppDao.getById(id) ?: return DeleteResult.NotFound
        customAppDao.deleteById(id)
        networkConfigDao.deleteAppConfig(id)
        return DeleteResult.Success
    }

    // ── Resolution ────────────────────────────────────────────────────────────

    suspend fun resolveCustom(appId: String) = customAppDao.getById(appId)?.toDisplayInfo()
}

// ── Result types ──────────────────────────────────────────────────────────────

sealed class DeleteResult {
    data object Success  : DeleteResult()
    data object NotFound : DeleteResult()
}
