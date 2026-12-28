package at.mlautner.morlidrive;
import java.util.*;
/** Fixed allowlist of standard, read-only SAE J1979 Mode 01 scalar values. */
public final class ObdCodec {
    public static final class Signal {
        public final int pid,bytes,decimals;public final String name,unit;public final double min,max;
        Signal(int p,String n,String u,int b,int d,double lo,double hi){pid=p;name=n;unit=u;bytes=b;decimals=d;min=lo;max=hi;}
    }
    private static Signal s(int p,String n,String u,int b,int d,double lo,double hi){return new Signal(p,n,u,b,d,lo,hi);}
    public static final Signal[] SIGNALS={
        s(0x0C,"Motordrehzahl","U/min",2,0,0,6000),
        s(0x0D,"ECU-Geschwindigkeit","km/h",1,0,0,240),
        s(0x05,"Kühlwasser","°C",1,0,-40,130),
        s(0x04,"Motorlast","%",1,0,0,100),
        s(0x0F,"Ansaugluft","°C",1,0,-40,100),
        s(0x11,"Drosselklappe","%",1,0,0,100),
        s(0x2F,"Tankfüllstand","%",1,0,0,100),
        s(0x42,"ECU-Spannung","V",2,2,0,18),
        s(0x5E,"Verbrauch · Stunde","l/h",2,2,0,60),
        s(0x06,"Kurzzeit-Gemischkorrektur B1","%",1,1,-100,100),
        s(0x07,"Langzeit-Gemischkorrektur B1","%",1,1,-100,100),
        s(0x08,"Kurzzeit-Gemischkorrektur B2","%",1,1,-100,100),
        s(0x09,"Langzeit-Gemischkorrektur B2","%",1,1,-100,100),
        s(0x0A,"Kraftstoffdruck","kPa",1,0,0,765),
        s(0x0B,"Saugrohrdruck absolut","kPa",1,0,0,255),
        s(0x0E,"Zündzeitpunkt","°",1,1,-64,64),
        s(0x10,"Luftmasse","g/s",2,2,0,200),
        s(0x1F,"Motorlaufzeit","s",2,0,0,65535),
        s(0x21,"Strecke mit MIL","km",2,0,0,65535),
        s(0x23,"Raildruck relativ","kPa",2,0,0,250000),
        s(0x2C,"AGR Sollwert","%",1,1,0,100),
        s(0x2D,"AGR Abweichung","%",1,1,-100,100),
        s(0x30,"Warmläufe seit Löschen","",1,0,0,255),
        s(0x31,"Strecke seit Fehlerlöschen","km",2,0,0,65535),
        s(0x33,"Umgebungsluftdruck","kPa",1,0,0,120),
        s(0x3C,"Kat-Temperatur B1S1","°C",2,1,-40,1000),
        s(0x3D,"Kat-Temperatur B2S1","°C",2,1,-40,1000),
        s(0x3E,"Kat-Temperatur B1S2","°C",2,1,-40,1000),
        s(0x3F,"Kat-Temperatur B2S2","°C",2,1,-40,1000),
        s(0x43,"Absolute Motorlast","%",2,1,0,300),
        s(0x44,"Lambda Sollwert","",2,3,0,2),
        s(0x45,"Relative Drosselklappe","%",1,1,0,100),
        s(0x46,"Außentemperatur","°C",1,0,-40,70),
        s(0x47,"Drosselklappe B","%",1,1,0,100),
        s(0x48,"Drosselklappe C","%",1,1,0,100),
        s(0x49,"Fahrpedal D","%",1,1,0,100),
        s(0x4A,"Fahrpedal E","%",1,1,0,100),
        s(0x4B,"Fahrpedal F","%",1,1,0,100),
        s(0x4C,"Drosselklappe Sollwert","%",1,1,0,100),
        s(0x52,"Ethanolanteil","%",1,1,0,100),
        s(0x59,"Raildruck absolut","kPa",2,0,0,250000),
        s(0x5A,"Fahrpedal relativ","%",1,1,0,100),
        s(0x5B,"Hybridbatterie Restlebensdauer","%",1,1,0,100),
        s(0x5C,"Motoröltemperatur","°C",1,0,-40,150),
        s(0x61,"Drehmoment Fahrerwunsch","%",1,0,-125,130),
        s(0x62,"Motordrehmoment Ist","%",1,0,-125,130),
        s(0x63,"Referenzdrehmoment","Nm",2,0,0,1000),
        s(0xA6,"ECU-Kilometerstand","km",4,1,0,500000),
        // Append only: database v6 ends at A6.
        s(0x01,"Fehlercodes · Anzahl","",4,0,0,127),
        s(0x1C,"OBD-Standard","Code",1,0,0,255),
        s(0x22,"Raildruck zum Saugrohr","kPa",2,1,0,5200),
        s(0x2E,"Tankentlüftung Soll","%",1,1,0,100),
        s(0x32,"Tankdampfdruck","Pa",2,2,-8192,8192),
        s(0x4D,"Laufzeit mit MIL","min",2,0,0,65535),
        s(0x4E,"Zeit seit Fehlerlöschen","min",2,0,0,65535),
        s(0x51,"Kraftstoffart","Code",1,0,0,255),
        s(0x53,"Tankdampfdruck abs.","kPa",2,3,0,328),
        s(0x54,"Tankdampfdruck relativ","Pa",2,0,-32768,32767),
        s(0x5D,"Einspritzzeitpunkt","°",2,2,-210,302),
        s(0x5F,"Abgasnorm","Code",1,0,0,255),
        s(0x8E,"Reibmoment","%",1,0,-125,130),
        s(0x9D,"Kraftstoffmasse Motor","g/s",4,2,0,50),
        s(0x9E,"Abgasmassenstrom","kg/h",2,1,0,2000),
        s(0xA2,"Einspritzmenge","mg/Hub",2,2,0,150),
        s(0x14,"Lambdasonde 1 · Spannung","V",2,3,0,1.275),
        s(0x15,"Lambdasonde 2 · Spannung","V",2,3,0,1.275),
        s(0x16,"Lambdasonde 3 · Spannung","V",2,3,0,1.275),
        s(0x17,"Lambdasonde 4 · Spannung","V",2,3,0,1.275),
        s(0x18,"Lambdasonde 5 · Spannung","V",2,3,0,1.275),
        s(0x19,"Lambdasonde 6 · Spannung","V",2,3,0,1.275),
        s(0x1A,"Lambdasonde 7 · Spannung","V",2,3,0,1.275),
        s(0x1B,"Lambdasonde 8 · Spannung","V",2,3,0,1.275),
        s(0x24,"Lambdasonde 1 · λ (V)","λ",4,3,0,2),
        s(0x25,"Lambdasonde 2 · λ (V)","λ",4,3,0,2),
        s(0x26,"Lambdasonde 3 · λ (V)","λ",4,3,0,2),
        s(0x27,"Lambdasonde 4 · λ (V)","λ",4,3,0,2),
        s(0x28,"Lambdasonde 5 · λ (V)","λ",4,3,0,2),
        s(0x29,"Lambdasonde 6 · λ (V)","λ",4,3,0,2),
        s(0x2A,"Lambdasonde 7 · λ (V)","λ",4,3,0,2),
        s(0x2B,"Lambdasonde 8 · λ (V)","λ",4,3,0,2),
        s(0x34,"Lambdasonde 1 · λ (mA)","λ",4,3,0,2),
        s(0x35,"Lambdasonde 2 · λ (mA)","λ",4,3,0,2),
        s(0x36,"Lambdasonde 3 · λ (mA)","λ",4,3,0,2),
        s(0x37,"Lambdasonde 4 · λ (mA)","λ",4,3,0,2),
        s(0x38,"Lambdasonde 5 · λ (mA)","λ",4,3,0,2),
        s(0x39,"Lambdasonde 6 · λ (mA)","λ",4,3,0,2),
        s(0x3A,"Lambdasonde 7 · λ (mA)","λ",4,3,0,2),
        s(0x3B,"Lambdasonde 8 · λ (mA)","λ",4,3,0,2)
    };
    public static Signal find(int pid){for(Signal s:SIGNALS)if(s.pid==pid)return s;return null;}
    static boolean dataPid(int pid){return pid>0 && pid<256 && (pid&31)!=0;}

