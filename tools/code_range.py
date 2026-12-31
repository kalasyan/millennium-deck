#!/usr/bin/env python3
"""code_range.py ROM...: where the Thumb code of a GBA ROM is, by the density of `bl` pairs and `push {.., lr}` in blocks of 4 KiB (for aot_scan_start / aot_scan_end)"""
import struct, sys
B = 4096
for f in sys.argv[1:]:
    d = open(f, 'rb').read(); n = len(d); h = struct.unpack('<%dH' % (n // 2), d[:n & ~1]); r = []
    for b in range(0, n, B):
        i, e = b // 2, min((b + B) // 2, len(h) - 1); c = 0
        for k in range(i, e):
            if h[k] & 0xf800 == 0xf000 and h[k + 1] & 0xf800 == 0xf800:
                o = (h[k] & 0x7ff) << 12 | (h[k + 1] & 0x7ff) << 1
                t = k * 2 + 4 + (o - (1 << 23) if o & (1 << 22) else o)
                if 0 <= t < n and h[t // 2] & 0xfe00 == 0xb400: c += 1  # a call that lands on a push
        if c >= 3:
            if r and b - r[-1][1] <= 8 * B: r[-1][1] = b + B; r[-1][2] += c
            else: r.append([b, b + B, c])
    print(f, 'entry 0x%08X' % (0x8000008 + ((struct.unpack_from('<I', d)[0] & 0xffffff) << 2)), ' '.join('%08X-%08X(%d)' % (0x8000000 + a, 0x8000000 + b, c) for a, b, c in r))
