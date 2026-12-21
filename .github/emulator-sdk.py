#!/usr/bin/env python3
"""Cache and install the checksum-verified, pinned Linux emulator archive."""
import argparse
from dataclasses import asdict, dataclass
import hashlib
from http.client import HTTPException
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import subprocess
import sys
import tempfile
from urllib.request import Request, urlopen
import xml.etree.ElementTree as ET
import zipfile

REPOSITORY = 'https://dl.google.com/android/repository/'


class ArchiveError(ValueError):
    pass


@dataclass(frozen=True)
class Package:
    revision: str
    url: str
    sha1: str
    size: int

    @property
    def key(self):
        return f'android-emulator-archive-v1-linux-x64-r{self.revision}-{self.sha1}'

    @property
    def build(self):
        return re.search(r'-(\d+)\.zip$', self.url).group(1)


# 37.3.10 renders API 36 GLES through SwiftShader (#1122). The catalog has since dropped 37.2.13,
# so its identity comes from the 2026-10-31 stable entry; validate_archive still checks every byte.
PINNED = Package('37.2.13', REPOSITORY + 'emulator-linux_x64-16740729.zip',
                 'f41f9e31eb5ca64926603c03265c50bbc0ff4172', 349658551)


def local_metadata(revision):
    common = 'http://schemas.android.com/repository/android/common/02'
    generic = 'http://schemas.android.com/repository/android/generic/02'
    xsi = 'http://www.w3.org/2001/XMLSchema-instance'
    ET.register_namespace('common', common)
    ET.register_namespace('xsi', xsi)
    root = ET.Element('{' + common + '}repository', {'xmlns:generic': generic})
    package = ET.SubElement(root, 'localPackage', {'path': 'emulator', 'obsolete': 'false'})
    ET.SubElement(package, 'type-details', {'{' + xsi + '}type': 'generic:genericDetailsType'})
    version = ET.SubElement(package, 'revision')
    for name, part in zip(('major', 'minor', 'micro'), revision.split('.')):
        ET.SubElement(version, name).text = part
    ET.SubElement(package, 'display-name').text = 'Android Emulator'
    return ET.tostring(root, encoding='unicode')


def validate_archive(path, package):
    digest = hashlib.sha1()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(block)
    if path.stat().st_size != package.size or digest.hexdigest() != package.sha1:
        raise ArchiveError(f'Emulator archive mismatch: expected {package.size} bytes/{package.sha1}, '
                           f'observed {path.stat().st_size} bytes/{digest.hexdigest()}')
    with zipfile.ZipFile(path) as archive:
        for entry in archive.infolist():
            parts = PurePosixPath(entry.filename).parts
            if (not parts or parts[0] != 'emulator' or '\\' in entry.filename or
                    '..' in parts or stat.S_ISLNK(entry.external_attr >> 16)):
                raise ArchiveError('Unsafe path in emulator archive: ' + entry.filename)
        try:
            props = archive.read('emulator/source.properties').decode('utf-8')
            binary = archive.getinfo('emulator/emulator')
        except KeyError as failure:
            raise ArchiveError('Incomplete emulator package') from failure
        revision = re.search(r'^Pkg\.Revision\s*=\s*([\d.]+)\s*$', props, re.M)
        if revision is None or revision.group(1) != package.revision or binary.file_size == 0:
            raise ArchiveError('Emulator package revision differs from the resolved cache key')


def download(url, destination, limit, fresh):
    headers = {'Cache-Control': 'no-cache'} if fresh else {}
    with urlopen(Request(url, headers=headers), timeout=60) as response, destination.open('wb') as stream:
        total = 0
        while block := response.read(1024 * 1024):
            total += len(block)
            if total > limit:
                raise ArchiveError('Emulator download exceeds its declared archive size')
            stream.write(block)


