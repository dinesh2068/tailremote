package org.grimmoir.tailremote;
import com.sun.net.httpserver.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.google.zxing.*;
import com.google.zxing.qrcode.*;
import com.google.zxing.common.*;
public class Scenarios {
    static int n;
    static void test(String s,boolean ok){
        if(!ok)throw new AssertionError(s);
        System.out.println("PASS "+(++n)+"  "+s);
    }
    static Iterator<String> vectors;
    static void compare(String name,byte[] b){
        String got=HexFormat.of().formatHex(b);
        String expected=vectors.next();
        test("Upstream input compatibility: "+name,got.equals(expected));
    }
    static void reply(HttpExchange e,int code,String s)throws IOException{
        byte[] b=s.getBytes(StandardCharsets.UTF_8);
        e.sendResponseHeaders(code,b.length);
        try(OutputStream o=e.getResponseBody()){o.write(b);}
    }
    static void reject(Wire w,String path,int code)throws Exception{
        try{w.request(path,null);throw new AssertionError(path);}
        catch(Wire.Failure f){test("HTTP "+code+" "+path,f.status==code);}
    }
    public static void main(String[] args)throws Exception{
        vectors=Files.readAllLines(Path.of(args[0])).iterator();
        Wire w=new Wire("pc.ts.net");
        for(double[] p:new double[][]{{0,0,0},{1,1,0},{.5,.25,2},{-.1,1.2,1}})
            for(int op:new int[]{2,3})compare("button "+(op==2?"down ":"up ")+Arrays.toString(p),w.pointer(op,(int)p[2],p[0],p[1]));
        for(String code:new String[]{"Enter","Backspace","Escape","Tab","ArrowLeft","KeyA"})
            for(boolean down:new boolean[]{true,false})compare(code+(down?" down":" up"),Wire.key(code,down,0));
        for(String text:new String[]{"a","0123","Hello world","தமிழ்","🙂"})compare("text "+text,Wire.text(text));
        compare("pixel wheel",Wire.wheel(.25,.75,2.5f,-15));
        compare("pointer movement",w.pointer(1,0,.01,.34));
        test("Default Tailscale HTTPS",w.base.equals("https://pc.ts.net:7443"));
        test("Explicit LAN port",Wire.address(" http://192.168.0.3:7022/ ").equals("http://192.168.0.3:7022"));
        test("IPv6",Wire.address("[fd00::1]").equals("https://[fd00::1]:7443"));
        test("Hostname normalization",Wire.address("MY.PC").equals("https://my.pc:7443"));
        for(String s:new String[]{"","file:///tmp","http://user:password@pc","pc?token=x","pc#fragment","host/other","pc:0","pc:65536","pc:","pc:abc","bad host","https://pc\\@evil"}){
            try{Wire.address(s);throw new AssertionError(s);}catch(IllegalArgumentException e){test("Rejected invalid address ["+s+"]",true);}
        }
        test("Move recent host to front",Wire.remember("a\nb\nc","b").equals(List.of("b","a","c")));
        test("Cap recent devices",Wire.remember("1\n2\n3\n4\n5\n6\n7\n8\n9\n10","11").size()==10);
        BitMatrix m=new QRCodeWriter().encode(w.base,BarcodeFormat.QR_CODE,320,320);
        int[] pixels=new int[320*320];
        for(int y=0;y<320;y++)for(int x=0;x<320;x++)pixels[y*320+x]=m.get(x,y)?0xff000000:0xffffffff;
        test("Decode host QR image",new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(320,320,pixels)))).getText().equals(w.base));
        HttpServer h=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        String url="http://127.0.0.1:"+h.getAddress().getPort();
        h.createContext("/",e->{
            String p=e.getRequestURI().getPath();
            if(!url.equals(e.getRequestHeaders().getFirst("Origin"))){reply(e,403,"{}");return;}
            String body=new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
            if(p.equals("/api/auth")&&e.getRequestMethod().equals("POST")&&new JSONObject(body).getString("token").equals("test")){
                e.getResponseHeaders().set("Set-Cookie","session=ok; HttpOnly; Path=/");reply(e,200,"{}");
            }else if(!"session=ok".equals(e.getRequestHeaders().getFirst("Cookie")))reply(e,401,"{}");
            else if(p.equals("/api/status"))reply(e,200,"{\"displays\":[{\"id\":7,\"primary\":true}]}");
            else if(p.equals("/api/offer")&&e.getRequestMethod().equals("POST"))reply(e,200,body);
            else if(p.equals("/api/sessions/abc")&&e.getRequestMethod().equals("DELETE"))reply(e,200,"");
            else if(p.equals("/redirect")){e.getResponseHeaders().set("Location",url+"/api/status");reply(e,302,"");}
            else if(p.equals("/bad"))reply(e,200,"oops");
            else if(p.equals("/huge"))reply(e,200,"x".repeat(1048577));
            else reply(e,503,"{}");
        });h.start();
        try{
            Wire a=new Wire(url);reject(a,"/api/status",401);
            a.request("/api/auth",new JSONObject().put("token","test"));
            test("Auth cookie and status GET",a.request("/api/status",null).getJSONArray("displays").getJSONObject(0).getInt("id")==7);
            reject(new Wire(url),"/api/offer",401);
            JSONObject o=a.request("/api/offer",Wire.offer("v=0",7,"community",60,true,false));
            test("Offer numeric display ID",o.get("displayID").equals(7));
            test("Full quality audio offer",o.getBoolean("audio")&&o.getInt("fps")==60&&!o.has("maxBitrateMbps"));
            o=a.request("/api/offer",Wire.offer("v=0","other","community",30,false,true));
            test("Saver offer with string ID",o.getInt("maxBitrateMbps")==3&&o.getString("displayID").equals("other")&&!o.getBoolean("audio")&&o.getInt("fps")==30);
            test("Session teardown DELETE",a.request("/api/sessions/abc",null).length()==0);
            reject(a,"/redirect",302);reject(a,"/offline",503);
            try{a.request("/bad",null);throw new AssertionError();}catch(JSONException e){test("Non-JSON rejected",true);}
            try{a.request("/huge",null);throw new AssertionError();}catch(IOException e){test("Response size limit",e.getMessage().contains("Oversized"));}
        }finally{h.stop(0);}
        System.out.println("Total "+n+" passed. JVM, loopback HTTP and upstream JS vectors only.");
    }
}
