import sys, logging
from loguru import logger; logger.remove()
from androguard.core.axml import AXMLParser, START_TAG, END_TAG, END_DOCUMENT
data = open(sys.argv[1], "rb").read()
p = AXMLParser(data)
names = {0:"?",1:"REF",3:"STR",0x10:"INT",0x11:"HEX",0x12:"BOOL"}
depth = 0
while p.is_valid():
    e = next(p)
    if e == START_TAG:
        print("  "*depth + "<" + p.name + ">")
        for i in range(p.getAttributeCount()):
            t = p.getAttributeValueType(i)
            print("  "*depth + "   %-24s type=%-4s data=%s" % (p.getAttributeName(i), names.get(t, hex(t)), p.getAttributeValueData(i) if t != 3 else repr(p.getAttributeValue(i))))
        depth += 1
    elif e == END_TAG: depth -= 1
    elif e == END_DOCUMENT: break
print("OK valid")
