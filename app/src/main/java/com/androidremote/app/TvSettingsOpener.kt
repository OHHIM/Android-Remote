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
            val network = controller.wifiNetwork()
            val run: suspend (String) -> String = { command ->
                shell.run(host, network, command, onApprovalNeeded = { controller.show(R.string.tv_settings_allow_debugging) })
            }
            if (openTvMenu(run)) return@launch
            val result = runCatching { run(COMMAND) }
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
     * TCL TVs keep picture and sound in their own menu, drawn over the picture by com.tcl.settings
     * rather than as a normal screen, and which command opens it differs by firmware. Tries each
     * known way, checks that a com.tcl.settings window appeared, and remembers the one that worked.
     * Returns false (after logging why) when none did, so Android's settings open instead.
     */
    private suspend fun openTvMenu(run: suspend (String) -> String): Boolean {
        val remembered = controller.state.value.settings.tvMenuCommand
        val candidates = if (remembered.isNotEmpty()) listOf(remembered) else TV_MENU_COMMANDS
        for (command in candidates) {
            val output = runCatching { run(tvMenuAttempt(command)) }.getOrElse {
                trace("TV menu: ADB failed (${it.describe()})")
                return false
            }
            if (tvMenuOpened(output)) {
                trace("TV menu: opened with \"$command\"")
                if (command != remembered) controller.updateSettings { it.copy(tvMenuCommand = command) }
                return true
            }
            trace("TV menu: \"$command\" showed no TCL window (${output.trim().lines().lastOrNull().orEmpty()})")
        }
        // A remembered command that stopped working (e.g. after a TV update) is tried afresh next time.
        if (remembered.isNotEmpty()) controller.updateSettings { it.copy(tvMenuCommand = "") }
        return false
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

        /** Ways TCL firmware opens its TV settings menu, most likely first (from the TV's own package list). */
        val TV_MENU_COMMANDS = listOf(
            "am broadcast -a com.tcl.showsetting -p com.tcl.settings",
            "am startservice -a com.tcl.showsetting -p com.tcl.settings",
            "am startservice -a com.tcl.settings.SHOW_WINDOW -p com.tcl.settings",
            "am start -n com.tcl.settings/.MainActivity",
        )

        /** What has focus on the TV (activities and overlay windows), and settings-like packages. */
        const val SCREEN_COMMAND =
            "dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'; " +
                "dumpsys activity activities | grep -E 'mResumedActivity|mFocusedActivity'; " +
                "pm list packages | grep -i -E 'tcl|setting|union|picture|sound|menu'; " +
                // The screens of TCL's own TV settings app and the intents that open them.
                "dumpsys package com.tcl.settings | grep -E 'com.tcl.settings/|Action:' | sed 's/^ *//' | sort -u"
    }
}

/**
 * Runs [command] and reports how many com.tcl.settings windows the TV had before and after, and
 * which window has focus, as "tcl-windows B A" plus the focus line.
 */
fun tvMenuAttempt(command: String): String =
    "b=\$(dumpsys window windows | grep -c 'pkg=com.tcl.settings'); $command >/dev/null 2>&1; sleep 1; " +
        "a=\$(dumpsys window windows | grep -c 'pkg=com.tcl.settings'); echo \"tcl-windows \$b \$a\"; " +
        "dumpsys window windows | grep mCurrentFocus"

/** Whether [tvMenuAttempt]'s output shows a new TCL settings window or one with focus. */
fun tvMenuOpened(output: String): Boolean {
    val counts = Regex("""tcl-windows (\d+) (\d+)""").find(output)?.destructured
    val grew = counts?.let { (before, after) -> after.toInt() > before.toInt() } ?: false
    val focused = output.lines().any { it.contains("mCurrentFocus") && it.contains("com.tcl.settings") }
    return grew || focused
}
