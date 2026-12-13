package com.shadowhub.studio.data.managers

import android.content.pm.PackageInstaller
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide channel that carries [PackageInstaller] session results from
 * [com.shadowhub.studio.receivers.InstallResultReceiver] (a manifest-declared
 * BroadcastReceiver with no access to any ViewModel) to whichever UI layer is
 * listening — currently [com.shadowhub.studio.ui.viewmodel.UpdateViewModel].
 *
 * Events are not replayed. If nothing is collecting when a result arrives (for
 * example a background auto-update), the receiver has still logged the outcome
 * and cleaned up the APK, so nothing is lost that matters.
 */
object InstallStatusBus {

    private val _events = MutableSharedFlow<InstallEvent>(
        replay              = 0,
        extraBufferCapacity = 8,
        onBufferOverflow    = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<InstallEvent> = _events.asSharedFlow()

    /** Non-suspending so it is safe to call from a BroadcastReceiver. */
    fun post(event: InstallEvent) {
        _events.tryEmit(event)
    }
}

/** Outcome of a [PackageInstaller] session, as reported by the system. */
sealed class InstallEvent {

    /** Install succeeded. The process is about to be replaced and restarted. */
    data object Success : InstallEvent()

    /** The system is showing a confirmation dialog and is waiting for the user. */
    data object PendingUserAction : InstallEvent()

    /**
     * Install failed. [apkDeleted] is true when the downloaded update APK was
     * removed from storage as part of failure handling.
     */
    data class Failure(
        val failure   : InstallFailure,
        val apkDeleted: Boolean
    ) : InstallEvent()
}

/**
 * Everything the UI needs to describe an installation failure.
 *
 * @property statusCode    Raw [PackageInstaller] status code (or -1 for a failure
 *                         that happened before the system produced one).
 * @property statusName    Human-readable constant name, e.g. STATUS_FAILURE_BLOCKED.
 * @property systemMessage The system's own EXTRA_STATUS_MESSAGE, unmodified.
 * @property userMessage   Plain-language explanation shown on the error card.
 * @property hint          Optional extra guidance (set for blocked/generic failures).
 */
data class InstallFailure(
    val statusCode   : Int,
    val statusName   : String,
    val systemMessage: String,
    val userMessage  : String,
    val hint         : String? = null
) {

    companion object {

        /**
         * Shown for STATUS_FAILURE_BLOCKED and the generic STATUS_FAILURE, which is
         * how protections such as Samsung Auto Blocker typically surface.
         */
        const val BLOCKER_HINT =
            "Samsung Auto Blocker or the \"Install unknown apps\" permission may be " +
            "blocking installs from ShadowStudio. Turn Auto Blocker off, or allow " +
            "ShadowStudio to install unknown apps, then tap Retry."

        /** Maps a [PackageInstaller] failure status to a displayable [InstallFailure]. */
        fun fromStatus(status: Int, systemMessage: String): InstallFailure = when (status) {
            PackageInstaller.STATUS_FAILURE_BLOCKED -> InstallFailure(
                status, "STATUS_FAILURE_BLOCKED", systemMessage,
                "Android blocked the installation.", BLOCKER_HINT
            )
            PackageInstaller.STATUS_FAILURE -> InstallFailure(
                status, "STATUS_FAILURE", systemMessage,
                "The installation failed.", BLOCKER_HINT
            )
            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallFailure(
                status, "STATUS_FAILURE_ABORTED", systemMessage,
                "The installation was cancelled before it finished."
            )
            PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallFailure(
                status, "STATUS_FAILURE_CONFLICT", systemMessage,
                "The update conflicts with the installed app. A different signing key is a common cause."
            )
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> InstallFailure(
                status, "STATUS_FAILURE_INCOMPATIBLE", systemMessage,
                "The update is not compatible with this device."
            )
            PackageInstaller.STATUS_FAILURE_INVALID -> InstallFailure(
                status, "STATUS_FAILURE_INVALID", systemMessage,
                "Android rejected the APK as invalid. The download may be corrupt or incomplete."
            )
            PackageInstaller.STATUS_FAILURE_STORAGE -> InstallFailure(
                status, "STATUS_FAILURE_STORAGE", systemMessage,
                "There is not enough storage space to install the update."
            )
            PackageInstaller.STATUS_FAILURE_TIMEOUT -> InstallFailure(
                status, "STATUS_FAILURE_TIMEOUT", systemMessage,
                "The installation timed out."
            )
            else -> InstallFailure(
                status, "UNKNOWN_STATUS_$status", systemMessage,
                "The installer reported an unexpected result."
            )
        }

        /**
         * A failure that happened locally, before the system returned a status:
         * the install session could not be created, written or committed.
         */
        fun sessionError(reason: String): InstallFailure = InstallFailure(
            statusCode    = -1,
            statusName    = "SESSION_ERROR",
            systemMessage = reason,
            userMessage   = "The installer session could not be started.",
            hint          = BLOCKER_HINT
        )
    }
}
