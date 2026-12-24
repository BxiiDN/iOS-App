// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * iOS App: how the iPhone Duo's picture is drawn, and how it reaches the screen.
 *
 * <p>The inner panel at 3x is 5.7 million pixels, 1.7 times an iPad mini's. On the Xiaomi Pad 6
 * (Adreno 650) one picture of Control Center over the Home Screen took seconds (the user's film of
 * 0.8.1). At 2x the same layout in points has 4/9 of the pixels, and iOS's Reduce Transparency
 * leaves out the glass's blurs, the dearest part of what is left.
 *
 * <p>On a tablet only the inner panel is ever shown, so the GPU's host shows it itself, as it does
 * the iPad's ({@link #direct}); on a foldable the two panels go over the panel link, which copies
 * each picture on the CPU and holds the compositor meanwhile.
 *
 * <p>Neither may cost a device its Duo: where three starts in a row do not reach the Home Screen,
 * the next goes back to 3x over the panel link, until the choice in Settings changes.
 */
final class DuoPicture {
    static final int LIGHT = 0, MEDIUM = 1, FULL = 2;
    private static final String PREFS = "duo-display", CHOICE = "picture", LAST = "picture-last";
    private static final String TRIES = "duo-tries";
    static final int MOST_TRIES = 3;

    private DuoPicture() {}

    private static volatile boolean half, plain, direct;  // the running (or starting) boot's

    static int choice(Context c) {
        int chosen = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(CHOICE, PadSix.is() ? LIGHT : FULL);
        return chosen >= LIGHT && chosen <= FULL ? chosen : FULL;
    }

    static void choose(Context c, int choice) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(CHOICE, choice).apply();
        new File(Device.DUO.home(c), TRIES).delete();  // tried anew
    }

    /**
     * Settles a boot's, before its options are made. `reached`: the boot before it had its Home
     * Screen (HomeReady's file, read before it is removed).
     */
    static void prepare(Context c, File home, boolean reached, boolean safe) {
        int before = tries(home);
        int now = triesNow(before, reached);
        boolean back = safe || now > MOST_TRIES;
        int choice = choice(c);
        half = !back && choice != FULL;
        plain = !back && choice == LIGHT;
        direct = !back && DuoDisplay.tablet(c);
        if (!safe && now != before) {
            try (FileOutputStream out = new FileOutputStream(new File(home, TRIES))) {
                out.write((now + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException e) {
                Log.w("iDroid", "cannot note the Duo's start", e);
            }
        }
        String said = describe() + (now > MOST_TRIES ? " (the last starts did not reach the Home Screen)" : "");
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(LAST, said).apply();
        Log.i("iDroid", "Duo picture: " + said);
    }

    /**
     * The starts without a Home Screen, this one counted, from those noted before it. Past
     * MOST_TRIES it stays: a start the old way that works says nothing of the new.
     */
    static int triesNow(int before, boolean reached) {
        if (before > MOST_TRIES) return before;
        return reached ? 1 : before + 1;
    }

    private static int tries(File home) {
        List<String> lines = Kernel.lines(new File(home, TRIES));
        try {
            return lines.isEmpty() ? 0 : Math.max(0, Integer.parseInt(lines.get(0).trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Whether this boot draws at 2x. */
    static boolean half() { return half; }

    /** Whether this boot leaves out the glass (iOS's Reduce Transparency). */
    static boolean plain() { return plain; }

    /** Whether the GPU's host shows this boot's inner panel itself. */
    static boolean direct() { return direct; }

    static int[] drawn(int[] panel) {
        return half ? new int[] {DuoTurns.half(panel[0]), DuoTurns.half(panel[1])} : panel;
    }

    /** kernel/identity.cpp's configure_display: the outer panel at 2x, which sets the inner one's too. */
    static String spec() {
        int[] outer = drawn(DuoDisplay.OUTER);
        return outer[0] + "x" + outer[1] + "@2";
    }

    /** For the diagnostics: how the last boot drew, also where another app process started it. */
    static String last(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST, "no start yet");
    }

    private static String describe() {
        return (half ? "2x" : "3x") + (plain ? ", reduced transparency" : "")
                + (direct ? ", shown by the GPU's host" : ", over the panel link");
    }
}
