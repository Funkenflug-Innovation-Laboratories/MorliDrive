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
    private boolean paused,hidden;
    private static void reset(View v){
        v.animate().cancel();
        v.setAlpha(1f);v.setTranslationY(0);
    }
    private static float offset(View v){
        if(!MotionOptions.prefs(v.getContext()).getBoolean("slide",true))return 0;
        return (v.getY()<v.getRootView().getHeight()*.25f && !(v instanceof CenterButton)?-1:1)
                *v.getResources().getDisplayMetrics().density*16;
    }
    private static void transition(View v,boolean show){
        v.animate().cancel();
        int duration=MotionOptions.fade(v.getContext());
        if(duration==0 || !v.isLaidOut() || !android.animation.ValueAnimator.areAnimatorsEnabled()){
            reset(v);
            v.setVisibility(show?View.VISIBLE:View.GONE);
            return;
        }
        if(show && v.getVisibility()!=View.VISIBLE){
            v.setAlpha(0f);v.setTranslationY(offset(v));v.setVisibility(View.VISIBLE);
        }
        v.animate().alpha(show?1:0).translationY(show?0:offset(v)).setDuration(duration)
            .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
            .withEndAction(()->{
                if(!show)v.setVisibility(View.GONE);
                v.setAlpha(1f);v.setTranslationY(0);
            }).start();
    }
    private final Runnable hide = () -> {
        if (views.length == 0) return;
        AccessibilityManager access = views[0].getContext().getSystemService(AccessibilityManager.class);
        if (access != null && access.isTouchExplorationEnabled()) return;
        hidden=true;
        for (View v : views) {
            if(v instanceof CenterButton && !v.isSelected())continue;
            transition(v,false);
        }
    };

    void bind(View... controls) {
        timer.removeCallbacks(hide);
        for(View old:views)reset(old);
        hidden=false;
        views = controls;
        reveal();
    }

    private void reveal() {
        timer.removeCallbacks(hide);
        for(View v:views){
            if(hidden)transition(v,true);
            else v.setVisibility(View.VISIBLE);
        }
        hidden=false;
        if(!paused && views.length>0){
            int seconds=MotionOptions.delay(views[0].getContext());
            if(seconds>0)timer.postDelayed(hide,seconds*1000L);
        }
    }

    void touch(MotionEvent event) {
        if (views.length==0) return;
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                timer.removeCallbacks(hide);
                if(hidden)for(View v:views)if(v.getVisibility()==View.VISIBLE)reset(v);
                break;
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
