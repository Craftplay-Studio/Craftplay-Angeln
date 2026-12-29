"""Zeichnet dist/Vorschau.png aus dem fertigen Resourcepack, vorher `mvn package` ausführen (braucht Pillow).

Das Minispiel stammt aus target/minispiel-beispiele.txt, also aus dem echten Code; die Menüs sind nachgestellt.
"""
import json
import pathlib

from PIL import Image, ImageDraw, ImageFont

WURZEL = pathlib.Path(__file__).resolve().parent.parent
PACK = WURZEL / 'resourcepack/assets/craftplay_angeln'


def text(bild, mitte, y, inhalt, farbe='#ffe2a0'):
    d = ImageDraw.Draw(bild)
    d.fontmode = '1'
    schrift = ImageFont.truetype('verdana.ttf', 9)
    d.text((mitte - d.textlength(inhalt, font=schrift) // 2, y - 2), inhalt, fill=farbe, font=schrift)


def menue(name, titel, symbole):
    bild = Image.new('RGBA', (184, 226))
    bild.alpha_composite(Image.open(PACK / f'textures/gui/{name}.png').convert('RGBA'), (4, 2))
    for slot, symbol in symbole.items():
        x, y = 12 + 18 * (slot % 9), 20 + 18 * (slot // 9)
        s = Image.open(PACK / f'textures/item/{symbol}.png').convert('RGBA')
        bild.alpha_composite(s, (x - (s.width - 16) // 2, y - (s.height - 16) // 2))
    text(bild, 92, 8, titel)
    text(bild, 34, 131, 'Inventar', '#404040')
    return bild


def spiel(zeile, titel):
    bild = Image.new('RGBA', (164, 42))
    zeichen = {}
    for p in json.loads((PACK / 'font/spiel.json').read_text())['providers']:
        if p['type'] == 'space':
            abstand = p['advances']
        else:
            zeichen[p['chars'][0]] = (Image.open(PACK / 'textures' / p['file'].split(':')[1]).convert('RGBA'), 13 - p['ascent'])
    x = 0
    for c in zeile:
        if c in abstand:
            x += abstand[c]
        else:
            b, y = zeichen[c]
            bild.alpha_composite(b, (4 + x, 2 + y))
            x += b.width + 1
    text(bild, 82, 8, titel)
    return bild


zeilen = (WURZEL / 'target/minispiel-beispiele.txt').read_text(encoding='utf-8').splitlines()
fuss = {45: 'zurueck', 53: 'schliessen'}
teile = [
    (menue('haupt', 'Angeln', {28: 'lexikon', 30: 'verkaufen', 32: 'upgrades', 34: 'event', 49: 'hilfe', 53: 'schliessen'}), 0, 0),
    (menue('liste', 'Fischlexikon', {**{i: 'gefangen' if i % 7 == 3 else 'unbekannt' for i in range(45)}, **fuss, 48: 'vorherige', 49: 'fortschritt', 50: 'naechste'}), 184, 0),
    (menue('verkauf', 'Fische verkaufen', {**fuss, 49: 'alle'}), 0, 226),
    (menue('upgrade', 'Angel verbessern', {**fuss, 28: 'schnur', 29: 'rolle', 30: 'griff', 32: 'koeder', 33: 'haken', 34: 'lockstoff',
                                           37: 'stufe_3', 38: 'stufe_5', 39: 'stufe_0', 41: 'stufe_1', 42: 'stufe_2', 43: 'stufe_4'}), 184, 226),
] + [(spiel(z, t), 10 + (i % 2) * 182, 460 + (i // 2) * 44) for i, (z, t) in enumerate(zip(zeilen, ('Linksklick im Grünen!', 'Treffer!', 'Daneben!')))]
flaeche = Image.new('RGBA', (368, 552), '#5a7a50')
for bild, x, y in teile:
    flaeche.alpha_composite(bild, (x, y))
flaeche.resize((1104, 1656), Image.Resampling.NEAREST).convert('RGB').save(WURZEL / 'dist/Vorschau.png')
