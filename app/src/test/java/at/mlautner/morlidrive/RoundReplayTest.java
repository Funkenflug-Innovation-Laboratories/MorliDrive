package at.mlautner.morlidrive;
import org.junit.Test;
import org.mapsforge.core.model.LatLong;
import java.io.*;
import java.util.*;
import static java.lang.Math.*;
import static org.junit.Assert.*;

public class RoundReplayTest {
    static float[] pose(double a) {
        float c=(float)cos(toRadians(a)),s=(float)sin(toRadians(a));
        return new float[]{c,0,-s,-s,0,-c,0,1,0};
    }
    static double rate(double t,int ring){
        if(t>=6 && t<11)return 18;
        if(t>=18 && t<23)return -18;
        if(t>=29 && t<32 || t>=32+ring && t<35+ring)return 20;
        if(t>=32 && t<32+ring)return -270d/ring;
        return 0;
    }
    @Test public void replay()throws Exception{
        for(int ring:new int[]{12,9,6})for(boolean nav:new boolean[]{false,true})for(boolean noise:new boolean[]{false,true})run(ring,nav,noise);
    }
    static void run(int ring,boolean nav,boolean noise)throws Exception{
        MountCompass.Turn sensor=new MountCompass.Turn();
        MapMode.Course c=new MapMode.Course(); MapMode.Camera cam=new MapMode.Camera();
        MapScene.Axis pa=new MapScene.Axis(),ga=new MapScene.Axis(),ma=new MapScene.Axis();
        MountCompass.Calibration calibration=new MountCompass.Calibration();
        double h=0,x=0,y=0,gps=Double.NaN,fused=Double.NaN,bias=0;
        float[] axis=null;
        float pointer=0,plain=0,map=0;
        double maxStep=0,maxJump=0,maxLag=0,maxGps=0,wrong=0,pause=0,dist=0,maxNormal=0,stopMove=0;
        double tx=0,ty=0,sx=0,sy=0,mx=0,my=0,panStart=-2;
        int rejected=0,leaks=0,zoom=16,zooms=0;double zoomAt=-4;
        File out=new File("build","replay-"+ring+"-"+nav+"-"+noise+".csv");
        try(PrintWriter w=new PrintWriter(out)){
        for(int i=0;i<=(63+ring)*60;i++){
            double t=i/60d,omega=rate(t-.5/60,ring),v=t<51+ring?6:max(0,6-(t-51-ring)*1.5);
            if(ring==6 && t>=25 && t<43)v=4;
            if(i>0){
                double mid=toRadians(h+omega/120);
                x+=v*sin(mid)/60;y+=v*cos(mid)/60;dist+=v/60;h+=omega/60;
            }
            double a=min(1,(t-panStart)/.95);
            double px=mx,py=my;
            mx=sx+a*(tx-sx);my=sy+a*(ty-sy);
            float[] r=pose(h+.25*sin(2*t));
            if(i%60==0){
                double dx=0,dy=0;
                if(t==14)dx=500;
                if(t==25)dy=-18;
                if(t==35)dx=24;
                if(t>55+ring){dx=3*sin(t);dy=3*cos(t);}
                if(!noise){dx=0;dy=0;} TripEngine.Fix f=new TripEngine.Fix(i*1000L/60,i*1000L/60,(y+dy)/111194.9266,(x+dx)/111194.9266,v*3.6,4);
                gps=c.update(f,(h+720+(noise&&t==9?180:0))%360,gps);
                if(axis==null && calibration.accept(f,gps,r))axis=MountCompass.forward(r,gps);
                if(cam.accept(f,gps)){
                    if(noise&&(t==14||t==25||t==35))leaks++;
                    double shift=hypot(x+dx-mx,y+dy-my);
                    int turn=nav&&t>=11&&t<18?(int)((18-t)*6):nav&&t>=24&&t<32+ring?(int)((32+ring-t)*6):-1;
                    int level=MapScene.stableZoom(zoom,v*3.6,turn);
                    if(level!=zoom && t-zoomAt>=3.5){
                        zoom=level;zooms++;zoomAt=t;
                        LatLong center=MapScene.zoomCenter(i==0,new LatLong(my/111194.9266,mx/111194.9266),new LatLong(f.lat,f.lon));
                        mx=center.longitude*111194.9266;my=center.latitude*111194.9266;
                    }
                    if(shift>.4 && !(v*3.6<3&&shift<4)){
                        sx=mx;sy=my;tx=x+dx;ty=y+dy;panStart=t;
                    }
                }else if(v>0)rejected++;
            }
            if(i%3==0 && axis!=null && v*3.6>=2){
                double raw=MountCompass.azimuth(r,axis);
                if(i%60==0 && v*3.6>=12){
                    double error=MapMode.delta(raw+bias,gps);
                    if(abs(error)<25)bias=max(-20,min(20,bias+error*.12));
                }
                double next=sensor.update(fused,raw+bias,gps,i*1000L/60);
                if(!Double.isFinite(fused)||abs(MapMode.delta(fused,next))>.25)fused=next;
            }
            double target=Double.isFinite(fused)&&v*3.6>=2?fused:gps;
            float before=pointer;
            if(abs(MapMode.delta(pointer,target))>115){pa.speed=ma.speed=0;pointer=(float)target;map=-pointer;} if(abs(MapMode.delta(plain,gps))>115){ga.speed=0;plain=(float)gps;} pointer=pa.step(pointer,(float)target,1f/60,650);
            map=ma.step(map,(float)-target,1f/60,650);
            plain=ga.step(plain,(float)gps,1f/60,650);
            assertEquals(0,MapMode.delta(-map,pointer),.01);
            double step=MapMode.delta(before,pointer),jump=hypot(mx-px,my-py);
            maxJump=max(maxJump,jump);maxStep=max(maxStep,abs(step));
            if(t>56+ring)stopMove+=jump;
            if(t>=32.7&&t<32+ring&&step>.01)wrong+=step;
            if(t>=32.7&&t<32+ring&&abs(step)<.02)pause+=1d/60;
            if(t>=32&&t<32+ring){maxLag=max(maxLag,abs(MapMode.delta(pointer,h)));maxGps=max(maxGps,abs(MapMode.delta(plain,h)));}
            if(t>=6&&t<23)maxNormal=max(maxNormal,abs(MapMode.delta(pointer,h)));
            if(i%3==0)w.printf(Locale.ROOT,"%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d%n",t,x,y,mx,my,h,pointer,plain,zoom);
        }}
        assertNotNull(axis);
        assertEquals(0,leaks);
        assertEquals(0,stopMove,.001);
        assertTrue(maxJump<.25);
        assertTrue(maxLag<20);
        assertTrue(maxStep<1);
        assertEquals(0,wrong,.01);
        assertEquals(0,pause,.01);
        if(nav)assertTrue(zooms>0);
        System.out.printf(Locale.ROOT,"ring=%d nav=%b noise=%b dist=%.1f maxframe=%.3fm angle=%.2f lag=%.1f lagGPS=%.1f curves=%.1f wrong=%.1f pause=%.2f rejected=%d leaks=%d stop=%.1f zooms=%d%n",ring,nav,noise,dist,maxJump,maxStep,maxLag,maxGps,maxNormal,wrong,pause,rejected,leaks,stopMove,zooms);
    }
}
