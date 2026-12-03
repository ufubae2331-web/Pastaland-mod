#!/usr/bin/env python3
"""Genera las texturas, modelos y recetas del mod PastaLand Mate.

- Texturas 16x16 dibujadas píxel a píxel (dibujo original): yerba, mate (vacío, con yerba, cebado,
  quemado, lavado), termo y termo caliente.
- Modelos de objeto y definiciones de objeto del paquete de recursos.
- Recetas del datapack. Sus resultados TIENEN que coincidir con Objetos.java (yerba(), mateVacio(), termoVacio()).

Uso:  python3 tools/generar_mate.py
"""
import json
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent
PACK = RAIZ / "src/main/resourcepack"
DATOS = RAIZ / "src/main/resources/data/pastaland_mate/recipe"
T = None


def lienzo():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def pintar(img, dibujo, paleta):
    """dibujo: 16 cadenas de 16 caracteres; cada carácter es una clave de la paleta ('.' = vacío)."""
    px = img.load()
    for y, fila in enumerate(dibujo):
        for x, ch in enumerate(fila):
            if ch != "." and ch in paleta:
                px[x, y] = paleta[ch] + (255,)
    return img


# Calabaza del mate (marrón), con bombilla plateada saliendo en diagonal.
MATE = [
    "............SS..",
    "...........Ss...",
    "..........Ss....",
    ".....bbbbSsbb...",
    "....bYYYYSYYYb..",
    "...bcYYYSYYYYcb.",
    "...bcccccccccdb.",
    "..bccmcccccccdb.",
    "..bcmccccccccdb.",
    "..bcmccccccccdb.",
    "..bccccccccccdb.",
    "...bccccccccdb..",
    "...bbcccccccbb..",
    ".....bbddddbb...",
    "......bbbbbb....",
    "................",
]
PAL_MATE = {
    "b": (62, 36, 20), "c": (139, 88, 50), "d": (104, 62, 34), "m": (176, 122, 76),
    "S": (196, 200, 206), "s": (138, 142, 150),
}
COPAS = {
    "mate_vacio": (88, 52, 30),       # boca vacía, oscura
    "mate_yerba": (106, 150, 56),     # yerba seca
    "mate_cebado": (64, 112, 40),     # yerba mojada, más oscura
    "mate_quemado": (70, 64, 34),     # yerba quemada
    "mate_lavado": (164, 170, 96),    # yerba lavada, pálida
}

# Termo verde con tapa plateada y asa.
TERMO = [
    ".....SSSSS......",
    ".....sSSSs......",
    ".....ggggg......",
    "....gGgggGg.....",
    "....gGggggghh...",
    "....gGggggg.h...",
    "....gGggggg.h...",
    "....gGggggg.h...",
    "....gGggggghh...",
    "....gGggggg.....",
    "....gGggggg.....",
    "....gGggggg.....",
    "....gGggggg.....",
    "....ggggggg.....",
    ".....sssss......",
    "................",
]
PAL_TERMO = {
    "g": (52, 108, 62), "G": (92, 160, 98), "S": (200, 204, 210), "s": (128, 132, 140), "h": (40, 44, 48),
}

# Paquete de yerba: bolsa de papel con etiqueta y yerba asomando.
YERBA = [
    "................",
    "....yyyyyyyy....",
    "...yYYYYYYYYy...",
    "...pppppppppp...",
    "...pPPPPPPPPp...",
    "...pPrrrrrrPp...",
    "...pPrwwwwrPp...",
    "...pPrrrrrrPp...",
    "...pPPPPPPPPp...",
    "...pPPggggPPp...",
    "...pPPgGGgPPp...",
    "...pPPggggPPp...",
    "...pPPPPPPPPp...",
    "...pppppppppp...",
    "....pppppppp....",
    "................",
]
PAL_YERBA = {
    "y": (88, 132, 46), "Y": (128, 170, 64), "p": (170, 138, 96), "P": (222, 196, 150),
    "r": (180, 36, 40), "w": (246, 240, 226), "g": (60, 110, 40), "G": (120, 168, 62),
}


# Ramita de yuyo: tallo y hojas. Cada yuyo cambia los colores (cedrón, menta, burrito).
YUYO = [
    "................",
    ".........hH.....",
    "........hHHh....",
    "...hH...hHh.....",
    "..hHHh...t..hH..",
    "...hHh..t..hHHh.",
    "....h.t.t...hHh.",
    ".......tt..t....",
    "..hHh...t.t.....",
    ".hHHHh..tt......",
    "..hHh..tt.......",
    "....tttt........",
    "......t.........",
    ".....t..........",
    "....t...........",
    "................",
]
YUYOS = {
    "yuyo_cedron": {"h": (120, 150, 48), "H": (168, 196, 72), "t": (110, 88, 46)},
    "yuyo_menta": {"h": (34, 130, 70), "H": (80, 196, 120), "t": (60, 110, 50)},
    "yuyo_burrito": {"h": (96, 120, 96), "H": (150, 172, 140), "t": (120, 96, 70)},
}


