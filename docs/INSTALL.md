# Installing iOS App

Bahasa Indonesia di bawah.

## 1. Get the APK

1. Open [Releases](https://github.com/BxiiDN/iOS-App/releases) and download
   `iOS-App-vX.Y.Z.apk` and `iOS-App-vX.Y.Z.apk.sha256`.
2. Optional, recommended: check the SHA-256. The release notes list it too. On Android, a file
   manager or any "hash checker" app can show a file's SHA-256; it must match exactly.
3. Install the APK (allow installs from your browser or file manager when Android asks).

Every release is signed with the same permanent key: a newer APK installs over the older one,
and the iOS system, installed apps and their data stay.

iOS App installs beside the original iDroid (a different package, `io.github.bxiidn.iosapp`);
the two do not share the iOS system.

## 2. Set up the iOS runtime

Open **iOS App** and tap **Set up iOS**. The setup guide (iDroid's) runs:

1. **Check device**: processor (LSE atomics), kernel, memory, storage, GPU.
2. **Allow processes**: iOS runs as many processes. On Android 13 and later turn on
   *Developer options → Disable child process restrictions* (wording varies by maker); on
   Android 12 the guide gives the ADB command. Allow background running when asked.
3. **Get firmware**: downloads iOS 27.2.1 for iPhone 14 (about 11 GB, resumable) directly from
   Apple's servers, or uses an IPSW file already on the device
   (`iPhone14,7_27.2.1_24B156_Restore.ipsw`).
4. **Prepare**: unpacks it on the device (a few minutes).

The first boot takes a few minutes at the Apple logo; later boots take under a minute.

## 3. Install iPhone apps

Any of these:

- In iOS App tap **Install IPA** and pick one or more `.ipa` files.
- Share an `.ipa` to **iOS App** from a file manager, browser or chat app.
- Open an `.ipa` with **Install in iOS**.
- For an unpacked app bundle: **More → Install an .app folder** and pick the `Name.app` folder.

Before the app goes into iOS it is checked. It is refused, with the reason, when:

- it is encrypted by the App Store (FairPlay). iOS App does not decrypt or bypass DRM; use an
  unencrypted IPA you are allowed to run (your own builds, open-source apps, development
  builds);
- it has no arm64 code (an old 32-bit app);
- it needs an iOS newer than 27.2.1.

Installation itself happens inside iOS (iDroid's installer daemon). If iOS is not running the
app waits in the inbox and is installed at the next boot. The app then appears in the launcher.

## 4. Use the launcher

- **Tap** an app: iOS starts in the background if needed and the app opens directly.
- **Long press** an app: details (bundle ID, version, minimum iOS, architectures, data size) and
  actions: Open, Add to Home screen, Back up data, Restore data, Update, Uninstall.
- **Show iOS** shows the iOS screen itself (Home Screen, Settings, ...).
- **Settings**: device, display, GPU options, updates, and **Share logs** (diagnostics ZIP,
  credentials removed).

Notes:

- *Back up data* writes the app's data container to a ZIP you choose (Storage Access
  Framework). *Restore data* stops iOS first, then replaces the app's data with the backup's.
  A backup only restores into the same bundle ID.
- *Uninstall* happens inside iOS, so iOS must be running (tap **Show iOS** first).
- *Update*: install a newer IPA with the same bundle ID; its data is kept.

## 5. Updating iOS App

Install the newer APK from Releases over the old one. Do not uninstall first: uninstalling an
Android app deletes its data, which here is the whole iOS system and every app in it.

---

## Bahasa Indonesia (ringkas)

1. Unduh `iOS-App-vX.Y.Z.apk` dari [Releases](https://github.com/BxiiDN/iOS-App/releases), cek
   SHA-256-nya, lalu instal.
2. Buka **iOS App**, ketuk **Siapkan iOS**, ikuti panduan: cek perangkat, izinkan proses
   (Opsi pengembang → nonaktifkan pembatasan proses anak di Android 13+), unduh firmware iOS
   27.2.1 iPhone 14 (±11 GB) dari server Apple, lalu siapkan.
3. Ketuk **Instal IPA**, atau bagikan file `.ipa` ke iOS App. IPA terenkripsi App Store,
   aplikasi 32-bit, atau yang butuh iOS lebih baru dari 27.2.1 akan ditolak beserta alasannya.
4. Ketuk aplikasi di launcher untuk langsung membukanya. Tekan lama untuk info, pintasan layar
   utama, cadangkan/pulihkan data, perbarui, dan copot.
5. Untuk memperbarui iOS App, instal APK baru di atas yang lama. **Jangan copot dulu**: data iOS
   dan semua aplikasinya ikut terhapus.
