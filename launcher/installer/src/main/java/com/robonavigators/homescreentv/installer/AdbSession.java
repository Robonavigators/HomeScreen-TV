package com.robonavigators.homescreentv.installer;

import com.cgutman.adblib.AdbCrypto;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

/** Single-stream ADB client. No user-provided shell commands, forwarding, or device settings. */
final class AdbSession implements Closeable {
    interface Transport extends Closeable {
        void readFully(byte[] bytes) throws IOException;
        void write(byte[] bytes) throws IOException;
    }
    static final String PACKAGE = "com.robonavigators.homescreentv";
    static final int MAX = 4096;
    private final Transport io;
    private int chunk = MAX, nextId = 1;
    private boolean connected;
    AdbSession(Transport io) { this.io = io; }
    static int id(String s) { return ByteBuffer.wrap(s.getBytes(StandardCharsets.US_ASCII)).order(ByteOrder.LITTLE_ENDIAN).getInt(); }
    static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    static int sum(byte[] b) { int n=0; for(byte x:b) n+=x&255; return n; }
    static byte[] header(int cmd,int a,int b,byte[] data) {
        return ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).putInt(cmd).putInt(a).putInt(b).putInt(data.length).putInt(sum(data)).putInt(~cmd).array();
    }
    static final class Packet {
        final int cmd,a,b; final byte[] data;
        Packet(int cmd,int a,int b,byte[] data){this.cmd=cmd;this.a=a;this.b=b;this.data=data;}
    }
    private void send(String name,int a,int b,byte[] data) throws IOException {
        if(data.length>chunk) throw new IOException("ADB packet too large");
        io.write(header(id(name),a,b,data));
        if(data.length>0) io.write(data);
    }
    private Packet read() throws IOException {
        byte[] h=new byte[24]; io.readFully(h);
        ByteBuffer x=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        int cmd=x.getInt(),a=x.getInt(),b=x.getInt(),size=x.getInt(),check=x.getInt(),magic=x.getInt();
        if(magic!=~cmd || size<0 || size>MAX) throw new IOException("Invalid ADB packet header");
        byte[] p=new byte[size]; if(size>0) io.readFully(p);
        if(check!=sum(p)) throw new IOException("ADB checksum mismatch");
        return new Packet(cmd,a,b,p);
    }
    void connect(AdbCrypto key, boolean requireAuth) throws Exception {
        send("CNXN",0x01000000,MAX,bytes("host::\0")); int challenges=0;
        while(true) {
            Packet p=read();
            if(p.cmd==id("CNXN")){
                if(requireAuth && challenges==0) throw new IOException("This network ADB endpoint did not authenticate. Use an authorized USB connection instead.");
                if(p.b<256) throw new IOException("Invalid ADB packet limit");
                chunk=Math.min(MAX,p.b); connected=true; return;
            }
            if(p.cmd==id("STLS")) throw new IOException("This TV requires modern wireless pairing, not yet supported. Use its USB ADB device port.");
            if(p.cmd!=id("AUTH")||p.a!=1||p.data.length!=20||challenges>=2) throw new IOException("ADB authorization refused or unsupported");
            challenges++;
            send("AUTH",challenges==1?2:3,0,challenges==1?key.signAdbTokenPayload(p.data):key.getAdbPublicKeyPayload());
        }
    }
    private Channel open(String service) throws IOException {
        if(!connected) throw new IOException("Not connected");
        int local=nextId++;
        send("OPEN",local,0,bytes(service+"\0"));
        Packet p=read();
        if(p.cmd!=id("OKAY")||p.b!=local||p.a==0) throw new IOException("TV rejected ADB service");
        return new Channel(local,p.a);
    }
    private final class Channel implements Closeable {
        final int local,remote; boolean closed; byte[] pending=new byte[0]; int at;
        Channel(int local,int remote){this.local=local;this.remote=remote;}
        private Packet receive() throws IOException {
            Packet p=AdbSession.this.read();
            if(p.b!=local||p.a!=remote) throw new IOException("Unexpected ADB stream");
            if(p.cmd==id("WRTE")) send("OKAY",local,remote,new byte[0]);
            if(p.cmd==id("CLSE")){closed=true;send("CLSE",local,remote,new byte[0]);}
            return p;
        }
        void write(byte[] data) throws IOException {
            for(int i=0;i<data.length;i+=chunk){
                send("WRTE",local,remote,Arrays.copyOfRange(data,i,Math.min(i+chunk,data.length)));
                Packet p=receive();
                if(p.cmd!=id("OKAY")) throw new IOException("TV rejected file transfer");
            }
        }
        byte[] readSome() throws IOException {
            if(closed) return null;
            Packet p=receive();
            if(p.cmd==id("CLSE")) return null;
            if(p.cmd!=id("WRTE")) throw new IOException("Unexpected ADB response");
            return p.data;
        }
        byte[] exact(int n) throws IOException {
            byte[] out=new byte[n]; int offset=0;
            while(offset<n){
                if(at==pending.length){pending=readSome();at=0;if(pending==null)throw new EOFException("Incomplete TV response");}
                int take=Math.min(n-offset,pending.length-at);
                System.arraycopy(pending,at,out,offset,take);at+=take;offset+=take;
            }
            return out;
        }
        @Override public void close() throws IOException {if(!closed){send("CLSE",local,remote,new byte[0]);closed=true;}}
    }
    private String shell(String command) throws IOException {
        try(Channel c=open("shell:"+command)){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] part;
            while((part=c.readSome())!=null){
                if(out.size()+part.length>128*1024) throw new IOException("TV output exceeded limit");
                out.write(part);
            }
            return out.toString("UTF-8").replace("\r","").trim();
        }
    }
    String identifyTv() throws IOException {
        String features=shell("pm list features");
        if(!features.contains("feature:android.software.leanback")&&!features.contains("feature:android.hardware.type.television"))
            throw new IOException("Selected device does not report Android TV features");
        String model=shell("getprop ro.product.model");
        String version=shell("getprop ro.build.version.sdk");
        if(!version.matches("[0-9]+")||Integer.parseInt(version)<26) throw new IOException("Android TV 8 or later is required");
        return (model.isEmpty()?"Android TV":model)+" • API "+version;
    }
    static byte[] sync(String name,int value,byte[] payload) {
        return ByteBuffer.allocate(8+payload.length).order(ByteOrder.LITTLE_ENDIAN).putInt(id(name)).putInt(value).put(payload).array();
    }
    private void push(File apk,String path) throws IOException {
        try(Channel c=open("sync:");InputStream in=new FileInputStream(apk)){
            byte[] dest=bytes(path+",33188"); c.write(sync("SEND",dest.length,dest));
            byte[] buf=new byte[32*1024]; int n;
            while((n=in.read(buf))!=-1)if(n>0)c.write(sync("DATA",n,Arrays.copyOf(buf,n)));
            c.write(sync("DONE",(int)(System.currentTimeMillis()/1000),new byte[0]));
            ByteBuffer result=ByteBuffer.wrap(c.exact(8)).order(ByteOrder.LITTLE_ENDIAN);
            int kind=result.getInt(),len=result.getInt();
            if(kind!=id("OKAY")||len!=0) {
                if(kind==id("FAIL")&&len>=0&&len<=4096)throw new IOException("Transfer rejected: "+new String(c.exact(len),StandardCharsets.UTF_8));
                throw new IOException("Invalid file-transfer confirmation");
            }
            c.write(sync("QUIT",0,new byte[0]));
            // The peer closes sync after QUIT. Drain its close before opening shell.
            if(c.readSome()!=null) throw new IOException("Unexpected sync close");
        }
    }
    static boolean installed(String text) { return Arrays.stream(text.split("\\r?\\n")).anyMatch(line->line.trim().equals("Success")); }
    void install(File apk) throws IOException {
        String path="/data/local/tmp/homescreen-tv-"+UUID.randomUUID()+".apk";
        IOException failure=null;
        try {
            push(apk,path);
            String response=shell("pm install -r "+path);
            if(!installed(response)) throw new IOException("Installation refused: "+response);
            if(!shell("pm path "+PACKAGE).startsWith("package:"))throw new IOException("Package verification failed");
        } catch(IOException e){failure=e;throw e;}
        finally {
            try{shell("rm -f "+path);}
            catch(IOException e){if(failure==null)throw new IOException("Install confirmed but temporary file cleanup could not be verified",e);}
        }
    }
    @Override public void close() throws IOException {connected=false;io.close();}
}
