import subprocess,time,xml.etree.ElementTree as ET,re
from pathlib import Path
from version import VERSION, NOTES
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
def click_label(text):
    tap(next(n for n in dump() if n.get("text")==text))
    time.sleep(.5)
def check_about(name,preview=False):
    click_label("About")
    shot(name+"-about")
    labels=[n.get('text','') for n in dump()]
    assert "Version "+VERSION in labels, labels
    assert ("Preview" in labels)==preview, labels
    assert "OTA updates" in labels and "What’s new" in labels
    if preview:
        assert "Manage stable release alerts" in labels
    click_label("What’s new")
    shot(name+"-whats-new")
    notes=[n.get("text","") for n in dump()]
    assert "What’s new in "+VERSION in notes, notes
    assert any(NOTES.read_text().splitlines()[0] in t for t in notes), notes
    adb('shell','input','keyevent','4')
    time.sleep(.5)
ime='com.onewave.onekey/.service.OneKeyImeService'
print(adb('shell','ime','enable',ime),adb('shell','ime','set',ime))
# Both actual density overrides and the ~363/380 dp smallest-width cases.
for width,height,density in [(1080,2400,363),(1080,2400,380),(1080,1920,476),(1080,1920,455),(1768,2208,420)]:
    adb('shell','wm','size',f'{width}x{height}')
    adb('shell','wm','density',density)
    name=str(density)
    adb('shell','cmd','uimode','night','yes' if density==455 else 'no')
    try:
        adb('shell','am','start','-S','-W','-n','com.onewave.onekey/.Studio')
        time.sleep(2)
        adb('shell','ime','set',ime)
        shot(name+'-studio')
        if density in (455,476):
            def page(title):
                tap(next(n for n in dump() if n.get('text')==title));time.sleep(.5)
            check_about(name)
            if density==476:
                adb('shell','input','swipe',510,1380,510,440,380)
                time.sleep(.8)
                shot(name+'-about-links')
                click_label("Credits and licences")
                click_label("1-key · GPL v3 or later")
                assert any("GNU GENERAL PUBLIC LICENSE" in n.get("text","") for n in dump())
                adb('shell','input','keyevent','4')
                time.sleep(.5)
            page('Layout');shot(name+'-preferences');page('Typing');shot(name+'-typing-options');page('Setup')
        if density==476:
            adb('shell','input','swipe',910,700,160,700,260)
            time.sleep(.5)
            assert any(n.get('text')=='Preferences' for n in dump()),'Settings swipe failed'
            page('Setup')
        tap(field(dump()));time.sleep(2)
        shot(name+'-typing')
        nodes=dump()
        # UIAutomator's default window is the activity, so derive key centres
        # from the fixed bottom navigation and Android logical display size.
        nav=next(n for n in nodes if n.get('text')=='Privacy')
        base=int(re.findall(r'\d+',nav.get('bounds'))[-1])
        d=density/160
        # The label sits inside the activity navigation, above the IME window.
        row_dp=max(48,min(55,(width/d-4)*.141))
        grid_top=21+47
        split=width/d>=595
        unit=(width-4*d)/(12 if split else 10)
        print('Layout',width,height,d,base,unit,flush=True)
        if density==420:
            ax=int(2*d+unit*.5);bx=int(2*d+unit*10.5);top=int(base+d*(grid_top+.5*row_dp))
        for c in 'kaise':
            row=0 if c in 'qwertyuiop' else 1
            index=['qwertyuiop','asdfghjkl'][row].index(c)
            x=2*d+unit*(.5+index+.5*row+(2 if split and index>=(4 if row else 5) else 0))
            y=base+d*(grid_top+row_dp*(row+.5))
            adb('shell','input','tap',int(x),int(y))
        time.sleep(1)
        shot(name+'-result')
        actual=field(dump()).get('text')
        assert actual.lower()=='kaise',actual
        print(width,height,density,actual,flush=True)
        if density!=420:
            # Visit every letter, with off-centre contacts on alternating sides.
            # A short upward or sideways release from a visible face stays put.
            for r,letters in enumerate(['qwertyuiop','asdfghjkl','zxcvbnm']):
                for j,letter in enumerate(letters):
                    cx=(.5,1,2)[r]+j
                    x=int(2*d+unit*(cx+(.36 if j%2 else -.36)))
                    y=int(base+d*(grid_top+row_dp*(r+.5)))
                    adb('shell','input','tap',x,y)
            y=int(base+d*(grid_top+row_dp*.5))
            adb('shell','input','swipe',int(2*d+unit*.90),y,int(2*d+unit*1.4),y,55)
            time.sleep(.35)
            actual=field(dump()).get('text').lower()
            assert actual=='kaiseqwertyuiopasdfghjklzxcvbnmq',actual
            shot(name+'-all-letters')
            if density==476:
                # Restart with a clean host editor for the gesture tests below.
                adb('shell','am','start','-S','-W','-n','com.onewave.onekey/.Studio')
                time.sleep(1)
                adb('shell','ime','set',ime)
                tap(field(dump()));time.sleep(1.5)
                for c in 'kaise':
                    row=0 if c in 'qwertyuiop' else 1
                    index=['qwertyuiop','asdfghjkl'][row].index(c)
                    adb('shell','input','tap',int(2*d+unit*(.5+index+.5*row)),int(base+d*(grid_top+row_dp*(row+.5))))
                time.sleep(.3)
                assert field(dump()).get('text').lower()=='kaise'
        if density==476:
            # Tools open and close without changing the host field.
            adb('shell','input','tap',int(24*d),int(base+d*44))
            time.sleep(1);shot('tools')
            adb('shell','input','swipe',int(width*.8),int(base+d*135),int(width*.2),int(base+d*135),220)
            time.sleep(.5);shot('tools-second')
            adb('shell','input','tap',int(24*d),int(base+d*44))
            time.sleep(.6)
            def press(k):
                x,y={'space':(5,3.5),'del':(9.25,2.5),'t':(4.5,.5),'e':(2.5,.5),'h':(6,1.5)}[k]
                adb('shell','input','tap',int(2*d+unit*x),int(base+d*(grid_top+row_dp*y)))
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
            y=int(base+d*(grid_top+.5*row_dp))
            adb('shell','input','swipe',int(2*d+unit*4.5),y,int(2*d+unit*8.5),y,430)
            shot('swipe')
            expect('kaise to')
            for duration in (145,245):
                adb('shell','input','swipe',int(2*d+unit*4.5),y,int(2*d+unit*8.5),y,duration)
            expect('kaise to to to')
            y=int(base+d*(grid_top+row_dp*2.5))
            adb('shell','input','swipe',int(2*d+unit*9.25),y,int(2*d+unit*6.25),y,185)
            expect('kaise to to')
            adb('shell','input','tap',int(2*d+unit*3),int(base+d*(grid_top+row_dp*3.5)))
            time.sleep(1)
            time.sleep(.7)
            shot('emoji')
            adb('shell','input','tap',int(24*d),int(base+d*130))
            time.sleep(.5)
            value=field(dump()).get('text')
            assert '😀' in value,value
            print('Emoji inserted',value,flush=True)
            adb('shell','input','tap',int(22*d),int(base+d*44))
            time.sleep(.5)
            adb('shell','input','swipe',int(22*d),int(base+d*44),int(22*d),int(base+d*44),800)
            time.sleep(1)
            assert any(n.get('text')=='1-key settings' for n in dump()),'Tools long press did not open Settings'
            shot('settings')
            page('Theme');shot('theme')
            adb('shell','input','keyevent','4');time.sleep(.6)
            adb('shell','input','keyevent','4');time.sleep(.6)
            page('Privacy');page('Private mode');page('Setup')
            tap(field(dump()));time.sleep(1.5);shot('private')
            press('t');press('e');press('h');press('space')
            expect('teh')
            for r,letters in enumerate(['qwertyuiop','asdfghjkl','zxcvbnm']):
                for j,letter in enumerate(letters):
                    dx=(.29 if j%2 else -.29)
                    centre=[.5,1,2][r]+j
                    adb('shell','input','tap',int(2*d+unit*(centre+dx)),int(base+d*(grid_top+row_dp*(r+.5))))
            expect('teh qwertyuiopasdfghjklzxcvbnm')
            y=int(base+d*(grid_top+.5*row_dp))
            adb('shell','input','swipe',int(2*d+unit*.96),y,int(2*d+unit*1.36),y,55)
            expect('teh qwertyuiopasdfghjklzxcvbnmw')
            adb('shell','input','tap',int(2*d+unit*3),int(base+d*(grid_top+row_dp*3.5)))
            time.sleep(.7)
            adb('shell','input','tap',int(24*d),int(base+d*130))
            time.sleep(.4)
            assert '😀' in field(dump()).get('text')
            adb('shell','input','keyevent','4');time.sleep(.6)
            page('Privacy');page('Private mode');page('Setup')
    except Exception:
        shot(name+'-error')
        print(adb('logcat','-b','crash','-d')[-2500:])
        raise

