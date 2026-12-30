"""Sign side-by-side preview packages with the disposable emulator key only."""
from pathlib import Path
from xml.etree import ElementTree as ET
import os, subprocess, zipfile
from version import VERSION

PREFIX = "com.onewave.onekey"
ANDROID = "{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android",ANDROID[1:-1])

def manifest(path):
    tree=ET.parse(path)
    app=tree.getroot()
    package=app.get("package")
    assert package in (PREFIX,PREFIX+".updater")
    app.set("package",package.replace(PREFIX,PREFIX+".preview"))
    for node in app.iter():
        if node.tag in ("activity","provider","service"):
            name=node.get(ANDROID+"name")
            if name.startswith("."):
                node.set(ANDROID+"name",package+name)
        if node.tag=="package":
            node.set(ANDROID+"name",node.get(ANDROID+"name").replace(PREFIX,PREFIX+".preview"))
        for key in ("authorities","taskAffinity"):
            if ANDROID+key in node.attrib:
                node.set(ANDROID+key,node.get(ANDROID+key).replace(PREFIX,PREFIX+".preview"))
    config=app.find("application")
    config.set(ANDROID+"label",config.get(ANDROID+"label")+" Preview")
    return tree

def create():
    sdk=Path(os.environ["ANDROID_HOME"])
    tools=sdk/"build-tools/35.0.0"
    key=Path(os.environ["RUNNER_TEMP"])/"test.p12"
    folder=Path("out/preview")
    folder.mkdir(exist_ok=True)
    def run(*cmd):
        subprocess.run(list(map(str,cmd)),check=True)
    for app,xml in [("1-key","AndroidManifest.xml"),("1-key-Updates","Updater.xml")]:
        src=Path("out")/f"{app}-{VERSION}.apk"
        target=folder/f"{app}-Preview-{VERSION}.apk"
        raw=folder/"temp.apk"
        manifest(xml).write(folder/"AndroidManifest.xml",encoding="utf-8",xml_declaration=True)
        run(tools/"aapt2","link","-I",sdk/"platforms/android-35/android.jar","--manifest",folder/"AndroidManifest.xml","-o",raw,"out/res.zip")
        with zipfile.ZipFile(src) as original,zipfile.ZipFile(raw,"a") as package:
            for item in original.infolist():
                if item.filename=="classes.dex" or item.filename.startswith(("lib/","assets/")):
                    package.writestr(item.filename,original.read(item),compress_type=item.compress_type)
        run(tools/"zipalign","-f","4",raw,target)
        run(tools/"apksigner","sign","--ks",key,"--ks-pass","pass:android",target)
        run(tools/"apksigner","verify","--verbose",target)
        raw.unlink()
if __name__=="__main__":
    create()
