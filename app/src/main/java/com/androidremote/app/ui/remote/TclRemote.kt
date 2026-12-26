package com.androidremote.app.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.androidremote.app.R
import com.androidremote.app.RemoteUiState
import com.androidremote.app.data.AppShortcut
import com.androidremote.app.tv.KeyCodes
import com.androidremote.app.tv.readableTextColor
import com.androidremote.app.ui.icons.Icons
import com.androidremote.app.ui.theme.RefRect
import com.androidremote.app.ui.theme.Tokens
import com.androidremote.app.ui.theme.Tokens.Tcl

/** Which app button of the TCL skin. */
enum class AppSlot { Left, Right }

/**
 * The TCL skin: a copy of the TCL TV's own remote (power, settings, home, menu, cross D-pad,
 * back, input, assistant, volume rocker and two app buttons), drawn as large as the screen allows,
 * with the device pill above it. Presses go out through the same callbacks as the Google TV layout.
 */
@Composable
fun TclRemote(
    state: RemoteUiState,
    width: Dp,
    height: Dp,
    statusBar: Dp,
    navBar: Dp,
    onButton: (ButtonAction, PressEvent) -> Unit,
    onDpad: (DpadZone, PressEvent) -> Unit,
    onApp: (AppSlot) -> Unit,
    onKeyboard: () -> Unit,
    onSleep: () -> Unit,
    onOpenDevices: () -> Unit,
    deviceMenu: @Composable () -> Unit,
    message: String?,
) {
    val scale = com.androidremote.app.ui.theme.LocalRefScale.current
    // The remote's body is the whole screen.
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Tcl.BodyTop, Tcl.BodyBottom))),
    ) {
        // Device pill and its dropdown, centred at the top.
        val pillWidth = scale.dp(Tokens.DropdownButton.right - Tokens.DevicePill.left)
        val pillTop = statusBar + 8.dp
        Box(Modifier.offset(x = (width - pillWidth) / 2, y = pillTop)) {
            DevicePill(state = state, onClick = onOpenDevices)
            deviceMenu()
        }

        // The keys, as large as the space below the pill allows, centred in it.
        val keysTop = pillTop + scale.dp(Tokens.DevicePill.height) + Tcl.TopGap
        val space = height - keysTop - navBar
        val unit = min(width / Tcl.BodyWidth, space / Tcl.ContentHeight)
        Box(
            Modifier
                .offset(
                    x = (width - unit * Tcl.BodyWidth) / 2,
                    y = keysTop + (space - unit * Tcl.ContentHeight) / 2 - unit * Tcl.ContentTop,
                )
                .size(unit * Tcl.BodyWidth, unit * (Tcl.ContentTop + Tcl.ContentHeight)),
        ) {
            TclBody(unit, state, onButton, onDpad, onApp, onKeyboard, onSleep)
        }

        StatusMessage(text = message, modifier = Modifier.align(Alignment.TopCenter).offset(y = keysTop))
    }
}

