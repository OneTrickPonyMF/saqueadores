"""Genera las 3 plantillas de campamento (.nbt) y su vista de arriba (para revisar).

Uso: python3 tools/gen_campamentos.py <raíz del proyecto> [carpeta para las vistas]
Cada plantilla es de 17x8x17: piso en y=0 (se apoya en el terreno), aire arriba para despejar árboles,
y el núcleo del campamento (saqueadores:nucleo_campamento) bajo la fogata. Los cofres y barriles llevan la tabla
de botín saqueadores:chests/campamento (con Lootr instalado, se vuelven cofres por jugador al generarse).
No llevan camas: una cama en el campamento impide que vuelva la gente.
"""
import gzip
import os
import struct
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
PREVIEW = sys.argv[2] if len(sys.argv) > 2 else None
OUT = os.path.join(ROOT, "src/main/resources/data/saqueadores/structures/campamento")
LOOT = "saqueadores:chests/campamento"
W, H, D = 17, 8, 17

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


def parse(state):
    if "[" not in state:
        return state, {}
    name, rest = state[:-1].split("[", 1)
    props = dict(kv.split("=") for kv in rest.split(","))
    return name, props


class Camp:
    def __init__(self, name):
        self.name = name
        self.grid = {}
        self.nbt = {}
        for x in range(W):
            for z in range(D):
                for y in range(1, H):
                    self.grid[(x, y, z)] = "minecraft:air"

    def set(self, x, y, z, state, nbt=None):
        if 0 <= x < W and 0 <= y < H and 0 <= z < D:
            self.grid[(x, y, z)] = state
            if nbt:
                self.nbt[(x, y, z)] = nbt
            else:
                self.nbt.pop((x, y, z), None)

    def fill(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, state)

    def floor(self, state_fn):
        for x in range(W):
            for z in range(D):
                self.set(x, 0, z, state_fn(x, z))

    def chest(self, x, y, z, facing="north"):
        self.set(x, y, z, f"minecraft:chest[facing={facing},type=single,waterlogged=false]",
                 {"id": (TAG_STRING, "minecraft:chest"), "LootTable": (TAG_STRING, LOOT)})

    def barrel(self, x, y, z, facing="up"):
        self.set(x, y, z, f"minecraft:barrel[facing={facing},open=false]",
                 {"id": (TAG_STRING, "minecraft:barrel"), "LootTable": (TAG_STRING, LOOT)})

    def fire(self, x, z, floor="minecraft:cobblestone"):
        """Fogata en (x,1,z) con el núcleo debajo; piedra alrededor."""
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                self.set(x + dx, 0, z + dz, floor)
        self.set(x, 0, z, "saqueadores:nucleo_campamento",
                 {"id": (TAG_STRING, "saqueadores:nucleo_campamento"), "Tipo": (TAG_STRING, self.name)})
        self.set(x, 1, z, "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        self.core = (x, 0, z)

    def save(self):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.grid):
            st = self.grid[pos]
            if st not in index:
                index[st] = len(palette)
                name, props = parse(st)
                entry = {"Name": (TAG_STRING, name)}
                if props:
                    entry["Properties"] = (TAG_COMPOUND, {k: (TAG_STRING, v) for k, v in props.items()})
                palette.append(entry)
            b = {"pos": ints(*pos), "state": (TAG_INT, index[st])}
            if pos in self.nbt:
                b["nbt"] = (TAG_COMPOUND, self.nbt[pos])
            blocks.append(b)
        root = {
            "DataVersion": (TAG_INT, 3465),
            "size": ints(W, H, D),
            "palette": (TAG_LIST, (TAG_COMPOUND, palette)),
            "blocks": (TAG_LIST, (TAG_COMPOUND, blocks)),
            "entities": (TAG_LIST, (TAG_COMPOUND, [])),
        }
        data = struct.pack(">b", TAG_COMPOUND) + w_str("") + payload(TAG_COMPOUND, root)
        os.makedirs(OUT, exist_ok=True)
        with open(os.path.join(OUT, self.name + ".nbt"), "wb") as f:
            f.write(gzip.compress(data))
        n_loot = sum(1 for v in self.nbt.values() if "LootTable" in v)
        print(f"{self.name}: {len(blocks)} bloques, {n_loot} cofres/barriles, núcleo en {self.core}")


def noise(x, z, k=7):
    return (x * 73856093 ^ z * 19349663 ^ k * 83492791) & 0xFFFF


# ---------------- 1. Casa con barricadas ----------------
c = Camp("casa_barricada")
c.floor(lambda x, z: "minecraft:coarse_dirt" if noise(x, z) % 3 == 0 else
        ("minecraft:dirt_path" if noise(x, z) % 3 == 1 else "minecraft:grass_block[snowy=false]"))
# casa 9x7 (x 4..12, z 1..7), piso de tablas
c.fill(4, 0, 1, 12, 0, 7, "minecraft:spruce_planks")
for y in range(1, 4):
    for x in range(4, 13):
        for z in (1, 7):
            c.set(x, y, z, "minecraft:oak_planks")
    for z in range(1, 8):
        for x in (4, 12):
            c.set(x, y, z, "minecraft:oak_planks")
