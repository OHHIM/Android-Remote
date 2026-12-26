package com.androidremote.app.ui.remote

import android.os.Build
import android.text.format.DateFormat
import android.widget.NumberPicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.androidremote.app.R
import com.androidremote.app.SLEEP_HOUR_STEPS
import com.androidremote.app.SLEEP_MINUTE_STEPS
import com.androidremote.app.ui.theme.Tokens
import java.util.Date

/**
 * The sleep key's menu: Android's number wheels for how long until the TV turns off, plus
 * "Turn off now" and, while a timer runs, when it ends and a way to cancel it.
 */
@Composable
fun SleepDialog(
    timerAt: Long,
    onStart: (minutes: Int) -> Unit,
    onNow: () -> Unit,
    onCancel: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var hours by remember { mutableIntStateOf(0) }
    var minuteIndex by remember { mutableIntStateOf(SLEEP_MINUTE_STEPS.indexOf(30)) }
    val total = hours * 60 + SLEEP_MINUTE_STEPS[minuteIndex]
    val running = timerAt > System.currentTimeMillis()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.sleep_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (running) {
                    Text(stringResource(R.string.sleep_running, DateFormat.getTimeFormat(context).format(Date(timerAt))))
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.sleep_cancel)) }
                }
                Text(stringResource(R.string.sleep_turn_off_in), style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Wheel(SLEEP_HOUR_STEPS.map(Int::toString), hours) { hours = it }
                    Text(stringResource(R.string.sleep_hours))
                    Wheel(SLEEP_MINUTE_STEPS.map { "%02d".format(it) }, minuteIndex) { minuteIndex = it }
                    Text(stringResource(R.string.sleep_minutes))
                }
                TextButton(onClick = onNow) { Text(stringResource(R.string.sleep_now)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(total) }, enabled = total > 0) { Text(stringResource(R.string.sleep_start)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.sleep_close)) } },
    )
}

/** Android's own number wheel (NumberPicker) showing [labels], with the [selected] index. */
@Composable
private fun Wheel(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val textColor = Tokens.TextPrimary.toArgb()
    AndroidView(
        factory = { context ->
            NumberPicker(context).apply {
                minValue = 0
                maxValue = labels.lastIndex
                displayedValues = labels.toTypedArray()
                value = selected
                wrapSelectorWheel = true
                descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) setTextColor(textColor)
                setOnValueChangedListener { _, _, new -> onSelect(new) }
            }
        },
    )
}
