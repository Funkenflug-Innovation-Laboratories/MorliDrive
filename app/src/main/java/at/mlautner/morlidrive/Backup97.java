package at.mlautner.morlidrive;
import android.content.ContentValues;
import android.database.*;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.SecureRandom;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Backup97 {
    static final String[] TABLES={"vehicles","trips","points","fuel","expenses","reminders","marks","samples","fuel_trip","service_receipt"};
    static final int OLD=0x4d443037,MAGIC=0x4d443039,MAX=32*1024*1024;
    private static Cipher cipher(char[] password,byte[] salt,byte[] iv,int mode)throws Exception{
        PBEKeySpec spec=new PBEKeySpec(password,salt,600000,256);
        try{
            byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            Arrays.fill(key,(byte)0);
            return c;
        }finally{spec.clearPassword();}
    }
    static void save(Store store,OutputStream out,char[] pw)throws Exception{
        byte[] salt=new byte[16],iv=new byte[12];
        SecureRandom rng=new SecureRandom();rng.nextBytes(salt);rng.nextBytes(iv);
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        SQLiteDatabase db=store.getWritableDatabase();
        db.beginTransactionNonExclusive();
        try(DataOutputStream rows=new DataOutputStream(new GZIPOutputStream(data))){
            for(String table:TABLES)try(Cursor cur=db.rawQuery("SELECT * FROM "+table,null)){
                String[] columns=cur.getColumnNames();
                rows.writeUTF(table);rows.writeInt(columns.length);
                for(String s:columns)rows.writeUTF(s);
                while(cur.moveToNext()){
                    if(data.size()>MAX)throw new IOException("size");
                    rows.writeBoolean(true);
                    for(int i=0;i<columns.length;i++){
                        rows.writeBoolean(!cur.isNull(i));
                        // Android's cursor string conversion rounds REAL values to six significant digits.
                        if(!cur.isNull(i))rows.writeUTF(cur.getType(i)==Cursor.FIELD_TYPE_FLOAT
                                ?Double.toString(cur.getDouble(i)):cur.getString(i));
                    }
                }
                rows.writeBoolean(false);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(data.size()>MAX)throw new IOException("size");
        byte[] sealed=cipher(pw,salt,iv,Cipher.ENCRYPT_MODE).doFinal(data.toByteArray());
        DataOutputStream dest=new DataOutputStream(out);
        dest.writeInt(MAGIC);dest.write(salt);dest.write(iv);dest.writeInt(sealed.length);dest.write(sealed);dest.flush();
    }
    static void restore(Store store,InputStream input,char[] pw)throws Exception{
        DataInputStream src=new DataInputStream(input);
        int format=src.readInt();if(format!=MAGIC && format!=OLD)throw new IOException();
        byte[] salt=new byte[16],iv=new byte[12];src.readFully(salt);src.readFully(iv);
        int n=src.readInt();if(n<16||n>MAX+16)throw new IOException();
        byte[] bytes=new byte[n];src.readFully(bytes);
        if(src.read()!=-1)throw new IOException();
        byte[] clear=cipher(pw,salt,iv,Cipher.DECRYPT_MODE).doFinal(bytes);
        if(DriveService.running || DawarichSettings.SYNCING.get())throw new IOException();
        SQLiteDatabase db=store.getWritableDatabase();
        db.beginTransaction();
        try(DataInputStream rows=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(clear)))){
            for(int index=0;index<TABLES.length;index++){
                String table=TABLES[index];
                if(format==OLD && index>=7){db.delete(table,null,null);continue;}
                if(!rows.readUTF().equals(table))throw new IOException();
                try(Cursor cur=db.rawQuery("SELECT * FROM "+table+" LIMIT 0",null)){
                    String[] keys=cur.getColumnNames();
                    int count=rows.readInt();
                    if(table.equals("samples") && (count==7 || count==49) && count<=keys.length)keys=java.util.Arrays.copyOf(keys,count);
                    if(keys.length!=count)throw new IOException(table+" columns "+count+" vs "+keys.length);
                    for(String key:keys)if(!key.equals(rows.readUTF()))throw new IOException();
                    Set<String> reals=new HashSet<>();
                    try(Cursor schema=db.rawQuery("PRAGMA table_info("+table+")",null)){
                        while(schema.moveToNext())if("REAL".equalsIgnoreCase(schema.getString(2)))
                            reals.add(schema.getString(1));
                    }
                    db.delete(table,null,null);
                    while(rows.readBoolean()){
                        ContentValues vals=new ContentValues();
                        for(String key:keys){
                            if(!rows.readBoolean()){vals.putNull(key);continue;}
                            String value=rows.readUTF();
                            if(reals.contains(key))vals.put(key,Double.valueOf(value));
                            else vals.put(key,value);
                        }
                        db.insertOrThrow(table,null,vals);
                    }
                }
            }
            if(rows.read()!=-1 || store.sum("SELECT count(*) FROM vehicles")==0 || DriveService.running)throw new IOException();
            db.execSQL("DELETE FROM config WHERE k GLOB 'fuel_tag_*' OR k GLOB 'commute_*' OR k GLOB 'cockpit_*' OR k GLOB 'vin_*' OR k GLOB 'paper99_*' OR k GLOB 'temp_*' OR k GLOB 'volt_*' OR k='last_dawarich' OR k='auto_sync_server'");
            db.execSQL("UPDATE vehicles SET obd_mac=''");
            db.execSQL("UPDATE trips SET ended=coalesce(ended,(select max(time) from points where trip=trips.id),started)");
            store.selectVehicle((long)store.sum("SELECT min(id) FROM vehicles"));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();Arrays.fill(clear,(byte)0);}
    }
}
