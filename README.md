<p align="center">
  <img src="assets/ios-app-logo.png" alt="iOS App" width="112" height="112">
</p>

<h1 align="center">iOS App</h1>

<p align="center">
  Install iPhone apps (.ipa) on Android and open them straight from an Android launcher.<br>
  The apps run on a real, unmodified iOS 27.2.1 user space for iPhone 14, natively on the arm64 CPU.
</p>

<p align="center">
  <a href="docs/INSTALL.md">Install</a> ·
  <a href="docs/launcher.md">Launcher architecture</a> ·
  <a href="COMPATIBILITY.md">Compatibility</a> ·
  <a href="docs/APPLE_ACCOUNT.md">Apple Account</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://github.com/BxiiDN/iOS-App/releases">Releases</a>
</p>

---

**iOS App is a fork of [iDroid](https://github.com/tiann/iDroid)** by the iDroid authors
(GPL-3.0-or-later). iDroid does the hard part: `ikernel` stands in for Apple's XNU kernel and
runs the iOS user space, downloaded by the app from Apple's servers, as ordinary Linux processes
inside an Android app, with Metal translated to Vulkan. iOS App keeps that runtime and adds an
Android **launcher** on top of it:

- your iPhone apps appear as a grid in an Android app, with their own icons and names;
- tapping one boots iOS in the background if needed and lands **directly in that app**, not on
  the iOS Home Screen;
- an app can be pinned to the Android home screen as its own shortcut;
- each app's data can be backed up to a ZIP and restored; apps can be updated and uninstalled;
- IPA files are checked before install: architecture, minimum iOS, and App Store encryption.

iOS App is not affiliated with or endorsed by Apple, Google or the iDroid project. iOS and
iPhone are trademarks of Apple Inc.; Android is a trademark of Google LLC.

> **Status: early.** The launcher, the installer checks and the guest bridge are built and unit
> tested in CI, but not yet verified on a physical device. See [COMPATIBILITY.md](COMPATIBILITY.md)
> for what is verified, what is not, and why.

## What runs, and what does not

| | |
| --- | --- |
| **Runs** | Unencrypted **arm64** iPhone apps whose minimum iOS is **27.2.1 or older** (iOS 16+ apps are the target). Development builds, open-source apps you build yourself, and decrypted IPAs you are allowed to run. |
| **Refused, with the reason** | App Store downloads (FairPlay-encrypted: iOS App never decrypts or bypasses DRM), 32-bit apps (armv7: iOS 11+ runs none), apps that need a newer iOS than 27.2.1. |
| **Profile** | iOS 27.2.1 (24B156) for iPhone14,7 (iPhone 14). |

## Requirements (from iDroid)

| Requirement | Details |
| --- | --- |
| Processor | arm64 with LSE atomics |
| Kernel | Linux 4.19+ without pointer authentication; with it, 5.13+ or a kernel with PAC key control |
| Memory | 6 GB for iOS, 8 GB recommended |
| Storage | 50 GB free (firmware ≈ 11 GB download, then unpacked) |
| GPU | Optional: Vulkan on Android 11+ with a supported GPU, else CPU rendering |
| Android | Developer options → disable child-process restrictions (Android 13+) |

## Install

Download `iOS-App-*.apk` from [Releases](https://github.com/BxiiDN/iOS-App/releases), check
its SHA-256, install it, open it and follow **Set up iOS**. Then **Install IPA** (or share an
`.ipa` to iOS App, or open it with *Install in iOS*). Full steps: [docs/INSTALL.md](docs/INSTALL.md).

## Diagnostics

Settings → **Share logs** writes one ZIP: device info, ikernel/GPU/firmware-preparation logs,
this app's logcat and iOS crash reports. Every line passes through a filter that removes values
named like passwords, tokens, cookies, session IDs and Apple auth headers, bearer tokens, JSON
web tokens and e-mail addresses (`Redact.java`, tested by `tests/host/RedactTest.java`).

## Building

Everything is built by GitHub Actions (`.github/workflows/apk.yml`, a macOS runner with
Xcode 27 for the parts that run inside iOS, plus the Android NDK). Pushing a branch
`release/vX.Y.Z` (or a tag `vX.Y.Z`) publishes the APK as version X.Y.Z,
its SHA-256 and the tag's CHANGELOG section to GitHub Releases, signed with the project's
permanent key so updates install without uninstalling. Local builds: [docs/building.md](docs/building.md).

## Licenses and credit

- iOS App, like iDroid, is free software under the **GNU GPL, version 3 or later**
  ([LICENSE](LICENSE)). Each source file names its license on its first line.
- The runtime, firmware preparation, GPU path and the original Android app are the iDroid
  authors' work (see the git history, kept whole in this repository).
- `gpu/patches/` change `reims-vgpu` and `metal2vulkan` (GPL-2.0-or-later OR LGPL-3.0-or-later);
  `tools/fwprep/aea/` is blacktop's (MIT). See [TRADEMARKS.md](TRADEMARKS.md) for iDroid's name
  and picture, which this fork does not use.
- The repository and the APK contain no Apple software: the firmware comes from Apple's servers
  onto your device, under Apple's license.

## Bahasa Indonesia

iOS App adalah fork dari iDroid yang menjalankan userland iOS 27.2.1 asli (iPhone 14) langsung
di CPU arm64 Android. Fork ini menambahkan launcher Android: aplikasi iPhone yang terinstal
tampil sebagai grid, dan mengetuk salah satunya langsung membuka aplikasi itu (iOS menyala di
latar belakang, tanpa harus lewat Home Screen iOS). Hanya IPA arm64 yang tidak terenkripsi yang
bisa berjalan; IPA dari App Store (FairPlay) ditolak dan tidak pernah didekripsi.
Panduan: [docs/INSTALL.md](docs/INSTALL.md).
