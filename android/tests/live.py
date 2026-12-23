"""A loopback-only WebRTC peer for Android emulator tests. No real desktop data."""
import logging;logging.basicConfig(level=logging.INFO)
import asyncio, threading, struct, math, re, json, time
import aioice.ice
from aiortc import (RTCPeerConnection, RTCConfiguration, RTCSessionDescription,
                    VideoStreamTrack,AudioStreamTrack,RTCRtpSender)
from av import VideoFrame
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

# Only expose local candidates. The Android emulator uses 10.0.2.2 for host loopback.
aioice.ice.get_host_addresses=lambda **kwargs:['127.0.0.1']
def new_peer():return RTCPeerConnection(RTCConfiguration(iceServers=[]))
class Bars(VideoStreamTrack):
    async def recv(self):
        pts,tb=await self.next_timestamp()
        f=VideoFrame(320,180,'yuv420p')
        for p,value in zip(f.planes, (81,90,240) if (pts//90000)%2==0 else (145,54,34)):
            p.update(bytes([value])*p.buffer_size)
        f.pts,f.time_base=pts,tb
        return f
class Tone(AudioStreamTrack):
    async def recv(self):
        f=await super().recv()
        f.planes[0].update(b''.join(struct.pack('<h',int(700*math.sin(2*math.pi*400*i/f.sample_rate))) for i in range(f.samples)))
        return f
class Host:
    def __init__(self):
        self.pc=None
        self.events=[]
        self.stop=threading.Event()
    async def offer(self,data,emulator):
        assert data['displayID']=='test' and data['audio'] and data['codec']=='H264'
        p=self.pc=new_peer()
        @p.on('datachannel')
        def observe(ch):
            @ch.on('message')
            def message(m):
                if m=='video-ready':self.events.append('ready')
                elif isinstance(m,bytes) and len(m)==11 and m[0] in (2,3):self.events.append(m[0])
        await p.setRemoteDescription(RTCSessionDescription(data['sdp'],'offer'))
        p.addTrack(Bars());p.addTrack(Tone())
        video=next(t for t in p.getTransceivers() if t.kind=='video')
        video.setCodecPreferences([c for c in RTCRtpSender.getCapabilities('video').codecs if c.mimeType=='video/H264'])
        await p.setLocalDescription(await p.createAnswer())
        s=p.localDescription.sdp
        assert 'H264/90000' in s and 'opus/48000' in s
        if emulator:s=s.replace('127.0.0.1','10.0.2.2')
        return {'sessionID':'test1','sdp':s}
    async def close(self):
        if self.pc:await self.pc.close()
        self.stop.set()
def serve():
    loop=asyncio.new_event_loop()
    threading.Thread(target=loop.run_forever,daemon=True).start()
    h=Host()
    class API(BaseHTTPRequestHandler):
        def result(self,status,data,cookie=False):
            b=json.dumps(data).encode()
            self.send_response(status)
            self.send_header('Content-Type','application/json')
            self.send_header('Content-Length',str(len(b)))
            if cookie:self.send_header('Set-Cookie','session=dev; HttpOnly; Path=/')
            self.end_headers();self.wfile.write(b)
        def do_GET(self):
            if self.path!='/api/status':return self.result(404,{})
            if self.headers.get('Cookie')!='session=dev':return self.result(401,{'authRequired':True})
            self.result(200,{'displays':[{'id':'test','primary':True,'name':'Test'}]})
        def do_POST(self):
            body=json.loads(self.rfile.read(int(self.headers['Content-Length'])))
            if self.path=='/api/auth' and body.get('token')=='demo':return self.result(200,{},True)
            if self.path=='/api/offer' and self.headers.get('Cookie')=='session=dev':
                result=asyncio.run_coroutine_threadsafe(h.offer(body,True),loop).result(20)
                return self.result(200,result)
            self.result(401,{})
        def do_DELETE(self):
            if self.path!='/api/sessions/test1':return self.result(404,{})
            asyncio.run_coroutine_threadsafe(h.close(),loop).result(10)
            self.result(200,{})
    server=ThreadingHTTPServer(('127.0.0.1',17643),API)
    threading.Thread(target=server.serve_forever,daemon=True).start()
    return h,server

async def verify():
    import urllib.request, urllib.error, http.cookiejar
    h,server=serve()
    client=urllib.request.build_opener(urllib.request.ProxyHandler({}),urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
    def api(path,data=None,method=None):
        req=urllib.request.Request('http://127.0.0.1:17643/api/'+path, data=json.dumps(data).encode() if data else None,method=method)
        with client.open(req,timeout=25) as response:
            return json.load(response)
    try:
        api('status')
        raise AssertionError('expected a challenge')
    except urllib.error.HTTPError as e:
        assert e.code==401
    api('auth',dict(token='demo'))
    assert api('status')['displays'][0]['id']=='test'
    print('PASS local HTTP auth and display discovery')
    viewer=new_peer()
    try:
        channel=viewer.createDataChannel('input')
        viewer.createDataChannel('mouse',ordered=False,maxRetransmits=0)
        v=viewer.addTransceiver('video',direction='recvonly')
        a=viewer.addTransceiver('audio',direction='recvonly')
        await viewer.setLocalDescription(await viewer.createOffer())
        sdp=re.sub(r"a=(?:candidate:.*|end-of-candidates)\r\n","",viewer.localDescription.sdp)
        answer=await asyncio.to_thread(api,'offer',dict(displayID='test',audio=True,codec='H264',sdp=sdp))
        assert '10.0.2.2' in answer['sdp']
        answer['sdp']=answer['sdp'].replace('10.0.2.2','127.0.0.1')
        await viewer.setRemoteDescription(RTCSessionDescription(answer['sdp'],'answer'))
        colors=set()
        for i in range(65):
            frame=await v.receiver.track.recv()
            r,g,b=frame.to_rgb().to_image().getpixel((160,90))
            if r>180 and g<65:colors.add('red')
            if g>180 and r<65:colors.add('green')
            if len(colors)==2:break
        assert len(colors)==2
        print('PASS changing H.264 frames')
        audio=await a.receiver.track.recv()
        assert any(bytes(audio.planes[0]))
        print('PASS Opus tone decoded')
        while channel.readyState!='open':await asyncio.sleep(.1)
        channel.send('video-ready')
        for op in (2,3):channel.send(struct.pack('<BBBHHI',op,0,0,32768,32768,op))
        await asyncio.sleep(.5)
        assert h.events==['ready',2,3],h.events
        print('PASS video-ready and ordered click down/up')
    finally:
        await viewer.close()
        await asyncio.to_thread(api,'sessions/test1',None,'DELETE')
        assert h.stop.is_set()
        server.shutdown()
        server.server_close()
        print('PASS HTTP session cleanup')
if __name__=='__main__':asyncio.run(asyncio.wait_for(verify(),75))
