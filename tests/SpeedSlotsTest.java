package it.antoniogiudice.ktm690dash;

public final class SpeedSlotsTest {
    public static void main(String[] args) {
        check("0", "000", 1);
        check("5", "005", 1);
        check("9", "009", 1);
        check("10", "010", 2);
        check("99", "099", 2);
        check("100", "100", 3);
        check("108", "108", 3);
        if (SpeedSlots.parse("-") != -1) throw new AssertionError("Missing data cannot show as zero");
        System.out.println("PASS: fixed speed slots, muted leading zeros, no false zero for missing data");
    }

    private static void check(String raw, String expected, int active) {
        int value = SpeedSlots.parse(raw);
        for (int i = 0; i < 3; i++) {
            if (SpeedSlots.digit(value, i) != expected.charAt(i) - '0'
                    || SpeedSlots.active(value, i) != (i >= 3 - active))
                throw new AssertionError(raw);
        }
    }
}
