#!/usr/bin/env python3
"""Modelos 3D del mate, el termo y la yerba (estilo "mueble de bloque" con piezas gruesas y detalles).

Dibujo original. Cada objeto usa una textura "atlas" de 16x16 con zonas de color; cada cara del modelo toma
su color de una zona. Las variantes del mate (vacío, con yerba, cebado, quemado, lavado) cambian solo el
color de la yerba. Se llama desde generar_mate.py.
"""
import json
import random
from pathlib import Path
from PIL import Image

rnd = random.Random(7)


def ruido(c, a=6):
    d = rnd.randint(-a, a)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def zona(px, x0, y0, x1, y1, color, a=6, grad=0):
    """Rellena una zona; grad>0 oscurece hacia abajo (da volumen)."""
    for y in range(y0, y1):
        f = 1 - grad * (y - y0) / max(1, y1 - y0 - 1)
        for x in range(x0, x1):
            px[x, y] = ruido(tuple(int(v * f) for v in color), a)


def caras(uv, sin=()):
    return {d: {"uv": uv, "texture": "#t"} for d in ("north", "south", "east", "west", "up", "down") if d not in sin}


def elem(desde, hasta, uv, sin=(), rot=None, uv_lados=None, uv_arriba=None):
    e = {"from": desde, "to": hasta, "faces": caras(uv, sin)}
    if uv_lados:
        for d in ("north", "south", "east", "west"):
            if d in e["faces"]:
                e["faces"][d]["uv"] = uv_lados
    if uv_arriba and "up" in e["faces"]:
        e["faces"]["up"]["uv"] = uv_arriba
    if rot:
        e["rotation"] = rot
    return e


# ------------------------------------------------------------------ MATE
# Zonas del atlas del mate (en píxeles de la textura 16x16 = unidades UV 0-16)
M_CALABAZA = [0, 0, 8, 8]      # cuerpo (degradado)
M_OSCURO = [8, 0, 12, 4]       # pie y sombra
M_CLARO = [12, 0, 16, 4]       # brillo
M_METAL = [8, 4, 12, 8]        # virola y bombilla
M_METAL2 = [12, 4, 16, 8]      # metal oscuro
M_YERBA = [0, 8, 6, 14]        # yerba
M_BOCA = [6, 8, 10, 12]        # interior

COLOR_YERBA = {
    "mate_vacio": (60, 36, 22),
    "mate_yerba": (112, 156, 58),
    "mate_cebado": (58, 106, 38),
    "mate_quemado": (66, 58, 30),
    "mate_lavado": (170, 174, 102),
}


def atlas_mate(yerba):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    zona(px, 0, 0, 8, 8, (150, 96, 54), 7, grad=0.3)
    zona(px, 8, 0, 12, 4, (92, 56, 30), 5)
    zona(px, 12, 0, 16, 4, (188, 132, 84), 5)
    zona(px, 8, 4, 12, 8, (214, 218, 224), 5)
    zona(px, 12, 4, 16, 8, (140, 144, 152), 5)
    zona(px, 0, 8, 6, 14, yerba, 10)
    zona(px, 6, 8, 10, 12, (46, 28, 16), 3)
    return img


def modelo_mate(textura, cebado):
    els = [
        elem([6, 0, 6], [10, 1, 10], M_OSCURO),                                   # pie
        elem([4.5, 1, 4.5], [11.5, 2.5, 11.5], M_CALABAZA),                      # base
        elem([3.5, 2.5, 3.5], [12.5, 6.5, 12.5], M_CALABAZA),                    # panza (lo más ancho)
        elem([4, 6.5, 4], [12, 8, 12], M_CALABAZA),
        elem([4.75, 8, 4.75], [11.25, 9, 11.25], M_CALABAZA, sin=("up",)),       # cuello
        elem([3.4, 4.2, 3.4], [4.0, 5.4, 6.0], M_CLARO),                         # brillo
        elem([4.5, 9, 4.5], [11.5, 10, 11.5], M_METAL, uv_arriba=M_METAL),       # virola de metal
        elem([5.25, 9.4, 5.25], [10.75, 10.02, 10.75], M_YERBA, uv_arriba=M_YERBA),  # yerba
        # Bombilla: caño inclinado y boquilla
        elem([7.5, 8.5, 7.5], [8.5, 16, 8.5], M_METAL,
             rot={"angle": 22.5, "axis": "z", "origin": [8, 9, 8]}),
        elem([9.6, 15.0, 7.4], [11.6, 15.8, 8.6], M_METAL2,
             rot={"angle": 22.5, "axis": "z", "origin": [8, 9, 8]}),
    ]
    if cebado:  # gota de agua brillante sobre la yerba
        els.append(elem([6.2, 10.0, 6.2], [7.8, 10.12, 7.8], M_METAL2))
    return {
        "textures": {"t": textura, "particle": textura},
        "elements": els,
        "display": DISPLAY_TAZA,
    }


