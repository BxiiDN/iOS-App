// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

import android.os.Build;

/**
 * iOS App's settings for one device, the Xiaomi Pad 6 ("pipa": Snapdragon 870, Adreno 650,
 * a 144 Hz 2880x1800 panel). Only defaults live here, which Settings still changes; nothing is
 * forced, and every other device keeps iDroid's.
 *
 * <p>The refresh rate: iDroid paces iOS at the fastest rate the screen allows, 144 Hz here. The
 * Adreno 650 draws iPadOS at about 15 to 50 frames a second (logs of 0.2.x and 0.3.0), and 144
 * is no multiple of 60, so frames land unevenly; at 60 Hz each frame holds the same time and the
 * GPU does less work and heats less. The person can pick 120 Hz (twice 60) or the screen's
 * fastest in Settings → Display → Refresh rate.
 */
final class PadSix {
    private PadSix() {}

    /** This device is a Xiaomi Pad 6. */
    static boolean is() {
        return "pipa".equalsIgnoreCase(Build.DEVICE) || "pipa".equalsIgnoreCase(Build.PRODUCT);
    }

    /**
     * The driver's own mode, once: 0.8.3 lost its GPU host on this tablet within minutes, on the
     * iPhone Duo and the iPad, with Turnip's UBWC on (the user's log), which Settings had been
     * set to. Settings can still choose another one after this.
     */
    static void steadyDriver(android.content.Context c) {
        if (!is()) return;
        android.content.SharedPreferences p = c.getSharedPreferences("panel", android.content.Context.MODE_PRIVATE);
        if (p.getBoolean(STEADY, false)) return;
        p.edit().putBoolean(STEADY, true).apply();
        if (Gpu.TurnipMode.current(c) != Gpu.TurnipMode.SAFE) Gpu.TurnipMode.SAFE.save(c);
    }

    private static final String STEADY = "pad6_steady_driver";
}
