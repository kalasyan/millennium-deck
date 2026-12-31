"""Function starts the recompiler did not reach: usage: seeds.py ROM GAME.toml GEN_DIR OUT.toml
Looks at the code range left uncovered by GEN_DIR for (a) `push {.., lr}` and (b) places a Thumb pointer of the ROM
points at. Adds to OUT.toml, so it can be run again after generating with it."""
import glob, os, re, struct, sys, tomllib

rom, conf, gen, out = sys.argv[1:]
d = open(rom, "rb").read()
p = tomllib.load(open(conf, "rb"))["program"]
base, end = p["load_address"], p["aot_scan_end"]
start = p["aot_scan_start"]
covered = bytearray(end - base)
for f in glob.glob(gen + "/recompiled_[0-9]*.cpp"):
    for m in re.finditer(r"^/\* 0x(\w+) *mode=\w+ *end=0x(\w+)", open(f).read(), re.M):
        a, e = int(m[1], 16) - base, int(m[2], 16) - base
        if 0 <= a < e <= len(covered):
            covered[a:e] = b"\1" * (e - a)
found = {}
if os.path.exists(out):
    for e in tomllib.load(open(out, "rb")).get("extra_func", []):
        found[e["addr"]] = e["note"]
new = 0
for a in range(start - base, end - base, 2):
    if not covered[a] and struct.unpack_from("<H", d, a)[0] & 0xff00 == 0xb500:
        new += base + a not in found
        found.setdefault(base + a, "prologue")
for (w,) in struct.iter_unpack("<I", d[:len(d) & ~3]):
    a = w - 1
    if w & 1 and start <= a < end and not covered[a - base]:
        h = struct.unpack_from("<H", d, a - base)[0]
        if h not in (0, 0xffff):
            new += a not in found
            found.setdefault(a, "pointer")
with open(out, "w") as f:
    for a in sorted(found):
        f.write(f'[[extra_func]]\naddr = 0x{a:08X}\nmode = "thumb"\nnote = "{found[a]}"\n\n')
print(f"{new} new seeds, {len(found)} in all; {sum(covered)} of {len(covered)} bytes covered")
