// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The iPhone apps installed in iOS, as the launcher (LauncherActivity) shows them, and the
 * requests it sends to iOS about them. The installer's daemon inside iOS
 * (guest/installer/launcher_bridge.h) keeps the list in /private/var/idroid/launcher/apps.json
 * with each app's icon beside it, and takes one request at a time: a bundle identifier in a
 * request file, then one byte on the quick-actions FIFO ('O' open, 'U' uninstall, 'L' list
 * again, 'P' Settings at the Apple Account pane).
 *
 * The launcher is the iPhone's (Device.PHONE, iOS 27.2.1 for iPhone14,7) or, where Settings
 * chose it, the iPad's (Device.PAD): the same installer daemon serves each one's own root.
 */
final class IosApps {
    private static final String TAG = "IosApps";
    static final String EXTRA_OPEN = "io.github.bxiidn.iosapp.OPEN_BUNDLE_ID";
    static final String ACTION_OPEN = "io.github.bxiidn.iosapp.OPEN_IOS_APP";
    /** Not an app: Settings at the Apple Account pane ('P'), opened the way an app is. */
    static final String APPLE_ACCOUNT = ":apple-account";

    /** An app of the catalog, with what the Android side learnt of its IPA (IpaInfo), if it did. */
    static final class App {
        final String id, name, version, build, minimumOS, executable, bundlePath, dataPath, iconPath;
        IpaInfo.Saved ipa;

        App(JSONObject o) {
            id = o.optString("id");
            name = o.optString("name", id);
            version = o.optString("version");
            build = o.optString("build");
            minimumOS = o.optString("minimumOS");
            executable = o.optString("executable");
            bundlePath = o.optString("bundlePath", null);
            dataPath = o.optString("dataPath", null);
            iconPath = o.optString("icon", null);
        }

        String label() {
            return name == null || name.isEmpty() ? id : name;
        }
    }

    private IosApps() {}

    /** The device whose apps the launcher shows: the iPad where Settings chose it, else the iPhone. */
    static Device device(Context c) {
        return Device.current(c) == Device.PAD ? Device.PAD : Device.PHONE;
    }

    /** The launcher serves the iPhone and the iPad (not the Mac or the Watch). */
    static boolean serves(Device d) {
        return d == Device.PHONE || d == Device.PAD;
    }

    static File home(Context c) {
        return device(c).home(c);
    }

    /** MainActivity's cover (OpenCover), told once the app is open or could not be. */
    interface Opened {
        void opened(boolean ok);
    }

    static volatile Opened onOpened;

    private static void tellOpened(boolean ok) {
        Opened o = onOpened;
        if (o != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> o.opened(ok));
    }

    /** The catalog's app `id`, or null. */
    static App find(Context c, String id) {
        if (id == null) return null;
        for (App a : list(c)) if (id.equals(a.id)) return a;
        return null;
    }

    static File dir(Context c) {
        return new File(home(c), "root/private/var/idroid/launcher");
    }

