package at.mlautner.morlidrive;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class Archive97 {
    final MainActivity a;
    Archive97(MainActivity a){this.a=a;}
    void menu(Store db){
        new DriveDialog(a).setTitle("Daten und Sicherung").setItems(new String[]{
                "Fahrten als PDF","Fahrten als Excel-Datei","Verschlüsselt sichern","Sicherung wiederherstellen"},(d,i)->{
            boolean restore=i==3;
            if(restore && (DriveService.running || DawarichSettings.SYNCING.get())){
                a.toast("Zuerst GPS stoppen und Übertragung abwarten");return;
            }
            String[] types={"application/pdf","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","application/octet-stream","*/*"};
            Intent intent=new Intent(restore?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(types[i]);
            if(!restore)intent.putExtra(Intent.EXTRA_TITLE,"Spurfalke-"+System.currentTimeMillis()+new String[]{".pdf",".xlsx",".mdbak"}[i]);
            a.startActivityForResult(intent,970+i);
        }).show();
    }
    void result(Store db,int code,int result,Intent data){
        if(result!=Activity.RESULT_OK || data==null || data.getData()==null || !a.settingsAllowed())return;
        if(code<972){run(code,data,new char[0],db.vehicleArg());return;}
        boolean restore=code==973;
        DriveUi ui=new DriveUi(a);
        LinearLayout box=ui.column();
        ui.add(box,ui.text(restore?"Ersetzt alle Fahrzeuge, Fahrten, GPS-Punkte, Markierungen, Tankdaten, Ausgaben und Wartungstermine. Verbindungen und Fahrzeug-Tags danach neu zuordnen. GPS muss gestoppt sein.":
              "Alle Fahrzeuge, Fahrten, GPS-Punkte, Markierungen, Tankdaten, Ausgaben und Wartungstermine. Ohne Karten, Favoriten, API-Schlüssel und App-Einstellungen. Passwort sicher aufbewahren.",15,DriveUi.TEXT));
        EditText pw=ui.field(box,"Passwort","Mindestens 12 Zeichen","",129);pw.setSaveEnabled(false);
        EditText again=restore?null:ui.field(box,"Wiederholen","","",129);
        if(again!=null)again.setSaveEnabled(false);
        AlertDialog ask=new DriveDialog(a).setTitle(restore?"Daten ersetzen?":"Sicherung").setView(ui.scroll(box)).setNegativeButton("Abbrechen",null).create();
        ui.action(box,restore?"Ersetzen":"Sichern",restore?DriveUi.RED:DriveUi.GREEN,()->{
            if(pw.length()<12 || again!=null && !android.text.TextUtils.equals(pw.getText(),again.getText())){pw.setError("Passwort prüfen");return;}
            char[] chars=new char[pw.length()];pw.getText().getChars(0,pw.length(),chars,0);
            pw.setText("");if(again!=null)again.setText("");
            ask.dismiss();run(code,data,chars,db.vehicleArg());
        });ask.show();
    }
    void run(int code,Intent data,char[] pw,String vehicle){
        AlertDialog wait=new DriveDialog(a).setTitle("Daten werden verarbeitet …").setCancelable(false).show();
        new Thread(()->{
            String message="Fertig";
            try(Store db=new Store(a.getApplicationContext())){
                ContentResolver resolver=a.getContentResolver();
                if(code==973){
                    try(InputStream input=resolver.openInputStream(data.getData())){Backup97.restore(db,input,pw);}
                }else try(OutputStream out=resolver.openOutputStream(data.getData(),"wt")){
                    if(code==972)Backup97.save(db,out,pw);
                    else{
                        JSONArray trips=db.query("SELECT * FROM trips WHERE vehicle_id=? ORDER BY started",vehicle);
                        if(code==970)pdf(out,trips);else excel(out,trips);
                    }
                }
            }catch(Exception e){message=code==973?"Sicherung, Passwort und GPS-Status prüfen":"Export fehlgeschlagen. Speicher und Dateigröße prüfen.";}
            finally{Arrays.fill(pw,'\0');}
            String text=message;
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                wait.dismiss();a.toast(text);
                if(code==973 && "Fertig".equals(text))a.recreate();
            });
        },"Morli archive").start();
    }

    static String[] cells(JSONObject t){
        if(t==null)return new String[]{"Start","Ende","km","Art","Notiz"};
        java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY);
        return new String[]{f.format(new Date(t.optLong("started"))),t.isNull("ended")?"offen":f.format(new Date(t.optLong("ended"))),
            String.format(Locale.ROOT,"%.2f",t.optDouble("meters",0)/1000),t.optString("purpose",""),t.optString("note","")};
    }
    static void pdf(OutputStream out,JSONArray rows)throws IOException{
        PdfDocument doc=new PdfDocument();try{
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            int i=0,page=0;
            do{
                PdfDocument.Page sheet=doc.startPage(new PdfDocument.PageInfo.Builder(842,595,++page).create());
                Canvas c=sheet.getCanvas();
                p.setTextSize(20);p.setColor(0xff14324a);c.drawText("Spurfalke   /   Fahrtenbuch",28,40,p);
                p.setTextSize(11);c.drawText(""+page,790,40,p);
                int[] x={28,158,288,353,460,815};
                for(int line=0;line<23;line++){
                    if(line>0 && i>=rows.length())break;
                    String[] data=cells(line==0?null:rows.optJSONObject(i++));
                    p.setColor(line==0?0xff007383:0xff142437);
                    for(int j=0;j<5;j++){
                        String s=data[j].replace('\n',' ');
                        int len=p.breakText(s,true,x[j+1]-x[j]-16,null);
                        c.drawText(len<s.length()?s.substring(0,len)+"…":s,x[j],76+line*22,p);
                    }
                }
                doc.finishPage(sheet);
            }while(i<rows.length());
            doc.writeTo(out);
        }finally{doc.close();}
    }
    static void part(ZipOutputStream zip,String path,String body)throws IOException{
        zip.putNextEntry(new ZipEntry(path));zip.write(body.getBytes(StandardCharsets.UTF_8));zip.closeEntry();
    }
    static void excel(OutputStream out,JSONArray rows)throws IOException{
        try(ZipOutputStream zip=new ZipOutputStream(out)){
            String ns="http://schemas.openxmlformats.org/",ss=ns+"spreadsheetml/2006/main", rel=ns+"officeDocument/2006/relationships";
            String root="<Relationships xmlns='"+ns+"package/2006/relationships'><Relationship Id='rId1' Type='"+rel+"/";
            String mime="application/vnd.openxmlformats-officedocument.spreadsheetml.";
            part(zip,"[Content_Types].xml","<Types xmlns='"+ns+"package/2006/content-types'><Default Extension='rels' ContentType='application/vnd.openxmlformats-package.relationships+xml'/><Default Extension='xml' ContentType='application/xml'/><Override PartName='/xl/workbook.xml' ContentType='"+mime+"sheet.main+xml'/><Override PartName='/xl/worksheets/sheet1.xml' ContentType='"+mime+"worksheet+xml'/></Types>");
            part(zip,"_rels/.rels",root+"officeDocument' Target='xl/workbook.xml'/></Relationships>");
            part(zip,"xl/_rels/workbook.xml.rels",root+"worksheet' Target='worksheets/sheet1.xml'/></Relationships>");
            part(zip,"xl/workbook.xml","<workbook xmlns='"+ss+"' xmlns:r='"+rel+"'><sheets><sheet name='Fahrten' sheetId='1' r:id='rId1'/></sheets></workbook>");
            zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            Writer w=new OutputStreamWriter(zip,StandardCharsets.UTF_8);
            w.write("<worksheet xmlns='"+ss+"'><cols><col min='1' max='4' width='22' customWidth='1'/><col min='5' max='5' width='60' customWidth='1'/></cols><sheetData>");
            for(int i=-1;i<rows.length();i++){
                w.write("<row>");String[] data=cells(i<0?null:rows.optJSONObject(i));
                for(int j=0;j<data.length;j++){
                    String val=data[j].replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]","").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
                    w.write(j==2&&i>=0?"<c><v>"+val+"</v></c>":"<c t='inlineStr'><is><t>"+val+"</t></is></c>");
                }
                w.write("</row>");
            }
            w.write("</sheetData></worksheet>");w.flush();zip.closeEntry();
        }
    }
}