# CI-only instrumentation, built separately and signed with the emulator's disposable key.
def rollover():
    import os,zipfile,shutil
    from subprocess import run
    sdk=Path(os.environ['ANDROID_HOME'])
    bt=sdk/'build-tools/35.0.0'
    jar=sdk/'platforms/android-35/android.jar'
    folder=Path('out/rollover')
    folder.mkdir(exist_ok=True)
    src=folder/'Rollover.java'
    shutil.copy('Rollover.java.test',src)
    manifest=folder/'AndroidManifest.xml'
    manifest.write_text('''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.onewave.test">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
    <instrumentation android:name=".Rollover" android:targetPackage="com.onewave.test"/>
    <application android:hasCode="true" android:theme="@android:style/Theme.Material.Light.NoActionBar"><activity android:name=".Rollover$Editor" android:exported="false"/></application></manifest>''')
    def cmd(*args):run(list(map(str,args)),check=True)
    cmd('javac','--release','8','-cp',jar,'-d',folder,src)
    cmd(bt/'d8','--min-api','26','--lib',jar,'--output',folder,*folder.rglob('*.class'))
    apk=folder/'test.apk'
    cmd(bt/'aapt2','link','-I',jar,'--manifest',manifest,'-o',folder/'raw.apk')
    with zipfile.ZipFile(folder/'raw.apk','a') as z:z.write(folder/'classes.dex','classes.dex')
    cmd(bt/'zipalign','-f','4',folder/'raw.apk',apk)
    cmd(bt/'apksigner','sign','--ks',Path(os.environ['RUNNER_TEMP'])/'test.p12','--ks-pass','pass:android',apk)
    print(adb('install','-r',apk),flush=True)
    result=adb('shell','am','instrument','-w','-r','-e','ax',ax,'-e','bx',bx,'-e','y',top,'com.onewave.test/.Rollover')
    print(result,flush=True)
    assert 'typed=qoqoqoqoqoqqoq' in result
