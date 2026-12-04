#!/usr/bin/env python3
"""Genera los sonidos de la Pesadilla del Krampus (síntesis propia) como .ogg para el paquete de
recursos, y añade sus entradas a assets/pastaland/sounds.json.

Uso:  python3 tools/generar_sonidos_krampus.py   (necesita numpy y ffmpeg con libvorbis)

Los efectos son mono (para que suenen desde donde ocurren); la música y el ambiente, estéreo.
"""
import json
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RAIZ = Path(__file__).resolve().parent.parent
PACK = RAIZ / "src/main/resourcepack/assets/pastaland"
SONIDOS = PACK / "sounds/krampus"
SR = 32000
rng = np.random.default_rng(1225)


# ---------------------------------------------------------------- utilidades de señal

def t_(dur):
    return np.arange(int(SR * dur)) / SR


def ruido(dur):
    return rng.standard_normal(int(SR * dur))


def espectro(x, mascara):
    """Filtra en frecuencia: mascara(f) -> ganancia."""
    n = len(x)
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(n, 1 / SR)
    return np.fft.irfft(X * mascara(f), n)


def paso_bajo(x, fc):
    return espectro(x, lambda f: 1 / np.sqrt(1 + (f / fc) ** 4))


def paso_alto(x, fc):
    return espectro(x, lambda f: 1 / np.sqrt(1 + (fc / np.maximum(f, 1)) ** 4))


def banda(x, fc, ancho):
    return espectro(x, lambda f: np.exp(-((f - fc) / ancho) ** 2))


def formantes(x, lista):
    """Suma de resonancias (frecuencia, ancho, ganancia)."""
    return espectro(x, lambda f: sum(g * np.exp(-((f - fc) / bw) ** 2) for fc, bw, g in lista))


def reverb(x, cola=1.6, mezcla=0.35, oscuro=3000):
    n = int(SR * cola)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / SR * 5.5 / cola)
    ir = paso_bajo(ir, oscuro)
    largo = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, largo) * np.fft.rfft(ir, largo), largo)
    y /= np.max(np.abs(y)) + 1e-9
    seco = np.concatenate([x, np.zeros(n)])
    seco /= np.max(np.abs(seco)) + 1e-9
    return seco * (1 - mezcla) + y * mezcla


def env(dur, ataque=0.01, caida=None, total=None):
    t = t_(dur)
    e = np.minimum(1, t / max(ataque, 1e-4))
    if caida:
        e *= np.exp(-t * caida)
    if total:
        e *= np.clip((dur - t) / total, 0, 1)
    return e


def distorsion(x, k=3.0):
    return np.tanh(x * k) / np.tanh(k)


def mezclar(*pistas):
    n = max(len(p) for p in pistas)
    out = np.zeros(n)
    for p in pistas:
        out[: len(p)] += p
    return out


def poner(out, s, inicio, vol=1.0):
    i = int(inicio * SR)
    if i >= len(out):
        return
    fin = min(len(out), i + len(s))
    out[i:fin] += s[: fin - i] * vol


def normal(x, pico=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * pico


def glotal(f0, dur, jitter=0.03):
    """Tren de pulsos de voz grave con f0 variable (array o número)."""
    t = t_(dur)
    f = np.full_like(t, f0) if np.isscalar(f0) else f0
    f = f * (1 + jitter * paso_bajo(rng.standard_normal(len(t)), 8) * 4)
    fase = np.cumsum(f) / SR
    pulso = np.exp(-((fase % 1) * 9)) - 0.12
    return pulso


def guardar(nombre, x, estereo=None):
    SONIDOS.mkdir(parents=True, exist_ok=True)
    datos = normal(x)
    canales = 1
    if estereo is not None:
        n = min(len(x), len(estereo))
        x, estereo = x[:n], estereo[:n]
        datos = np.stack([normal(x), normal(estereo)], axis=1).reshape(-1)
        canales = 2
    pcm = (datos * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
        with wave.open(tmp.name, "wb") as w:
            w.setnchannels(canales)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "3",
                        str(SONIDOS / f"{nombre}.ogg")], check=True)


# ---------------------------------------------------------------- sonidos

