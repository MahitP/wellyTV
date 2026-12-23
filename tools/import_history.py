#!/usr/bin/env python3
"""Your Netflix or YouTube history as a taste profile on the TV (couch-tv #16). Welly reads it for its picks, and titles
you've already watched are never suggested as new.

    python3 tools/import_history.py [IP] NetflixViewingHistory.csv [--profile me]
    python3 tools/import_history.py [IP] watch-history.json [--profile me]     # Google Takeout, YouTube, JSON format
    python3 tools/import_history.py [IP] --clear [--profile me]
    python3 tools/import_history.py --self-test

Netflix: Account > Profile > Viewing activity > Download all. YouTube: takeout.google.com, YouTube, history, JSON.
Every film and show goes to the TV with how often, the first and the last day; of YouTube only the channels, never links.
It stays in the app's private files, per profile (the ids in config.properties' `profiles=`), one file per service.
Sending it again adds what's new, nothing twice. To know films of the same name apart, this Mac first asks TMDB for each
title's number with config.properties' `tmdb_key` (one title at a time, never who watched it or when; `--no-tmdb` skips it);
what isn't certain is kept by its name and listed. Nothing is sent anywhere else.
"""
import calendar
import concurrent.futures
import csv
import datetime
import json
import os
import re
import ssl
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import photos  # noqa: E402  (adb and the TV's inbox)
import send_key  # noqa: E402  (config.properties' values)

MAX_BYTES = 2 * 1024 * 1024   # History.MAX_BYTES
KEEP = 60
EPISODIC = re.compile(r'\b(season|series|episode|chapter|part|volume|book|limited series|collection)\b', re.I)


def clean(text, cut=80):
    text = re.sub(r'[\x00-\x1f\x7f]', '', text or '').strip()
    return text[:cut]


def parse_dates(texts, now=None):
    """Netflix writes dates the account's way (1/2/26, 02/01/2026, 2.1.26, 2026-01-02): → noon UTC in seconds, 0 where it
    can't be read. Day or month first: whichever every date allows, else whichever keeps the file newest first."""
    now = now or time.time()
    parts = [[int(n) for n in re.findall(r'\d+', t or '')] for t in texts]

    def seconds(p, order):
        if len(p) != 3:
            return 0
        y, m, d = p if p[0] > 31 else (p[2], p[0], p[1]) if order == 'mdy' else (p[2], p[1], p[0])
        try:
            at = calendar.timegm(datetime.date(y + 2000 if y < 100 else y, m, d).timetuple()) + 43200
        except ValueError:
            return 0
        return at if at < now + 2 * 86400 else 0

    def wrong(order):
        got = [seconds(p, order) for p in parts]
        known = [g for g in got if g]
        return len(got) - len(known), sum(b > a for a, b in zip(known, known[1:]))

    dotted = any('.' in (t or '') for t in texts)
    order = min(('dmy', 'mdy') if dotted else ('mdy', 'dmy'), key=wrong)
    return [seconds(p, order) for p in parts]


def seen(entry, at):
    """One more watch of it, on this day (0: not known)."""
    entry['count'] += 1
    if at:
        entry['first'] = min(entry.get('first', at), at)
        entry['last'] = max(entry.get('last', at), at)


def netflix(rows):
    """Netflix's CSV rows (Title, Date; newest first) → every show (by episodes watched) and film (newest first)."""
    shows, films = {}, {}
    rows = list(rows)
    for row, at in zip(rows, parse_dates([r.get('Date') for r in rows])):
        title = clean(row.get('Title', ''), 200)
        if not title:
            continue
        parts = title.split(': ')
        show = len(parts) >= 3 or (len(parts) == 2 and EPISODIC.search(parts[1]))
        name = clean(parts[0] if show else title)
        seen((shows if show else films).setdefault(name, {'title': name, 'count': 0}), at)
    return {'source': 'netflix', 'shows': sorted(shows.values(), key=lambda s: -s['count']),   # stable: ties keep the newest first
            'movies': list(films.values()), 'channels': []}


def plain(title):
    return ' '.join(re.findall(r'\w+', title.lower().replace('’', "'")))


def exact(kind, title, found):
    """The one TMDB result whose name is this title, else 0: two films called Dune are never guessed between."""
    a, b = ('name', 'original_name') if kind == 'tv' else ('title', 'original_title')
    same = {r['id'] for r in found if isinstance(r, dict) and r.get('id') and plain(title) in (plain(r.get(a) or ''), plain(r.get(b) or ''))}
    return same.pop() if len(same) == 1 else 0


