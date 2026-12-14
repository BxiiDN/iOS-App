// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * IpaInfo on bundles made here: Info.plist in XML and binary form, and Mach-O executables
 * (thin and fat; arm64, arm64e, armv7; with and without App Store encryption; minimum iOS from
 * LC_BUILD_VERSION). Run: javac -d out app/src/.../IpaInfo.java tests/host/IpaInfoTest.java,
 * java -cp out io.github.bxiidn.iosapp.IpaInfoTest
 */
public final class IpaInfoTest {
    private static int failures;

    public static void main(String[] args) throws Exception {
        File tmp = Files.createTempDirectory("ipainfo").toFile();
        try {
            runnable(tmp);
            encrypted(tmp);
            fat(tmp);
            thirtyTwoBit(tmp);
            tooNew(tmp);
            binaryPlist();
            notMachO(tmp);
            versions();
        } finally {
            delete(tmp);
        }
        if (failures > 0) {
            System.err.println(failures + " failure(s)");
            System.exit(1);
        }
        System.out.println("IpaInfoTest: all passed");
    }

    private static void runnable(File tmp) throws IOException {
        File app = bundle(tmp, "Runnable", xml("com.example.runnable", "Runnable", "16.0", true),
                macho(IpaInfo.CPU_ARM64, 0, false, 0x00100000));
        IpaInfo i = IpaInfo.read(app);
        check("runnable verdict", i.verdict() == IpaInfo.Verdict.RUNNABLE, i.verdict() + " " + i.problem);
        check("id", i.id.equals("com.example.runnable"), i.id);
        check("name", i.name.equals("Runnable"), i.name);
        check("minimumOS", i.minimumOS.equals("16.0"), i.minimumOS);
        check("arch", i.archs().equals("arm64"), i.archs());
        check("build version min", "16.0".equals(i.slices.get(0).minOS), i.slices.get(0).minOS);
        check("iPhone family", !i.iPadOnly(), "");
    }

    private static void encrypted(File tmp) throws IOException {
        File app = bundle(tmp, "Store", xml("com.example.store", "Store", "17.0", true),
                macho(IpaInfo.CPU_ARM64, 0, true, 0x00110000));
        IpaInfo i = IpaInfo.read(app);
        check("encrypted verdict", i.verdict() == IpaInfo.Verdict.ENCRYPTED, i.verdict().toString());
        check("encrypted arch", i.archs().equals("arm64 (encrypted)"), i.archs());
    }

    private static void fat(File tmp) throws IOException {
        byte[] v7 = macho(IpaInfo.CPU_ARM, 9, false, 0), a64e = macho(IpaInfo.CPU_ARM64, 2, false, 0x00100000);
        int off1 = 0x1000, off2 = 0x2000;
        ByteBuffer b = ByteBuffer.allocate(off2 + a64e.length).order(ByteOrder.BIG_ENDIAN);
        b.putInt(0xCAFEBABE).putInt(2);
        b.putInt(IpaInfo.CPU_ARM).putInt(9).putInt(off1).putInt(v7.length).putInt(12);
        b.putInt(IpaInfo.CPU_ARM64).putInt(2).putInt(off2).putInt(a64e.length).putInt(12);
        b.position(off1);
        b.put(v7);
        b.position(off2);
        b.put(a64e);
        File app = bundle(tmp, "Fat", xml("com.example.fat", "Fat", "16.4", true), b.array());
        IpaInfo i = IpaInfo.read(app);
        check("fat verdict", i.verdict() == IpaInfo.Verdict.RUNNABLE, i.verdict() + " " + i.problem);
        check("fat archs", i.archs().equals("armv7, arm64e"), i.archs());
    }

    private static void thirtyTwoBit(File tmp) throws IOException {
        File app = bundle(tmp, "Old", xml("com.example.old", "Old", "6.0", true), macho(IpaInfo.CPU_ARM, 9, false, 0));
        IpaInfo i = IpaInfo.read(app);
        check("32-bit verdict", i.verdict() == IpaInfo.Verdict.NO_ARM64, i.verdict().toString());
    }

    private static void tooNew(File tmp) throws IOException {
        File app = bundle(tmp, "Future", xml("com.example.future", "Future", "28.0", false), macho(IpaInfo.CPU_ARM64, 0, false, 0));
        IpaInfo i = IpaInfo.read(app);
        check("too new verdict", i.verdict() == IpaInfo.Verdict.TOO_NEW, i.verdict().toString());
        check("iPad only", i.iPadOnly(), "");
    }

    private static void notMachO(File tmp) throws IOException {
        File app = bundle(tmp, "Text", xml("com.example.text", "Text", "16.0", true), "#!/bin/sh\n".getBytes(StandardCharsets.UTF_8));
        IpaInfo i = IpaInfo.read(app);
        check("not Mach-O is invalid", i.verdict() == IpaInfo.Verdict.INVALID && i.problem != null, String.valueOf(i.problem));
    }

