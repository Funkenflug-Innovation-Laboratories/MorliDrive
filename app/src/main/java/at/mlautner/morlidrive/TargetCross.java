package at.mlautner.morlidrive;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class TargetCross extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    TargetCross(Context context) {
        super(context);
        setTag("target-cross");
        setContentDescription("Ziel in der Kartenmitte");
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }
    @Override protected void onDraw(Canvas canvas){
        float unit=getResources().getDisplayMetrics().density;
        canvas.translate(getWidth()/2f,getHeight()/2f);
        canvas.scale(unit,unit);
        for(int pass=0;pass<2;pass++){
            pen.setColor(pass==0 ? 0xff09152b : 0xffffc133);
            pen.setStrokeWidth(pass==0 ? 5 : 2);
            canvas.drawCircle(0,0,15,pen);
            for(int i=0;i<4;i++){ canvas.drawLine(0,7,0,24,pen);canvas.rotate(90); }
            canvas.drawPoint(0,0,pen);
        }
    }
}
