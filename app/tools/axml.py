#!/usr/bin/env python3
"""Compile AndroidManifest.xml to Android binary XML without aapt2.
Supports framework (android:) attributes, @android: references and the app's own resources (restable.json)."""
import json, os, struct, sys
import xml.etree.ElementTree as ET

NS = "http://schemas.android.com/apk/res/android"
RID = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "rid.json")))
T_REF, T_STR, T_DIM, T_INT, T_HEX, T_BOOL = 0x01, 0x03, 0x05, 0x10, 0x11, 0x12
LOCAL = {}  # "type/name" -> resource id of the app's own resources (set from restable.json)

BOOL = {"exported","enabled","allowBackup","supportsRtl","resizeableActivity","stateNotNeeded",
        "excludeFromRecents","clearTaskOnLaunch","alwaysRetainTaskState","finishOnTaskLaunch",
        "hardwareAccelerated","largeHeap","usesCleartextTraffic","enableOnBackInvokedCallback",
        "directBootAware","required","persistent","noHistory","showWhenLocked","turnScreenOn",
        "allowTaskReparenting","multiprocess","debuggable","isGame","hasCode","extractNativeLibs",
        "fullBackupOnly","autoRemoveFromRecents","relinquishTaskIdentity","immersive"}
INT = {"versionCode","minSdkVersion","targetSdkVersion","maxSdkVersion","priority","compileSdkVersion",
       "versionCodeMajor","targetCellWidth","targetCellHeight","updatePeriodMillis"}
DIMEN = {"minWidth","minHeight","minResizeWidth","minResizeHeight"}  # whole dp only
IDS = {"icon": 0x01020006}  # android.R.id
ENUM = {
 "layout_width": {"match_parent":-1,"wrap_content":-2}, "layout_height": {"match_parent":-1,"wrap_content":-2},
 "scaleType": {"fitCenter":3},
 "screenOrientation": {"unspecified":-1,"landscape":0,"portrait":1,"user":2,"behind":3,"sensor":4,
    "nosensor":5,"sensorLandscape":6,"sensorPortrait":7,"reverseLandscape":8,"reversePortrait":9,
    "fullSensor":10,"userLandscape":11,"userPortrait":12,"fullUser":13,"locked":14},
 "launchMode": {"standard":0,"singleTop":1,"singleTask":2,"singleInstance":3,"singleInstancePerTask":4},
 "documentLaunchMode": {"none":0,"intoExisting":1,"always":2,"never":3},
}
FLAGS = {
 "resizeMode": {"none":0,"horizontal":1,"vertical":2},
 "widgetCategory": {"home_screen":1,"keyguard":2,"searchbox":4,"not_keyguard":8},
 "configChanges": {"mcc":1,"mnc":2,"locale":4,"touchscreen":8,"keyboard":0x10,"keyboardHidden":0x20,
    "navigation":0x40,"orientation":0x80,"screenLayout":0x100,"uiMode":0x200,"screenSize":0x400,
    "smallestScreenSize":0x800,"density":0x1000,"layoutDirection":0x2000,"colorMode":0x4000,
    "grammaticalGender":0x8000,"fontWeightAdjustment":0x10000000,"fontScale":0x40000000},
 "windowSoftInputMode": {"stateUnspecified":0,"stateUnchanged":1,"stateHidden":2,"stateAlwaysHidden":3,
    "stateVisible":4,"stateAlwaysVisible":5,"adjustUnspecified":0,"adjustResize":0x10,
    "adjustPan":0x20,"adjustNothing":0x30},
 "foregroundServiceType": {"dataSync":1,"mediaPlayback":2,"location":8,"specialUse":0x40000000},
}

def u16(x): return struct.pack("<H", x & 0xffff)
def u32(x): return struct.pack("<I", x & 0xffffffff)
NONE = 0xffffffff

def attr_id(name):
    if name not in RID["attr"]:
        raise SystemExit("unknown android attribute: " + name)
    return RID["attr"][name]