def rugido(variante):
    dur = 2.6 + 0.3 * variante
    t = t_(dur)
    f0 = 70 + 35 * np.exp(-t * 1.5) - 18 * t / dur + 6 * variante
    voz = glotal(f0, dur, 0.08)
    raspa = ruido(dur) * 0.9
    fuente = voz + raspa * (0.5 + 0.5 * np.abs(np.sin(t * 23)))
    # Vocal "aaa" -> "ooo" muy grave.
    a = formantes(fuente, [(420, 120, 1.0), (900, 160, 0.8), (2300, 300, 0.3), (180, 80, 1.2)])
    o = formantes(fuente, [(330, 100, 1.0), (620, 140, 0.7), (2100, 300, 0.2), (150, 70, 1.3)])
    mezcla = np.linspace(0, 1, len(t))
    x = a * (1 - mezcla) + o * mezcla
    x = distorsion(normal(x), 2.5)
    x *= env(dur, 0.12, total=0.9) * (1 + 0.25 * np.sin(2 * np.pi * 7 * t))
    sub = np.sin(2 * np.pi * np.cumsum(f0 / 2) / SR) * env(dur, 0.2, total=1.0) * 0.6
    return reverb(x + sub, 2.2, 0.35, 2200)


def grunido(variante):
    dur = 1.1 + 0.25 * variante
    t = t_(dur)
    f0 = 58 + 10 * np.sin(t * 3 + variante)
    fuente = glotal(f0, dur, 0.12) + ruido(dur) * 0.7
    x = formantes(fuente, [(300, 90, 1.0), (700, 140, 0.6), (140, 60, 1.0)])
    x = distorsion(normal(x), 2) * env(dur, 0.08, total=0.4)
    x *= 0.7 + 0.3 * np.abs(np.sin(2 * np.pi * (5 + variante) * t))
    return reverb(x, 1.2, 0.25, 2500)


def golpe_metal(f, dur, brillo=1.0):
    t = t_(dur)
    parciales = [1, 2.76, 5.4, 8.93, 13.3]
    x = sum(np.sin(2 * np.pi * f * p * t + rng.uniform(0, 6)) * np.exp(-t * (6 + 9 * i)) / (i + 1)
            for i, p in enumerate(parciales))
    return x * brillo + paso_alto(ruido(dur), 3000) * np.exp(-t * 60) * 0.4


def cadenas(variante):
    dur = 1.6
    out = np.zeros(int(SR * dur))
    n = 14 + 4 * variante
    tiempos = np.sort(rng.uniform(0, 1.3, n))
    for k, ti in enumerate(tiempos):
        poner(out, golpe_metal(rng.uniform(900, 2200), 0.35), ti, rng.uniform(0.3, 1))
    arrastre = paso_bajo(paso_alto(ruido(dur), 800), 4000) * 0.15 * np.abs(np.sin(t_(dur) * 4))
    return reverb(out + arrastre, 0.9, 0.25, 5000)


def cascabel_aviso():
    """Cascabeles desafinados sacudidos: avisa de un ataque."""
    dur = 0.8
    out = np.zeros(int(SR * dur))
    for k in range(9):
        ti = k * 0.06 + rng.uniform(0, 0.02)
        for f in (2100, 2830, 3370):
            poner(out, golpe_metal(f * rng.uniform(0.97, 1.03), 0.4, 0.8), ti, rng.uniform(0.3, 0.7))
    return reverb(out, 0.8, 0.3, 7000)


def pisoton():
    dur = 2.0
    t = t_(dur)
    f = 55 * np.exp(-t * 2) + 28
    boom = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 2.2)
    crujido = paso_bajo(ruido(dur), 900) * np.exp(-t * 6) * 0.9
    escombros = np.zeros(len(t))
    for _ in range(18):
        poner(escombros, paso_alto(ruido(0.05), 1500) * np.exp(-t_(0.05) * 60), rng.uniform(0.05, 1.2), rng.uniform(0.05, 0.25))
    return reverb(distorsion(boom * 1.4 + crujido, 1.5) + escombros, 2.5, 0.3, 1800)


