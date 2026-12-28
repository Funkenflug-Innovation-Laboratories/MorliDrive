package at.mlautner.morlidrive;

import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.concurrent.Callable;

/** A read-only reveal. Saved secrets never become input for a different URL. */
final class SecretField {
    private static final int SECURE=WindowManager.LayoutParams.FLAG_SECURE;
    private SecretField(){}
    private static final java.util.Map<Window,Runnable> visible=new java.util.WeakHashMap<>();

    static void attach(DriveUi ui,EditText input,Window window,Callable<String> read,EditText... binding){
        LinearLayout parent=(LinearLayout)input.getParent();
        int at=parent.indexOfChild(input);
        ViewGroup.LayoutParams layout=input.getLayoutParams();
        parent.removeView(input);
        LinearLayout row=ui.row();
        parent.addView(row,at,layout);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImeOptions(input.getImeOptions()|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        row.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=ui.text("",15,DriveUi.TEXT);
        value.setSaveEnabled(false);
        value.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        value.setBackground(ui.panel(DriveUi.BACKGROUND,9,DriveUi.BLUE));
        value.setPadding(ui.dp(12),ui.dp(10),ui.dp(12),ui.dp(10));
        value.setVisibility(View.GONE);
        row.addView(value,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton eye=new ImageButton(input.getContext());
        eye.setBackgroundResource(android.R.drawable.list_selector_background);
        eye.setColorFilter(DriveUi.BLUE);
        row.addView(eye,ui.dp(50),ui.dp(50));
        class Reveal implements Runnable,View.OnAttachStateChangeListener,
                ViewTreeObserver.OnWindowFocusChangeListener,TextWatcher {
            boolean secured;
            public void run(){
                row.removeCallbacks(this);
                value.setText("");
                value.setVisibility(View.GONE);
                input.setVisibility(View.VISIBLE);
                eye.setImageResource(R.drawable.ic_eye);
                eye.setContentDescription("Zugang anzeigen");
                if(visible.get(window)==this)visible.remove(window);
                if(secured){window.clearFlags(SECURE);secured=false;}
            }
            void toggle(){
                if(value.getVisibility()==View.VISIBLE){run();return;}
                try{
                    String content=input.length()>0?input.getText().toString():read.call();
                    if(content==null || content.isEmpty()){input.setError("Noch kein Zugang gespeichert");return;}
                    Runnable prior=visible.put(window,this);
                    if(prior!=null)prior.run();
                    if((window.getAttributes().flags&SECURE)==0){window.addFlags(SECURE);secured=true;}
                    value.setText(content);
                    input.setVisibility(View.GONE);
                    value.setVisibility(View.VISIBLE);
                    eye.setImageResource(R.drawable.ic_eye_closed);
                    eye.setContentDescription("Zugang verbergen");
                    row.postDelayed(this,20000);
                }catch(Exception e){run();input.setError("Zugang oder Serveradresse prüfen");}
            }
            public void onViewAttachedToWindow(View v){v.getViewTreeObserver().addOnWindowFocusChangeListener(this);}
            public void onViewDetachedFromWindow(View v){
                v.getViewTreeObserver().removeOnWindowFocusChangeListener(this);run();
            }
            public void onWindowFocusChanged(boolean focus){if(!focus)run();}
            public void beforeTextChanged(CharSequence s,int start,int count,int after){if(value.getVisibility()==View.VISIBLE)run();}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){}
        }
        Reveal toggle=new Reveal();
        toggle.run();
        row.addOnAttachStateChangeListener(toggle);
        input.addTextChangedListener(toggle);
        for(EditText v:binding)v.addTextChangedListener(toggle);
        eye.setOnClickListener(v->toggle.toggle());
        value.setOnClickListener(v->toggle.run());
    }
}
