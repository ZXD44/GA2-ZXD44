"""Verify localized string integrity, optionally against a built APK."""
import re
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'android/assets'
FORMAT = re.compile(r'%(?:%|<?t[A-Za-z]|[0-9]*[sdx])')
THAI = re.compile(r'[ก-๛]')


def table(name):
    result = {}
    for number, line in enumerate((ASSETS / name).read_text('utf-8').split('\n'), 1):
        if not line:
            continue
        key, value = line.split('\t')
        assert key.strip() and value.strip() and key not in result, (name, number)
        assert not any(bad in value for bad in ('\ufffd', '▁', '<unk>', 'Name=', 'Comment=')), (name, number)
        result[key] = value
    return result


def check(source, target, key):
    assert FORMAT.findall(source) == FORMAT.findall(target), key
    assert source.count('%') == target.count('%'), key
    assert source.count('\\n') == target.count('\\n'), key


ui = table('th-ui.tsv')
content = table('th-content.tsv')
base = dict(line.split('=', 1) for line in
            (ROOT / 'extract/GetFlix2/lang/tw.txt').read_text('utf-8-sig').splitlines()
            if line.startswith('$') and '=' in line)
for key, value in ui.items():
    assert key.startswith('$') and not key.endswith('.url') and key != '$chatinfo.inputMaxLength', key
    if key in base:
        check(base[key], value, key)
        assert re.findall(r'#[a-zA-Z/]', base[key]) == re.findall(r'#[a-zA-Z/]', value), key
for source, value in content.items():
    check(source, value, source)
    assert re.findall(r'#[a-zA-Z/]', source) == re.findall(r'#[a-zA-Z/]', value), source
    assert THAI.search(value), source
for key in ('$myroom.label.name', '$title.info.login', '$training.label.set', '$chattarget.area'):
    assert THAI.search(ui[key]), key
assert content['Bestial Combo'] == 'คอมโบสัตว์ร้าย'
assert content['The Zodiac -Pisces-'] == 'จักรราศี -มีน-'
assert content['Practice'] == 'ฝึกซ้อม'
assert content['Welcome to the Dojo!'] == 'ยินดีต้อนรับสู่โรงฝึก!'
if len(sys.argv) > 1:
    with ZipFile(sys.argv[1]) as apk:
        for name in ('th-ui.tsv', 'th-content.tsv'):
            assert apk.read('assets/' + name) == (ASSETS / name).read_bytes(), name
print(f'Checked {len(ui)} UI and {len(content)} content entries.')
