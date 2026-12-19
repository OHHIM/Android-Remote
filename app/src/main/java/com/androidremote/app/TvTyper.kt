package com.androidremote.app

import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.adb.TvShell
import com.androidremote.app.tv.describe

/**
 * The TCL skin's keyboard key: types text into whatever text box is selected on the TV.
 *
 * It uses `input text` over ADB (network debugging), like the gear and app buttons, rather than the
 * remote protocol's IME messages: turning those on makes some TVs hide their own on-screen keyboard.
 */
class TvTyper(
    private val controller: RemoteController,
    private val shell: TvShell,
    private val trace: Trace,
) {
    /** Types [text] on the TV. Returns false (and logs why) if it could not. Blocking network work runs in [TvShell]. */
    suspend fun type(text: String): Boolean {
        val command = inputTextCommand(text) ?: return false
        val host = controller.state.value.selected?.host ?: return false
        return runCatching {
            shell.run(host, controller.wifiNetwork(), command, onApprovalNeeded = {
                controller.show(R.string.tv_settings_allow_debugging)
            })
        }.fold(
            onSuccess = { output ->
                // `input` prints nothing when it works; anything else is an error message.
                val ok = output.isBlank()
                trace("Typing ${text.length} characters: ${if (ok) "sent over ADB" else "failed (${output.trim().lines().last()})"}")
                ok
            },
            onFailure = {
                trace("Typing ${text.length} characters: ADB failed (${it.describe()})")
                false
            },
        )
    }
}

/** Whether `input text` can type [text]: printable ASCII only (it can't type emoji or accents). */
fun canType(text: String): Boolean = text.isNotEmpty() && text.all { it in ' '..'~' }

/**
 * The shell command that types [text] on the TV, or null if it can't be typed. `input text` reads
 * "%s" as a space, so spaces become "%s"; the whole text is single-quoted for the shell.
 */
fun inputTextCommand(text: String): String? {
    if (!canType(text)) return null
    val forInput = text.replace(" ", "%s")
    return "input text '" + forInput.replace("'", "'\\''") + "'"
}
