package com.androidremote.app.ui.remote

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import com.androidremote.app.live.BlackSwitch
import com.androidremote.app.live.DragStepper
import com.androidremote.app.R
import com.androidremote.app.live.LiveSession
import com.androidremote.app.live.LiveState
import com.androidremote.app.live.flickDelayMs
import com.androidremote.app.live.flickKey
import com.androidremote.app.live.flickPresses
import com.androidremote.app.live.isBlackFrame
import com.androidremote.app.tv.KeyCodes
import com.androidremote.app.tv.KeyDirection
import com.androidremote.app.ui.theme.LocalRefScale
import com.androidremote.app.ui.theme.Tokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The TV's screen, decoded by [session] onto a TextureView. While [streaming], a small sample is
 * checked for black every [Tokens.LiveBlackCheckMs]; [onShowPicture] says whether the picture
 * should be shown (true) or the D-pad (false). The view stays in place either way, invisible
 * when hidden, so decoding and the check keep running.
 */
@Composable
fun LivePicture(
    session: LiveSession,
    streaming: Boolean,
    visible: Boolean,
    onShowPicture: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    val currentOnShow by rememberUpdatedState(onShowPicture)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var surface: Surface? = null

                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        surface = Surface(texture).also(session::setSurface)
                    }

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        session.setSurface(null)
                        surface?.release()
                        surface = null
                        return true
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }.also { textureView = it }
        },
        update = { it.alpha = if (visible) 1f else 0f },
    )

    DisposableEffect(Unit) {
        onDispose { session.setSurface(null) }
    }

    LaunchedEffect(streaming) {
        val switch = BlackSwitch(Tokens.LiveToDpadMs, Tokens.LiveToPictureMs)
        currentOnShow(false)
        if (!streaming) return@LaunchedEffect
        val sample = Bitmap.createBitmap(Tokens.LiveSampleWidth, Tokens.LiveSampleHeight, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(Tokens.LiveSampleWidth * Tokens.LiveSampleHeight)
        try {
            while (true) {
                delay(Tokens.LiveBlackCheckMs)
                val view = textureView ?: continue
                if (!view.isAvailable) continue
                view.getBitmap(sample)
                sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
                currentOnShow(switch.update(isBlackFrame(pixels), SystemClock.uptimeMillis()))
            }
        } finally {
            sample.recycle()
        }
    }
}

/**
 * Touch layer over the live picture: a drag sends arrow presses (one per [Tokens.LiveDragStep]),
 * a fast release a few more, a tap OK, and a hold a long OK. With [multiFinger], a two-finger tap
 * is Back, a two-finger hold Home and a three-finger tap Play/Pause. [onTouch] is told about every
 * touch (the fading buttons use it).
 */
@Composable
fun LiveGestures(
    onKey: (Int, KeyDirection) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    multiFinger: Boolean = false,
    onTouch: () -> Unit = {},
) {
    val scale = LocalRefScale.current
    val density = LocalDensity.current
    val stepPx = with(density) { scale.dp(Tokens.LiveDragStep).toPx() }
    val hapticTick by rememberUpdatedState(LocalHapticTick.current)
    val currentOnKey by rememberUpdatedState(onKey)
    val currentOnTouch by rememberUpdatedState(onTouch)
    val scope = rememberCoroutineScope()
    var flick by remember { mutableStateOf<Job?>(null) }

    fun press(key: Int, direction: KeyDirection = KeyDirection.SHORT) {
        if (direction != KeyDirection.END_LONG) hapticTick()
        currentOnKey(key, direction)
    }

    Box(
        modifier
            .semantics { contentDescription = description }
            .pointerInput(stepPx, multiFinger) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    currentOnTouch()
                    flick?.cancel()
                    val stepper = DragStepper(stepPx)
                    val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                    var moved = Offset.Zero
                    var dragging = false
                    var holding = false
                    var fingers = 1
                    while (true) {
                        val waitForHold = !dragging && !holding && fingers == 1
                        val event = if (!waitForHold) {
                            awaitPointerEvent()
                        } else {
                            // The hold counts from the first touch, not from the last small movement.
                            val left = Tokens.HoldDelayMs - (SystemClock.uptimeMillis() - down.uptimeMillis)
                            if (left <= 0) null else withTimeoutOrNull(left) { awaitPointerEvent() }
                        }
                        if (event == null) {
                            holding = true
                            press(KeyCodes.DPAD_CENTER, KeyDirection.START_LONG)
                            continue
                        }
                        currentOnTouch()
                        val pressed = event.changes.count { it.pressed }
                        if (multiFinger && !holding && !dragging) fingers = maxOf(fingers, pressed)

                        if (fingers >= 2) {
                            // A multi-finger gesture: decide when every finger is up.
                            event.changes.forEach { it.consume() }
                            if (pressed == 0) {
                                val heldMs = (event.changes.maxOfOrNull { it.uptimeMillis } ?: down.uptimeMillis) - down.uptimeMillis
                                when {
                                    fingers >= 3 -> press(KeyCodes.MEDIA_PLAY_PAUSE)
                                    heldMs >= Tokens.HoldDelayMs -> press(KeyCodes.HOME)
                                    else -> press(KeyCodes.BACK)
                                }
                                break
                            }
                            continue
                        }

                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocity.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) {
                            when {
                                holding -> press(KeyCodes.DPAD_CENTER, KeyDirection.END_LONG)
                                !dragging -> press(KeyCodes.DPAD_CENTER)
                                else -> {
                                    val v = velocity.calculateVelocity()
                                    val speed = with(density) { kotlin.math.hypot(v.x, v.y).toDp().value }
                                    val count = flickPresses(speed)
                                    if (count > 0) {
                                        val key = flickKey(v.x, v.y)
                                        flick = scope.launch {
                                            repeat(count) { i ->
                                                delay(flickDelayMs(i))
                                                press(key)
                                            }
                                        }
                                    }
                                }
                            }
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        moved += delta
                        if (!dragging && !holding && moved.getDistance() > viewConfiguration.touchSlop) dragging = true
                        if (dragging) stepper.drag(delta.x, delta.y).forEach { press(it) }
                        change.consume()
                    }
                }
            },
    )
}

/** Where live view is, in one line (Settings and the full-screen picture). */
@Composable
fun liveStatusText(state: LiveState): String = when (state) {
    LiveState.Off -> stringResource(R.string.live_status_off)
    LiveState.Connecting -> stringResource(R.string.live_status_connecting)
    LiveState.WaitingForApproval -> stringResource(R.string.live_allow_debugging)
    LiveState.Starting -> stringResource(R.string.live_status_starting)
    LiveState.Streaming -> stringResource(R.string.live_status_streaming)
    is LiveState.Failed -> stringResource(state.reason)
}
