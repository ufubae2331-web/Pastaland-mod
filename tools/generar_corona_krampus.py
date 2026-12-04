#!/usr/bin/env python3
"""Genera la "Corona del Krampus": cuernos retorcidos que se ponen en la cabeza (premio de la Pesadilla).

Es un objeto (papel con item_model) que se equipa en la cabeza: el cliente lo dibuja con el contexto
"head", donde el cubo 0..16 del modelo ocupa la cabeza del jugador. Los cuernos salen por encima (y>16).

Uso:  python3 tools/generar_corona_krampus.py
"""
import json
import math
import random
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets/pastaland"
rnd = random.Random(666)

# Textura 16x16: filas de color de la base (marrón oscuro) a la punta (hueso) y una brasa roja.
img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
px = img.load()
FRANJAS = [(66, 44, 32), (88, 62, 44), (112, 82, 58), (140, 108, 80), (150, 122, 92), (196, 170, 132), (230, 214, 180), (176, 20, 10)]
for i, c in enumerate(FRANJAS):
    for y in range(i * 2, i * 2 + 2):
        for x in range(16):
            d = rnd.randint(-10, 10)
            # anillos del cuerno
            a = -18 if (x % 4 == 0) else 0
            px[x, y] = tuple(max(0, min(255, v + d + a)) for v in c) + (255,)
tex = RAIZ / "textures/item/corona_krampus.png"
tex.parent.mkdir(parents=True, exist_ok=True)
img.save(tex)


def caras(fila):
    uv = [0, fila * 2, 16, fila * 2 + 2]
    return {lado: {"uv": uv, "texture": "#t"} for lado in ("north", "south", "east", "west", "up", "down")}


def cuerno(lado):
    """Cuerno de carnero: sube, se abre hacia fuera, se curva hacia atrás y la punta vuelve hacia delante."""
    el = []
    n = 11
    for k in range(n):
        f = k / (n - 1)
        ang = f * math.pi * 1.05
        r = 6.8
        x = 8 + lado * (4.0 + 6.0 * f)                 # se abre hacia fuera
        y = 15.0 + r * math.sin(ang) + 2.0 * f         # sube y vuelve a bajar
        z = 8.5 + r * (1 - math.cos(ang)) * 0.75 - 1.5  # hacia atrás
        t = 4.0 - 2.6 * f                               # más fino hacia la punta
        fila = min(6, int(f * 7))
        if k == n - 1:
            fila = 7                                    # punta al rojo
        el.append({"from": [round(x - t / 2, 3), round(y - t / 2, 3), round(z - t / 2, 3)],
                   "to": [round(x + t / 2, 3), round(y + t / 2, 3), round(z + t / 2, 3)],
                   "faces": caras(fila)})
    return el


elementos = cuerno(-1) + cuerno(1)
# Pequeños cuernos frontales y una diadema de pelo negro.
for lado in (-1, 1):
    x = 8 + lado * 2.2
    elementos.append({"from": [x - 0.8, 15.5, 2.5], "to": [x + 0.8, 18.5, 4.1], "faces": caras(3)})
    elementos.append({"from": [x - 0.5, 18.5, 2.8], "to": [x + 0.5, 20.0, 3.8], "faces": caras(7)})
elementos.append({"from": [2.5, 15.6, 5.5], "to": [13.5, 16.8, 11.5], "faces": caras(0)})

modelo = {
    "textures": {"t": "pastaland:item/corona_krampus", "particle": "pastaland:item/corona_krampus"},
    "elements": elementos,
    "display": {
        "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
        "gui": {"rotation": [20, 200, 0], "translation": [0, -5.5, 0], "scale": [0.55, 0.55, 0.55]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, -2, 0], "scale": [0.35, 0.35, 0.35]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -5, 0], "scale": [0.6, 0.6, 0.6]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -3, 0], "scale": [0.35, 0.35, 0.35]},
        "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -3, 0], "scale": [0.35, 0.35, 0.35]},
    },
}
(RAIZ / "models/item").mkdir(parents=True, exist_ok=True)
(RAIZ / "models/item/corona_krampus.json").write_text(json.dumps(modelo, indent=1) + "\n")
(RAIZ / "items/corona_krampus.json").write_text(json.dumps(
    {"model": {"type": "minecraft:model", "model": "pastaland:item/corona_krampus"}}, indent=2) + "\n")
print("ok", len(elementos), "piezas")
