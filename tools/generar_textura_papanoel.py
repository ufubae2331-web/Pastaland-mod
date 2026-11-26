#!/usr/bin/env python3
"""Genera la textura de Papá Noel para el comerciante ambulante (modelo de aldeano, 64x64).

Dibujo original píxel a píxel sobre la plantilla UV del modelo de aldeano; no usa
ninguna textura de Mojang. Uso:  python3 tools/generar_textura_papanoel.py
"""
import random
from pathlib import Path
from PIL import Image

SALIDA = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets/minecraft/textures/entity/wandering_trader.png"
rnd = random.Random(2512)

ROJO = (196, 30, 36)
ROJO_OSCURO = (150, 18, 26)
BLANCO = (244, 244, 240)
BLANCO_SOMBRA = (214, 218, 222)
PIEL = (233, 178, 146)
PIEL_SOMBRA = (214, 152, 122)
MEJILLA = (226, 128, 118)
NEGRO = (32, 28, 30)
ORO = (240, 196, 60)
OJO = (40, 60, 120)

img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = img.load()


def variar(c, a=10):
    d = rnd.randint(-a, a)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def rect(x0, y0, x1, y1, color, ruido=8):
    for x in range(x0, x1):
        for y in range(y0, y1):
            px[x, y] = variar(color, ruido)


def punto(x, y, color):
    px[x, y] = tuple(color) + (255,)


