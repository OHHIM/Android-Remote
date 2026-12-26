package com.androidremote.app.ui.theme

import android.view.HapticFeedbackConstants
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidremote.app.data.HapticStrength

/** A rectangle in reference pixels (see [Tokens.RefWidthPx]), origin at the top-left of the screen. */
data class RefRect(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
    val centerX: Float get() = left + width / 2f
    val centerY: Float get() = top + height / 2f
}

/** The colours of a button: fill, edge, icon, and the overlay drawn while it is pressed. */
data class ButtonStyle(
    val fill: Color,
    val stroke: Color,
    val icon: Color,
    val pressed: Color = Color.White.copy(alpha = 0.08f),
)

/**
 * Every visual value of the app in one place.
 *
 * Sizes are in **reference pixels**: pixels of the 1084 x 2412 reference screenshot
 * (docs/reference/google-tv-remote.png). They are converted with
 * `dp = refPx * (screenWidthDp / 1084)`, so the layout looks the same on any phone.
 * To convert a dp value you have in mind to reference pixels, multiply it by 2.63.
 */
object Tokens {

    // ---- Reference frame -------------------------------------------------------------------

    /** Width of the reference screenshot. Changing it rescales the whole UI. */
    const val RefWidthPx = 1084f

    /** Height of the reference screenshot. Used to pin the bottom rows to the screen bottom. */
    const val RefHeightPx = 2412f

    // ---- Colours ---------------------------------------------------------------------------

    /** Screen background. */
    val Background = Color(0xFF333537)

    /** Fill of the settings and power buttons. */
    val TopButtonFill = Color(0xFF1E1F20)

    /** Thin edge around the settings and power buttons. */
    val TopButtonStroke = Color(0xFF1B1B1B)

    /** Settings gear and power icon colour. */
    val TopIcon = Color(0xFFC4C7C5)

    /** Accent for switches, checkmarks, text fields and dialog buttons in Settings and dialogs. */
    val Accent = Color(0xFF6DD58C)

    /** Text and icons drawn on [Accent]. */
    val OnAccent = Color(0xFF0A3818)

    /** D-pad disc fill. */
    val DpadFill = Color(0xFF1B1B1B)

    /** D-pad outer edge and the ring around the centre button. */
    val DpadStroke = Color(0xFF0E0E0E)

    /** Centre OK button fill. */
    val DpadCenterFill = Color(0xFF444746)

    /** The four chevrons on the D-pad. */
    val DpadArrow = DpadCenterFill

    /** Fill of back, play/pause, mute, vol- and vol+. */
    val BottomButtonFill = Color(0xFF1B1B1B)

    /** Thin edge around the bottom buttons. */
    val BottomButtonStroke = Color(0xFF0E0E0E)

    /** Icon colour on the bottom buttons. */
    val BottomIcon = Color(0xFFE3E3E3)

    /** Device pill and dropdown fill while disconnected. */
    val PillFillDisconnected = DpadCenterFill

    /** TV icon, device name and chevron colour on the disconnected pill. */
    val PillContentDisconnected = BottomIcon

    /** Main text colour in the device menu, dialogs and Settings. */
    val TextPrimary = BottomIcon

    /** Overlay drawn on the D-pad while it is pressed. Buttons take theirs from their [ButtonStyle]. */
    val PressedOverlay = Color.White.copy(alpha = 0.08f)

    /** Mic button fill while the phone microphone is streaming to the TV. */
    val MicActiveFill = Accent

    /** Mic icon colour while the phone microphone is streaming to the TV. */
    val MicActiveIcon = OnAccent

    /** Background of the short status message shown under the top row. */
    val MessageFill = TopButtonFill

    /** Text colour of the short status message. */
    val MessageText = TextPrimary

    /** Surface colour of dialogs, the device dropdown and Settings cards. */
    val Surface = TopButtonFill

    /** Secondary (dimmer) text in menus, dialogs and Settings. */
    val TextSecondary = TopIcon