def risa():
    """Carcajada grave: 'ja ja ja ja' que baja."""
    dur = 3.0
    out = np.zeros(int(SR * dur))
    for k in range(6):
        d = 0.32
        f0 = 120 - k * 9 + rng.uniform(-4, 4)
        tt = t_(d)
        voz = glotal(f0 * (1 + 0.15 * np.exp(-tt * 8)), d, 0.06) + ruido(d) * 0.35
        silaba = formantes(voz, [(750, 140, 1.0), (1150, 180, 0.7), (2500, 300, 0.25), (200, 90, 0.6)])
        silaba = distorsion(normal(silaba), 1.8) * np.sin(np.pi * np.clip(tt / d, 0, 1)) ** 0.7
        aspiracion = banda(ruido(0.09), 1500, 900) * env(0.09, 0.01, total=0.08) * 0.4
        poner(out, aspiracion, 0.15 + k * 0.4, 1)
        poner(out, silaba, 0.2 + k * 0.4, 1 - k * 0.08)
    return reverb(out, 2.0, 0.4, 2600)


def susurro(variante):
    dur = 2.4
    t = t_(dur)
    base = paso_alto(ruido(dur), 400)
    vocales = [(300, 1200), (700, 1100), (500, 1700), (350, 2200)]
    out = np.zeros(len(t))
    tramo = dur / 6
    for k in range(6):
        f1, f2 = vocales[(k + variante) % 4]
        trozo = formantes(base[: int(SR * tramo)], [(f1, 120, 1), (f2, 200, 0.8), (3000, 500, 0.5)])
        poner(out, trozo * np.sin(np.pi * np.linspace(0, 1, len(trozo))), k * tramo * 0.9, rng.uniform(0.5, 1))
    return reverb(out * env(dur, 0.2, total=0.4), 1.8, 0.5, 6000)


def nota_cajita(f=1046.5):
    """Nota de cajita de música vieja: un poco desafinada y con vibrato."""
    dur = 1.6
    t = t_(dur)
    desafino = 1 + 0.006 * np.sin(2 * np.pi * 5.5 * t)
    fase = np.cumsum(f * desafino) / SR
    x = (np.sin(2 * np.pi * fase) + 0.4 * np.sin(2 * np.pi * 3.97 * fase) * np.exp(-t * 6)
         + 0.25 * np.sin(2 * np.pi * 2.01 * fase + 1) * np.exp(-t * 4))
    x *= np.exp(-t * 2.8) * np.minimum(1, t * 800)
    clic = paso_alto(ruido(0.02), 4000) * np.exp(-t_(0.02) * 300) * 0.3
    return reverb(mezclar(x, clic), 1.4, 0.35, 6000)


def latido():
    dur = 0.9
    out = np.zeros(int(SR * dur))
    for ti, v in ((0, 1.0), (0.22, 0.75)):
        tt = t_(0.25)
        golpe = np.sin(2 * np.pi * (48 + 30 * np.exp(-tt * 30)) * tt) * np.exp(-tt * 18)
        poner(out, golpe, ti, v)
    return paso_bajo(out, 300)


def paso_pezuna(variante):
    dur = 0.7
    t = t_(dur)
    golpe = np.sin(2 * np.pi * (85 + 40 * variante) * t) * np.exp(-t * 22)
    madera = banda(ruido(dur), 380 + 90 * variante, 160) * np.exp(-t * 14) * 1.4
    clac = paso_alto(ruido(dur), 2500) * np.exp(-t * 90) * 0.5
    crujido = np.zeros(len(t))
    if variante % 2 == 0:
        tt = t_(0.35)
        cr = np.sin(2 * np.pi * np.cumsum(180 + 120 * np.sin(tt * 9) + 40 * rng.standard_normal(len(tt))) / SR)
        poner(crujido, banda(cr, 700, 300) * np.sin(np.pi * tt / 0.35) * 0.35, 0.15)
    return reverb(golpe + madera + clac + crujido, 0.8, 0.25, 3500)


def portazo():
    dur = 1.8
    t = t_(dur)
    golpe = paso_bajo(ruido(dur), 1200) * np.exp(-t * 25) * 1.5
    tabla = sum(np.sin(2 * np.pi * f * t) * np.exp(-t * d) for f, d in ((110, 14), (173, 18), (260, 24)))
    pestillo = golpe_metal(1700, 0.3, 0.6)
    x = mezclar(golpe + tabla * 0.8, np.concatenate([np.zeros(int(SR * 0.03)), pestillo * 0.5]))
    return reverb(distorsion(x, 1.3), 1.5, 0.3, 3000)


