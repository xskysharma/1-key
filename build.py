"""Run from the source directory on Linux with Android SDK, NDK and Rust installed."""
import os, shutil, subprocess, zipfile, hashlib
from pathlib import Path as P
from version import VERSION, NOTES
def run(*args):
    subprocess.run(list(map(str,args)),check=True)
def build():
    sdk=P(os.environ['ANDROID_HOME'])
    bt=sdk/'build-tools/35.0.0'
    jar=sdk/'platforms/android-35/android.jar'
    ndk=P(os.environ['ANDROID_NDK_HOME'])/'toolchains/llvm/prebuilt/linux-x86_64/bin'
    out=P('out')
    if out.exists(): shutil.rmtree(out)
    out.mkdir()
    from languages import generate
    generate()
    from artwork import pack
    pack(out/"data")
    shutil.copyfile(NOTES, out/"data"/"whats-new.txt")
    shutil.copyfile("LICENSE", out/"data"/"LICENSE.txt")
    run('rustc','--edition=2021','--test','engine.rs','-o','out/tests')
    run('./out/tests')
    for abi,target,cc in [('arm64-v8a','aarch64-linux-android','aarch64-linux-android'),('armeabi-v7a','armv7-linux-androideabi','armv7a-linux-androideabi'),('x86_64','x86_64-linux-android','x86_64-linux-android')]:
        lib=out/'lib'/abi
        lib.mkdir(parents=True)
        run('rustc','--edition=2021','--target',target,'--crate-type=staticlib','-C','panic=abort','-O','engine.rs','-o',out/'libengine.a')
        run(ndk/(cc+'26-clang'),'-shared','-fPIC','-O2','-Wl,-z,max-page-size=16384','-Wl,--exclude-libs,ALL','-Wl,--no-undefined','bridge.c',out/'libengine.a','-ldl','-lm','-llog','-landroid','-latomic','-s','-o',lib/'libkeys.so')
    (out/"res/mipmap-nodpi").mkdir(parents=True)
    shutil.copy("premium.webp",out/"res/mipmap-nodpi/premium.webp")
    shutil.copy("logo.webp",out/"res/mipmap-nodpi/ic_launcher.webp")
    for f in P('.').glob('*.xml'):
        if f.name in ['AndroidManifest.xml','Translate.xml','Updater.xml']: continue
        folder=out/'res'/('xml' if f.stem=='method' else 'mipmap-anydpi-v26' if f.stem=='ic_launcher' else 'drawable')
        folder.mkdir(parents=True,exist_ok=True)
        shutil.copy(f,folder)
    run(bt/'aapt2','compile','--dir',out/'res','-o',out/'res.zip')
    for main in [True,False]:
        name='1-key' if main else '1-key-Updates'
        folder=out/name
        folder.mkdir()
        manifest='AndroidManifest.xml' if main else 'Updater.xml'
        sources=[p for p in P('.').glob('*.java') if p.stem not in ("Translate","Updates")] if main else [P("Updates.java"),P("updater/UpdateRules.java")]
        run('javac','-encoding','UTF-8','--release','8','-cp',jar,'-d',folder,*sources)
        run(bt/'d8','--min-api','26','--lib',jar,'--output',folder,*folder.rglob('*.class'))
        tmp=folder/'raw.apk'
        run(bt/'aapt2','link','-I',jar,'--manifest',manifest,'-o',tmp,out/'res.zip')
        with zipfile.ZipFile(tmp,'a',zipfile.ZIP_DEFLATED) as z:
            z.write(folder/'classes.dex','classes.dex')
            if main:
                for f in out.glob("data/*"): z.write(f,"assets/"+f.name,zipfile.ZIP_STORED if f.suffix==".bin" else zipfile.ZIP_DEFLATED)
                for f in out.glob('lib/*/*.so'): z.write(f,f.relative_to(out))
        apk=out/f"{name}-{VERSION}.apk"
        run(bt/'zipalign','-f','4',tmp,apk)
        permissions=subprocess.check_output([bt/'aapt','dump','permissions',apk]).decode()
        print(permissions)
        if main and 'uses-permission' in permissions: raise ValueError('Unexpected keyboard permission')
        if os.getenv('KEYSTORE'):
            run(bt/'apksigner','sign','--ks',os.environ['KEYSTORE'],'--ks-key-alias',os.environ['KEY_ALIAS'],'--ks-pass','env:KEYSTORE_PASSWORD','--key-pass','env:KEY_PASSWORD',apk)
            run(bt/'apksigner','verify','--verbose',apk)
    (out/'SHA256SUMS.txt').write_text(''.join(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+f.name+'\n' for f in sorted(out.glob('*.apk'))))
if __name__=='__main__': build()
