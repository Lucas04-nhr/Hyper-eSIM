# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

from pathlib import Path
import argparse
import hashlib
import json
import re
import shutil
import xml.etree.ElementTree as ET
import zipfile

parser = argparse.ArgumentParser(description='Check the built module and copy the release files')
parser.add_argument('--debug', action='store_true',
                    help='use the debug APKs; pass it when build_module.py was run with --debug')
build_type = 'debug' if parser.parse_args().debug else 'release'

base = Path(__file__).resolve().parent
out = base.parents[1] / 'outputs'
# Gradle splits each APK by ABI; the module ships the arm64-v8a one
abis = ('universal', 'arm64-v8a', 'armeabi-v7a')
apk_path = lambda module, abi: base / f'probe/{module}/build/outputs/apk/{build_type}/{module}-{abi}-{build_type}.apk'
apk = apk_path('app', 'arm64-v8a')
metadata = json.loads((apk.parent / 'output-metadata.json').read_text())
arm64 = next(item for item in metadata['elements']
             if any(f['value'] == 'arm64-v8a' for f in item['filters']))
version_name = arm64['versionName']
version_code = int(arm64['versionCode'])
module = out / f'XiaomiEsimLPA-HyperOS4-v{version_name}.zip'
# build_module.py made sure that there is exactly one and that its name is its SHA-256
original_sha = next(p.stem for p in (base / 'prebuilt').glob('*.apk') if len(p.stem) == 64)
sha = lambda data: hashlib.sha256(data).hexdigest()

with zipfile.ZipFile(module) as z:
    assert z.testzip() is None
    assert z.read('config') == b'MODE=off\n'
    assert 'system.prop' not in z.namelist()
    assert 'lpa.apk' not in z.namelist()
    mod_prop = z.read('module.prop')
    assert b'author=Lucas04-nhr\n' in mod_prop
    assert f'version=v{version_name}\n'.encode() in mod_prop
    assert f'versionCode={version_code}\n'.encode() in mod_prop
    assert re.fullmatch(rb'[0-9a-f]{64}\n', z.read('reboot.sha256'))
    assert z.read('compat.apk') == apk.read_bytes()
    assert {'LICENSE', 'LICENSE-APACHE', 'NOTICE'} <= set(z.namelist())
    assert sha(z.read('system/product/priv-app/MIUIEsimLPA/MIUIEsimLPA.apk')) == original_sha
    for name in z.namelist():
        if name.endswith('.xml'):
            ET.fromstring(z.read(name))
        if name.endswith('.sh'):
            assert b'\r' not in z.read(name)

with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    scope = z.read('META-INF/xposed/scope.list').decode().splitlines()
    assert sorted(scope) == ['com.android.phone', 'com.miui.euicc']

release_apks = []
for abi in abis:
    release_apk = out / f'Xiaomi-eSIM-Compat-v{version_name}-{abi}.apk'
    shutil.copy2(apk_path('app', abi), release_apk)
    release_apks.append(release_apk)

readme_out = out / 'README.md'
shutil.copy2(base / 'README.md', readme_out)

source = out / f'XiaomiEsimLPA-HyperOS4-source-v{version_name}.zip'
with zipfile.ZipFile(source, 'w', zipfile.ZIP_DEFLATED) as z:
    z.write(base / 'build_module.py', 'build_module.py')
    z.write(base / 'finalize_release.py', 'finalize_release.py')
    z.write(base / 'README.md', 'README.md')
    for name in ('LICENSE', 'LICENSE-APACHE', 'NOTICE'):
        z.write(base / name, name)
    for root, prefix in [(base / 'probe', 'probe'), (base / 'module_src', 'module_src')]:
        for p in sorted(root.rglob('*')):
            rel = p.relative_to(root)
            if not p.is_file() or any(s in {'build', '.gradle', '.git', '.idea'} for s in rel.parts):
                continue
            # Never ship signing material or the proprietary Xiaomi LPA in the source archive
            if p.suffix in {'.jks', '.keystore', '.apk'} or p.name == 'local.properties':
                continue
            z.write(p, f'{prefix}/{rel.as_posix()}')

with zipfile.ZipFile(source) as z:
    assert z.testzip() is None
    assert not any(n.endswith('.apk') for n in z.namelist())
    assert z.read('README.md') == (base / 'README.md').read_bytes()
    assert 'module_src/common.sh' in z.namelist()

files = [
    *release_apks,
    module,
    source,
    readme_out,
]
(out / 'SHA256SUMS.txt').write_text(''.join(f'{sha(p.read_bytes())}  {p.name}\n' for p in files), encoding='utf-8')
print(f'Release v{version_name} ({version_code}) validation passed; source excludes build caches and signing keys.')
for p in files[:len(release_apks) + 2]:
    print(p.name, p.stat().st_size)
