#!/usr/bin/env python3
"""Fondo navideño del panel de OP (ventana de cofre de 6 filas, 176x222).

Se dibuja como un carácter de una fuente del paquete de recursos (pastaland:panel) que se pone en el
título de la ventana: el cliente lo pinta encima del fondo normal del cofre. Los huecos de los objetos
están en el mismo sitio que en el cofre de vanilla.

Uso:  python3 tools/generar_panel.py
"""
import json
import random
from pathlib import Path
from PIL import Image, ImageDraw

RAIZ = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets/pastaland"
rnd = random.Random(1224)
W, H = 176, 222

img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
px = img.load()

# Fondo verde abeto con ruido suave y un degradado hacia abajo.
for y in range(H):
    for x in range(W):
        base = (30, 78, 46) if y < 126 else (26, 64, 40)
        k = rnd.randint(-5, 5) - y // 40
        px[x, y] = tuple(max(0, min(255, c + k)) for c in base) + (255,)

# Borde de bastón de caramelo (rayas rojas y blancas en diagonal) y filete dorado por dentro.
for y in range(H):
    for x in range(W):
        borde = min(x, y, W - 1 - x, H - 1 - y)
        if borde < 4:
            raya = ((x + y) // 4) % 2 == 0
            px[x, y] = (214, 34, 40, 255) if raya else (246, 240, 236, 255)
        elif borde == 4:
            px[x, y] = (226, 178, 52, 255)
# Esquinas redondeadas.
for (cx, cy) in ((0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)):
    for dx in range(3):
        for dy in range(3 - dx):
            px[abs(cx - dx), abs(cy - dy)] = (0, 0, 0, 0)

# Nieve sobre el borde de arriba.
for x in range(3, W - 3):
    h = 2 + int(1.5 * (1 + __import__("math").sin(x * 0.37) + 0.6 * __import__("math").sin(x * 0.91)))
    for y in range(0, h):
        px[x, y] = (250, 252, 255, 255)
    px[x, h] = (200, 214, 230, 255)


def acebo(cx, cy):
    """Ramita de acebo: dos hojas y tres bayas."""
    hoja = (34, 130, 60, 255)
    hoja_o = (20, 90, 40, 255)
    d.polygon([(cx - 9, cy), (cx - 5, cy - 3), (cx - 1, cy - 1), (cx - 5, cy + 3)], fill=hoja, outline=hoja_o)
    d.polygon([(cx + 9, cy), (cx + 5, cy - 3), (cx + 1, cy - 1), (cx + 5, cy + 3)], fill=hoja, outline=hoja_o)
    for bx, by in ((cx - 1, cy - 2), (cx + 1, cy - 2), (cx, cy)):
        d.rectangle([bx - 1, by - 1, bx + 1, by + 1], fill=(220, 30, 36, 255))
        px[bx - 1, by - 1] = (255, 140, 140, 255)


acebo(W - 17, 9)
def hueco(x, y, fondo=(16, 40, 24), luz=(70, 120, 84), sombra=(8, 22, 14)):
    """Hueco de 18x18 con el objeto en (x+1, y+1)."""
    d.rectangle([x, y, x + 17, y + 17], fill=fondo + (255,))
    d.line([x, y, x + 16, y], fill=sombra + (255,))
    d.line([x, y, x, y + 16], fill=sombra + (255,))
    d.line([x + 1, y + 17, x + 17, y + 17], fill=luz + (255,))
    d.line([x + 17, y + 1, x + 17, y + 17], fill=luz + (255,))


# Panel: 6 filas de 9. La fila de arriba (estado) y la de abajo (acciones) en otro tono.
for fila in range(6):
    for col in range(9):
        if fila == 0:
            hueco(7 + col * 18, 17 + fila * 18, fondo=(58, 30, 20), luz=(140, 90, 50), sombra=(30, 14, 8))
        elif fila == 5:
            hueco(7 + col * 18, 17 + fila * 18, fondo=(80, 18, 22), luz=(170, 70, 70), sombra=(40, 8, 10))
        else:
            hueco(7 + col * 18, 17 + fila * 18)
# Inventario del jugador.
for fila in range(3):
    for col in range(9):
        hueco(7 + col * 18, 139 + fila * 18, fondo=(22, 50, 32))
for col in range(9):
    hueco(7 + col * 18, 197, fondo=(22, 50, 32))

(RAIZ / "textures/font").mkdir(parents=True, exist_ok=True)
img.save(RAIZ / "textures/font/panel_navidad.png")

fuente = {"providers": [
    {"type": "space", "advances": {"": -8, "": -169}},
    {"type": "bitmap", "file": "pastaland:font/panel_navidad.png", "ascent": 13, "height": 222, "chars": [""]},
]}
(RAIZ / "font").mkdir(parents=True, exist_ok=True)
(RAIZ / "font/panel.json").write_text(json.dumps(fuente, indent=2, ensure_ascii=True) + "\n")
print("panel listo")
