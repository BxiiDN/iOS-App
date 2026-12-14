// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * What an app bundle is, read on the Android side before it goes into iOS (Installer): its
 * Info.plist (binary or XML) and its main executable's Mach-O headers. From them: the name,
 * bundle identifier and versions, the minimum iOS, the device families, the executable's
 * architectures, and whether the App Store encrypted it (FairPlay: LC_ENCRYPTION_INFO with a
 * non-zero cryptid). Nothing is decrypted or changed: an encrypted app is reported and refused.
 *
 * The runtime is iOS 27.2.1 for iPhone14,7 (arm64): an app runs only with an arm64 slice, no
 * encryption, and a minimum iOS no newer than 27.2.1. Plain Java (no Android classes), so the
 * host tests (tests/host/IpaInfoTest.java) run it on a computer.
 */
final class IpaInfo {
    /** The iOS the runtime runs (Device.PHONE). */
    static final String RUNTIME_IOS = "27.2.1";

    static final int CPU_ARM = 12, CPU_ARM64 = 0x0100000C, CPU_X86_64 = 0x01000007;
    private static final int MH_MAGIC = 0xFEEDFACE, MH_MAGIC_64 = 0xFEEDFACF;
    private static final int FAT_MAGIC = 0xCAFEBABE, FAT_MAGIC_64 = 0xCAFEBABF;
    private static final int LC_ENCRYPTION_INFO = 0x21, LC_ENCRYPTION_INFO_64 = 0x2C;
    private static final int LC_VERSION_MIN_IPHONEOS = 0x25, LC_BUILD_VERSION = 0x32;

    /** One architecture slice of the executable. */
    static final class Slice {
        final String arch;
        final boolean encrypted;
        final String minOS;  // from LC_BUILD_VERSION / LC_VERSION_MIN_IPHONEOS, or null

        Slice(String arch, boolean encrypted, String minOS) {
            this.arch = arch;
            this.encrypted = encrypted;
            this.minOS = minOS;
        }
    }

    enum Verdict {
        /** arm64, not encrypted, minimum iOS this runtime has. */
        RUNNABLE,
        /** The App Store encrypted it (FairPlay); only a decrypted IPA the user may run works. */
        ENCRYPTED,
        /** No arm64 code: a 32-bit app, which iOS 11 and later do not run. */
        NO_ARM64,
        /** It asks for an iOS newer than the runtime's. */
        TOO_NEW,
        /** No Info.plist, identifier or executable. */
        INVALID
    }

    String name = "", id = "", version = "", build = "", minimumOS = "", executable = "";
    final List<Integer> families = new ArrayList<>();
    final List<Slice> slices = new ArrayList<>();
    String problem;  // why it is INVALID

    // ---- reading a bundle ----

