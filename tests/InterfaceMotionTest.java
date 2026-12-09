package it.antoniogiudice.ktm690dash;
final class InterfaceMotionTest {
    private static void check(boolean okay) { if (!okay) throw new AssertionError(); }
    public static void main(String[] args) {
        check(GearMotion.direction("N", "1") == -1);
        check(GearMotion.direction("1", "N") == 1);
        check(GearMotion.direction("2", "N") == -1);
        for (int n=1; n<6; n++) {
            String a=Integer.toString(n), b=Integer.toString(n+1);
            check(GearMotion.direction(a,b)==1);
            check(GearMotion.direction(b,a)==-1);
        }
        check(GearMotion.direction("2","-")==0);
        check(GearMotion.direction("-","N")==0);
        GearMotion g=new GearMotion();
        g.update("N",0); check(!g.moving(0));
        g.update("1",100); check(g.moving(100) && g.amount(100)==0 && g.previous().equals("N"));
        check(g.amount(170)>0 && g.amount(170)<1);
        g.update("1",200); check(!g.moving(320) && g.amount(320)==1);
        g.update("2",350); g.update("-",400); check(!g.moving(400));
        HoldVisualState h=new HoldVisualState();
        h.start(100); check(h.fill(1600)==.5f && h.moving(1600));
        h.cancel(); check(h.fill(1601)==0 && h.burstElapsed(1601)==-1);
        h.start(2000); check(h.fill(5000)==1);
        h.complete(5000); h.cancel(); check(h.fill(5000)==0 && h.burstElapsed(5010)==10);
        check(h.moving(5509) && !h.moving(5510));
        h.start(5515); check(h.burstElapsed(5516)==-1);
        HoldVisualState obd = new HoldVisualState(HoldVisualState.OBD_HOLD_MS);
        obd.start(100);
        check(obd.holdMillis() == 2000 && obd.fill(1100) == .5f && obd.moving(2099));
        check(obd.fill(2100) == 1 && !obd.moving(2100));
        check(h.holdMillis() == 3000);
        System.out.println("Gear directions, stale reads, TRIP/OBD hold progress, cancel and burst passed");
    }
}