# Changelog

iOS App's own releases. The runtime's history before the fork is iDroid's (git history up to
`6f9b268`, iDroid v0.7.1 and later `main`).

## [0.8.4] - 2026-12-25

From the user's log of 0.8.3 on a Xiaomi Pad 6: the GPU's process ended about three minutes into
the iPhone Duo, twice, and left a black screen; the iPad closed by itself.

### Fixed
- **A black screen for good.** Nothing watched the GPU's process. When it ends now, iOS starts
  again with a new one by itself, twice in a row at most, then shuts down with a message. An iOS
  left black by an earlier start of the app is not shown again but started anew.
- **Turnip (Adreno) crash when memory is short** (iDroid #4560): a submission the driver had
  refused was sent again without its data. The log has memory running short just before the end.

### Changed
- Xiaomi Pad 6: the Turnip mode goes back to *Safe (No UBWC)* once; the log had UBWC with the flag
  hint. Settings can still choose another. A mode the GPU's process ends in goes back to Safe.
- The log ZIP says how the GPU's process and the app's ended, keeps the ended one's log, and has
  the other installed devices' last logs.

### Not known
- Which of the two ended the process: the old log does not say. The next one will.
- The start's length (the log has about 100 seconds of the turning wheel) is as before.

## [0.8.3] - 2026-12-24

### Fixed
- **The iPhone Duo's Home Screen is whole again.** 0.8.2 drew it at 2x on the Xiaomi Pad 6 to have
  less to draw, which the Duo's SpringBoard has no layout for: empty icons, the Dock's icons on top
  of one another, battery and Wi-Fi in the wrong places. It is back at the Duo's own 3x, with the
  glass, as in 0.8.1.

### Kept from 0.8.2
- A picture is shown only once it is whole (no black blocks).
- On a tablet the GPU's host shows the Duo's picture itself.
- Settings > Display > *Glass effect* turns the glass off for less to draw; it is on by default.

## [0.8.2] - 2026-12-24

From the user's film of 0.8.1 on a Xiaomi Pad 6: Control Center on the iPhone Duo moved once in
seconds, and showed black blocks.

### Fixed
- **Black blocks on the iPhone Duo.** A picture the GPU took more than a second over was copied to
  the screen half drawn, its undrawn tiles black, and stayed so until the next one. The picture
  before it now stays until the new one is whole (up to ten seconds).

### Changed
- **iPhone Duo, lighter on the Xiaomi Pad 6.** iOS draws it at 2x instead of 3x, 2.5 million
  pixels instead of 5.7 at the same layout, with iOS's Reduce Transparency on (no glass blur).
  Settings > Display > *Picture and speed* has Light, Medium (2x with the glass) and Full (3x);
  every other device keeps Full unless changed there.
- On a tablet the GPU's host shows the Duo's picture itself, as it does the iPad's, without a copy
  on the CPU for every picture.
- Three starts in a row that do not reach the Home Screen bring back Full and the old way.
- The Duo's logs carry the GPU's times and each picture that took over a second.

### Not yet known
- None of this has run on a Pad 6. The iPhone and iPad are drawn as before.

## [0.8.1] - 2026-12-24

### Fixed
- **The iPhone Duo fills the Xiaomi Pad 6 on its side.** With Android's auto-rotate off, the Duo
  was locked upright as an iPhone is, and Android gave the window the whole wide screen all the
  same: an upright picture between two black bars. On a tablet the Duo now turns and locks as the
  iPad does, its inner display on its side, the way it lies when the phone is held open, and
  *Fill the screen* stretches it to the edges (12.5%).
- The Duo's picture is the right way up whichever side of the tablet is on top, and its motion
  sensors follow the way iOS is told it is held.

### Verified
- iPhone Duo (iOS 27.2.1) starts to its Home Screen on the Xiaomi Pad 6 (Snapdragon 870), by the
  user's photo of 0.8.0 on 2026-12-24.

## [0.8.0] - 2026-12-23

### Added
- **iPhone Duo (experimental)** as a device beside the iPhone and the iPad, with its own build of
  iOS 27.2.1 (24B91034) downloaded from Apple and kept in its own folder, so an installed iPhone
  or iPad is not touched. It is iDroid's open pull request #2456 by tiiime: the Armv9.5
  instructions its firmware has (PAuth_LR, CPA, CSSC) are rewritten for processors without them.
- On a tablet with one screen, such as the Xiaomi Pad 6, iOS App shows the Duo's **inner display**,
  opened flat, and *Fill the screen* stretches it to the edges (about 12% on the Pad 6; off, it
  keeps its shape between black bars).
- The launcher, Open app, shortcuts, backup and the lock work for the Duo as for the iPhone.

### Known limits
- Not known to start on Armv8.2 processors such as the Xiaomi Pad 6's Snapdragon 870: its author
  ran it on a Xiaomi 18 Fold alone. The setup page says so before the download.
- Its picture comes over the panel link, not the GPU's direct display path the iPad has: slower.
- The pull request's Mali heap texture patch is left out; iDroid's own #4513 covers most of it.

## [0.7.0] - 2026-12-23

### Changed
- **Runtime updated to iDroid `main` of 2026-12-23** (178 commits after 0.6.0's), with iOS
  App's launcher and Open app, lock, iPad fill, GPU switch, Xiaomi Pad 6 profile, names, icon,
  signing and releases kept. Among them:
  - **App Library:** the backdrop's alpha plane is kept when it is read through an XR10 view of
    the surface (iDroid #4099, fixes #3424), the background iOS App saw broken on the Pad 6.
  - iPhone: apps fill a phone screen of a size no iPhone has (#4460), an Immersive layout for
    tall phones, a fixed iPhone 14 layout, an optional iOS Lock Screen on leaving and returning.
  - Swaps paced to the live refresh rate under a cap such as the Pad 6 profile's 60 Hz (#4240);
    render threads ranked better for frame hints; busy daemons shed last under memory pressure;
    guest memory copied in place.
  - Bad guest pointers answer EFAULT instead of faulting the kernel, across most of it.
  - iOS sound in the background with media controls, wireless CarPlay, AirPlay mirroring, SIM
    status in the status bar, Apple TV and HomeView as devices, ten more app languages.

## [0.6.0] - 2026-12-21

### Changed
- **Runtime updated to iDroid `main` of 2026-12-21** (448 commits after 0.5.0's), with iOS
  App's launcher and Open app, lock, iPad fill, GPU switch, Xiaomi Pad 6 profile, names, icon,
  signing and releases kept. Among them, for the Xiaomi Pad 6 (Snapdragon 870, Adreno 650):
  - Turnip on Adreno 6xx takes ordered input attachments instead of bare feedback-loop
    rendering, the path iDroid made for the extended-range blends that once stopped
    backboardd at boot; 16-bit storage is optional for Adreno 6xx; PencilKit strokes on Adreno;
    the queue drained after compute writes on Adreno.
  - SpringBoard tried on the faster cores before the first swap; frame hints that rank busy GPU
    workers and count apps' main threads; a swap presented once its writers are submitted;
    cold-boot pipeline cache rewrites throttled; iOS backs off from processes it restarts after
    every memory-pressure kill.
  - Gamepads, Bluetooth audio and devices, keyboard and mouse, ambient light, a GPU busy figure
    for Activity Monitor, the App cryptex (Safari's settings), many kernel and app fixes.
- iDroid #1963, carried since 0.2.2, is dropped: iDroid's own Turnip path above replaces it.

## [0.5.0] - 2026-12-17

### Added
- **Open app** on the launcher's page, between *Install IPA* and *Show iOS*: pick an installed
  app and it opens straight away. Where iOS is not running, it starts behind a cover with the
  app's icon and name, so neither the boot nor the Home Screen shows; the cover lifts once iOS
  has opened the app (a tap lifts it sooner). The app still runs inside iOS, which starts as a
  whole underneath: an iPhone or iPad app needs it.
- The launcher works for the iPad too (Settings → device iPad): its apps, icons, open,
  shortcuts, backup and uninstall go to iPadOS's own root. The status line names the device
  that is set, not always the iPhone.

## [0.4.1] - 2026-12-17

### Added
- **A Xiaomi Pad 6 profile** (`PadSix`, Build.DEVICE `pipa` only): iOS paces at **60 Hz** there
  until the person picks another rate. iDroid paced it at the panel's fastest, 144 Hz, which the
  Adreno 650 does not reach and which is no multiple of 60, so frames landed unevenly; at 60 Hz
  each frame holds the same time and the GPU works and heats less. Every other device keeps
  iDroid's default.
- **120 Hz** in Settings → Display → Refresh rate (twice 60: even on a 144 Hz panel).
- Changing the refresh rate offers to restart iOS, which takes the rate at boot.

## [0.4.0] - 2026-12-17

### Changed
- **Runtime updated to iDroid `main` of 2026-12-17** (307 commits after 0.3.0's), with iOS
  App's launcher, lock, iPad fill, GPU switch, names, icon, signing and releases kept. Among them:
  - GPU: Core Animation's variable blurs drawn with render passes instead of compute kernels;
    the remaining in-place ordering fixes for GPUs without rasterization order (Adreno 6xx);
    fewer render-pass restarts, reused shadow mips, shared barriers, deferred pipelines;
    renderArea aligned for Adreno UBWC; waits on submissions through sync files.
  - Boot: less CPU, memory and swap at boot, shorter helper waits, a crash-looping
    fileindexerd turned off; guest memory shed earlier on 8 GB devices such as the Xiaomi Pad 6.
  - Settings as a page of categories, theme modes and search; an optional performance overlay;
    iPad two-finger zoom and pan; Android hardware AVC/HEVC for video; many kernel fixes.
  - iPadOS CPU rendering only by choice (with Reduce Transparency); iOS App's *Hardware
    rendering* switch (Settings → Display) still turns the GPU off for a start.
- iDroid now carries what 0.2.2 and 0.2.3 cherry-picked (#1812 two-plane blends, #1556 frame
  pacing). iDroid #1963 (two-plane XR10 blends through fetched elements on feedback-loop
  devices) stays open there and is carried here on the new series.

## [0.3.0] - 2026-12-15

### Changed
- **Runtime updated to iDroid `main` of 2026-12-15** (126 commits after 0.2.0's), with iOS
  App's launcher, lock, names, icon, signing and releases kept. Among them: metal2vulkan moved to
  a newer base with iDroid's series rebased on it; icons and other images uploaded without waiting
  for each copy to finish (reims-vgpu 0032); `VkFramebuffer` objects kept across render passes;
  fewer stores and poster allocations per frame; an early display query retried after a slow first
  reply at boot; many kernel fixes (semaphores, threads' ports, registry ports, file paths);
  a GPU driver selector (Settings → Advanced → Graphics); a shared Android folder in Files
  (experimental); Android 17 (API 37) as the target.
- The two metal2vulkan patches for two-plane XR10 blends on Adreno 6xx (0.2.2) are carried over
  onto the new base as 0040 and 0041; the decoder priority patch of 0.2.3 is reims-vgpu 0033.
- The launcher's "list the apps again" request to iOS is now `L` (iDroid took `R` for the
  orientation lock).

## [0.2.3] - 2026-12-15

### Changed
- **Steadier frames on the Xiaomi Pad 6.** From iDroid's open pull request #1556 (Catalin
  Stochita): the display's wait, present and release go to the GPU host in one request, the
  display swap workers and the command buffer decoders run at render priority, and the GPU handoff
  stages are timed in the log.
- iOS App tells Android it is a game (`android:appCategory="game"`), so Android's and HyperOS's
  game modes (Game Turbo) can give it the faster CPU and GPU settings; HyperOS still refuses
  iOS App's own frame hints.

## [0.2.2] - 2026-12-15

### Fixed
- **iPadOS stuck on the loading circle and going back to the logo on the Xiaomi Pad 6**
  (Adreno 650, Turnip). Since 0.2.0 Core Animation blends into its two-plane extended-range
  surfaces (`RGB10A8_2P_XR10`) with `fixed_frag_lph_cph`; a GPU without ordered attachment reads
  had that pipeline refused (`TwoPlaneBlend`), backboardd ended and iOS started over and over.
  Two metal2vulkan patches from iDroid's open pull requests now draw those blends in the shader
  on such devices, reading the destination in order between draws (iDroid #1812 and #1963, by
  TangYuanqing and Xingjian; iDroid issues #2017 and #472).

## [0.2.1] - 2026-12-15

### Added
- **Lock iOS on the screen.** A padlock button over iOS (iPhone and iPad; move it along the
  edges) has Android pin the app, so the swipe up from the bottom, Recents, the notification
  shade and backs from the left and right edges no longer leave iOS. Tap the padlock again to
  unlock (it asks first); Android's own way out of a pinned app works too. It uses Android's app
  pinning, so Android asks once whether to pin, and where pinning is turned off in Android's
  settings the app says so. *Settings → Lock button* hides the padlock (it stays while locked).

## [0.2.0] - 2026-12-15

### Changed
- **Runtime updated to iDroid `main` of 2026-12-14** (73 commits after the fork point), with iOS
  App's launcher, names, icon, signing and releases kept. From iDroid, among others:
  - GPU: Vulkan `renderArea` narrowed to the scissor bounds and clears from UNDEFINED (c32a2e5);
    inline passes begin at their first draw (506ceae); display swapchain images without
    INPUT_ATTACHMENT (f8dfdc7); Turnip's WSI asks Android for the buffer modifier (cd2f0c6);
    texture arrays bound again after a write on Qualcomm's driver (a1db47b); a surface keeps its
    bulk attachments, so the Lock Screen clock shows over the wallpaper (2d4dee8, 0c3af75).
  - **Landscape boot, rotation and respring orientation sync** on Android (f2adafd). This
    replaces iOS App's own turned-panel code of 0.1.3/0.1.4; *Settings → Display → Fill the
    screen* still stretches the iPad screen over the Xiaomi Pad 6's slightly different shape.
  - Android Wi-Fi state and location bridged to iOS; Apple Pencil HID; IPA/TIPA install from the
    iOS share sheet; many kernel, installer and firmware download fixes.
  - The Turnip settings are grouped under *Advanced → Graphics*, with help text.

### Fixed
- The Install app's icon inside iOS is drawn from iOS App's logo.

## [0.1.5] - 2026-12-14

### Added
- **Settings → Hardware rendering** switch: off, iOS draws on the processor instead of the GPU
  (iDroid's `no-gpu` file). For telling a GPU drawing fault from iOS's own drawing, such as the
  App Library background drawn in only a quarter of the screen on the Xiaomi Pad 6.
- Changing the Turnip GPU Mode or Hardware rendering while iOS runs offers to **restart iOS
  now**: both are taken when the GPU's host starts, and closing the app leaves iOS (and the
  host) running in the background, so before this a new choice waited for the next boot.
- The diagnostics' device.txt names the GPU driver the running host took and the Turnip mode it
  started in (and a different one chosen for the next start).

## [0.1.4] - 2026-12-14

### Fixed
- **iPadOS fullscreen landscape on the Xiaomi Pad 6.** iOS App targets SDK 33, so HyperOS still
  honoured the iOS screen's portrait request and boxed the window in (a blurred strip at the side,
  seen from the boot animation on); 0.1.3's turned panel only filled that box. With Fill the
  screen on, the iPad's screen now follows the tablet's orientation (and Android's rotation lock)
  instead of asking for portrait, so its window is the whole display and the turned, stretched
  panel fills it. iPhone and watch screens stay portrait as before.

## [0.1.3] - 2026-12-14

### Fixed
- **iPadOS fills the tablet's screen (Xiaomi Pad 6).** Android 16 and later keep an app's window
  in the shape a tablet is held, whatever the app asks, so the iPad's portrait panel showed as a
  narrow picture with black at both sides in landscape. Now, in a landscape window, the panel is
  turned a quarter and iPadOS is told by the motion sensors that it is held in landscape, so it
  lays itself out that way; touches, the pointer and the sensors are turned with it. Where the
  panel's shape and the screen's are within 10% (the Pad 6's 16:10 against the iPad mini's
  1488x2266) the picture is stretched to the edges, in landscape and in portrait.
  Settings → Display → **Fill the screen** turns this off.

### Notes
- GPU on the Xiaomi Pad 6: hardware rendering is on, through the bundled Turnip driver (the
  device's own Qualcomm driver offers only Vulkan 1.1). See COMPATIBILITY.md.

## [0.1.2] - 2026-12-14

### Changed
- **Device check, processor (Xiaomi Pad 6 / Snapdragon 870):** a processor with every required
  feature (LSE atomics) now passes with a green mark. The instructions its ARMv8.2 cores lack
  (jscvt, paca, pacg, sha3) are named in the line under it, with how iOS App provides them;
  before, the same case showed a yellow warning although nothing blocks the setup.

## [0.1.1] - 2026-12-14

### Fixed
- **Tablet layout (Xiaomi Pad 6):** the setup guide and Settings were locked to portrait, so on a
  landscape tablet Android showed them letterboxed in a narrow window with a blurred side, and
  their 600 dp column cut the text off on the left. They now follow the tablet's orientation and
  fill the whole screen; pages stretch to the screen's width.
- The launcher's grid uses the whole width (up to 14 columns) with bigger icons on tablets, and
  reflows when the tablet turns.

## [0.1.0] - 2026-12-14

First release of iOS App, a fork of iDroid (GPL-3.0-or-later) with an Android launcher for
iPhone apps. Pre-release: built and unit tested in CI, not yet verified on a physical device
(see COMPATIBILITY.md).

### Added
- **Launcher** (`LauncherActivity`): the iPhone apps installed in iOS as an Android grid with
  their icons; tapping one boots iOS in the background if needed and opens the app directly,
  without the Home Screen.
- **Per-app menu**: details (bundle ID, version, minimum iOS, architectures, data size), Add to
  Home screen (pinned shortcut), Back up data / Restore data (ZIP with iOS ownership kept),
  Update, Uninstall.
- **IPA check before install** (`IpaInfo`): Info.plist (binary/XML) and Mach-O reading;
  FairPlay-encrypted, 32-bit-only and too-new apps are refused with the reason. No DRM is
  removed.
- **`.app` folder install**: pick an unpacked `Name.app` folder; it is checked and installed like an IPA.
- **Guest launcher bridge** in the installer daemon: app catalog with icons, open by bundle ID,
  uninstall, Settings at the Apple Account pane.
- **Diagnostics without credentials**: the logs ZIP removes passwords, tokens, cookies, session
  IDs, Apple auth headers, bearer/JSON web tokens and e-mail addresses.
- Indonesian translation of the launcher.
- Docs: INSTALL, launcher architecture, compatibility matrix, Apple Account research.
- CI: App check workflow (SDK compile + host tests); releases with SHA-256 and these notes.

### Changed
- Own name (iOS App), package (`io.github.bxiidn.iosapp`), icon and boot animation, as
  iDroid's TRADEMARKS.md asks of a fork. Updates are checked against BxiiDN/iOS-App.
- Release signing uses the project's permanent key from repository secrets.

### Removed
- iDroid's website, Docker image publishing and issue/PR bots.
