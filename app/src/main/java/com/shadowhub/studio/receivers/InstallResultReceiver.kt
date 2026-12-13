package com.shadowhub.studio.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Environment
import android.util.Log
import com.shadowhub.studio.data.managers.InstallEvent
import com.shadowhub.studio.data.managers.InstallFailure
import com.shadowhub.studio.data.managers.InstallStatusBus
import com.shadowhub.studio.data.managers.UpdateManager
import java.io.File

/**
 * Receives the result of a [PackageInstaller] session commit.
 *
 * STATUS_SUCCESS             — install succeeded. [PackageReplacedReceiver] fires
 *                              next via ACTION_MY_PACKAGE_REPLACED and handles the
 *                              restart + cleanup there.
 * STATUS_PENDING_USER_ACTION — the system needs the user to confirm. The supplied
 *                              confirmation activity is launched automatically.
 * Every other status         — a failure (STATUS_FAILURE, _BLOCKED, _ABORTED,
 *                              _CONFLICT, _INCOMPATIBLE, _INVALID, _STORAGE,
 *                              _TIMEOUT, or any code added in future). The status
 *                              code and EXTRA_STATUS_MESSAGE are logged, the stale
 *                              update APK is deleted, and the failure is published
 *                              on [InstallStatusBus] so the Update screen leaves its
 *                              installing state and shows a Retry card.
 *
 * Failures such as Samsung Auto Blocker surface here as STATUS_FAILURE_BLOCKED (or
 * a generic STATUS_FAILURE); the resulting [InstallFailure] carries a hint for those.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status  = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
            ?.takeIf { it.isNotBlank() } ?: "No message"
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH)

        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                Log.i(TAG, "Install succeeded — waiting for MY_PACKAGE_REPLACED broadcast")
                InstallStatusBus.post(InstallEvent.Success)
            }

            PackageInstaller.STATUS_PENDING_USER_ACTION -> handlePendingUserAction(context, intent, apkPath, message)

            // All documented failure codes are listed explicitly for readability;
            // `else` below deliberately treats any unknown code as a failure too,
            // so the UI can never be left waiting on a result that will not come.
            PackageInstaller.STATUS_FAILURE,
            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_ABORTED,
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_STORAGE,
            PackageInstaller.STATUS_FAILURE_TIMEOUT -> reportFailure(context, status, message, apkPath)

            else -> {
                Log.w(TAG, "Unknown install status $status: $message")
                reportFailure(context, status, message, apkPath)
            }
        }
    }

    // ── Pending user action ───────────────────────────────────────────────────

    private fun handlePendingUserAction(
        context: Context,
        intent : Intent,
        apkPath: String?,
        message: String
    ) {
        Log.i(TAG, "Pending user action — launching confirmation dialog")

        // minSdk is 34, so the type-safe overload (API 33+) is always available.
        val confirmIntent = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        if (confirmIntent == null) {
            Log.e(TAG, "STATUS_PENDING_USER_ACTION without a confirmation intent")
            reportFailure(
                context, PackageInstaller.STATUS_FAILURE,
                "System requested confirmation but supplied no dialog ($message)", apkPath
            )
            return
        }

        try {
            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(confirmIntent)
            InstallStatusBus.post(InstallEvent.PendingUserAction)
        } catch (e: Exception) {
            Log.e(TAG, "Could not launch the confirmation dialog: ${e.message}", e)
            reportFailure(
                context, PackageInstaller.STATUS_FAILURE,
                "Could not launch the confirmation dialog: ${e.message}", apkPath
            )
        }
    }

    // ── Failure handling ──────────────────────────────────────────────────────

    private fun reportFailure(context: Context, status: Int, message: String, apkPath: String?) {
        Log.e(TAG, "Install FAILED (status=$status): $message")

        val deleted = deleteStaleApk(context, apkPath)
        val failure = InstallFailure.fromStatus(status, message)

        InstallStatusBus.post(InstallEvent.Failure(failure, apkDeleted = deleted))
    }

    /**
     * Removes the downloaded update APK so a blocked or rejected file does not
     * linger in storage. Only files inside the app's own downloads directory are
     * ever deleted. Returns true if the APK is gone afterwards.
     */
    private fun deleteStaleApk(context: Context, apkPath: String?): Boolean {
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir

        val targets = mutableSetOf(File(downloadsDir, UpdateManager.UPDATE_APK_NAME))

        if (apkPath != null) {
            val extra = File(apkPath)
            val insideDownloads = runCatching {
                extra.parentFile?.canonicalPath == downloadsDir.canonicalPath
            }.getOrDefault(false)
            if (insideDownloads) targets += extra
        }

        var allGone = true
        targets.forEach { file ->
            if (file.exists()) {
                val ok = file.delete()
                Log.i(TAG, "Deleted ${file.absolutePath}: $ok")
                if (!ok) allGone = false
            }
        }
        return allGone
    }

    companion object {
        private const val TAG = "InstallResultReceiver"
        const val EXTRA_APK_PATH = "extra_apk_path"
    }
}
