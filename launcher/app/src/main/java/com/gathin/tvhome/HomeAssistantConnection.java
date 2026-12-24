package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Credentials stay on this TV, protected by its Android Keystore. */
final class HomeAssistantConnection {
    private static final String ALIAS="HomeScreenTV_HA_Token";
    final String origin,token;final boolean localHttp;
    HomeAssistantConnection(String origin,String token,boolean localHttp){
        this.origin=HomeAssistantApi.validateOrigin(origin,localHttp);this.token=token;this.localHttp=localHttp;
    }
    HomeAssistantApi api(){return new HomeAssistantApi(origin,token,localHttp);}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("home_assistant_connection",Context.MODE_PRIVATE);}
    static boolean configured(Context c){return prefs(c).contains("encrypted_token");}
    private static KeyStore store()throws Exception{KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);return s;}
    private static SecretKey key(boolean create)throws Exception{
        KeyStore s=store();if(s.containsAlias(ALIAS))return (SecretKey)s.getKey(ALIAS,null);
        if(!create)throw new IllegalStateException("Saved credential key is unavailable.");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return g.generateKey();
    }
    void save(Context c)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        cipher.updateAAD(origin.getBytes(StandardCharsets.UTF_8));
        byte[] encrypted=cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        if(!prefs(c).edit().putString("origin",origin).putBoolean("local_http",localHttp)
                .putString("encrypted_token",Base64.encodeToString(encrypted,Base64.NO_WRAP))
                .putString("iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).commit())
            throw new IllegalStateException("Could not save connection.");
    }
    static HomeAssistantConnection load(Context c)throws Exception{
        SharedPreferences p=prefs(c);if(!configured(c))return null;
        String origin=p.getString("origin","");boolean allow=p.getBoolean("local_http",false);
        origin=HomeAssistantApi.validateOrigin(origin,allow);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));
        cipher.updateAAD(origin.getBytes(StandardCharsets.UTF_8));
        String token=new String(cipher.doFinal(Base64.decode(p.getString("encrypted_token",""),Base64.NO_WRAP)),StandardCharsets.UTF_8);
        return new HomeAssistantConnection(origin,token,allow);
    }
    static void forget(Context c)throws Exception{
        if(!prefs(c).edit().clear().commit())throw new IllegalStateException("Could not clear settings.");
        KeyStore s=store();if(s.containsAlias(ALIAS))s.deleteEntry(ALIAS);
    }
}
