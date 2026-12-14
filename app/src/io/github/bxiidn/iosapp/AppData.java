// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import android.system.ErrnoException;
import android.system.Os;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backs up and restores an iPhone app's data: its data container (Documents, Library, tmp
 * and whatever else the app keeps there) as one ZIP file. iOS's owner, group and mode of each
 * file live in the host file's user.* extended attributes (ikernel, kernel/bsd_fs.cpp); the
 * archive keeps them in META-INF/ios-app-xattrs.txt and a restore puts them back, so the
 * restored files belong to the app as before. containermanagerd's own record of the container
 * (.com.apple.mobile_container_manager.metadata.plist) is neither saved nor replaced.
 *
 * Restoring needs iOS stopped (the app must not write while its files are replaced):
 * LauncherActivity stops it first.
 */
final class AppData {
    static final String MANIFEST = "META-INF/ios-app-backup.properties";
    static final String XATTRS = "META-INF/ios-app-xattrs.txt";
    static final String LINKS = "META-INF/ios-app-links.txt";
    private static final String CONTAINER_RECORD = ".com.apple.mobile_container_manager.metadata.plist";

    private AppData() {}

    /** The app's data container on the host, or null if iOS has not said where it is. */
    static File dir(android.content.Context c, IosApps.App a) {
        File d = IosApps.host(c, a.dataPath);
        return d != null && d.isDirectory() && d.getPath().contains("/Containers/Data/Application/") ? d : null;
    }

    static void backup(File dir, IosApps.App app, OutputStream sink) throws IOException {
        StringBuilder xattrs = new StringBuilder(), links = new StringBuilder();
        try (ZipOutputStream zip = new ZipOutputStream(sink)) {
            Properties p = new Properties();
            p.setProperty("format", "1");
            p.setProperty("bundleId", app.id);
            p.setProperty("name", app.label());
            p.setProperty("version", app.version);
            p.setProperty("build", app.build);
            p.setProperty("created", String.valueOf(System.currentTimeMillis()));
            zip.putNextEntry(new ZipEntry(MANIFEST));
            p.store(zip, "iOS App data backup");
            zip.closeEntry();
            xattrsOf(dir, "", xattrs);
            walk(dir, "", zip, xattrs, links);
            zip.putNextEntry(new ZipEntry(XATTRS));
            zip.write(xattrs.toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry(LINKS));
            zip.write(links.toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    private static void walk(File dir, String rel, ZipOutputStream zip, StringBuilder xattrs, StringBuilder links) throws IOException {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        byte[] buf = new byte[1 << 16];
        for (File f : kids) {
            String name = rel.isEmpty() ? f.getName() : rel + "/" + f.getName();
            if (rel.isEmpty() && f.getName().equals(CONTAINER_RECORD)) continue;
            if (Files.isSymbolicLink(f.toPath())) {
                links.append(escape(name)).append('\t').append(escape(Files.readSymbolicLink(f.toPath()).toString())).append('\n');
                continue;
            }
            xattrsOf(f, name, xattrs);
            if (f.isDirectory()) {
                zip.putNextEntry(new ZipEntry("data/" + name + "/"));
                zip.closeEntry();
                walk(f, name, zip, xattrs, links);
            } else if (f.isFile()) {
                ZipEntry e = new ZipEntry("data/" + name);
                e.setTime(f.lastModified());
                zip.putNextEntry(e);
                try (InputStream in = new FileInputStream(f)) {
                    for (int n; (n = in.read(buf)) > 0; ) zip.write(buf, 0, n);
                }
                zip.closeEntry();
            }
        }
    }

    private static void xattrsOf(File f, String rel, StringBuilder out) {
        try {
            for (String name : Os.listxattr(f.getPath())) {
                if (!name.startsWith("user.")) continue;
                byte[] v = Os.getxattr(f.getPath(), name);
                out.append(escape(rel)).append('\t').append(name).append('\t')
                        .append(Base64.getEncoder().encodeToString(v)).append('\n');
            }
        } catch (ErrnoException e) {
            // none, or not readable: the file restores with ikernel's defaults
        }
    }

    /** What the backup says it is (its manifest), or null if it is not one of ours. */
    static Properties manifest(InputStream in) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (!e.getName().equals(MANIFEST)) continue;
                Properties p = new Properties();
                p.load(zip);
                return p;
            }
        }
        return null;
    }

