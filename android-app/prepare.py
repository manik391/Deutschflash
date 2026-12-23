# Builds android-app/www from the website files and patches the generated Android project. Offline build: videos included.
import os, re, shutil, sys, glob
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)

def rd(p): return open(p, encoding='utf-8').read()
def wr(p, s): open(p, 'w', encoding='utf-8').write(s)
def sub(p, old, new):
    s = rd(p); assert old in s, (p, old); wr(p, s.replace(old, new, 1))

def www():
    w = os.path.join(HERE, 'www'); shutil.rmtree(w, ignore_errors=True)
    # the whole reader, videos included, goes into the APK so it works offline
    shutil.copytree(os.path.join(ROOT, 'netzwerk'), os.path.join(w, 'netzwerk'))
    shutil.copy(os.path.join(HERE, 'node_modules/@capacitor/core/dist/capacitor.js'), os.path.join(w, 'capacitor.js'))
    shutil.copy(os.path.join(ROOT, 'index.html'), os.path.join(w, 'index.html'))
    sub(os.path.join(w, 'index.html'), '<head>', '<head>\n<script src="capacitor.js"></script>')

def android():
    main = os.path.join(HERE, 'android/app/src/main')
    pkg = os.path.join(main, 'java/com/manik/deutschflash')
    for f in glob.glob(os.path.join(HERE, 'java', '*.java')): shutil.copy(f, pkg)
    shutil.copytree(os.path.join(HERE, 'res'), os.path.join(main, 'res'), dirs_exist_ok=True)
    for f in glob.glob(os.path.join(main, 'res/drawable*/splash.png')): os.remove(f)
    for f in glob.glob(os.path.join(main, 'res/mipmap-anydpi-v26/*.xml')): os.remove(f)
    m = os.path.join(main, 'AndroidManifest.xml')
    sub(m, '</application>',
        '    <receiver android:name=".ReminderReceiver" android:exported="false"/>\n'
        '        <receiver android:name=".BootReceiver" android:exported="false">\n'
        '            <intent-filter><action android:name="android.intent.action.BOOT_COMPLETED"/></intent-filter>\n'
        '        </receiver>\n    </application>')
    sub(m, '<application', '<queries><intent><action android:name="android.intent.action.TTS_SERVICE"/></intent></queries>\n'
        '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n'
        '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n\n    <application')
    g = os.path.join(HERE, 'android/app/build.gradle')
    run = os.environ.get('GITHUB_RUN_NUMBER', '1')
    wr(g, re.sub(r'versionCode \d+', 'versionCode ' + run, rd(g)))
    sub(g, 'versionName "1.0"', 'versionName "1.' + run + '"')
    # sign with the kept key explicitly, so every build has the same signature
    wr(g, rd(g) + """
android {
    signingConfigs {
        debug {
            storeFile file(System.getenv('HOME') + '/df-debug.keystore')
            storePassword 'android'
            keyAlias 'androiddebugkey'
            keyPassword 'android'
        }
    }
}
""")

{'www': www, 'android': android}[sys.argv[1]]()