    /** A binary plist made by hand: {"CFBundleIdentifier": "com.example.bin", "UIDeviceFamily": [1, 2]}. */
    private static void binaryPlist() throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write("bplist00".getBytes(StandardCharsets.US_ASCII));
        int[] offsets = new int[6];
        // 0: dict with 2 entries: keys 1, 2; values 3, 4
        offsets[0] = o.size();
        o.write(new byte[] {(byte) 0xD2, 1, 2, 3, 4});
        offsets[1] = o.size();
        ascii(o, "CFBundleIdentifier");
        offsets[2] = o.size();
        ascii(o, "UIDeviceFamily");
        offsets[3] = o.size();
        ascii(o, "com.example.bin");
        offsets[4] = o.size();
        o.write(new byte[] {(byte) 0xA2, 5, 5});  // [1, 1] by one shared object
        offsets[5] = o.size();
        o.write(new byte[] {0x10, 1});
        int table = o.size();
        for (int off : offsets) o.write(off);
        byte[] trailer = new byte[32];
        ByteBuffer t = ByteBuffer.wrap(trailer).order(ByteOrder.BIG_ENDIAN);
        t.put(6, (byte) 1).put(7, (byte) 1).putLong(8, offsets.length).putLong(16, 0).putLong(24, table);
        o.write(trailer);
        Object root = IpaInfo.Plist.parse(o.toByteArray());
        check("bplist dict", root instanceof Map, String.valueOf(root));
        Map<?, ?> m = (Map<?, ?>) root;
        check("bplist string", "com.example.bin".equals(m.get("CFBundleIdentifier")), String.valueOf(m.get("CFBundleIdentifier")));
        Object fam = m.get("UIDeviceFamily");
        check("bplist array", fam instanceof List && ((List<?>) fam).size() == 2 && Long.valueOf(1).equals(((List<?>) fam).get(0)),
                String.valueOf(fam));
    }

    private static void versions() {
        check("16.0 < 27.2.1", IpaInfo.compareVersions("16.0", "27.2.1") < 0, "");
        check("27.2.1 == 27.2.1", IpaInfo.compareVersions("27.2.1", "27.2.1") == 0, "");
        check("27.2 == 27.2.0", IpaInfo.compareVersions("27.2", "27.2.0") == 0, "");
        check("27.3 > 27.2.1", IpaInfo.compareVersions("27.3", "27.2.1") > 0, "");
    }

    // ---- making bundles ----

    private static void ascii(ByteArrayOutputStream o, String s) {
        if (s.length() < 15) {
            o.write(0x50 | s.length());
        } else {  // the length as an integer object of its own
            o.write(0x5F);
            o.write(0x10);
            o.write(s.length());
        }
        byte[] b = s.getBytes(StandardCharsets.US_ASCII);
        o.write(b, 0, b.length);
    }

    private static String xml(String id, String name, String min, boolean iphone) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                + "<plist version=\"1.0\"><dict>"
                + "<key>CFBundleIdentifier</key><string>" + id + "</string>"
                + "<key>CFBundleName</key><string>" + name + "</string>"
                + "<key>CFBundleExecutable</key><string>" + name + "</string>"
                + "<key>CFBundleShortVersionString</key><string>1.2</string>"
                + "<key>CFBundleVersion</key><string>7</string>"
                + "<key>MinimumOSVersion</key><string>" + min + "</string>"
                + "<key>UIDeviceFamily</key><array>" + (iphone ? "<integer>1</integer>" : "") + "<integer>2</integer></array>"
                + "</dict></plist>\n";
    }

    /** A thin Mach-O header with LC_ENCRYPTION_INFO(_64) and, if minos != 0, LC_BUILD_VERSION. */
    private static byte[] macho(int cputype, int subtype, boolean encrypted, int minos) {
        boolean is64 = (cputype & 0x01000000) != 0;
        int header = is64 ? 32 : 28;
        int enc = is64 ? 24 : 20, build = 24;
        int sizeofcmds = enc + (minos != 0 ? build : 0);
        ByteBuffer b = ByteBuffer.allocate(header + sizeofcmds + 64).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(is64 ? 0xFEEDFACF : 0xFEEDFACE).putInt(cputype).putInt(subtype).putInt(2)
                .putInt(minos != 0 ? 2 : 1).putInt(sizeofcmds).putInt(0);
        if (is64) b.putInt(0);
        b.putInt(is64 ? 0x2C : 0x21).putInt(enc).putInt(0x4000).putInt(0x1000).putInt(encrypted ? 1 : 0);
        if (is64) b.putInt(0);
        if (minos != 0) b.putInt(0x32).putInt(build).putInt(2).putInt(minos).putInt(minos).putInt(0);
        return b.array();
    }

    private static File bundle(File tmp, String name, String plist, byte[] exe) throws IOException {
        File app = new File(tmp, name + ".app");
        app.mkdirs();
        Files.write(new File(app, "Info.plist").toPath(), plist.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(app, name).toPath(), exe);
        return app;
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) return;
        failures++;
        System.err.println("FAIL " + what + ": " + detail);
    }

    private static void delete(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) delete(k);
        f.delete();
    }
}
