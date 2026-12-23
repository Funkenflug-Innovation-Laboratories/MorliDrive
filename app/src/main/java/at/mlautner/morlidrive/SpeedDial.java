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
    SpeedDial(Context context) {
        super(context);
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

    @Override protected void onDraw(Canvas canvas) {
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