def respiracion():
    """Resoplido de bestia (vapor)."""
    dur = 1.6
    t = t_(dur)
    x = formantes(ruido(dur), [(350, 200, 1.0), (900, 300, 0.5), (140, 80, 0.8)])
    x *= np.sin(np.pi * np.clip(t / 1.2, 0, 1)) ** 1.5
    x += glotal(52, dur, 0.2) * 0.25 * np.sin(np.pi * np.clip(t / 1.2, 0, 1))
    return reverb(x, 1.0, 0.25, 2000)


# ---------------------------------------------------------------- música y ambiente (estéreo)

def tambor(f=60, dur=1.2):
    t = t_(dur)
    tono = np.sin(2 * np.pi * np.cumsum(f * (1 + 1.5 * np.exp(-t * 25))) / SR) * np.exp(-t * 4)
    piel = paso_bajo(ruido(dur), 1500) * np.exp(-t * 30) * 0.5
    return tono + piel


def cuerda_sierra(f, dur):
    t = t_(dur)
    x = sum(((f * d * t) % 1 * 2 - 1) for d in (1, 1.004, 0.996))
    oscuro, claro = paso_bajo(x, 700), paso_bajo(x, 1800)
    abre = np.sin(t * 0.7) ** 2
    return (oscuro * (1 - abre) + claro * abre) / 3


def coro(f, dur):
    t = t_(dur)
    voces = sum(glotal(f * d, dur, 0.01) for d in (1, 1.003, 0.997, 2.001))
    x = formantes(voces, [(600, 120, 1.0), (1000, 160, 0.6), (2600, 300, 0.2)])  # "ooh/aah"
    return x * np.minimum(1, t / 1.5) * np.clip((dur - t) / 1.5, 0, 1)


def musica_pelea():
    """Unos 64 s en bucle: tambores, cuerdas disonantes, coro grave y cascabeles."""
    bpm = 132
    pulso = 60 / bpm
    compases = 34
    dur = compases * 4 * pulso + 3
    L = np.zeros(int(SR * dur))
    R = np.zeros(int(SR * dur))
    raiz = 55.0  # La grave; escala con segunda menor y tritono
    progresion = [0, 0, 1, 1, 6, 6, 3, 1]
    for c in range(compases):
        base = c * 4 * pulso
        semitono = progresion[c % len(progresion)]
        f = raiz * 2 ** (semitono / 12)
        # Tambores: patrón con síncopa
        for b, v in ((0, 1), (1.5, 0.7), (2, 0.9), (3, 0.6), (3.5, 0.8)):
            s = tambor(48 if b in (0, 2) else 70)
            poner(L, s, base + b * pulso, v * 0.9)
            poner(R, s, base + b * pulso + 0.004, v * 0.9)
        # Ostinato de cuerdas (corcheas) desde el compás 4
        if c >= 4:
            for k in range(8):
                nota = f * 2 * (2 ** (1 / 12) if k % 4 == 3 else 1) * (2 if k in (2, 6) else 1)
                s = cuerda_sierra(nota, pulso * 0.48) * env(pulso * 0.48, 0.005, total=0.05)
                poner(L if k % 2 else R, s, base + k * pulso / 2, 0.45)
        # Drone grave y coro cada 2 compases
        if c % 2 == 0:
            d = cuerda_sierra(f / 2, 8 * pulso) * env(8 * pulso, 0.4, total=1)
            poner(L, d, base, 0.5)
            poner(R, d, base + 0.01, 0.5)
        if c >= 8 and c % 4 == 0:
            ch = coro(f * 2, 16 * pulso)
            poner(L, ch, base, 0.35)
            poner(R, coro(f * 2 * 2 ** (6 / 12), 16 * pulso), base, 0.3)
        # Cascabeles desafinados en el último tiempo de cada 4 compases
        if c % 4 == 3:
            cas = cascabel_aviso()
            poner(R, cas, base + 3 * pulso, 0.35)
            poner(L, cas, base + 3.5 * pulso, 0.3)
    L, R = reverb(L, 1.8, 0.25, 4000), reverb(R, 1.9, 0.25, 4000)
    # Fundido para que el bucle no corte en seco.
    n = int(SR * 1.5)
    for canal in (L, R):
        canal[-n:] *= np.linspace(1, 0, n)
    return L, R


