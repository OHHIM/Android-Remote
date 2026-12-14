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
- **App buttons**: chosen in Settings from the TV's apps, listed over ADB with
  `cmd package query-activities --brief ... LEANBACK_LAUNCHER` (falling back to `pm list packages -3`);
  names are guessed from the package and can be renamed. Launch goes through the remote protocol's
  RemoteAppLinkLaunchRequest with `market://launch?id=<package>` (androidtvremote2's
  send_launch_app_command). An empty slot says to choose an app in Settings.
