"""Add Android content URI imports and use the system Auto Backup agent."""
from struct import pack, unpack_from, pack_into
import xml.etree.ElementTree as ET
from strip_micloud import _strings, ANDROID, decode_manifest

NONE = 0xffffffff
HANDLER = "org.lineageos.piano.ImportActivity"
IMAGES = ("image/png", "image/jpeg", "image/webp")
TEXT = ("text/plain", "text/markdown", "text/x-markdown")


def integrate(data):
    expected = decode_manifest(data)
    app = expected.find("application")
    notes = expected.get("package") == "com.miui.notes"
    agent = "com.miui.notes.backup.NoteBackupAgent" if notes else "com.miui.creation.backup.CreationBackupAgent"
    if app.attrib.pop(ANDROID+"backupAgent", None) != agent or app.get(ANDROID+"allowBackup") != "true":
        raise ValueError("Backup configuration changed")
    strings = _strings(data)
    _, header, length, count, styles, flags, base, _ = unpack_from("<HHIIIIII", data, 8)
    if (header, styles, flags, base) != (28, 0, 0, 28+4*count):
        raise ValueError("Expected pinned UTF-16 pool")
    extra = bytearray()
    offsets = bytearray()

    def index(value):
        if value not in strings:
            strings.append(value)
            offsets.extend(pack("<I", length-base+len(extra)))
            extra.extend(pack("<H", len(value)) + value.encode("utf-16le") + b"\0\0")
        return strings.index(value)

    def element(tag, attrs=(), body=b""):
        attr = bytearray()
        for key, value in attrs:
            boolean = value is True
            attr.extend(pack("<IIIHBBI", index(ANDROID[1:-1]), index(key),
                             NONE if boolean else index(value), 8, 0,
                             18 if boolean else 3, NONE if boolean else index(value)))
        name = index(tag)
        return (pack("<HHIIIIIHHHHHH", 0x102, 16, 36+len(attr), 1, NONE,
                     NONE, name, 20, 20, len(attrs), 0, 0, 0) + attr + body +
                pack("<HHIIIII", 0x103, 16, 24, 1, NONE, NONE, name))

    activity = ET.SubElement(app, "activity", {ANDROID+"name": HANDLER, ANDROID+"exported":"true"})
    filters = bytearray()
    for action in (["VIEW"] if notes else ["VIEW", "SEND"]):
        entry = ET.SubElement(activity, "intent-filter")
        specs = [("action", "name", "android.intent.action."+action),
                 ("category", "name", "android.intent.category.DEFAULT")]
        if action == "VIEW":
            specs.append(("data", "scheme", "content"))
        for mime in IMAGES + (TEXT if notes else ()):
            specs.append(("data", "mimeType", mime))
        children = bytearray()
        for tag, key, value in specs:
            ET.SubElement(entry, tag, {ANDROID+key: value})
            children.extend(element(tag, [(key, value)]))
        filters.extend(element("intent-filter", body=children))
    addition = element("activity", [("name", HANDLER), ("exported", True)], filters)
    extra.extend(bytes(-len(extra) % 4))
    out = bytearray(data[:36+4*count] + offsets + data[36+4*count:8+length] + extra)
    pack_into("<II", out, 12, length+len(offsets)+len(extra), len(strings))
    pack_into("<I", out, 28, base+len(offsets))
    pos = 8+length
    while pos < len(data):
        kind, header, size = unpack_from("<HHI", data, pos)
        chunk = bytearray(data[pos:pos+size])
        if kind in (0x102, 0x103) and strings[unpack_from("<I", chunk, 20)[0]] == "application":
            if kind == 0x103:
                out.extend(addition)
            else:
                start, stride, n, ididx, clsidx, styleidx = unpack_from("<6H", chunk, 24)
                if (start,stride,ididx,clsidx,styleidx) != (20,20,0,0,0):
                    raise ValueError("Unexpected application attribute layout")
                for i in range(n):
                    off = 36+i*20
                    if strings[unpack_from("<I", chunk, off+4)[0]] == "backupAgent":
                        del chunk[off:off+20]
                        pack_into("<I",chunk,4,len(chunk))
                        pack_into("<H",chunk,28,n-1)
                        break
        out.extend(chunk)
        pos += size
    pack_into("<I",out,4,len(out))
    if ET.tostring(decode_manifest(out)) != ET.tostring(expected):
        raise ValueError("Unexpected Android integration change")
    return bytes(out)
