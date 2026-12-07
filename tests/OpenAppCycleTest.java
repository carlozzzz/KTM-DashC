package it.antoniogiudice.ktm690dash;
import java.util.HashMap;
public class OpenAppCycleTest {
    private static void is(int exp,int act) { if(exp!=act)throw new AssertionError(exp+" != "+act); }
    public static void main(String[] args) {
        String d=OpenAppCycle.DASH,o=OpenAppCycle.OSM,m=OpenAppCycle.MAPS;
        HashMap<String,Integer> ids=new HashMap<>();
        is(-1,OpenAppCycle.next(ids,d)); ids.put(d,1);
        is(-1,OpenAppCycle.next(ids,d)); ids.put(o,2);
        is(2,OpenAppCycle.next(ids,d)); is(1,OpenAppCycle.next(ids,o)); ids.put(m,3);
        is(2,OpenAppCycle.next(ids,d)); is(3,OpenAppCycle.next(ids,o));
        is(3,OpenAppCycle.next(ids,"net.osmand.plus")); is(1,OpenAppCycle.next(ids,m));
        ids.remove(o); is(3,OpenAppCycle.next(ids,d)); ids.remove(m); is(-1,OpenAppCycle.next(ids,d));
        System.out.println("10 checks passed");
    }
}

