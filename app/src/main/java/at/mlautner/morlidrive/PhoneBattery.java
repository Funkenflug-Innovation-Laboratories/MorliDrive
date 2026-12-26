package at.mlautner.morlidrive;

import android.content.*;
import android.os.BatteryManager;
import android.view.Gravity;
import android.widget.TextView;

/** Small, passive phone battery readout for immersive driving mode. */
final class PhoneBattery extends TextView {
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){update(intent);}
    };
    PhoneBattery(Context context){
        super(context);
        setGravity(Gravity.CENTER);
        setTag("phone-battery");
        setMaxLines(1);
        setTextSize(12);
        setIncludeFontPadding(false);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        update(getContext().registerReceiver(receiver,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }
    @Override protected void onDetachedFromWindow(){
        getContext().unregisterReceiver(receiver);
        super.onDetachedFromWindow();
    }
    void update(Intent i){
        if(i==null)return;
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        int scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,0);
        int status=i.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
        boolean charging=status==BatteryManager.BATTERY_STATUS_CHARGING;
        boolean full=status==BatteryManager.BATTERY_STATUS_FULL;
        int pct=level>=0 && scale>0?Math.min(100,Math.round(level*100f/scale)):-1;
        String amount=pct<0?"–":getResources().getString(R.string.phone_charge,pct);
        setText(amount);
        setCompoundDrawablesRelativeWithIntrinsicBounds(charging?R.drawable.ic_power_bolt:
                full?R.drawable.ic_power_full:0,0,0,0);
        setCompoundDrawablePadding(Math.round(2*getResources().getDisplayMetrics().density));
        setTextColor(charging || full?DriveUi.GREEN:pct>=0 && pct<=15?DriveUi.AMBER:DriveUi.MUTED);
        String detail="Handyakku "+amount+(charging?", lädt":full?", voll":", lädt nicht");
        setContentDescription(detail);
        setTooltipText(detail);
    }
}
