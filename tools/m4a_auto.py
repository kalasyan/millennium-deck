#!/usr/bin/env python3
"""m4a_auto.py ROM: busca gMPlayJumpTableTemplate (36 punteros a los comandos del motor MP2K) y escribe sus [[extra_func]]"""
import struct, sys
d = open(sys.argv[1], 'rb').read(); w = struct.unpack('<%dI' % (len(d) // 4), d[:len(d) & ~3])
ok = lambda v: v & 1 and 0x08000000 <= v < 0x08000000 + len(d)
i = 0; best = []
while i < len(w):
    j = i
    while j < len(w) and ok(w[j]): j += 1
    if 30 <= j - i <= 200:
        for k in range(i, j - 29):
            t = w[k:k + 36]
            if max(t) - min(t) < 0x1800 and t.count(t[0]) >= 4 and len(set(t)) > 14: best.append((k, t)); break # ply_fine llena los huecos
    i = j + 1
for k, t in best:
    print(f'# gMPlayJumpTableTemplate 0x{0x8000000 + k * 4:08X}')
    for a in sorted({x & ~1 for x in t if ok(x)}): print(f'\n[[extra_func]]\naddr = 0x{a:08X}\nmode = "thumb"\nname = "mp2k_cmd_{a:08X}"')
