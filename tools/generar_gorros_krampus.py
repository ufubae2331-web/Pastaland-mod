#!/usr/bin/env python3
"""Genera los recursos de los gorros de Navidad y del Krampus para el paquete de recursos.

- Modelo 3D del gorro (assets/pastaland/...) y su textura.
- Modelo 3D de los cuernos del Krampus y su textura.
- Textura del Creeper vestido de Krampus (dibujo original sobre la plantilla UV 64x32).

Uso:  python3 tools/generar_gorros_krampus.py
"""
import json
import random
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets"
rnd = random.Random(1225)


def variar(c, a=10):
    d = rnd.randint(-a, a)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def rect(px, x0, y0, x1, y1, color, ruido=8):
    for x in range(x0, x1):
        for y in range(y0, y1):
            px[x, y] = variar(color, ruido)


def guardar_json(ruta, datos):
    ruta.parent.mkdir(parents=True, exist_ok=True)
    ruta.write_text(json.dumps(datos, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def caras(uv, textura="#t", sin_abajo=False):
    """Las 6 caras de un cubo con la misma región UV."""
    f = {lado: {"uv": uv, "texture": textura} for lado in ("north", "south", "east", "west", "up", "down")}
    if sin_abajo:
        del f["down"]
    return f


# ---------------------------------------------------------------- Gorro de Navidad
ROJO, ROJO_OSC, BLANCO = (200, 28, 36), (150, 16, 24), (246, 246, 242)
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
px = img.load()
rect(px, 0, 0, 8, 8, ROJO, 10)          # tela roja
rect(px, 0, 6, 8, 8, ROJO_OSC, 6)       # pliegue más oscuro
rect(px, 8, 0, 16, 8, BLANCO, 6)        # piel blanca
rect(px, 0, 8, 8, 16, ROJO_OSC, 8)
rect(px, 8, 8, 16, 16, BLANCO, 10)      # pompón
tex = RAIZ / "pastaland/textures/item/gorro_navidad.png"
tex.parent.mkdir(parents=True, exist_ok=True)
img.save(tex)

R, B, P = [0, 0, 8, 8], [8, 0, 16, 8], [8, 8, 16, 16]
# Coordenadas en "píxeles de modelo" (16 = 1 bloque), centrado en x=z=8. La punta cae hacia +z (atrás).
gorro = {
    "textures": {"t": "pastaland:item/gorro_navidad", "particle": "pastaland:item/gorro_navidad"},
    "elements": [
        {"name": "borde", "from": [3, 0, 3], "to": [13, 2.5, 13], "faces": caras(B)},
        {"name": "base", "from": [3.75, 2.5, 3.75], "to": [12.25, 6, 12.25], "faces": caras(R, sin_abajo=True)},
        {"name": "medio", "from": [4.75, 6, 5.25], "to": [11.25, 9, 11.75], "faces": caras(R, sin_abajo=True)},
        {"name": "alto", "from": [5.75, 9, 7], "to": [10.25, 11.5, 11.5], "faces": caras(R, sin_abajo=True)},
        {"name": "punta", "from": [6.5, 10, 10.5], "to": [9.5, 12.5, 14],
         "rotation": {"angle": -22.5, "axis": "x", "origin": [8, 11, 11]}, "faces": caras(R)},
        {"name": "pompon", "from": [6.25, 8.75, 13.25], "to": [9.75, 12.25, 16.75], "faces": caras(P)},
    ],
}
guardar_json(RAIZ / "pastaland/models/item/gorro_navidad.json", gorro)
guardar_json(RAIZ / "pastaland/items/gorro_navidad.json",
             {"model": {"type": "minecraft:model", "model": "pastaland:item/gorro_navidad"}})

# ---------------------------------------------------------------- Cuernos del Krampus
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
px = img.load()
rect(px, 0, 0, 8, 8, (58, 40, 30), 8)      # base oscura
rect(px, 8, 0, 16, 8, (120, 92, 66), 8)    # tramo medio
rect(px, 0, 8, 8, 16, (196, 178, 150), 8)  # punta clara
tex = RAIZ / "pastaland/textures/item/cuernos_krampus.png"
img.save(tex)
BASE, MEDIO, PUNTA = [0, 0, 8, 8], [8, 0, 16, 8], [0, 8, 8, 16]


def cuerno(lado):
    """Cuerno escalonado que sube abriéndose hacia fuera y con la punta hacia dentro.
    lado=-1 izquierda, +1 derecha (simétrico respecto a x=8)."""
    tramos = [  # (x0, x1, y0, y1, z0, z1, uv)
        (3.5, 5.5, 0.0, 3.0, 6.5, 9.5, BASE),
        (2.5, 4.5, 2.5, 5.5, 7.0, 9.5, BASE),
        (1.5, 3.3, 5.0, 8.0, 7.5, 9.6, MEDIO),
        (0.8, 2.3, 7.5, 10.5, 8.0, 9.8, MEDIO),
        (0.6, 1.7, 10.0, 12.5, 8.4, 10.0, PUNTA),
        (1.2, 2.3, 12.0, 13.6, 8.8, 10.2, PUNTA),
    ]
    elementos = []
    for (x0, x1, y0, y1, z0, z1, uv) in tramos:
        if lado > 0:
            x0, x1 = 16 - x1, 16 - x0
        elementos.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": caras(uv)})
    return elementos


cuernos = {
    "textures": {"t": "pastaland:item/cuernos_krampus", "particle": "pastaland:item/cuernos_krampus"},
    "elements": cuerno(-1) + cuerno(1),
}
guardar_json(RAIZ / "pastaland/models/item/cuernos_krampus.json", cuernos)
guardar_json(RAIZ / "pastaland/items/cuernos_krampus.json",
             {"model": {"type": "minecraft:model", "model": "pastaland:item/cuernos_krampus"}})

# ---------------------------------------------------------------- Creeper → Krampus (64x32)
PELO, PELO_OSC, PELO_CLARO = (54, 40, 34), (34, 25, 22), (78, 60, 48)
CARA = (44, 30, 28)
OJO, OJO_BRILLO = (230, 30, 20), (255, 200, 60)
DIENTE, LENGUA = (236, 230, 210), (190, 40, 70)
CADENA = (150, 150, 158)
PEZUNA = (22, 18, 18)

img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
px = img.load()


def caja(u, v, w, h, d):
    return {
        "arriba": (u + d, v, u + d + w, v + d), "abajo": (u + d + w, v, u + d + 2 * w, v + d),
        "der": (u, v + d, u + d, v + d + h), "frente": (u + d, v + d, u + d + w, v + d + h),
        "izq": (u + d + w, v + d, u + 2 * d + w, v + d + h), "atras": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def pelaje(x0, y0, x1, y1):
    for x in range(x0, x1):
        for y in range(y0, y1):
            r = rnd.random()
            c = PELO_OSC if r < 0.3 else PELO_CLARO if r > 0.85 else PELO
            px[x, y] = variar(c, 6)


# Cabeza 8x8x8 en (0,0)
cab = caja(0, 0, 8, 8, 8)
for f in cab.values():
    pelaje(*f)
x0, y0, x1, y1 = cab["frente"]            # (8,8)-(16,16)
rect(px, x0 + 1, y0 + 1, x1 - 1, y1, CARA, 5)  # cara más oscura
for ex in (x0 + 1, x0 + 5):               # ojos rojos con brillo
    rect(px, ex, y0 + 2, ex + 2, y0 + 4, OJO, 10)
    px[ex + (1 if ex == x0 + 1 else 0), y0 + 2] = OJO_BRILLO + (255,)
px[x0 + 3, y0 + 2] = variar(PELO_OSC, 3); px[x0 + 4, y0 + 2] = variar(PELO_OSC, 3)  # ceño
rect(px, x0 + 2, y0 + 5, x1 - 2, y0 + 6, PELO_OSC, 3)   # boca
for dx in (2, 5):                                          # colmillos
    px[x0 + dx, y0 + 5] = DIENTE + (255,)
    px[x0 + dx, y0 + 6] = DIENTE + (255,)
rect(px, x0 + 3, y0 + 6, x0 + 5, y1, LENGUA, 8)          # lengua larga
# Cuerpo 8x12x4 en (16,16)
cue = caja(16, 16, 8, 12, 4)
for f in cue.values():
    pelaje(*f)
x0, y0, x1, y1 = cue["frente"]            # (20,20)-(28,32)
rect(px, x0 + 3, y0, x0 + 5, y0 + 3, LENGUA, 8)           # la lengua sigue por el pecho
for i in range(8):                                         # cadena en diagonal
    px[x0 + i, y0 + 4 + i // 2] = variar(CADENA, 12)
for i in range(4):                                         # la cadena rodea el cuerpo
    for k in ("der", "izq", "atras"):
        a0, b0, a1, b1 = cue[k]
        if a0 + i < a1:
            px[a0 + i, b0 + 6 + (i % 2)] = variar(CADENA, 12)
# Patas 4x6x4 en (0,16): pelo y pezuñas
pat = caja(0, 16, 4, 6, 4)
for f in pat.values():
    pelaje(*f)
for (a0, b0, a1, b1) in (pat["der"], pat["frente"], pat["izq"], pat["atras"]):
    rect(px, a0, b1 - 2, a1, b1, PEZUNA, 4)
rect(px, *pat["abajo"], PEZUNA, 4)

tex = RAIZ / "minecraft/textures/entity/creeper/creeper.png"
tex.parent.mkdir(parents=True, exist_ok=True)
img.save(tex)
# ---------------------------------------------------------------- Bruja navideña (64x128)
# Su propio sombrero de punta pasa a ser un gorro de Navidad (así no lleva un gorro encima del otro).
PIEL_B, PIEL_B_OSC = (196, 184, 160), (170, 156, 134)
OJO_B, VERRUGA = (120, 70, 140), (88, 110, 60)
NARIZ = (150, 100, 70)
MORADO, MORADO_OSC = (74, 26, 104), (52, 16, 76)
VERDE, VERDE_OSC = (34, 110, 52), (20, 76, 34)
MARRON = (78, 58, 40)
BAYA = (220, 30, 40)
ORO = (236, 190, 60)

img = Image.new("RGBA", (64, 128), (0, 0, 0, 0))
px = img.load()

cab = caja(0, 0, 8, 10, 8)
rect(px, *cab["arriba"], MARRON, 6)
rect(px, *cab["abajo"], PIEL_B_OSC, 5)
for (x0, y0, x1, y1) in (cab["der"], cab["frente"], cab["izq"], cab["atras"]):
    rect(px, x0, y0, x1, y1, PIEL_B, 5)
    rect(px, x0, y0, x1, y0 + 2, MARRON, 6)          # pelo bajo el sombrero
for k in ("der", "izq", "atras"):                    # melena
    x0, y0, x1, y1 = cab[k]
    rect(px, x0, y0 + 2, x1, y0 + 7, MARRON, 8)
x0, y0, x1, y1 = cab["frente"]                       # cara
rect(px, x0 + 1, y0 + 4, x0 + 3, y0 + 5, (250, 250, 250), 2)
rect(px, x0 + 5, y0 + 4, x0 + 7, y0 + 5, (250, 250, 250), 2)
px[x0 + 2, y0 + 4] = OJO_B + (255,); px[x0 + 5, y0 + 4] = OJO_B + (255,)
rect(px, x0 + 1, y0 + 3, x0 + 3, y0 + 4, MARRON, 4)  # cejas
rect(px, x0 + 5, y0 + 3, x0 + 7, y0 + 4, MARRON, 4)
rect(px, x0 + 2, y0 + 8, x0 + 6, y0 + 9, (120, 60, 60), 4)  # boca
rect(px, 0, 0, 4, 2, VERRUGA, 6)                     # verruga (pieza "mole")
for f in caja(24, 0, 2, 4, 2).values():              # nariz larga
    rect(px, *f, NARIZ, 6)

for f in caja(16, 20, 8, 12, 6).values():            # cuerpo (bajo la túnica)
    rect(px, *f, MARRON, 8)
for f in caja(0, 22, 4, 12, 4).values():             # piernas
    rect(px, *f, MARRON, 8)

tun = caja(0, 38, 8, 20, 6)                          # túnica morada con ribete de piel y acebo
rect(px, *tun["arriba"], MORADO, 8)
rect(px, *tun["abajo"], BLANCO, 4)
for (x0, y0, x1, y1) in (tun["der"], tun["frente"], tun["izq"], tun["atras"]):
    rect(px, x0, y0, x1, y1, MORADO, 10)
    for x in range(x0, x1, 3):
        rect(px, x, y0 + 2, x + 1, y1 - 3, MORADO_OSC, 6)
    rect(px, x0, y1 - 3, x1, y1, BLANCO, 5)
    rect(px, x0, y0 + 7, x1, y0 + 8, VERDE, 6)       # fajín verde
x0, y0, x1, y1 = tun["frente"]
rect(px, x0 + 3, y0, x0 + 5, y1 - 3, VERDE_OSC, 6)    # franja central
rect(px, x0 + 3, y0 + 7, x0 + 5, y0 + 8, ORO, 6)       # broche dorado

for f in caja(44, 22, 4, 8, 4).values():             # brazos y antebrazos
    rect(px, *f, MORADO, 10)
for (x0, y0, x1, y1) in [caja(44, 22, 4, 8, 4)[k] for k in ("der", "frente", "izq", "atras")]:
    rect(px, x0, y1 - 2, x1, y1, BLANCO, 4)
ant = caja(40, 38, 8, 4, 4)
for f in ant.values():
    rect(px, *f, MORADO, 10)
x0, y0, x1, y1 = ant["frente"]
rect(px, x0 + 2, y0, x0 + 6, y1, PIEL_B, 5)          # manos

# Sombrero: ala de piel blanca, copa roja con acebo y pompón blanco en la punta.
for f in caja(0, 64, 10, 2, 10).values():
    rect(px, *f, BLANCO, 6)
copa = caja(0, 76, 7, 4, 7)
for f in copa.values():
    rect(px, *f, ROJO, 10)
for (x0, y0, x1, y1) in (copa["der"], copa["frente"], copa["izq"], copa["atras"]):
    rect(px, x0, y1 - 1, x1, y1, ROJO_OSC, 5)
x0, y0, x1, y1 = copa["frente"]                      # ramita de acebo
for (dx, dy, c) in ((1, 1, VERDE), (2, 2, VERDE_OSC), (3, 1, VERDE), (2, 1, BAYA), (4, 2, VERDE_OSC)):
    px[x0 + dx, y0 + dy] = c + (255,)
for f in caja(0, 87, 4, 4, 4).values():
    rect(px, *f, ROJO, 10)
for f in caja(0, 95, 1, 2, 1).values():
    rect(px, *f, BLANCO, 3)

tex = RAIZ / "minecraft/textures/entity/witch.png"
img.save(tex)

print("Recursos de gorros, Krampus y bruja generados en", RAIZ)
