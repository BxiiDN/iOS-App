// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Redact: what the diagnostic logs must not carry, and what they keep. */
public final class RedactTest {
    private static int failures;

    public static void main(String[] args) throws Exception {
        gone("password=hunter2", "hunter2");
        gone("X-Apple-GS-Token: AbCdEf0123456789", "AbCdEf0123456789");
        gone("\"token\": \"s3cr3t-value\"", "s3cr3t-value");
        gone("Authorization: Bearer abcdefghijklmnop", "abcdefghijklmnop");
        gone("cookie=sessionid=xyz123; path=/", "xyz123");
        gone("signed in as someone@example.com", "someone@example.com");
        gone("jwt eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcdefghij", "eyJhbGciOiJIUzI1NiJ9");
        gone("dsid=123456789", "123456789");
        kept("SpringBoard[42]: the Home Screen is up");
        kept("0x18053efd8 libsystem_kernel.dylib + 1234");
        kept("com.example.app installation installed");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Redact.Zip zip = new Redact.Zip(bytes)) {
            zip.putNextEntry(new ZipEntry("log.txt"));
            zip.write("line one\npassword=abc".getBytes(StandardCharsets.UTF_8));
            zip.write('\n');
            zip.write("last line without newline token=zzz".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            in.getNextEntry();
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            byte[] buf = new byte[256];
            for (int n; (n = in.read(buf)) > 0; ) text.write(buf, 0, n);
            String s = new String(text.toByteArray(), StandardCharsets.UTF_8);
            check("zip keeps lines", s.startsWith("line one\n") && s.contains("last line without newline"), s);
            check("zip redacts", !s.contains("abc") && !s.contains("zzz"), s);
        }
        if (failures > 0) {
            System.err.println(failures + " failure(s)");
            System.exit(1);
        }
        System.out.println("RedactTest: all passed");
    }

    private static void gone(String in, String secret) {
        String out = Redact.line(in);
        check("redacts " + in, !out.contains(secret), out);
    }

    private static void kept(String in) {
        check("keeps " + in, Redact.line(in).equals(in), Redact.line(in));
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) return;
        failures++;
        System.err.println("FAIL " + what + ": " + detail);
    }
}
