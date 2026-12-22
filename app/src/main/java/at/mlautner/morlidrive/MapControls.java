package at.mlautner.morlidrive;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

/** Only chrome is hidden. Routing, warnings and map gestures stay active. */
final class MapControls {
    private final Handler timer = new Handler(Looper.getMainLooper());
    private View[] views = {};
    private boolean paused;
    private final Runnable hide = () -> {
        if (views.length == 0) return;
        AccessibilityManager access = views[0].getContext().getSystemService(AccessibilityManager.class);
        if (access != null && access.isTouchExplorationEnabled()) return;
        for (View v : views) v.setVisibility(View.GONE);
    };

    void bind(View... controls) {
        timer.removeCallbacks(hide);
        views = controls;
        reveal();
    }

    private void reveal() {
        timer.removeCallbacks(hide);
        for (View v : views) v.setVisibility(View.VISIBLE);
        if (!paused && views.length>0) timer.postDelayed(hide,10000);
    }

    void touch(MotionEvent event) {
        if (views.length==0) return;
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: timer.removeCallbacks(hide); break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: reveal(); break;
        }
    }

    static final class Drag {
        private float startX, startY;
        private boolean dragging;

        boolean moved(View view, MotionEvent event) {
            if (event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                startX=event.getX();
                startY=event.getY();
                dragging=false;
            }
            if (event.getActionMasked()!=MotionEvent.ACTION_MOVE) return false;
            if (!dragging) {
                int slop=android.view.ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
                dragging=Math.hypot(event.getX()-startX,event.getY()-startY)>slop;
            }
            return dragging;
        }
    }

    void pause() { paused=true; timer.removeCallbacks(hide); }
    void resume() { paused=false; reveal(); }
}
