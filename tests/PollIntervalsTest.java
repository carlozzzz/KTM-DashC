package it.antoniogiudice.ktm690dash;

import java.util.EnumMap;
import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

final class PollIntervalsTest {
    public static void main(String[] args) {
        defaultsAndValidation();
        liveChangesAndReset();
        slowAdapterStillServicesAllMetrics();
        System.out.println("PASS: default/edited intervals, live changes, validity and fairness");
    }

    private static void defaultsAndValidation() {
        PollIntervals defaults = PollIntervals.DEFAULTS;
        eq(0, defaults.get(Metric.RPM));
        eq(0, defaults.get(Metric.SPEED));
        eq(1250, defaults.get(Metric.GEAR));
        eq(4300, defaults.get(Metric.COOLANT));
        eq(4300, defaults.get(Metric.INTAKE));
        eq(4300, defaults.get(Metric.VOLTAGE));
        eq(3200, defaults.get(Metric.THROTTLE));
        eq(5500, defaults.get(Metric.MIL));
        eq(3000, defaults.get(Metric.SIDESTAND));
        eq(3000, defaults.freshFor(Metric.GEAR));
        eq(3500, defaults.freshFor(Metric.SPEED));
        eq(8500, defaults.freshFor(Metric.MIL));
        check(PollIntervals.isValid(Metric.SPEED, 0), "speed Auto");
        check(!PollIntervals.isValid(Metric.GEAR, 0), "gear cannot be Auto");
        check(!PollIntervals.isValid(Metric.GEAR, 499), "minimum gear");
        check(!PollIntervals.isValid(Metric.SPEED, 1501), "trip-safe maximum speed");
        check(!PollIntervals.isValid(Metric.MIL, Long.MAX_VALUE), "overflow");
        PollIntervals edited = defaults.with(Metric.GEAR, 6000);
        eq(6000, edited.get(Metric.GEAR));
        eq(7750, edited.freshFor(Metric.GEAR));
        eq(1250, defaults.get(Metric.GEAR));
        eq(3000, defaults.with(Metric.GEAR, 500).freshFor(Metric.GEAR));
        try {
            defaults.with(Metric.RPM, 1);
            throw new AssertionError("Invalid edits must throw");
        } catch (IllegalArgumentException expected) {}
    }

    private static void liveChangesAndReset() {
        PollSchedule sched = new PollSchedule(0);
        PollIntervals defaults = PollIntervals.DEFAULTS;
        PollIntervals slow = defaults.with(Metric.RPM, 720).with(Metric.SPEED, 1250).with(Metric.GEAR, 5000);
        check(sched.priorityDue(Metric.RPM, 0, slow), "first RPM read");
        check(sched.priorityDue(Metric.SPEED, 50, slow), "first speed read");
        check(!sched.priorityDue(Metric.RPM, 719, slow), "RPM held");
        check(sched.priorityDue(Metric.RPM, 720, slow), "RPM on deadline");
        check(!sched.priorityDue(Metric.SPEED, 721, slow), "speed remains held independently");
        check(sched.priorityDue(Metric.SPEED, 722, defaults), "speed reset immediately");
        check(sched.priorityDue(Metric.SPEED, 940, defaults), "speed Auto every cycle");
        check(sched.next(0, true, false, false, slow) == Metric.GEAR, "initial gear read");
        check(sched.next(1250, true, false, false, slow) != Metric.GEAR, "gear interval lengthened");
        int reads = 0;
        Metric selected;
        do {
            selected = sched.next(1500, true, false, false, defaults);
            check(selected != Metric.MIL && selected != Metric.SIDESTAND, "disabled lamps stay disabled");
            reads++;
        } while (selected != Metric.GEAR && selected != null && reads < 7);
        check(selected == Metric.GEAR, "default restored without reconnect");
    }

    private static void slowAdapterStillServicesAllMetrics() {
        PollIntervals fast = PollIntervals.DEFAULTS;
        for (Metric m : Metric.values()) fast = fast.with(m, PollIntervals.minimum(m));
        PollSchedule sched = new PollSchedule(0);
        EnumMap<Metric, Long> previous = new EnumMap<>(Metric.class);
        EnumMap<Metric, Integer> counts = new EnumMap<>(Metric.class);
        for (long now = 0; now < 90000; now += 650) {
            check(sched.priorityDue(Metric.RPM, now, fast), "RPM priority");
            check(sched.priorityDue(Metric.SPEED, now + 90, fast), "speed priority");
            Metric aux = sched.next(now + 210, true, true, true, fast);
            if (aux == null) continue;
            Long last = previous.put(aux, now);
            if (last != null) check(now - last <= 7000, "starvation: " + aux);
            counts.put(aux, counts.getOrDefault(aux, 0) + 1);
        }
        check(counts.size() == Metric.values().length - 2, "all seven auxiliary values serviced");
        for (int count : counts.values()) check(count > 10, "repeated auxiliary reads");
    }

    private static void check(boolean test, String message) {
        if (!test) throw new AssertionError(message);
    }

    private static void eq(long expected, long actual) {
        check(expected == actual, "expected " + expected + ", got " + actual);
    }
}
