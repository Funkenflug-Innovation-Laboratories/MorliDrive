package at.mlautner.morlidrive;

/** Presentation only. Never feed these rounded values into trip detection or logging. */
final class DisplaySpeed {
    private double shown=Double.NaN;
    private long at=-1;
    double update(double raw,long now,boolean smooth){
        long dt=now-at;
        at=now;
        if(!smooth || !Double.isFinite(raw) || !Double.isFinite(shown) || dt<0 ||
                dt>600 || raw<=1 || shown<=1 || Math.abs(raw-shown)>10){
            shown=raw;
        }else{
            // A short time constant, faster on deceleration. Settle exactly at the input.
            double gain=1-Math.exp(-dt/(raw<shown?90d:145d));
            shown+=(raw-shown)*gain;
            if(Math.abs(shown-raw)<.12)shown=raw;
        }
        return shown;
    }
}