    /** Reads the .app directory `app`. */
    static IpaInfo read(File app) {
        IpaInfo info = new IpaInfo();
        File plist = new File(app, "Info.plist");
        Map<String, Object> dict;
        try {
            Object root = Plist.parse(Files.readAllBytes(plist.toPath()));
            if (!(root instanceof Map)) throw new IOException("not a dictionary");
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) root;
            dict = m;
        } catch (IOException | RuntimeException e) {
            info.problem = "Info.plist cannot be read (" + e.getMessage() + ")";
            return info;
        }
        info.id = str(dict.get("CFBundleIdentifier"));
        info.name = first(str(dict.get("CFBundleDisplayName")), str(dict.get("CFBundleName")), app.getName().replaceAll("\\.app$", ""));
        info.version = str(dict.get("CFBundleShortVersionString"));
        info.build = str(dict.get("CFBundleVersion"));
        info.minimumOS = str(dict.get("MinimumOSVersion"));
        info.executable = str(dict.get("CFBundleExecutable"));
        Object fam = dict.get("UIDeviceFamily");
        if (fam instanceof List) for (Object o : (List<?>) fam) if (o instanceof Long) info.families.add(((Long) o).intValue());
        if (fam instanceof Long) info.families.add(((Long) fam).intValue());
        if (info.id.isEmpty() || info.executable.isEmpty() || info.executable.contains("/")) {
            info.problem = "Info.plist has no bundle identifier or executable";
            return info;
        }
        File exe = new File(app, info.executable);
        try {
            readMachO(exe, info.slices);
        } catch (IOException e) {
            info.problem = "the executable " + info.executable + " cannot be read (" + e.getMessage() + ")";
        }
        return info;
    }

    private static String str(Object o) {
        return o instanceof String ? ((String) o).trim() : "";
    }

    private static String first(String... s) {
        for (String x : s) if (x != null && !x.isEmpty()) return x;
        return "";
    }

    // ---- the verdict ----

    Verdict verdict() {
        if (problem != null || slices.isEmpty()) return Verdict.INVALID;
        boolean arm64 = false, clear = false;
        for (Slice s : slices) {
            if (!s.arch.startsWith("arm64")) continue;
            arm64 = true;
            if (!s.encrypted) clear = true;
        }
        if (!arm64) return Verdict.NO_ARM64;
        if (!clear) return Verdict.ENCRYPTED;
        if (!minimumOS.isEmpty() && compareVersions(minimumOS, RUNTIME_IOS) > 0) return Verdict.TOO_NEW;
        return Verdict.RUNNABLE;
    }

    /** iPad-only (UIDeviceFamily without 1): the runtime is an iPhone. */
    boolean iPadOnly() {
        return !families.isEmpty() && !families.contains(1);
    }

    String archs() {
        StringBuilder b = new StringBuilder();
        for (Slice s : slices) {
            if (b.length() > 0) b.append(", ");
            b.append(s.arch);
            if (s.encrypted) b.append(" (encrypted)");
        }
        return b.toString();
    }

    /** -1, 0, 1 as a is older, the same, newer than b ("16.0" against "27.2.1"). */
    static int compareVersions(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9].*$", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---- Mach-O ----

    static void readMachO(File f, List<Slice> out) throws IOException {
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            if (r.length() < 8) throw new IOException("too short");
            int magicBE = r.readInt();
            if (magicBE == FAT_MAGIC || magicBE == FAT_MAGIC_64) {
                boolean wide = magicBE == FAT_MAGIC_64;
                int n = r.readInt();
                if (n <= 0 || n > 32) throw new IOException("bad fat header");
                long[][] archs = new long[n][2];
                for (int i = 0; i < n; i++) {
                    r.seek(8 + (long) i * (wide ? 32 : 20));
                    r.readInt();  // cputype (the slice's own header says it again)
                    r.readInt();  // cpusubtype
                    archs[i][0] = wide ? r.readLong() : r.readInt() & 0xFFFFFFFFL;
                    archs[i][1] = wide ? r.readLong() : r.readInt() & 0xFFFFFFFFL;
                }
                for (long[] a : archs) out.add(slice(r, a[0], a[1]));
            } else {
                out.add(slice(r, 0, r.length()));
            }
        }
    }

    private static int le32(RandomAccessFile r) throws IOException {
        int b = r.readInt();
        return Integer.reverseBytes(b);
    }

    private static Slice slice(RandomAccessFile r, long at, long size) throws IOException {
        if (at < 0 || at + 28 > r.length()) throw new IOException("slice outside the file");
        r.seek(at);
        int magic = le32(r);
        boolean is64;
        if (magic == MH_MAGIC_64) is64 = true;
        else if (magic == MH_MAGIC) is64 = false;
        else throw new IOException(String.format(Locale.ROOT, "not a Mach-O (magic %08x)", magic));
        int cputype = le32(r), subtype = le32(r);
        le32(r);  // filetype
        int ncmds = le32(r), sizeofcmds = le32(r);
        long cmd = at + (is64 ? 32 : 28), end = cmd + (sizeofcmds & 0xFFFFFFFFL);
        if (end > r.length() || ncmds < 0 || ncmds > 4096) throw new IOException("load commands outside the file");
        boolean encrypted = false;
        String minOS = null;
        for (int i = 0; i < ncmds && cmd + 8 <= end; i++) {
            r.seek(cmd);
            int c = le32(r), cmdsize = le32(r);
            if (cmdsize < 8 || cmd + cmdsize > end) break;
            if ((c == LC_ENCRYPTION_INFO || c == LC_ENCRYPTION_INFO_64) && cmdsize >= 20) {
                le32(r);  // cryptoff
                le32(r);  // cryptsize
                if (le32(r) != 0) encrypted = true;
            } else if (c == LC_BUILD_VERSION && cmdsize >= 16) {
                le32(r);  // platform
                minOS = version(le32(r));
            } else if (c == LC_VERSION_MIN_IPHONEOS && cmdsize >= 16 && minOS == null) {
                minOS = version(le32(r));
            }
            cmd += cmdsize;
        }
        return new Slice(arch(cputype, subtype), encrypted, minOS);
    }

    /** xxxx.yy.zz in nibbles, as Mach-O keeps versions. */
    private static String version(int v) {
        int major = v >>> 16, minor = (v >>> 8) & 0xFF, patch = v & 0xFF;
        return patch == 0 ? major + "." + minor : major + "." + minor + "." + patch;
    }

    static String arch(int cputype, int subtype) {
        int sub = subtype & 0x00FFFFFF;
        if (cputype == CPU_ARM64) return sub == 2 ? "arm64e" : "arm64";
        if (cputype == CPU_ARM) {
            switch (sub) {
                case 6: return "armv6";
                case 9: return "armv7";
                case 11: return "armv7s";
                case 12: return "armv7k";
                default: return "arm (" + sub + ")";
            }
        }
        if (cputype == CPU_X86_64) return "x86_64";
        return String.format(Locale.ROOT, "cpu 0x%x", cputype);
    }

    // ---- what the launcher keeps (launcher-meta/ID.properties) ----

    /** The facts the launcher shows of an installed app, kept from its install. */
    static final class Saved {
        final Properties p;

        private Saved(Properties p) {
            this.p = p;
        }

        String get(String key) {
            return p.getProperty(key, "");
        }

        static Saved load(File dir, String id) {
            File f = new File(dir, id + ".properties");
            if (!f.isFile()) return null;
            Properties p = new Properties();
            try (InputStream in = new FileInputStream(f)) {
                p.load(in);
                return new Saved(p);
            } catch (IOException e) {
                return null;
            }
        }
    }

    /** Keeps this app's facts for the launcher (launcher-meta/ID.properties). */
    void save(File dir, String sourceName, long size) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no " + dir);
        Properties p = new Properties();
        p.setProperty("id", id);
        p.setProperty("name", name);
        p.setProperty("version", version);
        p.setProperty("build", build);
        p.setProperty("minimumOS", minimumOS);
        p.setProperty("archs", archs());
        p.setProperty("encrypted", String.valueOf(verdict() == Verdict.ENCRYPTED));
        p.setProperty("verdict", verdict().name());
        p.setProperty("iPadOnly", String.valueOf(iPadOnly()));
        p.setProperty("source", sourceName == null ? "" : sourceName);
        p.setProperty("size", String.valueOf(size));
        p.setProperty("installed", String.valueOf(System.currentTimeMillis()));
        File part = new File(dir, id + ".properties.part");
        try (OutputStream out = new FileOutputStream(part)) {
            p.store(out, "iOS App: what the IPA said at install");
        }
        if (!part.renameTo(new File(dir, id + ".properties"))) throw new IOException("cannot save " + id);
    }

    // ---- property lists ----

    /** Property lists, binary ("bplist00") and XML, as Java objects: Map, List, String, Long, Double, Boolean, byte[]. */
    static final class Plist {
        private Plist() {}

        static Object parse(byte[] d) throws IOException {
            if (d.length >= 8 && new String(d, 0, 8, StandardCharsets.US_ASCII).equals("bplist00")) return new Binary(d).root();
            return xml(d);
        }

        private static final class Binary {
            final byte[] d;
            final int offsetSize, refSize;
            final long count, top, table;
            int depth;

            Binary(byte[] d) throws IOException {
                this.d = d;
                if (d.length < 40) throw new IOException("short binary plist");
                int t = d.length - 32;
                offsetSize = d[t + 6] & 0xFF;
                refSize = d[t + 7] & 0xFF;
                count = be(t + 8, 8);
                top = be(t + 16, 8);
                table = be(t + 24, 8);
                if (offsetSize < 1 || offsetSize > 8 || refSize < 1 || refSize > 8 || count <= 0
                        || top >= count || table < 8 || table + count * offsetSize > t)
                    throw new IOException("bad binary plist trailer");
            }

            long be(long at, int n) throws IOException {
                if (at < 0 || at + n > d.length) throw new IOException("binary plist out of bounds");
                long v = 0;
                for (int i = 0; i < n; i++) v = (v << 8) | (d[(int) at + i] & 0xFF);
                return v;
            }

            Object root() throws IOException {
                return object(top);
            }

            Object object(long ref) throws IOException {
                if (ref < 0 || ref >= count) throw new IOException("bad object reference");
                if (++depth > 64) throw new IOException("binary plist too deep");
                try {
                    int at = (int) be(table + ref * offsetSize, offsetSize);
                    int marker = (int) be(at, 1), kind = marker >> 4, info = marker & 0xF;
                    switch (kind) {
                        case 0x0:
                            return info == 0x9 ? Boolean.TRUE : info == 0x8 ? Boolean.FALSE : null;
                        case 0x1: {
                            int n = 1 << info;
                            return n > 8 ? 0L : be(at + 1, n);
                        }
                        case 0x2: {
                            int n = 1 << info;
                            long bits = be(at + 1, n);
                            return n == 4 ? (double) Float.intBitsToFloat((int) bits) : Double.longBitsToDouble(bits);
                        }
                        case 0x3:
                            return Double.longBitsToDouble(be(at + 1, 8));
                        case 0x4: case 0x5: case 0x6: case 0x8: case 0xA: case 0xD: {
                            long[] len = length(at, info);
                            long start = len[1], n = len[0];
                            if (kind == 0x4) return slice(start, n);
                            if (kind == 0x5) return new String(slice(start, n), StandardCharsets.US_ASCII);
                            if (kind == 0x6) return new String(slice(start, n * 2), StandardCharsets.UTF_16BE);
                            if (kind == 0x8) return be(at + 1, info + 1);
                            if (kind == 0xA) {
                                List<Object> list = new ArrayList<>();
                                for (long i = 0; i < n; i++) list.add(object(be(start + i * refSize, refSize)));
                                return list;
                            }
                            Map<String, Object> map = new LinkedHashMap<>();
                            for (long i = 0; i < n; i++) {
                                Object k = object(be(start + i * refSize, refSize));
                                Object v = object(be(start + (n + i) * refSize, refSize));
                                if (k instanceof String) map.put((String) k, v);
                            }
                            return map;
                        }
                        default:
                            return null;
                    }
                } finally {
                    depth--;
                }
            }

            /** {count, first byte of the contents}. */
            long[] length(int at, int info) throws IOException {
                if (info != 0xF) return new long[] {info, at + 1};
                int m = (int) be(at + 1, 1);
                if ((m >> 4) != 0x1) throw new IOException("bad length");
                int n = 1 << (m & 0xF);
                if (n > 8) throw new IOException("bad length");
                return new long[] {be(at + 2, n), at + 2 + n};
            }

            byte[] slice(long at, long n) throws IOException {
                if (n < 0 || at + n > d.length) throw new IOException("binary plist out of bounds");
                byte[] out = new byte[(int) n];
                System.arraycopy(d, (int) at, out, 0, (int) n);
                return out;
            }
        }

        private static Object xml(byte[] d) throws IOException {
            try {
                javax.xml.parsers.DocumentBuilderFactory f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
                f.setExpandEntityReferences(false);
                try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", false); } catch (Exception ignored) { }
                try { f.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (Exception ignored) { }
                try { f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false); } catch (Exception ignored) { }
                javax.xml.parsers.DocumentBuilder b = f.newDocumentBuilder();
                b.setEntityResolver((pub, sys) -> new org.xml.sax.InputSource(new java.io.StringReader("")));
                org.w3c.dom.Element plist = b.parse(new ByteArrayInputStream(d)).getDocumentElement();
                org.w3c.dom.Element first = firstElement(plist);
                if (first == null) throw new IOException("empty plist");
                return value(first);
            } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException e) {
                throw new IOException("not a property list: " + e.getMessage());
            }
        }

        private static org.w3c.dom.Element firstElement(org.w3c.dom.Node n) {
            for (org.w3c.dom.Node c = n.getFirstChild(); c != null; c = c.getNextSibling())
                if (c instanceof org.w3c.dom.Element) return (org.w3c.dom.Element) c;
            return null;
        }

        private static Object value(org.w3c.dom.Element e) throws IOException {
            String tag = e.getTagName(), text = e.getTextContent() == null ? "" : e.getTextContent().trim();
            switch (tag) {
                case "string": case "date": return e.getTextContent();
                case "integer":
                    try { return Long.parseLong(text); } catch (NumberFormatException x) { return 0L; }
                case "real":
                    try { return Double.parseDouble(text); } catch (NumberFormatException x) { return 0.0; }
                case "true": return Boolean.TRUE;
                case "false": return Boolean.FALSE;
                case "data": return java.util.Base64.getMimeDecoder().decode(text);
                case "array": {
                    List<Object> list = new ArrayList<>();
                    for (org.w3c.dom.Node c = e.getFirstChild(); c != null; c = c.getNextSibling())
                        if (c instanceof org.w3c.dom.Element) list.add(value((org.w3c.dom.Element) c));
                    return list;
                }
                case "dict": {
                    Map<String, Object> map = new LinkedHashMap<>();
                    String key = null;
                    for (org.w3c.dom.Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
                        if (!(c instanceof org.w3c.dom.Element)) continue;
                        org.w3c.dom.Element el = (org.w3c.dom.Element) c;
                        if (el.getTagName().equals("key")) key = el.getTextContent();
                        else if (key != null) {
                            map.put(key, value(el));
                            key = null;
                        }
                    }
                    return map;
                }
                default: return null;
            }
        }
    }
}
