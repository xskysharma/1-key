from pathlib import Path
import xml.etree.ElementTree as ET
import hashlib
a='{http://schemas.android.com/apk/res/android}'
root=ET.parse('AndroidManifest.xml')
assert {x.get(a+'name') for x in root.findall('uses-permission')} == {'android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES'}
assert root.find('application/provider').get(a+'exported')=='false'
assert root.find('application').get(a+'usesCleartextTraffic')=='false' 
assert root.find('application/service').get(a+'permission')=='android.permission.BIND_INPUT_METHOD'
assert root.find('application').get(a+'allowBackup')=='false'
assert hashlib.sha256(Path('premium.webp').read_bytes()).hexdigest()=='c02dfc217fd225b9d16294f238209b9a141ae77e47e0d705389ec79db78cebc1'
words=dict(line.split() for line in Path('hindi.txt').read_text().splitlines())
assert words['kaise']=='कैसे' and len(words)>140
assert all(len(row.split('|'))==3 for row in Path('phrases.txt').read_text().splitlines())
for f in ['OneKeyImeService.java','Studio.java','Style.java']:
    code=Path(f).read_text()
    assert not any(word in code for word in ['java.net','android.util.Log','FileOutputStream'])
print(len(words),'Hindi mappings. Source checks passed.')
assert hashlib.sha256(Path("logo.webp").read_bytes()).hexdigest()=="f4314cfe44b61a9415d2d748441859b8b149f32869afca75b348087e3c855efc"
ime=Path('OneKeyImeService.java').read_text()
assert ime.count('getPrimaryClip(')==1 and 'page==7&&!locked' in ime
assert 'if(locked||query==null' in ime and 'clearSession();' in ime
assert 'com.onewave.onekey.translate' not in ime
