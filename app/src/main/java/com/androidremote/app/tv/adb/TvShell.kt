package com.androidremote.app.tv.adb

import android.net.Network
import com.androidremote.app.tv.Trace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs one shell command on the TV over ADB (network debugging, port 5555) and returns its
 * output. Each call opens and closes its own connection, with the same key as live view, so a
 * TV that already allowed live view needs no new approval.
 */
class TvShell(private val key: AdbKey, private val trace: Trace) {

    /**
     * @throws java.net.ConnectException if network debugging is off.
     * @throws AdbNotAllowedException if the TV's "Allow USB debugging?" prompt is not accepted.
     */
    suspend fun run(host: String, network: Network?, command: String, onApprovalNeeded: () -> Unit): String =
        withContext(Dispatchers.IO) {
            val adb = AdbConnection.connect(
                host = host,
                port = ADB_PORT,
                network = network,
                key = key,
                approvalTimeoutMs = APPROVAL_TIMEOUT_MS,
                onApprovalNeeded = onApprovalNeeded,
                trace = trace,
            )
            try {
                adb.open("exec:$command").use { String(it.readAll()).trim() }
            } finally {
                adb.close()
            }
        }

    private companion object {
        const val ADB_PORT = 5555
        const val APPROVAL_TIMEOUT_MS = 60_000
    }
}

/** Whether `am start` output says the activity started ("Starting: Intent {...}" and no error). */
fun amStartSucceeded(output: String): Boolean =
    output.contains("Starting:") && !output.contains("Error") && !output.contains("Exception")