for (x, z) in ((4, 1), (12, 1), (4, 7), (12, 7)):
    c.fill(x, 1, z, x, 3, z, "minecraft:spruce_log[axis=y]")
# techo de losas y alero
c.fill(3, 4, 0, 13, 4, 8, "minecraft:spruce_slab[type=bottom,waterlogged=false]")
# puerta (frente, z=7) y ventanas tapiadas
c.set(8, 1, 7, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
c.set(8, 2, 7, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
for (x, z) in ((6, 7), (10, 7), (6, 1), (10, 1)):
    c.set(x, 2, z, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
for z in (4,):
    c.set(4, 2, z, "minecraft:iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
    c.set(12, 2, z, "minecraft:iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
# adentro: cofres, barril, mesa, fardos como colchones, farol
c.chest(5, 1, 2, "south")
c.chest(11, 1, 2, "south")
c.barrel(11, 1, 6)
c.set(5, 1, 6, "minecraft:crafting_table")
c.set(7, 1, 2, "minecraft:hay_block[axis=x]")
c.set(9, 1, 2, "minecraft:hay_block[axis=x]")
c.set(8, 3, 4, "minecraft:lantern[hanging=true,waterlogged=false]")
# patio: fogata, troncos para sentarse, barricadas
c.fire(8, 12)
for (x, z, ax) in ((5, 12, "z"), (11, 12, "z"), (8, 15, "x")):
    c.set(x, 1, z, f"minecraft:stripped_oak_log[axis={ax}]")
for x in range(1, 16):
    if x not in (7, 8, 9):
        c.set(x, 1, 16, "minecraft:oak_fence[east=true,north=false,south=false,waterlogged=false,west=true]"
              if noise(x, 16) % 4 else "minecraft:cobblestone_wall[east=low,north=none,south=none,up=true,waterlogged=false,west=low]")
for z in range(9, 16):
    for x in (0, 16):
        if noise(x, z) % 3:
            c.set(x, 1, z, "minecraft:oak_fence[east=false,north=true,south=true,waterlogged=false,west=false]")
c.barrel(14, 1, 10)
c.set(2, 1, 10, "minecraft:stripped_spruce_log[axis=x]")
c.set(3, 1, 10, "minecraft:stripped_spruce_log[axis=x]")
c.set(2, 2, 10, "minecraft:stripped_spruce_log[axis=x]")
c.save()
camps = [c]

# ---------------- 2. Control en la ruta ----------------
c = Camp("control_ruta")
c.floor(lambda x, z: ("minecraft:gravel" if noise(x, z, 3) % 4 else "minecraft:dirt_path") if 6 <= z <= 10
        else ("minecraft:grass_block[snowy=false]" if noise(x, z) % 3 else "minecraft:coarse_dirt"))
# barricadas cruzando la ruta, con paso de un bloque
for (bx, gap) in ((3, 7), (13, 9)):
    for z in range(6, 11):
        if z == gap:
            continue
        top = "minecraft:cobblestone_wall[east=none,north=tall,south=tall,up=true,waterlogged=false,west=none]"
        c.set(bx, 1, z, "minecraft:stripped_oak_log[axis=z]" if noise(bx, z) % 2 else "minecraft:cobblestone")
        c.set(bx, 2, z, top if noise(bx, z, 5) % 2 else "minecraft:iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
# torre de vigilancia 3x3 (x 12..14, z 12..14), plataforma a y=4
for (x, z) in ((12, 12), (14, 12), (12, 14), (14, 14)):
    c.fill(x, 1, z, x, 4, z, "minecraft:spruce_log[axis=y]")
c.fill(12, 4, 12, 14, 4, 14, "minecraft:spruce_planks")
for x in range(12, 15):
    c.set(x, 5, 12, "minecraft:spruce_fence[east=true,north=false,south=false,waterlogged=false,west=true]")
    c.set(x, 5, 14, "minecraft:spruce_fence[east=true,north=false,south=false,waterlogged=false,west=true]")
c.set(12, 5, 13, "minecraft:spruce_fence[east=false,north=true,south=true,waterlogged=false,west=false]")
c.set(14, 5, 13, "minecraft:spruce_fence[east=false,north=true,south=true,waterlogged=false,west=false]")
c.set(13, 4, 13, "minecraft:spruce_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]")
for y in range(1, 4):
    c.set(13, y, 13, "minecraft:ladder[facing=south,waterlogged=false]")
# carpa: lona de lana verde oscura sobre postes
for (x, z) in ((2, 12), (6, 12), (2, 15), (6, 15)):
    c.fill(x, 1, z, x, 2, z, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
c.fill(2, 3, 12, 6, 3, 15, "minecraft:green_wool")
c.chest(3, 1, 14, "south")
c.barrel(5, 1, 14)
c.set(4, 1, 15, "minecraft:hay_block[axis=x]")
c.fire(8, 13)
c.set(10, 1, 13, "minecraft:stripped_oak_log[axis=z]")
c.set(8, 1, 15, "minecraft:stripped_oak_log[axis=x]")
# más barriles junto a la barricada
c.barrel(2, 1, 4)
c.set(1, 1, 4, "minecraft:barrel[facing=up,open=false]")
c.save()
camps.append(c)

# ---------------- 3. Estación de servicio tomada ----------------
c = Camp("estacion_servicio")
c.floor(lambda x, z: "minecraft:gray_concrete" if noise(x, z, 9) % 5 else "minecraft:cracked_stone_bricks")
# negocio (x 10..15, z 1..7)
c.fill(10, 0, 1, 15, 0, 7, "minecraft:smooth_stone")
for y in range(1, 4):
    for x in range(10, 16):
        for z in (1, 7):
            c.set(x, y, z, "minecraft:white_concrete")
    for z in range(1, 8):
        for x in (10, 15):
            c.set(x, y, z, "minecraft:white_concrete")
c.fill(10, 4, 1, 15, 4, 7, "minecraft:smooth_stone_slab[type=bottom,waterlogged=false]")
for z in (3, 5):
    c.set(10, 2, z, "minecraft:glass_pane[east=false,north=true,south=true,waterlogged=false,west=false]" if z == 3 else "minecraft:air")
c.set(12, 2, 7, "minecraft:glass_pane[east=true,north=false,south=false,waterlogged=false,west=true]")
c.set(13, 2, 7, "minecraft:air")
c.set(10, 1, 4, "minecraft:iron_door[facing=west,half=lower,hinge=left,open=true,powered=false]")
c.set(10, 2, 4, "minecraft:iron_door[facing=west,half=upper,hinge=left,open=true,powered=false]")
c.chest(14, 1, 2, "west")
c.chest(14, 1, 6, "west")
c.barrel(11, 1, 2)
c.set(12, 1, 2, "minecraft:barrel[facing=up,open=false]")
c.set(12, 3, 4, "minecraft:lantern[hanging=true,waterlogged=false]")
# techo de la playa de surtidores sobre columnas (x 1..8, z 2..10)
for (x, z) in ((1, 2), (8, 2), (1, 10), (8, 10)):
    c.fill(x, 1, z, x, 4, z, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
c.fill(1, 5, 2, 8, 5, 10, "minecraft:smooth_stone_slab[type=bottom,waterlogged=false]")
for z in (5, 7):
    c.set(4, 1, z, "minecraft:iron_block")
    c.set(4, 2, z, "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]")
    c.set(5, 1, z, "minecraft:lever[face=wall,facing=east,powered=false]")
# barricada de autos (bloques de hierro y lana gris) y barriles
c.fill(1, 1, 13, 3, 1, 14, "minecraft:gray_wool")
c.set(2, 2, 13, "minecraft:glass")
c.barrel(13, 1, 10)
c.set(14, 1, 10, "minecraft:barrel[facing=up,open=false]")
c.fire(8, 13, floor="minecraft:cobblestone")
c.set(6, 1, 13, "minecraft:stripped_oak_log[axis=z]")
c.set(10, 1, 13, "minecraft:stripped_oak_log[axis=z]")
c.save()
camps.append(c)

if PREVIEW:
    from PIL import Image
    colors = {}
    def color(st):
        n = st.split("[")[0].split(":")[1]
        table = [("air", None), ("nucleo", (255, 0, 255)), ("campfire", (255, 140, 0)), ("chest", (200, 150, 40)),
                 ("barrel", (160, 110, 50)), ("concrete", (150, 150, 150)), ("grass", (80, 140, 60)),
                 ("dirt", (120, 90, 60)), ("gravel", (130, 125, 120)), ("plank", (170, 130, 80)),
                 ("log", (110, 80, 50)), ("slab", (190, 190, 180)), ("wool", (60, 110, 60)),
                 ("fence", (130, 100, 60)), ("wall", (120, 120, 120)), ("cobble", (110, 110, 110)),
                 ("stone", (170, 170, 170)), ("iron", (210, 210, 220)), ("glass", (180, 220, 240)),
                 ("door", (90, 60, 30)), ("hay", (220, 200, 60)), ("ladder", (150, 110, 60))]
        for k, v in table:
            if k in n:
                return v
        return (200, 0, 0)
    imgs = []
    for camp in camps:
        img = Image.new("RGB", (W, D))
        for x in range(W):
            for z in range(D):
                top = None
                for y in range(H - 1, -1, -1):
                    col = color(camp.grid.get((x, y, z), "minecraft:air"))
                    if col:
                        top = col
                        break
                img.putpixel((x, z), top or (0, 0, 0))
        imgs.append(img.resize((W * 16, D * 16), Image.NEAREST))
    sheet = Image.new("RGB", (W * 16 * 3 + 40, D * 16), (30, 30, 30))
    for i, im in enumerate(imgs):
        sheet.paste(im, (i * (W * 16 + 20), 0))
    sheet.save(os.path.join(PREVIEW, "campamentos_arriba.png"))
    print("vista:", os.path.join(PREVIEW, "campamentos_arriba.png"))