    /**
     * Replaces the container's contents with the backup's (iOS stopped). The container's own
     * record stays. Entries outside data/ other than ours, and paths leaving the container, are
     * refused.
     */
    static void restore(File dir, InputStream in) throws IOException {
        String root = dir.getCanonicalPath() + File.separator;
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) if (!f.getName().equals(CONTAINER_RECORD)) delete(f);
        Map<String, String> xattrText = new HashMap<>();
        String links = "";
        byte[] buf = new byte[1 << 16];
        try (ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                String name = e.getName();
                if (name.equals(XATTRS) || name.equals(LINKS)) {
                    String text = readAll(zip);
                    if (name.equals(XATTRS)) xattrText.put("x", text);
                    else links = text;
                    continue;
                }
                if (!name.startsWith("data/") || name.equals("data/")) continue;
                File f = inside(dir, root, name.substring(5));
                if (f.getName().equals(CONTAINER_RECORD) && f.getParentFile().equals(dir)) continue;
                if (e.isDirectory()) {
                    if (!f.isDirectory() && !f.mkdirs()) throw new IOException("cannot make " + name);
                    continue;
                }
                File parent = f.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("cannot make " + parent);
                try (OutputStream out = new FileOutputStream(f)) {
                    for (int n; (n = zip.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                if (e.getTime() > 0) f.setLastModified(e.getTime());
            }
        }
        for (String line : links.split("\n")) {
            String[] parts = line.split("\t", -1);
            if (parts.length != 2) continue;
            String target = unescape(parts[1]);
            if (target.startsWith("/") || target.contains("..")) continue;  // nothing that points out of the container
            try {
                Os.symlink(target, inside(dir, root, unescape(parts[0])).getPath());
            } catch (ErrnoException ignored) {
            }
        }
        String x = xattrText.get("x");
        if (x != null) {
            for (String line : x.split("\n")) {
                String[] parts = line.split("\t", -1);
                if (parts.length != 3 || !parts[1].startsWith("user.")) continue;
                File f = parts[0].isEmpty() ? dir : inside(dir, root, unescape(parts[0]));
                if (!Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    Os.setxattr(f.getPath(), parts[1], Base64.getDecoder().decode(parts[2]), 0);
                } catch (ErrnoException | IllegalArgumentException ignored) {
                }
            }
        }
    }

    private static File inside(File dir, String root, String rel) throws IOException {
        File f = new File(dir, rel);
        String path = f.getCanonicalPath();
        if (!path.startsWith(root)) throw new IOException("path leaves the container: " + rel);
        return f;
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new NonClosing(in), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) b.append(l).append('\n');
        }
        return b.toString();
    }

    /** Keeps the ZIP stream open when a reader over one entry is closed. */
    private static final class NonClosing extends java.io.FilterInputStream {
        NonClosing(InputStream in) {
            super(in);
        }

        @Override
        public void close() {}
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n);
            } else {
                b.append(ch);
            }
        }
        return b.toString();
    }

    static long size(File f) {
        if (Files.isSymbolicLink(f.toPath())) return 0;
        if (f.isFile()) return f.length();
        long total = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) total += size(k);
        return total;
    }

    private static void delete(File f) throws IOException {
        if (f.isDirectory() && !Files.isSymbolicLink(f.toPath())) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) delete(k);
        }
        if (!f.delete() && f.exists()) throw new IOException("cannot remove " + f);
    }
}
