# Based on jabe1122/HyperOS4-ESTKme-eSIM-LPA, Copyright 2026 jabe1122, Apache-2.0.
# Modified by Lucas04-nhr, 2026. Changes licensed under GPL-3.0-or-later.

from pathlib import Path
import argparse
import hashlib
import json
import os
import re
import shutil
import zipfile

BASE = Path(__file__).resolve().parent
parser = argparse.ArgumentParser(description='Build Xiaomi HyperOS 4 removable eSIM module')
parser.add_argument('--output-dir', type=Path, default=BASE.parents[1] / 'outputs')
parser.add_argument('--debug', action='store_true',
                    help='package the debug APKs (assembleDebug) instead of the R8 release APKs (assembleRelease)')
ARGS = parser.parse_args()
OUT = ARGS.output_dir.resolve()
MOD = BASE / 'module'
MODULE_SRC = BASE / 'module_src'
BUILD_TYPE = 'debug' if ARGS.debug else 'release'
COMPAT_APK = BASE / f'probe/app/build/outputs/apk/{BUILD_TYPE}/app-arm64-v8a-{BUILD_TYPE}.apk'
if not COMPAT_APK.is_file():
    # The module ships the arm64-v8a APK of the ABI split.
    # An unsigned release build is named *-release-unsigned.apk: release needs the signing key.
    parser.error(f'{COMPAT_APK} not found. Run "gradle -p probe assemble{BUILD_TYPE.capitalize()}" first'
                 + ('' if ARGS.debug else ' with the signing key configured') + '.')

# The Xiaomi LPA is proprietary and not in the repository: CI downloads it, see README.md.
# Its file name is its SHA-256.
lpa_files = [p for p in (BASE / 'prebuilt').glob('*.apk') if re.fullmatch('[0-9a-f]{64}', p.stem)]
if len(lpa_files) != 1:
    parser.error(f'Expected one prebuilt/<SHA-256>.apk, found {len(lpa_files)}. See "Building" in README.md.')
PREBUILT_LPA = lpa_files[0]
if hashlib.sha256(PREBUILT_LPA.read_bytes()).hexdigest() != PREBUILT_LPA.stem:
    parser.error('The SHA-256 of the Xiaomi LPA does not match its file name.')

metadata = json.loads((COMPAT_APK.parent / 'output-metadata.json').read_text())
arm64 = next(item for item in metadata['elements']
             if any(f['value'] == 'arm64-v8a' for f in item['filters']))
VERSION_NAME = arm64['versionName']
VERSION_CODE = int(arm64['versionCode'])
if os.environ.get('BUILD_VERSION_CODE') and VERSION_CODE != int(os.environ['BUILD_VERSION_CODE']):
    parser.error('APK version code does not match BUILD_VERSION_CODE')

OUT.mkdir(parents=True, exist_ok=True)
if MOD.exists():
    shutil.rmtree(MOD)
MOD.mkdir(parents=True, exist_ok=True)


def copy_module_source() -> None:
    """Copies module_src, the module's own files, with the version filled in."""
    for source in sorted(MODULE_SRC.rglob('*')):
        if not source.is_file() or source.name == '.DS_Store':
            continue
        content = source.read_text(encoding='utf-8')
        content = content.replace('@VERSION_NAME@', VERSION_NAME)
        content = content.replace('@VERSION_CODE@', str(VERSION_CODE))
        target = MOD / source.relative_to(MODULE_SRC)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(content.replace('\r\n', '\n'), encoding='utf-8', newline='\n')


copy_module_source()

# Root managers look for updates here. The address is that of the repository that runs the CI
# build (the fork or upstream); a local build has no update address.
repository = os.environ.get('GITHUB_REPOSITORY')
if repository:
    with (MOD / 'module.prop').open('a', encoding='utf-8', newline='\n') as prop:
        prop.write(f'updateJson=https://github.com/{repository}/releases/latest/download/update.json\n')

lpa_target = MOD / 'system/product/priv-app/MIUIEsimLPA/MIUIEsimLPA.apk'
lpa_target.parent.mkdir(parents=True, exist_ok=True)
shutil.copy2(PREBUILT_LPA, lpa_target)
shutil.copy2(COMPAT_APK, MOD / 'compat.apk')
for name in ('LICENSE', 'LICENSE-APACHE', 'NOTICE'):
    shutil.copy2(BASE / name, MOD / name)

HOOK_PACKAGE = BASE / 'probe/app/src/main/java/io/github/local/esimh4probe'
XPOSED_META = BASE / 'probe/app/src/main/resources/META-INF/xposed'
HOOK_ENTRY = 'CompatModule'
# String, text block and character literals are matched too, so that "//" inside them is kept
JAVA_TOKEN = re.compile(r'''"""(?:\\.|[^\\])*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|//[^\n]*|/\*.*?\*/''', re.S)


def java_code(source: Path) -> str:
    """A Java file without comments, blank lines and indentation."""
    code = JAVA_TOKEN.sub(lambda m: ' ' if m[0].startswith('/') else m[0], source.read_text(encoding='utf-8'))
    return '\n'.join(line.strip() for line in code.splitlines() if line.strip())


def hook_sources() -> dict[str, str]:
    """The code of the LSPosed entry point and of every class of the app that it uses."""
    available = {p.stem: p for p in HOOK_PACKAGE.iterdir() if p.suffix in ('.java', '.kt')}
    found: dict[str, str] = {}
    pending = [HOOK_ENTRY]
    while pending:
        name = pending.pop()
        if name in found:
            continue
        found[name] = java_code(available[name])
        if 'io.github.local.esimh4ui' in found[name]:
            raise SystemExit(f'{name} is used by the hooks and must not use probe/ui: reboot.sha256 does not cover it.')
        pending += sorted(set(re.findall(r'\w+', found[name])) & available.keys())
    return found


def reboot_fingerprint() -> str:
    """SHA-256 of all that only a reboot loads: the hooks, the mounted files and post-fs-data.sh.

    customize.sh compares it with that of the running module. If they are equal, the update needs
    no reboot."""
    parts = {f'hook/{name}': code.encode() for name, code in hook_sources().items()}
    parts |= {f'xposed/{p.name}': p.read_bytes() for p in XPOSED_META.iterdir() if p.is_file()}
    parts |= {p.relative_to(MOD).as_posix(): p.read_bytes() for p in (MOD / 'system').rglob('*') if p.is_file()}
    parts['post-fs-data.sh'] = (MOD / 'post-fs-data.sh').read_bytes()
    lines = ''.join(f'{hashlib.sha256(data).hexdigest()}  {name}\n' for name, data in sorted(parts.items()))
    return hashlib.sha256(lines.encode()).hexdigest()


(MOD / 'reboot.sha256').write_text(reboot_fingerprint() + '\n', encoding='utf-8', newline='\n')

zip_path = OUT / f'XiaomiEsimLPA-HyperOS4-v{VERSION_NAME}.zip'
with zipfile.ZipFile(zip_path, 'w', zipfile.ZIP_DEFLATED) as zf:
    for p in sorted(MOD.rglob('*')):
        if p.is_file():
            zf.write(p, p.relative_to(MOD).as_posix())

print(zip_path)
