package it.antoniogiudice.ktm690dash;
import static it.antoniogiudice.ktm690dash.Telemetry.Metric;
import java.util.*;

final class PollScheduleTest {
    static long median(List<Long> v) {
        Collections.sort(v);
        return v.get(v.size()/2);
    }
    public static void main(String[] args) throws Exception {
        Map<Metric,List<Long>> costs = new EnumMap<>(Metric.class);
        // Fixed synthetic timings; no recordings or per-ride data are needed.
        costs.put(Metric.RPM, Arrays.asList(40L, 65L, 90L));
        costs.put(Metric.SPEED, Arrays.asList(40L, 65L, 90L));
        costs.put(Metric.GEAR, Arrays.asList(170L, 210L, 250L));
        costs.put(Metric.COOLANT, Arrays.asList(65L, 90L));
        costs.put(Metric.VOLTAGE, Arrays.asList(65L, 90L));
        costs.put(Metric.THROTTLE, Arrays.asList(65L, 90L));
        costs.put(Metric.INTAKE, Arrays.asList(65L, 90L));
        costs.put(Metric.MIL, Arrays.asList(65L, 90L));
        costs.put(Metric.SIDESTAND, Arrays.asList(387L, 575L, 706L));
        run(costs, true, true);
        run(costs, true, false);
        run(costs, false, false);
    }
    static void run(Map<Metric,List<Long>> costs, boolean monitor, boolean stand) {
        Random random = new Random(690);
        Map<Metric,List<Long>> gaps = new EnumMap<>(Metric.class);
        Map<Metric,Long> last = new EnumMap<>(Metric.class);
        long now = 0;
        PollSchedule sched = new PollSchedule(now);
        while (now < 500_000) {
            long cycle=now;
            now=runRead(Metric.RPM,now,costs,gaps,last,random);
            now=runRead(Metric.SPEED,now,costs,gaps,last,random);
            Metric m=sched.next(now, monitor, stand);
            if (m!=null) now=runRead(m,now,costs,gaps,last,random);
            now=Math.max(now,cycle+PollSchedule.MIN_PAIR_MS);
        }
        for (Metric m : costs.keySet()) {
            if ((m==Metric.GEAR && !monitor) || (m==Metric.SIDESTAND && !stand)) {
                if (gaps.containsKey(m)) throw new AssertionError("Unexpected CAN read");
                continue;
            }
            List<Long> v=gaps.get(m);
            long med=median(v);
            System.out.printf("%s %s count=%d median=%d ms p95=%d ms max=%d ms%n",
                    monitor?"CAN":"OBD", m,v.size(),med,v.get((int)(v.size()*0.95)),v.get(v.size()-1));
            if ((m==Metric.RPM || m==Metric.SPEED) && med>=650) throw new AssertionError("Fast pacing");
            if (m==Metric.GEAR && med>=2500) throw new AssertionError("Gear starvation");
            if (m==Metric.SIDESTAND && v.get(v.size()-1)>=PollSchedule.STAND_FRESH_MS)
                throw new AssertionError("Stand reading expired");
            if (m!=Metric.MIL && m!=Metric.GEAR && v.get((int)(v.size()*0.95))>=6600)
                throw new AssertionError("Telemetry starvation");
        }
    }
    static long runRead(Metric m,long now, Map<Metric,List<Long>> costs, Map<Metric,List<Long>> gaps,
            Map<Metric,Long> last,Random random) {
        List<Long> options=costs.get(m);
        now+=options.get(random.nextInt(options.size()));
        Long prev=last.put(m,now);
        if (prev!=null) gaps.computeIfAbsent(m,k->new ArrayList<>()).add(now-prev);
        return now;
    }
}
