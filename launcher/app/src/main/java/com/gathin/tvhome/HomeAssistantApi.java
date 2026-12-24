package com.gathin.tvhome;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Narrow Home Assistant REST client: no discovery, arbitrary service calls or redirects. */
final class HomeAssistantApi {
    private static final int LIMIT = 2 * 1024 * 1024;
    static final class Device {
        final String id, name, state;
        Device(String id,String name,String state){this.id=id;this.name=name;this.state=state;}
        boolean controllable(){return "on".equals(state)||"off".equals(state);}
    }
    private final String origin,token;
    HomeAssistantApi(String origin,String token,boolean allowLocalHttp){
        this.origin=validateOrigin(origin,allowLocalHttp);
        if(token==null||token.length()<16||token.length()>4096||!token.matches("[A-Za-z0-9._~+/-]+={0,2}"))
            throw new IllegalArgumentException("Enter a valid Home Assistant access token.");
        this.token=token;
    }
    static String validateOrigin(String raw,boolean allowLocalHttp){
        try{
            URI uri=new URI(raw.trim());
            String scheme=uri.getScheme(),host=uri.getHost();
            if(host==null||uri.getRawUserInfo()!=null||uri.getRawQuery()!=null||uri.getRawFragment()!=null
                    ||(uri.getRawPath()!=null&&!uri.getRawPath().isEmpty()&&!"/".equals(uri.getRawPath()))
                    ||uri.getPort()==0||uri.getPort()>65535)
                throw new IllegalArgumentException("Use only the server URL, without paths or credentials.");
            if("http".equalsIgnoreCase(scheme)){
                if(!allowLocalHttp||!privateIpv4(host))throw new IllegalArgumentException("HTTP requires explicit consent and a private IPv4 address.");
            }else if(!"https".equalsIgnoreCase(scheme))throw new IllegalArgumentException("Use HTTPS or an explicitly allowed private LAN HTTP URL.");
            return new URI(scheme.toLowerCase(Locale.ROOT),null,host,uri.getPort(),null,null,null).toString();
        }catch(java.net.URISyntaxException e){throw new IllegalArgumentException("Invalid server URL.");}
    }
    static boolean privateIpv4(String ip){
        String[] parts=ip.split("\\.",-1);
        if(parts.length!=4)return false;
        int[] n=new int[4];
        for(int i=0;i<4;i++){
            if(!parts[i].matches("0|[1-9][0-9]{0,2}"))return false;
            n[i]=Integer.parseInt(parts[i]);if(n[i]>255)return false;
        }
        return n[0]==10||n[0]==172&&n[1]>=16&&n[1]<=31||n[0]==192&&n[1]==168;
    }
    static boolean supported(String id){return id!=null&&id.matches("(light|switch)\\.[a-z0-9_]{1,200}");}
    static String servicePath(String id,boolean on){
        if(!supported(id))throw new IllegalArgumentException("Unsupported Home Assistant entity.");
        return "/api/services/"+id.substring(0,id.indexOf('.'))+"/"+(on?"turn_on":"turn_off");
    }
    private String request(String path,JSONObject payload)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(origin+path).openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setUseCaches(false);
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setRequestProperty("Accept","application/json");
        try{
            if(payload!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                byte[] data=payload.toString().getBytes(StandardCharsets.UTF_8);
                c.setRequestProperty("Content-Type","application/json");
                c.setFixedLengthStreamingMode(data.length);
                try(OutputStream out=c.getOutputStream()){out.write(data);}
            }
            int status=c.getResponseCode();
            if(status==401||status==403)throw new IOException("Access denied. Check the token and account permissions.");
            if(status>=300&&status<400)throw new IOException("The server redirected the request. Use its exact URL.");
            if(status<200||status>=300)throw new IOException("Home Assistant returned HTTP "+status+".");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] data=new byte[4096];int n;
                while((n=in.read(data))!=-1){
                    if(out.size()+n>LIMIT)throw new IOException("Home Assistant response exceeds size limit.");
                    out.write(data,0,n);
                }
                return out.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    static Device parseDevice(JSONObject obj){
        String id=obj.optString("entity_id","");
        if(!supported(id))return null;
        JSONObject attrs=obj.optJSONObject("attributes");
        String name=attrs==null?id:attrs.optString("friendly_name",id);
        name=name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        if(name.length()>100)name=name.substring(0,100);
        String state=obj.optString("state","");
        if(!"on".equals(state)&&!"off".equals(state))state="unavailable";
        return new Device(id,name.isEmpty()?id:name,state);
    }
    static List<Device> parseDevices(String json)throws Exception{
        JSONArray states=new JSONArray(json);List<Device> result=new ArrayList<>();
        for(int i=0;i<states.length();i++){
            JSONObject obj=states.optJSONObject(i);if(obj==null)continue;
            Device device=parseDevice(obj);if(device!=null)result.add(device);
        }
        result.sort(Comparator.comparing(d->d.name,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    List<Device> list()throws Exception{return parseDevices(request("/api/states",null));}
    // Use the actual service endpoint, not POST /api/states (that only changes reported state).
    Device set(Device target,boolean on)throws Exception{
        String path=servicePath(target.id,on);
        request(path,new JSONObject().put("entity_id",target.id));
        Device verified=parseDevice(new JSONObject(request("/api/states/"+target.id,null)));
        if(verified==null||!target.id.equals(verified.id))throw new IOException("State verification unavailable.");
        return verified;
    }
}
