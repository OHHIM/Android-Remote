# Live view (debug)

## Why
A remote that shows where you are on the TV. The phone shows the TV's screen (menus, the
home screen, player controls) and gestures on that picture drive the TV. It is a "live
remote", not a way to watch: video content and audio are not wanted. It starts as a debug
feature behind a Settings switch that can be flipped back and forth while the app is open.

## Goals
- A live picture of the TV in place of the D-pad while **Settings → Live view (debug)** is on.
- Gestures on the picture become remote buttons: drag = arrow presses, flick = several,
  tap = OK, hold = long OK.
- When the picture goes black (video on the TV's hardware video layer, standby, signal
  loss) the normal D-pad comes back by itself, and the picture comes back when the screen
  shows something again.
- Every other control (top row, Back, Home, Play/Pause, volume) stays as it is.

## Non-goals
Audio. Watching video. Touch or mouse injection on the TV. Wireless-debugging (TLS)
pairing for Android 11+ TVs. Themes (the next step after the UI work).

## Anti-goals (a failure even if it works)
- The app wakes the TV, keeps it awake, or changes its settings.
- Live view makes the normal remote worse: slower keys, or a dead D-pad when the picture fails.
- A new third-party library, or an APK over ~5 MB.

## Facts this rests on
- The TV (TCL 32S615) runs Android 9. Network ADB on port 5555 is already on (the owner uses
  it from Termux). Android 9 has no Wireless Debugging, so the classic, unencrypted ADB
  transport is used. Android 9 lets the shell capture secure windows (the block came in
  Android 12) but cannot capture audio.
- Video on many TVs is drawn on a hardware layer that screen capture sees as black. That
  is why the D-pad must come back automatically.
- The Android TV Remote protocol the app already uses carries keys only, so the picture
  comes over ADB and the keys keep using the existing connection.

## Approaches considered
- **ADB + scrcpy server, own ADB code (picked):** scrcpy's server (Apache 2.0) captures the
  screen with the TV's hardware encoder and streams H.264; the phone decodes it with
  MediaCodec. The ADB client is written in the app (the classic transport is small, and
  the app already makes RSA keys in AndroidKeyStore). No new library.
- ADB + dadb library: quicker to build, but adds a dependency and size.
- Polling `screencap` screenshots: simple, but about one frame a second on this TV and slow
  PNG encoding; not "live".
- A companion app on the TV (MediaProjection): needs a second app and a consent prompt on
  the TV each session.

## Design

### ADB client (`tv/adb/`)
- Messages: 24-byte header of six little-endian uint32 (command, arg0, arg1, data_length,
  data_check, magic = command xor 0xFFFFFFFF), then the payload. Commands from AOSP adb.h:
  CNXN 0x4e584e43, AUTH 0x48545541, OPEN 0x4e45504f, OKAY 0x59414b4f, CLSE 0x45534c43,
  WRTE 0x45545257. data_check is always the byte sum of the payload (needed below version
  0x01000001, ignored above).
- Handshake: send CNXN(0x01000001, 256 KiB, "host::android-remote\0"). On AUTH TOKEN(1)
  (20 bytes) reply AUTH SIGNATURE(2): RSA PKCS#1 v1.5 over the SHA-1 DigestInfo prefix
  (30 21 30 09 06 05 2b 0e 03 02 1a 05 00 04 14) followed by the token, which is what
  adb's `RSA_sign(NID_sha1, token)` produces. If the TV sends AUTH TOKEN again, send AUTH
  RSAPUBLICKEY(3) with the public key and wait up to 60 s for CNXN while the TV asks
  "Allow USB debugging?". The TV's CNXN gives its max payload.
