#!/usr/bin/env python3
"""Genera los villancicos (melodías de dominio público) como audio .ogg para el paquete de recursos,
y las canciones de tocadiscos (datos del mod). Síntesis propia: campanas + bajo + cascabeles.

Uso:  python3 tools/generar_villancicos.py   (necesita numpy y ffmpeg con libvorbis)
"""
import json
import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RAIZ = Path(__file__).resolve().parent.parent
SONIDOS = RAIZ / "src/main/resourcepack/assets/pastaland/sounds/musica"
DATOS = RAIZ / "src/main/resources/data/pastaland/jukebox_song"
SR = 32000
NOTAS = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def frecuencia(nota):
    """'C5', 'F#4', 'Bb3' -> Hz."""
    nombre, octava = nota[:-1], int(nota[-1])
    semi = NOTAS[nombre[0]] + (1 if "#" in nombre else -1 if "b" in nombre else 0)
    midi = 12 * (octava + 1) + semi
    return 440.0 * 2 ** ((midi - 69) / 12)


def campana(f, dur):
    t = np.arange(int(SR * dur)) / SR
    env = np.exp(-t * 3.2) * np.minimum(1, t * 200)
    onda = (np.sin(2 * np.pi * f * t) + 0.45 * np.sin(2 * np.pi * 2 * f * t) * np.exp(-t * 5)
            + 0.18 * np.sin(2 * np.pi * 3.01 * f * t) * np.exp(-t * 8) + 0.12 * np.sin(2 * np.pi * 4.2 * f * t) * np.exp(-t * 12))
    return onda * env


def bajo(f, dur):
    t = np.arange(int(SR * dur)) / SR
    env = np.minimum(1, t * 60) * np.exp(-t * 1.6)
    tri = 2 * np.abs(2 * ((f * t) % 1) - 1) - 1
    return tri * env


def cascabel(dur):
    t = np.arange(int(SR * dur)) / SR
    ruido = np.random.default_rng(7).standard_normal(len(t))
    ruido = np.diff(ruido, prepend=0)  # más agudo
    return ruido * np.exp(-t * 40) * 0.5


def render(melodia, bajos, pulso, repeticiones=2, cascabeles=False):
    """melodia: [(nota|None, tiempos)], bajos: [(nota, tiempos)] por compás; pulso en segundos."""
    total = sum(d for _, d in melodia) * pulso * repeticiones + 2.5
    out = np.zeros(int(SR * total))

    def poner(señal, inicio, vol):
        i = int(inicio * SR)
        fin = min(len(out), i + len(señal))
        out[i:fin] += señal[: fin - i] * vol

    t0 = 0.0
    for _ in range(repeticiones):
        t = t0
        for nota, d in melodia:
            if nota:
                poner(campana(frecuencia(nota), d * pulso + 0.9), t, 0.32)
            t += d * pulso
        t = t0
        while t < t0 + sum(d for _, d in melodia) * pulso - 1e-6:
            for nota, d in bajos:
                if t >= t0 + sum(d2 for _, d2 in melodia) * pulso - 1e-6:
                    break
                poner(bajo(frecuencia(nota), d * pulso), t, 0.22)
                t += d * pulso
        if cascabeles:
            n = int(sum(d for _, d in melodia) * 2)
            for k in range(n):
                poner(cascabel(0.15), t0 + k * pulso / 2, 0.08 if k % 2 else 0.12)
        t0 += sum(d for _, d in melodia) * pulso
    out = out / (np.max(np.abs(out)) + 1e-9) * 0.8
    return out


def parse(texto):
    res = []
    for tok in texto.split():
        nota, _, dur = tok.partition(":")
        res.append((None if nota == "R" else nota, float(dur) if dur else 1.0))
    return res


