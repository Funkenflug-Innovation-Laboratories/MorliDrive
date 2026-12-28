package at.mlautner.morlidrive;

/** Local restriction at Am Vorum / B70. Match the ramp into the eastbound carriageway,
 * not the eastbound main road or the bridge overhead. Coordinates in WGS84. */
final class TurnGuard {
    static final double Y=47.04935, X=15.14131;
    // Excluding the entry ramp makes BRouter skip it when counting exits.
    // Keep the physical count visible for the west approach, independent of the detour.
    static void roundabout(LocalRoute r){
        for(java.util.Map.Entry<Integer,String> turn:r.turns.entrySet()){
            int i=turn.getKey();
            if(i<1 || !turn.getValue().startsWith("Kreisverkehr") ||
                    LocalRoute.distance(r.lat[i],r.lon[i],47.049579,15.140940)>12 ||
                    r.lon[i-1]>=r.lon[i])continue;
            for(int j=i+1;j<r.lat.length && r.meters[j]-r.meters[i]<145;j++){
                if(r.lat[j]>47.04972 && r.lon[j]>15.14123){
                    turn.setValue("Kreisverkehr · Ausfahrt 2 über die Brücke");
                    break;
                }
            }
        }
    }
    static boolean crossesMedian(LocalRoute r){
        boolean ramp=false;
        for(int i=1;i<r.lat.length;i++){
            double a=r.lat[i-1],b=r.lon[i-1],c=r.lat[i],d=r.lon[i];
            if(a>47.04961 || a<47.04893 || b<15.14098 || b>15.14186){ramp=false;continue;}
            if(c<a && Math.abs(b-X)<.00025 && a>47.04910 && c<47.04942 && d<15.14160)
                ramp=true;
            if(ramp && d>b && c>=47.04904 && c<=47.04930 && d>15.14160 && c>=a-.000025)
                return true;
            if(d<15.14124 && c<47.04908)ramp=false;
        }
        return false;
    }
}
