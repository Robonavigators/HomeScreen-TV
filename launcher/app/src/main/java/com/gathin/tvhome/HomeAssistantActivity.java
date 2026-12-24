package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Optional, remote-first screen. No network or background polling until the panel is opened. */
public final class HomeAssistantActivity extends Activity {
    private static final int BG=0xff101827, PANEL=0xff202c40, INK=0xfff8fafc, MUTED=0xffb4c4da, ACCENT=0xff8ab4ff;
    private final ExecutorService tasks=Executors.newSingleThreadExecutor();
    private final List<Button> buttons=new ArrayList<>();
    private HomeAssistantConnection connection;
    private List<HomeAssistantApi.Device> devices=Collections.emptyList();
    private LinearLayout content,deviceList;
    private TextView status;
    private Button refresh,settings,forget;
    private boolean busy,closed;
    private String focusId;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(5),0,dp(5));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setFocusable(false);return t;
    }
    private GradientDrawable fill(int color,boolean focus){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));if(focus)d.setStroke(dp(3),ACCENT);return d;
    }
    private Button button(LinearLayout target,String label,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(18);b.setTextColor(INK);
        b.setFocusable(true);b.setFocusableInTouchMode(true);b.setId(View.generateViewId());
        b.setMinHeight(dp(54));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setPadding(dp(18),dp(9),dp(18),dp(9));
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{-android.R.attr.state_enabled},fill(0xff182130,false));
        bg.addState(new int[]{android.R.attr.state_focused},fill(0xff304767,true));
        bg.addState(new int[]{},fill(PANEL,false));b.setBackground(bg);
        b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);target.addView(b,lp);return b;
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(48),dp(26),dp(48),dp(32));scroll.addView(content);
        content.addView(text("HOMESCREEN TV  •  SMART HOME",15,ACCENT,true));
        content.addView(text("Home Assistant",34,INK,true));
        content.addView(text("Lights and switches on your own server. Optional, no cloud account required.",17,MUTED,false));
        status=text("Not connected. Set up your Home Assistant server.",18,INK,false);content.addView(status);
        settings=button(content,"Connect to Home Assistant",this::setup);
        refresh=button(content,"Refresh devices",this::refresh);
        forget=button(content,"Forget connection",this::confirmForget);
        deviceList=new LinearLayout(this);deviceList.setOrientation(LinearLayout.VERTICAL);content.addView(deviceList);
        button(content,"Back",this::finish);
        setContentView(scroll);updateButtons();settings.requestFocus();
        if(HomeAssistantConnection.configured(this))refreshSaved();
    }
    private void updateButtons(){
        settings.setEnabled(!busy);refresh.setEnabled(!busy&&connection!=null);
        forget.setEnabled(!busy&&(connection!=null||HomeAssistantConnection.configured(this)));
        for(int i=0;i<buttons.size();i++)buttons.get(i).setEnabled(!busy&&devices.get(i).controllable()&&connection!=null);
    }
    private void setBusy(boolean value,String message){
        busy=value;status.setText(message);updateButtons();
    }
    private void showDevices(List<HomeAssistantApi.Device> list,String message){
        devices=list;buttons.clear();deviceList.removeAllViews();
        if(connection!=null){
            settings.setText("Connection settings");
            deviceList.addView(text(list.isEmpty()?"No supported lights or switches found.":"Devices  •  "+list.size(),21,INK,true));
        }else settings.setText("Connect to Home Assistant");
        Button restore=null;
        for(HomeAssistantApi.Device device:list){
            String state=device.controllable()?device.state.toUpperCase(java.util.Locale.ROOT):"UNAVAILABLE";
            Button tile=button(deviceList,device.name+"   •   "+state+"\n"+device.id,()->confirmAction(device));
            tile.setContentDescription(device.name+", "+device.id+", "+state);
            buttons.add(tile);if(device.id.equals(focusId))restore=tile;
        }
        setBusy(false,message);
        if(restore!=null&&restore.isEnabled())restore.requestFocus();else settings.requestFocus();
    }
    private void setup(){
        if(busy)return;
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(24),dp(8),dp(24),0);
        TextView intro=new TextView(this);intro.setText("Enter your own server address and a Home Assistant long-lived access token. HTTPS is recommended.");form.addView(intro);
        EditText address=new EditText(this);address.setSingleLine(true);address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("https://homeassistant.example:8123");address.setText(connection==null?HomeAssistantConnection.prefs(this).getString("origin",""):connection.origin);form.addView(address);
        EditText token=new EditText(this);token.setSingleLine(true);token.setHint("Long-lived access token");
        token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setSaveEnabled(false);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);form.addView(token);
        CheckBox plain=new CheckBox(this);plain.setText("Allow unencrypted HTTP on a trusted private IPv4 LAN. Other devices on the network could read the token.");plain.setChecked(false);form.addView(plain);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Home Assistant connection").setView(form)
            .setNegativeButton("Cancel",null).setPositiveButton("Connect",null).create();
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                HomeAssistantConnection next=new HomeAssistantConnection(address.getText().toString(),token.getText().toString().trim(),plain.isChecked());
                next.api();token.setText("");dialog.dismiss();connect(next);
            }catch(IllegalArgumentException e){address.setError(e.getMessage());}
        });
    }
    private void connect(HomeAssistantConnection next){
        setBusy(true,"Connecting to Home Assistant and testing authorization…");
        tasks.execute(()->{
            try{
                List<HomeAssistantApi.Device> list=next.api().list();
                next.save(this);
                runOnUiThread(()->{if(closed)return;connection=next;focusId=null;showDevices(list,"Connected. Select a light or switch to control it.");});
            }catch(Exception e){
                runOnUiThread(()->{if(closed)return;showDevices(Collections.emptyList(),"Connection not saved. Check the address, token, network and certificate. Existing saved settings were not changed.");});
            }
        });
    }
    private void refreshSaved(){
        setBusy(true,"Loading saved connection…");
        tasks.execute(()->{
            try{
                HomeAssistantConnection saved=HomeAssistantConnection.load(this);
                if(saved==null)throw new IllegalStateException();
                List<HomeAssistantApi.Device> list=saved.api().list();
                runOnUiThread(()->{if(closed)return;connection=saved;showDevices(list,"Connected. Select a light or switch to control it.");});
            }catch(Exception e){runOnUiThread(()->{if(closed)return;connection=null;showDevices(Collections.emptyList(),"Unable to reach your saved Home Assistant server. Check connection settings or reconnect.");});}
        });
    }
    private void refresh(){
        if(connection==null||busy)return;
        HomeAssistantConnection current=connection;setBusy(true,"Refreshing states from Home Assistant…");
        tasks.execute(()->{
            try{List<HomeAssistantApi.Device> result=current.api().list();runOnUiThread(()->{if(!closed)showDevices(result,"Device states refreshed.");});}
            catch(Exception e){runOnUiThread(()->{if(!closed)showDevices(Collections.emptyList(),"Refresh failed. No current device states; try again.");});}
        });
    }
    private void confirmAction(HomeAssistantApi.Device device){
        if(busy||connection==null||!device.controllable())return;
        boolean on="off".equals(device.state);String action=on?"Turn on":"Turn off";
        new AlertDialog.Builder(this).setTitle(action+" "+device.name+"?")
            .setMessage(device.id+"\nOnly this device will be controlled.").setNegativeButton("Cancel",null)
            .setPositiveButton(action,(d,w)->setDevice(device,on)).show();
    }
    private void setDevice(HomeAssistantApi.Device target,boolean on){
        if(connection==null||busy)return;
        HomeAssistantConnection current=connection;focusId=target.id;
        setBusy(true,"Sending the requested action and checking the resulting state…");
        tasks.execute(()->{
            try{
                HomeAssistantApi.Device verified=current.api().set(target,on);
                List<HomeAssistantApi.Device> revised=new ArrayList<>(devices);
                for(int i=0;i<revised.size();i++)if(target.id.equals(revised.get(i).id))revised.set(i,verified);
                String wanted=on?"on":"off";
                String message=wanted.equals(verified.state)?"Verified: "+verified.name+" is "+verified.state+".":"Action sent; current state is "+verified.state+". Refresh before retrying.";
                runOnUiThread(()->{if(!closed)showDevices(revised,message);});
            }catch(Exception e){runOnUiThread(()->{if(!closed)showDevices(Collections.emptyList(),"Action state not confirmed. Refresh before retrying; the command may have reached Home Assistant.");});}
        });
    }
    private void confirmForget(){
        if(busy)return;
        new AlertDialog.Builder(this).setTitle("Forget Home Assistant?")
            .setMessage("Remove the saved server and token from this TV. Revoke the token in Home Assistant if you no longer need it.")
            .setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,w)->{
                setBusy(true,"Removing saved connection…");
                tasks.execute(()->{
                    try{HomeAssistantConnection.forget(this);runOnUiThread(()->{if(closed)return;connection=null;focusId=null;showDevices(Collections.emptyList(),"Connection removed. No device changes were made.");});}
                    catch(Exception e){runOnUiThread(()->{if(closed)return;connection=null;showDevices(Collections.emptyList(),"Could not confirm all credentials were removed. Revoke the token on your server.");});}
                });
            }).show();
    }
    @Override protected void onDestroy(){closed=true;tasks.shutdownNow();super.onDestroy();}
}