    /** ELM normally uses ATH0. Some clones still include the response CAN ID / byte count. */
    static List<String> payloads(String response,int pid){
        List<String> result=new ArrayList<>();
        if(response==null)return result;
        String prefix=String.format(Locale.US,"41%02X",pid);
        StringBuilder numbered=null;
        int next=0;
        for(String line:response.toUpperCase(Locale.ROOT).split("[\r\n]+")){
            String t=line.replaceAll("\\s","").replaceFirst("^SEARCHING\\.*","");
            if(t.matches("[0-9A-F]:[0-9A-F]+")){
                int index=Character.digit(t.charAt(0),16);
                if(index==0){numbered=new StringBuilder();next=0;}
                if(numbered!=null && index==next++){numbered.append(t.substring(2));}
                else numbered=null;
                continue;
            }
            if(t.matches("7E[89A-F][0-9A-F]+"))t=t.substring(3);
            else if(t.matches("18DAF1[0-9A-F]{2}[0-9A-F]+"))t=t.substring(8);
            if(t.matches("0[3-7]"+prefix+"[0-9A-F]+") && t.length()==2+Integer.parseInt(t.substring(0,2),16)*2)
                t=t.substring(2);
            if(t.startsWith(prefix) && t.length()>4 && t.length()%2==0 && t.matches("[0-9A-F]+"))
                result.add(t.substring(4));
        }
        if(numbered!=null && numbered.length()>4 && numbered.length()%2==0 && numbered.indexOf(prefix)==0)
            result.add(numbered.substring(4));
        return result;
    }

