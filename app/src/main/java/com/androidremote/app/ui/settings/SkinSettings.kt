package com.androidremote.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.androidremote.app.R
import com.androidremote.app.data.AppShortcut
import com.androidremote.app.data.RemoteSkin
import com.androidremote.app.data.Settings
import com.androidremote.app.tv.AppColors
import com.androidremote.app.tv.TvApp
import com.androidremote.app.tv.readableTextColor
import com.androidremote.app.tv.describe
import com.androidremote.app.ui.theme.Tokens

/** Settings → Remote skin: which remote the main screen shows, and the TCL skin's two app buttons. */
@Composable
fun SkinSettings(
    settings: Settings,
    onSettingsChange: ((Settings) -> Settings) -> Unit,
    loadApps: suspend () -> List<TvApp>,
    fetchColors: suspend (packageName: String) -> AppColors?,
) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_skin), color = Tokens.TextPrimary, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }) { Text(stringResource(settings.skin.label)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for (skin in RemoteSkin.entries) {
                    DropdownMenuItem(
                        text = { Text(stringResource(skin.label)) },
                        onClick = {
                            open = false
                            onSettingsChange { it.copy(skin = skin) }
                        },
                    )
                }
            }
        }
    }
    if (settings.skin != RemoteSkin.Tcl) return

    AppSlotSetting(stringResource(R.string.settings_left_app), settings.leftApp, loadApps, fetchColors) { app ->
        onSettingsChange { it.copy(leftApp = app) }
    }
    AppSlotSetting(stringResource(R.string.settings_right_app), settings.rightApp, loadApps, fetchColors) { app ->
        onSettingsChange { it.copy(rightApp = app) }
    }
    Text(stringResource(R.string.settings_apps_hint), style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
}

private val RemoteSkin.label: Int
    get() = when (this) {
        RemoteSkin.GoogleTv -> R.string.skin_google_tv
        RemoteSkin.Tcl -> R.string.skin_tcl
    }

/**
 * One app button: which app (chosen from the TV's list), the name shown on it and its colours.
 * Colours left on "From icon" are filled in from the app's Play Store icon.
 */
@Composable
private fun AppSlotSetting(
    title: String,
    app: AppShortcut?,
    loadApps: suspend () -> List<TvApp>,
    fetchColors: suspend (String) -> AppColors?,
    onChange: (AppShortcut?) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    val latestApp by rememberUpdatedState(app)
    val latestOnChange by rememberUpdatedState(onChange)
    // Fetch the icon colours once per app while they are on "From icon".
    var fetchedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(app?.packageName, app?.background == null) {
        val current = app ?: return@LaunchedEffect
        if (current.background != null || fetchedFor == current.packageName) return@LaunchedEffect
        fetchedFor = current.packageName
        val colors = fetchColors(current.packageName) ?: return@LaunchedEffect
        val now = latestApp
        if (now != null && now.packageName == current.packageName && now.background == null) {
            latestOnChange(now.copy(background = colors.background, text = now.text ?: colors.text))
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Tokens.TextPrimary)
                Text(app?.packageName ?: stringResource(R.string.tcl_choose_app), style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
            }
            TextButton(onClick = { picking = true }) { Text(stringResource(R.string.settings_choose_app)) }
        }
        if (app != null) {
            // Keyed by package, so choosing another app resets the field to its name.
            var name by remember(app.packageName) { mutableStateOf(app.label) }
            OutlinedTextField(
                value = name,
                onValueChange = { value ->
                    name = value.replace("|", "").replace("\n", "")
                    if (name.isNotBlank()) onChange(app.copy(label = name.trim()))
                },
                label = { Text(stringResource(R.string.settings_app_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            ColorChoice(
                title = stringResource(R.string.settings_app_background),
                selected = app.background,
                onChoose = { color ->
                    // "From icon" clears both, so the icon's text colour comes back too.
                    fetchedFor = null
                    onChange(if (color == null) app.copy(background = null, text = null) else app.copy(background = color))
                },
            )
            ColorChoice(
                title = stringResource(R.string.settings_app_text),
                selected = app.text,
                onChoose = { color -> onChange(app.copy(text = color ?: app.background?.let(::readableTextColor))) },
            )
        }
    }
    if (picking) {
        AppPickerDialog(
            loadApps = loadApps,
            onPick = { picked ->
                picking = false
                onChange(picked?.let { AppShortcut(it.packageName, it.name) })
            },
            onDismiss = { picking = false },
        )
    }
}

/** A row of colour swatches with a "From icon" choice (null) first. */
@Composable
private fun ColorChoice(title: String, selected: Int?, onChoose: (Int?) -> Unit) {
    Text(title, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary, modifier = Modifier.padding(top = 8.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { onChoose(null) }) { Text(stringResource(R.string.settings_color_from_icon)) }
        for (color in Tokens.Tcl.AppColorChoices) {
            val chosen = selected == color
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(if (chosen) 3.dp else 1.dp, if (chosen) Tokens.Accent else Tokens.TextSecondary, CircleShape)
                    .clickable { onChoose(color) },
            )
        }
    }
}

/** The apps on the TV, read over ADB when the dialog opens. Picking null clears the button. */
@Composable
private fun AppPickerDialog(loadApps: suspend () -> List<TvApp>, onPick: (TvApp?) -> Unit, onDismiss: () -> Unit) {
    var apps by remember { mutableStateOf<List<TvApp>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching { loadApps() }
            .onSuccess { apps = it }
            .onFailure { error = it.describe() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_picker_title)) },
        text = {
            val list = apps
            when {
                error != null -> Text(stringResource(R.string.app_picker_failed, error.orEmpty()))
                list == null -> Text(stringResource(R.string.app_picker_loading))
                list.isEmpty() -> Text(stringResource(R.string.app_picker_empty))
                else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(list, key = { it.packageName }) { app ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(app) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(app.name, color = Tokens.TextPrimary)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.app_picker_clear)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
