package com.robonavigators.homescreentv.installer;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.util.Log;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Fetch only the project-owned Latest asset. Verify the GitHub-provided digest and APK identity. */
final class LatestApk {
    static final String BASE="https://api.github.com/repos/Robonavigators/HomeScreen-TV/releases/latest";
    static final String NAME="HomeScreen-TV-dev-optimized.apk";
    private static final int MAX_APK=20*1024*1024;
    private static boolean trusted(URL u) {
        String h=u.getHost().toLowerCase(Locale.ROOT);
        return u.getProtocol().equals("https")&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)
            &&(h.equals("api.github.com")||h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")||h.equals("github-releases.githubusercontent.com"));
    }
    static byte[] read(URL url,int limit)throws IOException{
        for(int redirect=0;redirect<6;redirect++){
            if(!trusted(url))throw new IOException("Unexpected download host");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent","HomeScreen-TV-Installer/0.1");
            c.setRequestProperty("Accept","application/vnd.github+json, application/octet-stream");
            try{
                int status=c.getResponseCode();
                if(status>=300&&status<400){
                    String to=c.getHeaderField("Location");if(to==null)throw new IOException("Missing download redirect");
                    url=new URL(url,to);continue;
                }
                if(status!=200)throw new IOException("GitHub download returned HTTP "+status);
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new IOException("Download exceeds size limit");out.write(buf,0,n);}
                    return out.toByteArray();
                }
            }finally{c.disconnect();}
        }
        throw new IOException("Too many download redirects");
    }
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    static File download(Context context)throws Exception{
        JSONObject release=new JSONObject(new String(read(new URL(BASE),1024*1024),StandardCharsets.UTF_8));
        if(release.optBoolean("draft")||release.optBoolean("prerelease"))throw new IOException("Latest build is not eligible");
        String tag=release.getString("tag_name");if(!tag.matches("[A-Za-z0-9._-]+"))throw new IOException("Invalid release tag");
        JSONArray assets=release.getJSONArray("assets");JSONObject apk=null;
        for(int i=0;i<assets.length();i++){JSONObject candidate=assets.getJSONObject(i);if(NAME.equals(candidate.optString("name"))){if(apk!=null)throw new IOException("Duplicate APK");apk=candidate;}}
        if(apk==null)throw new IOException("Latest optimized APK not published");
        String url="https://github.com/Robonavigators/HomeScreen-TV/releases/download/"+tag+"/"+NAME;
        if(!url.equals(apk.getString("browser_download_url")))throw new IOException("Unexpected APK URL");
        String digest=apk.optString("digest", "");
        if(!digest.matches("sha256:[0-9a-f]{64}"))throw new IOException("Latest release digest unavailable");
        int size=apk.getInt("size");if(size<=0||size>MAX_APK)throw new IOException("Unexpected APK size");
        byte[] data=read(new URL(url),MAX_APK);
        if(data.length!=size||!digest.equals("sha256:"+hex(MessageDigest.getInstance("SHA-256").digest(data))))throw new IOException("APK integrity check failed");
        File f=File.createTempFile("homescreen-tv-",".apk",context.getCacheDir());
        try{
            try(FileOutputStream out=new FileOutputStream(f)){out.write(data);}
            PackageInfo info=context.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),0);
            if(info==null||!AdbSession.PACKAGE.equals(info.packageName))throw new IOException("Unexpected APK package");
            return f;
        }catch(Exception e){f.delete();throw e;}
    }
}
