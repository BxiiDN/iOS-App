// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/**
 * iOS App: watches the GPU's host while iOS runs. On the Xiaomi Pad 6 it ended within minutes on
 * the iPhone Duo and the iPad (the user's log of 0.8.3), and iOS was left with a black screen for
 * good, nothing saying why. Its end is now written to its log, which is kept, and iOS starts again
 * with a new host (GpuLoss says how often).
 */
final class GpuWatch {
    static final String PREVIOUS = "gpu-host.previous.log";
    private static final String PREFS = "gpu-loss", COUNT = "count", LAST = "last";
    private static final int TAIL = 64 << 10;

    private GpuWatch() {}

    private static volatile Process watched;  // the running boot's; null where its end is ours

    static void watch(Context c, Process host, File home) {
        Context app = c.getApplicationContext();
        long from = android.os.SystemClock.elapsedRealtime();
        watched = host;
        Thread t = new Thread(() -> {
            int status;
            try {
                status = host.waitFor();
            } catch (InterruptedException e) {
                return;
            }
            if (watched != host) return;
            lost(app, host, home, status, (android.os.SystemClock.elapsedRealtime() - from) / 1000);
        }, "gpu-host-end");
        t.setDaemon(true);
        t.start();
    }

    /** Before the app ends the host itself (Kernel.killAll): no loss. */
    static void leave() {
        watched = null;
    }

    private static void lost(Context app, Process host, File home, int status, long seconds) {
        String said = "iOS App: the GPU's host " + GpuLoss.how(status) + " after " + seconds + " s, "
                + memory(app) + ", Turnip mode " + Gpu.TurnipMode.current(app);
        Log.e("iDroid", said);
        File log = new File(home, "gpu-host.log");
        try (FileOutputStream out = new FileOutputStream(log, true)) {
            out.write((said + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w("iDroid", "cannot note the GPU host's end", e);
        }
        SharedPreferences p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        int inRow = GpuLoss.inRow(p.getInt(COUNT, 0), p.getLong(LAST, 0), now);
        Kernel.gpuLost(app, () -> watched == host, GpuLoss.restart(inRow), () -> {
            p.edit().putInt(COUNT, inRow).putLong(LAST, now).commit();
            // A mode the driver is not steady in is not started again.
            if (Gpu.TurnipMode.current(app) != Gpu.TurnipMode.SAFE) Gpu.TurnipMode.SAFE.save(app);
            File kept = new File(home, PREVIOUS);
            kept.delete();
            log.renameTo(kept);  // the next host's takes its place
            say(app, GpuLoss.restart(inRow) ? R.string.gpu_lost_restart : R.string.gpu_lost_stop);
        });
    }

    private static void say(Context app, int text) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, text, Toast.LENGTH_LONG).show());
    }

    private static String memory(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ActivityManager am = c.getSystemService(ActivityManager.class);
        if (am == null) return "memory unknown";
        am.getMemoryInfo(m);
        return (m.availMem >> 20) + " of " + (m.totalMem >> 20) + " MB available" + (m.lowMemory ? " (low)" : "");
    }

    /**
     * Whether an iOS an earlier process of the app left running has lost its GPU, by its log. It
     * still answers on the panel link, and would be shown again as it is: black.
     */
    static boolean gone(File home) {
        try (RandomAccessFile f = new RandomAccessFile(new File(home, "ikernel.log"), "r")) {
            long from = Math.max(0, f.length() - TAIL);
            byte[] b = new byte[(int) (f.length() - from)];
            f.seek(from);
            f.readFully(b);
            return GpuLoss.said(new String(b, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return false;
        }
    }
}
