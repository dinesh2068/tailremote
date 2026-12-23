import subprocess as sp,time,xml.etree.ElementTree as ET,re
pkg="org.grimmoir.tailremote"
def adb(*args,timeout=150):
    return sp.check_output(['adb',*map(str,args)],timeout=timeout)
def shell(*a):return adb('shell',*a).decode().strip()
from live import serve
from PIL import Image
from io import BytesIO
def wait(label,tap=False):
    nodes=[]
    for i in range(6):
        raw=shell('uiautomator dump /sdcard/screen.xml >/dev/null && cat /sdcard/screen.xml')
        if '<hierarchy' not in raw:continue
        nodes=list(ET.fromstring(raw).iter('node'))
        for n in nodes:
            if ' '.join(n.get('text','').lower().split())==' '.join(label.lower().split()) or (label in ['Access token','computer.ts.net:7443'] and n.get('class')=='android.widget.EditText'):
                print('PASS',label,flush=True)
                if tap:
                    x,y,r,b=map(int,re.findall('[0-9]+',n.get('bounds')))
                    shell('input','tap',(x+r)//2,(y+b)//2)
                return
        time.sleep(1)
    raise Exception((label,[n.get('text') for n in nodes]))
peer,server=serve()
import atexit
def capture():
    try:
        open('lastscreen.png','wb').write(adb('exec-out','screencap','-p'))
        open('androidlog.txt','wb').write(adb('logcat','-d','-t','400'))
    except Exception as exc: print('Could not save diagnostics',exc)
    print(adb('logcat','-d','-b','crash','-t','60').decode(errors='replace'))
atexit.register(capture)
print(adb('install','-r','out/TailRemote-1.0.0-alpha01.apk',timeout=300))
for k in ['window_animation_scale','transition_animation_scale','animator_duration_scale']:shell('settings','put','global',k,0)
shell('input','keyevent','82')
print(adb('reverse','tcp:17643','tcp:17643'))
print(shell('am','start','-W','-n',pkg+'/.Main'))
wait('TailRemote')
open('home.png','wb').write(adb('exec-out','screencap','-p'))
wait('60 fps   ·   Sound on',True)
wait('Stream settings')
wait('Cancel',True)
wait('computer.ts.net:7443',True)
shell('input','text','http://127.0.0.1:17643')
if 'mInputShown=true' in shell('dumpsys','input_method'):shell('input','keyevent','4')
wait('Connect',True)
wait('Trust this private network?')
wait('Continue',True)
wait('Access token',True)
shell('input','text','demo')
if 'mInputShown=true' in shell('dumpsys','input_method'):shell('input','keyevent','4')
wait('Connect',True)
seen=set()
deadline=time.monotonic()+40
while time.monotonic()<deadline:
    image=Image.open(BytesIO(adb('exec-out','screencap','-p'))).convert('RGB')
    x,y=image.width//2,image.height//2
    r,g,b=image.getpixel((x,y))
    if r>170 and g<80 and 'red' not in seen:
        image.save('red.png');seen.add('red')
    if g>170 and r<80 and 'green' not in seen:
        image.save('green.png');seen.add('green')
    if len(seen)==2 and 'ready' in peer.events:break
    time.sleep(.22)
assert len(seen)==2 and 'ready' in peer.events,(seen,peer.events)
print('PASS Android rendered two H.264 colors and acknowledged video')
shell('input','tap',x,y)
time.sleep(1)
assert peer.events[-2:]==[2,3],peer.events
print('PASS Android click received by peer')
shell('input','keyevent','4')
wait('TailRemote')
assert peer.stop.wait(10),'Session DELETE missing'
print('PASS session ended')
server.shutdown()
