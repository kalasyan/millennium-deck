#!/usr/bin/env python3
# mixer.py ROM: finds the Konami sound mixer that a game copies to IWRAM and prints its code_copy, the targets of its `add sl, pc` + `mov pc, sl` jumps and what follows a conditional one, for game.toml
import sys,struct,re,capstone as c
rom=open(sys.argv[1],'rb').read(); md=c.Cs(c.CS_ARCH_ARM,c.CS_MODE_ARM)
sig=bytes.fromhex('0000a0e33110a0e3')  # mov r0,#0; mov r1,#0x31
for m in re.finditer(re.escape(sig),rom):
    s=m.start()-8
    if s%4 or rom[s+2:s+4]!=b'\x2d\xe9': continue
    src=0x08000000+s; dst=None
    for k in re.finditer(re.escape(struct.pack('<I',src)),rom):
        for d in (4,-4,8,-8,12,-12,16,-16):
            v=struct.unpack_from('<I',rom,k.start()+d)[0]
            if 0x03000000<=v<0x03008000 and not v&3: print('# copy literals',hex(k.start()),hex(v)); dst=dst or v
    if not dst: print('# no copy found for',hex(src)); continue
    T=set(); end=0
    for o in range(0,0x600,4):
        w=struct.unpack_from('<I',rom,s+o)[0]; pc=dst+o+8
        for i in md.disasm(rom[s+o:s+o+4],dst+o):
            if i.mnemonic.startswith('add') and re.match(r'\w+, pc, #',i.op_str): T.add(pc+int(i.op_str.split('#')[1],0))
            if re.match(r'mov(eq|ne|cs|cc|mi|pl|ge|lt|gt|le)$',i.mnemonic) and i.op_str.startswith('pc,'): T.add(pc-4)
            if i.mnemonic.startswith('ldr') and 'pc' in i.op_str:
                e=pc+int(i.op_str.split('#')[1].rstrip(']'),0)+4-dst if '#' in i.op_str else 0; end=max(end,e if e<0x600 else 0)
        if end and o+4>=end: break
    print(f'[[code_copy]]\nruntime_start = 0x{dst:08X}\nsource_start = 0x{src:08X}\nsize = 0x{end:X}\nname = "mixer"\n')
    for t in sorted(T|{dst}): print(f'[[extra_func]]\naddr = 0x{t:08X}\nmode = "arm"\nname = "mixer_{t:08X}"\n')
