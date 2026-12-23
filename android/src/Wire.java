package org.grimmoir.tailremote;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.net.*;
import java.util.*;
import java.io.*;
import org.json.*;

final class Wire {
    static String address(String input) {
        String s=input.trim();
        if(!s.contains("://")) s="https://"+s;
        URI u=URI.create(s);
        String h=u.getHost();
        int p=u.getPort()==-1?7443:u.getPort();
        if(h==null || u.getRawUserInfo()!=null || u.getRawAuthority().endsWith(":") ||
            u.getRawQuery()!=null || u.getFragment()!=null || !u.getRawPath().matches("/?") ||
            p<1 || p>65535 || !Arrays.asList("https","http").contains(u.getScheme()))
            throw new IllegalArgumentException();
        return u.getScheme()+"://"+h.toLowerCase(Locale.ROOT)+":"+p;
    }
    static List<String> remember(String old,String item) {
        LinkedHashSet<String> entries=new LinkedHashSet<>();
        entries.add(item);
        for(String x:old.split("\n")) if(!x.isEmpty() && entries.size()<10) entries.add(x);
        return new ArrayList<>(entries);
    }
    static ByteBuffer buf(int n){return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);}
    static short pos(double f){return (short)Math.round(65535*Math.max(0,Math.min(f,1)));}
    int seq;
    byte[] pointer(int op,int button,double x,double y){
        ByteBuffer b=buf(op==1?10:11).put((byte)op).put((byte)0);
        if(op!=1)b.put((byte)button);
        if(++seq==0)seq++;
        return b.putShort(pos(x)).putShort(pos(y)).putInt(seq).array();
    }
    static byte[] wheel(double x,double y,float dx,float dy) {
        return buf(15).put((byte)4).put((byte)0).put((byte)3).putShort(pos(x)).putShort(pos(y)).putFloat(dx).putFloat(dy).array();
    }
    static byte[] key(String code,boolean down,int mods){
        byte[] k=code.getBytes(StandardCharsets.UTF_8);
        if(k.length==0||k.length>255)throw new IllegalArgumentException();
        return buf(k.length+4).put((byte)(down?5:6)).put((byte)mods).put((byte)0).put((byte)k.length).put(k).array();
    }
    static byte[] text(String s){
        byte[] t=s.getBytes(StandardCharsets.UTF_8);
        if(t.length==0||t.length>65535)throw new IllegalArgumentException();
        return buf(3+t.length).put((byte)7).putShort((short)t.length).put(t).array();
    }
    static JSONObject offer(String sdp,Object display,String id,int fps,boolean sound,boolean saver)throws JSONException{
        JSONObject o=new JSONObject().put("sdp",sdp).put("clientId",id).put("displayID",display)
          .put("fps",fps).put("audio",sound).put("showCursor",true).put("codec","H264");
        if(saver)o.put("maxBitrateMbps",3).put("maxWidth",1280).put("maxHeight",720);
        return o;
    }
    static final class Failure extends IOException {
        final int status;
        Failure(int code){super("Host returned HTTP "+code); status=code;}
    }
    final String base;
    private volatile String cookie;
    Wire(String url){base=address(url);}
    JSONObject request(String path, JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(base+path).openConnection();
        try{
            c.setInstanceFollowRedirects(false); c.setUseCaches(false);
            c.setConnectTimeout(8000); c.setReadTimeout(15000);
            c.setRequestProperty("Origin",base);
            c.setRequestProperty("Referer",base+"/");
            if(cookie!=null)c.setRequestProperty("Cookie",cookie);
            if(body!=null){
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }else if(path.startsWith("/api/sessions/"))c.setRequestMethod("DELETE");
            int code=c.getResponseCode();
            if(code<200||code>=300)throw new Failure(code);
            String set=c.getHeaderField("Set-Cookie");
            if(set!=null)cookie=set.split(";",2)[0];
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] tmp=new byte[4096]; int n;
                while((n=in.read(tmp))!=-1){
                    if(bytes.size()+n>1048576)throw new IOException("Oversized host response");
                    bytes.write(tmp,0,n);
                }
                return bytes.size()==0?new JSONObject():new JSONObject(bytes.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
}
