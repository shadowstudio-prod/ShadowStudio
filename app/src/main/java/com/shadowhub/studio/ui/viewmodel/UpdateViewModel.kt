package com.shadowhub.studio.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.shadowhub.studio.R
import com.shadowhub.studio.data.managers.InstallEvent
import com.shadowhub.studio.data.managers.InstallFailure
import com.shadowhub.studio.data.managers.InstallStatusBus
import com.shadowhub.studio.data.managers.UpdateManager
import com.shadowhub.studio.data.preferences.UpdatePreferences
import com.shadowhub.studio.workers.AutoUpdateWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val updateManager = UpdateManager(application)
    private val updatePrefs   = UpdatePreferences(application)
    private val workManager   = WorkManager.getInstance(application)
    private val jsonUrl: String = application.getString(R.string.update_json_url)

    // ── Check / download state ────────────────────────────────────────────────

    /** True while fetching the JSON or downloading the APK. */
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    /** Download progress 0f–1f while an APK is downloading; null otherwise. */
    private val _updateProgress = MutableStateFlow<Float?>(null)
    val updateProgress: StateFlow<Float?> = _updateProgress.asStateFlow()

    /**
     * True after [checkForUpdate] completes and confirms the app is already on
     * the latest version. Resets to false when a new check starts.
     */
    private val _isUpToDate = MutableStateFlow(false)
    val isUpToDate: StateFlow<Boolean> = _isUpToDate.asStateFlow()

    /** Latest version name returned by the server; blank until first check. */
    private val _latestVersionName = MutableStateFlow("")
    val latestVersionName: StateFlow<String> = _latestVersionName.asStateFlow()

    /** Release notes returned by the server. */
    private val _releaseNotes = MutableStateFlow("-- Tap Check for Updates to load version info --")
    val releaseNotes: StateFlow<String> = _releaseNotes.asStateFlow()

    /** Developer log lines, newest appended at the end. */
    private val _developerLogs = MutableStateFlow<List<String>>(emptyList())
    val developerLogs: StateFlow<List<String>> = _developerLogs.asStateFlow()

    // ── Install state ─────────────────────────────────────────────────────────

    /**
     * True from the moment an install session is being committed until the system
     * reports a result via [InstallStatusBus]. Drives the "Installing…" button state.
     */
    private val _isInstalling = MutableStateFlow(false)
    val isInstalling: StateFlow<Boolean> = _isInstalling.asStateFlow()

    /** Set when an install attempt fails; drives the error card with Retry. */
    private val _installFailure = MutableStateFlow<InstallFailure?>(null)
    val installFailure: StateFlow<InstallFailure?> = _installFailure.asStateFlow()

    init {
        // Results arrive from InstallResultReceiver, which has no ViewModel access.
        viewModelScope.launch {
            InstallStatusBus.events.collect { event -> handleInstallEvent(event) }
        }
    }

    // ── Auto-update preferences ───────────────────────────────────────────────

    val autoUpdateEnabled: StateFlow<Boolean> = updatePrefs.autoUpdateEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val scheduledHour: StateFlow<Int> = updatePrefs.scheduledHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UpdatePreferences.DEFAULT_HOUR)

    val scheduledMinute: StateFlow<Int> = updatePrefs.scheduledMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UpdatePreferences.DEFAULT_MINUTE)

    // ── Auto-update control ───────────────────────────────────────────────────

    fun setAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            updatePrefs.setAutoUpdateEnabled(enabled)
            if (enabled) {
                scheduleAutoUpdate()
                addLog("[Auto-Update] Enabled — scheduled for ${formatTime(scheduledHour.value, scheduledMinute.value)}")
            } else {
                workManager.cancelUniqueWork(AutoUpdateWorker.WORK_NAME)
                addLog("[Auto-Update] Disabled — scheduled job cancelled")
            }
        }
    }

    fun setScheduledTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            updatePrefs.setScheduledTime(hour, minute)
            addLog("[Auto-Update] Schedule updated to ${formatTime(hour, minute)}")
            if (autoUpdateEnabled.value) scheduleAutoUpdate()
        }
    }

    /**
     * Schedules the auto-update check to repeat every 24 hours, the first run being at the next
     * occurrence of the chosen time.
     *
     * A periodic request is used so the schedule sustains itself. Earlier versions enqueued a
     * single one-time request and relied on the worker to enqueue the next one, which it never
     * did, so auto-update ran once and then stopped. CANCEL_AND_REENQUEUE restarts the period,
     * so changing the time takes effect from the new time rather than being merged with the old.
     * WorkManager treats the interval as a minimum and may batch runs, so the time is
     * approximate rather than exact.
     */
    private fun scheduleAutoUpdate() {
        val hour   = scheduledHour.value
        val minute = scheduledMinute.value
        val delay  = millisUntilNextOccurrence(hour, minute)

        val request = PeriodicWorkRequestBuilder<AutoUpdateWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            AutoUpdateWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
        Log.i(TAG, "Auto-update scheduled in ${delay / 60_000} min (at ${formatTime(hour, minute)})")
    }

    // ── Check + install (single user action) ──────────────────────────────────

    /**
     * The single entry point for manual updates.
     *
     * Flow:
     *   1. Fetch the update JSON from the server.
     *   2. If already up to date → set [isUpToDate] = true, log, stop.
     *   3. If update available → download the APK with progress, then install.
     *
     * The "Check for Updates" button drives this entire flow — there is no
     * separate Download button.
     */
    fun checkForUpdate() {
        if (_isBusy.value || _isInstalling.value) return
        viewModelScope.launch {
            _isBusy.value        = true
            _isUpToDate.value    = false
            _installFailure.value = null
            addLog("[Check] Fetching update info from server…")

            try {
                val info = updateManager.fetchUpdateJson(jsonUrl)
                _releaseNotes.value      = info.releaseNotes
                _latestVersionName.value = info.latestVersionName
                addLog("[Check] Server reports latest: v${info.latestVersionName}")

                if (!updateManager.isUpdateRequired(info)) {
                    _isUpToDate.value = true
                    addLog("[Check] Already up to date — no action needed")
                    return@launch
                }

                // Update available — download and install automatically
                addLog("[Update] Update available (v${info.latestVersionName}) — downloading…")
                addLog("[Update] Destination: ${updateManager.downloadsDir.absolutePath}/${UpdateManager.UPDATE_APK_NAME}")

                withContext(Dispatchers.IO) {
                    val dest = updateManager.apkFile(UpdateManager.UPDATE_APK_NAME)
                    if (dest.exists()) dest.delete()
                    updateManager.downloadsDir.mkdirs()

                    val apiKey  = getApplication<Application>().getString(R.string.truenas_api_key)
                    val okHttp  = okhttp3.OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(0, TimeUnit.SECONDS)
                        .build()
                    val request = okhttp3.Request.Builder()
                        .url(info.updatePath)
                        .addHeader("Authorization", "Bearer $apiKey")
                        .build()

                    val response = okHttp.newCall(request).execute()
                    if (!response.isSuccessful) throw Exception("HTTP ${response.code}")

                    val body       = response.body ?: throw Exception("Empty response body")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L

                    dest.outputStream().buffered().use { out ->
                        body.byteStream().use { inp ->
                            val buf = ByteArray(32_768)
                            var read: Int
                            while (inp.read(buf).also { read = it } != -1) {
                                out.write(buf, 0, read)
                                downloaded += read
                                if (totalBytes > 0) {
                                    _updateProgress.value = downloaded.toFloat() / totalBytes.toFloat()
                                }
                            }
                            out.flush()
                        }
                    }
                }

                _updateProgress.value = null
                val dest = updateManager.apkFile(UpdateManager.UPDATE_APK_NAME)
                addLog("[Update] Download complete (${dest.length() / 1024} KB)")
                addLog("[Update] Starting PackageInstaller session…")

                // Flag installing BEFORE committing so a fast failure broadcast can
                // never be overwritten by a late "installing = true".
                _isInstalling.value = true
                val committed = withContext(Dispatchers.IO) { updateManager.installApk(dest) }

                if (committed) {
                    addLog("[Update] Install committed — waiting for the system to report the result…")
                } else {
                    val reason = updateManager.lastInstallError ?: "Unknown error"
                    updateManager.deleteApk(UpdateManager.UPDATE_APK_NAME)
                    _isInstalling.value   = false
                    _installFailure.value = InstallFailure.sessionError(reason)
                    addLog("[Install] FAILED — session could not be committed: $reason")
                    addLog("[Install] Downloaded APK deleted — tap Retry to download it again")
                }

            } catch (e: Exception) {
                _updateProgress.value = null
                _isInstalling.value   = false
                addLog("[Check] FAILED: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    // ── Install failure handling ──────────────────────────────────────────────

    /** Retry after a failed install: clears the error and re-runs the full flow. */
    fun retryUpdate() {
        _installFailure.value = null
        checkForUpdate()
    }

    fun dismissInstallFailure() {
        _installFailure.value = null
    }

    private fun handleInstallEvent(event: InstallEvent) {
        when (event) {
            is InstallEvent.Success -> {
                _isInstalling.value   = false
                _installFailure.value = null
                addLog("[Install] Succeeded — the app will restart into the new version")
            }

            is InstallEvent.PendingUserAction -> {
                addLog("[Install] Waiting for confirmation from the system dialog…")
            }

            is InstallEvent.Failure -> {
                val f = event.failure
                _isInstalling.value    = false
                _updateProgress.value  = null
                _installFailure.value  = f
                addLog("[Install] FAILED — status ${f.statusCode} (${f.statusName}): ${f.systemMessage}")
                addLog(
                    if (event.apkDeleted) "[Install] Downloaded APK deleted — tap Retry to download it again"
                    else "[Install] Could not delete the downloaded APK — it will be replaced on the next attempt"
                )
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun addLog(message: String) {
        _developerLogs.value = _developerLogs.value + message
    }

    private fun millisUntilNextOccurrence(hour: Int, minute: Int): Long {
        val now    = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE,      minute)
            set(Calendar.SECOND,      0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) target.add(Calendar.DAY_OF_YEAR, 1)
        return target.timeInMillis - now.timeInMillis
    }

    private fun formatTime(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    companion object {
        private const val TAG = "UpdateViewModel"
    }
}
