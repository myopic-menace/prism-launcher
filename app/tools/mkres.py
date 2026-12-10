#!/usr/bin/env python3
"""mkres.py res_dir out_dir -> out_dir/resources.arsc, out_dir/restable.json, out_dir/res/...
Builds a minimal resource table for PNG drawables (res/<type>-nodpi/) and compiled XML
(res/<type>-anydpi/). Enough for the app icon; no aapt2 needed."""
import json, os, shutil, struct, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import axml

PKG_NAME = "app.personal.launcher"
PKG_ID = 0x7f
def u8(x): return struct.pack("<B", x)
def u16(x): return struct.pack("<H", x & 0xffff)
def u32(x): return struct.pack("<I", x & 0xffffffff)

def pool(strings):
    blobs, offs, cur = [], [], 0
    for s in strings:
        raw = s.encode("utf-16-le")
        enc = u16(len(raw) // 2) + raw + u16(0)
        offs.append(cur); blobs.append(enc); cur += len(enc)
    data = b"".join(blobs)
    data += b"\0" * ((4 - len(data) % 4) % 4)
    start = 28 + 4 * len(strings)
    return u16(1) + u16(28) + u32(start + len(data)) + u32(len(strings)) + u32(0) + u32(0) \
        + u32(start) + u32(0) + b"".join(u32(o) for o in offs) + data

def config(density):
    # ResTable_config, 28 bytes: size, imsi, locale, orientation/touchscreen/density, input, screen size, version
    return u32(28) + u32(0) + u32(0) + u8(0) + u8(0) + u16(density) + u32(0) + u32(0) + u32(0)

DENSITY = {"nodpi": 0xFFFF, "anydpi": 0xFFFE}

def main(res_dir, out_dir):
    shutil.rmtree(out_dir, ignore_errors=True)
    os.makedirs(os.path.join(out_dir, "res"))
    entries = []   # (type, name, density, apk path)
    for d in sorted(os.listdir(res_dir)):
        full = os.path.join(res_dir, d)
        if not os.path.isdir(full): continue
        typ, _, qual = d.partition("-")
        if qual not in DENSITY:
            raise SystemExit("unsupported qualifier in " + d)
        for f in sorted(os.listdir(full)):
            name, ext = os.path.splitext(f)
            apk_path = "res/%s/%s" % (d, f)
            entries.append((typ, name, DENSITY[qual], apk_path, os.path.join(full, f)))
    types = []
    for e in entries:
        if e[0] not in types: types.append(e[0])
    keys = []
    for e in entries:
        if e[1] not in keys: keys.append(e[1])
    # resource ids: per type, one entry per distinct name
    ids, per_type = {}, {}
    for t in types:
        names = []
        for e in entries:
            if e[0] == t and e[1] not in names: names.append(e[1])
        per_type[t] = names
        for i, n in enumerate(names):
            ids["%s/%s" % (t, n)] = (PKG_ID << 24) | ((types.index(t) + 1) << 16) | i
    axml.LOCAL.update(ids)
    values = []   # global string pool: apk paths
    os.makedirs(os.path.join(out_dir, "res"), exist_ok=True)
    for typ, name, dens, apk_path, src in entries:
        dst = os.path.join(out_dir, apk_path)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if src.endswith(".xml"):
            open(dst, "wb").write(axml.compile_manifest(src))
        else:
            shutil.copyfile(src, dst)
        values.append(apk_path)
    chunks = b""
    for ti, t in enumerate(types):
        names = per_type[t]
        n = len(names)
        spec = u16(0x0202) + u16(16) + u32(16 + 4 * n) + u8(ti + 1) + u8(0) + u16(0) + u32(n) + b"".join(u32(0) for _ in range(n))
        chunks += spec
        for dens in sorted(set(e[2] for e in entries if e[0] == t)):
            offs, body = [], b""
            for name in names:
                match = [e for e in entries if e[0] == t and e[1] == name and e[2] == dens]
                if not match:
                    offs.append(0xffffffff); continue
                offs.append(len(body))
                body += u16(8) + u16(0) + u32(keys.index(name)) + u16(8) + u8(0) + u8(axml.T_STR) + u32(values.index(match[0][3]))
            hdr = 48
            start = hdr + 4 * n
            size = start + len(body)
            chunks += u16(0x0201) + u16(hdr) + u32(size) + u8(ti + 1) + u8(0) + u16(0) + u32(n) + u32(start) \
                      + config(dens) + b"".join(u32(o) for o in offs) + body
    type_pool, key_pool = pool(types), pool(keys)
    name16 = PKG_NAME.encode("utf-16-le")
    name16 += b"\0" * (256 - len(name16))
    pkg_hdr = 288
    pkg_size = pkg_hdr + len(type_pool) + len(key_pool) + len(chunks)
    package = u16(0x0200) + u16(pkg_hdr) + u32(pkg_size) + u32(PKG_ID) + name16 \
        + u32(pkg_hdr) + u32(len(types)) + u32(pkg_hdr + len(type_pool)) + u32(len(keys)) + u32(0) \
        + type_pool + key_pool + chunks
    gp = pool(values)
    total = 12 + len(gp) + len(package)
    table = u16(0x0002) + u16(12) + u32(total) + u32(1) + gp + package
    open(os.path.join(out_dir, "resources.arsc"), "wb").write(table)
    json.dump(ids, open(os.path.join(out_dir, "restable.json"), "w"), indent=1)
    print("wrote resources.arsc (%d bytes), %d resources" % (len(table), len(ids)))

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
