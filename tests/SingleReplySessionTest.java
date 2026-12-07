package it.antoniogiudice.ktm690dash;
import static it.antoniogiudice.ktm690dash.Telemetry.Metric;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
final class SingleReplySessionTest {
    public static void main(String[] args) throws Exception {
        run(true);
        run(false);
    }
    static void run(boolean accepts) throws Exception {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        StringBuilder pending = new StringBuilder();
        List<String> sent = new ArrayList<>();
        InputStream input = new InputStream() {
            @Override public int available() { return queue.size(); }
            @Override public int read() { return queue.isEmpty() ? -1 : queue.remove(); }
        };
        OutputStream output = new OutputStream() {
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
                case "ATMA": r="129 00 00 00 00 00 00 00 60\r"; break;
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
                    if (m==Metric.SPEED && ++speed==10) throw new Done();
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
        System.out.println("OK: adapter "+(accepts?"supports fast replies":"rejects fast replies"));
    }
    static class Done extends RuntimeException {}
}
