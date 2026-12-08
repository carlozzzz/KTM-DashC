package it.antoniogiudice.ktm690dash;
import static it.antoniogiudice.ktm690dash.Telemetry.Metric;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
final class SingleReplySessionTest {
    public static void main(String[] args) throws Exception {
        checkStandFrame();
        run(true);
        run(false);
    }
    private static void checkStandFrame() {
        Can540Frame down = Can540Frame.parse("540 02 00 00 00 10 00 01 77");
        Can540Frame up = Can540Frame.parse("5400200000011000177");
        Can540Frame fault = Can540Frame.parse("540 02 00 00 00 81 00 01 77");
        if (down == null || !Boolean.TRUE.equals(down.standDown())
                || up == null || !Boolean.FALSE.equals(up.standDown())
                || fault == null || fault.standDown() != null
                || Can540Frame.parse("540 03 00 00 00 10 00 01 77") != null
                || Can540Frame.parse("540 02 00 00 00 10 00 01") != null) {
            throw new AssertionError("0x540 decoder");
        }
    }

    static void run(boolean accepts) throws Exception {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        StringBuilder pending = new StringBuilder();
        List<String> sent = new ArrayList<>();
        EnumSet<Metric> received = EnumSet.noneOf(Metric.class);
        List<Double> stand = new ArrayList<>();
        InputStream input = new InputStream() {
            @Override public int available() { return queue.size(); }
            @Override public int read() { return queue.isEmpty() ? -1 : queue.remove(); }
        };
        OutputStream output = new OutputStream() {
            private boolean standFilter;
            @Override public void write(int b) {
                if (b != 13 && !(b==' ' && pending.length()==0)) { pending.append((char)b); return; }
                String cmd=pending.toString();
                if (b==' ') cmd=" ";
                pending.setLength(0);
                sent.add(cmd);
                String r;
                switch(cmd) {
                case "0100": r="41 00 FC 3E F0 11"; break;
                case "ATDPN": r="A6"; break;
                case "ATCRA129": standFilter = false; r = "OK"; break;
                case "ATCRA540": standFilter = true; r = accepts ? "OK" : "?"; break;
                case "ATMA":
                    r = standFilter ? (stand.isEmpty() ? "540 02 00 00 00 10 00 01 77\r"
                            : "540 02 00 00 00 11 00 01 77\r") : "129 00 00 00 00 00 00 00 60\r";
                    break;
                case "010C": case "010D":
                    try {Thread.sleep(43);} catch(InterruptedException e) {throw new AssertionError(e);}
                    r=cmd.equals("010C")?"41 0C 0B B8":"41 0D 00"; break;
                case "010C1": r=accepts?"41 0C 0B B8":"?"; break;
                case "010D1": r=accepts?"41 0D 00":"NO DATA"; break;
                case "0105": r="41 05 41"; break;
                case "0142": r="41 42 2E 7C"; break;
                case "0111": r="41 11 1E"; break;
                case "010F": r="41 0F 44"; break;
                case "0101": r="41 01 00 04 68 00"; break;
                default: r="OK";
                }
                if (!cmd.equals("ATMA")) r+="\r>";
                for(byte c:r.getBytes(StandardCharsets.US_ASCII)) queue.add(c & 255);
            }
        };
        AtomicBoolean disabled=new AtomicBoolean();
        try {
            new ObdSession(input,output,new ObdSession.Listener() {
                int speed;
                public void reading(Metric m,Double d,String s) {
                    if (m==Metric.SPEED && (d==null || d!=0)) throw new AssertionError("Invalid speed");
                    if (d != null) received.add(m);
                    if (m == Metric.SIDESTAND) stand.add(d);
                    if (m==Metric.SPEED && ++speed==38) throw new Done();
                }
                public void status(String s) {}
            },new ObdTrace(),disabled).run();
            throw new AssertionError("Did not finish");
        } catch(Done ok) {}
        for (String request:new String[]{"010C","010D"}) {
            long tries=sent.stream().filter((request+"1")::equals).count();
            if (accepts? tries<4 : tries!=1) throw new AssertionError(sent.toString());
            if (!accepts && !sent.get(sent.indexOf(request+"1")+1).equals(request))
                throw new AssertionError("No immediate standard fallback");
        }
        EnumSet<Metric> expected = EnumSet.allOf(Metric.class);
        if (!accepts) expected.remove(Metric.SIDESTAND);
        if (!received.equals(expected)) throw new AssertionError("Missing or unexpected telemetry: " + received);
        if (accepts ? !stand.containsAll(Arrays.asList(1.0, 0.0)) : !stand.equals(Collections.singletonList(null))) {
            throw new AssertionError("Unexpected stand readings: " + stand);
        }
        System.out.println("OK: " + (accepts ? "0x540 alongside all OBD metrics" : "rejected 0x540 preserves other metrics"));
    }
    static class Done extends RuntimeException {}
}
