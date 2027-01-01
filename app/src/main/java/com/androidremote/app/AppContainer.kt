package com.androidremote.app

import android.content.Context
import com.androidremote.app.data.DeviceStore
import com.androidremote.app.data.Settings
import com.androidremote.app.tv.CertManager
import com.androidremote.app.tv.Diagnostics
import com.androidremote.app.tv.Discovery
import com.androidremote.app.tv.NetworkMonitor
import com.androidremote.app.tv.PairingClient
import com.androidremote.app.tv.RemoteClient
import com.androidremote.app.ui.theme.Tokens
import com.androidremote.app.live.LiveSession
import com.androidremote.app.tv.AppColorFiller
import com.androidremote.app.tv.PlayIconColors
import com.androidremote.app.tv.TvApps
import com.androidremote.app.tv.adb.AdbKey
import com.androidremote.app.tv.adb.TvShell
import com.androidremote.app.tv.logcatTrace
import com.androidremote.app.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Manual dependency injection: builds the app's long-lived objects once per process.
 * Anything that needs the remote takes it from here (see [remoteController]).
 */
class AppContainer(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Runs [block] in the app-wide scope (for broadcast receivers that outlive their call). */
    fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }
    private val certManager = CertManager()
    private val networks = NetworkMonitor(context)

    val controller = RemoteController(
        scope = scope,
        store = DeviceStore(context, defaults = Settings(hapticStrength = Tokens.DefaultHapticStrength)),
        client = RemoteClient(certManager),
        pairing = PairingClient(certManager),
        discovery = Discovery(context),
        networks = networks,
        diagnostics = Diagnostics(context, certManager, networks),
        certManager = certManager,
    )

    val updater = Updater(context.applicationContext, scope, logcatTrace(controller.log::add))

    /** One-off shell commands on the TV over ADB (gear button, the TCL skin's app list). */
    private val tvShell = TvShell(AdbKey(), logcatTrace(controller.log::add))

    val tvSettings = TvSettingsOpener(
        scope = scope,
        controller = controller,
        shell = tvShell,
        trace = logcatTrace(controller.log::add),
    )

    val tvApps = TvApps(controller, tvShell)

    /** The TCL skin's sleep timer. */
    val sleepTimer = SleepTimer(context.applicationContext, controller, logcatTrace(controller.log::add))

    /** The TCL skin's keyboard key. */
    val tvTyper = TvTyper(controller, tvShell, logcatTrace(controller.log::add))

    /** The TCL skin's app buttons. */
    val tvAppLauncher = TvAppLauncher(scope, controller, tvShell, logcatTrace(controller.log::add))

    /** Gives TCL-skin app buttons their app icon's colours from the Play Store. */
    val appColors = AppColorFiller(
        scope = scope,
        settings = controller.state.map { it.settings },
        source = PlayIconColors(logcatTrace(controller.log::add)),
        save = controller::updateSettings,
    )

    val live = LiveSession(
        context = context.applicationContext,
        scope = scope,
        trace = logcatTrace(controller.log::add),
        onMessage = controller::show,
    )

    init {
        // Live view follows its setting and the selected TV.
        scope.launch {
            controller.state
                .map { if (it.settings.liveView) it.selected?.host else null }
                .distinctUntilChanged()
                .collect { host -> live.setTarget(host?.let { LiveSession.Target(it, controller.wifiNetwork()) }) }
        }
        // Generating the RSA key takes a moment; do it before the first pairing needs it.
        scope.launch(Dispatchers.IO) { runCatching { certManager.clientCertificate() } }
    }
}
