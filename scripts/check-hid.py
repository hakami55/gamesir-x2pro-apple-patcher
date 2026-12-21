"""Verify the documented transport delta and the 129.24 gamepad report layout offline."""
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
assets = root / 'app/src/main/assets'
delta = json.loads((root / 'docs/patch-delta.json').read_text(encoding='utf-8-sig'))
image = bytearray((assets / 'official-main.bin').read_bytes())
assert len(image) == delta['length'] == 33388
assert hashlib.sha256(image).hexdigest() == delta['baseTransportSha256']
assert len({c['offset'] for c in delta['changes']}) == len(delta['changes']) == 102
for c in delta['changes']:
    i = c['offset']
    assert hex(i) == c['hex'] and c['before'] != c['after']
    image[i] ^= c['before'] ^ c['after']
assert image == (assets / 'patched-main.bin').read_bytes()
assert hashlib.sha256(image).hexdigest() == delta['patchedTransportSha256']

# Only the changed HID region, starting at report 3 payload bit 48.
items = {c['offset']: c['after'] for c in delta['changes']}
tail = bytes(items[i] for i in range(0x64a5, 0x6505)) + bytes.fromhex('8101c0')
# Decode the short items used here. Report 3 inherits size 1 and logical minimum 0.
report, size, pos, depth = 3, 1, 0, 1
fields = {3: [], 4: []}
usages = []
while pos < len(tail):
    tag = tail[pos]
    width = (0, 1, 2, 4)[tag & 3]
    value = int.from_bytes(tail[pos + 1:pos + 1 + width], 'little')
    pos += 1 + width
    item = tag & 0xfc
    if item == 0x04:
        page = value
    elif item == 0x08:
        usages.append(value)
    elif item == 0x18:
        first = value
    elif item == 0x28:
        usages.extend(range(first, value + 1))
    elif item == 0x84:
        report = value
    elif item == 0x74:
        size = value
    elif item == 0x94:
        count = value
    elif item in (0x24, 0x44) and report == 3:
        assert width == 2 and value == 255
    elif item in (0xa0, 0xc0):
        depth += 1 if item == 0xa0 else -1
        usages.clear()
    elif item == 0x80:
        assert depth > 0
        if value & 1:
            fields[report].extend([None] * count * size)
        else:
            assert len(usages) == count
            for usage in usages:
                fields[report].extend([(page, usage)] * size)
        usages.clear()
assert pos == len(tail) and depth == 0
buttons = [*range(1, 13), 20, 13, 14, 15, 16, 18, 19]
assert fields[3] == ([(9, b) for b in buttons] + [None] * 5
                     + [(2, 196)] * 8 + [(2, 197)] * 8)
assert fields[4] == [None] * 8 + [(9, 17)] + [None] * 7
print('Image, button usages, trigger ranges and report sizes verified.')