- Key: its own AndroidKeyStore alias `adb` (RSA 2048, PURPOSE_SIGN, DIGEST_NONE,
  PKCS#1 signature padding; signed with `NONEwithRSA`), so "Always allow" on the TV keeps
  working. Public key format (AOSP android_pubkey): little-endian uint32 words —
  modulus size in words (64), n0inv = -(n^-1) mod 2^32, modulus (256 bytes LE),
  rr = (2^2048)^2 mod n (256 bytes LE), exponent — 524 bytes, base64 (no wrapping) +
  " android-remote@phone" + NUL.
- Streams: OPEN(local-id, 0, "service\0") → OKAY(remote-id, local-id) or CLSE. Each WRTE
  is acknowledged with OKAY before the next WRTE; every received WRTE is acknowledged. One
  reader coroutine dispatches to streams by id. Writes are chunked to the TV's max payload.
- Services used: `exec:<command>` (no PTY) and `sync:` for pushing a file
  (SEND "path,0644", DATA chunks of ≤ 64 KiB, DONE with mtime, expect OKAY, then QUIT).
- Sockets bind to the Wi-Fi network like the remote's (`bindOrDefaultRoute`), port 5555.

### scrcpy server (`live/`)
- `scrcpy-server-v5.1` is bundled as an asset (SHA-256
  7adb82c9634e015df3b34d7eef44a2a0fde4cd2a5d302a886e438e47f15c1739, ~720 KB). It is pushed to
  `/data/local/tmp/scrcpy-server.jar` only when `md5sum` on the TV differs from the asset's.
- Started with `exec:CLASSPATH=/data/local/tmp/scrcpy-server.jar app_process /
  com.genymobile.scrcpy.Server 5.1` and: `scid=<random 31-bit hex> log_level=warn video=true
  audio=false control=false tunnel_forward=true send_device_meta=false send_dummy_byte=false
  video_codec=h264 max_size=1280 max_fps=30 video_bit_rate=2000000 power_on=false
  stay_awake=false cleanup=true`. `power_on=false` is required: its default turns the screen on.
- Video socket: OPEN `localabstract:scrcpy_<scid as 8 hex digits>`, retried every 100 ms for
  up to 5 s while the server starts.
- Stream: 4-byte big-endian codec id (h264 = 0x68323634), then 12-byte headers. If the top
  bit of byte 0 is set it is a session header (width = bytes 4–7, height = bytes 8–11, BE).
  Otherwise bytes 0–7 are PTS and flags (bit 62 = config, bit 61 = key frame) and bytes 8–11
  the packet size; the packet follows.
- Closing the exec stream and the connection stops the server (it cleans up after itself).

### Decoding and the black check
- MediaCodec `video/avc` decoder on a TextureView surface, configured from each session
  header; config packets are queued with BUFFER_FLAG_CODEC_CONFIG. A new session header
  reconfigures the decoder.
- Every 500 ms the TextureView is sampled at 32×18. A pixel is dark when max(R, G, B) < 24;
  the frame is black when at least 92% of the pixels are dark. Black for 1500 ms → D-pad;
  not black for 1000 ms → picture. Before the first frame the D-pad shows.
- The TextureView stays composed (invisible) under the D-pad so it keeps decoding and the
  check keeps running.

### Gestures → keys (through the existing remote connection)
- Drag: every 40 dp along the dominant axis sends one arrow press (SHORT).
- Flick: on release faster than 1000 dp/s, 1 extra press per 800 dp/s in the drag's
  direction, at most 8, spaced 70 ms apart and slowing by 30% each.
- Tap: OK (DPAD_CENTER, SHORT). Hold for the existing hold delay (400 ms): START_LONG,
  END_LONG on release. A small haptic tick on each press, like the buttons.

### App wiring
- Setting `liveView` (default off), shown in Settings under Debug as "Live view (debug)" with
  a status line. Available in all builds (it is off by default).
- The session runs while the setting is on, the app is on screen and a TV is selected; it
  stops on leaving the app, switching it off, or changing TV, and restarts on return.
- States: Off, Connecting, WaitingForApproval, Starting, Streaming, Failed(reason). The
  D-pad shows in every state except Streaming with a non-black picture. Failures show one
  status message ("Live view: …"), e.g. "Turn on network debugging on the TV" when port
  5555 refuses, and "Allow USB debugging on the TV" while waiting for approval. A failed
  session retries the next time the app opens or the switch is flipped.
- Layout: the picture fills the D-pad's area at full width, 16:9, centred where the D-pad is.

### Licences
- scrcpy-server credited in NOTICE (Apache 2.0, Genymobile); README explains the feature,
  setup (network ADB on, approve once) and the black-picture limit.

## Tests
Unit: ADB header encode/decode, checksum and magic; public key encoding (n0inv and rr
checked with BigInteger against a JVM RSA key); signature input (prefix + token); sync SEND
framing; scrcpy header parsing (session vs packet, flags); black check thresholds; black
hysteresis; drag stepper and flick counts. On the TV: connect, approve, picture, gestures,
auto swap during video and standby.

## Left to the builder
Class internals, coroutine structure, how the reader dispatches, decoder buffer handling.

## Addendum: full screen in landscape (approved 2026-12-14)
- With Live view on, the app follows the phone's rotation (auto-rotate setting respected); with it
  off the app stays portrait. Landscape shows the TV's picture full screen with system bars hidden;
  portrait is the normal remote. The same picture view is kept through rotation, so the stream
  does not reconnect.
- No black-picture swap in full screen (left out on request). Gestures as in portrait; phone
  volume keys control the TV.
- Settings → Live view → "Full-screen buttons" (dropdown): **Side buttons** (default; Back, Home,
  Play/Pause, Mute, Vol-, Vol+ as a 2×3 grid in the space beside the 16:9 picture), **Buttons that
  fade** (the same grid, shown on touch, hidden 3 s after the last touch), **Gestures only**
  (two-finger tap = Back, two-finger hold = Home, three-finger tap = Play/Pause).
- Power, the TV pill and the gear stay portrait-only.

## Addendum 2 (2026-12-14, from first use on the TV)
- Video does show on this TV (no hardware-layer black), and the owner wants live view only as a
  full-screen landscape tool: portrait never shows the picture, and the black-picture swap is
  removed. The picture view stays in the layout (invisible) in portrait so rotation is instant.
- Rotation ignores the auto-rotate lock (SCREEN_ORIENTATION_SENSOR) while live view is on.
- Drags are inverted (drag up = arrow down, like scrolling a list).
- Taps go to the TV's screen at the same spot: the scrcpy server runs with control=true
  (clipboard_autosync=false) and the app sends INJECT_TOUCH_EVENT messages (32 bytes, scrcpy 5.1
  control_msg.c) sized to the current video, as a generic finger (pointer id -2). A hold keeps the
  finger down until release.
