# Compatibility matrix

Statuses, strictly by evidence:

- **VERIFIED**: shown working by an automated test in this repository's CI, or by a recorded test
  on the named device.
- **UPSTREAM**: works in iDroid according to its release notes and KNOWN-ISSUES.md, unchanged
  here, not yet re-verified in this fork.
- **UNTESTED**: built, but not run on a device yet.
- **NO**: does not work, by design or by a known limit.

Last updated: 2026-12-14 (v0.1.0).

## Runtime (iDroid)

| Item | Status | Evidence / notes |
| --- | --- | --- |
| iOS 27.2.1 (24B156) user space for iPhone14,7, booting to the Home Screen | UPSTREAM | iDroid v0.7.x; see KNOWN-ISSUES.md |
| ikernel host tests, fwprep tests, ABI tests against real XNU records | VERIFIED | `.github/workflows/test.yml` on every push |
| GPU rendering, Adreno 7xx/8xx | UPSTREAM | KNOWN-ISSUES.md "GPU" |
| GPU rendering, Adreno 650 (Xiaomi Pad 6) | VERIFIED | User's diagnostics 2026-12-14 (v0.1.1, iPadOS 27.2.1): Qualcomm's driver is refused (Vulkan 1.1.128, below metal2vulkan's 1.3 floor), the bundled Turnip (`libvulkan_freedreno.so`) takes the device, backboardd and SpringBoard draw through Metal→Vulkan. Android's performance-hint service on that ROM refuses every session (no CPU boost hint; nothing iOS App can change). Turnip GPU Mode (Settings) defaults to Safe (No UBWC); UBWC On is untested on a650. |
| iPadOS filling a landscape tablet (turned panel, stretch) | UNTESTED | v0.1.3: Settings → Display → Fill the screen (on by default) |
| iPhone Duo (iPhone19,4, iOS 27.2.1 24B91034) starts on the Xiaomi Pad 6 | VERIFIED | User's photo 2026-12-24 (v0.8.0): the Home Screen, upright between black bars. From iDroid's open pull request #2456; still experimental, its firmware is built for Armv9.5 (arm64e_x1), and single apps may meet instructions the Snapdragon 870 has not |
| iPhone Duo filling a tablet on its side | VERIFIED | User's film 2026-12-24 (v0.8.1, Xiaomi Pad 6): the Home Screen to all four edges |
| iPhone Duo's speed on the Xiaomi Pad 6 | PARTIAL | User's film of v0.8.1: Home Screen pages move with drops; Control Center drew once in seconds, with black blocks. v0.8.3 waits for whole pictures and shows them from the GPU's host, UNTESTED |
| iPhone Duo drawn at 2x | FAILED | User's photos 2026-12-24 (v0.8.2): empty icons, Dock and status bar out of place. Removed in v0.8.3 |
| Xiaomi Pad 6 (SM8250, Kryo 585 with LSE, 8 GB): device check | VERIFIED | User's screenshots 2026-12-14: Linux 4.19.325 passes, 8 GB, storage passes; jscvt/paca/pacg/sha3 absent from the ARMv8.2 cores and provided by iOS App (shown green with that note from v0.1.2). |
| Xiaomi Pad 6: iOS 27.2.1 (iPhone 14) boots | VERIFIED | User's screenshot 2026-12-14: Settings shows "iOS 27.2.1 · running now" (v0.1.0). |

## iOS App's additions

| Item | Status | Evidence / notes |
| --- | --- | --- |
| Android app compiles against SDK 36 (resources + Java) | VERIFIED | `.github/workflows/app-check.yml` |
| APK build with every part (ikernel, fwprep, GPU, guest daemons), arm64-v8a | see the APK workflow run of the release | `.github/workflows/apk.yml` |
| Info.plist reading (binary + XML) | VERIFIED | `tests/host/IpaInfoTest.java` |
| Mach-O: thin/fat, arm64/arm64e/armv7, `LC_ENCRYPTION_INFO(_64)` cryptid, `LC_BUILD_VERSION` | VERIFIED | `tests/host/IpaInfoTest.java` |
| Refusing FairPlay-encrypted, 32-bit-only and too-new IPAs before install | VERIFIED (logic) / UNTESTED (on device) | unit tested; the install path is iDroid's |
| Diagnostics ZIP without credentials/tokens/e-mails | VERIFIED (filter) | `tests/host/RedactTest.java` |
| Launcher grid from iOS's catalog, icons | UNTESTED | needs the guest daemon on a device |
| Opening an app directly (no Home Screen) | UNTESTED | `openApplicationWithBundleID` from `idroid-installd` |
| Pinned shortcuts | UNTESTED | |
| Data backup / restore | UNTESTED | |
| Uninstall from the launcher | UNTESTED | installd first, container removal as fallback |
| IPA import: Storage Access Framework, Share, Open with | UPSTREAM | iDroid's InstallActivity |
| `.app` folder import (Storage Access Framework folder picker) | UNTESTED | launcher → More → Install an .app folder; same checks as an IPA |
| Permanent signing key, updates without uninstall | VERIFIED once the first signed release is out | repository secrets |

## Apps

| Kind of app | Status |
| --- | --- |
| Unencrypted arm64 apps, minimum iOS ≤ 27.2.1 | Runs as far as iOS 27.2.1 under iDroid runs it: UPSTREAM (UIKit, SwiftUI, Flutter, Unity apps reported in KNOWN-ISSUES.md) |
| App Store downloads (FairPlay) | NO: refused, never decrypted |
| 32-bit (armv7/armv7s only) | NO: iOS 11+ runs only 64-bit apps |
| Apps requiring iOS newer than 27.2.1 | NO: refused with the reason |
| iPad-only apps | Warning: the runtime is an iPhone; may not open |
| Apps needing Apple Account / iCloud / push | See [docs/APPLE_ACCOUNT.md](docs/APPLE_ACCOUNT.md) |

Report results (device, Android version, app, what happened) with the diagnostics ZIP from
Settings → Share logs.
