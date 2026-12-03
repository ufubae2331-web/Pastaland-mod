#!/usr/bin/env python3
"""Genera las texturas de la Bola de Navidad de colección (una por año, 2026-2035).

Cada textura es una "skin" de 64x64 de la que solo se usa la cabeza: la bola es la cabeza de jugador que se
puede colocar como adorno. Arriba lleva el casquillo dorado; los lados, una franja y una estrella.
"""
import colorsys
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent / "src/main/resourcepack/assets/pastaland/textures/entity"

# Tono (0-1) de cada año: rojo, azul, morado, verde, dorado, turquesa, rosa, naranja, plateado, granate.
TONOS = {2026: (0.0, 0.85), 2027: (0.6, 0.8), 2028: (0.78, 0.7), 2029: (0.36, 0.75), 2030: (0.12, 0.85),
         2031: (0.5, 0.75), 2032: (0.92, 0.6), 2033: (0.07, 0.9), 2034: (0.6, 0.08), 2035: (0.98, 0.8)}

ORO = (232, 186, 58, 255)
ORO_OSCURO = (168, 120, 30, 255)
BLANCO = (250, 250, 245, 255)

# Caras de la cabeza en la skin (x, y de la esquina; 8x8 cada una).
ARRIBA, ABAJO = (8, 0), (16, 0)
LADOS = [(0, 8), (8, 8), (16, 8), (24, 8)]  # derecha, frente, izquierda, atrás

def color(tono, sat, luz):
    r, g, b = colorsys.hls_to_rgb(tono, luz, sat)
    return int(r * 255), int(g * 255), int(b * 255), 255


def generar(ano):
    tono, sat = TONOS[ano]
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()
    for (cx, cy) in LADOS:
        for x in range(8):
            for y in range(8):
                # Sombreado de esfera: más claro arriba a la izquierda, más oscuro en los bordes.
                dx, dy = (x - 3.5) / 3.5, (y - 3.5) / 3.5
                luz = 0.52 - 0.16 * (dx * dx + dy * dy) - 0.06 * dy + 0.04 * (-dx)
                px[cx + x, cy + y] = color(tono, sat, max(0.15, min(0.8, luz)))
        # Brillo.
        px[cx + 2, cy + 2] = BLANCO
        px[cx + 2, cy + 3] = color(tono, sat, 0.8)
        px[cx + 3, cy + 2] = color(tono, sat, 0.8)
        # Franja dorada y estrella pequeña.
        for x in range(8):
            px[cx + x, cy + 5] = ORO
            px[cx + x, cy + 0] = ORO_OSCURO
        px[cx + 5, cy + 2] = BLANCO
        px[cx + 4, cy + 3] = BLANCO
        px[cx + 6, cy + 3] = BLANCO
        px[cx + 5, cy + 3] = ORO
        px[cx + 5, cy + 4] = BLANCO
    # Casquillo dorado arriba, con la anilla en el centro.
    ax, ay = ARRIBA
    for x in range(8):
        for y in range(8):
            borde = x in (0, 7) or y in (0, 7)
            px[ax + x, ay + y] = ORO_OSCURO if borde else ORO
    for (x, y) in [(3, 3), (4, 3), (3, 4), (4, 4)]:
        px[ax + x, ay + y] = (120, 90, 20, 255)
    # Abajo, del color de la bola y más oscuro.
    bx, by = ABAJO
    for x in range(8):
        for y in range(8):
            px[bx + x, by + y] = color(tono, sat, 0.28)
    RAIZ.mkdir(parents=True, exist_ok=True)
    img.save(RAIZ / f"bola_{ano}.png")


for a in TONOS:
    generar(a)
print("Bolas generadas:", ", ".join(str(a) for a in TONOS))
