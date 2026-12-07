package it.antoniogiudice.ktm690dash;

public final class LampFrameTest {
    public static void main(String[] args) {
        LampFrame pressed = LampFrame.parse("129 08 00 00 00 00 00 00 A8");
        LampFrame released = LampFrame.parse("12900000000000000a8");
        if (pressed == null || released == null || !pressed.on(0, 3) || released.on(0, 3)
                || pressed.on(0, 0) || pressed.on(0, 4)
                || !pressed.on(7, 7) || !pressed.on(7, 5) || !pressed.on(7, 3)
                || LampFrame.parse("129 08") != null || LampFrame.parse("99908000000000000A8") != null)
            throw new AssertionError("Invalid bit selection or frame validation");
        if (!"129 08 00 00 00 00 00 00 A8".equals(pressed.raw())
                || !"129 00 00 00 00 00 00 00 A8".equals(released.raw()))
            throw new AssertionError("The parser did not preserve payload bytes");
        System.out.println("PASS: synthetic CAN frame round-trip, input validation and bit selection");
    }
}
