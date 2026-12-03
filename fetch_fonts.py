#!/usr/bin/env python3
"""Fetch open-licensed font resources before building. No app-time network access."""
from pathlib import Path
from urllib.parse import quote
from urllib.request import Request, urlopen
import os

ROOT = Path(__file__).resolve().parent / 'app/src/main'
BASE = 'https://raw.githubusercontent.com/google/fonts/main/ofl/'
FILES = {
    'montserrat/Montserrat[wght].ttf': 'res/font/pn_montserrat_normal.ttf',
    'montserrat/Montserrat-Italic[wght].ttf': 'res/font/pn_montserrat_italic.ttf',
    'firasans/FiraSans-Regular.ttf': 'res/font/pn_fira_regular.ttf',
    'firasans/FiraSans-Bold.ttf': 'res/font/pn_fira_bold.ttf',
    'firasans/FiraSans-Italic.ttf': 'res/font/pn_fira_italic.ttf',
    'firasans/FiraSans-BoldItalic.ttf': 'res/font/pn_fira_bold_italic.ttf',
    'montserrat/OFL.txt': 'assets/font_licenses/montserrat.txt',
    'firasans/OFL.txt': 'assets/font_licenses/fira_sans.txt',
}

def valid(data, font):
    return len(data) > 1024 and (data[:4] in (b'\x00\x01\x00\x00', b'OTTO') if font else b'SIL OPEN FONT LICENSE' in data)

def fetch():
    for remote, local in FILES.items():
        dest = ROOT / local
        font = dest.suffix == '.ttf'
        if dest.is_file() and valid(dest.read_bytes(), font):
            continue
        dest.parent.mkdir(parents=True, exist_ok=True)
        print(f'Fetching {remote} ...', flush=True)
        try:
            with urlopen(Request(BASE + quote(remote), headers={'User-Agent':'PocketNotes-build/1.9'}), timeout=45) as res:
                data = res.read(12 * 1024 * 1024 + 1)
            if len(data) > 12 * 1024 * 1024 or not valid(data, font):
                raise ValueError('Unexpected font/license file format')
            tmp = dest.with_suffix(dest.suffix + '.part')
            tmp.write_bytes(data)
            os.replace(tmp, dest)
        except (OSError, ValueError) as exc:
            raise SystemExit(f'Font setup failed: {remote}: {exc}\nRetry with GitHub access. Existing downloads are cached.')

if __name__ == '__main__':
    fetch()