def tmdb(key):
    """search(kind, title) → TMDB's results. Only the title goes, one at a time: not who watched it, nor when."""
    bearer = key.count('.') == 2
    context = ssl.create_default_context()
    if not context.cert_store_stats()['x509_ca'] and os.path.isfile('/etc/ssl/cert.pem'):
        context.load_verify_locations('/etc/ssl/cert.pem')   # python.org's Python on macOS has no root certificates of its own

    def search(kind, title):
        q = {'query': title, 'include_adult': 'false'}
        if not bearer:
            q['api_key'] = key
        r = urllib.request.Request(f'https://api.tmdb.org/3/search/{kind}?' + urllib.parse.urlencode(q),
                                   headers={'Authorization': 'Bearer ' + key} if bearer else {})
        for again in (1, 3, 0):
            try:
                with urllib.request.urlopen(r, timeout=15, context=context) as f:
                    return json.load(f).get('results') or []
            except urllib.error.HTTPError as e:
                if e.code != 429 or not again:
                    raise OSError(f'TMDB answered {e.code}') from None   # never the address: the key is in it
                time.sleep(again)
    return search


def match(taste, search):
    """Adds each title's TMDB number where it's certain. A film no one knows whose first half is a show was one of its
    episodes ("Squid Game: Red Light, Green Light"). → the titles kept by name only."""
    def look(job):
        kind, entry = job
        found = exact(kind, entry['title'], search(kind, entry['title']))
        if found or kind == 'tv' or ': ' not in entry['title']:
            return found, None
        show = clean(entry['title'].split(': ')[0])
        found = exact('tv', show, search('tv', show))
        return found, show if found else None

    jobs = [('tv', s) for s in taste['shows']] + [('movie', m) for m in taste['movies']]
    with concurrent.futures.ThreadPoolExecutor(8) as pool:
        answers = list(pool.map(look, jobs))
    shows, moved, unsure = {s['title']: s for s in taste['shows']}, [], []
    for (kind, entry), (found, show) in zip(jobs, answers):
        if show:
            moved.append(entry)
            to = shows.setdefault(show, {'title': show, 'count': 0})
            for at in {entry.get('first', 0), entry.get('last', 0)}:
                seen(to, at)
            to['id'], to['count'] = found, to['count'] + entry['count'] - len({entry.get('first', 0), entry.get('last', 0)})
        elif found:
            entry['id'] = found
        else:
            unsure.append(entry['title'])
    taste['shows'] = sorted(shows.values(), key=lambda s: -s['count'])
    taste['movies'] = [m for m in taste['movies'] if not any(m is x for x in moved)]
    return unsure


def youtube(items):
    """Takeout's watch-history.json → the channels watched most (ads and removed videos left out)."""
    channels = {}
    for it in items if isinstance(items, list) else []:
        if not isinstance(it, dict) or any(d.get('name') == 'From Google Ads' for d in it.get('details', []) or []):
            continue
        subs = it.get('subtitles') or []
        name = clean(subs[0].get('name', '')) if subs and isinstance(subs[0], dict) else ''
        if name:
            channels[name] = channels.get(name, 0) + 1
    ranked = sorted(channels.items(), key=lambda kv: -kv[1])
    return {'source': 'youtube', 'shows': [], 'movies': [],
            'channels': [{'title': t, 'count': n} for t, n in ranked[:KEEP]]}


def read(path):
    if path.lower().endswith('.json'):
        with open(path, encoding='utf-8') as f:
            return youtube(json.load(f))
    with open(path, encoding='utf-8-sig', newline='') as f:
        return netflix(csv.DictReader(f))


def main(args):
    profile = 'me'
    if '--profile' in args:
        i = args.index('--profile')
        profile = args[i + 1] if i + 1 < len(args) else ''
        del args[i:i + 2]
    if not re.fullmatch(r'[A-Za-z0-9_-]{1,40}', profile):
        print('--profile takes a profile id from config.properties (letters, digits, _ and -).')
        return 2
    clear, ask = '--clear' in args, '--no-tmdb' not in args
    args[:] = [a for a in args if a not in ('--clear', '--no-tmdb')]
    if not photos.connect(args):
        return 1
    if clear:
        taste, name = {}, f'history~{profile}~clear'
    else:
        if len(args) != 1 or not os.path.isfile(args[0]):
            print(__doc__)
            return 2
        taste = read(args[0])
        print(f"Read {len(taste['shows'])} shows, {len(taste['movies'])} films and {len(taste['channels'])} channels.")
        if not any(taste[k] for k in ('shows', 'movies', 'channels')):
            print('Nothing to send: is this Netflix\'s viewing history CSV or YouTube\'s watch-history.json?')
            return 1
        name = f"history~{profile}~{taste.pop('source')}.json"
        key = send_key.prop('tmdb_key') if ask else ''
        if key and (taste['shows'] or taste['movies']):
            print('Looking each title up on TMDB (one at a time, not who watched it or when)…')
            try:
                unsure = match(taste, tmdb(key))
                if unsure:
                    print(f'{len(unsure)} kept by name only, not certain which title they are: ' + '; '.join(unsure[:40])
                          + (' …' if len(unsure) > 40 else ''))
            except OSError as e:
                print(f'TMDB did not answer ({e}): the titles are kept by name.')
    body = json.dumps(taste, ensure_ascii=False).encode('utf-8')
    while len(body) > MAX_BYTES:   # trim the long tails until it fits
        for k in ('movies', 'shows', 'channels'):
            if taste.get(k):
                taste[k].pop()
        body = json.dumps(taste, ensure_ascii=False).encode('utf-8')
    direct = photos.way_in()
    if direct is None:
        return 1
    with tempfile.NamedTemporaryFile(suffix='.json', delete=False) as f:
        f.write(body)
    try:
        error = photos.send(f.name, name, direct)
    finally:
        os.unlink(f.name)
    if error:
        print('Could not send it: ' + error)
        return 1
    print('Cleared.' if clear else f"Sent to profile '{profile}': nothing in it is suggested as new.")
    return 0


