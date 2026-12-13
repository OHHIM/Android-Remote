# Remote UI fixes, highlight colour and auto-update

## Why
Clean up the remote before themes are added: an even grid of buttons, a clear
highlight on Home and the connected TV, and updates that arrive without the owner
touching anything (they work from their phone only).

## Decided
- **Bottom rows:** Back, Home, Play/Pause (row 1) and Mute, Vol-, Vol+ (row 2), all six the
  same width, about 12 dp apart, columns lined up. Row 1 stays taller than row 2.
- **Mic:** the button is removed; the hold-to-talk code stays so it can be re-added from the
  button list.
- **Play/Pause:** sends KEYCODE_MEDIA_PLAY_PAUSE (85).
- **Top row:** all four buttons share one height (already done).
- **Highlight colour:** one derived "inverted" colour pair (fill + content) computed from the
  palette. Home and the connected/connecting pill use it. The disconnected pill stays dark.
  On highlighted buttons the pressed overlay darkens instead of lightening. Themes (next step)
  feed the same derivation.
- **Auto-update:** every push to main publishes a GitHub Release with both APKs; versionCode is
  the CI run number. On open the app checks the latest Release (public API, no sign-in),
  downloads the matching APK (debug to debug, release to release) and installs it with
  PackageInstaller once the app leaves the foreground, asking for no confirmation where Android
  allows self-updates. Settings: "Update automatically" (on), "Check now", current version.

## Approaches considered (auto-update)
- **In-app updater from GitHub Releases (picked):** no extra app, no sign-in, fully automatic
  after the first manual install.
- Separate updater app (e.g. Obtainium): no app code, but another app to install and set up.
- Workflow artifacts: need a GitHub sign-in to download, so the app cannot fetch them.

## Non-goals
Themes (next step), a home-screen widget, any change to the protocol layer.

## Limits
- The first build with the updater must be installed by hand.
- An APK signed with a different key (for example after adding release-signing secrets)
  cannot install over the current one.
