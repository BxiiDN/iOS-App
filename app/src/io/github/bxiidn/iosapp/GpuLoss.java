// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

/**
 * iOS App: what to do when the GPU's host ends under a running iOS (GpuWatch). iOS has no way on
 * from there: every process that draws is refused, and the screen stays black. No Android here
 * (tests/android/GpuLossTest).
 */
final class GpuLoss {
    /** Restarts in a row at most: a host that ends again and again is not a thing a restart mends. */
    static final int MOST = 2;
    /** Losses further apart than this are not in a row. */
    static final long APART_MS = 15 * 60_000L;

    private GpuLoss() {}

    /** The losses in a row, this one counted, from those noted at `last` (0: none yet). */
    static int inRow(int before, long last, long now) {
        return last > 0 && now >= last && now - last <= APART_MS ? before + 1 : 1;
    }

    static boolean restart(int inRow) {
        return inRow <= MOST;
    }

    /** Process.waitFor's status, in words: a signal is 128 and its number. */
    static String how(int status) {
        switch (status) {
            case 137: return "killed (signal 9: by Android or the kernel, short of memory as a rule)";
            case 139: return "crashed (signal 11, SIGSEGV)";
            case 135: return "crashed (signal 7, SIGBUS)";
            case 134: return "crashed (signal 6, SIGABRT)";
            case 143: return "ended (signal 15)";
            default: return status > 128 && status < 192 ? "ended by signal " + (status - 128)
                    : "exited with status " + status;
        }
    }

    /** Whether an ikernel.log's end says that iOS was left without its GPU (kernel/gpu.cpp). */
    static boolean said(String log) {
        int at = log.indexOf("ikernel: the GPU's host at ");
        return at >= 0 && log.indexOf(" is gone (errno ", at) >= 0 && log.indexOf("refusals so far", at) >= 0;
    }
}
