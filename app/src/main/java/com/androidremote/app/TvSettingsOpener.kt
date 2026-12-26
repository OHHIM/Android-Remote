package com.androidremote.app

import com.androidremote.app.tv.KeyCodes
import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.adb.TvShell
import com.androidremote.app.tv.adb.amStartSucceeded
import com.androidremote.app.tv.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The gear button: opens the TV's settings.
 *
 * Many TVs ignore KEYCODE_SETTINGS (176) when it comes through the remote protocol (it depends
 * on the firmware's key mapping), so it first starts the settings screen itself over ADB with the
 * standard `android.settings.SETTINGS` intent, and only falls back to the key when ADB (network
 * debugging) is not available. Every attempt is written to the connection log.
 */
class TvSettingsOpener(
    private val scope: CoroutineScope,
    private val controller: RemoteController,
    private val shell: TvShell,
    private val trace: Trace,
) {
    private var job: Job? = null

    fun open() {
        if (job?.isActive == true) return
        val host = controller.state.value.selected?.host
        if (host == null) {
            controller.sendKey(KeyCodes.SETTINGS)
            return
        }
        job = scope.launch {
            val result = runCatching {
                shell.run(host, controller.wifiNetwork(), COMMAND, onApprovalNeeded = {
                    controller.show(R.string.tv_settings_allow_debugging)
                })
            }
            val output = result.getOrNull()
            if (output != null && amStartSucceeded(output)) {
                trace("TV settings: opened over ADB ($output)")
                return@launch
            }
            trace("TV settings: ADB did not open them (${output ?: result.exceptionOrNull()?.describe()}); sending KEYCODE_SETTINGS")
            controller.sendKey(KeyCodes.SETTINGS)
        }
    }

    /**
     * Hidden check (hold the gear): writes to the connection log what the TV is showing and which
     * settings apps it has. Opening the TV's own picture/sound menu with its remote first shows
     * that menu's name, so the gear can be pointed at it. Read-only.
     */
    fun recordScreen() {
        if (job?.isActive == true) return
        val host = controller.state.value.selected?.host ?: return
        job = scope.launch {
            controller.show(R.string.msg_recording_screen)
            val output = runCatching {
                shell.run(host, controller.wifiNetwork(), SCREEN_COMMAND, onApprovalNeeded = {
                    controller.show(R.string.tv_settings_allow_debugging)
                })
            }.getOrElse { "failed: ${it.describe()}" }
            trace("TV screen check:")
            output.lines().map(String::trim).filter(String::isNotEmpty).forEach { trace("  $it") }
            controller.show(R.string.msg_screen_recorded)
        }
    }

    private companion object {
        const val COMMAND = "am start -a android.settings.SETTINGS"

        /** What has focus on the TV (activities and overlay windows), and settings-like packages. */
        const val SCREEN_COMMAND =
            "dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'; " +
                "dumpsys activity activities | grep -E 'mResumedActivity|mFocusedActivity'; " +
                "pm list packages | grep -i -E 'tcl|setting|union|picture|sound|menu'; " +
                // The screens of TCL's own TV settings app and the intents that open them.
                "dumpsys package com.tcl.settings | grep -E 'com.tcl.settings/|Action:' | sed 's/^ *//' | sort -u"
    }
}
