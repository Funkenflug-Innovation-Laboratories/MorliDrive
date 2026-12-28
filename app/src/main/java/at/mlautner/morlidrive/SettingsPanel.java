package at.mlautner.morlidrive;

import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static at.mlautner.morlidrive.DriveUi.*;

final class SettingsPanel {
    final MainActivity owner;
    final DriveUi ui;
    final LinearLayout root,groups;
    private final List<Group> items=new ArrayList<>();
    private final TextView empty;
    private Group current,open;
    private final EditText search;

    SettingsPanel(MainActivity a,Store db){
        owner=a;ui=new DriveUi(a);
        root=ui.column();
        root.setFocusableInTouchMode(true);
        LinearLayout summary=ui.card(root,db.vehicle().optString("name",Edition.TITLE),GREEN);
        String size=db.get(Cockpit97.key(db,"tank"),"");
        String info=db.calibrated()?Garage.fmt("%,.0f km",db.odo()):"Kilometerstand offen";
        ui.add(summary,ui.text(info+"   ·   "+(size.isEmpty()?"Tankgröße offen":size+" l Tank"),15,TEXT));
        if(Edition.OBD){
            String last=db.get("vin_seen_"+db.vehicleArg(),"");
            ui.add(summary,ui.text((last.isEmpty()?"FIN offen":"FIN gespeichert")+"   ·   "+ObdClient.status,13,MUTED));
            ui.action(summary,"Fahrzeugerkennung",BLUE,()->VehicleCatalog.show(a,db));
        }
        search=new EditText(a);
        search.setHint(Edition.OBD?"Suche · FIN, Karte, API …":"Suche · GPS, Karte, API …");
        search.setSingleLine(true);search.setTextSize(15);
        search.setTextColor(TEXT);search.setHintTextColor(MUTED);
        search.setMinHeight(ui.dp(48));search.setPadding(ui.dp(16),0,ui.dp(16),0);
        search.setBackground(ui.panel(SURFACE,14,BORDER));
        root.addView(search,-1,-2);
        groups=ui.column();ui.add(root,groups);
        empty=ui.text("Keine passende Einstellung",15,MUTED);empty.setVisibility(View.GONE);
        ui.add(root,empty);
        search.addTextChangedListener(new TextWatcher(){
            public void onTextChanged(CharSequence s,int start,int before,int count){filter();}
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable s){}
        });
    }
    private final class Group{
        final LinearLayout card,rows;
        final Button title;
        Group(String name,int icon,int color){
            card=ui.column();card.setBackground(ui.panel(SURFACE,16,BORDER));
            card.setPadding(ui.dp(6),ui.dp(3),ui.dp(6),ui.dp(3));
            ui.add(groups,card);
            title=ui.button(name,color,false,()->{
                if(search.length()>0)search.setText("");
                open=open==this?null:this;filter();
            });
            title.setTextSize(16);title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            title.setStateListAnimator(null);
            title.setBackgroundResource(android.R.drawable.list_selector_background);
            Drawable glyph=owner.getDrawable(icon).mutate();
            glyph.setBounds(0,0,ui.dp(24),ui.dp(24));glyph.setTint(color);
            title.setCompoundDrawablePadding(ui.dp(13));
            title.setCompoundDrawables(glyph,null,null,null);
            card.addView(title,-1,ui.dp(51));
            rows=ui.column();rows.setVisibility(View.GONE);card.addView(rows,-1,-2);
        }
        boolean display(String query){
            boolean match=!query.isEmpty() && title.getText().toString().toLowerCase(Locale.ROOT).contains(query);
            int found=0;
            for(int i=0;i<rows.getChildCount();i++){
                View row=rows.getChildAt(i);
                boolean show=match || row.getTag().toString().contains(query);
                row.setVisibility(show?View.VISIBLE:View.GONE);
                if(show)found++;
            }
            boolean expanded=!query.isEmpty() || open==this;
            rows.setVisibility(expanded?View.VISIBLE:View.GONE);
            card.setVisibility(found>0?View.VISIBLE:View.GONE);
            Drawable more=owner.getDrawable(R.drawable.ic_expand).mutate();
            more.setTint(expanded?GREEN:MUTED);
            more.setBounds(0,0,ui.dp(19),ui.dp(19));
            title.setCompoundDrawables(title.getCompoundDrawables()[0],null,expanded?null:more,null);
            title.setSelected(expanded);
            if(android.os.Build.VERSION.SDK_INT>=30)title.setStateDescription(expanded?"Geöffnet":"Geschlossen");
            return found>0;
        }
    }
    void group(String name,int icon,int color){current=new Group(name,icon,color);items.add(current);}
    void action(String name,String tags,Runnable task){
        Button b=ui.button(name,TEXT,false,()->{if(owner.settingsAllowed())task.run();});
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setStateListAnimator(null);b.setMaxLines(2);b.setTextSize(15);
        b.setPadding(ui.dp(19),ui.dp(7),ui.dp(10),ui.dp(7));
        b.setTag((name+" "+tags).toLowerCase(Locale.ROOT));
        current.rows.addView(b,-1,-2);
    }
    void lock(){
        NavTools.addLock(owner,current.rows);
        current.rows.getChildAt(current.rows.getChildCount()-1).setTag("bedienung nur im stand sperre stillstand");
    }
    void filter(){
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        boolean any=false;
        for(Group g:items)any|=g.display(q);
        empty.setVisibility(any?View.GONE:View.VISIBLE);
    }
}
