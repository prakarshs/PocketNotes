#!/usr/bin/env python3
"""Build a signed debug APK using only the Android SDK, JDK and Python 3."""
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile
import zipfile
from fetch_fonts import fetch as fetch_fonts

ROOT = pathlib.Path(__file__).resolve().parent
SRC = ROOT / 'app' / 'src' / 'main'
OUT = ROOT / 'dist'
WIN = os.name == 'nt'


def run(*args):
    cmd = [str(a) for a in args]
    if WIN and cmd[0].lower().endswith(('.bat', '.cmd')):
        cmd = ['cmd.exe', '/d', '/c', subprocess.list2cmdline(cmd)]
    subprocess.run(cmd, check=True)


def tool(folder, name):
    for suffix in (['.exe', '.bat', '.cmd', ''] if WIN else ['']):
        p = folder / (name + suffix)
        if p.is_file():
            return p
    raise SystemExit(f'Missing SDK tool: {name} in {folder}')


def main():
    sdk_env = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
    sdk = pathlib.Path(sdk_env) if sdk_env else pathlib.Path.home() / ('AppData/Local/Android/Sdk' if WIN else ('Library/Android/sdk' if sys.platform == 'darwin' else 'Android/Sdk'))
    platform = sdk / 'platforms' / 'android-35' / 'android.jar'
    bt = sdk / 'build-tools' / '35.0.0'
    if not platform.is_file() or not bt.is_dir():
        raise SystemExit(f'Install Android SDK Platform 35 and Build-Tools 35.0.0 in Android Studio SDK Manager. SDK searched: {sdk}')
    java_home = os.environ.get('JAVA_HOME')
    jdk = pathlib.Path(java_home) / 'bin' if java_home else None
    def java_tool(name):
        if jdk:
            return tool(jdk, name)
        found = shutil.which(name)
        if found:
            return found
        raise SystemExit(f'{name} missing. Install JDK 17 or 21 and set JAVA_HOME.')
    javac, keytool = java_tool('javac'), java_tool('keytool')
    if jdk:
        os.environ['PATH'] = str(jdk) + os.pathsep + os.environ.get('PATH','')
    aapt2, d8, zipalign, apksigner = [tool(bt, n) for n in ('aapt2','d8','zipalign','apksigner')]
    fetch_fonts()
    OUT.mkdir(exist_ok=True)
    key = pathlib.Path.home() / '.android' / 'pocket-notes-debug.keystore'
    key.parent.mkdir(parents=True, exist_ok=True)
    if not key.exists():
        run(keytool,'-genkeypair','-keystore',key,'-storepass','android','-keypass','android','-alias','pocketnotes','-dname','CN=Pocket Notes Debug,O=Local Development,C=US','-keyalg','RSA','-keysize','2048','-validity','10000','-storetype','PKCS12')
    with tempfile.TemporaryDirectory(prefix='pocketnotes-') as temp:
        w = pathlib.Path(temp)
        for name in ('generated','classes','dex'):
            (w/name).mkdir()
        manifest = w/'AndroidManifest.xml'
        manifest.write_text((SRC/'AndroidManifest.xml').read_text(encoding='utf-8').replace('<manifest ', '<manifest package="com.pocketnotes.widget" ',1), encoding='utf-8')
        run(aapt2,'compile','--dir',SRC/'res','-o',w/'res.zip')
        run(aapt2,'link','-I',platform,'--manifest',manifest,'--java',w/'generated','-A',SRC/'assets','--min-sdk-version','26','--target-sdk-version','34','--version-code','11','--version-name','1.10','-o',w/'unsigned.apk',w/'res.zip')
        sources = sorted((SRC/'java').rglob('*.java')) + sorted((w/'generated').rglob('*.java'))
        run(javac,'-encoding','UTF-8','--release','8','-classpath',platform,'-d',w/'classes',*sources)
        with zipfile.ZipFile(w/'classes.jar','w',zipfile.ZIP_DEFLATED) as jar:
            for p in (w/'classes').rglob('*.class'):
                jar.write(p,p.relative_to(w/'classes').as_posix())
        run(d8,'--lib',platform,'--min-api','26','--output',w/'dex',w/'classes.jar')
        with zipfile.ZipFile(w/'unsigned.apk','a',zipfile.ZIP_DEFLATED) as apk:
            for p in (w/'dex').glob('*.dex'):
                apk.write(p,p.name)
        run(zipalign,'-f','4',w/'unsigned.apk',w/'aligned.apk')
        target=OUT/'PocketNotes.apk'
        run(apksigner,'sign','--ks',key,'--ks-key-alias','pocketnotes','--ks-pass','pass:android','--key-pass','pass:android','--out',target,w/'aligned.apk')
        run(apksigner,'verify','--verbose',target)
        print(f'\nAPK: {target}\nSize: {target.stat().st_size:,} bytes\nKeep {key} to sign future builds with the same key.')

if __name__ == '__main__':
    main()
