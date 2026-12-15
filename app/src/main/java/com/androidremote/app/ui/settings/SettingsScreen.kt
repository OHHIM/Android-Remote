package com.androidremote.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.androidremote.app.BuildConfig
import com.androidremote.app.R
import com.androidremote.app.data.HapticStrength
import com.androidremote.app.data.PairedDevice
import com.androidremote.app.data.PowerOffKey
import com.androidremote.app.data.Settings
import com.androidremote.app.ui.DebugReport
import com.androidremote.app.ui.icons.Icons
import com.androidremote.app.data.FullScreenButtons
import com.androidremote.app.live.LiveState
import com.androidremote.app.tv.ColorStatus
import com.androidremote.app.tv.TvApp
import com.androidremote.app.ui.remote.liveStatusText
import com.androidremote.app.ui.theme.Tokens
import com.androidremote.app.update.UpdateState
import com.androidremote.app.update.UpdateStatus

/**
 * Settings: paired TVs (Wake-on-LAN MAC, re-pair, forget), haptics, screen and volume-key
 * options, and the debug reference overlay.
 */
@Composable
fun SettingsScreen(
    devices: List<PairedDevice>,
    settings: Settings,
    onBack: () -> Unit,
    onSettingsChange: ((Settings) -> Settings) -> Unit,
    onSetMac: (PairedDevice, String) -> Boolean,
    onRepair: (PairedDevice) -> Unit,
    onForget: (PairedDevice) -> Unit,
    update: UpdateState,
    onCheckForUpdates: () -> Unit,
    liveState: LiveState,
    loadApps: suspend () -> List<TvApp> = { emptyList() },
    colorStatus: Map<String, ColorStatus> = emptyMap(),
    retryColors: (String) -> Unit = {},
    log: List<String> = emptyList(),
) {
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(Tokens.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Tokens.ScreenPadding, vertical = Tokens.LineSpacing),
        verticalArrangement = Arrangement.spacedBy(Tokens.ItemSpacing),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Tokens.TextPrimary)
            }
            Spacer(Modifier.width(Tokens.LineSpacing))
            Text(stringResource(R.string.menu_settings), style = MaterialTheme.typography.titleLarge, color = Tokens.TextPrimary)
        }

        if (!settings.standbyTipDismissed) {
            Card {
                Text(stringResource(R.string.tip_standby_title), style = MaterialTheme.typography.titleMedium, color = Tokens.Accent)
                Text(stringResource(R.string.tip_standby_body), color = Tokens.TextPrimary)
                TextButton(
                    onClick = { onSettingsChange { it.copy(standbyTipDismissed = true) } },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.got_it)) }
            }
        }

        SectionTitle(stringResource(R.string.settings_tvs))
        if (devices.isEmpty()) {
            Text(stringResource(R.string.settings_no_tvs), color = Tokens.TextSecondary)
        }
        for (device in devices) {
            DeviceCard(device, onSetMac = { onSetMac(device, it) }, onRepair = { onRepair(device) }, onForget = { onForget(device) })
        }

        SectionTitle(stringResource(R.string.settings_feel))
        Card {
            SwitchRow(stringResource(R.string.settings_haptics), settings.hapticsEnabled) { on ->
                onSettingsChange { it.copy(hapticsEnabled = on) }
            }
            if (settings.hapticsEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.LineSpacing)) {
                    for (strength in HapticStrength.entries) {
                        FilterChip(
                            selected = settings.hapticStrength == strength,
                            onClick = { onSettingsChange { it.copy(hapticStrength = strength) } },
                            label = { Text(stringResource(strength.label)) },
                        )
                    }
                }
            }
            SwitchRow(stringResource(R.string.settings_keep_awake), settings.keepScreenOn) { on ->
                onSettingsChange { it.copy(keepScreenOn = on) }
            }
            SwitchRow(stringResource(R.string.settings_volume_keys), settings.volumeKeysControlTv) { on ->
                onSettingsChange { it.copy(volumeKeysControlTv = on) }
            }
        }

        Card {
            Text(stringResource(R.string.settings_power_off_key), color = Tokens.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.LineSpacing)) {
                for (key in PowerOffKey.entries) {
                    FilterChip(
                        selected = settings.powerOffKey == key,
                        onClick = { onSettingsChange { it.copy(powerOffKey = key) } },
                        label = { Text(stringResource(key.label)) },
                    )
                }
            }
            Text(
                stringResource(R.string.settings_power_off_key_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Tokens.TextSecondary,
            )
        }

        SectionTitle(stringResource(R.string.settings_updates))
        Card {
            SwitchRow(stringResource(R.string.settings_auto_update), settings.autoUpdate) { on ->
                onSettingsChange { it.copy(autoUpdate = on) }
            }
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                color = Tokens.TextPrimary,
            )
            updateStatusText(update)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary) }
            update.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary) }
            TextButton(
                onClick = onCheckForUpdates,
                enabled = update.status !in setOf(UpdateStatus.Checking, UpdateStatus.Downloading, UpdateStatus.Installing),
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.settings_check_updates)) }
        }

        SectionTitle(stringResource(R.string.settings_skin_section))
        Card {
            SkinSettings(settings, onSettingsChange, loadApps, colorStatus, retryColors)
        }

        SectionTitle(stringResource(R.string.settings_live_view_section))
        Card {
            SwitchRow(stringResource(R.string.settings_live_view), settings.liveView) { on ->
                onSettingsChange { it.copy(liveView = on) }
            }
            Text(
                stringResource(R.string.settings_live_view_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Tokens.TextSecondary,
            )
            if (settings.liveView) {
                FullScreenButtonsPicker(settings.fullScreenButtons) { choice ->
                    onSettingsChange { it.copy(fullScreenButtons = choice) }
                }
                Text(liveStatusText(liveState), color = Tokens.TextPrimary)
                if (liveState is LiveState.Failed) {
                    Text(liveState.detail, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
                }
            }
        }

        if (BuildConfig.DEBUG) {
            SectionTitle(stringResource(R.string.settings_debug))
            Card {
                SwitchRow(stringResource(R.string.settings_overlay), settings.referenceOverlay) { on ->
                    onSettingsChange { it.copy(referenceOverlay = on) }
                }
            }
        }

        // In every build: the log is how connection drops get explained.
        var showLog by remember { mutableStateOf(false) }
        TextButton(onClick = { showLog = !showLog }) {
            Text(stringResource(if (showLog) R.string.settings_hide_log else R.string.settings_show_log))
        }
        if (showLog) {
            Card {
                DebugReport(log.ifEmpty { listOf(stringResource(R.string.settings_connection_log_empty)) }.joinToString("\n"))
            }
        }

        Text(
            stringResource(R.string.about, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = Tokens.TextSecondary,
        )
        Spacer(Modifier.height(Tokens.LineSpacing))
    }
}

private val PowerOffKey.label: Int
    get() = when (this) {
        PowerOffKey.Power -> R.string.power_key_power
        PowerOffKey.Sleep -> R.string.power_key_sleep
        PowerOffKey.TvPower -> R.string.power_key_tv_power
    }

private val HapticStrength.label: Int
    get() = when (this) {
        HapticStrength.Light -> R.string.haptic_light
        HapticStrength.Medium -> R.string.haptic_medium
        HapticStrength.Strong -> R.string.haptic_strong
    }

@Composable
private fun DeviceCard(device: PairedDevice, onSetMac: (String) -> Boolean, onRepair: () -> Unit, onForget: () -> Unit) {
    val focus = LocalFocusManager.current
    var mac by remember(device.fingerprint, device.mac) { mutableStateOf(device.mac) }
    var invalid by remember(device.fingerprint) { mutableStateOf(false) }

    fun save() {
        invalid = !onSetMac(mac)
        if (!invalid) focus.clearFocus()
    }

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Tv, contentDescription = null, tint = Tokens.TextPrimary, modifier = Modifier.size(Tokens.ListIconSize))
            Spacer(Modifier.width(Tokens.ItemSpacing))
            Column {
                Text(device.name, style = MaterialTheme.typography.titleMedium, color = Tokens.TextPrimary)
                Text(device.host, style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
            }
        }
        OutlinedTextField(
            value = mac,
            onValueChange = {
                mac = it.uppercase()
                invalid = false
            },
            label = { Text(stringResource(R.string.settings_mac)) },
            placeholder = { Text("AA:BB:CC:DD:EE:FF") },
            supportingText = {
                Text(stringResource(if (invalid) R.string.settings_mac_invalid else R.string.settings_mac_hint))
            },
            isError = invalid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (mac != device.mac) {
                TextButton(onClick = ::save) { Text(stringResource(R.string.save)) }
            }
            TextButton(onClick = onRepair) { Text(stringResource(R.string.settings_repair)) }
            TextButton(onClick = onForget) { Text(stringResource(R.string.settings_forget), color = Tokens.Error) }
        }
    }
}

