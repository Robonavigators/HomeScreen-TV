package com.robonavigators.homescreentv.installer;

import android.hardware.usb.*;
import java.io.*;
import java.net.*;
import java.util.Arrays;

final class Transports {
    static InetAddress localAddress(String ip) throws IOException {
        String[] pieces=ip.trim().split("\\.",-1);
        if(pieces.length!=4) throw new IOException("Enter the TV's private IPv4 address");
        byte[] value=new byte[4];
        for(int i=0;i<4;i++){
            if(!pieces[i].matches("[0-9]{1,3}"))throw new IOException("Invalid IPv4 address");
            int v=Integer.parseInt(pieces[i]);if(v>255)throw new IOException("Invalid IPv4 address");value[i]=(byte)v;
        }
        int a=value[0]&255,b=value[1]&255;
        if(!(a==10||a==172&&b>=16&&b<=31||a==192&&b==168))throw new IOException("Only private LAN addresses are allowed");
        return InetAddress.getByAddress(value);
    }
    static AdbSession.Transport network(String ip,int port) throws IOException {
        if(port<1||port>65535)throw new IOException("Invalid port");
        Socket socket=new Socket();
        try {
            socket.connect(new InetSocketAddress(localAddress(ip),port),8000);
            socket.setSoTimeout(60000); socket.setTcpNoDelay(true);
            DataInputStream in=new DataInputStream(socket.getInputStream());OutputStream out=socket.getOutputStream();
            return new AdbSession.Transport(){
                public void readFully(byte[] b)throws IOException{in.readFully(b);}
                public void write(byte[] b)throws IOException{out.write(b);out.flush();}
                public void close()throws IOException{socket.close();}
            };
        }catch(IOException e){socket.close();throw e;}
    }
    static UsbInterface adbInterface(UsbDevice d){
        for(int i=0;i<d.getInterfaceCount();i++){
            UsbInterface f=d.getInterface(i);
            if(f.getInterfaceClass()==255&&f.getInterfaceSubclass()==66&&f.getInterfaceProtocol()==1)return f;
        }
        return null;
    }
    static AdbSession.Transport usb(UsbManager manager,UsbDevice device)throws IOException{
        UsbInterface f=adbInterface(device);
        if(f==null)throw new IOException("No USB ADB interface");
        UsbEndpoint a=null,b=null;
        for(int i=0;i<f.getEndpointCount();i++){
            UsbEndpoint e=f.getEndpoint(i);
            if(e.getType()==UsbConstants.USB_ENDPOINT_XFER_BULK){
                if(e.getDirection()==UsbConstants.USB_DIR_IN)a=e;else b=e;
            }
        }
        if(a==null||b==null)throw new IOException("ADB bulk endpoints missing");
        final UsbEndpoint in=a,out=b;
        UsbDeviceConnection c=manager.openDevice(device);
        if(c==null)throw new IOException("USB permission or connection unavailable");
        if(!c.claimInterface(f,true)){c.close();throw new IOException("Could not claim ADB USB interface");}
        return new AdbSession.Transport(){
            private volatile boolean closed;
            public void readFully(byte[] data)throws IOException{
                int received=0,empty=0;
                while(received<data.length){
                    if(closed)throw new IOException("USB disconnected");
                    int n=c.bulkTransfer(in,data,received,data.length-received,60000);
                    if(n<0)throw new IOException("USB receive timeout or disconnect; confirm the TV debugging prompt");
                    if(n==0){if(++empty>4)throw new IOException("Empty USB responses");continue;}
                    received+=n;empty=0;
                }
            }
            public void write(byte[] data)throws IOException{
                int sent=0;
                while(sent<data.length){
                    if(closed)throw new IOException("USB disconnected");
                    int n=c.bulkTransfer(out,data,sent,data.length-sent,60000);
                    if(n<=0)throw new IOException("USB transfer failed");
                    sent+=n;
                }
                // ADB USB payloads ending on a packet boundary require a zero-length terminator.
                if(data.length>0&&data.length%out.getMaxPacketSize()==0&&c.bulkTransfer(out,new byte[0],0,2000)<0)
                    throw new IOException("USB packet termination failed");
            }
            public void close(){closed=true;c.releaseInterface(f);c.close();}
        };
    }
}