@Composable
private fun BoxScope.TclBody(
    unit: Dp,
    state: RemoteUiState,
    onButton: (ButtonAction, PressEvent) -> Unit,
    onDpad: (DpadZone, PressEvent) -> Unit,
    onApp: (AppSlot) -> Unit,
    onKeyboard: () -> Unit,
    onSleep: () -> Unit,
) {
    fun Modifier.at(rect: RefRect) = offset(x = unit * rect.left, y = unit * rect.top).size(unit * rect.width, unit * rect.height)

    TclKey(Icons.Power, stringResource(R.string.cd_power), light = false, iconTint = Tcl.PowerIcon, unit = unit,
        onPress = { onButton(ButtonAction.Power, it) }, modifier = Modifier.at(Tcl.Power))
    TclKey(Icons.Settings, stringResource(R.string.cd_tv_settings), light = false, unit = unit, hold = HoldBehavior.LongPress,
        onPress = { onButton(ButtonAction.TvSettings, it) }, modifier = Modifier.at(Tcl.Settings))

    // Indicator light.
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(Tcl.Led, radius = (unit * Tcl.LedRadius).toPx(), center = Offset((unit * Tcl.LedX).toPx(), (unit * Tcl.LedY).toPx()))
    }

    // The D-pad takes touches across the whole rectangle around its cross, and that rectangle
    // covers Home, Menu, Back and Input. Compose gives a touch to the top-most sibling only, so
    // the D-pad must be laid down before those four keys, or it swallows their presses.
    TclDpad(unit, onDpad)

    TclKey(Icons.HomeOutline, stringResource(R.string.cd_home), light = true, unit = unit,
        onPress = { onButton(ButtonAction.Key(KeyCodes.HOME), it) }, modifier = Modifier.at(Tcl.Home))
    TclKey(Icons.Menu, stringResource(R.string.cd_menu), light = true, unit = unit,
        onPress = { onButton(ButtonAction.Key(KeyCodes.MENU), it) }, modifier = Modifier.at(Tcl.Menu))
    TclKey(Icons.ArrowBack, stringResource(R.string.cd_back), light = true, unit = unit, hold = HoldBehavior.LongPress,
        onPress = { onButton(ButtonAction.Key(KeyCodes.BACK), it) }, modifier = Modifier.at(Tcl.Back))
    TclKey(Icons.Input, stringResource(R.string.cd_input), light = true, unit = unit,
        onPress = { onButton(ButtonAction.Key(KeyCodes.TV_INPUT), it) }, modifier = Modifier.at(Tcl.Input))

    TclKey(Icons.Mic, stringResource(R.string.cd_mic), light = false, unit = unit,
        iconTint = if (state.micActive) Tcl.PowerIcon else Tcl.DarkKeyIcon,
        onPress = { onButton(ButtonAction.Mic, it) }, modifier = Modifier.at(Tcl.Assistant))

    TclKey(Icons.Bedtime, stringResource(R.string.cd_sleep_timer), light = false, unit = unit,
        iconTint = if (state.settings.sleepTimerAt > 0) Tcl.PowerIcon else Tcl.DarkKeyIcon,
        onPress = { if (it == PressEvent.Tap) onSleep() }, modifier = Modifier.at(Tcl.Sleep))

    TclVolume(unit, onButton, Modifier.at(Tcl.Volume))

    TclKey(Icons.Keyboard, stringResource(R.string.cd_keyboard), light = false, unit = unit,
        onPress = { if (it == PressEvent.Tap) onKeyboard() }, modifier = Modifier.at(Tcl.Keyboard))

    TclAppStrip(unit, state.settings.leftApp, state.settings.rightApp, onApp, Modifier.at(Tcl.AppStrip))
}

/** Draws a key: its shadow, then a rounded body with a soft top-to-bottom gradient. */
private fun DrawScope.drawKey(rect: Rect, light: Boolean, corner: Float, shadow: Float, brushHeight: Float = size.height) {
    val radius = CornerRadius(corner, corner)
    drawRoundRect(Tcl.KeyShadowColor, topLeft = rect.topLeft + Offset(0f, shadow), size = rect.size, cornerRadius = radius)
    val brush = Brush.verticalGradient(
        if (light) listOf(Tcl.LightKeyTop, Tcl.LightKeyBottom) else listOf(Tcl.DarkKeyTop, Tcl.DarkKeyBottom),
        startY = 0f,
        endY = brushHeight,
    )
    drawRoundRect(brush, topLeft = rect.topLeft, size = rect.size, cornerRadius = radius)
}