# Posiciones en mano, inventario, suelo y marco (se ajustan a ojo en el juego).
DISPLAY_TAZA = {
    "gui": {"rotation": [25, -40, 0], "translation": [0, -0.5, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    "head": {"translation": [0, 13, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 2], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2, 2], "scale": [0.45, 0.45, 0.45]},
    "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [-1.5, 5, -2], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 160, 0], "translation": [-1.5, 5, -2], "scale": [0.45, 0.45, 0.45]},
}

# ------------------------------------------------------------------ TERMO
T_CUERPO = [0, 0, 8, 12]       # verde con brillo vertical
T_METAL = [8, 0, 12, 4]
T_METAL2 = [12, 0, 16, 4]
T_ASA = [8, 4, 12, 8]
T_ROJO = [12, 4, 16, 8]
T_ETIQUETA = [8, 8, 16, 12]


def atlas_termo():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for x in range(0, 8):  # cilindro: claro en el centro, oscuro en los bordes
        luz = [0.72, 0.86, 1.0, 1.12, 1.12, 1.0, 0.86, 0.72][x]
        for y in range(0, 12):
            px[x, y] = ruido(tuple(min(255, int(v * luz)) for v in (56, 116, 66)), 4)
    zona(px, 8, 0, 12, 4, (210, 214, 220), 4)
    zona(px, 12, 0, 16, 4, (132, 136, 144), 4)
    zona(px, 8, 4, 12, 8, (38, 42, 46), 3)
    zona(px, 12, 4, 16, 8, (190, 42, 42), 5)
    zona(px, 8, 8, 16, 12, (232, 222, 196), 4)
    for x in range(9, 15):  # una franja verde en la etiqueta
        px[x, 10] = (56, 116, 66, 255)
    return img


def modelo_termo(textura, caliente):
    els = [
        elem([5, 0, 4], [11, 12, 12], T_CUERPO, uv_arriba=T_METAL),     # cuerpo (cruz de dos cajas = cilindro)
        elem([4, 0, 5], [12, 12, 11], T_CUERPO, uv_arriba=T_METAL),
        elem([4.9, -0.01, 4.9], [11.1, 1, 11.1], T_METAL2),              # base de metal
        elem([4.5, 4.5, 12.0], [11.5, 7.5, 12.1], T_ETIQUETA),           # etiqueta frontal
        elem([5, 12, 5], [11, 13.5, 11], T_METAL),                       # cuello de metal
        elem([5.5, 13.5, 5.5], [10.5, 15.5, 10.5], T_METAL2 if caliente else T_METAL),  # tapa
        elem([6.5, 15.5, 6.5], [9.5, 16, 9.5], T_METAL2),                # botón de la tapa
        elem([7.25, 13, 10.8], [8.75, 14, 12.4], T_METAL2),              # pico cebador (hacia delante)
        # Asa
        elem([11.5, 3, 7.25], [14, 4.5, 8.75], T_ASA),
        elem([12.5, 4.5, 7.25], [14, 10, 8.75], T_ASA),
        elem([11.5, 10, 7.25], [14, 11.5, 8.75], T_ASA),
    ]
    if caliente:  # franja roja de "agua caliente"
        els.append(elem([3.9, 10.5, 4.9], [12.1, 11.5, 11.1], T_ROJO))
        els.append(elem([4.9, 10.5, 3.9], [11.1, 11.5, 12.1], T_ROJO))
    return {"textures": {"t": textura, "particle": textura}, "elements": els, "display": DISPLAY_TERMO}


DISPLAY_TERMO = {
    "gui": {"rotation": [25, -40, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"scale": [0.8, 0.8, 0.8]},
    "head": {"translation": [0, 13, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, 1.5], "scale": [0.4, 0.4, 0.4]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, 1.5], "scale": [0.4, 0.4, 0.4]},
    "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [-1.5, 4, -2], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 160, 0], "translation": [-1.5, 4, -2], "scale": [0.4, 0.4, 0.4]},
}

# ------------------------------------------------------------------ YERBA (paquete)
Y_PAPEL = [0, 0, 8, 8]
Y_FRENTE = [8, 0, 16, 12]
Y_DOBLEZ = [0, 8, 8, 12]
Y_YERBA = [0, 12, 8, 16]


def atlas_yerba():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    zona(px, 0, 0, 8, 8, (214, 186, 140), 6)
    zona(px, 0, 8, 8, 12, (186, 156, 112), 5)
    zona(px, 0, 12, 8, 16, (112, 156, 58), 10)
    zona(px, 8, 0, 16, 12, (232, 208, 160), 5)        # frente del paquete
    zona(px, 8, 2, 16, 5, (182, 36, 40), 4)            # banda roja de la marca
    zona(px, 10, 3, 14, 4, (246, 240, 226), 2)         # letras
    zona(px, 10, 6, 14, 10, (70, 120, 44), 8)          # hoja verde
    zona(px, 11, 7, 13, 9, (130, 176, 70), 6)
    return img


def modelo_yerba(textura):
    els = [
        elem([4, 0, 5.5], [12, 10, 10.5], Y_PAPEL),
        elem([3.95, 0.5, 10.5], [12.05, 9.5, 10.55], Y_FRENTE, sin=("up", "down", "east", "west", "north")),  # frente
        elem([4.5, 10, 6], [11.5, 11.5, 10], Y_DOBLEZ),                 # doblez de arriba
        elem([5.5, 11.5, 7.25], [10.5, 12.25, 8.75], Y_DOBLEZ),
    ]
    return {"textures": {"t": textura, "particle": textura}, "elements": els, "display": DISPLAY_TAZA}


def generar(pack: Path, guardar_json):
    tex = pack / "assets/pastaland_mate/textures/item"
    tex.mkdir(parents=True, exist_ok=True)
    mod = pack / "assets/pastaland_mate/models/item"
    for nombre, color in COLOR_YERBA.items():
        atlas_mate(color).save(tex / f"{nombre}_3d.png")
        guardar_json(mod / f"{nombre}.json", modelo_mate(f"pastaland_mate:item/{nombre}_3d", nombre == "mate_cebado"))
    atlas_termo().save(tex / "termo_3d.png")
    guardar_json(mod / "termo.json", modelo_termo("pastaland_mate:item/termo_3d", False))
    guardar_json(mod / "termo_caliente.json", modelo_termo("pastaland_mate:item/termo_3d", True))
    atlas_yerba().save(tex / "yerba_3d.png")
    guardar_json(mod / "yerba.json", modelo_yerba("pastaland_mate:item/yerba_3d"))
