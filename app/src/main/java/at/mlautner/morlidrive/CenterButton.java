package at.mlautner.morlidrive;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageButton;

/** Recenter control shared by the cockpit, fullscreen map and offline navigator. */
final class CenterButton extends ImageButton {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    static CenterButton attach(FrameLayout parent, Runnable action) {
        CenterButton b = new CenterButton(parent);
        float dp = parent.getResources().getDisplayMetrics().density;
        int side = Math.round(54 * dp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(side, side, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, Math.round(10 * dp), Math.round(12 * dp));
        b.setOnClickListener(v -> action.run());
        b.setOnLongClickListener(v->{
            android.content.SharedPreferences prefs=MapScene.settings(v.getContext());
            boolean north=!prefs.getBoolean("northUp",false);
            prefs.edit().putBoolean("northUp",north).apply();
            android.widget.Toast.makeText(v.getContext(),north?"Norden oben":"Fahrtrichtung oben",android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });
        parent.addView(b, lp);
        return b;
    }

    private CenterButton(FrameLayout parent) {
        super(parent.getContext());
        setBackground(null);
        setElevation(6 * getResources().getDisplayMetrics().density);
        setContentDescription("Auf meine GPS-Position zentrieren");
        setContentDescription("GPS zentrieren · lang drücken für Kartenausrichtung");
        setTag("gps-center");
        setScaleType(ScaleType.CENTER);
    }

    @Override protected void onDraw(Canvas c) {
        float r = Math.min(getWidth(), getHeight()) / 2f;
        c.save();
        c.translate(getWidth()/2f, getHeight()/2f);
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(isPressed() ? 0xff155580 : 0xf4122139);
        c.drawCircle(0, 0, r, ink);
        ink.setColor(isSelected() ? 0xff76d5ff : 0xffffffff);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeWidth(r * .10f);
        ink.setStyle(Paint.Style.STROKE);
        c.drawCircle(0, 0, r * .48f, ink);
        for (int i=0;i<4;i++) {
            c.drawLine(0, r*.49f, 0, r*.70f, ink);
            c.rotate(90);
        }
        ink.setStyle(Paint.Style.FILL);
        if (isSelected()) c.drawCircle(0,0,r*.23f,ink);
        c.restore();
    }
}