if 'RUNNER_TEMP' in __import__('os').environ:rollover()

# The separate package must recognise the matching keyboard and offer opt-in.
def updates_check():
    updater="com.onewave.onekey.updater"
    adb('shell','am','start','-W','-n',updater+'/.Updates')
    time.sleep(1)
    nodes=dump()
    assert any('Enable OTA update checks' in n.get('text','') for n in nodes), 'OTA pairing failed'
    shot('updates')
    tap(next(n for n in nodes if n.get('text','').lower()=='manual only'))
    time.sleep(.5)
    nodes=dump()
    assert any('Installed' in n.get('text','') and VERSION in n.get('text','') for n in nodes)
    assert any('Check automatically' in n.get('text','') for n in nodes)
    shot('updates-manual')
    # Exercise the scheduling switch on the disposable emulator. Android may
    # defer the network check. Registration and cancellation are local.
    adb('shell','pm','grant',updater,'android.permission.POST_NOTIFICATIONS')
    toggle=next(n for n in dump() if 'Check automatically' in n.get('text',''))
    tap(toggle)
    time.sleep(.7)
    assert 'com.onewave.onekey.updater/.Updates$Poll' in adb('shell','dumpsys','jobscheduler') or 'Updates$Poll' in adb('shell','dumpsys','jobscheduler')
    shot('updates-scheduled')
    tap(next(n for n in dump() if 'Check automatically' in n.get('text','')))
    time.sleep(.3)
    assert any('Check automatically' in n.get('text','') and n.get('checked')=='false' for n in dump())
updates_check()

# Verify the actual side-by-side packages, including resource and class names.
def test_preview():
    for apk in sorted(Path('out/preview').glob('*-Preview-*.apk')):
        print(adb('install',apk))
    pkg='com.onewave.onekey.preview'
    component=pkg+'/com.onewave.onekey.service.OneKeyImeService'
    adb('shell','ime','enable',component)
    adb('shell','ime','set',component)
    adb('shell','am','start','-W','-n',pkg+'/com.onewave.onekey.Studio')
    time.sleep(1)
    tap(field(dump()))
    time.sleep(1.4)
    assert component in adb('shell','settings','get','secure','default_input_method')
    adb('shell','input','tap',ax,top)
    time.sleep(.45)
    assert field(dump()).get('text','').lower()=='q'
    shot('preview-typing')
    adb('shell','input','keyevent','4')
    adb('shell','wm','size','1080x2400')
    adb('shell','wm','density',476)
    adb('shell','am','start','-S','-W','-n',pkg+'/com.onewave.onekey.Studio')
    time.sleep(1.5)
    check_about("preview",True)
    click_label("OTA updates")
    time.sleep(.7)
    assert any('Enable OTA update checks' in n.get('text','') for n in dump())
    print('Preview typing and updater pairing OK')
test_preview()
