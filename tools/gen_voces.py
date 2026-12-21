"""Convierte las voces grabadas por el grupo al formato del juego y arma sounds.json y VoiceCatalog.java.

Uso: python3 tools/gen_voces.py "<carpeta Voces Saqueadores>" [raíz del proyecto]

La carpeta tiene una subcarpeta por situación ("4 - contacto", "9 - companero caido", ...). Cada audio (mp3, m4a,
wav, ogg...) pasa a .ogg mono (los que empiezan con "_" se ignoran) de 44,1 kHz, sin silencios al principio y al final y con volumen parejo.
"""
import json
import os
import re
import subprocess
import sys
import unicodedata

SITUACIONES = ["charla", "sospecha", "falsa_alarma", "contacto", "combate", "recarga", "granada", "herido",
               "companero_caido", "muerte", "te_mato"]
EXTS = (".mp3", ".m4a", ".wav", ".ogg", ".aac", ".flac", ".opus", ".wma", ".mp4")

src = sys.argv[1]
root = sys.argv[2] if len(sys.argv) > 2 else "."
assets = os.path.join(root, "src/main/resources/assets/saqueadores")
sound_dir = os.path.join(assets, "sounds/voz")
java_out = os.path.join(root, "src/main/java/com/saqueadores/voice/VoiceCatalog.java")


def norm(name):
    name = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    name = re.sub(r"^\s*\d+\s*-\s*", "", name).strip().lower()
    return re.sub(r"[^a-z0-9]+", "_", name).strip("_")


FILTER = ("silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,"
          "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,"
          "loudnorm=I=-16:TP=-1.5:LRA=11")

counts = {s: 0 for s in SITUACIONES}
sounds = {}
for folder in sorted(os.listdir(src)):
    path = os.path.join(src, folder)
    if not os.path.isdir(path):
        continue
    sit = norm(folder)
    if sit not in counts:
        print("Carpeta ignorada (no es una situación):", folder)
        continue
    files = sorted(f for f in os.listdir(path) if f.lower().endswith(EXTS) and not f.startswith("_"))
    out_dir = os.path.join(sound_dir, sit)
    os.makedirs(out_dir, exist_ok=True)
    for old in os.listdir(out_dir):
        os.remove(os.path.join(out_dir, old))
    for i, f in enumerate(files, start=1):
        dst = os.path.join(out_dir, f"{i}.ogg")
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", os.path.join(path, f), "-vn", "-ac", "1",
                        "-ar", "44100", "-af", FILTER, "-c:a", "libvorbis", "-q:a", "5", dst], check=True)
        sounds[f"voz.{sit}.{i}"] = {
            "sounds": [{"name": f"saqueadores:voz/{sit}/{i}"}],
            "subtitle": f"subtitles.saqueadores.voz.{sit}",
        }
    counts[sit] = len(files)
    print(f"{sit}: {len(files)} audios")

with open(os.path.join(assets, "sounds.json"), "w", encoding="utf-8") as fh:
    json.dump(sounds, fh, indent=2, ensure_ascii=False)

lines = ",\n".join(f"            Map.entry(Situation.{s.upper()}, {counts[s]})" for s in SITUACIONES)
with open(java_out, "w", encoding="utf-8") as fh:
    fh.write(f"""package com.saqueadores.voice;

import java.util.Map;

/** Cuántos audios hay por situación. Generado por tools/gen_voces.py: no editar a mano. */
public final class VoiceCatalog {{
    public static final Map<Situation, Integer> COUNTS = Map.ofEntries(
{lines});

    private VoiceCatalog() {{}}

    public static int count(Situation s) {{
        return COUNTS.getOrDefault(s, 0);
    }}
}}
""")
print("Total:", sum(counts.values()), "audios")