def self_test():
    rows = [{'Title': 'Stranger Things: Stranger Things 4: Chapter One', 'Date': '1/2/26'},
            {'Title': 'Stranger Things: Stranger Things 3: Chapter Eight', 'Date': '1/1/26'},
            {'Title': 'Dark: Season 1: Secrets', 'Date': '12/30/25'},
            {'Title': 'Glass Onion: A Knives Out Mystery', 'Date': '12/29/25'},
            {'Title': 'The Irishman', 'Date': '12/28/25'},
            {'Title': 'Wednesday: Season 1', 'Date': '12/27/25'},
            {'Title': 'The Irishman', 'Date': '12/20/25'},
            {'Title': '\x07', 'Date': ''}]
    n = netflix(rows)
    day = lambda y, m, d: calendar.timegm((y, m, d, 12, 0, 0))   # noqa: E731
    assert n['shows'][0] == {'title': 'Stranger Things', 'count': 2, 'first': day(2026, 1, 1), 'last': day(2026, 1, 2)}, n
    assert [s['title'] for s in n['shows']] == ['Stranger Things', 'Dark', 'Wednesday'], n
    assert [m['title'] for m in n['movies']] == ['Glass Onion: A Knives Out Mystery', 'The Irishman'], n
    assert n['movies'][1]['first'] == day(2025, 12, 20) and n['movies'][1]['last'] == day(2025, 12, 28), n
    assert len(netflix({'Title': f'Film {i}', 'Date': ''} for i in range(5000))['movies']) == 5000, 'all of them, not the top 60'
    now = day(2026, 6, 1)
    assert parse_dates(['3/2/26', '1/2/26'], now) == [day(2026, 3, 2), day(2026, 1, 2)], 'month first'
    assert parse_dates(['13/02/2026', '01/02/2026'], now) == [day(2026, 2, 13), day(2026, 2, 1)], 'day first: there is no month 13'
    assert parse_dates(['1/3/26', '12/2/26', '11/2/26'], now) == [day(2026, 3, 1), day(2026, 2, 12), day(2026, 2, 11)], 'day first: newest first'
    assert parse_dates(['2.1.26', '2026-01-01', 'x', None], now) == [day(2026, 1, 2), day(2026, 1, 1), 0, 0], 'dots, ISO, none'
    known = {('movie', 'Dune'): [{'id': 1, 'title': 'Dune'}, {'id': 2, 'title': 'Dune'}], ('movie', 'Heat'): [{'id': 949, 'title': 'Heat'}, {'id': 3, 'title': 'Heat 2'}],
             ('tv', 'Squid Game'): [{'id': 93405, 'name': 'Squid Game'}], ('tv', 'Dark'): [{'id': 70523, 'name': 'Dark'}]}
    t = netflix([{'Title': 'Squid Game: Red Light, Green Light', 'Date': '3/3/26'}, {'Title': 'Dune', 'Date': '3/2/26'}, {'Title': 'Heat', 'Date': '3/1/26'},
                 {'Title': 'Dark: Season 1: Secrets', 'Date': '2/1/26'}, {'Title': 'Squid Game: Hell', 'Date': '1/3/26'}])
    unsure = match(t, lambda kind, title: known.get((kind, title), []))
    assert unsure == ['Dune'] and [m.get('id') for m in t['movies']] == [None, 949], (unsure, t)
    assert t['shows'][0] == {'title': 'Squid Game', 'count': 2, 'first': day(2026, 1, 3), 'last': day(2026, 3, 3), 'id': 93405} and t['shows'][1]['id'] == 70523, t
    y = youtube([{'title': 'Watched a', 'subtitles': [{'name': 'Veritasium'}]},
                 {'title': 'Watched b', 'subtitles': [{'name': 'Veritasium'}]},
                 {'title': 'Watched c', 'subtitles': [{'name': 'Ad Co'}], 'details': [{'name': 'From Google Ads'}]},
                 {'title': 'Watched a video that has been removed'},
                 {'title': 'Watched d', 'subtitles': [{'name': 'Kurzgesagt'}]}])
    assert y['channels'] == [{'title': 'Veritasium', 'count': 2}, {'title': 'Kurzgesagt', 'count': 1}], y
    assert youtube({'not': 'a list'})['channels'] == []
    print('import_history.py: self-test passed')


if __name__ == '__main__':
    if sys.argv[1:] == ['--self-test']:
        self_test()
    else:
        sys.exit(main(sys.argv[1:]))