    /** Colour for destructive actions and error text. */
    val Error = Color(0xFFF2B8B5)

    /** Look of the settings and power buttons. */
    val TopButtonStyle = ButtonStyle(TopButtonFill, TopButtonStroke, TopIcon)

    /** Look of back, play/pause, mute, vol- and vol+. */
    val BottomButtonStyle = ButtonStyle(BottomButtonFill, BottomButtonStroke, BottomIcon)

    /**
     * How far the highlight moves away from a plain colour swap, 0 to 1. 0 = Home's fill is exactly
     * the other buttons' icon colour and its icon exactly their fill; higher softens both.
     */
    const val HighlightShift = 0.08f

    /**
     * Look of Home and of the device pill while connected: the bottom buttons' colours inverted
     * (see [invertedStyle]), so it follows whatever palette or theme is active.
     */
    val HighlightStyle: ButtonStyle = invertedStyle(BottomButtonStyle, HighlightShift)

    /** Device pill and dropdown fill while connected (and while connecting). */
    val PillFill: Color get() = HighlightStyle.fill

    /** TV icon, device name and chevron colour on the connected pill. */
    val PillContent: Color get() = HighlightStyle.icon

    /** Look of the mic button while the phone microphone is streaming. */
    val MicActiveStyle = ButtonStyle(MicActiveFill, BottomButtonStroke, MicActiveIcon)

    // ---- Corners ---------------------------------------------------------------------------

    /** Corner radius of every button except the D-pad. 0 = square. Try 28.dp for Google's pill look. */
    val ButtonCorner: Dp = 0.dp

    /** Corner radius of the D-pad disc and centre button in percent of their size. 50 = circle. */
    const val DpadCornerPercent = 50

    /** Corner radius of dialogs, the dropdown menu and Settings cards. */
    val SurfaceCorner: Dp = 0.dp

    // ---- Grid (reference px) ----------------------------------------------------------------
    // The buttons share one side margin and one gap, so their edges line up down the screen.

    /** Space between the screen's left and right edges and the outermost buttons. */
    const val SideMargin = 63f

    /** Gap between the device pill and its dropdown. */
    const val GroupGap = 8f

    /** Height of every button in the top row (settings, device pill, dropdown, power). */
    const val TopRowHeight = 106f

    /** Top edge of the top row. */
    const val TopRowTop = 158f

    /** Height of back, home and play/pause. */
    const val BottomRow1Height = 210f

    /** Top edge of back, home and play/pause. */
    const val BottomRow1Top = 1866f

    /** Height of mute, vol- and vol+. */
    const val BottomRow2Height = 147f

    /** Top edge of mute, vol- and vol+. */
    const val BottomRow2Top = 2160f

    /** Space between the three buttons of each bottom row. */
    const val BottomGap = 32f

    /** Width of every bottom-row button: three equal columns between the side margins. */
    const val BottomColumnWidth = (RefWidthPx - 2 * SideMargin - 2 * BottomGap) / 3f

    /** Left edge of bottom-row column 0, 1 or 2. Both rows use the same columns, so they line up. */
    fun bottomColumnLeft(column: Int): Float = SideMargin + column * (BottomColumnWidth + BottomGap)

    // ---- Top row (reference px) ------------------------------------------------------------

    /** TV settings (gear) button bounds, where Google's remote has its close X. */
    val SettingsButton = RefRect(left = SideMargin, top = TopRowTop, width = TopRowHeight, height = TopRowHeight)

    /** Device pill bounds (TV icon + name). */
    val DevicePill = RefRect(left = 274f, top = TopRowTop, width = 405f, height = TopRowHeight)

    /** Dropdown (chevron) button bounds. It sits [GroupGap] right of the pill; pill and dropdown together stay centred. */
    val DropdownButton = RefRect(left = DevicePill.right + GroupGap, top = TopRowTop, width = RefWidthPx - DevicePill.left - DevicePill.right - GroupGap, height = TopRowHeight)

