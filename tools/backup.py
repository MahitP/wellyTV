#!/usr/bin/env python3
"""Locked backups of what Welly knows about each person, kept on this computer (docs/superpowers/specs/2026-12-15-welly-brain-design.md).

    python3 tools/backup.py [IP]                 # collects every locked backup from the TV (keeps the newest three)
    python3 tools/backup.py [IP] --restore [FILE] # sends the newest ones (or FILE) to a TV, to put back there
    python3 tools/backup.py --self-test

Each person turns theirs on at the TV (Settings > Welly > Locked Backup) and writes down the recovery code it shows once. The TV
locks the file; this computer never sees the code and can't read what's inside. Copies are in ~/.welly/backups/<id>/, where the
id doesn't say whose it is. When someone clears Welly's memory or turns the backup off, their copies are deleted here the next
time this runs. To put one back: --restore, then Settings > Welly > Restore a Backup on the TV, within a day.

Once a day by itself, if you want it (it does nothing while the TV is off), a line for `crontab -e`:
    0 20 * * * cd <this folder> && python3 tools/backup.py <IP>
"""
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import photos  # noqa: E402  (adb and the TV's inbox)

HOME = os.path.expanduser('~/.welly/backups')
URI = 'content://dev.mahit.tv.photos/'
KEEP = 3
ID = re.compile(r'[0-9a-f]{16}')


def rows(text):
    """`content query`'s lines → [(id, state)]."""
    return re.findall(r'\bid=([0-9a-f]{16}), state=(ready|gone)\b', text)


def locked(data):
    return len(data) > 48 and data[:4] == b'WLB1'


def keep(home, name, data, now=None):
    """Saves one, whole or not at all, and only the newest three stay."""
    folder = os.path.join(home, name)
    os.makedirs(folder, mode=0o700, exist_ok=True)
    path = os.path.join(folder, time.strftime('%Y-%m-%d', time.localtime(now)) + '.welly')
    with tempfile.NamedTemporaryFile(dir=folder, delete=False) as f:   # only you can read it (0600)
        f.write(data)
    os.replace(f.name, path)
    for old in copies(folder)[KEEP:]:
        os.unlink(old)
    return path


def copies(folder):
    """One backup's files, the newest first."""
    if not os.path.isdir(folder):
        return []
    return [os.path.join(folder, f) for f in sorted(os.listdir(folder), reverse=True) if re.fullmatch(r'\d{4}-\d\d-\d\d\.welly', f)]


def drop(home, name):
    folder = os.path.join(home, name)
    if ID.fullmatch(name) and os.path.isdir(folder):
        shutil.rmtree(folder)
        return True
    return False


def collect(home):
    r = photos.adb('shell', 'content', 'query', '--uri', URI + 'backups')
    if r.returncode != 0 or 'Exception' in r.stdout + r.stderr or 'Could not find' in r.stdout + r.stderr:
        print('The TV did not list its backups: is a new enough Welly on it?')
        return 1
    found, bad = rows(r.stdout), 0
    for name, state in found:
        if state == 'gone':
            if drop(home, name):
                print('One was turned off or cleared on the TV: its copies are deleted here.')
            continue
        data = subprocess.run(['adb', *photos.SERIAL, 'exec-out', 'content', 'read', '--uri', f'{URI}backup~{name}'],
                              capture_output=True).stdout
        if locked(data):
            print('Kept ' + keep(home, name, data))
        else:
            bad += 1
            print('One did not come through; the copies from before stay.')
    if not any(s == 'ready' for _, s in found):
        print('No locked backup is on. Each person turns theirs on at the TV: Settings > Welly > Locked Backup.')
    return 1 if bad else 0


def restore(home, files):
    if not files:
        names = sorted(os.listdir(home)) if os.path.isdir(home) else []
        files = [c[0] for c in (copies(os.path.join(home, n)) for n in names if ID.fullmatch(n)) if c]
    if not files:
        print('No backups here yet.')
        return 1
    for i, path in enumerate(files):
        with open(path, 'rb') as f:
            if not locked(f.read(64)):
                print(f'{path} is not a locked backup.')
                return 1
        error = photos.send(path, f'backup~{i}', False)
        if error:
            print('Could not send it: ' + error)
            return 1
    print(f'{len(files)} sent. On the TV: Settings > Welly > Restore a Backup, with the recovery code, within a day.')
    return 0


def main(args):
    if '--help' in args or '-h' in args:
        print(__doc__.strip())
        return 0
    back = '--restore' in args
    args = [a for a in args if a != '--restore']
    if not photos.connect(args):
        return 1
    if photos.way_in() is None:
        return 1
    if args and not (back and len(args) == 1 and os.path.isfile(args[0])):
        print(__doc__.strip())
        return 2
    return restore(HOME, args) if back else collect(HOME)


def self_test():
    assert rows('Row: 0 id=0123456789abcdef, state=ready\nRow: 1 id=ffffffffffffffff, state=gone\nNo result found.') == [
        ('0123456789abcdef', 'ready'), ('ffffffffffffffff', 'gone')]
    assert not locked(b'{"told": []}' * 9) and locked(b'WLB1' + bytes(60))
    with tempfile.TemporaryDirectory() as home:
        name = '0123456789abcdef'
        for day in range(5):
            keep(home, name, b'WLB1' + bytes([day] * 60), 1_800_000_000 + day * 86400)
        kept = copies(os.path.join(home, name))
        assert len(kept) == 3 and open(kept[0], 'rb').read()[4] == 4 and open(kept[2], 'rb').read()[4] == 2
        assert os.stat(kept[0]).st_mode & 0o77 == 0
        assert not drop(home, '..') and not drop(home, 'f' * 16) and drop(home, name) and not os.path.exists(os.path.join(home, name))
    print('backup.py: ok')
    return 0


if __name__ == '__main__':
    sys.exit(self_test() if '--self-test' in sys.argv else main(sys.argv[1:]))