CANCIONES = {
    "jingle_bells": dict(
        titulo="Jingle Bells", pulso=0.32, cascabeles=True,
        melodia="E5 E5 E5:2 E5 E5 E5:2 E5 G5 C5:1.5 D5:0.5 E5:4 F5 F5 F5:1.5 F5:0.5 F5 E5 E5 E5:0.5 E5:0.5 "
                "E5 D5 D5 E5 D5:2 G5:2 E5 E5 E5:2 E5 E5 E5:2 E5 G5 C5:1.5 D5:0.5 E5:4 F5 F5 F5 F5 F5 E5 E5 E5:0.5 E5:0.5 "
                "G5 G5 F5 D5 C5:4",
        bajos="C3:4 C3:4 C3:4 C3:4 F3:4 C3:4 G2:4 G2:4 C3:4 C3:4 C3:4 C3:4 F3:4 C3:4 G2:4 C3:4"),
    "we_wish_you": dict(
        titulo="We Wish You a Merry Christmas", pulso=0.36,
        melodia="G4 C5 C5:0.5 D5:0.5 C5:0.5 B4:0.5 A4 A4 A4 D5 D5:0.5 E5:0.5 D5:0.5 C5:0.5 B4 G4 G4 "
                "E5 E5:0.5 F5:0.5 E5:0.5 D5:0.5 C5 A4 G4:0.5 G4:0.5 A4 D5 B4 C5:2 "
                "G4 C5 C5 C5 B4:2 B4 C5 B4 A4 G4:2 D5 E5 D5 C5 G5 G4 G4:0.5 G4:0.5 A4 D5 B4 C5:3",
        bajos="C3:3 F3:3 D3:3 G2:3 C3:3 F3:3 G2:3 C3:3 C3:3 G2:3 G2:3 C3:3 C3:3 C3:3 G2:3 C3:3"),
    "deck_the_halls": dict(
        titulo="Deck the Halls", pulso=0.3,
        melodia="G5:1.5 F5:0.5 E5 D5 C5 D5 E5 C5 D5:0.5 E5:0.5 F5:0.5 D5:0.5 E5:1.5 D5:0.5 C5 B4 C5:2 "
                "G5:1.5 F5:0.5 E5 D5 C5 D5 E5 C5 D5:0.5 E5:0.5 F5:0.5 D5:0.5 E5:1.5 D5:0.5 C5 B4 C5:2 "
                "D5:1.5 E5:0.5 F5 D5 E5:1.5 F5:0.5 G5 D5 E5:0.5 F#5:0.5 G5 A5:0.5 B5:0.5 C6 B5 A5 G5:2 "
                "G5:1.5 F5:0.5 E5 D5 C5 D5 E5 C5 A5:0.5 A5:0.5 A5:0.5 A5:0.5 G5:1.5 F5:0.5 E5 D5 C5:2",
        bajos="C3:4 C3:4 G2:4 C3:4 C3:4 C3:4 G2:4 C3:4 G2:4 C3:4 D3:4 G2:4 C3:4 C3:4 F3:4 C3:4"),
    "noche_de_paz": dict(
        titulo="Noche de Paz", pulso=0.27,
        melodia="G4:3 A4 G4:2 E4:6 G4:3 A4 G4:2 E4:6 D5:4 D5:2 B4:6 C5:4 C5:2 G4:6 "
                "A4:4 A4:2 C5:3 B4 A4:2 G4:3 A4 G4:2 E4:6 A4:4 A4:2 C5:3 B4 A4:2 G4:3 A4 G4:2 E4:6 "
                "D5:4 D5:2 F5:3 D5 B4:2 C5:6 E5:6 C5:3 G4 E4:2 G4:3 F4 D4:2 C4:12",
        bajos="C3:6 C3:6 C3:6 C3:6 G2:6 G2:6 C3:6 C3:6 F3:6 F3:6 C3:6 C3:6 F3:6 F3:6 C3:6 C3:6 "
              "G2:6 G2:6 C3:6 C3:6 C3:6 G2:6 C3:12"),
}


def main():
    SONIDOS.mkdir(parents=True, exist_ok=True)
    DATOS.mkdir(parents=True, exist_ok=True)
    sounds = {}
    for clave, c in CANCIONES.items():
        audio = render(parse(c["melodia"]), parse(c["bajos"]), c["pulso"], 2, c.get("cascabeles", False))
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
            with wave.open(tmp.name, "wb") as w:
                w.setnchannels(1)
                w.setsampwidth(2)
                w.setframerate(SR)
                w.writeframes((audio * 32767).astype(np.int16).tobytes())
            destino = SONIDOS / f"{clave}.ogg"
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "3",
                            "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(destino)], check=True)
        segundos = int(np.ceil(len(audio) / SR))
        sounds[f"musica.{clave}"] = {"sounds": [{"name": f"pastaland:musica/{clave}", "stream": True}]}
        (DATOS / f"{clave}.json").write_text(json.dumps({
            "sound_event": {"sound_id": f"pastaland:musica.{clave}"},
            "description": {"text": f"{c['titulo']} · PastaLand"},
            "length_in_seconds": segundos,
            "comparator_output": 5,
        }, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"{clave}: {segundos} s")
    (RAIZ / "src/main/resourcepack/assets/pastaland/sounds.json").write_text(json.dumps(sounds, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
