# The launcher: architecture

How iOS App's Android launcher finds, opens and manages iPhone apps. The runtime underneath
(ikernel, the firmware preparation, the GPU path, the panel and its links) is iDroid's and is
described in [architecture.md](architecture.md).

```
 Android                                     │  iOS 27.2.1 (inside ikernel)
                                             │
 LauncherActivity ──list──▶ IosApps ─reads──▶│  /private/var/idroid/launcher/apps.json
   │  tap                    │               │  /private/var/idroid/launcher/icons/ID.png
   ▼                         │ request file  │        ▲ written by
 MainActivity (iOS screen)   ├──────────────▶│  open-request / uninstall-request
   │ boots iOS (Kernel)      │ 1 byte 'O'/'U'│        │
   │ HomeReady: SpringBoard  └─quick-actions─▶  idroid-installd (guest/installer)
   │ is up                     FIFO          │    launcher_bridge.h:
   ▼                                         │    LSApplicationWorkspace
 the app is on screen  ◀──── panel link ─────│    openApplicationWithBundleID / uninstall
```

## The pieces

| File | Side | Role |
| --- | --- | --- |
| `app/src/.../LauncherActivity.java` | Android | The home screen of iOS App: the app grid, Install IPA, Show iOS, Settings, the per-app menu. |
| `app/src/.../IosApps.java` | Android | Reads the catalog, maps guest paths to host files (refusing anything outside the root), writes requests and sends their byte on the quick-actions FIFO, waits for answers. |
| `app/src/.../OpenAppActivity.java` | Android | Target of a pinned shortcut: opens one app. |
| `app/src/.../IpaInfo.java` | Android | Reads an unpacked IPA before it goes to iOS: Info.plist (binary and XML), Mach-O (thin/fat, arm64/arm64e/armv7, `LC_ENCRYPTION_INFO(_64)` cryptid, `LC_BUILD_VERSION`). Refuses encrypted, 32-bit-only and too-new apps. |
| `app/src/.../AppData.java` | Android | Data container backup/restore as ZIP, keeping the `user.*` extended attributes in which ikernel keeps iOS's owners and modes. |
| `app/src/.../Redact.java` | Android | Removes credentials, tokens and e-mail addresses from every line of the diagnostics ZIP. |
| `guest/installer/launcher_bridge.h` | iOS | Inside `idroid-installd`: writes the catalog and icons, opens and uninstalls user apps, opens Settings at the Apple Account pane. |

## Opening an app without the Home Screen

1. `IosApps.open(id)` starts `MainActivity` (its own task, `taskAffinity` …`.ios`) with the
   bundle ID. If iOS is not running, `MainActivity` boots it as before (iDroid's `Kernel.boot`),
   showing the boot animation.
2. A waiter thread watches for `/private/var/idroid/home-ready`, which the installer daemon
   writes when SpringBoard posts `com.apple.springboard.finishedstartup`. 1.5 s after that
   (FrontBoard accepts launches), it writes `open-request` and sends `O`.
3. The daemon checks the request (one bundle identifier, `[A-Za-z0-9._-]{1,255}`, of an
   installed *User* app), calls `-[LSApplicationWorkspace openApplicationWithBundleID:]` and
   writes `open-result`.
4. iOS brings the app to the foreground: the next frames on the panel are the app.

On a cold start the Home Screen can show for about a second between the boot animation and the
app. When iOS is already running, the app replaces whatever is in front.

## The catalog

`apps.json` lists every LaunchServices proxy whose `applicationType` is `User` (the apps the
installer put in): identifier, localized name, short version, build, minimum iOS, executable,
bundle path, data container path, icon. Icons are found from `CFBundleIcons` /
`CFBundleIconFiles` / `AppIcon*` and re-encoded by ImageIO as plain PNG (Xcode's optimized PNGs
are not readable by Android's decoder). It is rewritten when the daemon starts, when SpringBoard
is up, after every inbox scan (install or update), after an uninstall, and on `R` (the launcher
sends it on resume while iOS runs).

## Uninstalling

`U` with `uninstall-request`: `-[LSApplicationWorkspace uninstallApplication:withOptions:]`
first; if installd does not know the app (iDroid's installer places apps in containers itself),
the bundle container (`/private/var/containers/Bundle/Application/UUID`) and data container
(`/private/var/mobile/Containers/Data/Application/UUID`) are removed after checking both are UUID
directories directly under those roots, and LaunchServices is rebuilt from installd's view, as
the install does.

## Security notes

- Requests carry only a bundle identifier, validated on both sides; the daemon acts only on
  installed user apps.
- `OpenAppActivity` is not exported; `LauncherActivity` is the only exported entry besides
  iDroid's IPA receiver.
- Guest paths from the catalog are canonicalized and must stay inside the app's iOS root.
- Restores refuse paths that leave the container and absolute or `..` symlink targets.
