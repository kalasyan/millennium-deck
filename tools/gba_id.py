#!/usr/bin/env python3
"""List GBA headers (title, code, revision, size, sha1) under a folder, read only."""
import sys, os, hashlib, zipfile
def info(name, d):
    h = d[:0xC0]
    if len(h) < 0xC0 or h[0xB2] != 0x96: return
    t = h[0xA0:0xAC].rstrip(b'\0').decode('latin1'); c = h[0xAC:0xB0].decode('latin1')
    if pat and not any(p in (t + ' ' + name).upper() for p in pat): return
    print('\t'.join([c, 'rev%d' % h[0xBC], str(len(d)), hashlib.sha1(d).hexdigest(), t, name]))
root = sys.argv[1]; pat = [p.upper() for p in sys.argv[2:]]
for dp, _, fs in os.walk(root):
    for f in sorted(fs):
        p = os.path.join(dp, f)
        if f.lower().endswith('.zip'):
            try:
                z = zipfile.ZipFile(p)
                for n in z.namelist():
                    if n.lower().endswith(('.gba', '.agb')): info(p + '::' + n, z.read(n))
            except Exception as e: print('ERR', p, e, file=sys.stderr)
        elif f.lower().endswith(('.gba', '.agb', '.bin')): info(p, open(p, 'rb').read())
