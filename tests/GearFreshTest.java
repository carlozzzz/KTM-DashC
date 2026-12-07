package it.antoniogiudice.ktm690dash;
final class GearFreshTest {
  public static void main(String[] args) {
    if (!Telemetry.gearFresh(true, 2106) || !Telemetry.gearFresh(true, 3000)
       || Telemetry.gearFresh(true, 3001) || Telemetry.gearFresh(false, 0)
       || Telemetry.gearFresh(true, -1)) throw new AssertionError("freshness");
    if (Telemetry.gear("129 68 00 00 00 00 00 00 A8") != 6
       || !LampFrame.parse("129 68 00 00 00 00 00 00 A8").on(0,3))
       throw new AssertionError("6th plus clutch");
    System.out.println("PASS: real 2.106 s gap covered; 3 s timeout; disconnect clears; 6th and clutch remain independent");
  }
}
