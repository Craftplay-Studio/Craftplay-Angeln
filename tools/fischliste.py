"""Erzeugt FISCHLISTE.md aus den YAML-Dateien des Plugins. Aufruf im Projektordner: python tools/fischliste.py"""
from collections import Counter
from pathlib import Path

import yaml

RES = Path("src/main/resources")


def load(name):
    return yaml.safe_load((RES / name).read_text(encoding="utf-8"))


def num(value):
    return f"{value:g}".replace(".", ",")


rarities = load("config.yml")["seltenheiten"]
fish = load("fische.yml")["fische"]
order = list(rarities)
total = sum(r["gewicht"] for r in rarities.values())
count = Counter(f["seltenheit"] for f in fish.values())

out = ["# Fischliste", "",
       f"{len(fish)} eigene Arten. Automatisch erzeugt mit `python tools/fischliste.py`, "
       "Änderungen bitte in `src/main/resources/fische.yml` machen.", "",
       "Der Preis gilt für mittlere Größe und 1 Stern. Je nach Größe sind es 60 bis 140 %, dazu kommt der "
       "Sternefaktor (bis ×3 bei 5 Sternen).", "",
       "| Seltenheit | Chance* | Arten |", "|---|---:|---:|"]
out += [f"| {r['name']} | {num(round(r['gewicht'] / total * 100, 1))} % | {count[k]} |" for k, r in rarities.items()]
out += ["", "*Ohne Köder-Upgrade und Glück des Meeres, bezogen auf Bisse eigener Fische."]
out += ["", "`unterirdisch` steht für Gewässer unter Y 50 ohne Himmelslicht in Biomen ohne eigene Höhlenfische.", "",
        "| Fisch | Seltenheit | Größe | Max. Gewicht | Preis | Zeit | Biome |", "|---|---|---:|---:|---:|---|---|"]
for f in sorted(fish.values(), key=lambda f: (order.index(f["seltenheit"]), f["preis"], f["name"])):
    weight = f"{num(f['kg'])} kg" if f["kg"] >= 1 else f"{num(round(f['kg'] * 1000, 1))} g"
    time = {"tag": "Tag", "nacht": "Nacht"}.get(f.get("zeit"), "immer")
    out.append(f"| {f['name']} | {rarities[f['seltenheit']]['name']} | {num(f['cm'][0])}–{num(f['cm'][1])} cm | {weight} "
               f"| {num(f['preis'])} | {time} | {', '.join(f'`{b}`' for b in f['biome'])} |")
Path("FISCHLISTE.md").write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
