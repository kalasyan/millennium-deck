#!/usr/bin/env python3
"""new_game.py ID "TITLE" ROM START END SAVE [--range NAME]: writes ports/gba/games/ID/game.toml (START and END from code_range.py, SAVE: sram flash512 flash1m eeprom)"""
import hashlib, os, subprocess, sys
i, title, rom, a, b, save = sys.argv[1:7]
d = open(rom, 'rb').read(); here = os.path.dirname(os.path.abspath(__file__))
size = dict(sram=32768, flash512=65536, flash1m=131072, eeprom=8192)[save]
m4a = subprocess.run([sys.executable, '-I', here + '/m4a_auto.py', rom], capture_output=True, text=True, check=True).stdout
o = f'''[game]
name = "{title}"
short_name = "{i}"
default_region = "{dict(P='eur', E='usa', J='jpn')[chr(d[0xaf])]}"

[program]
name = "{title}"
id = "{d[0xac:0xb0].decode()}"
load_address = 0x08000000
size = 0x{len(d):08X}
entry_pc = 0x08000000
aot_scan_start = 0x{int(a, 16):08X}
aot_scan_end = 0x{int(b, 16):08X}

[identity]
sha1 = "{hashlib.sha1(d).hexdigest()}"
md5 = "{hashlib.md5(d).hexdigest()}"

[save]
type = "{save}"
size = {size}

[runtime]
window_title = "{title}"

[video]
screen = "raw"
view_width = 240
resize_view = false

[audio]
shadow = false
'''
p = f'{here}/../ports/gba/games/{i}'; os.makedirs(p, exist_ok=True); open(p + '/game.toml', 'w').write(o + ('\n' + m4a if m4a else ''))
