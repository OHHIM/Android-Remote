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

    private companion object {
        const val COMMAND = "am start -a android.settings.SETTINGS"
    }
}
