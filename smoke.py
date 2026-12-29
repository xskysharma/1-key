import subprocess,time,xml.etree.ElementTree as ET,re
from pathlib import Path
def adb(*a):
    return subprocess.check_output(['adb',*map(str,a)]).decode()
def dump():
    for _ in range(5):
        adb('shell','uiautomator','dump','/sdcard/test.xml')
        try:return list(ET.fromstring(adb('exec-out','cat','/sdcard/test.xml')).iter('node'))
        except ET.ParseError:time.sleep(1)
    raise RuntimeError('No view hierarchy')
def tap(node):
    x,y,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
    adb('shell','input','tap',(x+r)//2,(y+b)//2)
def shot(name):
    Path('screens').mkdir(exist_ok=True)
    Path('screens/'+name+'.png').write_bytes(subprocess.check_output(['adb','exec-out','screencap','-p']))
def field(nodes):
    return next(n for n in nodes if n.get('class')=='android.widget.EditText')
ime='com.onewave.onekey/.service.OneKeyImeService'
print(adb('shell','ime','enable',ime),adb('shell','ime','set',ime))
for width,height,density in [(1080,1920,476),(1080,1920,455),(1768,2208,420)]:
    adb('shell','wm','size',f'{width}x{height}')
    adb('shell','wm','density',density)
    name=str(density)
    try:
        adb('shell','am','start','-S','-W','-n','com.onewave.onekey/.Studio')
        time.sleep(2)
        adb('shell','ime','set',ime)
        shot(name+'-studio')
        tap(field(dump()));time.sleep(2)
        shot(name+'-typing')
        nodes=dump()
        # UIAutomator's default window is the activity, so derive key centres
        # from the fixed bottom navigation and Android logical display size.
        nav=next(n for n in nodes if n.get('text')=='Privacy')
        base=int(re.findall(r'\d+',nav.get('bounds'))[-1])
        d=density/160
        split=width/d>=595
        unit=(width-4*d)/(12 if split else 10)
        print('Layout',width,height,d,base,unit,flush=True)
        for c in 'kaise':
            row=0 if c in 'qwertyuiop' else 1
            index=['qwertyuiop','asdfghjkl'][row].index(c)
            x=2*d+unit*(.5+index+.5*row+(2 if split and index>=(4 if row else 5) else 0))
            y=base+d*(7+49+57*(row+.5))
            adb('shell','input','tap',int(x),int(y))
        time.sleep(1)
        shot(name+'-result')
        actual=field(dump()).get('text')
        assert actual.lower()=='kaise',actual
        print(width,height,density,actual,flush=True)
        if density==476:
            def press(k):
                x,y={'space':(5,3.5),'del':(9.25,2.5),'t':(4.5,.5),'e':(2.5,.5),'h':(6,1.5)}[k]
                adb('shell','input','tap',int(2*d+unit*x),int(base+d*(56+57*y)))
            def expect(value):
                time.sleep(.4)
                got=field(dump()).get('text')
                print('Editor',repr(got),flush=True)
                assert got.strip().lower()==value,(value,got)
            for k in ['space','t','e','h','space']:press(k)
            expect('kaise the')
            press('del')
            expect('kaise teh')
            for k in ['del','del','del']:press(k)
            y=int(base+d*84)
            adb('shell','input','swipe',int(2*d+unit*4.5),y,int(2*d+unit*8.5),y,430)
            shot('swipe')
            expect('kaise to')
    except Exception:
        shot(name+'-error')
        print(adb('logcat','-b','crash','-d')[-2500:])
        raise
