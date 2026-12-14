// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.bxiidn.iosapp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Keeps credentials out of the diagnostic logs (LogShare): every line written into the
 * archive passes here first. Values named like secrets (password, token, secret, cookie,
 * session, authorization, API keys, Apple's auth headers, DSID, Apple ID), bearer tokens,
 * JSON web tokens and e-mail addresses are replaced by [REDACTED]. Plain Java: tests/host
 * RedactTest runs it on a computer.
 */
final class Redact {
    private static final Pattern NAMED = Pattern.compile(
            "(?i)\\b((?:pass(?:word|wd)?|pwd|token|access[_-]?token|refresh[_-]?token|secret|client[_-]?secret"
            + "|authorization|cookie|set-cookie|session(?:[_-]?id)?|api[_-]?key|x-apple-[a-z0-9-]+|dsid|apple[_-]?id"
            + "|mme[_-]?auth[_-]?token|gs[_-]?token|anisette[a-z0-9_-]*)\"?\\s*[:=]\\s*)((?i:bearer|basic)\\s+[^\\s,;]+|\"[^\"]*\"|'[^']*'|[^\\s,;]+)");
    private static final Pattern BEARER = Pattern.compile("(?i)\\b(bearer|basic)\\s+[A-Za-z0-9._~+/=-]{8,}");
    private static final Pattern JWT = Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]*");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");

    private Redact() {}

    static String line(String s) {
        if (s.isEmpty()) return s;
        s = NAMED.matcher(s).replaceAll("$1[REDACTED]");
        s = BEARER.matcher(s).replaceAll("$1 [REDACTED]");
        s = JWT.matcher(s).replaceAll("[REDACTED]");
        return EMAIL.matcher(s).replaceAll("[REDACTED-EMAIL]");
    }

    /** A ZIP stream whose entries' text goes through line() line by line. */
    static final class Zip extends ZipOutputStream {
        private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

        Zip(OutputStream out) {
            super(out);
        }

        @Override
        public synchronized void write(byte[] b, int off, int len) throws IOException {
            for (int i = off; i < off + len; i++) {
                pending.write(b[i]);
                if (b[i] == '\n' || pending.size() >= 1 << 16) flushLine();
            }
        }

        private void flushLine() throws IOException {
            if (pending.size() == 0) return;
            byte[] clean = line(new String(pending.toByteArray(), StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            pending.reset();
            super.write(clean, 0, clean.length);
        }

        @Override
        public void putNextEntry(ZipEntry e) throws IOException {
            flushLine();
            super.putNextEntry(e);
        }

        @Override
        public void closeEntry() throws IOException {
            flushLine();
            super.closeEntry();
        }

        @Override
        public void finish() throws IOException {
            flushLine();
            super.finish();
        }
    }
}
