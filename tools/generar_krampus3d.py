#!/usr/bin/env python3
"""Genera el modelo 3D animable del Krampus (jefe de la Pesadilla de Nochevieja).

El modelo se arma en el juego con varias entidades "item_display", una por hueso (cabeza, mandíbula,
lengua, brazos, piernas...). Cada hueso es un modelo de objeto del paquete de recursos; el servidor los
mueve y los gira para animarlo (respirar, caminar, rugir, atacar, caer del cielo...).

Genera:
- Texturas 64x64 dibujadas por código (pelo, piel, cuernos, garras, cadenas...).
- Un modelo de objeto por hueso + su definición en assets/pastaland/items/.
- El esqueleto (huesos, pivotes y giros base) en src/main/resources/assets/pastaland_eventos/krampus/esqueleto.json,
  que lee el mod para animarlo. Todo se define AQUÍ, en un solo sitio.

Unidades: bloques. El modelo mira hacia +Z. Mide unos 6,4 bloques de alto con los cuernos.
Uso:  python3 tools/generar_krampus3d.py
"""
import json
import math
import random
from pathlib import Path
from PIL import Image

RAIZ = Path(__file__).resolve().parent.parent
PACK = RAIZ / "src/main/resourcepack/assets/pastaland"
ESQUELETO = RAIZ / "src/main/resources/assets/pastaland_eventos/krampus/esqueleto.json"
# Para el mod del cliente: el modelo entero (huesos + cajas) y una sola textura con todas las de arriba.
MODELO_CLIENTE = RAIZ / "src/client/resources/assets/pastaland_eventos/krampus/modelo.json"
ATLAS = RAIZ / "src/client/resources/assets/pastaland_eventos/textures/entity/krampus.png"
TILE, COLUMNAS = 64, 8
ESCALA = 2.5          # 1 unidad de modelo = ESCALA/16 bloques (el mod vuelve a escalar por ESCALA)
U = 16.0 / ESCALA      # unidades de modelo por bloque
rnd = random.Random(1205)


# ---------------------------------------------------------------- texturas

