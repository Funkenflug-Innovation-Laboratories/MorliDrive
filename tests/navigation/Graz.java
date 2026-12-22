package at.mlautner.morlidrive;
public class Graz {
    public static void main(String[] args) throws Exception {
        LocalRoute r=LocalRoute.route(new java.io.File(args[0]),47.0717,15.4312,47.0463,15.4507);
        double length=r.meters[r.lat.length-1];
        System.out.println(length+" m, "+r.lat.length+" nodes, "+r.seconds+" s "+r.turns);
        if(length<3000 || length>15000 || r.turns.size()<2) throw new AssertionError();
    }
}