/** "Full-screen buttons": a dropdown of the three ways to reach the buttons in landscape. */
@Composable
private fun FullScreenButtonsPicker(current: FullScreenButtons, onChoose: (FullScreenButtons) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_full_screen_buttons), color = Tokens.TextPrimary, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }) { Text(stringResource(current.label)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for (choice in FullScreenButtons.entries) {
                    DropdownMenuItem(
                        text = { Text(stringResource(choice.label)) },
                        onClick = {
                            open = false
                            onChoose(choice)
                        },
                    )
                }
            }
        }
    }
    Text(stringResource(current.hint), style = MaterialTheme.typography.bodySmall, color = Tokens.TextSecondary)
}

private val FullScreenButtons.label: Int
    get() = when (this) {
        FullScreenButtons.Side -> R.string.full_screen_side
        FullScreenButtons.Fading -> R.string.full_screen_fading
        FullScreenButtons.Gestures -> R.string.full_screen_gestures
    }

private val FullScreenButtons.hint: Int
    get() = when (this) {
        FullScreenButtons.Side -> R.string.full_screen_side_hint
        FullScreenButtons.Fading -> R.string.full_screen_fading_hint
        FullScreenButtons.Gestures -> R.string.full_screen_gestures_hint
    }

/** One line about the updater, or null when there is nothing to say. */
@Composable
private fun updateStatusText(update: UpdateState): String? = when (update.status) {
    UpdateStatus.Idle -> null
    UpdateStatus.Checking -> stringResource(R.string.update_checking)
    UpdateStatus.UpToDate -> stringResource(R.string.update_up_to_date)
    UpdateStatus.Downloading -> stringResource(R.string.update_downloading, update.available ?: 0)
    UpdateStatus.Ready -> stringResource(R.string.update_ready, update.available ?: 0)
    UpdateStatus.Installing -> stringResource(R.string.update_installing, update.available ?: 0)
    UpdateStatus.Failed -> stringResource(R.string.update_failed)
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Tokens.TextSecondary, modifier = Modifier.padding(top = Tokens.LineSpacing))
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Tokens.SurfaceCorner))
            .background(Tokens.Surface)
            .padding(Tokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(Tokens.LineSpacing),
        content = content,
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Tokens.TextPrimary, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Tokens.ItemSpacing))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
