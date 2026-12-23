package btools.router;
import java.util.*;
public final class Hints {
    public static boolean tunnel(OsmPathElement p){
        return p.message!=null && p.message.wayKeyValues!=null &&
                p.message.wayKeyValues.contains("tunnel=yes");
    }
    public static int speedLimit(OsmPathElement p){
        if(p.message==null)return 0;
        int n=p.message.vmaxExplicit;
        if(n<5 || n>160)return 0;
        String way=p.message.wayKeyValues;
        if(way!=null && (way.contains("maxspeed:conditional=") || way.contains("maxspeed:forward=")
            || way.contains("maxspeed:backward=")))return 0;
        return n;
    }
    public static SortedMap<Integer,String> read(OsmTrack t){
        SortedMap<Integer,String> out = new TreeMap<>();
        if(t.voiceHints != null) for(VoiceHint h:t.voiceHints.list){
            String[] cmd={"","Geradeaus","Links abbiegen","Leicht links","Scharf links","Rechts abbiegen","Leicht rechts","Scharf rechts","Links halten","Rechts halten","Wenden","Wenden","","Kreisverkehr","Kreisverkehr","Wenden","","Ausfahrt links","Ausfahrt rechts"};
            String text=h.cmd>=0 && h.cmd<cmd.length?cmd[h.cmd]:"";
            if((h.cmd==13 || h.cmd==14) && h.getExitNumber()!=0) text+=" · Ausfahrt "+Math.abs(h.getExitNumber());
            if(!text.isEmpty()) out.put(h.indexInTrack,text);
        }
        out.put(t.nodes.size()-1,"Ziel erreicht");
        return out;
    }
}
