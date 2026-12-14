# Apple Account and Apple services: status and research

Short version: iOS App does not implement its own Apple sign-in. It opens **iOS's own
Settings** at the Apple Account pane (launcher → More → Apple Account), so any sign-in is
Apple's genuine flow inside the genuine firmware, and your password never passes through iOS
App's code. Whether Apple's servers accept a sign-in from this runtime is **untested and
expected to fail** for the reasons below. iOS App will not fake device identity, activation or
attestation to make it pass: that would be circumventing Apple's protections.

## What the runtime is, from Apple's servers' point of view

- The user space is unmodified iOS 27.2.1 for iPhone14,7, but there is **no iPhone hardware**:
  no Secure Enclave, no hardware keys, no genuine serial number / ECID tied to Apple's records.
- iDroid's firmware preparation skips Setup Assistant (`com.apple.purplebuddy` `SetupDone`) and
  deliberately leaves `mobileactivationd` out of the boot (`tools/fwprep/launchd.go`). The device
  is never **activated** with Apple.

## Service by service

| Service | Needs | Expected | Notes |
| --- | --- | --- | --- |
| Apple Account sign-in (Settings) | AuthKit/GrandSlam authentication with device "anisette" data from Apple's ADI provisioning, normally on an activated device | Likely refused | Opened through the real Settings pane; nothing is intercepted. Test reports welcome (see below). |
| iCloud (Drive, backup, Keychain) | A signed-in account plus device registration; Keychain sync needs the Secure Enclave | Not available | Local Keychain works for apps (iDroid's installer gives each app an access group). |
| App Store | Sign-in, and downloads are FairPlay-encrypted for the device | Not possible | Even with a working sign-in, App Store binaries are encrypted; decrypting needs a real device's keys, which iOS App will not attempt. |
| Game Center | Signed-in account | Not available until sign-in works | |
| iMessage / FaceTime | Apple Identity Services registration with hardware-derived validation data | Not possible without impersonating hardware | Will not be implemented by forging identifiers. |

## How you can help

If you try **More → Apple Account** and get any result, share it: Settings → Share logs right
after the attempt (credentials, tokens and e-mail addresses are removed from the ZIP
automatically), and open an issue with the iOS error text. Do **not** paste passwords, codes or
tokens into issues.

## Bahasa Indonesia

iOS App tidak membuat sistem login Apple sendiri. Menu **Lainnya → Akun Apple** membuka
Pengaturan iOS asli di panel Akun Apple, jadi proses masuk sepenuhnya milik iOS dan kata sandi
tidak melewati kode iOS App. Karena runtime ini tidak punya perangkat keras iPhone (tanpa
Secure Enclave, tanpa aktivasi Apple), login, iCloud, App Store, Game Center, iMessage, dan
FaceTime **diperkirakan gagal** dan belum diuji. iOS App tidak akan memalsukan identitas
perangkat atau melewati aktivasi untuk memaksanya berhasil.