def ambiente_casa():
    """Unos 45 s: viento, crujidos, y una cajita de música lejana y rota."""
    dur = 45
    t = t_(dur)
    viento = banda(ruido(dur), 500, 350) * (0.5 + 0.5 * np.sin(t * 0.35) ** 2)
    viento2 = banda(ruido(dur), 900, 500) * (0.5 + 0.5 * np.sin(t * 0.21 + 1) ** 2)
    L = viento * 0.5 + viento2 * 0.2
    R = viento * 0.2 + viento2 * 0.5
    # Cajita de música lejana: "Noche de paz" desafinada, cada vez más lenta.
    melodia = [784, 880, 784, 659, 784, 880, 784, 659, 1175, 1175, 988, 1047, 1047, 784]
    ti = 6.0
    for k, f in enumerate(melodia):
        s = paso_bajo(nota_cajita(f * (1 - 0.01 * k)), 2500)
        poner(L, s, ti, 0.18)
        poner(R, s, ti + 0.02, 0.25)
        ti += 0.55 + 0.05 * k
    # Crujidos de madera sueltos
    for _ in range(9):
        cr = paso_pezuna(rng.integers(0, 3)) * 0.4
        lado = rng.uniform()
        poner(L, cr, rng.uniform(1, dur - 2), lado * 0.5)
        poner(R, cr, rng.uniform(1, dur - 2), (1 - lado) * 0.5)
    n = int(SR * 2)
    for canal in (L, R):
        canal[:n] *= np.linspace(0, 1, n)
        canal[-n:] *= np.linspace(1, 0, n)
    return reverb(L, 2.5, 0.4, 3000), reverb(R, 2.6, 0.4, 3000)


# ---------------------------------------------------------------- generar

def main():
    eventos = {}

    def efecto(evento, archivos, subtitulo, **extra):
        eventos[evento] = {"sounds": [dict({"name": f"pastaland:krampus/{a}"}, **extra) for a in archivos],
                           "subtitle": subtitulo}

    for v in range(2):
        guardar(f"rugido{v}", rugido(v))
    efecto("krampus.rugido", ["rugido0", "rugido1"], "El Krampus ruge")
    for v in range(3):
        guardar(f"grunido{v}", grunido(v))
    efecto("krampus.grunido", ["grunido0", "grunido1", "grunido2"], "El Krampus gruñe")
    for v in range(2):
        guardar(f"cadenas{v}", cadenas(v))
    efecto("krampus.cadenas", ["cadenas0", "cadenas1"], "Cadenas")
    guardar("cascabel", cascabel_aviso())
    efecto("krampus.cascabel", ["cascabel"], "Cascabeles: ¡va a atacar!")
    guardar("pisoton", pisoton())
    efecto("krampus.pisoton", ["pisoton"], "Pisotón")
    guardar("risa", risa())
    efecto("krampus.risa", ["risa"], "El Krampus se ríe")
    for v in range(2):
        guardar(f"susurro{v}", susurro(v))
    efecto("krampus.susurro", ["susurro0", "susurro1"], "Susurros")
    guardar("cajita", nota_cajita())
    efecto("krampus.cajita", ["cajita"], "Cajita de música")
    guardar("latido", latido())
    efecto("krampus.latido", ["latido"], "Latidos")
    for v in range(3):
        guardar(f"paso{v}", paso_pezuna(v))
    efecto("krampus.paso", ["paso0", "paso1", "paso2"], "Pasos pesados")
    guardar("portazo", portazo())
    efecto("krampus.portazo", ["portazo"], "Portazo")
    guardar("respiracion", respiracion())
    efecto("krampus.respiracion", ["respiracion"], "Resoplido")
    L, R = musica_pelea()
    guardar("musica_pelea", L, R)
    efecto("krampus.musica", ["musica_pelea"], "Música de la pelea", stream=True)
    L, R = ambiente_casa()
    guardar("ambiente_casa", L, R)
    efecto("krampus.ambiente", ["ambiente_casa"], "Viento y una cajita lejana", stream=True)

    ruta = PACK / "sounds.json"
    datos = json.loads(ruta.read_text(encoding="utf-8"))
    datos = {k: v for k, v in datos.items() if not k.startswith("krampus.")}
    datos.update(eventos)
    ruta.write_text(json.dumps(datos, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("Sonidos:", ", ".join(eventos))


if __name__ == "__main__":
    main()