def caja(u, v, w, h, d):
    """Devuelve las caras (x0, y0, x1, y1) de una caja según la convención UV de Minecraft."""
    return {
        "arriba": (u + d, v, u + d + w, v + d),
        "abajo": (u + d + w, v, u + d + 2 * w, v + d),
        "der": (u, v + d, u + d, v + d + h),
        "frente": (u + d, v + d, u + d + w, v + d + h),
        "izq": (u + d + w, v + d, u + 2 * d + w, v + d + h),
        "atras": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def lados(c):
    return [c["der"], c["frente"], c["izq"], c["atras"]]


# ---- Cabeza (0,0) 8x10x8: cara, pelo y barba blancos ----------------------------------
cab = caja(0, 0, 8, 10, 8)
rect(*cab["arriba"], ROJO)
rect(*cab["abajo"], BLANCO, 6)
for (x0, y0, x1, y1) in lados(cab):
    rect(x0, y0, x1, y1, PIEL, 5)            # base piel
    rect(x0, y0, x1, y0 + 3, ROJO)            # gorro
    rect(x0, y0 + 3, x1, y0 + 4, BLANCO, 4)   # borde de piel del gorro
# Pelo blanco a los lados y detrás
for k in ("der", "izq"):
    x0, y0, x1, y1 = cab[k]
    rect(x0, y0 + 4, x1, y1, BLANCO, 6)
    rect(x0 + 2, y0 + 4, x1 - 2, y0 + 6, PIEL_SOMBRA, 4)  # oreja
x0, y0, x1, y1 = cab["atras"]
rect(x0, y0 + 4, x1, y1, BLANCO, 6)
# Cara
x0, y0, x1, y1 = cab["frente"]   # (8,8)-(16,18)
rect(x0, y0 + 4, x1, y0 + 5, BLANCO, 3)          # cejas
punto(x0 + 3, y0 + 4, PIEL); punto(x0 + 4, y0 + 4, PIEL)
punto(x0 + 1, y0 + 5, BLANCO); punto(x0 + 2, y0 + 5, OJO)   # ojos
punto(x0 + 5, y0 + 5, OJO); punto(x0 + 6, y0 + 5, BLANCO)
punto(x0 + 1, y0 + 6, MEJILLA); punto(x0 + 6, y0 + 6, MEJILLA)  # mejillas
rect(x0, y0 + 7, x1, y1, BLANCO, 6)              # bigote y barba
rect(x0 + 3, y0 + 8, x0 + 5, y0 + 9, NEGRO, 3)   # boca
rect(x0 + 2, y0 + 7, x0 + 6, y0 + 8, BLANCO_SOMBRA, 3)  # sombra del bigote

# ---- Nariz (24,0) 2x4x2: nariz sonrosada --------------------------------------------
for f in caja(24, 0, 2, 4, 2).values():
    rect(*f, MEJILLA, 5)

# ---- Capa exterior de la cabeza (32,0): gorro abullonado y barba con volumen ----------
gor = caja(32, 0, 8, 10, 8)
rect(*gor["arriba"], ROJO)
for (x0, y0, x1, y1) in lados(gor):
    rect(x0, y0, x1, y0 + 2, ROJO)
    rect(x0, y0 + 2, x1, y0 + 3, ROJO_OSCURO, 5)
    rect(x0, y0 + 3, x1, y0 + 4, BLANCO, 4)   # banda de piel blanca
x0, y0, x1, y1 = gor["atras"]                 # punta del gorro cayendo por detrás
rect(x0 + 2, y0 + 4, x1 - 2, y0 + 7, ROJO)
rect(x0 + 3, y0 + 7, x1 - 3, y0 + 9, BLANCO, 3)   # pompón
x0, y0, x1, y1 = gor["frente"]
rect(x0, y0 + 8, x1, y1, BLANCO, 5)           # barba con volumen
rect(x0 + 1, y1 - 1, x1 - 1, y1, BLANCO_SOMBRA, 4)

# ---- Cuerpo (16,20) 8x12x6 ----------------------------------------------------------
for f in caja(16, 20, 8, 12, 6).values():
    rect(*f, ROJO)

# ---- Abrigo (0,38) 8x20x6 -----------------------------------------------------------
abr = caja(0, 38, 8, 20, 6)
rect(*abr["arriba"], ROJO)
rect(*abr["abajo"], BLANCO, 4)
for (x0, y0, x1, y1) in lados(abr):
    rect(x0, y0, x1, y1, ROJO)
    rect(x0, y0, x1, y0 + 1, ROJO_OSCURO, 5)
    rect(x0, y0 + 8, x1, y0 + 10, NEGRO, 4)       # cinturón
    rect(x0, y1 - 3, x1, y1, BLANCO, 5)           # borde de piel
x0, y0, x1, y1 = abr["frente"]                    # (6,44)-(14,64)
rect(x0 + 3, y0, x0 + 5, y1, BLANCO, 4)           # franja central de piel
rect(x0 + 2, y0 + 8, x0 + 6, y0 + 10, ORO, 6)     # hebilla
rect(x0 + 3, y0 + 8, x0 + 5, y0 + 10, NEGRO, 3)
for y in (y0 + 3, y0 + 13, y0 + 16):              # botones
    punto(x0 + 4, y, NEGRO)

# ---- Piernas (0,22) 4x12x4: pantalón rojo y botas negras ----------------------------
pie = caja(0, 22, 4, 12, 4)
for f in pie.values():
    rect(*f, ROJO_OSCURO)
for (x0, y0, x1, y1) in lados(pie):
    rect(x0, y1 - 4, x1, y1, NEGRO, 4)
rect(*pie["abajo"], NEGRO, 4)

# ---- Brazos (44,22) 4x8x4 y antebrazos cruzados (40,38) 8x4x4 -----------------------
bra = caja(44, 22, 4, 8, 4)
for f in bra.values():
    rect(*f, ROJO)
for (x0, y0, x1, y1) in lados(bra):
    rect(x0, y1 - 2, x1, y1, BLANCO, 4)           # puños de piel
ant = caja(40, 38, 8, 4, 4)
for f in ant.values():
    rect(*f, ROJO)
x0, y0, x1, y1 = ant["frente"]                    # (44,42)-(52,46)
rect(x0 + 1, y0, x0 + 2, y1, BLANCO, 3)
rect(x0 + 6, y0, x0 + 7, y1, BLANCO, 3)
rect(x0 + 2, y0, x0 + 6, y1, NEGRO, 4)            # guantes negros
x0, y0, x1, y1 = ant["arriba"]
rect(x0 + 2, y0, x0 + 6, y1, NEGRO, 4)

SALIDA.parent.mkdir(parents=True, exist_ok=True)
img.save(SALIDA)
print("Textura guardada en", SALIDA)
