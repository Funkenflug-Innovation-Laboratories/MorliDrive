package at.mlautner.morlidrive;

import java.util.*;

/** One sample per second, in memory only. Missing readings leave gaps. */
public final class LiveData {
    public static final int WINDOW = 60;
    private final double[] samples = new double[WINDOW];
    private long last = -1;
    public LiveData() { Arrays.fill(samples, Double.NaN); }

    public void add(long second, double value) {
        if (second < last) return;
        long skipped = second - last;
        if (skipped >= WINDOW) Arrays.fill(samples, Double.NaN);
        else for (long i=last+1; i<second; i++) samples[(int)(i%WINDOW)] = Double.NaN;
        samples[(int)(second%WINDOW)] = value;
        last = second;
    }
    public double at(int age) {
        return age<0 || age>=WINDOW || age>last ? Double.NaN : samples[(int)((last-age)%WINDOW)];
    }
    public double min() { return extreme(true); }
    public double max() { return extreme(false); }
    private double extreme(boolean min) {
        double best = Double.NaN;
        for (double v:samples) if (Double.isFinite(v) &&
                (!Double.isFinite(best) || (min ? v<best : v>best))) best=v;
        return best;
    }

    /** Preserve dashboard cadence. Only request extra supported Mode 01 signals in the live view. */
    public static int extend(Set<Integer> poll, Set<Integer> supported, int cursor) {
        if (supported==null) return cursor;
        int added=0;
        for (int i=0; i<ObdCodec.SIGNALS.length && added<3; i++) {
            int pid=ObdCodec.SIGNALS[cursor].pid;
            cursor=(cursor+1)%ObdCodec.SIGNALS.length;
            if (supported.contains(pid) && poll.add(pid)) added++;
        }
        return cursor;
    }
}
