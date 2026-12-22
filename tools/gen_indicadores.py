"""Dibuja las texturas de los indicadores (16x16): "?" vacío, "?" lleno (amarillo) y "!" (rojo).

Uso: python3 tools/gen_indicadores.py <raíz del proyecto>
El "?" vacío y el lleno tienen exactamente la misma forma: el juego los corta en franjas para mostrar cuánto se llenó.
"""
import os
import sys

from PIL import Image

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
OUT = os.path.join(ROOT, "src/main/resources/assets/saqueadores/textures/indicador")
os.makedirs(OUT, exist_ok=True)

QUESTION = [
    "................",
    "................",
    ".....######.....",
    "....########....",
    "....##....##....",
    "..........##....",
    ".........###....",
    "........###.....",
    ".......###......",
    ".......##.......",
    ".......##.......",
    "................",
    ".......##.......",
    ".......##.......",
    "................",
    "................",
]
EXCLAIM = [
    "................",
    "................",
    "......####......",
    "......####......",
    "......####......",
    "......####......",
    ".......##.......",
    ".......##.......",
    ".......##.......",
    ".......##.......",
    "................",
    "................",
    ".......##.......",
    ".......##.......",
    "................",
    "................",
]


def draw(rows, body, shade, outline, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    core = {(x, y) for y, r in enumerate(rows) for x, c in enumerate(r) if c == "#"}
    for (x, y) in core:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                p = (x + dx, y + dy)
                if p not in core and 0 <= p[0] < 16 and 0 <= p[1] < 16:
                    img.putpixel(p, outline)
    for (x, y) in core:
        # Abajo a la derecha más oscuro: da un poco de volumen.
        img.putpixel((x, y), shade if ((x + 1, y) not in core or (x, y + 1) not in core) else body)
    img.save(os.path.join(OUT, name + ".png"))


draw(QUESTION, (255, 214, 10, 255), (214, 160, 0, 255), (40, 26, 6, 255), "sospecha")
draw(QUESTION, (215, 215, 215, 150), (180, 180, 180, 150), (20, 20, 20, 170), "sospecha_vacio")
draw(EXCLAIM, (240, 40, 32, 255), (176, 18, 14, 255), (40, 8, 6, 255), "alerta")
print("listo:", sorted(os.listdir(OUT)))
