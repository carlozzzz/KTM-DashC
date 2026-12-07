package it.antoniogiudice.ktm690dash;

import java.util.Locale;
import java.util.regex.Pattern;

final class LampFrame {
    private static final Pattern FRAME = Pattern.compile("129[0-9A-F]{16}");
    private final int[] data;
    private LampFrame(int[] data) { this.data = data; }

    static LampFrame parse(String line) {
        String compact = line.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (!FRAME.matcher(compact).matches()) return null;
        int[] data = new int[8];
        for (int i = 0; i < data.length; i++) {
            int start = 3 + 2 * i;
            data[i] = Integer.parseInt(compact.substring(start, start + 2), 16);
        }
        return new LampFrame(data);
    }

    boolean on(int byteIndex, int bit) { return (data[byteIndex] & (1 << bit)) != 0; }
    String raw() {
        StringBuilder out = new StringBuilder("129");
        for (int value : data) out.append(String.format(Locale.ROOT, " %02X", value));
        return out.toString();
    }
}
