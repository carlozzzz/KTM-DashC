package it.antoniogiudice.ktm690dash;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class ObdTraceTest {
    private static void has(List<String> lines, int i, String suffix) {
        if (lines.size() <= i || !lines.get(i).endsWith(suffix)) {
            throw new AssertionError("Wrong trace line " + i + ": " + lines);
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("dashos-obd-test-");
        ObdTrace trace = new ObdTrace();
        File file = null;
        try {
            file = trace.start(dir.toFile());
            if (!trace.active() || !file.equals(trace.start(dir.toFile()))) throw new AssertionError();
            trace.tx("010C\r".getBytes(StandardCharsets.US_ASCII));
            for (byte b : "41 0C 0F A0\r>".getBytes(StandardCharsets.US_ASCII)) trace.rx(b & 255);
            trace.rx('A');
            trace.event("SYNTHETIC_TEST");
            trace.stop();
            trace.event("MUST_NOT_BE_RECORDED");
            if (trace.active() || trace.failure() != null) throw new AssertionError();
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.US_ASCII);
            has(lines, 0, " START DashOS-OBD-v1 (TX/RX hexadecimal)");
            has(lines, 1, " TX 303130430D");
            has(lines, 2, " RX 34312030432030462041300D3E");
            has(lines, 3, " RX 41");
            has(lines, 4, " SYNTHETIC_TEST");
            has(lines, 5, " STOP");
            if (lines.size() != 6) throw new AssertionError(lines);
            System.out.println("PASS: synthetic trace capture, boundaries, and stop");
        } finally {
            trace.stop();
            if (file != null) Files.deleteIfExists(file.toPath());
            Files.deleteIfExists(dir);
        }
    }
}