package org.grimmoir.tailremote;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import android.net.Uri;
import java.util.*;
import java.io.*;
import org.webrtc.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;

public class Main extends Activity {
    static final int BG=0xff09090b,CARD=0xff141417,WHITE=0xfff4f4f5,GRAY=0xffa1a1aa,BLUE=0xff3b82f6,SKY=0xff93c5fd;
    SharedPreferences prefs;
    String client,address="";
    EditText field;
    LinearLayout page,tools;
    TextView notice;
    Session current;
    EglBase egl;
    PeerConnectionFactory factory;
    boolean sound,saver,pinned;
    int fps;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable hide=()->{if(tools!=null&&!pinned)tools.setVisibility(View.GONE);};

    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    GradientDrawable box(int color){
        GradientDrawable d=new GradientDrawable(); d.setColor(color);d.setCornerRadius(dp(14));
        if(color==CARD)d.setStroke(dp(1),0xff27272a);
        return d;
    }
    TextView label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(dp(3),dp(7),dp(3),dp(7));return t;
    }
    Button button(String s,Runnable r){
        Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setAllCaps(false);
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(dp(48));b.setMinimumWidth(dp(48));
        b.setBackground(box(CARD));b.setPadding(dp(14),0,dp(14),0);b.setOnClickListener(v->r.run());return b;
    }
    void row(View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);page.addView(v,p);
    }
    void section(String title){TextView h=label(title,14,SKY);h.setTypeface(Typeface.DEFAULT_BOLD);row(h);}
    EditText entry(String hint){
        EditText t=new EditText(this);t.setSingleLine();t.setHint(hint);t.setTextColor(WHITE);t.setHintTextColor(GRAY);
        t.setBackground(box(CARD));t.setPadding(dp(16),dp(15),dp(16),dp(15));t.setTextSize(16);return t;
    }
    void chrome(boolean full){
        getWindow().getDecorView().setSystemUiVisibility(full?5894:0);
        if(full)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("devices",0);
        client=prefs.getString("id",UUID.randomUUID().toString());
        prefs.edit().putString("id",client).apply();
        sound=prefs.getBoolean("sound",true);saver=prefs.getBoolean("save",false);fps=prefs.getInt("fps",60);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        home();
    }
    void stop(){
        handler.removeCallbacks(hide);
        if(current!=null)current.close();
        current=null;tools=null;chrome(false);
    }
    void sheet(){
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(BG);sc.setFitsSystemWindows(true);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22),dp(30),dp(22),dp(24));
        sc.addView(page);setContentView(sc);
    }
    void home(){
        stop();sheet();
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.icon);
        page.addView(logo,dp(54),dp(54));
        TextView title=label("TailRemote",32,WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);row(title);
        row(label("Community viewer   /   Android",14,GRAY));
        section("Connect to a computer");
        field=entry("computer.ts.net:7443");
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        field.setText(address);field.setOnEditorActionListener((v,a,e)->{open(field.getText().toString(),false);return true;});
        row(field);
        Button go=button("Connect",()->open(field.getText().toString(),false));go.setBackground(box(BLUE));row(go);
        row(button("Read QR from image",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
            try{startActivityForResult(i,10);}catch(ActivityNotFoundException e){toast("No image picker installed.");}
        }));
        row(label("Enter the URL shown by your host. Use https:// for Tailscale or http:// for a trusted LAN.",14,GRAY));
        String saved=prefs.getString("saved","");
        if(!saved.isEmpty()){
            section("Recent computers");
            for(String host:saved.split("\n")){
                Button b=button(host,()->open(host,false));
                b.setOnLongClickListener(v->{confirm("Forget computer?",host,"Forget",()->{
                    List<String> left=new ArrayList<>(Arrays.asList(saved.split("\n")));left.remove(host);
                    prefs.edit().putString("saved",TextUtils.join("\n",left)).apply();if(address.equals(host))address="";home();
                });return true;});row(b);
            }
        }
        section("Stream");
        row(button(fps+" fps   ·   "+(sound?"Sound on":"Muted")+(saver?"   ·   Data saver":""),this::options));
        row(button("Open host in browser",()->open(field.getText().toString(),true)));
        row(label("Independent AGPL-3.0 viewer for Lewis Orton’s TailRemote\n1.0.0 alpha   ·   WebRTC and ZXing",12,GRAY));
    }
    void options(){
        String[] names={"Audio","Data saver  ·  720p / 3 Mbps","Limit to 30 fps"};
        boolean[] checks={sound,saver,fps==30};
        new AlertDialog.Builder(this).setTitle("Stream settings").setMultiChoiceItems(names,checks,(d,i,on)->checks[i]=on)
            .setPositiveButton("Save",(d,i)->{address=field.getText().toString();sound=checks[0];saver=checks[1];fps=checks[2]?30:60;
                prefs.edit().putBoolean("sound",sound).putBoolean("save",saver).putInt("fps",fps).apply();home();
            }).setNegativeButton("Cancel",null).show();
    }
    void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    void confirm(String title,String msg,String ok,Runnable action){
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("Cancel",null).setPositiveButton(ok,(d,i)->action.run()).show();
    }
    void open(String raw,boolean browser){
        final String url;
        try{url=Wire.address(raw);}catch(Exception e){field.setError("Enter a host and port without credentials, path or query.");return;}
        address=url;
        Runnable start=()->{
            if(browser){
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){toast("No browser installed.");}
            }else begin(null);
        };
        if(url.startsWith("http:"))confirm("Trust this private network?",url+"\n\nHTTP exposes sign-in and session setup to the network. Only continue on a trusted LAN or encrypted VPN.","Continue",start);
        else start.run();
    }
    void begin(Object display){
        Wire existing=display!=null&&current!=null?current.wire:null;
        stop();sheet();section("Connecting");row(label(address,19,WHITE));row(button("Cancel",this::home));
        current=new Session(this,existing==null?new Wire(address):existing);current.connect(null,display);
    }
    void token(){
        if(current.pc!=null){failure("Access expired. Reconnect to sign in.");return;}
        sheet();section("Sign in to "+address);EditText t=entry("Access token");
        t.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        t.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);row(t);
        row(button("Connect",()->{String pass=t.getText().toString().trim();if(pass.isEmpty()){t.setError("Enter the host token");return;}
            sheet();section("Signing in…");row(button("Cancel",this::home));current.connect(pass,null);}));
        row(button("Cancel",this::home));t.requestFocus();
    }
    void failure(String why){
        stop();sheet();section("Connection ended");row(label(why,20,WHITE));row(label(address,14,GRAY));
        row(button("Retry",()->begin(null)));row(button("Back to computers",this::home));
    }
    void live(){
        notice.setVisibility(View.GONE);
        prefs.edit().putString("saved",TextUtils.join("\n",Wire.remember(prefs.getString("saved",""),address))).apply();reveal();
    }
    void reveal(){tools.setVisibility(View.VISIBLE);handler.removeCallbacks(hide);handler.postDelayed(hide,4800);}
    void tool(String s,Runnable action){
        Button b=button(s,()->{reveal();action.run();});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
        p.rightMargin=dp(4);tools.addView(b,p);
    }
    void viewer(Session q){
        if(factory==null){
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(getApplicationContext()).createInitializationOptions());
            egl=EglBase.create();
            factory=PeerConnectionFactory.builder().setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();
        }
        chrome(true);
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);
        q.screen=new SurfaceViewRenderer(this);q.screen.init(egl.getEglBaseContext(),q);
        q.screen.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT);
        frame.addView(q.screen,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        Touch touch=new Touch(q);frame.setOnTouchListener(touch);frame.setOnGenericMotionListener(touch);
        notice=label("Waiting for video…",16,WHITE);frame.addView(notice,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        LinearLayout dock=new LinearLayout(this);dock.setOrientation(LinearLayout.VERTICAL);dock.setGravity(Gravity.CENTER);
        HorizontalScrollView strip=new HorizontalScrollView(this);tools=new LinearLayout(this);strip.addView(tools);dock.addView(strip);
        tool("Display",this::displays);tool("Keys",this::keyboard);tool("Esc",()->key("Escape"));tool("Enter",()->key("Enter"));
        tool("⌫",()->key("Backspace"));tool("Tab",()->key("Tab"));
        tool(pinned?"Unpin":"Pin",()->{pinned=!pinned;((Button)tools.getChildAt(6)).setText(pinned?"Unpin":"Pin");});
        tool("Info",()->new AlertDialog.Builder(this).setTitle("Stream details")
            .setMessage(address+"\n"+q.width+" × "+q.height+"  ·  H.264\nTarget "+fps+" fps"+(saver?"  ·  3 Mbps cap":"")+"\n\nTap to click, hold for right click, drag to select and use two fingers to scroll. Leaving the app disconnects this session.")
            .setPositiveButton("OK",null).show());
        tool("Refresh",()->q.control("request-keyframe"));tool("Disconnect",this::home);
        Button toggle=button("•••",()->{if(tools.getVisibility()==View.VISIBLE)tools.setVisibility(View.GONE);else reveal();});
        toggle.setContentDescription("Toggle desktop controls");toggle.setAlpha(.72f);dock.addView(toggle,dp(62),dp(40));
        frame.addView(dock,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));setContentView(frame);reveal();
    }
    public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused && current!=null && current.screen!=null)chrome(true);
    }
    void displays(){
        Session q=current;String[] labels=new String[q.displays.length()];
        for(int i=0;i<labels.length;i++)labels[i]=q.displays.optJSONObject(i).optString("name","Display "+(i+1));
        new AlertDialog.Builder(this).setTitle("Choose display").setItems(labels,(d,i)->{if(current==q)begin(q.displays.optJSONObject(i).opt("id"));}).show();
    }
    void key(String code){if(current!=null){current.send(Wire.key(code,true,0));current.send(Wire.key(code,false,0));}}
    void keyboard(){
        EditText t=entry("Text to send");t.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8192)});
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Remote keyboard").setView(t).setPositiveButton("Send",(a,i)->{
            if(current!=null && t.length()>0)current.send(Wire.text(t.getText().toString()));
        }).setNegativeButton("Cancel",null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);t.requestFocus();d.show();
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=10||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
        new Thread(()->{
            try{
                BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}
                opt.inJustDecodeBounds=false;opt.inSampleSize=1;
                while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1800)opt.inSampleSize*=2;
                Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,opt);}
                int w=b.getWidth(),h=b.getHeight();int[] pixels=new int[w*h];b.getPixels(pixels,0,w,0,0,w,h);b.recycle();
                String value=new com.google.zxing.qrcode.QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)))).getText();
                Uri u=Uri.parse(value);String url=Wire.address(u.buildUpon().clearQuery().fragment(null).build().toString());
                runOnUiThread(()->{field.setText(url);toast("Verify the address before connecting. Enter any token separately.");});
            }catch(Exception e){runOnUiThread(()->toast("Could not read a host QR code."));}
        }).start();
    }
    public boolean dispatchKeyEvent(KeyEvent e){
        String code=Physical.code(e.getKeyCode());
        if(current!=null && current.first && current.ready && code!=null && e.getAction()!=KeyEvent.ACTION_MULTIPLE){
            int mods=(e.isShiftPressed()?1:0)|(e.isCtrlPressed()?2:0)|(e.isAltPressed()?4:0)|(e.isMetaPressed()?8:0);
            byte[] packet=Wire.key(code,e.getAction()==KeyEvent.ACTION_DOWN,mods);
            if(e.getRepeatCount()>0)packet[2]=1;
            current.send(packet);return true;
        }
        return super.dispatchKeyEvent(e);
    }
    public void onBackPressed(){if(current!=null)home();else super.onBackPressed();}
    protected void onStop(){super.onStop();if(current!=null)home();}
    protected void onDestroy(){stop();if(factory!=null)factory.dispose();if(egl!=null)egl.release();super.onDestroy();}
}
