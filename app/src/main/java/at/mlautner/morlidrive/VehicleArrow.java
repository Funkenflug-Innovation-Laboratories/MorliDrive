package at.mlautner.morlidrive;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** A raised chevron in a local east/forward/up coordinate system. */
final class VehicleArrow extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final float[] x=new float[10],y=new float[10];
    private boolean tilted;
    private final int tint;
    int angle=38;
    private float heading,cos=1,sin;
    void course(float degrees){
        if(heading==degrees)return;
        heading=degrees;
        cos=(float)Math.cos(Math.toRadians(degrees));
        sin=(float)Math.sin(Math.toRadians(degrees));
        invalidate();
    }

    VehicleArrow(Context context) {
        super(context);
        tint=Palette.color(context,"arrow",0);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void pitch(boolean enabled){if(tilted!=enabled){tilted=enabled;invalidate();}}

    private void vertex(int i,float east,float forward,float up){
        float across=east*cos+forward*sin;
        forward=forward*cos-east*sin;
        east=across;
        double pitch=tilted ? Math.toRadians(angle) : 0;
        double depth=forward*Math.sin(pitch)-up*Math.cos(pitch);
        float k=(float)(155/(155+depth));
        x[i]=32+east*k*.91f;
        y[i]=32-(float)(forward*Math.cos(pitch)+up*Math.sin(pitch))*k*.90f;
    }

    private void face(int color,int... corners){
        if(tint!=0){
            float shade=(Color.red(color)+Color.green(color))/440f;
            color=Color.rgb(Math.round(Color.red(tint)*shade),Math.round(Color.green(tint)*shade),Math.round(Color.blue(tint)*shade));
        }
        path.rewind();
        path.moveTo(x[corners[0]],y[corners[0]]);
        for(int i=1;i<corners.length;i++)path.lineTo(x[corners[i]],y[corners[i]]);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void rim(Canvas canvas,float width,int color){
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        paint.setStrokeWidth(width);
        canvas.drawPath(path,paint);
    }

    @Override protected void onDraw(Canvas c){
        float s=getWidth()/64f;
        c.save();
        c.scale(s,s);
        float lift=tilted?6:0;
        vertex(0,0,29,0);vertex(1,21,-17,0);vertex(2,0,-9,0);vertex(3,-21,-17,0);
        vertex(4,0,29,lift);vertex(5,21,-17,lift);vertex(6,0,-9,lift);vertex(7,-21,-17,lift);
        vertex(8,0,-8,tilted?15:0);
        if(tilted){
            c.save();c.translate(1,3);
            face(0x65051629,0,1,2,3);c.drawPath(path,paint);rim(c,6,0x35051629);
            c.restore();
            face(0xff713407,0,1,2,3);c.drawPath(path,paint);rim(c,4,0xff15263a);
            for(int i=0;i<4;i++){
                int j=(i+1)%4;
                if(x[j]<x[i]){
                    face(i%2==0?0xff914012:0xffbf5b15,i,j,j+4,i+4);
                    c.drawPath(path,paint);
                }
            }
        }
        face(0xffed7612,4,5,6,7);
        rim(c,5,0xff122539);
        rim(c,3,0xfff9fcff);
        face(0xffef650d,4,5,8);c.drawPath(path,paint);
        face(0xffffb920,4,8,7);c.drawPath(path,paint);
        face(0xffd95408,5,6,8);c.drawPath(path,paint);
        face(0xffff9414,6,7,8);c.drawPath(path,paint);
        paint.setStrokeWidth(1.3f);paint.setColor(0xffffe28b);
        c.drawLine(x[4],y[4],x[8],y[8],paint);
        c.restore();
    }
}