def guardar_json(ruta, datos):
    ruta.parent.mkdir(parents=True, exist_ok=True)
    ruta.write_text(json.dumps(datos, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def textura(nombre, img):
    ruta = PACK / f"assets/pastaland_mate/textures/item/{nombre}.png"
    ruta.parent.mkdir(parents=True, exist_ok=True)
    img.save(ruta)
    guardar_json(PACK / f"assets/pastaland_mate/models/item/{nombre}.json",
                 {"parent": "minecraft:item/handheld" if nombre.startswith("termo") else "minecraft:item/generated",
                  "textures": {"layer0": f"pastaland_mate:item/{nombre}"}})
    guardar_json(PACK / f"assets/pastaland_mate/items/{nombre}.json",
                 {"model": {"type": "minecraft:model", "model": f"pastaland_mate:item/{nombre}"}})


def main():
    for nombre, copa in COPAS.items():
        pal = dict(PAL_MATE)
        pal["Y"] = copa
        img = pintar(lienzo(), MATE, pal)
        if nombre == "mate_cebado":
            px = img.load()
            for (x, y) in [(6, 2), (7, 1), (6, 0)]:  # vapor
                px[x, y] = (235, 235, 235, 170)
        textura(nombre, img)
    textura("termo", pintar(lienzo(), TERMO, PAL_TERMO))
    # Termo con agua caliente: franja roja bajo la tapa para distinguirlo.
    caliente = [fila if i != 2 else fila.replace("ggggg", "rrrrr") for i, fila in enumerate(TERMO)]
    textura("termo_caliente", pintar(lienzo(), caliente, dict(PAL_TERMO, r=(196, 40, 40))))
    textura("yerba", pintar(lienzo(), YERBA, PAL_YERBA))
    for nombre, pal in YUYOS.items():
        textura(nombre, pintar(lienzo(), YUYO, pal))

    # Modelos 3D (sustituyen a los planos; las texturas planas quedan para el icono del mod).
    import sys
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import modelos_3d
    modelos_3d.generar(PACK, guardar_json)

    icono = pintar(lienzo(), MATE, dict(PAL_MATE, Y=COPAS["mate_cebado"])).resize((64, 64), Image.NEAREST)
    (RAIZ / "src/main/resources/assets/pastaland_mate").mkdir(parents=True, exist_ok=True)
    icono.save(RAIZ / "src/main/resources/assets/pastaland_mate/icon.png")
    icono.save(PACK / "pack.png")
    guardar_json(PACK / "pack.mcmeta", {"pack": {"description": "§aPastaLand§r · Mate 🧉", "pack_format": 75,
                                                 "min_format": 75, "max_format": 75}})

    # ---- Recetas (resultados idénticos a Objetos.java) ----
    def gris(t):
        return {"text": t, "color": "gray", "italic": False}

    def objeto(tipo, modelo, nombre, lore, max_stack=None):
        c = {
            "minecraft:custom_data": {"pastaland_mate": tipo},
            "minecraft:item_model": f"pastaland_mate:{modelo}",
            "minecraft:item_name": {"text": nombre},
            "minecraft:lore": lore,
            "!minecraft:food": {},
            "!minecraft:consumable": {},
        }
        if max_stack:
            c["minecraft:max_stack_size"] = max_stack
        return {"id": "minecraft:poisonous_potato", "components": c}

    yerba = objeto("yerba", "yerba", "Yerba mate", [gris("Mate en una mano y yerba en la otra: clic derecho")])
    mate = objeto("mate", "mate_vacio", "Mate", [gris("Sin yerba"), gris("Cárgalo: mate en una mano y yerba en la otra")], 1)
    termo = objeto("termo", "termo", "Termo", [gris("Vacío"), gris("Llénalo con clic derecho en el agua")], 1)

    for tipo, tiempo in (("smoking", 100), ("smelting", 200), ("campfire_cooking", 600)):
        guardar_json(DATOS / f"yerba_{tipo}.json", {"type": f"minecraft:{tipo}", "category": "food", "cookingtime": tiempo,
                                                    "experience": 0.1, "ingredient": "#minecraft:leaves", "result": yerba})
    guardar_json(DATOS / "mate.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                       "ingredients": ["minecraft:pumpkin", "minecraft:iron_nugget"], "result": mate})
    guardar_json(DATOS / "termo.json", {"type": "minecraft:crafting_shaped", "category": "misc",
                                        "key": {"I": "minecraft:iron_ingot", "G": "minecraft:glass"},
                                        "pattern": ["I", "G", "I"], "result": termo})
    print("Recursos del mate generados")


if __name__ == "__main__":
    main()
