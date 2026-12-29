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
for width,height,density in [(1080,2400,476),(1080,2400,455),(1768,2208,420)]:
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
        for c in 'kaise':
            tap(next(n for n in nodes if n.get('content-desc')==c))
        time.sleep(1)
        shot(name+'-result')
        actual=field(dump()).get('text')
        assert actual.lower()=='kaise',actual
        print(width,height,density,actual)
    except Exception:
        shot(name+'-error')
        print(adb('logcat','-b','crash','-d')[-2500:])
        raise
