package at.mlautner.morlidrive;
import java.util.*;
/** Persisted order/visibility of cockpit shortcuts. Setup always remains reachable. */
final class CockpitActions {
    static final String[] DEFAULT={"Navi","Radar","Gefahr","Tanken","Parken","Fahrten","Fahrzeug"};
    private final Store db;CockpitActions(Store db){this.db=db;}
    List<String> visible(){List<String> out=new ArrayList<>();String raw=db.get("cockpit_actions",String.join(",",DEFAULT));List<String> valid=Arrays.asList(DEFAULT);for(String s:raw.split(","))if(valid.contains(s)&&!out.contains(s))out.add(s);return out;}
    void save(List<String> items){db.set("cockpit_actions",String.join(",",items));}
}
