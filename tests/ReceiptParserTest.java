import at.mlautner.morlidrive.ReceiptParser;
public class ReceiptParserTest {
 static int n; static void eq(Double a,Double b){if(a==null?b!=null:b==null||Math.abs(a-b)>0.00001)throw new AssertionError(a+" != "+b);n++;} static void ok(boolean b){if(!b)throw new AssertionError();n++;}
 public static void main(String[] args){
  ReceiptParser.Result r=ReceiptParser.parse("Diesel\n52,40 l\nLiterpreis: 1,529\nGesamtbetrag EUR 80,12");eq(r.liters,52.4);eq(r.price,1.529);eq(r.total,80.12);ok(!r.mismatch());
  r=ReceiptParser.parse("Menge: 40.25\n1.599 EUR/L\nZu zahlen: 64.36");eq(r.liters,40.25);eq(r.price,1.599);eq(r.total,64.36);
  r=ReceiptParser.parse("Diesel 20,00 l\nBenzin 30,00 l\n1,6 EUR/l");eq(r.liters,null);ok(r.ambiguous);
  r=ReceiptParser.parse("20,00 l\n1,500 €/l\nSumme 35,00");ok(r.mismatch());eq(r.price,1.5);
  r=ReceiptParser.parse("Datum 11.12.2026\nKarte 1234\nUSt 20,00 %\nGesamt 40,00");eq(r.liters,null);eq(r.price,null);eq(r.total,40.0);
  r=ReceiptParser.parse(null);eq(r.liters,null);eq(r.price,null);eq(r.total,null);
  r=ReceiptParser.parse("45,60\u00a0Liter\nPreis pro Liter: 1,449\nSumme 66,07");eq(r.liters,45.6);eq(r.price,1.449);ok(!r.mismatch());
  r=ReceiptParser.parse("40,00 L\nLiterpreis 1,500\nEinzelpreis 1,600");eq(r.price,null);ok(r.ambiguous);
  r=ReceiptParser.parse("50,00 l\n50,00 l\nLiterpreis 1,5\nGesamt 75,00");eq(r.liters,50.0);ok(!r.ambiguous);
  System.out.println(n+" receipt parser assertions passed");
 }
}
