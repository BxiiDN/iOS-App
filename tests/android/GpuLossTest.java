// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.bxiidn.iosapp;

public class GpuLossTest {
    static void expect(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        long t = 1_800_000_000_000L, minute = 60_000L;
        int n = GpuLoss.inRow(0, 0, t);
        expect(n == 1 && GpuLoss.restart(n), "the first");
        n = GpuLoss.inRow(n, t, t + 3 * minute);
        expect(n == 2 && GpuLoss.restart(n), "the second, in a row");
        n = GpuLoss.inRow(n, t + 3 * minute, t + 6 * minute);
        expect(n == 3 && !GpuLoss.restart(n), "no third restart");
        expect(GpuLoss.inRow(3, t, t + 16 * minute) == 1, "an hour of use between: from one again");
        expect(GpuLoss.inRow(3, t, t - minute) == 1, "a clock set back");

        expect(GpuLoss.how(139).contains("SIGSEGV") && GpuLoss.how(137).contains("signal 9")
                && GpuLoss.how(5).equals("exited with status 5") && GpuLoss.how(132).contains("signal 4"), "how");

        // The user's log of 0.8.3, and what is no loss.
        expect(GpuLoss.said("ikernel: panel link on x\nikernel: the GPU's host at @io.github.bxiidn.iosapp.gpu.d9 "
                + "is gone (errno 111), refusals so far: 1\n"), "a loss");
        expect(!GpuLoss.said("ikernel: panel link on x\nikernel: cpu_topo: 8 CPUs\n"), "a sound boot");
        expect(!GpuLoss.said("ikernel: the GPU's host at @x is gone (errno 11)\n"), "another error, tried again");
        System.out.println("GpuLoss OK");
    }
}
