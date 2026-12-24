package com.robonavigators.homescreentv.installer;

import org.junit.Test;
import java.io.*;
import java.nio.*;
import java.util.*;
import static org.junit.Assert.*;

public class AdbSessionTest {
    static final class Fixture implements AdbSession.Transport {
        final ByteArrayOutputStream response=new ByteArrayOutputStream();
        final List<byte[]> written=new ArrayList<>();
        DataInputStream in;
        void packet(String command,int a,int b,byte[] data)throws IOException{
            response.write(AdbSession.header(AdbSession.id(command),a,b,data));response.write(data);
        }
        void empty(String c,int a,int b)throws IOException{packet(c,a,b,new byte[0]);}
        void start(){in=new DataInputStream(new ByteArrayInputStream(response.toByteArray()));}
        public void readFully(byte[] v)throws IOException{in.readFully(v);}
        public void write(byte[] v){written.add(v.clone());}
        public void close(){}
        void shell(int local,int remote,String output)throws IOException{
            empty("OKAY",remote,local);packet("WRTE",remote,local,AdbSession.bytes(output));empty("CLSE",remote,local);
        }
        String allOutput()throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();for(byte[] a:written)out.write(a);return out.toString("UTF-8");}
    }
    @Test public void privateAddressOnly()throws Exception{
        assertEquals("192.168.1.12",Transports.localAddress("192.168.1.12").getHostAddress());
        for(String ip:new String[]{"8.8.8.8","127.0.0.1","192.168.1.999","example.com","172.32.1.1"}){
            try{Transports.localAddress(ip);fail(ip);}catch(IOException expected){}
        }
    }
    @Test public void unauthenticatedNetworkRejected()throws Exception{
        Fixture f=new Fixture();f.packet("CNXN",0x01000000,4096,AdbSession.bytes("device::"));f.start();
        try(AdbSession s=new AdbSession(f)){
            try{s.connect(null,true);fail("No authentication");}catch(IOException expected){assertTrue(expected.getMessage().contains("authenticate"));}
        }
    }
    @Test public void rejectsCorruptPacket()throws Exception{
        Fixture f=new Fixture();f.response.write(AdbSession.header(AdbSession.id("CNXN"),0x01000000,4096,new byte[]{1}));f.response.write(2);f.start();
        try(AdbSession s=new AdbSession(f)){
            try{s.connect(null,false);fail();}catch(IOException e){assertTrue(e.getMessage().contains("checksum"));}
        }
    }
    @Test public void verifiesTvAndCompletesScopedInstall()throws Exception{
        Fixture f=new Fixture();
        f.packet("CNXN",0x01000000,4096,AdbSession.bytes("device::"));
        f.shell(1,21,"feature:android.software.leanback\n");f.shell(2,22,"Test TV");f.shell(3,23,"34");
        f.empty("OKAY",24,4); // open sync
        f.empty("OKAY",24,4); // SEND
        f.empty("OKAY",24,4); // DATA
        f.empty("OKAY",24,4); // DONE
        f.packet("WRTE",24,4,AdbSession.sync("OKAY",0,new byte[0]));
        f.empty("OKAY",24,4);f.empty("CLSE",24,4); // QUIT
        f.shell(5,25,"Success\n");f.shell(6,26,"package:/data/app/example/base.apk\n");f.shell(7,27,"");
        f.start();
        File apk=File.createTempFile("fixture",".apk");
        try(AdbSession s=new AdbSession(f)){
            try(FileOutputStream out=new FileOutputStream(apk)){out.write(new byte[]{1,2,3});}
            s.connect(null,false);assertEquals("Test TV • API 34",s.identifyTv());s.install(apk);
            String commands=f.allOutput();
            assertTrue(commands.contains("shell:pm install -r /data/local/tmp/homescreen-tv-"));
            assertTrue(commands.contains("shell:pm path "+AdbSession.PACKAGE));
            assertTrue(commands.contains("shell:rm -f /data/local/tmp/homescreen-tv-"));
            assertFalse(commands.contains("uninstall"));assertFalse(commands.contains("disable-user"));
        }finally{apk.delete();}
    }
    @Test public void installFailureNotSuccess(){assertTrue(AdbSession.installed("Success\n"));assertFalse(AdbSession.installed("Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE]"));assertFalse(AdbSession.installed("Not Success"));}
}