def ruido(c, a):
    d = rnd.randint(-a, a)
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def mezcla(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def tex_pelo(base, claro, oscuro):
    """Pelo largo y sucio: mechones verticales con vetas claras y oscuras."""
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        tono = rnd.random()
        col = mezcla(oscuro, base, tono) if tono < 0.6 else mezcla(base, claro, (tono - 0.6) * 1.8)
        fase = rnd.randint(0, 63)
        for y in range(64):
            t = ((y + fase) % 16) / 16
            c = mezcla(col, oscuro, t * 0.55)
            px[x, y] = ruido(c, 9)
    # Mechones enredados en diagonal.
    for _ in range(90):
        x, y = rnd.randint(0, 63), rnd.randint(0, 63)
        c = claro if rnd.random() < 0.35 else oscuro
        for k in range(rnd.randint(3, 8)):
            px[(x + k // 3) % 64, (y + k) % 64] = ruido(c, 12)
    return img


def tex_piel(base, vena, arrugas=True):
    """Piel seca y cenicienta, con venas y grietas."""
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        for y in range(64):
            px[x, y] = ruido(base, 7)
    for _ in range(14):  # venas
        x, y = rnd.randint(0, 63), rnd.randint(0, 63)
        for _ in range(rnd.randint(8, 20)):
            px[x % 64, y % 64] = ruido(vena, 8)
            x += rnd.choice((-1, 0, 1))
            y += 1
    if arrugas:
        for y in range(2, 64, 5):
            for x in range(64):
                if rnd.random() < 0.55:
                    px[x, y] = mezcla(px[x, y], (0, 0, 0), 0.25)
    return img


def tex_cuerno():
    """Cuerno con anillos: bandas claras y oscuras, punta negra."""
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for y in range(64):
        banda = (y % 8) < 2
        base = (58, 46, 36) if banda else (104, 88, 70)
        if (y % 8) == 2:
            base = (132, 116, 92)
        for x in range(64):
            px[x, y] = ruido(base, 6)
    return img


def liso(c, a=6):
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        for y in range(64):
            px[x, y] = ruido(c, a)
    return img


def tex_ojo():
    """Ojo encendido: pupila de cabra horizontal sobre amarillo ardiente."""
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        for y in range(64):
            dx, dy = (x - 32) / 32, (y - 32) / 32
            r = math.hypot(dx, dy * 1.4)
            px[x, y] = mezcla((255, 236, 120), (220, 40, 10), min(1, r * 1.1))
            if abs(dy) < 0.16 and abs(dx) < 0.62:
                px[x, y] = (10, 0, 0, 255)
    return img


def tex_cadena():
    """Eslabones de hierro oxidado sobre fondo transparente."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()
    for y0 in range(0, 64, 16):
        for x in range(64):
            for y in range(y0, y0 + 16):
                borde_vert = y0 + 1 <= y <= y0 + 14 and (x % 64) in range(8, 16) or (x % 64) in range(48, 56)
                arco = (y - y0) in (1, 2, 13, 14) and 8 <= x < 56
                if borde_vert or arco:
                    c = (92, 88, 84) if rnd.random() < 0.7 else (110, 58, 30)
                    px[x, y] = ruido(c, 10)
        for x in range(26, 38):  # eslabón de lado
            for y in range(y0 + 4, y0 + 12):
                px[x, y] = ruido((70, 66, 62), 8)
    return img


def tex_mimbre():
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        for y in range(64):
            trenza = ((x // 4) + (y // 4)) % 2 == 0
            c = (120, 84, 44) if trenza else (84, 56, 28)
            if y % 4 == 0 or x % 4 == 0:
                c = (50, 32, 16)
            px[x, y] = ruido(c, 8)
    return img


def tex_abedul():
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for x in range(64):
        for y in range(64):
            c = (196, 190, 176)
            if rnd.random() < 0.12:
                c = (40, 36, 30)
            px[x, y] = ruido(c, 10)
    return img


def tex_media():
    """Medias a rayas rojas y blancas (de un niño que se portó mal...)."""
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    for y in range(64):
        c = (170, 24, 24) if (y // 8) % 2 == 0 else (220, 214, 200)
        for x in range(64):
            px[x, y] = ruido(c, 8)
    return img


TEXTURAS = {
    "pelo": lambda: tex_pelo((40, 30, 24), (92, 78, 64), (12, 9, 8)),
    "pelo2": lambda: tex_pelo((58, 48, 40), (120, 108, 94), (20, 16, 14)),
    "piel": lambda: tex_piel((78, 76, 72), (54, 28, 34)),
    "cara": lambda: tex_piel((60, 50, 46), (40, 14, 16)),
    "costilla": lambda: tex_piel((128, 120, 104), (90, 80, 70), arrugas=False),
    "cuerno": tex_cuerno,
    "pezuna": lambda: liso((22, 20, 22), 5),
    "garra": lambda: liso((16, 14, 12), 4),
    "diente": lambda: liso((214, 200, 150), 10),
    "lengua": lambda: tex_piel((150, 26, 36), (90, 8, 14), arrugas=False),
    "boca": lambda: liso((40, 4, 6), 6),
    "ojo": tex_ojo,
    "cadena": tex_cadena,
    "hierro": lambda: liso((70, 66, 64), 10),
    "mimbre": tex_mimbre,
    "abedul": tex_abedul,
    "cinta": lambda: liso((176, 16, 20), 8),
    "oro": lambda: liso((214, 170, 50), 14),
    "media": tex_media,
    "brasa": lambda: liso((150, 12, 6), 24),
}


# ---------------------------------------------------------------- geometría

def rot_x(a):
    c, s = math.cos(a), math.sin(a)
    return [[1, 0, 0], [0, c, -s], [0, s, c]]


def rot_y(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def rot_z(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def aplicar(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def euler_zyx(m):
    """Descompone m = Rz*Ry*Rx (lo que usa Minecraft para "x", "y", "z" de un elemento). Grados."""
    y = math.asin(max(-1, min(1, -m[2][0])))
    x = math.atan2(m[2][1], m[2][2])
    z = math.atan2(m[1][0], m[0][0])
    return [math.degrees(x), math.degrees(y), math.degrees(z)]


class Hueso:
    def __init__(self, nombre, padre, pivote, giro=(0, 0, 0), brilla=False, k=1.0):
        self.nombre, self.padre, self.pivote, self.giro, self.brilla, self.k = nombre, padre, pivote, giro, brilla, k
        self.cajas = []

    def caja(self, desde, hasta, tex, rot=None, origen=None, luz=0):
        """Caja en bloques relativa al pivote del hueso. rot = (x, y, z) en grados alrededor de origen."""
        k = self.k
        desde, hasta = [v * k for v in desde], [v * k for v in hasta]
        origen = None if origen is None else tuple(v * k for v in origen)
        self.cajas.append((desde, hasta, tex, rot, origen, luz))
        return self

    def espejo(self, desde, hasta, tex, rot=None, origen=None, luz=0):
        """La caja y su reflejo en X (izquierda y derecha)."""
        self.caja(desde, hasta, tex, rot, origen, luz)
        d2 = [-hasta[0], desde[1], desde[2]]
        h2 = [-desde[0], hasta[1], hasta[2]]
        r2 = None if rot is None else (rot[0], -rot[1], -rot[2])
        o2 = None if origen is None else (-origen[0], origen[1], origen[2])
        self.caja(d2, h2, tex, r2, o2, luz)
        return self


def segmentos(h, inicio, giro0, pasos, tex, largo, grosor0, grosor1, signo=1):
    """Una pieza curva (cuerno, cola) hecha de segmentos que se van girando poco a poco."""
    m = giro0
    p = list(inicio)
    n = len(pasos)
    for i, (dx, dy, dz) in enumerate(pasos):
        m = mul(m, mul(rot_z(math.radians(dz * signo)), mul(rot_y(math.radians(dy * signo)), rot_x(math.radians(dx)))))
        t = grosor0 + (grosor1 - grosor0) * i / max(1, n - 1)
        l = largo * (1 - 0.05 * i)
        h.caja([p[0] - t / 2, p[1], p[2] - t / 2], [p[0] + t / 2, p[1] + l + 0.02, p[2] + t / 2], tex,
               rot=tuple(euler_zyx(m)), origen=tuple(p))
        d = aplicar(m, [0, l, 0])
        p = [p[0] + d[0], p[1] + d[1], p[2] + d[2]]
    return p, m


def construir():
    H = []
    K = 1.25  # la cabeza, más grande que el resto

    pelvis = Hueso("pelvis", None, (0, 2.9, -0.45))
    pelvis.caja([-0.55, -0.35, -0.42], [0.55, 0.35, 0.38], "pelo")
    # Faldón de pelo colgando, enredado.
    pelvis.caja([-0.52, -0.8, 0.12], [0.52, -0.1, 0.44], "pelo", rot=(-12, 0, 0), origen=(0, -0.1, 0.3))
    pelvis.caja([-0.55, -0.85, -0.46], [0.55, -0.1, -0.18], "pelo", rot=(14, 0, 0), origen=(0, -0.1, -0.3))
    pelvis.espejo([0.4, -0.75, -0.35], [0.62, -0.1, 0.32], "pelo2", rot=(0, 0, 10), origen=(0.55, -0.1, 0))
    H.append(pelvis)

    # Cola larga de chivo con mechón en la punta (hueso aparte: el mod del cliente la balancea).
    cola = Hueso("cola", "pelvis", (0, 0.05, -0.42), giro=(-145, 0, 0))
    punta, m = segmentos(cola, (0, 0, 0), rot_x(0), [(0, 0, 0), (16, 0, 0), (20, 0, 0), (20, 0, 0), (16, 0, 0)], "pelo2", 0.26, 0.16, 0.07)
    cola.caja([punta[0] - 0.13, punta[1] - 0.1, punta[2] - 0.13], [punta[0] + 0.13, punta[1] + 0.38, punta[2] + 0.13], "pelo",
              rot=tuple(euler_zyx(m)), origen=tuple(punta))
    H.append(cola)

    torso = Hueso("torso", "pelvis", (0, 0.25, 0), giro=(38, 0, 0))
    torso.caja([-0.6, 0, -0.4], [0.6, 0.85, 0.36], "piel")
    for i, y in enumerate((0.18, 0.36, 0.54, 0.72)):  # costillas marcadas
        ancho = 0.5 - i * 0.02
        torso.caja([-ancho, y, 0.34], [ancho, y + 0.07, 0.43], "costilla")
    torso.caja([-0.04, 0.05, 0.35], [0.04, 0.85, 0.42], "costilla")
    torso.caja([-0.75, 0.75, -0.52], [0.75, 1.75, 0.46], "pelo")
    torso.caja([-0.97, 1.32, -0.64], [0.97, 2.08, 0.56], "pelo2")
    # Melena erizada sobre los hombros.
    torso.caja([-0.34, 1.86, -0.66], [0.34, 2.42, -0.06], "pelo", rot=(-28, 0, 0), origen=(0, 1.9, -0.4))
    torso.espejo([0.32, 1.8, -0.55], [0.82, 2.3, 0.15], "pelo", rot=(0, 0, -22), origen=(0.5, 1.85, 0))
    torso.espejo([0.7, 1.4, -0.4], [1.08, 1.95, 0.4], "pelo2", rot=(0, 0, -15), origen=(0.9, 1.6, 0))
    # Púas en la columna.
    for y in (0.55, 0.95, 1.35):
        torso.caja([-0.06, y, -0.78], [0.06, y + 0.14, -0.48], "cuerno", rot=(-35, 0, 0), origen=(0, y, -0.5))
    # Cadena cruzada al pecho con cascabeles.
    torso.caja([-0.05, -0.05, 0.47], [0.05, 2.15, 0.53], "cadena", rot=(0, 0, -38), origen=(0, 1.0, 0.5))
    for k, t in enumerate((0.3, 0.75, 1.2)):
        x = -math.sin(math.radians(-38)) * (t - 1.0) * -1
        y = 1.0 + math.cos(math.radians(38)) * (t - 1.0)
        torso.caja([x - 0.09, y - 0.18, 0.5], [x + 0.09, y, 0.66], "oro")
    # Canasta a la espalda (con unas piernas de niño asomando...) y sus correas.
    torso.caja([-0.78, 0.4, -1.5], [0.78, 1.85, -0.52], "mimbre")
    torso.caja([-0.86, 1.76, -1.58], [0.86, 1.94, -0.44], "mimbre")
    torso.caja([-0.7, 0.3, -1.42], [0.7, 0.42, -0.6], "mimbre")
    torso.espejo([0.38, 0.35, -0.56], [0.5, 1.95, -0.48], "cadena")
    torso.caja([-0.34, 1.8, -1.2], [-0.16, 2.7, -1.02], "media", rot=(-22, 0, 8), origen=(-0.25, 1.85, -1.1))
    torso.caja([-0.38, 2.64, -1.3], [-0.12, 2.8, -0.98], "pezuna", rot=(-22, 0, 8), origen=(-0.25, 1.85, -1.1))
    torso.caja([0.1, 1.8, -1.06], [0.28, 2.5, -0.88], "media", rot=(-8, 0, -14), origen=(0.19, 1.85, -0.97))
    torso.caja([0.08, 2.44, -1.14], [0.31, 2.6, -0.84], "pezuna", rot=(-8, 0, -14), origen=(0.19, 1.85, -0.97))
    # Un bracito asomando por el borde de la canasta.
    torso.caja([0.55, 1.6, -1.3], [0.68, 2.25, -1.17], "media", rot=(0, 0, -35), origen=(0.6, 1.8, -1.24))
    H.append(torso)

    cabeza = Hueso("cabeza", "torso", (0, 1.95, 0.32), giro=(-36, 0, 0), k=K)
    cabeza.caja([-0.27, -0.32, -0.26], [0.27, 0.15, 0.24], "pelo2")
    cabeza.caja([-0.36, 0.05, -0.36], [0.36, 0.62, 0.32], "cara")
    cabeza.caja([-0.39, 0.44, 0.2], [0.39, 0.6, 0.42], "cara")                    # cejas salientes
    cabeza.caja([-0.22, 0.04, 0.3], [0.22, 0.36, 0.9], "cara")                    # hocico largo de cabra
    cabeza.caja([-0.16, 0.2, 0.88], [0.16, 0.38, 0.98], "pezuna")                 # nariz
    cabeza.espejo([0.1, 0.24, 0.96], [0.14, 0.3, 0.99], "boca")                   # fosas
    cabeza.espejo([0.1, 0.36, 0.31], [0.3, 0.47, 0.35], "boca")                   # cuencas
    for x, z, l in ((0.17, 0.82, 0.26), (0.07, 0.86, 0.17), (0.18, 0.55, 0.2)):  # colmillos de arriba
        cabeza.espejo([x - 0.03, 0.06 - l, z - 0.03], [x + 0.03, 0.06, z + 0.03], "diente")
    cabeza.espejo([0.34, 0.34, -0.08], [0.78, 0.44, 0.1], "cara", rot=(0, 0, -28), origen=(0.34, 0.4, 0))  # orejas
    cabeza.caja([-0.42, 0.32, -0.5], [0.42, 0.74, 0.08], "pelo", rot=(-12, 0, 0), origen=(0, 0.5, -0.2))
    cabeza.espejo([0.3, -0.2, 0.05], [0.42, 0.3, 0.3], "pelo2")                   # patillas
    # Cuernos enormes y retorcidos: suben, se abren hacia atrás y la punta vuelve hacia delante.
    pasos = [(-8, 0, -16), (-16, 0, -8), (-18, 0, -6), (-16, 0, -4), (-12, 6, 0), (-8, 12, 6), (2, 12, 10), (12, 10, 12), (18, 8, 10)]
    segmentos(cabeza, (0.24, 0.56, 0.02), rot_z(math.radians(-30)), pasos, "cuerno", 0.3, 0.32, 0.06, signo=1)
    # El derecho está partido (de alguna pelea vieja): menos vueltas y una punta astillada.
    punta, m = segmentos(cabeza, (-0.24, 0.56, 0.02), rot_z(math.radians(30)), pasos[:6], "cuerno", 0.3, 0.32, 0.17, signo=-1)
    r = tuple(euler_zyx(m))
    for dx, dz, alto in ((-0.05, -0.04, 0.16), (0.04, 0.03, 0.1), (0.0, 0.05, 0.06)):  # astillas de la rotura
        cabeza.caja([punta[0] + dx - 0.035, punta[1], punta[2] + dz - 0.035], [punta[0] + dx + 0.035, punta[1] + alto, punta[2] + dz + 0.035],
                    "costilla", rot=r, origen=tuple(punta))
    # Melena larga cayendo por la nuca y barba de chivo.
    cabeza.caja([-0.36, -0.55, -0.55], [0.36, 0.55, -0.3], "pelo", rot=(18, 0, 0), origen=(0, 0.5, -0.4))
    cabeza.espejo([0.15, -0.6, -0.5], [0.4, 0.4, -0.2], "pelo2", rot=(14, 0, -10), origen=(0.3, 0.4, -0.35))
    H.append(cabeza)

    ojos = Hueso("ojos", "cabeza", (0, 0, 0), brilla=True, k=K)
    ojos.espejo([0.09, 0.34, 0.33], [0.32, 0.5, 0.375], "ojo", luz=15)
    ojos.espejo([0.06, 0.31, 0.31], [0.35, 0.53, 0.335], "brasa", luz=12)
    H.append(ojos)

    mand = Hueso("mandibula", "cabeza", (0, 0.06 * K, 0.34 * K), giro=(10, 0, 0), k=K)
    mand.caja([-0.19, -0.18, -0.02], [0.19, 0.0, 0.52], "cara")
    mand.caja([-0.15, -0.04, 0.0], [0.15, 0.01, 0.5], "boca")
    for x, z in ((0.15, 0.45), (0.06, 0.48), (0.15, 0.25)):
        mand.espejo([x - 0.025, -0.01, z - 0.025], [x + 0.025, 0.14, z + 0.025], "diente")
    H.append(mand)

    lengua = Hueso("lengua", "mandibula", (0, -0.03 * K, 0.38 * K), k=K)
    lengua.caja([-0.08, -0.03, -0.1], [0.08, 0.03, 0.3], "lengua")
    lengua.caja([-0.075, -0.95, 0.24], [0.075, 0.0, 0.32], "lengua", rot=(-12, 0, 0), origen=(0, 0, 0.28))
    lengua.caja([-0.055, -1.25, 0.39], [0.055, -0.9, 0.45], "lengua", rot=(-22, 0, 0), origen=(0, -0.92, 0.42))
    H.append(lengua)

    for lado, s in (("i", 1), ("d", -1)):
        brazo = Hueso("brazo_" + lado, "torso", (0.9 * s, 1.62, 0.04), giro=(-24, 0, 10 * s))
        brazo.caja([-0.42, -0.62, -0.42], [0.42, 0.28, 0.42], "pelo")
        brazo.caja([-0.3, 0.1, -0.34], [0.3, 0.46, 0.3], "pelo2", rot=(0, 0, -18 * s), origen=(0, 0.2, 0))  # hombrera de pelo erizado
        brazo.caja([-0.25, -1.58, -0.25], [0.25, -0.35, 0.25], "pelo2")
        brazo.caja([-0.29, -1.2, -0.29], [0.29, -0.6, 0.27], "pelo")
        brazo.caja([-0.05, -1.62, -0.36], [0.05, -1.5, -0.12], "cuerno", rot=(-30, 0, 0), origen=(0, -1.55, -0.15))
        # Pelo desgreñado colgando del brazo.
        brazo.caja([-0.2, -1.35, -0.26], [0.2, -0.2, -0.1], "pelo", rot=(12, 0, 0), origen=(0, -0.2, -0.18))
        brazo.caja([0.08 * s, -1.2, -0.2], [0.24 * s, -0.25, 0.2], "pelo", rot=(0, 0, 10 * s), origen=(0.15 * s, -0.25, 0)) if s == 1 else \
            brazo.caja([-0.24, -1.2, -0.2], [-0.08, -0.25, 0.2], "pelo", rot=(0, 0, -10), origen=(-0.15, -0.25, 0))
        H.append(brazo)

        ante = Hueso("antebrazo_" + lado, "brazo_" + lado, (0, -1.56, 0), giro=(-22, 0, 0))
        ante.caja([-0.18, -1.5, -0.18], [0.18, 0, 0.18], "piel")
        ante.caja([-0.24, -1.4, -0.24], [0.24, -1.0, 0.24], "pelo")
        ante.caja([-0.22, -0.95, -0.3], [0.22, 0.05, -0.12], "pelo2", rot=(10, 0, 0), origen=(0, 0, -0.18))
        ante.caja([-0.24, -1.9, -0.13], [0.24, -1.46, 0.15], "piel")
        for k in range(4):  # dedos larguísimos con garras
            x = (-0.135 + 0.09 * k) * s
            x = (-0.18 + 0.12 * k) * s
            ante.caja([x - 0.045, -2.45, -0.04], [x + 0.045, -1.86, 0.045], "piel", rot=(-14, 0, 0), origen=(x, -1.88, 0))
            ante.caja([x - 0.035, -2.85, 0.03], [x + 0.035, -2.4, 0.1], "garra", rot=(-34, 0, 0), origen=(x, -2.42, 0.06))
        ante.caja([0.21 * s - 0.045, -2.15, 0.02], [0.21 * s + 0.045, -1.72, 0.11], "piel", rot=(-40, 0, 0), origen=(0.21 * s, -1.77, 0.05))
        if s == 1:
            # Grillete con cadena colgando.
            ante.caja([-0.2, -1.32, -0.2], [0.2, -1.18, 0.2], "hierro")
            H.append(ante)
            cadena = Hueso("cadena", "antebrazo_i", (0.18, -1.25, 0))
            for k in range(7):  # eslabones alternados
                y = -0.2 * k
                if k % 2 == 0: cadena.caja([-0.06, y - 0.24, -0.015], [0.06, y + 0.02, 0.015], "hierro")
                else: cadena.caja([-0.015, y - 0.24, -0.06], [0.015, y + 0.02, 0.06], "hierro")
            cadena.caja([-0.1, -1.62, -0.1], [0.1, -1.4, 0.1], "hierro")  # argolla rota al final
            H.append(cadena)
            ante = None
        else:
            # Vara de abedul (la "Rute") atada con cinta roja.
            for k, (dx, dz, rx, rz) in enumerate(((0, 0, -6, 0), (0.05, 0.04, -9, 5), (-0.05, 0.03, -4, -6),
                                                   (0.03, -0.05, -12, 3), (-0.03, -0.04, -8, -3), (0.0, 0.06, -15, 0))):
                ante.caja([dx - 0.025, -3.6, dz + 0.1], [dx + 0.025, -1.55, dz + 0.15], "abedul",
                          rot=(rx - 18, 0, rz), origen=(0, -1.7, 0.1))
            ante.caja([-0.11, -2.0, 0.0], [0.11, -1.84, 0.24], "cinta", rot=(-18, 0, 0), origen=(0, -1.7, 0.1))
        if ante is not None:
            H.append(ante)

        muslo = Hueso("muslo_" + lado, "pelvis", (0.36 * s, -0.2, 0), giro=(-25, 0, 0))
        muslo.caja([-0.36, -1.4, -0.38], [0.36, 0.1, 0.36], "pelo")
        muslo.caja([-0.26, -1.2, -0.42], [0.26, -0.3, -0.25], "pelo2", rot=(10, 0, 0), origen=(0, -0.3, -0.3))
        H.append(muslo)

        # Pata de cabra (digitígrada): la canilla va hacia atrás y la caña larga baja hasta la pezuña partida.
        pierna = Hueso("pierna_" + lado, "muslo_" + lado, (0, -1.36, 0), giro=(55, 0, 0))
        pierna.caja([-0.24, -0.78, -0.24], [0.24, 0.08, 0.22], "pelo")
        pierna.caja([-0.2, -0.5, -0.32], [0.2, 0.0, -0.12], "pelo2", rot=(14, 0, 0), origen=(0, 0, -0.2))  # mechón de atrás
        H.append(pierna)

        pie = Hueso("pie_" + lado, "pierna_" + lado, (0, -0.72, 0), giro=(-65, 0, 0))
        pie.caja([-0.13, -0.68, -0.12], [0.13, 0.04, 0.12], "piel")
        pie.caja([-0.16, -0.3, -0.16], [0.16, 0.06, 0.15], "pelo2")                       # tobillo peludo
        pie.caja([-0.17, -0.12, -0.2], [0.17, 0.02, 0.17], "pelo")
        pie.caja([-0.05, -0.36, -0.24], [0.05, -0.2, -0.12], "pezuna", rot=(30, 0, 0), origen=(0, -0.28, -0.14))  # espolón
        # Pezuña partida en dos, apenas inclinada hacia delante.
        pie.espejo([0.015, -0.9, -0.15], [0.19, -0.64, 0.2], "pezuna", rot=(-10, 0, 0), origen=(0, -0.66, 0))
        pie.espejo([0.03, -0.92, 0.12], [0.17, -0.8, 0.27], "pezuna", rot=(-10, 0, 0), origen=(0, -0.66, 0))
        H.append(pie)
    return H


# ---------------------------------------------------------------- exportar

def u(v):
    return round(8 + v * U, 4)


def caras(desde, hasta, tex):
    dx, dy, dz = [abs(hasta[i] - desde[i]) * U for i in range(3)]
    f = {}
    for lado, (w, h) in (("north", (dx, dy)), ("south", (dx, dy)), ("east", (dz, dy)), ("west", (dz, dy)),
                         ("up", (dx, dz)), ("down", (dx, dz))):
        w, h = min(16, max(0.5, w)), min(16, max(0.5, h))
        ox, oy = rnd.uniform(0, 16 - w), rnd.uniform(0, 16 - h)
        f[lado] = {"uv": [round(ox, 3), round(oy, 3), round(ox + w, 3), round(oy + h, 3)], "texture": "#" + tex}
    return f


def guardar_json(ruta, datos):
    ruta.parent.mkdir(parents=True, exist_ok=True)
    ruta.write_text(json.dumps(datos, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def main():
    for nombre, f in TEXTURAS.items():
        ruta = PACK / f"textures/item/krampus/{nombre}.png"
        ruta.parent.mkdir(parents=True, exist_ok=True)
        f().save(ruta)

    huesos = construir()
    esqueleto = []
    for h in huesos:
        usadas = sorted({c[2] for c in h.cajas})
        elementos = []
        for desde, hasta, tex, rot, origen, luz in h.cajas:
            e = {"from": [u(desde[i]) for i in range(3)], "to": [u(hasta[i]) for i in range(3)], "faces": caras(desde, hasta, tex)}
            for v in e["from"] + e["to"]:
                assert -16 <= v <= 32, f"{h.nombre}: fuera de rango ({v})"
            if rot is not None:
                e["rotation"] = {"origin": [u(origen[i]) for i in range(3)], "x": round(rot[0], 3), "y": round(rot[1], 3), "z": round(rot[2], 3)}
            if luz:
                e["light_emission"] = luz
                e["shade"] = False
            elementos.append(e)
        texturas = {t: f"pastaland:item/krampus/{t}" for t in usadas}
        texturas["particle"] = texturas[usadas[0]]
        guardar_json(PACK / f"models/item/krampus/{h.nombre}.json", {"textures": texturas, "elements": elementos})
        guardar_json(PACK / f"items/krampus_{h.nombre}.json",
                     {"model": {"type": "minecraft:model", "model": f"pastaland:item/krampus/{h.nombre}"}})
        esqueleto.append({"nombre": h.nombre, "padre": h.padre, "pivote": list(h.pivote), "giro": list(h.giro), "brilla": h.brilla})
    guardar_json(ESQUELETO, {"escala": ESCALA, "huesos": esqueleto})
    exportar_cliente(huesos)
    print(f"Krampus 3D: {len(huesos)} huesos, {sum(len(h.cajas) for h in huesos)} piezas, {len(TEXTURAS)} texturas")


def exportar_cliente(huesos):
    """modelo.json + krampus.png para el cliente: cada caja con su trozo de textura por cara (en 0..1 del atlas)."""
    nombres = list(TEXTURAS)
    filas = (len(nombres) + COLUMNAS - 1) // COLUMNAS
    atlas = Image.new("RGBA", (COLUMNAS * TILE, filas * TILE), (0, 0, 0, 0))
    for i, n in enumerate(nombres):
        t = Image.open(PACK / f"textures/item/krampus/{n}.png").convert("RGBA").resize((TILE, TILE))
        atlas.paste(t, ((i % COLUMNAS) * TILE, (i // COLUMNAS) * TILE))
    ATLAS.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(ATLAS)
    W, Hh = atlas.size
    px = TILE / 16 * U  # píxeles del atlas por bloque de modelo
    salida = []
    for h in huesos:
        cajas = []
        for desde, hasta, tex, rot, origen, luz in h.cajas:
            i = nombres.index(tex)
            tx, ty = (i % COLUMNAS) * TILE, (i // COLUMNAS) * TILE
            dx, dy, dz = [abs(hasta[k] - desde[k]) * px for k in range(3)]
            uvs = []
            for w, hh in ((dx, dy), (dx, dy), (dz, dy), (dz, dy), (dx, dz), (dx, dz)):  # norte sur este oeste arriba abajo
                w, hh = min(TILE - 0.5, max(1, w)), min(TILE - 0.5, max(1, hh))
                ox, oy = rnd.uniform(0, TILE - w), rnd.uniform(0, TILE - hh)
                uvs.append([round((tx + ox) / W, 5), round((ty + oy) / Hh, 5), round((tx + ox + w) / W, 5), round((ty + oy + hh) / Hh, 5)])
            c = {"a": [round(v, 4) for v in desde], "b": [round(v, 4) for v in hasta], "uv": uvs}
            if rot is not None:
                c["r"] = [round(v, 3) for v in rot]
                c["o"] = [round(v, 4) for v in origen]
            if luz:
                c["luz"] = 1
            if tex in ("pelo", "pelo2"):
                c["pelo"] = 1  # se tiñe en la furia
            cajas.append(c)
        salida.append({"nombre": h.nombre, "padre": h.padre, "pivote": list(h.pivote), "giro": list(h.giro), "cajas": cajas})
    guardar_json(MODELO_CLIENTE, {"huesos": salida})


if __name__ == "__main__":
    main()