/** One rounded TCL key with a centred icon. */
@Composable
private fun TclKey(
    icon: ImageVector,
    contentDescription: String,
    light: Boolean,
    unit: Dp,
    onPress: (PressEvent) -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = if (light) Tcl.LightKeyIcon else Tcl.DarkKeyIcon,
    hold: HoldBehavior = HoldBehavior.None,
) {
    val density = LocalDensity.current
    val corner = with(density) { (unit * Tcl.KeyCorner).toPx() }
    val shadow = with(density) { (unit * Tcl.KeyShadow).toPx() }
    val currentOnPress by rememberUpdatedState(onPress)
    val hapticTick by rememberUpdatedState(LocalHapticTick.current)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .drawBehind {
                drawKey(Rect(Offset.Zero, size), light, corner, shadow)
                if (pressed) drawRoundRect(Tcl.Pressed, cornerRadius = CornerRadius(corner, corner))
            }
            .pointerInput(hold) {
                detectPresses(
                    target = { Unit },
                    hold = { hold },
                    onPressed = { pressed = it != null },
                    onEvent = { _, event ->
                        if (event == PressEvent.Down) hapticTick()
                        currentOnPress(event)
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = contentDescription
                onClick {
                    currentOnPress(PressEvent.Down)
                    currentOnPress(PressEvent.Tap)
                    currentOnPress(PressEvent.Up)
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(unit * Tcl.IconSize))
    }
}

/** The cross D-pad: two bars with a separate OK key in the middle; each arm is its own zone. */
@Composable
private fun TclDpad(unit: Dp, onDpad: (DpadZone, PressEvent) -> Unit) {
    val area = RefRect(Tcl.DpadHorizontal.left, Tcl.DpadVertical.top, Tcl.DpadHorizontal.width, Tcl.DpadVertical.height)
    fun local(r: RefRect) = RefRect(r.left - area.left, r.top - area.top, r.width, r.height)
    val vertical = local(Tcl.DpadVertical)
    val horizontal = local(Tcl.DpadHorizontal)
    val ok = local(Tcl.DpadOk)

    val density = LocalDensity.current
    val px = with(density) { unit.toPx() }
    val currentOnDpad by rememberUpdatedState(onDpad)
    val hapticTick by rememberUpdatedState(LocalHapticTick.current)
    var pressed by remember { mutableStateOf<DpadZone?>(null) }

    fun RefRect.toPx() = Rect(left * px, top * px, right * px, bottom * px)

    /** The zone under [p] (pixels inside the D-pad area), or null outside the cross. */
    fun zoneAt(p: Offset): DpadZone? {
        val x = p.x / px
        val y = p.y / px
        return when {
            x in ok.left..ok.right && y in ok.top..ok.bottom -> DpadZone.Center
            x in vertical.left..vertical.right && y in vertical.top..ok.top -> DpadZone.Up
            x in vertical.left..vertical.right && y in ok.bottom..vertical.bottom -> DpadZone.Down
            y in horizontal.top..horizontal.bottom && x in horizontal.left..ok.left -> DpadZone.Left
            y in horizontal.top..horizontal.bottom && x in ok.right..horizontal.right -> DpadZone.Right
            else -> null
        }
    }

    /** The part of the cross that lights up while [zone] is pressed. */
    fun zoneRect(zone: DpadZone): RefRect = when (zone) {
        DpadZone.Center -> ok
        DpadZone.Up -> RefRect(vertical.left, vertical.top, vertical.width, ok.top - vertical.top)
        DpadZone.Down -> RefRect(vertical.left, ok.bottom, vertical.width, vertical.bottom - ok.bottom)
        DpadZone.Left -> RefRect(horizontal.left, horizontal.top, ok.left - horizontal.left, horizontal.height)
        DpadZone.Right -> RefRect(ok.right, horizontal.top, horizontal.right - ok.right, horizontal.height)
    }

    Box(
        Modifier
            .offset(x = unit * area.left, y = unit * area.top)
            .size(unit * area.width, unit * area.height)
            .pointerInput(Unit) {
                detectPresses(
                    target = ::zoneAt,
                    hold = { HoldBehavior.LongPress },
                    onPressed = { pressed = it },
                    onEvent = { zone, event ->
                        if (event == PressEvent.Down) hapticTick()
                        currentOnDpad(zone, event)
                    },
                )
            }
            .semantics { contentDescription = "D-pad" },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val corner = Tcl.KeyCorner * px
            val shadow = Tcl.KeyShadow * px
            // Both bars share one gradient so they read as a single cross.
            drawKey(vertical.toPx(), light = false, corner = corner, shadow = shadow)
            drawKey(horizontal.toPx(), light = false, corner = corner, shadow = shadow)
            // Redraw the vertical bar's middle over the horizontal one's shadow.
            drawRoundRect(
                Brush.verticalGradient(listOf(Tcl.DarkKeyTop, Tcl.DarkKeyBottom), 0f, size.height),
                topLeft = vertical.toPx().topLeft, size = vertical.toPx().size, cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                Brush.verticalGradient(listOf(Tcl.DarkKeyTop, Tcl.DarkKeyBottom), 0f, size.height),
                topLeft = horizontal.toPx().topLeft, size = horizontal.toPx().size, cornerRadius = CornerRadius(corner, corner),
            )
            // OK key: its own slightly raised square.
            val okRect = ok.toPx()
            drawRoundRect(Tcl.KeyShadowColor.copy(alpha = 0.6f), okRect.topLeft + Offset(0f, shadow / 2), okRect.size, CornerRadius(corner * 0.8f))
            drawRoundRect(Tcl.DarkKeyTop, okRect.topLeft, okRect.size, CornerRadius(corner * 0.8f))

            // Arrows: small filled triangles in each arm.
            val arrow = Tcl.ArrowSize * px
            fun triangle(cx: Float, cy: Float, dx: Float, dy: Float) {
                // Points towards (dx, dy).
                val path = Path().apply {
                    moveTo(cx + dx * arrow * 0.6f, cy + dy * arrow * 0.6f)
                    lineTo(cx - dx * arrow * 0.4f + dy * arrow * 0.6f, cy - dy * arrow * 0.4f + dx * arrow * 0.6f)
                    lineTo(cx - dx * arrow * 0.4f - dy * arrow * 0.6f, cy - dy * arrow * 0.4f - dx * arrow * 0.6f)
                    close()
                }
                drawPath(path, Tcl.DarkKeyIcon)
            }
            val cx = vertical.centerX * px
            val cy = horizontal.centerY * px
            triangle(cx, (vertical.top + (ok.top - vertical.top) / 2) * px, 0f, -1f)
            triangle(cx, (ok.bottom + (vertical.bottom - ok.bottom) / 2) * px, 0f, 1f)
            triangle((horizontal.left + (ok.left - horizontal.left) / 2) * px, cy, -1f, 0f)
            triangle((ok.right + (horizontal.right - ok.right) / 2) * px, cy, 1f, 0f)

            pressed?.let { zone ->
                val r = zoneRect(zone).toPx()
                drawRoundRect(Tcl.Pressed, r.topLeft, r.size, CornerRadius(corner))
            }
        }
        val density2 = LocalDensity.current
        Box(
            Modifier.offset(x = unit * ok.left, y = unit * ok.top).size(unit * ok.width, unit * ok.height),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "OK",
                color = Tcl.DarkKeyIcon,
                fontSize = with(density2) { (unit * Tcl.OkTextSize).toSp() },
            )
        }
    }
}