    /** A path inside iOS ("/private/var/..." or "/var/...") as a file of the root, or null if it is not one. */
    static File host(Context c, String guestPath) {
        if (guestPath == null || !guestPath.startsWith("/")) return null;
        String p = guestPath.startsWith("/var/") ? "/private" + guestPath : guestPath;
        File root = new File(home(c), "root");
        File f = new File(root, p.substring(1));
        try {
            String canonicalRoot = root.getCanonicalPath() + File.separator;
            String canonical = f.getCanonicalPath();
            // Containers are where iOS keeps them; nothing outside the root.
            return canonical.startsWith(canonicalRoot) ? new File(canonical) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** When iOS last wrote the list (0: never). */
    static long catalogTime(Context c) {
        return new File(dir(c), "apps.json").lastModified();
    }

    /** The installed user apps, by name; empty before iOS has listed them. */
    static List<App> list(Context c) {
        List<App> out = new ArrayList<>();
        File f = new File(dir(c), "apps.json");
        try {
            JSONObject root = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            JSONArray apps = root.optJSONArray("apps");
            for (int i = 0; apps != null && i < apps.length(); i++) {
                App a = new App(apps.getJSONObject(i));
                if (!plausible(a.id)) continue;
                a.ipa = IpaInfo.Saved.load(metaDir(c), a.id);
                out.add(a);
            }
        } catch (java.nio.file.NoSuchFileException e) {
            // iOS has not listed its apps yet
        } catch (Exception e) {
            Log.w(TAG, "cannot read " + f, e);
        }
        Collections.sort(out, (x, y) -> x.label().toLowerCase(Locale.ROOT).compareTo(y.label().toLowerCase(Locale.ROOT)));
        return out;
    }

    static App find(Context c, String id) {
        for (App a : list(c)) if (a.id.equals(id)) return a;
        return null;
    }

    /** What IpaInfo learnt of each IPA at install time, by bundle identifier (outside the root). */
    static File metaDir(Context c) {
        return new File(home(c), "launcher-meta");
    }

    static Bitmap icon(Context c, App a) {
        File f = a.iconPath != null ? host(c, a.iconPath) : null;
        if (f == null || !f.isFile()) {
            File own = new File(metaDir(c), a.id + ".png");
            f = own.isFile() ? own : null;
        }
        return f == null ? null : BitmapFactory.decodeFile(f.getPath());
    }

    /** A bundle identifier as the daemon takes it (launcher_bridge.h, plausibleIdentifier). */
    static boolean plausible(String id) {
        return id != null && !id.isEmpty() && id.length() <= 255 && id.matches("[A-Za-z0-9._-]+");
    }

    /** Writes `id` to the request file and sends `command` on the FIFO; false where iOS does not listen. */
    static boolean request(Context c, String file, String id, byte command) {
        if (id != null && !plausible(id)) return false;
        File d = dir(c);
        if (!d.isDirectory() && !d.mkdirs()) return false;
        if (id != null) {
            File part = new File(d, file + ".part"), whole = new File(d, file);
            try (FileOutputStream out = new FileOutputStream(part)) {
                out.write((id + "\n").getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                return false;
            }
            if (!part.renameTo(whole)) return false;
        }
        return Installer.quickAction(c, device(c), command);
    }

    static boolean refresh(Context c) {
        return request(c, null, null, (byte) 'L');
    }

    static boolean appleAccount(Context c) {
        return request(c, null, null, (byte) 'P');
    }

    /**
     * Opens the app: shows iOS (MainActivity, which boots it if it is not running) and, once
     * the Home Screen is up, asks iOS to open the app, so the user lands in the app itself.
     */
    static void open(Context c, String id) {
        if (!plausible(id) && !APPLE_ACCOUNT.equals(id)) return;
        Intent i = new Intent(c, MainActivity.class)
                .setAction(ACTION_OPEN)
                .putExtra(EXTRA_OPEN, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        c.startActivity(i);
    }

    private static volatile String waiting;  // the app a waiter opens, the newest asked for

    /** MainActivity's part of open(): the request goes to iOS when its Home Screen is up. */
    static void handleOpenIntent(Context context, Intent intent) {
        if (intent == null || !ACTION_OPEN.equals(intent.getAction())) return;
        String id = intent.getStringExtra(EXTRA_OPEN);
        intent.setAction(null);  // once: a configuration change re-delivers nothing
        if (!plausible(id) && !APPLE_ACCOUNT.equals(id)) return;
        Context c = context.getApplicationContext();
        boolean start = waiting == null;
        waiting = id;
        if (!start) return;  // a waiter is already there: it takes the newest
        Thread t = new Thread(() -> {
            long deadline = android.os.SystemClock.elapsedRealtime() + 15 * 60 * 1000L;  // a first boot takes minutes
            File result = new File(dir(c), "open-result");
            try {
                while (android.os.SystemClock.elapsedRealtime() < deadline) {
                    // SpringBoard up for a moment: FrontBoard takes app launches.
                    if (HomeReady.isSince(c, 1500)) {
                        String now = waiting;
                        if (APPLE_ACCOUNT.equals(now)) {
                            if (appleAccount(c) && now.equals(waiting)) { tellOpened(true); return; }
                            Thread.sleep(500);
                            continue;
                        }
                        result.delete();
                        if (request(c, "open-request", now, (byte) 'O')) {
                            String answer = awaitAnswer(result, 20000);
                            Log.i(TAG, "open " + now + ": " + answer);
                            boolean failed = answer != null && answer.startsWith("failed");
                            if (failed) toast(c, c.getString(R.string.launcher_open_failed, now, lastLine(answer)));
                            if (now.equals(waiting)) { tellOpened(!failed); return; }  // else the newer one, at once
                            continue;
                        }
                    }
                    Thread.sleep(500);
                }
                toast(c, c.getString(R.string.launcher_open_timeout));
                tellOpened(false);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                waiting = null;
            }
        }, "open-ios-app");
        t.setDaemon(true);
        t.start();
    }

    /** The answer file's text once it is there, or null after `ms`. */
    static String awaitAnswer(File f, long ms) throws InterruptedException {
        long until = android.os.SystemClock.elapsedRealtime() + ms;
        while (android.os.SystemClock.elapsedRealtime() < until) {
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    // being renamed in: look again
                }
            }
            Thread.sleep(200);
        }
        return null;
    }

    static String lastLine(String s) {
        String t = s.trim();
        int nl = t.lastIndexOf('\n');
        return nl < 0 ? t : t.substring(nl + 1);
    }

    /** Asks iOS to uninstall the app and waits for its answer (on a worker thread): null if iOS did not answer. */
    static String uninstall(Context c, String id) throws InterruptedException {
        File result = new File(dir(c), "uninstall-result");
        result.delete();
        if (!request(c, "uninstall-request", id, (byte) 'U')) return null;
        String answer = awaitAnswer(result, 60000);
        if (answer != null && answer.startsWith("uninstalled")) {
            new File(metaDir(c), id + ".properties").delete();
            new File(metaDir(c), id + ".png").delete();
        }
        return answer;
    }

    static void toast(Context c, String text) {
        Log.w(TAG, text);
        new Handler(Looper.getMainLooper()).post(() -> android.widget.Toast.makeText(c, text, android.widget.Toast.LENGTH_LONG).show());
    }
}
