package at.mlautner.morlidrive;

import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class Drive98Test {
    @Test public void twoValidLanesAndUnknownData(){
        SpannableStringBuilder text=LaneIndex.arrows("left|through;right|right","Rechts abbiegen");
        ForegroundColorSpan[] colors=text.getSpans(0,text.length(),ForegroundColorSpan.class);
        assertEquals(3,colors.length);
        assertEquals(colors[1].getForegroundColor(),colors[2].getForegroundColor());
        assertNotEquals(colors[0].getForegroundColor(),colors[1].getForegroundColor());
        assertNull(LaneIndex.arrows("none|right","Rechts abbiegen"));
        assertEquals("·  │  ↑  │  ↗",LaneIndex.arrows("none|through|slight_right","Ausfahrt rechts",true).toString());
        assertNull(LaneIndex.arrows("none|through","Ausfahrt rechts",true));
        assertNull(LaneIndex.arrows("left|through","Rechts abbiegen"));
        assertNull(LaneIndex.arrows("through|right","Kreisverkehr · Ausfahrt 2"));
        assertNull(LaneIndex.arrows("left|right","Zwischenziel 1"));
    }
    @Test public void zoomAndHeights(){
        assertEquals(18,MapScene.autoLevel(30,40));
        assertEquals(17,MapScene.autoLevel(90,40));
        assertEquals(2.8,BuildingLayer.elevation(Collections.singletonList(new org.mapsforge.core.model.Tag("building","garage"))),.01);
    }
    @Test public void dateMatchesMap()throws Exception{
        String path=System.getenv("MORLI_TEST_AUSTRIA");Assume.assumeNotNull(path);
        File file=new File(path);
        org.mapsforge.map.reader.MapFile map=new org.mapsforge.map.reader.MapFile(file);
        try{assertEquals(map.getMapFileInfo().mapDate,MapPacks.date(file));}finally{map.close();}
        assertEquals(RegionalMap.COUNTRY,MapPacks.path(new File("at_Steiermark.map")));
        assertEquals("europe/germany/bayern.map",MapPacks.path(new File("europe_germany_bayern.map")));
    }
    private static LocalRoute graz(boolean motorway)throws Exception{
        String path=System.getenv("MORLI_TEST_ROUTER");Assume.assumeNotNull(path);
        return motorway?LocalRoute.route(new File(path),47.135,15.389,46.998,15.444):
                LocalRoute.route(new File(path),47.0717,15.4312,47.0463,15.4507);
    }
    @Test public void actualLaneAndExitMatches()throws Exception{
        LaneIndex index=new LaneIndex(RuntimeEnvironment.getApplication().getAssets().open(LaneIndex.ASSET));
        LaneIndex.current=index;
        RouteRibbon strip=new RouteRibbon(RuntimeEnvironment.getApplication());
        int matches=0,signs=0,edges=0;
        for(LocalRoute r:new LocalRoute[]{graz(false),graz(true)}){
            for(int i=0;i<r.lat.length-1;i++){
                if(index.find(r,i,false)!=null)edges++;
                if(index.find(r,i,true)!=null)System.out.println("Ramp "+i+" "+index.find(r,i,true).value);
            }
            for(int i:r.turns.keySet()){
                LaneIndex.Edge e=index.find(r,i-1,false);
                if(e!=null){
                    System.out.println("Approach "+i+" "+e.value+" "+r.turns.get(i));
                    if(LaneIndex.arrows(e.value,r.turns.get(i),index.find(r,i,true)!=null)!=null){
                        RouteMotion m=new RouteMotion(r,r.meters[i]-2,40,1);
                        Guidance g=new Guidance(r,m.fix,m.segment);
                        strip.render(r,g,m.fix,null);
                        assertEquals(android.view.View.VISIBLE,strip.getChildAt(3).getVisibility());
                        strip.render(r,g,m.fix,"Schätzung");
                        assertEquals(android.view.View.GONE,strip.getChildAt(3).getVisibility());
                        matches++;
                    }
                }
                if(index.find(r,i,true)!=null)signs++;
            }
        }
        System.out.println("Lane edges "+edges+" recommendations "+matches+" exit signs "+signs);
        assertTrue(matches>0);assertTrue(signs>0);
    }
    @Test public void actualTunnel()throws Exception{
        LocalRoute r=graz(true);
        int count=0;
        for(boolean t:r.tunnels)if(t)count++;
        System.out.println("Tunnel edges "+count+" of "+r.lat.length);
        assertTrue(count>0);
    }
    @Test public void previewAndTunnelIsolation()throws Exception{
        LocalRoute r=graz(false);
        RouteMotion pos=new RouteMotion(r,10,36,1000);
        Guidance g=new Guidance(r,pos.fix,pos.segment);
        assertEquals(10,g.traveled,.05);
        assertEquals(0,g.gap,.05);
        assertEquals(0,new RouteMotion(r,-100,0,1000).meters,0);
        assertEquals(r.meters[r.lat.length-1],new RouteMotion(r,1e9,0,1000).meters,0);
        Arrays.fill(r.tunnels,true);
        r.turns.clear();r.turns.put(r.lat.length-1,"Ziel erreicht");
        RouteMotion.Tunnel tunnel=new RouteMotion.Tunnel();
        assertNull(tunnel.advance(r,pos.fix,1000,36));
        RouteMotion estimate=tunnel.advance(r,pos.fix,4000,36);
        assertNotNull(estimate);
        assertEquals(40,estimate.meters,.1);
        double capped=g.limit>0?Math.min(g.limit,36):36;
        assertEquals(40+capped/3.6,tunnel.advance(r,pos.fix,5000,Double.NaN).meters,.1);
        assertEquals(50+capped/3.6,tunnel.advance(r,pos.fix,6000,36).meters,.1);
        assertEquals(0,r.passed);
    }
    @Test public void doubleTurnAndProgress()throws Exception{
        LocalRoute r=graz(false);
        r.turns.clear();
        int a=1,b=2;
        while(r.meters[a]<30)a++;
        b=a+1;
        r.turns.put(a,"Rechts abbiegen");r.turns.put(b,"Links abbiegen");
        Guidance g=new Guidance(r,new RouteMotion(r,0,20,1).fix,1);
        assertTrue(g.then,g.then.contains("Links abbiegen"));
        assertEquals(r.meters[r.lat.length-1],g.traveled+g.remaining,.01);
    }
}