def ensure_archive(package, path, fetch=download):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        try:
            validate_archive(path, package)
            return {'cache_valid': True, 'download_attempts': 0}
        except (ArchiveError, OSError, zipfile.BadZipFile) as failure:
            print('Discarding invalid cached emulator archive: ' + str(failure), file=sys.stderr)
            path.unlink()
    partial = path.with_suffix('.partial')
    for attempt in (1, 2):
        try:
            fetch(package.url, partial, package.size, attempt == 2)
            validate_archive(partial, package)
            partial.replace(path)
            return {'cache_valid': False, 'download_attempts': attempt}
        except (ArchiveError, OSError, HTTPException, zipfile.BadZipFile) as failure:
            print(f'Emulator archive attempt {attempt}/2 failed: {failure}', file=sys.stderr)
            if attempt == 2:
                raise ArchiveError('No verified emulator archive after two download attempts') from failure
        finally:
            partial.unlink(missing_ok=True)


def installed_revision(sdk):
    manager = sdk / 'cmdline-tools/latest/bin/sdkmanager'
    listing = subprocess.check_output([str(manager), '--sdk_root=' + str(sdk), '--list_installed'],
                                      text=True, timeout=120)
    for line in listing.splitlines():
        columns = [column.strip() for column in line.split('|')]
        if len(columns) >= 2 and columns[0] == 'emulator':
            return columns[1]
    raise ArchiveError('sdkmanager did not recognize the installed emulator package')


def install_archive(package, path, sdk, check=installed_revision):
    validate_archive(path, package)
    sdk.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='.localica-emulator-', dir=sdk) as temporary:
        stage = Path(temporary)
        with zipfile.ZipFile(path) as archive:
            archive.extractall(stage)
            for entry in archive.infolist():
                extracted = stage / entry.filename
                executable = entry.external_attr >> 16 & 0o111
                extracted.chmod(0o755 if entry.is_dir() or executable else 0o644)
        # SDK archives omit the installed-package registration that sdkmanager writes.
        (stage / 'emulator/package.xml').write_text(local_metadata(package.revision))
        target = sdk / 'emulator'
        if target.is_symlink():
            target.unlink()
        elif target.exists():
            shutil.rmtree(target)
        shutil.move(str(stage / 'emulator'), target)
    revision = check(sdk)
    if revision != package.revision:
        raise ArchiveError('sdkmanager revision differs from the verified emulator archive')
    return revision


def outputs(values):
    if os.environ.get('GITHUB_OUTPUT'):
        with open(os.environ['GITHUB_OUTPUT'], 'a') as stream:
            for key, value in values.items():
                stream.write(f'{key}={value}\n')
    print(json.dumps(values, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['resolve', 'prepare'])
    args = parser.parse_args()
    root = Path(os.environ['RUNNER_TEMP']) / 'localica-emulator-sdk'
    root.mkdir(parents=True, exist_ok=True)
    state = root / 'state.json'
    if args.mode == 'resolve':
        package = PINNED
        path = root / 'archives' / f'emulator-{package.revision}-{package.sha1}.zip'
        state.write_text(json.dumps({'package': asdict(package), 'archive': str(path)}))
        outputs({'path': str(path), 'key': package.key, 'revision': package.revision, 'sha1': package.sha1,
                 'build': package.build})
    else:
        saved = json.loads(state.read_text())
        package = Package(**saved['package'])
        path = Path(saved['archive'])
        receipt = ensure_archive(package, path)
        receipt.update(revision=install_archive(package, path, Path(os.environ['ANDROID_HOME'])),
                       archive_sha1=package.sha1, archive_size=package.size, url=package.url)
        (root / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
        outputs(receipt)
        if os.environ.get('GITHUB_STEP_SUMMARY'):
            with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as stream:
                stream.write(f'Verified Android Emulator {package.revision}; archive SHA1 `{package.sha1}`; '
                             f'cache valid: {receipt["cache_valid"]}; downloads: {receipt["download_attempts"]}.\n')


if __name__ == '__main__':
    main()