    /** Power button bounds. */
    val PowerButton = RefRect(left = RefWidthPx - SideMargin - TopRowHeight, top = TopRowTop, width = TopRowHeight, height = TopRowHeight)

    /** Horizontal centre of the TV icon inside the pill, measured from the pill's left edge. */
    const val PillIconCenterX = 69f

    /** Where the device-name area starts, measured from the pill's left edge. The name is centred in the rest. */
    const val PillTextStartX = 81f

    /** Padding on both sides of the device-name area, so long names do not touch the icon or the edge. */
    const val PillTextPadding = 16f

    /** Device-name text size. */
    const val PillTextSize = 42f

    /** Smallest gap kept between the top row and the status bar on phones with a tall status bar. */
    const val TopRowMinGapBelowStatusBar = 10f

    // ---- D-pad (reference px) --------------------------------------------------------------

    /** Outer diameter of the D-pad disc, including its edge. */
    const val DpadDiameter = 916f

    /** Vertical centre of the D-pad as a fraction of the screen height. */
    const val DpadCenterYFraction = 0.443f

    /** Width of the D-pad's outer edge and of the ring around the centre button. */
    const val DpadStrokeWidth = 3f

    /** Diameter of the centre OK button, including its ring. */
    const val DpadCenterDiameter = 366f

    /** Width of a chevron, tip to tip. */
    const val DpadChevronWidth = 78f

    /** Line thickness of the chevrons. */
    const val DpadChevronStroke = 13.5f

    /** Distance from the disc's outer edge to the outer tip of each chevron. */
    const val DpadChevronInset = 110f

    /** Space kept free between the D-pad and the rows above and below it before it starts to shrink. */
    const val DpadMinGap = 40f

    // ---- Bottom rows (reference px) --------------------------------------------------------
    // These are pinned to the bottom of the screen: only their distance to the bottom edge
    // (RefHeightPx - top) matters, so they stay put on taller or shorter phones.

    /** Back button bounds. */
    val BackButton = RefRect(left = bottomColumnLeft(0), top = BottomRow1Top, width = BottomColumnWidth, height = BottomRow1Height)

    /** Home button bounds. */
    val HomeButton = RefRect(left = bottomColumnLeft(1), top = BottomRow1Top, width = BottomColumnWidth, height = BottomRow1Height)

    /** Play/Pause button bounds (where Google's remote has its mic). */
    val PlayPauseButton = RefRect(left = bottomColumnLeft(2), top = BottomRow1Top, width = BottomColumnWidth, height = BottomRow1Height)

    /** Mute button bounds. */
    val MuteButton = RefRect(left = bottomColumnLeft(0), top = BottomRow2Top, width = BottomColumnWidth, height = BottomRow2Height)

    /** Vol- button bounds. */
    val VolDownButton = RefRect(left = bottomColumnLeft(1), top = BottomRow2Top, width = BottomColumnWidth, height = BottomRow2Height)

    /** Vol+ button bounds. */
    val VolUpButton = RefRect(left = bottomColumnLeft(2), top = BottomRow2Top, width = BottomColumnWidth, height = BottomRow2Height)

    /** Smallest gap kept between the lowest button and the navigation bar on phones with a tall nav bar. */
    const val BottomMinGapAboveNavBar = 16f

    // ---- Buttons and icons (reference px) --------------------------------------------------

    /** Width of the thin edge drawn around every button. 0 hides it. */
    const val ButtonStrokeWidth = 1.5f

    /** Settings gear icon size. */
    const val IconSettings = 64f

    /** TV icon size in the device pill. */
    const val IconTv = 53f

    /** Dropdown chevron icon size. */
    const val IconChevron = 63f

    /** Sideways shift of the dropdown chevron from the middle of its button. Negative = left. */
    const val IconChevronOffsetX = 0f

    /** Power icon size. */
    const val IconPower = 64f

    /** Icon size on back, home, play/pause, vol- and vol+. */
    const val IconBottom = 84.5f

    /** Play/Pause icon size. Its glyph is short, so it is drawn larger to look the same weight. */
    const val IconPlayPause = 110f

