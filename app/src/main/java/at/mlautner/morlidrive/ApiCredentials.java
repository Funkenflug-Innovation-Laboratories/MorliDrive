package at.mlautner.morlidrive;
import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Android Keystore-protected API token, bound to the exact service and server address. */
final class ApiCredentials {
    private final String alias, preferenceName;
    private final Context context;
    ApiCredentials(Context c, String service){
        context=c.getApplicationContext();
        alias="morlidrive."+service+".v1";
        preferenceName=service+"_secure";
    }
    private javax.crypto.SecretKey key(boolean create)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);java.security.Key k=ks.getKey(alias,null);if(k!=null)return (javax.crypto.SecretKey)k;if(!create)throw new IllegalStateException("Kein Schlüssel");KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return g.generateKey();}
    private android.content.SharedPreferences prefs(){return context.getSharedPreferences(preferenceName,Context.MODE_PRIVATE);}
    void save(String server,String token)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));c.updateAAD(server.getBytes(StandardCharsets.UTF_8));byte[] enc=c.doFinal(token.getBytes(StandardCharsets.UTF_8));if(!prefs().edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("cipher",Base64.encodeToString(enc,Base64.NO_WRAP)).commit())throw new IllegalStateException("Speichern fehlgeschlagen");}
    String load(String server)throws Exception{String iv=prefs().getString("iv",null),enc=prefs().getString("cipher",null);if(iv==null||enc==null)return "";Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));c.updateAAD(server.getBytes(StandardCharsets.UTF_8));return new String(c.doFinal(Base64.decode(enc,Base64.NO_WRAP)),StandardCharsets.UTF_8);}
    String status(String server){
        try {return load(server).isEmpty() ? "Noch kein Schlüssel gespeichert" : "Gespeichert · leer lassen zum Beibehalten";}
        catch(Exception e){return "Schlüssel nicht lesbar – Serveradresse prüfen";}
    }
    void clear(){prefs().edit().clear().apply();}
}
