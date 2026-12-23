package org.grimmoir.tailremote;
import org.webrtc.*;
import org.webrtc.PeerConnection.*;
import org.json.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import android.os.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

final class Session implements PeerConnection.Observer,SdpObserver,DataChannel.Observer,RendererCommon.RendererEvents {
    final Main owner;
    final Wire wire;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService io=Executors.newSingleThreadExecutor();
    PeerConnection pc;
    SurfaceViewRenderer screen;
    DataChannel input,mouse;
    String sessionId;
    Object display;
    VideoTrack track;
    boolean first,ready,closed;
    int width,height;
    JSONArray displays;
    Session(Main a,Wire connection){owner=a;wire=connection;}
    void post(Runnable task){ui.post(()->{if(!closed)task.run();});}
    void fail(String s){post(()->owner.failure(s));}
    void problem(Exception e){
        if(e instanceof Wire.Failure && ((Wire.Failure)e).status==401)post(owner::token);
        else if(e instanceof Wire.Failure)fail(e.getMessage());
        else if(e instanceof javax.net.ssl.SSLException)fail("Certificate check failed. Check the Tailscale hostname.");
        else if(e instanceof JSONException)fail("Unexpected response. Check the TailRemote host version.");
        else fail("Host unavailable. Check the address and your network.");
    }
    void connect(String token,Object chosen){
        io.execute(()->{
            try{
                if(token!=null)wire.request("/api/auth",new JSONObject().put("token",token));
                JSONObject status=wire.request("/api/status",null);
                if(status.optBoolean("sameDevice")){fail("Choose another device.");return;}
                displays=status.getJSONArray("displays");
                if(displays.length()==0){fail("No display available on the host.");return;}
                display=displays.getJSONObject(0).get("id");
                for(int i=0;i<displays.length();i++){
                    JSONObject d=displays.getJSONObject(i);
                    if(chosen==null?d.optBoolean("primary"):chosen.equals(d.get("id")))display=d.get("id");
                }
                post(this::start);
            }catch(Exception e){problem(e);}
        });
    }
    void start(){
        try{
            owner.viewer(this);
            RTCConfiguration cfg=new RTCConfiguration(Collections.emptyList());
            cfg.sdpSemantics=SdpSemantics.UNIFIED_PLAN;
            pc=owner.factory.createPeerConnection(cfg,this);
            if(pc==null){fail("Could not prepare WebRTC.");return;}
            input=pc.createDataChannel("input",new DataChannel.Init());
            input.registerObserver(this);
            DataChannel.Init unreliable=new DataChannel.Init();
            unreliable.ordered=false; unreliable.maxRetransmits=0;
            mouse=pc.createDataChannel("mouse",unreliable);
            RtpTransceiver.RtpTransceiverInit recv=new RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY);
            pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,recv);
            if(owner.sound)pc.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,recv);
            pc.createOffer(this,new MediaConstraints());
            ui.postDelayed(()->{if(!first)fail("No video received. Check host codec and UDP access, or use the web viewer.");},30000);
        }catch(RuntimeException | LinkageError e){fail("Could not initialise native video.");}
    }
    public void onCreateSuccess(SessionDescription desc){post(()->pc.setLocalDescription(this,desc));}
    public void onSetSuccess(){
        post(()->{
            if(pc.signalingState()!=SignalingState.HAVE_LOCAL_OFFER)return;
            String sdp=pc.getLocalDescription().description;
            io.execute(()->{
                try{
                    JSONObject result=wire.request("/api/offer",Wire.offer(sdp,display,owner.client,owner.fps,owner.sound,owner.saver));
                    sessionId=result.getString("sessionID");
                    String answer=result.getString("sdp");
                    post(()->pc.setRemoteDescription(this,new SessionDescription(SessionDescription.Type.ANSWER,answer)));
                }catch(Exception e){problem(e);}
            });
        });
    }
    public void onCreateFailure(String s){fail("Could not prepare video offer.");}
    public void onSetFailure(String s){fail("Host and viewer could not agree on a video format.");}
    public void onAddTrack(RtpReceiver r,MediaStream[] streams){
        MediaStreamTrack t=r.track();
        if(t instanceof VideoTrack)post(()->{track=(VideoTrack)t;track.addSink(screen);});
    }
    public void onFirstFrameRendered(){post(()->{first=true;owner.live();ack();});}
    public void onFrameResolutionChanged(int w,int h,int rotation){post(()->{width=rotation%180==0?w:h;height=rotation%180==0?h:w;});}
    void control(String s){send(input,s.getBytes(StandardCharsets.UTF_8),false);}
    void ack(){if(first && ready)control("video-ready");}
    public void onStateChange(){post(()->{
        ready=input.state()==DataChannel.State.OPEN;
        if(ready){ack(); if(!first)control("request-keyframe");}
        else if(input.state()==DataChannel.State.CLOSED)fail("Host closed the input channel.");
    });}
    void send(DataChannel ch,byte[] data,boolean binary){
        if(!closed && ch!=null && ch.state()==DataChannel.State.OPEN)
            ch.send(new DataChannel.Buffer(ByteBuffer.wrap(data),binary));
    }
    void send(byte[] data){send(data[0]==1 && mouse!=null && mouse.state()==DataChannel.State.OPEN?mouse:input,data,true);}
    public void onIceConnectionChange(IceConnectionState state){
        if(state==IceConnectionState.FAILED)fail("Peer connection failed. Check private UDP access.");
        if(state==IceConnectionState.DISCONNECTED)post(()->ui.postDelayed(()->{
            if(!closed && pc.iceConnectionState()==IceConnectionState.DISCONNECTED)fail("Connection lost.");
        },6000));
    }
    void close(){
        if(closed)return;
        closed=true; ui.removeCallbacksAndMessages(null);
        if(track!=null)track.removeSink(screen);
        if(input!=null){input.unregisterObserver();input.dispose();}
        if(mouse!=null)mouse.dispose();
        if(pc!=null)pc.dispose();
        if(screen!=null)screen.release();
        io.execute(()->{if(sessionId!=null)try{wire.request("/api/sessions/"+URLEncoder.encode(sessionId,"UTF-8"),null);}catch(Exception ignored){}});
        io.shutdown();
    }
    public void onMessage(DataChannel.Buffer b){}
    public void onBufferedAmountChange(long n){}
    public void onIceConnectionReceivingChange(boolean b){}
    public void onSignalingChange(SignalingState s){}
    public void onIceCandidate(IceCandidate c){}
    public void onIceCandidatesRemoved(IceCandidate[] c){}
    public void onIceGatheringChange(IceGatheringState s){}
    public void onAddStream(MediaStream s){}
    public void onRemoveStream(MediaStream s){}
    public void onDataChannel(DataChannel d){}
    public void onRenegotiationNeeded(){}
}
