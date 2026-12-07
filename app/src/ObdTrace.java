package it.antoniogiudice.ktm690dash;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class ObdTrace {
    private static final long LIMIT = 32L * 1024 * 1024;
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();
    private final StringBuilder pending = new StringBuilder(512);
    private BufferedWriter out;
    private File path;
    private long size, rxAt;
    private String failure;

    synchronized File start(File folder) throws IOException {
        if (out != null) return path;
        if (folder == null || (!folder.isDirectory() && !folder.mkdirs())) {
            throw new IOException("Cartella OBD non disponibile");
        }
        if (folder.getUsableSpace() < LIMIT + 16 * 1024 * 1024L) {
            throw new IOException("Spazio insufficiente per il registro OBD");
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
        path = File.createTempFile("OBD-" + stamp + "-", ".txt", folder);
        out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(path),
                StandardCharsets.US_ASCII));
        failure = null;
        pending.setLength(0);
        size = 0;
        write(System.currentTimeMillis() + " START DashOS-OBD-v1 (TX/RX hexadecimal)");
        out.flush();
        return path;
    }

    synchronized void rx(int ch) {
        if (out == null) return;
        if (pending.length() == 0) rxAt = System.currentTimeMillis();
        appendByte(pending, ch);
        if (ch == '>' || pending.length() >= 512) boundary();
    }

    synchronized void tx(byte[] sent) {
        if (out == null) return;
        boundary();
        if (out == null) return;
        StringBuilder data = new StringBuilder(sent.length * 2);
        for (byte b : sent) appendByte(data, b & 255);
        record("TX " + data);
    }

    synchronized void event(String event) {
        if (out == null) return;
        boundary();
        if (out != null) record(event);
    }

    synchronized void boundary() {
        if (out == null || pending.length() == 0) return;
        String line = rxAt + " RX " + pending;
        pending.setLength(0);
        try {
            write(line);
            if (out != null) out.flush();
        } catch (IOException error) {
            fail(error.getMessage());
        }
    }

    synchronized void stop() {
        if (out == null) return;
        event("STOP");
        close();
    }

    synchronized boolean active() { return out != null; }
    synchronized File path() { return path; }
    synchronized String failure() { return failure; }

    private void record(String event) {
        try {
            write(System.currentTimeMillis() + " " + event);
            if (out != null) out.flush();
        } catch (IOException error) {
            fail(error.getMessage());
        }
    }

    private void write(String line) throws IOException {
        if (size + line.length() + 1 > LIMIT - 128) {
            out.write(System.currentTimeMillis() + " STOP LIMIT\n");
            fail("Limite di 32 MB raggiunto");
            return;
        }
        out.write(line);
        out.write('\n');
        size += line.length() + 1;
    }

    private void fail(String message) {
        failure = message == null ? "Errore di scrittura" : message;
        close();
    }

    private void close() {
        BufferedWriter previous = out;
        out = null;
        if (previous != null) {
            try { previous.close(); }
            catch (IOException error) { if (failure == null) failure = "Errore di chiusura del file"; }
        }
    }

    private static void appendByte(StringBuilder dest, int value) {
        dest.append(HEX[(value >> 4) & 15]).append(HEX[value & 15]);
    }
}