    public static Set<Integer> supported(String response,int base){
        Set<Integer> set=new HashSet<>();
        for(String hex:payloads(response,base)){
            if(hex.length()!=8)continue;
            long v=Long.parseLong(hex,16);
            for(int i=1;i<=32;i++)if((v&(1L<<(32-i)))!=0)set.add(base+i);
        }
        return set;
    }

    public static double decode(String response,int pid){
        Signal s=find(pid);
        if(s==null)return Double.NaN;
        for(String hex:payloads(response,pid))
            if(hex.length()==s.bytes*2)return convert(pid,Long.parseLong(hex,16));
        return Double.NaN;
    }
    private static double convert(int pid,long v){
        if(pid>=0x14 && pid<=0x1B)return (v>>8)/200.0;
        if(pid>=0x24 && pid<=0x2B || pid>=0x34 && pid<=0x3B)return (v>>16)/32768.0;
        switch(pid){
            case 0x01:return (v>>24)&0x7F;
            case 0x0C:return v/4.0;
            case 0x05:case 0x0F:case 0x46:case 0x5C:return v-40;
            case 0x06:case 0x07:case 0x08:case 0x09:case 0x2D:return (v-128)*100.0/128;
            case 0x0A:return v*3;
            case 0x0E:return v/2.0-64;
            case 0x10:return v/100.0;
            case 0x22:return v*.079;
            case 0x23:case 0x59:return v*10;
            case 0x32:return (short)v/4.0;
            case 0x3C:case 0x3D:case 0x3E:case 0x3F:return v/10.0-40;
            case 0x42:return v/1000.0;
            case 0x44:return v/32768.0;
            case 0x53:return v/200.0;
            case 0x54:return (short)v;
            case 0x5D:return v/128.0-210;
            case 0x5E:return v/20.0;
            case 0x61:case 0x62:case 0x8E:return v-125;
            case 0x9D:return (v>>16)/50.0;
            case 0x9E:return v/5.0;
            case 0xA2:return v/32.0;
            case 0xA6:return v/10.0;
            case 0x04:case 0x11:case 0x2F:case 0x2C:case 0x2E:case 0x43:case 0x45:case 0x47:
            case 0x48:case 0x49:case 0x4A:case 0x4B:case 0x4C:case 0x52:case 0x5A:case 0x5B:
                return v*100.0/255;
            default:return v;
        }
    }
}
