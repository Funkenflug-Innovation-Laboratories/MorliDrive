package at.mlautner.morlidrive;

import java.util.*;
import java.util.regex.*;

/** Conservative, deterministic receipt suggestions. Never writes a fuel entry. */
public final class ReceiptParser {
    private static final String NUM="(?<![\\d.,])([0-9]{1,3}[,.][0-9]{1,3})(?![\\d.,])";
    private static final String UNIT="(?:liter|ltr\\.?|l)\\b";
    private static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
    private static final Pattern[] VOLUME={p(NUM+"[ \\t]*"+UNIT+"(?![ \\t]*/)") ,p("(?m)^[ \\t]*(?:menge|tankmenge|liter)[ \\t]*[:=]?[ \\t]*"+NUM)};
    private static final Pattern[] PRICE={p("(?:literpreis|einzelpreis|preis[ \\t]*(?:je|pro)[ \\t]*"+UNIT+"|eur[ \\t]*/[ \\t]*"+UNIT+")[ \\t]*[:=]?[ \\t]*"+NUM),p(NUM+"[ \\t]*(?:€|eur)[ \\t]*/[ \\t]*"+UNIT)};
    private static final Pattern[] TOTAL={p("(?:gesamtbetrag|endbetrag|zu zahlen|summe|gesamt)(?![\\p{L}])[ \\t]*[:=]?[ \\t]*(?:eur|€)?[ \\t]*"+NUM)};
    private static Pattern p(String s){return Pattern.compile(s,FLAGS);}
    public static final class Result {
        public final Double liters,price,total;
        public final boolean ambiguous;
        Result(Double l,Double p,Double t,boolean a){liters=l;price=p;total=t;ambiguous=a;}
        public boolean mismatch(){return liters!=null&&price!=null&&total!=null&&Math.abs(liters*price-total)>0.03;}
    }
    private static Set<Double> collect(String text,Pattern[] patterns,double max){Set<Double> out=new LinkedHashSet<>();for(Pattern p:patterns){Matcher m=p.matcher(text);while(m.find()){try{double d=Double.parseDouble(m.group(1).replace(',','.'));if(d>0&&d<=max)out.add(d);}catch(NumberFormatException ignored){}}}return out;}
    private static Double one(Set<Double> s){return s.size()==1?s.iterator().next():null;}
    public static Result parse(String raw){String text=raw==null?"":raw.replace('\u00a0',' ').replace('\u202f',' ');Set<Double> l=collect(text,VOLUME,300),p=collect(text,PRICE,10),t=collect(text,TOTAL,3000);return new Result(one(l),one(p),one(t),l.size()>1||p.size()>1||t.size()>1);}
}
