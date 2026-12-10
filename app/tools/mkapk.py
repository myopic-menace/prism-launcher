#!/usr/bin/env python3
"""mkapk.py out.apk classes.dex AndroidManifest.bin [assets_dir] [res_out_dir]
res_out_dir holds resources.arsc and compiled res/ from mkres.py."""
import os, struct, sys, zipfile
out, dex, mf = sys.argv[1:4]
assets = sys.argv[4] if len(sys.argv) > 4 else None
resdir = sys.argv[5] if len(sys.argv) > 5 else None

def add_stored_aligned(z, path, arc):
    """resources.arsc must be stored uncompressed and 4-byte aligned (targetSdk 30+)."""
    z.fp.flush()
    start = z.fp.tell()
    need = (-(start + 30 + len(arc.encode()))) % 4
    info = zipfile.ZipInfo(arc, (2020, 1, 1, 0, 0, 0))
    info.compress_type = zipfile.ZIP_STORED
    if need:
        info.extra = struct.pack("<HH", 0xD935, need) + b"\0" * need
        # extra block = 4 header bytes + need payload bytes, so total length = need + 4 (== need mod 4)
    z.writestr(info, open(path, "rb").read())

with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    z.write(mf, "AndroidManifest.xml")
    z.write(dex, "classes.dex")
    if resdir:
        for dp, _, fs in os.walk(os.path.join(resdir, "res")):
            for f in sorted(fs):
                full = os.path.join(dp, f)
                z.write(full, os.path.relpath(full, resdir))
        add_stored_aligned(z, os.path.join(resdir, "resources.arsc"), "resources.arsc")
    if assets and os.path.isdir(assets):
        for dp, _, fs in os.walk(assets):
            for f in sorted(fs):
                full = os.path.join(dp, f)
                z.write(full, "assets/" + os.path.relpath(full, assets))
print("wrote", out)
