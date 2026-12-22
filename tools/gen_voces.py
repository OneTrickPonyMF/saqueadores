"""Arma el paquete de voces (para KubeJS) desde la carpeta "Voces Saqueadores". Misma lógica que actualizar_voces.ps1.

Uso: python3 tools/gen_voces.py "<carpeta Voces Saqueadores>" "<carpeta de salida: kubejs/assets/saqueadores>"

Cada subcarpeta ("4 - contacto", ...) es una situación. Los audios pasan a .ogg mono de 44,1 kHz, sin silencios al
principio y al final y con volumen parejo. Los archivos que empiezan con "_" se ignoran.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import unicodedata

SITUACIONES = ["charla", "sospecha", "falsa_alarma", "contacto", "combate", "recarga", "granada", "herido",
               "companero_caido", "muerte", "te_mato",
               "jugador_parte_rota", "jugador_poca_vida", "jugador_curado"]
EXTS = (".mp3", ".m4a", ".wav", ".ogg", ".aac", ".flac", ".opus", ".wma", ".mp4")
FILTER = ("silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,"
          "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,"
          "loudnorm=I=-16:TP=-1.5:LRA=11")

src, dest = sys.argv[1], sys.argv[2]


def norm(name):
    name = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    name = re.sub(r"^\s*\d+\s*-\s*", "", name).strip().lower()
    return re.sub(r"[^a-z0-9]+", "_", name).strip("_")


shutil.rmtree(os.path.join(dest, "sounds", "voz"), ignore_errors=True)
sounds = {}
for folder in sorted(os.listdir(src)):
    path = os.path.join(src, folder)
    sit = norm(folder)
    if not os.path.isdir(path) or sit not in SITUACIONES:
        continue
    files = sorted(f for f in os.listdir(path) if f.lower().endswith(EXTS) and not f.startswith("_"))
    names = []
    for f in files:
        i = len(names) + 1
        out_dir = os.path.join(dest, "sounds", "voz", sit)
        os.makedirs(out_dir, exist_ok=True)
        r = subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", os.path.join(path, f), "-vn", "-ac", "1",
                            "-ar", "44100", "-af", FILTER, "-c:a", "libvorbis", "-q:a", "5",
                            os.path.join(out_dir, f"{i}.ogg")])
        if r.returncode == 0:
            names.append({"name": f"saqueadores:voz/{sit}/{i}"})
    if names:
        sounds[f"voz.{sit}"] = {"sounds": names, "subtitle": f"subtitles.saqueadores.voz.{sit}"}
        print(f"{sit}: {len(names)} audios")
os.makedirs(dest, exist_ok=True)
with open(os.path.join(dest, "sounds.json"), "w", encoding="utf-8") as fh:
    json.dump(sounds, fh, indent=2, ensure_ascii=False)
print("Total:", sum(len(v["sounds"]) for v in sounds.values()), "audios")
