package com.androidremote.app.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.androidremote.app.BuildConfig
import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/** Where the updater is. */
enum class UpdateStatus { Idle, Checking, UpToDate, Downloading, Ready, Installing, Failed }

/**
 * What Settings shows about updates. [available] is the build number of a newer release, if any;
 * [detail] the technical cause of the last failure, or Android's answer to the last install.
 */
data class UpdateState(val status: UpdateStatus = UpdateStatus.Idle, val available: Int? = null, val detail: String? = null)

/**
 * Keeps the app up to date from GitHub Releases (see [UpdateSource]).
 *
 * [check] looks for a newer build and downloads it; [installIfReady] hands the downloaded APK to
 * Android's package installer. The app calls [check] when it opens and [installIfReady] when it
 * leaves the screen, so an update never closes the app while it is in use. Android lets an app
 * update itself without a prompt on Android 12+; when it still wants the user to confirm (for
 * example the first time), [UpdateReceiver] marks it and the next [onAppOpened] shows the prompt.
 */
class Updater(private val context: Context, private val scope: CoroutineScope, private val trace: Trace = {}) {

    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var job: Job? = null
    private val prefs = context.getSharedPreferences("updater", Context.MODE_PRIVATE)
    private val dir: File get() = File(context.cacheDir, "updates").apply { mkdirs() }

    private fun apkFile(build: Int) = File(dir, "build-$build.apk")

    /** The app came to the foreground. */
    fun onAppOpened(autoUpdate: Boolean) {
        trace("Update: app opened (build ${BuildConfig.VERSION_CODE}, auto=$autoUpdate, downloaded=${readyBuild()}, needsConfirm=${prefs.getBoolean(KEY_NEEDS_CONFIRM, false)})")
        if (prefs.getBoolean(KEY_NEEDS_CONFIRM, false) && readyBuild() != null) {
            // Android asked for a confirmation the last time; ask now, while the app is on screen.
            prefs.edit().putBoolean(KEY_NEEDS_CONFIRM, false).apply()
            _state.update { it.copy(status = UpdateStatus.Ready) }
            installIfReady()
        } else if (autoUpdate) {
            check(installWhenReady = false)
        }
    }

    /** The app left the screen. */
    fun onAppLeft(autoUpdate: Boolean) {
        trace("Update: app left (auto=$autoUpdate, downloaded=${readyBuild()}, status=${_state.value.status})")
        if (autoUpdate) installIfReady()
    }

    /** Looks for a newer build and downloads it. With [installWhenReady] it installs it straight away. */
    fun check(installWhenReady: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            _state.update { it.copy(status = UpdateStatus.Checking) }
            val outcome = runCatching {
                val build = UpdateSource.parseBuildNumber(fetchText(UpdateSource.versionUrl()))
                    ?: throw IOException("version.txt is not a build number")
                trace("Update: newest release is build $build, installed is ${BuildConfig.VERSION_CODE}")
                if (!UpdateSource.isNewer(build, BuildConfig.VERSION_CODE)) {
                    clearDownloads(keep = null)
                    _state.value = UpdateState(UpdateStatus.UpToDate)
                    return@runCatching
                }
                val apk = apkFile(build)
                if (!apk.exists()) {
                    _state.value = UpdateState(UpdateStatus.Downloading, build)
                    clearDownloads(keep = null)
                    download(UpdateSource.apkUrl(BuildConfig.DEBUG), apk)
                    trace("Update: downloaded build $build (${apk.length() / 1024} KB)")
                }
                clearDownloads(keep = apk)
                _state.value = UpdateState(UpdateStatus.Ready, build)
            }
            outcome.exceptionOrNull()?.let { e ->
                trace("Update: check failed: ${e.describe()}")
                _state.value = UpdateState(UpdateStatus.Failed, detail = e.describe())
            }
            if (outcome.isSuccess && installWhenReady) installIfReady()
        }
    }

    /** Installs the downloaded build, if there is one and no install is running. */
    fun installIfReady() {
        val build = readyBuild() ?: return
        if (_state.value.status == UpdateStatus.Installing) return
        _state.value = UpdateState(UpdateStatus.Installing, build)
        trace("Update: installing build $build")
        scope.launch(Dispatchers.IO) {
            val result = runCatching { install(apkFile(build)) }
            result.exceptionOrNull()?.let { e ->
                trace("Update: install could not start: ${e.describe()}")
                _state.value = UpdateState(UpdateStatus.Failed, build, e.describe())
            }
        }
    }

    /** Called by [UpdateReceiver] with the installer's answer. */
    internal fun onInstallResult(status: Int, message: String?) {
        trace("Update: installer answered status $status ($message)")
        _state.update { it.copy(detail = "Installer status $status: ${message ?: "no message"}") }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Stays "Installing" so leaving the app for the prompt does not start a second install.
                prefs.edit().putBoolean(KEY_NEEDS_CONFIRM, true).apply()
            }
            PackageInstaller.STATUS_SUCCESS -> {
                prefs.edit().putBoolean(KEY_NEEDS_CONFIRM, false).apply()
                clearDownloads(keep = null)
            }
            else -> {
                // Failed or cancelled: the download stays and is offered again later.
                prefs.edit().putBoolean(KEY_NEEDS_CONFIRM, false).apply()
                _state.update { it.copy(status = UpdateStatus.Failed) }
            }
        }
    }

    /** The build number of a downloaded update that is newer than this app, if any. */
    private fun readyBuild(): Int? = dir.listFiles().orEmpty()
        .mapNotNull { it.name.removePrefix("build-").removeSuffix(".apk").toIntOrNull() }
        .filter { UpdateSource.isNewer(it, BuildConfig.VERSION_CODE) }
        .maxOrNull()

    private fun clearDownloads(keep: File?) {
        dir.listFiles().orEmpty().filter { it != keep }.forEach { it.delete() }
    }

    private fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("update.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // The installer fills in the result extras, so the PendingIntent must be mutable.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val callback = PendingIntent.getBroadcast(context, sessionId, Intent(context, UpdateReceiver::class.java), flags)
            session.commit(callback.intentSender)
        }
    }

    private fun fetchText(url: String): String = open(url).run {
        try {
            inputStream.bufferedReader().use { it.readText() }
        } finally {
            disconnect()
        }
    }

    private fun download(url: String, target: File) {
        val partial = File(target.path + ".part")
        val connection = open(url)
        try {
            connection.inputStream.use { input -> partial.outputStream().use { input.copyTo(it) } }
        } finally {
            connection.disconnect()
        }
        if (!partial.renameTo(target)) throw IOException("could not save the update")
    }

    private fun open(url: String): HttpURLConnection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        // GitHub answers with a redirect to its download host; both are https, so it is followed.
        instanceFollowRedirects = true
        if (responseCode !in 200..299) {
            disconnect()
            throw IOException("HTTP $responseCode for $url")
        }
    }

    private companion object {
        const val KEY_NEEDS_CONFIRM = "needs_confirm"
        const val TIMEOUT_MS = 15_000
    }
}