    /** Mute icon size. */
    const val IconMute = 63.5f

    // ---- Status message (reference px) -----------------------------------------------------

    /** Top edge of the short status message ("TV didn't wake..."). */
    const val MessageTop = 330f

    /** Text size of the short status message. */
    const val MessageTextSize = 37f

    /** Space between the status message's text and the left and right edge of its box. */
    const val MessagePaddingHorizontal = 42f

    /** Space between the status message's text and the top and bottom edge of its box. */
    const val MessagePaddingVertical = 26f

    // ---- Device menu, dialogs and Settings (dp) --------------------------------------------
    // These screens are ordinary lists, not part of the pixel-matched remote, so they use dp.

    /** Space between the screen edge and the content of Settings. */
    val ScreenPadding: Dp = 16.dp

    /** Inner padding of a Settings card. */
    val CardPadding: Dp = 16.dp

    /** Gap between cards in Settings, and between a text and the field below it in dialogs. */
    val ItemSpacing: Dp = 12.dp

    /** Gap between the lines inside a Settings card. */
    val LineSpacing: Dp = 8.dp

    /** Size of the small TV icon on a Settings card. */
    val ListIconSize: Dp = 20.dp

    /** Text size of the failure report shown in debug builds when pairing fails. */
    val DebugReportTextSize: TextUnit = 11.sp

    // ---- Feel ------------------------------------------------------------------------------

    /** How long a button must be held before it counts as a long press, in milliseconds. */
    const val HoldDelayMs = 400L

    /** Time between repeats while a repeating button (volume) is held, in milliseconds. */
    const val RepeatIntervalMs = 100L

    /** Lowest alpha of the pill while it pulses (connecting or waking). */
    const val PulseMinAlpha = 0.6f

    /** Duration of one half of the pill pulse, in milliseconds. */
    const val PulseHalfPeriodMs = 800

    /** How long a status message stays on screen, in milliseconds. */
    const val MessageDurationMs = 4000L

    /** Haptic strength of a fresh install. It can be changed in Settings. */
    val DefaultHapticStrength = HapticStrength.Medium

    /** The vibration played for each haptic strength (an android.view.HapticFeedbackConstants value). */
    fun hapticFeedback(strength: HapticStrength): Int = when (strength) {
        HapticStrength.Light -> HapticFeedbackConstants.CLOCK_TICK
        HapticStrength.Medium -> HapticFeedbackConstants.KEYBOARD_TAP
        HapticStrength.Strong -> HapticFeedbackConstants.LONG_PRESS
    }

    // ---- Live view (debug) -----------------------------------------------------------------

    /** Drag distance on the live picture for one arrow press, in reference pixels (about 40 dp). */
    const val LiveDragStep = 105f

    /** Smallest width of the button grid beside the full-screen picture; narrower space overlaps the picture. */
    val FullScreenPanelMinWidth: Dp = 160.dp

    /** Space around and between the buttons of the full-screen grid. */
    val FullScreenGap: Dp = 8.dp

    /** "Buttons that fade": how long after the last touch the buttons hide, in milliseconds. */
    const val FullScreenFadeAfterMs = 3000L

    /** "Buttons that fade": how long the fade in or out takes, in milliseconds. */
    const val FullScreenFadeMs = 200

    // ---- TCL skin ----------------------------------------------------------------------------

    /**
     * The TCL skin: a copy of the TCL TV's own remote (docs/reference/tcl-remote.png). Sizes are in
     * "remote units": pixels of that photo, measured from the remote body's top-left corner. The
     * body is 545 units wide and is scaled to fit the screen (see [Tcl.ContentHeight]).
     */
    object Tcl {
        /** Width of the remote body. */
        const val BodyWidth = 545f

        /** Top and height of the part of the body the keys use (power key to app strip, with a margin). */
        const val ContentTop = 40f
        const val ContentHeight = 1350f

        /** Rounding of the keys. */
        const val KeyCorner = 26f

