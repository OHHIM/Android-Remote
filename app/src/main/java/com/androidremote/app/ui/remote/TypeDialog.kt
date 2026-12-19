package com.androidremote.app.ui.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.androidremote.app.R
import com.androidremote.app.canType
import com.androidremote.app.ui.theme.Tokens
import kotlinx.coroutines.launch

/**
 * Typing on the TV from the phone's keyboard (TCL skin's keyboard key). Send types the text into
 * the text box selected on the TV; Delete and Enter press those keys on the TV.
 */
@Composable
fun TypeDialog(
    onType: suspend (String) -> Boolean,
    onDelete: () -> Unit,
    onEnter: () -> Unit,
    onClose: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val typeable = canType(text)
    fun send() {
        if (!typeable || busy) return
        busy = true
        failed = false
        scope.launch {
            val ok = onType(text)
            busy = false
            failed = !ok
            if (ok) text = ""
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.type_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.type_help), style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; failed = false },
                    label = { Text(stringResource(R.string.type_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                when {
                    text.isNotEmpty() && !typeable -> Text(stringResource(R.string.type_unsupported), style = MaterialTheme.typography.bodySmall)
                    failed -> Text(stringResource(R.string.type_failed), style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.type_delete)) }
                    TextButton(onClick = onEnter) { Text(stringResource(R.string.type_enter)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::send, enabled = typeable && !busy) { Text(stringResource(R.string.type_send)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.type_close)) } },
    )
}
