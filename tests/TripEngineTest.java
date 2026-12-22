import at.mlautner.morlidrive.TripEngine;
public class TripEngineTest {
  static TripEngine.Fix f(long t,double lon,double speed,double acc){return new TripEngine.Fix(t,1700000000000L+t,47,lon,speed,acc);}
  static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS: "+label);}
  public static void main(String[] args){
    TripEngine e=new TripEngine(); double x=15;
    for(int i=0;i<10;i++){e.accept(f(i*1000,x+i*.0001,36,5));}check(!e.active,"No start before 10s");
    check(e.accept(f(10000,x+.001,36,5))==TripEngine.Event.START,"Automatic start at 10s");
    check(e.distanceM>70&&e.distanceM<80,"Pre-start distance included");
    double before=e.distanceM;e.accept(f(11000,x+.0011,36,90));check(e.distanceM==before,"Reject inaccurate fix");
    e.accept(f(12000,x+.0012,36,5));check(e.distanceM>before,"Moving distance accrues");
    before=e.distanceM;e.accept(f(13000,x+.1,36,5));check(e.distanceM==before,"Reject implausible jump");
    for(int i=14;i<313;i++)e.accept(f(i*1000,x+.1,0,5));check(e.active,"Do not end at traffic light");
    check(e.accept(f(313000,x+.1,0,5))==TripEngine.Event.STOP,"Automatic stop after 5 minutes");
    TripEngine jump=new TripEngine();
    for(int i=0;i<15;i++){
      double lon=x+.0001*i+(i>=5?.08:0);
      check(jump.accept(f(i*1000,lon,36,4))==TripEngine.Event.NONE && !jump.active,"No early start after jump at second "+i);
    }
    check(jump.candidate==5000 && jump.candidateFirst.mono==5000,"Jump resets start time");
    check(jump.accept(f(15000,x+.0815,36,4))==TripEngine.Event.START && jump.distanceM>70 && jump.distanceM<80,"Only new ten-second window counts");
    TripEngine gap=new TripEngine();gap.accept(f(0,x,40,5));gap.accept(f(20000,x+.002,40,5));check(!gap.active,"Gap resets start candidate");
    TripEngine e2=new TripEngine();for(int i=0;i<=10;i++)e2.accept(f(i*1000,x+i*.0001,36,5));before=e2.distanceM;e2.accept(f(100000,x+.01,36,5));check(e2.distanceM==before,"No distance invented through GPS gap");
  }
}
