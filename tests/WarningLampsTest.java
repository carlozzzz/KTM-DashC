package it.antoniogiudice.ktm690dash;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

final class WarningLampsTest {
    public static void main(String[] args) throws Exception {
        run(WarningLamps.DEFAULTS, true, false);
        run(WarningLamps.SIDESTAND, false, true);
        run(0, false, false);
        System.out.println("PASS: optional lamps gate actual adapter commands");
    }

    private static void run(int mask, boolean engine, boolean stand) throws Exception {
        Deque<Integer> rx = new ArrayDeque<>();
        List<String> sent = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        InputStream input = new InputStream() {
            public int available() { return rx.size(); }
            public int read() { return rx.isEmpty() ? -1 : rx.remove(); }
        };
        OutputStream output = new OutputStream() {
            boolean standFilter;
            public void write(int b) {
                if (b != 13 && !(b == 32 && text.length() == 0)) { text.append((char)b); return; }
                String cmd = b == 32 ? " " : text.toString();
                text.setLength(0);
                sent.add(cmd);
                if (cmd.startsWith("ATCRA")) standFilter = cmd.equals("ATCRA540");
                String response;
                switch (cmd) {
                    case "0100": response = "41 00 FC 3E F0 11"; break;
                    case "ATDPN": response = "A6"; break;
                    case "ATMA": response = standFilter ? "540 02 00 00 00 00 00 00 00" : "129 20 00 00 00 00 00 00 00"; break;
                    case "010C": response = "41 0C 0B B8"; break;
                    case "010D": response = "41 0D 00"; break;
                    case "0105": response = "41 05 41"; break;
                    case "0142": response = "41 42 2E 7C"; break;
                    case "0111": response = "41 11 1E"; break;
                    case "010F": response = "41 0F 44"; break;
                    case "0101": response = "41 01 00 04 68 00"; break;
                    default: response = "OK";
                }
                response += cmd.equals("ATMA") ? "\r" : "\r>";
                for (byte c : response.getBytes(StandardCharsets.US_ASCII)) rx.add(c & 255);
            }
        };
        try {
            new ObdSession(input, output, new ObdSession.Listener() {
                int speed;
                public void reading(Metric metric, Double value, String source) {
                    if (metric == Metric.SIDESTAND && !Double.valueOf(1).equals(value))
                        throw new AssertionError("Unexpected stand state: " + value);
                    if (metric == Metric.SPEED && ++speed == 9) throw new Done();
                }
                public void status(String label) {}
            }, new ObdTrace(), new AtomicBoolean(true), () -> mask).run();
            throw new AssertionError("Unexpected session end");
        } catch (Done ok) {}
        if (sent.contains("0101") != engine || sent.contains("ATCRA540") != stand
                || !sent.contains("ATCRA129") || sent.contains("012F"))
            throw new AssertionError("Unexpected requests: " + sent);
    }
    private static final class Done extends RuntimeException {}
}
