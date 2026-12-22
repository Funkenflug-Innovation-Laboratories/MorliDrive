package at.mlautner.morlidrive;
import java.io.File;
import java.util.*;
public class Choices {
 public static void main(String[] args)throws Exception{
  for(boolean shorter:new boolean[]{false,true}){
   LocalRoute route=LocalRoute.route(new File(args[0]),47.0717,15.4312,47.0463,15.4507,shorter);
   int n=route.lat.length;
   Set<Integer> signs=new TreeSet<>();
   for(int v:route.limits)signs.add(v);
   System.out.println("distance mode "+shorter+" · "+route.meters[n-1]+" m · "+route.seconds+" sec · "+signs);
   if(route.seconds<=0 || route.meters[n-1]<3000 || signs.size()<2)throw new AssertionError();
  }
 }
}
