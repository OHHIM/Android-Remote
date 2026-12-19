# TCL remote skin

Approved 2026-12-15.

- **Settings → Remote skin**: Google TV (existing) or TCL remote. Everything else (live view,
  updates, TV picker) is shared.
- **Look**: a close copy of the TCL remote photo (docs/reference/tcl-remote.png): dark body with a
  soft gradient, rounded keys with a shadow underneath, lighter grey Home/Menu/Back/Input, cross
  D-pad with a separate OK key, red power symbol, indicator light. Measurements are in photo pixels
  from the body's top-left corner ("remote units", Tokens.Tcl), scaled to fit the screen. The device
  pill sits above the body.
- **Keys**: power, TV settings (gear), home, menu (82), cross D-pad, back (hold = long press), input
  (178), voice (the mic action; the assistant logo is replaced by a microphone), volume rocker
  (+ repeats, middle = mute, − repeats), two app buttons. CH+/CH− and the keyboard are left out;
  their spots stay empty. No Play/Pause (the real remote has none).
- **Keyboard key** (added later, at the user's request): in the CH+ spot, right of volume +. It opens
  a typing box; text goes to the TV with `input text` over ADB (the protocol's IME mode stays off
  because it hides some TVs' own keyboard). Delete and Enter are keys 67 and 66.
- **Changes after the preview**: the body is darker and fills the whole screen (no margins); the
  keys are as large as the space below the pill allows, centred. App buttons take their app icon's
  colours (most common colour = background, a clearly different readable colour = text), fetched
  from the app's Play Store page (og:image) when chosen; Settings can override both colours.
- **App buttons**: chosen in Settings from the TV's apps, listed over ADB with
  `cmd package query-activities --brief ... LEANBACK_LAUNCHER` (falling back to `pm list packages -3`);
  names are guessed from the package and can be renamed. Launch goes through the remote protocol's
  RemoteAppLinkLaunchRequest with `market://launch?id=<package>` (androidtvremote2's
  send_launch_app_command). An empty slot says to choose an app in Settings.
