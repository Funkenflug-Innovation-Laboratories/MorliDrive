package at.mlautner.morlidrive;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class SpeedDial extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF(-66, -66, 66, 66);
    private final Typeface digits = Typeface.create("sans-serif", Typeface.BOLD);
    private String value = "–";
    private float sweep;

    int accent=DriveUi.BLUE;
    boolean dual,stacked;
    int referenceWidthPx;
    private String ecu="–",accuracy="GPS –";
    private final int obdColor;
    private final DisplaySpeed gpsDisplay=new DisplaySpeed(),obdDisplay=new DisplaySpeed();
    private final Runnable sample=new Runnable(){
        public void run(){
            if(!isShown())return;
            refreshSpeed();
            postDelayed(this,100);
        }
    };
    @Override public void onVisibilityAggregated(boolean visible){
        super.onVisibilityAggregated(visible);
        removeCallbacks(sample);
        if(visible)post(sample);
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(sample);
        super.onDetachedFromWindow();
    }
    static double liveObd(ObdClient.Snapshot data,long now){
        Long when=data==null?null:data.times.get(13);
        return when!=null && now>=when && now-when<=3000?data.get(13):Double.NaN;
    }
    void refreshSpeed(){
        long now=android.os.SystemClock.elapsedRealtime();
        TripEngine.Fix fix=DriveService.latest;
        boolean fresh=fix!=null && now-fix.mono>=0 && now-fix.mono<=TripEngine.START_MS;
        double obd=liveObd(ObdClient.latest,now);
        boolean live=Double.isFinite(obd);
        double gps=gpsDisplay.update(fresh?fix.kmh:Double.NaN,now,live);
        double motor=obdDisplay.update(obd,now,live);
        String next=live?Long.toString(Math.round(motor)):"–";
        String quality=fresh?"GPS ±"+Math.round(fix.accuracy)+" m":"GPS –";
        String before=value;
        setSpeed(!dual && live?motor:gps);
        if(dual && (!before.equals(value) || !next.equals(ecu) || !quality.equals(accuracy))){
            ecu=next;accuracy=quality;
            setContentDescription(accuracy+", GPS "+value+" km/h, OBD "+ecu+" km/h");
            invalidate();
        }
    }
    SpeedDial(Context context) {
        super(context);
        obdColor=Palette.color(context,"obd",DriveUi.GREEN);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription("Geschwindigkeit unbekannt");
    }

    void setSpeed(double kmh) {
        String next = Double.isFinite(kmh) && kmh >= 0 ? Long.toString(Math.round(kmh)) : "–";
        if (value.equals(next)) return;
        value = next;
        sweep = next.equals("–") ? 0 : (float)Math.min(1, kmh / 200) * 240;
        setContentDescription(next.equals("–") ? "Geschwindigkeit unbekannt" : next + " km/h");
        invalidate();
    }

    float stackedScale(){
        int width=referenceWidthPx>0?referenceWidthPx:getWidth();
        return Math.min(width/146f,getHeight()/148f);
    }

    private void drawRow(Canvas canvas,float center,String label,String number,int color){
        canvas.save();
        canvas.translate(getWidth()/2f,center);
        float scale=stackedScale();
        canvas.scale(scale,scale);
        ink.setStyle(Paint.Style.FILL);
        ink.setTypeface(digits);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextSize(13);
        ink.setColor(color);
        canvas.drawText(label,0,-17,ink);
        ink.setTextAlign(Paint.Align.LEFT);
        ink.setTextSize(12);
        float unit=ink.measureText("km/h");
        ink.setTextSize(41);
        float width=ink.measureText(number);
        float start=-(width+5+unit)/2;
        canvas.drawText(number,start,20,ink);
        ink.setColor(DriveUi.MUTED);
        ink.setTextSize(12);
        canvas.drawText("km/h",start+width+5,18,ink);
        ink.setTextAlign(Paint.Align.CENTER);
        canvas.restore();
    }

    @Override protected void onDraw(Canvas canvas) {
        if(dual && stacked){
            drawRow(canvas,getHeight()*.25f,accuracy,value,accent);
            drawRow(canvas,getHeight()*.75f,"OBD",ecu,obdColor);
            ink.setColor(DriveUi.BORDER);
            ink.setStrokeWidth(getResources().getDisplayMetrics().density);
            float left=getWidth()*.13f,right=getWidth()*.87f;
            float mid=getHeight()*.5f,bottom=getHeight()-ink.getStrokeWidth();
            canvas.drawLine(left,mid,right,mid,ink);
            canvas.drawLine(left,bottom,right,bottom,ink);
            return;
        }
        if(dual){
            float scale=Math.min(getWidth()/200f,getHeight()/108f);
            canvas.save();
            canvas.translate(getWidth()/2f,getHeight()/2f);
            canvas.scale(scale,scale);
            ink.setStyle(Paint.Style.FILL);
            ink.setTypeface(digits);
            ink.setTextSize(13);
            ink.setColor(accent);canvas.drawText(accuracy,-49,-32,ink);
            ink.setColor(obdColor);canvas.drawText("OBD",49,-32,ink);
            ink.setTextSize(44);
            ink.setColor(accent);canvas.drawText(value,-49,14,ink);
            ink.setColor(obdColor);canvas.drawText(ecu,49,14,ink);
            ink.setColor(DriveUi.MUTED);ink.setTextSize(13);
            canvas.drawText("km/h",-49,37,ink);canvas.drawText("km/h",49,37,ink);
            ink.setColor(DriveUi.BORDER);ink.setStrokeWidth(1);
            canvas.drawLine(0,-38,0,38,ink);
            canvas.restore();return;
        }
        float scale = Math.min(getWidth()/154f, getHeight()/120f);
        canvas.save();
        canvas.translate(getWidth()/2f, getHeight()/2f + 14*scale);
        canvas.scale(scale, scale);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(7);
        ink.setColor(0xff304b60);
        canvas.drawArc(arc,150,240,false,ink);
        ink.setColor(accent);
        if (sweep > 0) canvas.drawArc(arc,150,sweep,false,ink);
        canvas.save();
        canvas.rotate(150);
        ink.setStrokeWidth(1.6f);
        for (int i=0;i<=20;i++) {
            ink.setColor(i*12 <= sweep ? accent : 0xff7992a8);
            canvas.drawLine(i%5==0 ? 52 : 56,0,58,0,ink);
            canvas.rotate(12);
        }
        canvas.restore();
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(DriveUi.TEXT);
        ink.setTypeface(digits);
        ink.setTextSize(value.length()>2 ? 48 : 58);
        canvas.drawText(value,0,10,ink);
        ink.setColor(accent);
        ink.setTextSize(14);
        canvas.drawText("km/h",0,32,ink);
        canvas.restore();
    }
}
