#!/usr/bin/env python3
"""Find the MP2K command jump table (gMPlayJumpTableTemplate) and print TOML."""
import sys, struct
rom = open(sys.argv[1], 'rb').read(); seeds = [int(x, 16) for x in sys.argv[2:]]
n = len(rom) // 4; w = struct.unpack('<%dI' % n, rom[:n * 4])
ok = lambda v: 0x08000000 <= (v & ~1) < 0x08000000 + len(rom)
for s in seeds:
    for i in range(n):
        if w[i] == s | 1:
            a = b = i
            while a > 0 and w[a - 1] & 1 and ok(w[a - 1]): a -= 1
            while b + 1 < n and w[b + 1] & 1 and ok(w[b + 1]): b += 1
            print('%08x at %08x; run %08x count %d' % (s, 0x8000000 + i * 4, 0x8000000 + a * 4, b - a + 1))
            if b - a > 2: print(' '.join('%08x' % x for x in w[a:b + 1]))
