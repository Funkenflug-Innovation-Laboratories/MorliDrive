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
        private boolean dragging, pinch, startedFollowing;
        private Runnable pending;

        boolean moved(View view,MotionEvent event){
            touch(view,event,true,()->{},()->{});
            return dragging && !pinch;
        }

        void touch(View view, MotionEvent event, boolean following, Runnable detach, Runnable restore) {
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(pending!=null)view.removeCallbacks(pending);
                startX=event.getX();
                startY=event.getY();
                dragging=pinch=false;
                startedFollowing=following;
            }else if(event.getPointerCount()>1){
                if(!pinch && startedFollowing && dragging)restore.run();
                pinch=true;
            }
            if(pinch){
                // Mapsforge can move the pivot until the zoom animation finishes.
                if(startedFollowing && (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL)){
                    restore.run();
                    pending=restore;
                    view.postDelayed(restore,350);
                }
                return;
            }
            if(action==MotionEvent.ACTION_MOVE && !dragging && startedFollowing){
                int slop=android.view.ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
                if(Math.hypot(event.getX()-startX,event.getY()-startY)>slop){
                    dragging=true;
                    detach.run();
                }
            }
        }
    }

    void pause() { paused=true; timer.removeCallbacks(hide); }
    void resume() { paused=false; reveal(); }
}