def typed(name, value):
    """-> (dataType, data, isString)"""
    if value.startswith("@"):
        if value == "@null":
            return (T_REF, 0, False)
        body = value[1:]
        if not body.startswith("android:"):
            if body in LOCAL:
                return (T_REF, LOCAL[body], False)
            raise SystemExit("unknown app resource: " + value)
        kind, _, nm = body[len("android:"):].partition("/")
        table = IDS if kind == "id" else RID.get(kind)
        key = nm.replace(".", "_")
        if table is None or key not in table:
            raise SystemExit("unknown framework resource: " + value)
        return (T_REF, table[key], False)
    if name in BOOL:
        if value not in ("true", "false"):
            raise SystemExit("bad boolean for %s: %s" % (name, value))
        return (T_BOOL, 0xffffffff if value == "true" else 0, False)
    if name in INT:
        return (T_INT, int(value) & 0xffffffff, False)
    if name in DIMEN:
        if not value.endswith("dp"):
            raise SystemExit("bad size for %s: %s" % (name, value))
        return (T_DIM, int(value[:-2]) << 8 | 1, False)
    if name in ENUM:
        if value not in ENUM[name]:
            raise SystemExit("bad enum for %s: %s" % (name, value))
        return (T_HEX, ENUM[name][value] & 0xffffffff, False)
    if name in FLAGS:
        v = 0
        for part in value.split("|"):
            if part.strip() not in FLAGS[name]:
                raise SystemExit("bad flag for %s: %s" % (name, part))
            v |= FLAGS[name][part.strip()]
        return (T_HEX, v, False)
    return (T_STR, 0, True)

def split_tag(tag):
    if tag.startswith("{"):
        ns, _, local = tag[1:].partition("}")
        return ns, local
    return None, tag

def compile_manifest(path):
    root = ET.parse(path).getroot()
    # collect elements and attributes
    id_names = {}   # attr name -> resid for android attrs
    def walk(el):
        for k in el.attrib:
            ns, local = split_tag(k)
            if ns == NS:
                id_names[local] = attr_id(local)
        for c in el: walk(c)
    walk(root)
    pool, index = [], {}
    def S(s):
        if s not in index:
            index[s] = len(pool); pool.append(s)
        return index[s]
    ordered = sorted(id_names.items(), key=lambda kv: kv[1])
    for n, _ in ordered: S(n)
    resmap = [rid for _, rid in ordered]
    S("android"); S(NS)
    body = []
    line = [1]
    def chunk(t, hdr, payload_after_hdr):
        size = 16 + len(payload_after_hdr)
        return u16(t) + u16(16) + u32(size) + u32(line[0]) + u32(NONE) + payload_after_hdr
    body.append(chunk(0x0100, 16, u32(S("android")) + u32(S(NS))))
    def emit(el):
        line[0] += 1
        ns, local = split_tag(el.tag)
        attrs = []
        for k, v in el.attrib.items():
            ans, alocal = split_tag(k)
            rid = id_names.get(alocal) if ans == NS else None
            attrs.append((ans, alocal, v, rid))
        attrs.sort(key=lambda a: (a[3] is None, a[3] or 0, a[1]))
        pl = u32(NONE) + u32(S(local)) + u16(20) + u16(20) + u16(len(attrs)) + u16(0) + u16(0) + u16(0)
        for ans, alocal, v, rid in attrs:
            if ans == NS:
                dt, data, is_str = typed(alocal, v)
            else:
                dt, data, is_str = (T_STR, 0, True)
            raw = NONE
            if is_str:
                data = S(v); raw = data
            pl += u32(S(NS) if ans == NS else NONE) + u32(S(alocal)) + u32(raw) \
                  + u16(8) + bytes([0, dt]) + u32(data)
        body.append(chunk(0x0102, 16, pl))
        for c in el: emit(c)
        line[0] += 1
        body.append(chunk(0x0103, 16, u32(NONE) + u32(S(local))))
    emit(root)
    line[0] += 1
    body.append(chunk(0x0101, 16, u32(S("android")) + u32(S(NS))))
    # string pool (UTF-16)
    blobs, offs, cur = [], [], 0
    for s in pool:
        raw = s.encode("utf-16-le")
        n = len(raw) // 2
        enc = (u16(0x8000 | (n >> 16)) + u16(n & 0xffff) if n > 0x7fff else u16(n)) + raw + u16(0)
        offs.append(cur); blobs.append(enc); cur += len(enc)
    data = b"".join(blobs)
    data += b"\0" * ((4 - len(data) % 4) % 4)
    start = 28 + 4 * len(pool)
    sp = u16(1) + u16(28) + u32(start + len(data)) + u32(len(pool)) + u32(0) + u32(0) \
         + u32(start) + u32(0) + b"".join(u32(o) for o in offs) + data
    rm = u16(0x0180) + u16(8) + u32(8 + 4 * len(resmap)) + b"".join(u32(r) for r in resmap)
    payload = sp + rm + b"".join(body)
    return u16(3) + u16(8) + u32(8 + len(payload)) + payload

if __name__ == "__main__":
    if len(sys.argv) > 3:
        LOCAL.update(json.load(open(sys.argv[3])))
    out = compile_manifest(sys.argv[1])
    open(sys.argv[2], "wb").write(out)
    print("wrote %s (%d bytes)" % (sys.argv[2], len(out)))
