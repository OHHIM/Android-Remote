package com.androidremote.app.ui.remote

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtMost
import com.androidremote.app.R
import com.androidremote.app.data.FullScreenButtons
import com.androidremote.app.live.LiveState
import com.androidremote.app.tv.KeyDirection
import com.androidremote.app.ui.theme.LocalRefScale
import com.androidremote.app.ui.theme.Tokens
import kotlinx.coroutines.delay

/** Where the full-screen picture and the button grid go in a [width] x [height] landscape screen. */
data class FullScreenLayout(val picture: DpOffset, val pictureSize: DpSize, val panel: DpOffset?, val panelSize: DpSize?)

/**
 * Lays out the 16:9 picture as large as the screen allows. With buttons, the picture sits at the
 * start and the grid takes the space beside it (at least [Tokens.FullScreenPanelMinWidth], which
 * overlaps the picture on screens that are close to 16:9); without, the picture is centred.
 */
fun fullScreenLayout(width: Dp, height: Dp, withButtons: Boolean): FullScreenLayout {
    var pictureHeight = height
    var pictureWidth = height * 16f / 9f
    if (pictureWidth > width) {
        pictureWidth = width
        pictureHeight = width * 9f / 16f
    }
    val pictureY = (height - pictureHeight) / 2
    if (!withButtons) {
        return FullScreenLayout(DpOffset((width - pictureWidth) / 2, pictureY), DpSize(pictureWidth, pictureHeight), null, null)
    }
    val panelWidth = maxOf(width - pictureWidth, Tokens.FullScreenPanelMinWidth).coerceAtMost(width / 2)
    return FullScreenLayout(
        picture = DpOffset(Dp(0f), pictureY),
        pictureSize = DpSize(pictureWidth, pictureHeight),
        panel = DpOffset(width - panelWidth, Dp(0f)),
        panelSize = DpSize(panelWidth, height),
    )
}

/**
 * Everything over the full-screen picture: the touch layer, the connection status while there is
 * no picture, and the button grid the way [buttons] says.
 */
@Composable
fun FullScreenControls(
    layout: FullScreenLayout,
    buttons: FullScreenButtons,
    liveState: LiveState,
    onButton: (ButtonAction, PressEvent) -> Unit,
    onLiveKey: (Int, KeyDirection) -> Unit,
    onTouchTv: (xFraction: Float, yFraction: Float, down: Boolean) -> Unit,
) {
    var lastTouch by remember { mutableLongStateOf(0L) }
    var panelShown by remember(buttons) { mutableStateOf(buttons == FullScreenButtons.Side) }
    fun touched() {
        lastTouch = System.nanoTime()
        if (buttons == FullScreenButtons.Fading) panelShown = true
    }

    if (buttons == FullScreenButtons.Fading) {
        LaunchedEffect(lastTouch) {
            delay(Tokens.FullScreenFadeAfterMs)
            panelShown = false
        }
    }

    val pictureModifier = Modifier.offset(layout.picture.x, layout.picture.y).size(layout.pictureSize)
    LiveGestures(
        onKey = onLiveKey,
        description = stringResource(R.string.cd_live_view),
        modifier = pictureModifier,
        multiFinger = buttons == FullScreenButtons.Gestures,
        onTouch = ::touched,
        onTouchTv = onTouchTv,
    )

    if (liveState != LiveState.Streaming) {
        Box(pictureModifier, contentAlignment = Alignment.Center) {
            Text(
                liveStatusText(liveState),
                color = Tokens.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(Tokens.ScreenPadding),
            )
        }
    }

    val panel = layout.panel
    val panelSize = layout.panelSize
    if (buttons != FullScreenButtons.Gestures && panel != null && panelSize != null) {
        // The area stays even while fading buttons are hidden, so touching it brings them back;
        // the touch itself still reaches the button underneath.
        Box(
            Modifier
                .offset(panel.x, panel.y)
                .size(panelSize)
                .pointerInput(buttons) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            touched()
                        }
                    }
                },
        ) {
            AnimatedVisibility(
                visible = panelShown,
                enter = fadeIn(tween(Tokens.FullScreenFadeMs)),
                exit = fadeOut(tween(Tokens.FullScreenFadeMs)),
            ) {
                ButtonGrid(onButton)
            }
        }
    }
}

/** Back, Home, Play/Pause, Mute, Vol- and Vol+ (the bottom rows of [RemoteButtons]), two per row. */
@Composable
private fun ButtonGrid(onButton: (ButtonAction, PressEvent) -> Unit) {
    val scale = LocalRefScale.current
    val specs = RemoteButtons.filter { it.anchor == Anchor.Bottom }
    Column(
        Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .background(Tokens.Background)
            .padding(Tokens.FullScreenGap),
        verticalArrangement = Arrangement.spacedBy(Tokens.FullScreenGap),
    ) {
        for (row in specs.chunked(2)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.FullScreenGap)) {
                for (spec in row) {
                    RemoteButton(
                        icon = spec.icon,
                        contentDescription = stringResource(spec.label),
                        onPress = { onButton(spec.action, it) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        hold = spec.hold,
                        iconSize = scale.dp(spec.iconSize),
                        style = spec.style,
                        shape = RoundedCornerShape(spec.corner),
                    )
                }
            }
        }
    }
}

/** Hides the status and navigation bars while [hidden] (a swipe from the edge shows them briefly). */
@Composable
fun SystemBarsHidden(hidden: Boolean) {
    val view = LocalView.current
    DisposableEffect(hidden, view) {
        val window = (view.context as? Activity)?.window
        if (window != null) setSystemBarsHidden(window, hidden)
        onDispose { if (window != null) setSystemBarsHidden(window, false) }
    }
}

private fun setSystemBarsHidden(window: Window, hidden: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val controller = window.insetsController ?: return
        if (hidden) {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.systemBars())
        } else {
            controller.show(WindowInsets.Type.systemBars())
        }
    } else {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (hidden) {
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        } else {
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }
}