        /** How far the shadow under each key reaches below it. */
        const val KeyShadow = 6f

        /** Remote body, which fills the whole screen: lighter at the top, darker lower down. */
        val BodyTop = Color(0xFF2B2B2F)
        val BodyBottom = Color(0xFF1F1F23)

        /** Thin edge around the body. */
        val BodyEdge = Color(0xFF151518)

        /** Dark keys (power, settings, D-pad, assistant, volume): top and bottom of their gradient. */
        val DarkKeyTop = Color(0xFF1B1F25)
        val DarkKeyBottom = Color(0xFF14171C)

        /** Light grey keys (home, menu, back, input): top and bottom of their gradient. */
        val LightKeyTop = Color(0xFF55565C)
        val LightKeyBottom = Color(0xFF47484E)

        /** Shadow drawn under every key. */
        val KeyShadowColor = Color(0xFF08090B)

        /** Icons on dark keys, and the D-pad's arrows and "OK". */
        val DarkKeyIcon = Color(0xFFE0E4ED)

        /** Icons on light keys. */
        val LightKeyIcon = Color(0xFFEDF0F3)

        /** The power symbol. */
        val PowerIcon = Color(0xFFD8465A)

        /** The small indicator light under the top keys. */
        val Led = Color(0xFF2C2B25)

        /** App strip: left and right halves, and the app names on them. */
        val StripLeft = Color(0xFFEDEBE7)
        val StripRight = Color(0xFFDEDCD8)
        val StripText = Color(0xFF2A2A2E)

        /** Pressed overlay on any TCL key. */
        val Pressed = Color.White.copy(alpha = 0.10f)

        /** Key icon size and the D-pad arrow size. */
        const val IconSize = 56f
        const val ArrowSize = 26f

        /** "OK" text size on the D-pad, and app name size on the strip. */
        const val OkTextSize = 44f
        const val StripTextSize = 40f

        /** Key bounds in remote units (left, top, width, height). */
        val Power = RefRect(45f, 88f, 129f, 127f)
        val Settings = RefRect(374f, 88f, 127f, 127f)
        val Home = RefRect(47f, 300f, 125f, 125f)
        val Menu = RefRect(377f, 300f, 123f, 125f)
        val Back = RefRect(47f, 630f, 125f, 123f)
        val Input = RefRect(377f, 630f, 123f, 123f)
        val Assistant = RefRect(45f, 840f, 129f, 127f)
        val Volume = RefRect(212f, 840f, 126f, 292f)
        /** Sleep timer key: under the microphone, where the real remote has its keyboard key. */
        val Sleep = RefRect(45f, 1005f, 129f, 127f)
        /** Keyboard key: where CH+ sits on the real remote, right of volume +. */
        val Keyboard = RefRect(377f, 840f, 123f, 127f)
        val AppStrip = RefRect(47f, 1222f, 453f, 121f)

        /** The cross D-pad: its vertical and horizontal bars and the OK key in the middle. */
        val DpadVertical = RefRect(212f, 300f, 126f, 453f)
        val DpadHorizontal = RefRect(45f, 463f, 455f, 127f)
        val DpadOk = RefRect(215f, 465f, 120f, 122f)

        /** Centre and radius of the indicator light. */
        const val LedX = 274f
        const val LedY = 256f
        const val LedRadius = 6f

        /** Gap between the device pill and the keys, in dp. */
        val TopGap: Dp = 12.dp

        /** Colours offered for the app buttons in Settings (background and text). */
        val AppColorChoices = listOf(
            0xFF000000, 0xFFFFFFFF, 0xFFE50914, 0xFFFF0033, 0xFF7B5BF5, 0xFF1A73E8,
            0xFF00A8E1, 0xFF1DB954, 0xFFF5A623, 0xFFFFC107, 0xFF5F6368, 0xFF0F1A2B,
        ).map { it.toInt() }
    }

    /** Alpha of the reference screenshot overlay (debug builds). */
    const val ReferenceOverlayAlpha = 0.5f
}
