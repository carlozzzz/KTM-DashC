package it.antoniogiudice.ktm690dash;

import java.util.regex.Pattern;

final class Can540Frame {
    private static final Pattern FRAME = Pattern.compile("540(?:[\\t ]*[0-9A-Fa-f]{2}){8}");
    private final int switches;

    private Can540Frame(int switches) { this.switches = switches; }

    static Can540Frame parse(String line) {
        if (!FRAME.matcher(line).matches()) return null;
        String bytes = line.replace(" ", "").replace("\t", "");
        if (!bytes.startsWith("54002")) return null;
        return new Can540Frame(Integer.parseInt(bytes.substring(11, 13), 16));
    }

    Boolean standDown() {
        if ((switches & 0x80) != 0) return null;
        return (switches & 0x01) == 0;
    }
}
