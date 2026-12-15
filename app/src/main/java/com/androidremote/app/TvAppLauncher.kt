package com.androidremote.app

import com.androidremote.app.tv.Trace
import com.androidremote.app.tv.adb.TvShell
import com.androidremote.app.tv.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The TCL skin's app buttons: opens an app on the TV.
 *
 * The remote protocol's app-link launch (what androidtvremote2 sends) is silently ignored by some
 * older TVs, so the app is first started over ADB (network debugging), the same way the gear
 * button opens the TV's settings: its TV launcher entry first, then its phone-style one. Only when
 * ADB is not available does it fall back to the app link. Every attempt goes to the connection log.
 */
class TvAppLauncher(
    private val scope: CoroutineScope,
    private val controller: RemoteController,
    private val shell: TvShell,
    private val trace: Trace,
) {
    private var job: Job? = null

    fun launch(packageName: String) {
        if (job?.isActive == true) return
        val host = controller.state.value.selected?.host
        if (host == null || !isPackageName(packageName)) {
            linkFallback(packageName, "no TV selected or unusual package name")
            return
        }
        job = scope.launch {
            val network = controller.wifiNetwork()
            var problem = ""
            for (category in CATEGORIES) {
                val result = runCatching {
                    shell.run(host, network, launchCommand(packageName, category), onApprovalNeeded = {
                        controller.show(R.string.tv_settings_allow_debugging)
                    })
                }
                val output = result.getOrNull()
                if (output != null && launched(output)) {
                    trace("Launch $packageName: opened over ADB ($category)")
                    return@launch
                }
                problem = output?.trim()?.lines()?.lastOrNull().orEmpty().ifEmpty { result.exceptionOrNull()?.describe().orEmpty() }
                trace("Launch $packageName: ADB with $category did not open it ($problem)")
                // ADB itself failed (not reachable, not allowed): the other category won't help.
                if (output == null) break
            }
            linkFallback(packageName, problem)
        }
    }

    private fun linkFallback(packageName: String, reason: String) {
        val sent = controller.launchApp(packageName)
        trace("Launch $packageName: app link ${if (sent) "sent" else "not sent, no connection"} after: $reason")
        if (!sent) controller.show(R.string.msg_app_not_launched)
    }

    private companion object {
        val CATEGORIES = listOf("android.intent.category.LEANBACK_LAUNCHER", "android.intent.category.LAUNCHER")
    }
}

/** True for a plain Android package name, so it is safe to put in a shell command. */
fun isPackageName(value: String): Boolean = Regex("""^[a-zA-Z][\w]*(\.[a-zA-Z_][\w]*)+$""").matches(value)

/**
 * Starts [packageName]'s launcher activity for [category]. `am start` with the resolved activity
 * is quick (it goes through the running system); `monkey` starts a whole Java program, which takes
 * a second or more, so it is only the fallback for shells that can't resolve the activity.
 */
fun launchCommand(packageName: String, category: String): String =
    "c=\$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c $category $packageName | tail -n 1); " +
        "case \"\$c\" in */*) am start -n \"\$c\" ;; *) monkey -p $packageName -c $category 1 ;; esac"

/** Whether the launch command opened the app (through `am start` or `monkey`). */
fun launched(output: String): Boolean =
    (output.contains("Starting:") && !output.contains("Error")) || monkeyLaunched(output)

/** Whether `monkey` started something: it reports one injected event, and no abort. */
fun monkeyLaunched(output: String): Boolean =
    output.contains("Events injected: 1") && !output.contains("No activities found") && !output.contains("aborted")
