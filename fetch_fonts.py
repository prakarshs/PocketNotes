#!/usr/bin/env python3
"""Fetch open-licensed font resources before building. No app-time network access."""
from pathlib import Path
from urllib.parse import quote
from urllib.request import Request, urlopen
import os

ROOT = Path(__file__).resolve().parent / 'app/src/main'
BASE = 'https://raw.githubusercontent.com/google/fonts/main/ofl/'
FILES = {
    'roboto/Roboto[wdth,wght].ttf': 'res/font/pn_roboto_normal.ttf',
    'roboto/Roboto-Italic[wdth,wght].ttf': 'res/font/pn_roboto_italic.ttf',
    'roboto/OFL.txt': 'assets/font_licenses/roboto.txt',
    'notoserif/NotoSerif[wdth,wght].ttf': 'res/font/pn_serif_normal.ttf',
    'notoserif/NotoSerif-Italic[wdth,wght].ttf': 'res/font/pn_serif_italic.ttf',
    'notoserif/OFL.txt': 'assets/font_licenses/notoserif.txt',
    'robotomono/RobotoMono[wght].ttf': 'res/font/pn_mono_normal.ttf',
    'robotomono/RobotoMono-Italic[wght].ttf': 'res/font/pn_mono_italic.ttf',
    'robotomono/OFL.txt': 'assets/font_licenses/robotomono.txt',
    'robotocondensed/RobotoCondensed[wght].ttf': 'res/font/pn_condensed_normal.ttf',
    'robotocondensed/RobotoCondensed-Italic[wght].ttf': 'res/font/pn_condensed_italic.ttf',
    'robotocondensed/OFL.txt': 'assets/font_licenses/robotocondensed.txt',
    'dancingscript/DancingScript[wght].ttf': 'res/font/pn_script_normal.ttf',
    'dancingscript/OFL.txt': 'assets/font_licenses/dancingscript.txt',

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
            with urlopen(Request(BASE + quote(remote), headers={'User-Agent':'PocketNotes-build/1.10'}), timeout=45) as res:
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
