from pathlib import Path
import xml.etree.ElementTree as ET
import hashlib
a='{http://schemas.android.com/apk/res/android}'
root=ET.parse('AndroidManifest.xml')
assert not root.findall('uses-permission')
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
from preview import manifest
from version import VERSION, NOTES
up=ET.parse('Updater.xml')
assert up.getroot().get(a+"versionName")==VERSION
assert up.getroot().get(a+"versionCode")==root.getroot().get(a+"versionCode")
assert set(n.get(a+'name').rsplit('.',1)[-1] for n in up.findall('uses-permission'))=={
    'INTERNET','RECEIVE_BOOT_COMPLETED','POST_NOTIFICATIONS','REQUEST_INSTALL_PACKAGES','ACCESS_NETWORK_STATE'}
assert up.find('application/service').get(a+'permission')=='android.permission.BIND_JOB_SERVICE'
assert up.find('application').get(a+'usesCleartextTraffic')=='false'
assert up.find('application/provider').get(a+'exported')=='false'
assert root.find('application/provider').get(a+'exported')=='false'
assert root.find('queries/package').get(a+'name')==up.getroot().get('package')
for path in ('AndroidManifest.xml','Updater.xml'):
    preview=manifest(path)
    assert preview.getroot().get(a+"versionName")==VERSION
    assert '.preview' in preview.getroot().get('package')
    assert '.preview' in preview.find('application/provider').get(a+'authorities')
    assert '.preview' in preview.find('queries/package').get(a+'name')
    assert preview.find('application/activity').get(a+'name').startswith('com.onewave.onekey.')
print('Keyboard and OTA package separation verified.')
assert NOTES.read_text(encoding="utf-8").strip()
assert f"# 1-key {VERSION}" in Path("README.md").read_text()
print("Verified build metadata and local release notes for",VERSION)
assert len(Path('phrases.txt').read_text().splitlines())>=40