/** The volume rocker: + at the top, mute (the speaker) in the middle, − at the bottom. */
@Composable
private fun TclVolume(unit: Dp, onButton: (ButtonAction, PressEvent) -> Unit, modifier: Modifier) {
    val density = LocalDensity.current
    val corner = with(density) { (unit * Tcl.KeyCorner).toPx() }
    val shadow = with(density) { (unit * Tcl.KeyShadow).toPx() }
    val currentOnButton by rememberUpdatedState(onButton)
    val hapticTick by rememberUpdatedState(LocalHapticTick.current)
    var pressed by remember { mutableStateOf<Int?>(null) }
    val keys = listOf(KeyCodes.VOLUME_UP, KeyCodes.VOLUME_MUTE, KeyCodes.VOLUME_DOWN)

    Box(
        modifier
            .drawBehind {
                drawKey(Rect(Offset.Zero, size), light = false, corner = corner, shadow = shadow)
                pressed?.let { i ->
                    val third = size.height / 3
                    drawRoundRect(Tcl.Pressed, Offset(0f, third * i), Size(size.width, third), CornerRadius(corner))
                }
            }
            .pointerInput(Unit) {
                detectPresses(
                    target = { p -> (p.y / (size.height / 3f)).toInt().coerceIn(0, 2) },
                    hold = { i -> if (i == 1) HoldBehavior.None else HoldBehavior.Repeat },
                    onPressed = { pressed = it },
                    onEvent = { i, event ->
                        if (event == PressEvent.Down) hapticTick()
                        currentOnButton(ButtonAction.Key(keys[i]), event)
                    },
                )
            }
            .semantics { contentDescription = "Volume up, mute, volume down" },
    ) {
        val icons = listOf(Icons.Plus, Icons.Speaker, Icons.Minus)
        for ((i, icon) in icons.withIndex()) {
            Box(
                Modifier
                    .offset(y = unit * (Tcl.Volume.height / 3f * i))
                    .size(unit * Tcl.Volume.width, unit * (Tcl.Volume.height / 3f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Tcl.DarkKeyIcon, modifier = Modifier.size(unit * Tcl.IconSize))
            }
        }
    }
}

/** The two-tone strip of app buttons. An empty slot asks to choose an app in Settings. */
@Composable
private fun TclAppStrip(unit: Dp, left: AppShortcut?, right: AppShortcut?, onApp: (AppSlot) -> Unit, modifier: Modifier) {
    val density = LocalDensity.current
    val corner = unit * Tcl.KeyCorner
    Box(modifier.clip(RoundedCornerShape(corner))) {
        for ((i, slot) in AppSlot.entries.withIndex()) {
            val app = if (slot == AppSlot.Left) left else right
            val halfWidth = unit * (Tcl.AppStrip.width / 2f)
            AppHalf(
                label = app?.label ?: stringResource(R.string.tcl_choose_app),
                chosen = app != null,
                // The app's colours (from its icon, or chosen in Settings), else the strip's own.
                fill = app?.background?.let { Color(it) } ?: if (slot == AppSlot.Left) Tcl.StripLeft else Tcl.StripRight,
                textColor = app?.text?.let { Color(it) }
                    ?: app?.background?.let { Color(readableTextColor(it)) }
                    ?: Tcl.StripText,
                textSize = with(density) { (unit * Tcl.StripTextSize).toSp() },
                onTap = { onApp(slot) },
                modifier = Modifier.offset(x = halfWidth * i).size(halfWidth, unit * Tcl.AppStrip.height),
            )
        }
    }
}

@Composable
private fun AppHalf(
    label: String,
    chosen: Boolean,
    fill: Color,
    textColor: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val hapticTick by rememberUpdatedState(LocalHapticTick.current)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .background(fill)
            .drawBehind { if (pressed) drawRect(Color.Black.copy(alpha = 0.08f)) }
            .pointerInput(Unit) {
                detectPresses(
                    target = { Unit },
                    hold = { HoldBehavior.None },
                    onPressed = { pressed = it != null },
                    onEvent = { _, event ->
                        if (event == PressEvent.Down) hapticTick()
                        if (event == PressEvent.Tap) currentOnTap()
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { currentOnTap(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = textColor.copy(alpha = if (chosen) 1f else 0.55f),
            fontSize = textSize,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}
