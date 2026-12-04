#!/usr/bin/env python3
"""Modelos 3D de Navidad para el paquete de recursos (objetos que se muestran con item_display):

- trineo        el trineo de Papá Noel con él sentado, el saco y regalos asomando
- reno, rudolph un reno galopando (Rudolph con la nariz roja); reno_b / rudolph_b con las patas recogidas
- regalo_<n>    cajas de regalo con lazo y moño (5 colores)
- estrella      la estrella de la punta del árbol
- bola_<n>      bolas del árbol con su enganche (6 colores)
- gorro_navidad gorro con la punta caída, borde de piel y pompón (sustituye al anterior)

Todo usa una sola textura de muestras de color (textures/item/navidad3d.png).
En el modelo, 16 unidades = 1 bloque y el centro (8, 8, 8) cae en la posición de la entidad.

Uso:  python3 tools/generar_navidad3d.py
"""
import json
import random
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets/pastaland"
rnd = random.Random(2512)

# ------------------------------------------------------------------ textura de muestras (8x8 celdas)
COLORES = {
    "rojo": (196, 26, 34), "rojo_osc": (130, 14, 22), "oro": (232, 180, 40), "oro_osc": (176, 124, 22),
    "blanco": (244, 244, 240), "piel": (238, 190, 160), "negro": (26, 22, 24), "marron": (122, 78, 46),
    "marron_osc": (74, 46, 28), "marron_claro": (176, 132, 88), "crema": (232, 214, 182), "verde": (30, 140, 56),
    "verde_osc": (16, 90, 36), "azul": (40, 84, 200), "morado": (126, 52, 170), "amarillo": (246, 210, 50),
    "plata": (196, 204, 214), "rosa": (236, 110, 160), "nariz": (255, 30, 20), "saco": (150, 104, 62),
    "saco_osc": (110, 74, 42), "cuero": (90, 20, 20), "gris": (110, 110, 118), "turquesa": (40, 190, 190),
}
NOMBRES = list(COLORES)
CELDA = 8
img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = img.load()
for i, n in enumerate(NOMBRES):
    cx, cy = (i % 8) * CELDA, (i // 8) * CELDA
    c = COLORES[n]
    for x in range(CELDA):
        for y in range(CELDA):
            ruido = 4 if n in ("nariz", "oro", "estrella") else 9
            if n in ("blanco",):
                ruido = 6
            d = rnd.randint(-ruido, ruido)
            brillo = 14 if (x + y < 3 and n in ("oro", "plata", "rojo", "verde", "azul", "morado", "turquesa", "rosa", "amarillo")) else 0
            px[cx + x, cy + y] = tuple(max(0, min(255, v + d + brillo)) for v in c) + (255,)
tex = RAIZ / "textures/item/navidad3d.png"
tex.parent.mkdir(parents=True, exist_ok=True)
img.save(tex)


def uv(color):
    i = NOMBRES.index(color)
    u, v = (i % 8) * 2, (i // 8) * 2
    return [u + 0.2, v + 0.2, u + 1.8, v + 1.8]


def cubo(desde, hasta, color, giro=None, sin=()):
    caras = {l: {"uv": uv(color), "texture": "#t"} for l in ("north", "south", "east", "west", "up", "down") if l not in sin}
    e = {"from": [round(v, 3) for v in desde], "to": [round(v, 3) for v in hasta], "faces": caras}
    if giro:
        eje, ang, origen = giro
        e["rotation"] = {"axis": eje, "angle": ang, "origin": [round(v, 3) for v in origen]}
    for v in e["from"] + e["to"]:
        assert -16 <= v <= 32, (desde, hasta)
    return e


def caja(cx, cy, cz, sx, sy, sz, color, giro=None):
    """Cubo por centro y tamaño (más cómodo para piezas pequeñas)."""
    return cubo((cx - sx / 2, cy - sy / 2, cz - sz / 2), (cx + sx / 2, cy + sy / 2, cz + sz / 2), color, giro)


def guardar(nombre, elementos, display=None):
    m = {"textures": {"t": "pastaland:item/navidad3d", "particle": "pastaland:item/navidad3d"}, "elements": elementos}
    m["display"] = display or {
        "gui": {"rotation": [25, 145, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    }
    (RAIZ / "models/item").mkdir(parents=True, exist_ok=True)
    (RAIZ / f"models/item/{nombre}.json").write_text(json.dumps(m, indent=1) + "\n")
    (RAIZ / "items").mkdir(parents=True, exist_ok=True)
    (RAIZ / f"items/{nombre}.json").write_text(json.dumps(
        {"model": {"type": "minecraft:model", "model": f"pastaland:item/{nombre}"}}, indent=2) + "\n")
    print(f"{nombre}: {len(elementos)} piezas")


# ------------------------------------------------------------------ trineo (mira hacia +z; 1 unidad = 1/16 de bloque)
# Se dibuja a escala 1/2 (el Java lo agranda x2): el trineo mide ~3 bloques de largo.
T = []
# Patines dorados con la punta enroscada delante.
for x in (1.0, 13.5):
    T.append(cubo((x, 0, -7), (x + 1.5, 1, 20), "oro"))
    T.append(cubo((x, 1, 19), (x + 1.5, 5, 20.5), "oro"))
    T.append(cubo((x, 5, 16.5), (x + 1.5, 6.2, 20.5), "oro"))
    T.append(cubo((x, 3.2, 16.5), (x + 1.5, 5, 17.6), "oro"))
    T.append(cubo((x, -0.2, -8.5), (x + 1.5, 1.6, -7), "oro", ("x", -22.5, (x, 0, -7))))
    for z in (-3, 5, 13):
        T.append(cubo((x + 0.25, 1, z), (x + 1.25, 3, z + 1), "oro_osc"))
# Caja del trineo: suelo, laterales curvos, frente alto y respaldo.
T.append(cubo((1.5, 3, -5), (14.5, 4, 14), "rojo_osc"))
for x0, x1 in ((1, 2.5), (13.5, 15)):
    T.append(cubo((x0, 3, -5), (x1, 9, 12), "rojo"))
    T.append(cubo((x0, 9, -5), (x1, 13, 2), "rojo"))
    T.append(cubo((x0, 3, 12), (x1, 7, 15), "rojo"))
    T.append(cubo((x0 - 0.2, 9, -5), (x1 + 0.2, 9.8, 12), "oro"))  # moldura
    T.append(cubo((x0 - 0.2, 13, -5.2), (x1 + 0.2, 13.8, 2), "oro"))
T.append(cubo((1, 3, 14), (15, 8, 16), "rojo"))
T.append(cubo((1, 8, 13), (15, 11, 15), "rojo", ("x", 22.5, (8, 8, 14))))
T.append(cubo((0.8, 7.6, 15.6), (15.2, 8.4, 16.4), "oro"))
T.append(cubo((1, 3, -6.5), (15, 15, -5), "rojo"))
T.append(cubo((0.8, 15, -6.7), (15.2, 16, -4.8), "oro"))
T.append(cubo((2.5, 4, -5), (13.5, 6, 6), "rojo_osc"))       # asiento
T.append(cubo((2.5, 6, -5), (13.5, 7, 4), "cuero"))
# Papá Noel sentado.
T.append(cubo((4.5, 7, -3.5), (11.5, 15, 3), "rojo"))          # cuerpo
T.append(cubo((4.3, 9.5, -3.7), (11.7, 10.5, 3.2), "negro"))   # cinturón
T.append(cubo((7.2, 9.3, 3.1), (8.8, 10.7, 3.4), "oro"))       # hebilla
T.append(cubo((7.3, 10.5, 3), (8.7, 15, 3.3), "blanco"))       # ribete del abrigo
T.append(cubo((4.6, 7, 0), (7.4, 9, 9), "rojo"))               # piernas
T.append(cubo((8.6, 7, 0), (11.4, 9, 9), "rojo"))
T.append(cubo((4.5, 4, 8), (7.5, 9, 10.5), "negro"))           # botas
T.append(cubo((8.5, 4, 8), (11.5, 9, 10.5), "negro"))
T.append(cubo((4.3, 8.6, 7.8), (7.7, 9.4, 10.7), "blanco"))
T.append(cubo((8.3, 8.6, 7.8), (11.7, 9.4, 10.7), "blanco"))
for x0, x1 in ((2.6, 4.6), (11.4, 13.4)):                     # brazos sujetando las riendas
    T.append(cubo((x0, 11, -1), (x1, 14, 2), "rojo"))
    T.append(cubo((x0, 10, 2), (x1, 12, 7), "rojo"))
    T.append(cubo((x0 - 0.2, 9.8, 6.5), (x1 + 0.2, 12.2, 7.5), "blanco"))
    T.append(cubo((x0 + 0.2, 10.2, 7.5), (x1 - 0.2, 11.8, 9), "negro"))   # guantes
T.append(cubo((5, 15, -2.5), (11, 20, 2.5), "piel"))           # cabeza
T.append(cubo((4.6, 13, 1.6), (11.4, 17.5, 3.6), "blanco"))    # barba
T.append(cubo((5.6, 11.5, 2.6), (10.4, 13, 4), "blanco"))
T.append(cubo((6.2, 10.3, 3), (9.8, 11.5, 4.2), "blanco"))
T.append(cubo((5.2, 17, 2.4), (10.8, 18, 3), "blanco"))        # bigote
T.append(cubo((7.4, 17.4, 2.5), (8.6, 18.6, 3.4), "rosa"))     # nariz
T.append(cubo((6, 18.6, 2.45), (7, 19.4, 2.6), "negro"))       # ojos
T.append(cubo((9, 18.6, 2.45), (10, 19.4, 2.6), "negro"))
T.append(cubo((4.6, 19.5, -3), (11.4, 21, 3), "blanco"))       # gorro
T.append(cubo((5.5, 21, -2.5), (10.5, 23.5, 2), "rojo"))
T.append(cubo((6.5, 23.5, -3.5), (9.5, 25.5, 0), "rojo", ("x", -22.5, (8, 23.5, -1))))
T.append(cubo((6.7, 23, -6), (9.3, 25.6, -3.4), "blanco"))     # pompón
# Saco de regalos detrás, con regalos asomando.
T.append(cubo((3, 4, -15), (13, 15, -6.5), "saco"))
T.append(cubo((4, 15, -14), (12, 17, -7.5), "saco_osc"))
T.append(cubo((6.5, 17, -12), (9.5, 18.5, -9.5), "oro"))      # atadura
T.append(cubo((3.5, 16, -14.5), (7.5, 21, -10.5), "verde", ("y", 22.5, (5.5, 18, -12.5))))
T.append(cubo((5.2, 16, -14.6), (5.8, 21.2, -10.4), "oro", ("y", 22.5, (5.5, 18, -12.5))))
T.append(cubo((8.5, 16, -11), (12.5, 20, -7), "azul", ("y", -22.5, (10.5, 18, -9))))
T.append(cubo((10.2, 16, -11.1), (10.8, 20.2, -6.9), "plata", ("y", -22.5, (10.5, 18, -9))))
T.append(cubo((9, 17, -15.5), (12, 23, -12.5), "morado"))
T.append(cubo((8.8, 21, -15.7), (12.2, 21.8, -12.3), "amarillo"))
# Farolillo colgado del frente.
T.append(cubo((7.6, 11, 16), (8.4, 15, 17), "oro_osc"))
T.append(cubo((6.8, 13, 16.5), (9.2, 16, 19), "amarillo"))
guardar("trineo", T, {"gui": {"rotation": [25, 135, 0], "translation": [0, -2, 0], "scale": [0.4, 0.4, 0.4]}})


# ------------------------------------------------------------------ reno galopando (mira hacia +z), escala 1/2
def reno(nariz, recogido=False):
    """recogido=False: patas estiradas (fase de vuelo del galope); True: patas recogidas bajo el cuerpo."""
    R = []
    R.append(cubo((4, 11, -4), (12, 18, 9), "marron"))            # cuerpo
    R.append(cubo((4.5, 10.4, -3), (11.5, 11.4, 8), "crema"))      # tripa
    R.append(cubo((5, 16.5, 7), (11, 19, 11), "marron"))           # pecho
    R.append(cubo((5.2, 12, 8.5), (10.8, 16.5, 11), "crema"))      # pechera clara
    # Cuello e inclinado hacia delante y cabeza.
    R.append(cubo((6, 16, 8), (10, 24, 12), "marron", ("x", 22.5, (8, 16, 10))))
    R.append(cubo((5.5, 22, 13), (10.5, 27, 19), "marron"))       # cabeza
    R.append(cubo((6.2, 21.5, 18.5), (9.8, 25, 23), "marron_claro"))  # hocico
    R.append(cubo((6.8, 23.2, 22.8), (9.2, 25.4, 24.4), nariz))    # nariz
    R.append(cubo((5.3, 25, 16.5), (6.2, 26, 17.6), "negro"))      # ojos
    R.append(cubo((9.8, 25, 16.5), (10.7, 26, 17.6), "negro"))
    R.append(cubo((3.5, 25.5, 14), (5.5, 27, 15.5), "marron_osc", ("z", 22.5, (5.5, 26, 15))))   # orejas
    R.append(cubo((10.5, 25.5, 14), (12.5, 27, 15.5), "marron_osc", ("z", -22.5, (10.5, 26, 15))))
    # Astas ramificadas.
    for s in (-1, 1):
        x = 8 + s * 2.2
        R.append(cubo((x - 0.6, 27, 14.4), (x + 0.6, 31.5, 15.6), "marron_osc", ("z", -22.5 * s, (x, 27, 15))))
        R.append(cubo((x + s * 1.2 - 0.5, 29, 15), (x + s * 1.2 + 0.5, 31.5, 16), "marron_osc", ("x", 22.5, (x, 29, 15.5))))
        R.append(cubo((x + s * 2.6 - 0.5, 29.5, 13.6), (x + s * 2.6 + 0.5, 31.8, 14.6), "marron_osc", ("z", -22.5 * s, (x + s * 2.6, 29.5, 14))))
        R.append(cubo((min(x, x + s * 3.4), 29.6, 14.4), (max(x, x + s * 3.4), 30.4, 15.4), "marron_osc"))
    # Patas al galope. Estiradas: las de delante hacia delante y las de atrás hacia atrás.
    # Recogidas: las de delante dobladas hacia atrás y las de atrás hacia delante, bajo la tripa.
    # Las dos poses se alternan desde el servidor y parece que galopa.
    giro_del, giro_tras = (22.5, -22.5) if recogido else (-45, 45)
    for k, x0 in enumerate((4.6, 9.4)):
        # En la pose recogida, una pata de cada par va un poco más doblada (galope asimétrico).
        gd = giro_del if not recogido else (22.5 if k == 0 else 45)
        gt = giro_tras if not recogido else (-22.5 if k == 0 else -45)
        R.append(cubo((x0, 3, 6), (x0 + 2, 12, 8), "marron", ("x", gd, (x0 + 1, 12, 7))))
        R.append(cubo((x0 - 0.1, 2, 6), (x0 + 2.1, 3.5, 8.2), "marron_osc", ("x", gd, (x0 + 1, 12, 7))))
        R.append(cubo((x0, 3, -3), (x0 + 2, 12, -1), "marron", ("x", gt, (x0 + 1, 12, -2))))
        R.append(cubo((x0 - 0.1, 2, -3.2), (x0 + 2.1, 3.5, -1), "marron_osc", ("x", gt, (x0 + 1, 12, -2))))
    R.append(cubo((7, 16, -6), (9, 19, -4), "blanco", ("x", -22.5, (8, 17, -4))))  # cola
    # Arnés rojo con cascabel dorado.
    R.append(cubo((3.8, 13, 5), (12.2, 18.4, 6.5), "rojo"))
    R.append(cubo((5.6, 18.5, 10.5), (10.4, 20, 12.2), "rojo"))
    R.append(cubo((7, 16.6, 11.4), (9, 18.6, 13), "oro"))
    R.append(cubo((3.7, 17.6, -3), (12.3, 18.5, 5), "rojo_osc"))  # silla
    return R


guardar("reno", reno("negro"), {"gui": {"rotation": [20, 135, 0], "translation": [0, -4, 0], "scale": [0.45, 0.45, 0.45]}})
guardar("rudolph", reno("nariz"), {"gui": {"rotation": [20, 135, 0], "translation": [0, -4, 0], "scale": [0.45, 0.45, 0.45]}})
guardar("reno_b", reno("negro", True))
guardar("rudolph_b", reno("nariz", True))

# ------------------------------------------------------------------ regalos (caja 12x9x12 con lazo y moño)
REGALOS = [("rojo", "oro"), ("verde", "blanco"), ("azul", "plata"), ("morado", "amarillo"), ("blanco", "rojo")]
for i, (c, l) in enumerate(REGALOS):
    G = [cubo((2, 0, 2), (14, 9, 14), c),
         cubo((1.6, 7.6, 1.6), (14.4, 10, 14.4), c),                 # tapa
         cubo((7, -0.05, 1.5), (9, 10.1, 14.5), l),                  # cintas
         cubo((1.5, -0.05, 7), (14.5, 10.1, 9), l),
         cubo((6.6, 10, 6.6), (9.4, 11.6, 9.4), l),                  # nudo
         cubo((3, 10.2, 7.2), (7, 13.4, 8.8), l, ("z", 45, (7, 10.6, 8))),     # lazadas
         cubo((9, 10.2, 7.2), (13, 13.4, 8.8), l, ("z", -45, (9, 10.6, 8))),
         cubo((7.2, 10.2, 3), (8.8, 13, 7), l, ("x", -45, (8, 10.6, 7))),
         cubo((7.2, 10.2, 9), (8.8, 13, 13), l, ("x", 45, (8, 10.6, 9))),
         cubo((5.5, 4, 13.95), (10.5, 8, 14.5), "crema"),            # tarjeta
         ]
    guardar(f"regalo_{i}", G)

# ------------------------------------------------------------------ estrella (de frente hacia +z)
E = [caja(8, 8, 8, 5, 5, 3, "oro"),
     caja(8, 13, 8, 2.6, 5, 2, "amarillo"),
     caja(8, 3.8, 8, 2.6, 3.6, 2, "oro"),
     ]
for ang in (-45, 45):
    E.append(cubo((8 - 1.3, 8, 7), (8 + 1.3, 15, 9), "amarillo", ("z", ang, (8, 8, 8))))
# Puntas laterales (horizontales) y diagonales de abajo.
E.append(cubo((1, 8.7, 7), (15, 11.3, 9), "amarillo"))
E.append(cubo((3.5, 2, 7.2), (6, 8, 8.8), "oro", ("z", -22.5, (6, 8, 8))))
E.append(cubo((10, 2, 7.2), (12.5, 8, 8.8), "oro", ("z", 22.5, (10, 8, 8))))
E.append(caja(8, 9, 8, 3.2, 3.2, 3.6, "blanco"))
guardar("estrella", E)

# ------------------------------------------------------------------ bolas del árbol
for i, c in enumerate(["rojo", "oro", "azul", "plata", "morado", "verde"]):
    B = [caja(8, 7, 8, 8, 8, 8, c), caja(8, 7, 8, 9.2, 5.6, 5.6, c), caja(8, 7, 8, 5.6, 9.2, 5.6, c),
         caja(8, 7, 8, 5.6, 5.6, 9.2, c), caja(8, 11.8, 8, 2.6, 1.6, 2.6, "oro_osc"), caja(8, 13, 8, 1, 1.4, 0.4, "oro_osc"),
         caja(8, 7, 8, 9.3, 1.2, 9.3, "blanco" if c != "plata" else "rojo")]
    guardar(f"bola_{i}", B)

# ------------------------------------------------------------------ gorro de Navidad (punta caída y pompón)
gorro = [cubo((2.6, 0, 2.6), (13.4, 2.8, 13.4), "blanco"),
         cubo((3.4, 2.8, 3.4), (12.6, 6.2, 12.6), "rojo", sin=("down",)),
         cubo((4.4, 6.2, 4.4), (11.6, 9, 11.6), "rojo", sin=("down",)),
         cubo((5.4, 9, 5.8), (10.6, 11.2, 11.4), "rojo", sin=("down",)),
         cubo((6.2, 10.8, 7.4), (9.8, 13, 11.6), "rojo", ("x", -22.5, (8, 11, 9.5))),
         cubo((6.8, 10.6, 11.2), (9.2, 12.6, 14.4), "rojo_osc", ("x", -45, (8, 12, 11.5))),
         cubo((7.1, 8.4, 13.4), (8.9, 10.6, 15.4), "rojo_osc"),
         cubo((6.2, 6.4, 12.9), (9.8, 9.6, 16.1), "blanco"),        # pompón colgando
         cubo((6.6, 6, 13.3), (9.4, 10, 15.7), "blanco"),
         ]
guardar("gorro_navidad", gorro, {"head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}})

# ------------------------------------------------------------------ saco de Papá Noel (a la espalda; base en y=0)
S = [cubo((3, 0, 4), (13, 12, 12), "saco"),
     cubo((2.4, 2, 3.4), (13.6, 10, 12.6), "saco"),
     cubo((4, 12, 5), (12, 14, 11), "saco_osc"),
     cubo((6, 14, 6.5), (10, 15.2, 9.5), "oro"),                   # atadura
     cubo((4.2, 13, 5.5), (8.2, 18, 9.5), "rojo", ("y", 22.5, (6.2, 15, 7.5))),
     cubo((5.9, 13, 5.4), (6.5, 18.2, 9.6), "oro", ("y", 22.5, (6.2, 15, 7.5))),
     cubo((8.5, 13.5, 7), (12, 17, 10.5), "verde", ("y", -22.5, (10, 15, 8.7))),
     cubo((10, 13.5, 6.9), (10.6, 17.2, 10.6), "blanco", ("y", -22.5, (10, 15, 8.7))),
     cubo((7, 14.5, 3.8), (9.4, 21, 6.2), "rojo", ("x", -22.5, (8, 15, 5))),   # bastón de caramelo
     cubo((7.1, 19.5, 3.9), (9.3, 20.5, 6.1), "blanco", ("x", -22.5, (8, 15, 5))),
     cubo((7.1, 17, 3.9), (9.3, 18, 6.1), "blanco", ("x", -22.5, (8, 15, 5))),
     cubo((3.5, 5, 11.9), (12.5, 6.2, 12.8), "saco_osc"),          # costura
     cubo((1.6, 4, 7), (2.6, 13, 9), "cuero"),                     # correas
     cubo((13.4, 4, 7), (14.4, 13, 9), "cuero"),
     ]
guardar("saco_papanoel", S)

# ------------------------------------------------------------------ Papá Noel: barba con gorro y panza
# Van sobre el comerciante de Papá Noel. El punto (8, 8, 8) es su cuello; la cara mira hacia -z.
# La panza va debajo de los brazos cruzados (de 2 a 13 px bajo el cuello).
# La cabeza del aldeano ocupa x 4..12, y 8..18, z 4..12 (la nariz sobresale por delante hasta z = 2).
B = [cubo((3.4, 2.5, 0.6), (12.6, 11, 4.4), "blanco"),               # barba
     cubo((4.2, 0.6, 1.0), (11.8, 2.6, 4.2), "blanco"),
     cubo((5.6, -1.4, 1.4), (10.4, 0.8, 4.0), "blanco"),
     cubo((3.0, 10.4, 0.2), (13.0, 12.0, 1.8), "blanco"),            # bigote
     cubo((2.6, 8.8, 0.6), (4.4, 11.0, 2.0), "blanco"),
     cubo((11.6, 8.8, 0.6), (13.4, 11.0, 2.0), "blanco"),
     cubo((3.2, 9, 3.8), (4.2, 15.5, 10.5), "blanco"),               # patillas
     cubo((11.8, 9, 3.8), (12.8, 15.5, 10.5), "blanco"),
     cubo((3.6, 9, 10.2), (12.4, 14, 12.6), "blanco"),               # pelo de la nuca
     cubo((3.0, 17.2, 3.0), (13.0, 19.8, 13.0), "blanco"),           # gorro: borde de piel
     cubo((3.8, 19.6, 3.8), (12.2, 23.5, 12.2), "rojo"),
     cubo((5.0, 23.2, 5.4), (11.0, 26.5, 11.6), "rojo", ("x", 22.5, (8, 23.2, 8))),
     cubo((6.2, 25.5, 8.6), (9.8, 28.5, 12.6), "rojo", ("x", 45, (8, 25.5, 10))),
     cubo((6.0, 24.4, 14.2), (10.0, 28.4, 18.2), "blanco"),          # pompón (colgando atrás)
     ]
guardar("barba_papanoel", B)
P = [cubo((3.2, -5.5, 1), (12.8, 2.5, 5.2), "rojo"),              # panza
     cubo((4, -4.5, 0.2), (12, 1.5, 1.2), "rojo"),
     cubo((2.9, -2.6, 0.6), (13.1, -1, 5.4), "negro"),             # cinturón
     cubo((6.6, -3, -0.2), (9.4, -0.6, 0.8), "oro"),               # hebilla
     cubo((7.4, -2.3, -0.4), (8.6, -1.3, 0), "negro"),
     cubo((7.2, 2.4, 0.4), (8.8, 4.5, 1.6), "blanco"),              # piel blanca del abrigo
     cubo((7.2, -5.4, -0.1), (8.8, -3, 1.1), "blanco"),
     ]
guardar("panza_papanoel", P)

