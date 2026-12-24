package com.robonavigators.homescreentv.installer;

import android.app.*;
import android.content.*;
import android.hardware.usb.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import com.cgutman.adblib.AdbCrypto;
import androidx.core.content.ContextCompat;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** An explicit, two-step phone-to-TV installer; never configures debugging or changes Home. */
public final class MainActivity extends Activity {
    private static final String ACTION_USB="com.robonavigators.homescreentv.installer.USB_PERMISSION";
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private UsbManager usb;
    private volatile AdbSession session;
    private volatile int serial;
    private boolean busy;
    private boolean closed;
    private int pendingDevice=-1;
    private String target;
    private TextView status;
    private Button usbConnect, wifiConnect, install, disconnect;
    private EditText address, port;

    private final BroadcastReceiver permission=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(!ACTION_USB.equals(i.getAction())||pendingDevice<0)return;
            UsbDevice d=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(UsbManager.EXTRA_DEVICE,UsbDevice.class):i.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            int expected=pendingDevice;pendingDevice=-1;
            if(d==null||d.getDeviceId()!=expected||!i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false)||!usb.hasPermission(d)){
                status.setText("USB permission denied or device disconnected.");setBusy(false);return;
            }
            connect(()->Transports.usb(usb,d),false,"USB");
        }
    };
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int sp,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(0xff20334c);t.setTextSize(sp);t.setPadding(0,dp(8),0,dp(8));
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private Button button(LinearLayout box,String title,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setTextSize(16);b.setMinHeight(dp(52));
        b.setOnClickListener(v->action.run());box.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff102642);
        usb=(UsbManager)getSystemService(USB_SERVICE);
        IntentFilter filter=new IntentFilter(ACTION_USB);
        ContextCompat.registerReceiver(this,permission,filter,ContextCompat.RECEIVER_NOT_EXPORTED);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xfff5f7fb);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(22),dp(24),dp(22),dp(24));scroll.addView(box);
        box.addView(label("HomeScreen TV Installer for Phone",27,true));box.addView(label("ANDROID PHONE  •  DEVELOPMENT BUILD",13,true));
        box.addView(label("Install the latest verified launcher on your own Android TV, with no laptop.",17,false));
        box.addView(label("1. Connect your TV",20,true));
        box.addView(label("Enable USB debugging on the TV yourself. For a wired connection, your TV must have an actual USB device/debug port and your Android phone must support USB host (OTG). Never connect two USB-A host ports.",14,false));
        usbConnect=button(box,"Connect with USB",this::selectUsb);
        box.addView(label("Or use existing network ADB on your trusted home network. Enter the TV address and port only if the TV already exposes authorized legacy ADB. This connection is not encrypted. Android 13+ pairing-code wireless debugging is not implemented yet.",14,false));
        address=new EditText(this);address.setSingleLine(true);address.setHint("TV IP address");address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);box.addView(address);
        port=new EditText(this);port.setSingleLine(true);port.setText("5555");port.setHint("ADB port");port.setInputType(InputType.TYPE_CLASS_NUMBER);box.addView(port);
        wifiConnect=button(box,"Connect over Wi-Fi",()->{
            final String ip=address.getText().toString().trim();final int number;
            try{number=Integer.parseInt(port.getText().toString());Transports.localAddress(ip);}catch(Exception e){status.setText("Enter a valid private IPv4 address and port.");return;}
            connect(()->Transports.network(ip,number),true,"Wi-Fi");
        });
        box.addView(label("2. Install the latest APK",20,true));
        status=label("Not connected. Select a connection above.",16,false);box.addView(status);
        install=button(box,"Download & install on TV",this::confirm);
        disconnect=button(box,"Disconnect",this::disconnect);
        box.addView(label("Only HomeScreen TV is installed or updated. The stock launcher and existing apps stay untouched. Debug-signed updates can fail if certificates differ; the installer never uninstalls automatically. Disable debugging when finished.",14,false));
        button(box,"Third-party notices",()->{
            try(InputStream in=getAssets().open("notices/AdbCrypto-BSD.txt")){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
                new AlertDialog.Builder(this).setTitle("AdbLib cryptography").setMessage(out.toString("UTF-8")).setPositiveButton("Close",null).show();
            }catch(IOException e){status.setText("Notice cannot be opened.");}
        });
        setContentView(scroll);setBusy(false);
    }
    interface OpenTransport {AdbSession.Transport open()throws Exception;}
    private void setBusy(boolean value){
        busy=value;
        usbConnect.setEnabled(!busy&&session==null);wifiConnect.setEnabled(!busy&&session==null);
        address.setEnabled(!busy&&session==null);port.setEnabled(!busy&&session==null);
        install.setEnabled(!busy&&session!=null&&target!=null);disconnect.setEnabled(!busy&&session!=null);
        if(value)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void selectUsb(){
        if(usb==null){status.setText("This phone does not support USB host.");return;}
        List<UsbDevice> matches=new ArrayList<>();
        for(UsbDevice d:usb.getDeviceList().values())if(Transports.adbInterface(d)!=null)matches.add(d);
        if(matches.size()!=1){status.setText(matches.isEmpty()?"No USB ADB device detected. Check OTG, data cable and the TV's debug/device port.":"Connect just one ADB device.");return;}
        UsbDevice device=matches.get(0);
        if(usb.hasPermission(device))connect(()->Transports.usb(usb,device),false,"USB");
        else{
            pendingDevice=device.getDeviceId();status.setText("Allow USB access on this phone.");setBusy(true);
            Intent intent=new Intent(ACTION_USB).setPackage(getPackageName());
            PendingIntent pi=PendingIntent.getBroadcast(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
            try{usb.requestPermission(device,pi);}catch(RuntimeException e){pendingDevice=-1;setBusy(false);status.setText("USB permission request failed.");}
        }
    }
    private AdbCrypto key()throws Exception{
        File priv=new File(getFilesDir(),"adb-private.key"),pub=new File(getFilesDir(),"adb-public.key");
        com.cgutman.adblib.AdbBase64 base64=b->android.util.Base64.encodeToString(b,android.util.Base64.NO_WRAP);
        if(priv.exists()||pub.exists())return AdbCrypto.loadAdbKeyPair(base64,priv,pub);
        AdbCrypto k=AdbCrypto.generateAdbKeyPair(base64);k.saveAdbKeyPair(priv,pub);return k;
    }
    private void connect(OpenTransport open,boolean requireAuth,String kind){
        final int token=++serial;setBusy(true);target=null;status.setText("Connecting via "+kind+". Accept the RSA debugging authorization on your TV when prompted.");
        worker.execute(()->{
            AdbSession next=null;
            try{
                AdbCrypto k=key();next=new AdbSession(open.open());
                if(token!=serial){next.close();return;}session=next;
                next.connect(k,requireAuth);
                String device=next.identifyTv();
                runOnUiThread(()->{if(token!=serial||closed)return;target=device;status.setText("Connected: "+device+". Check that this is your TV before installation.");setBusy(false);});
            }catch(Exception e){
                if(next!=null)try{next.close();}catch(IOException ignored){}
                final String reason=message(e);
                runOnUiThread(()->{if(token!=serial||closed)return;session=null;target=null;status.setText("Connection failed: "+reason);setBusy(false);});
            }
        });
    }
    private static String message(Exception e){
        String m=e.getMessage();if(m==null||m.trim().isEmpty())m=e.getClass().getSimpleName();return m.length()>500?m.substring(0,500):m;
    }
    private void confirm(){
        if(session==null||target==null||busy)return;
        new AlertDialog.Builder(this).setTitle("Install on "+target+"?")
            .setMessage("Download the current verified HomeScreen TV development APK from Robonavigators, check its SHA-256 and package identity, then install it through the authorized ADB connection. No other app will be modified.")
            .setNegativeButton("Cancel",null).setPositiveButton("Install",(d,w)->doInstall()).show();
    }
    private void doInstall(){
        AdbSession active=session;int token=serial;setBusy(true);status.setText("Downloading and verifying the latest APK…");
        worker.execute(()->{
            File file=null;
            try{
                file=LatestApk.download(this);
                if(token!=serial)return;
                runOnUiThread(()->{if(token==serial&&!closed)status.setText("Verified APK. Transferring to "+target+" and installing…");});
                active.install(file);
                runOnUiThread(()->{if(token!=serial||closed)return;status.setText("Installed and verified on "+target+". Open HomeScreen TV from your TV's Apps list.");setBusy(false);});
            }catch(Exception e){
                try{active.close();}catch(IOException ignored){}
                final String reason=message(e);
                runOnUiThread(()->{if(token!=serial||closed)return;session=null;target=null;status.setText("Install not confirmed: "+reason+"\nExisting apps were not uninstalled. Inspect your TV before retrying.");setBusy(false);});
            }finally{if(file!=null)file.delete();}
        });
    }
    private void disconnect(){
        if(busy)return;serial++;AdbSession old=session;session=null;target=null;
        if(old!=null)worker.execute(()->{try{old.close();}catch(IOException ignored){}});
        status.setText("Disconnected. Turn off debugging on your TV when finished.");setBusy(false);
    }
    @Override protected void onDestroy(){
        closed=true;serial++;unregisterReceiver(permission);AdbSession old=session;session=null;
        if(old!=null)try{old.close();}catch(IOException ignored){}worker.shutdownNow();super.onDestroy();
    }
}
