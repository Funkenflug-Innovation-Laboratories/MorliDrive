import at.mlautner.morlidrive.*;
import java.util.*;
public class LiveDataTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        LiveData h = new LiveData();
        check(Double.isNaN(h.max()));
        h.add(100, 8); h.add(102,-3); h.add(102,-1);
        check(h.min()==-1 && h.max()==8 && Double.isNaN(h.at(1)) && h.at(2)==8);
        h.add(160,0); check(h.min()==-1 && h.max()==0);
        h.add(220,Double.NaN); check(Double.isNaN(h.min()));
        Set<Integer> allowed = new HashSet<>(Arrays.asList(12,5,11,15,16,92,70,10000));
        Set<Integer> seen = new HashSet<>();
        int cursor=0;
        for(int i=0;i<5;i++){
            Set<Integer> poll=new LinkedHashSet<>(Arrays.asList(12,5));
            cursor=LiveData.extend(poll,allowed,cursor);
            check(poll.size()<=5 && allowed.containsAll(poll) && poll.iterator().next()==12);
            seen.addAll(poll);
        }
        allowed.remove(10000);check(seen.equals(allowed));
        Set<Integer> empty=new HashSet<>();
        LiveData.extend(empty,null,0);check(empty.isEmpty());
        System.out.println("PASS: live history, gaps, stale readings, bounded PID rotation");
    }
}
