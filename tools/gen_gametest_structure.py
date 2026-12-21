"""Genera la estructura de prueba (GameTest) plataforma.nbt.

16x4x16: piso de piedra en y=0 y una pared de piedra de 5 de ancho y 3 de alto en z=8 (x de 6 a 10).
Uso: python3 tools/gen_gametest_structure.py <raíz del proyecto>
"""
import gzip
import os
import struct
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
OUT = os.path.join(ROOT, "src/main/resources/data/saqueadores/structures/gametest/plataforma.nbt")

TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def w_str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def payload(tag, v):
    if tag == TAG_INT:
        return struct.pack(">i", v)
    if tag == TAG_STRING:
        return w_str(v)
    if tag == TAG_LIST:
        elem_tag, items = v
        out = struct.pack(">b", elem_tag if items else TAG_END) + struct.pack(">i", len(items))
        for it in items:
            out += payload(elem_tag, it)
        return out
    if tag == TAG_COMPOUND:
        out = b""
        for name, (t, val) in v.items():
            out += struct.pack(">b", t) + w_str(name) + payload(t, val)
        return out + b"\x00"
    raise ValueError(tag)


def ints(*xs):
    return (TAG_LIST, (TAG_INT, list(xs)))


blocks = []
for x in range(16):
    for z in range(16):
        blocks.append({"pos": ints(x, 0, z), "state": (TAG_INT, 0)})
for x in range(6, 11):
    for y in range(1, 4):
        blocks.append({"pos": ints(x, y, 8), "state": (TAG_INT, 0)})

root = {
    "DataVersion": (TAG_INT, 3465),
    "size": ints(16, 4, 16),
    "palette": (TAG_LIST, (TAG_COMPOUND, [{"Name": (TAG_STRING, "minecraft:stone")}])),
    "blocks": (TAG_LIST, (TAG_COMPOUND, blocks)),
    "entities": (TAG_LIST, (TAG_COMPOUND, [])),
}
data = struct.pack(">b", TAG_COMPOUND) + w_str("") + payload(TAG_COMPOUND, root)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "wb") as f:
    f.write(gzip.compress(data))
print("Escrito", OUT, len(blocks), "bloques")
