package it.antoniogiudice.ktm690dash;
final class SingleReplyTrialTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static SingleReplyTrial ready() {
        SingleReplyTrial t = new SingleReplyTrial(0x0C,2);
        check(!t.useLimited(true));
        check(t.isSingle("41 0C 0B B8 \r\n"));
        check(!t.isSingle("41 0C 0B B8\r41 0C 0B B8"));
        check(!t.isSingle("41 0D 00"));
        check(!t.isSingle("NO DATA"));
        for (long x : new long[]{210,235,201}) t.baseline(x);
        check(t.useLimited(true) && !t.useLimited(false));
        return t;
    }
    public static void main(String[] args) {
        SingleReplyTrial a = ready();
        check(a.trial(57)==null && a.trial(52)==null);
        check(a.trial(68).startsWith("ACTIVE baseline_ms=210 limited_ms=57"));
        check(a.useLimited(true) && a.trial(60)==null);
        SingleReplyTrial b = ready();
        b.trial(203); b.trial(205);
        check(b.trial(211).startsWith("NO_GAIN") && !b.useLimited(true));
        SingleReplyTrial c = ready(); c.disable();
        check(!c.useLimited(true));
        SingleReplyTrial s = new SingleReplyTrial(0x0D,1);
        check(s.isSingle("410D00") && !s.isSingle("410D0000"));
        System.out.println("OK: stationarity, exact single reply, gain, no gain, fallback.");
    }
}
