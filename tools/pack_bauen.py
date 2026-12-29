"""Baut das Resourcepack im Stil des Craftplay-Rezeptbuchs: python tools/pack_bauen.py (braucht Pillow)

Ergebnis: dist/CraftplayAngeln-ResourcePack.zip und die SHA-1-Datei daneben.
Alles liegt im eigenen Namensraum "craftplay_angeln" und lässt sich so in ein vorhandenes Pack kopieren.
Zeichen und Maße müssen zu Graphics.java und ReelGraphic.java passen.
"""
import hashlib
import json
import pathlib
import shutil
import zipfile

from PIL import Image, ImageDraw

WURZEL = pathlib.Path(__file__).resolve().parent.parent
NAME = 'craftplay_angeln'
GOLD, GOLD_DUNKEL, RAND = '#c08c3a', '#7c5420', '#1d110a'


def h(farbe):
    farbe = farbe.lstrip('#')
    return tuple(int(farbe[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def sh(farbe, anteil):
    """Heller (positiv) oder dunkler (negativ)."""
    basis = h(farbe) if isinstance(farbe, str) else farbe
    ziel = 0 if anteil < 0 else 255
    return tuple(int(basis[i] * (1 - abs(anteil)) + ziel * abs(anteil)) for i in range(3)) + (255,)


def neu(breite=16, hoehe=16):
    bild = Image.new('RGBA', (breite, hoehe))
    return bild, ImageDraw.Draw(bild)


def umriss(bild, staerke=.62):
    aus = bild.copy()
    for y in range(bild.height):
        for x in range(bild.width):
            if bild.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                a, b = x + dx, y + dy
                if 0 <= a < bild.width and 0 <= b < bild.height and bild.getpixel((a, b))[3]:
                    aus.putpixel((x, y), sh(bild.getpixel((a, b)), -staerke))
                    break
    return aus


# ---------- Symbole, 16x16 ----------

def fisch(farbe, bauch, auge='#1c1712'):
    bild, d = neu()
    d.ellipse((4, 4, 14, 11), fill=h(farbe))
    d.polygon([(5, 7), (1, 4), (1, 11), (5, 8)], fill=sh(farbe, -.2))
    d.polygon([(7, 4), (10, 2), (11, 4)], fill=sh(farbe, -.2))
    d.line([(7, 10), (11, 10)], fill=h(bauch))
    d.line([(6, 9), (12, 9)], fill=h(bauch))
    d.line([(7, 5), (11, 5)], fill=sh(farbe, .35))
    d.point((12, 7), h(auge))
    d.line([(9, 6), (9, 8)], fill=sh(farbe, -.3))
    return umriss(bild)


def unbekannt():
    bild = fisch('#5a4632', '#4d3b29', '#2a1c12')
    d = ImageDraw.Draw(bild)
    d.line([(7, 5), (9, 5)], fill=h('#c9a15a'))
    d.point([(10, 6), (9, 7), (8, 8), (8, 10)], h('#c9a15a'))
    return bild


def gefangen():
    bild, d = neu()
    d.rectangle((2, 1, 13, 14), fill=h('#efe3c4'))
    d.ellipse((6, 4, 11, 8), fill=h('#57a7d9'))
    d.polygon([(6, 6), (4, 4), (4, 8)], fill=h('#3f7fa8'))
    d.point((10, 5), h('#1c1712'))
    for y in (10, 12):
        d.line([(4, y), (11, y)], fill=h('#a08a64'))
    return umriss(bild)


def buch():
    bild, d = neu()
    d.rectangle((2, 1, 13, 14), fill=h('#2f6f8f'))
    d.line([(2, 1), (2, 14)], fill=h('#1d4a61'))
    d.line([(3, 1), (3, 14)], fill=h('#24586f'))
    d.rectangle((4, 13, 13, 14), fill=h('#efe3c4'))
    d.ellipse((6, 5, 11, 9), fill=h('#e2b14c'))
    d.polygon([(6, 7), (5, 5), (5, 9)], fill=h('#e2b14c'))
    d.point((10, 6), h('#1c1712'))
    return umriss(bild)


def muenzen():
    bild, d = neu()
    for x, y in ((2, 9), (8, 9), (5, 3)):
        d.ellipse((x, y - 1, x + 6, y + 4), fill=h('#b57d20'))
        d.ellipse((x, y - 2, x + 6, y + 2), fill=h('#f0c04a'))
        d.line([(x + 2, y - 1), (x + 4, y - 1)], fill=h('#fff0bf'))
        d.line([(x + 2, y + 1), (x + 4, y + 1)], fill=h('#c98f2c'))
    return umriss(bild)


def angel():
    bild, d = neu()
    d.line([(2, 14), (12, 2)], fill=h('#9a6b3a'), width=2)
    d.line([(3, 12), (12, 2)], fill=h('#c79a5e'))
    d.ellipse((4, 9, 7, 12), fill=h('#b4bac6'))
    d.line([(13, 2), (13, 10)], fill=h('#e9e9ee'))
    d.arc((10, 8, 13, 13), 0, 180, fill=h('#b4bac6'))
    return umriss(bild, .5)


def pokal():
    bild, d = neu()
    d.arc((1, 2, 6, 8), 90, 270, fill=h('#c98f2c'))
    d.arc((9, 2, 14, 8), 270, 90, fill=h('#c98f2c'))
    d.polygon([(4, 1), (11, 1), (11, 6), (9, 9), (6, 9), (4, 6)], fill=h('#f0c04a'))
    d.line([(5, 2), (5, 6)], fill=h('#fff0bf'))
    d.rectangle((7, 9, 8, 11), fill=h('#c98f2c'))
    d.rectangle((4, 12, 11, 14), fill=h('#8c3b2e'))
    d.line([(4, 12), (11, 12)], fill=h('#b9584a'))
    return umriss(bild)


def hilfe():
    bild, d = neu()
    d.rectangle((2, 1, 13, 14), fill=h('#efe3c4'))
    d.line([(6, 4), (9, 4)], fill=h('#7a2620'))
    d.point([(5, 5), (10, 5), (10, 6), (9, 7), (8, 8), (8, 9), (8, 11)], h('#7a2620'))
    d.point([(5, 4), (9, 5), (9, 6), (7, 8), (7, 9), (7, 11), (10, 4)], h('#7a2620'))
    return umriss(bild)


def truhe(offen=False):
    bild, d = neu()
    d.rectangle((2, 7, 13, 13), fill=h('#93683a'))
    d.rectangle((2, 3 if not offen else 1, 13, 6 if not offen else 3), fill=h('#b27f48'))
    if offen:
        d.rectangle((3, 4, 12, 6), fill=h('#33200f'))
        d.line([(4, 6), (11, 6)], fill=h('#f0c04a'))
        d.point([(5, 5), (8, 5), (10, 5)], h('#fff0bf'))
    d.line([(2, 13), (13, 13)], fill=h('#6e4a26'))
    d.line([(2, 7), (13, 7)], fill=h('#5d3d1d'))
    d.rectangle((7, 6, 8, 9), fill=h('#e2b14c'))
    return umriss(bild)


def zurueck():
    bild, d = neu()
    g = h('#e2b14c')
    d.arc((3, 4, 13, 13), 270, 90, fill=g, width=2)
    d.line([(5, 5), (8, 5)], fill=g, width=2)
    d.line([(5, 12), (8, 12)], fill=g, width=2)
    d.polygon([(1, 5), (5, 1), (5, 9)], fill=g)
    return umriss(bild)


def pfeil(links=False):
    bild, d = neu()
    d.polygon([(9, 3), (14, 8), (14, 7), (9, 12)], fill=h('#e2b14c'))
    d.rectangle((2, 6, 9, 9), fill=h('#e2b14c'))
    d.line([(2, 6), (9, 6)], fill=sh('#e2b14c', .4))
    bild = umriss(bild)
    return bild.transpose(Image.Transpose.FLIP_LEFT_RIGHT) if links else bild


def kreuz():
    bild, d = neu()
    d.line([(4, 4), (11, 11)], fill=h('#d9483b'), width=3)
    d.line([(11, 4), (4, 11)], fill=h('#d9483b'), width=3)
    return umriss(bild)


def haken_gruen():
    bild, d = neu()
    d.line([(3, 8), (6, 11)], fill=h('#5cbf4a'), width=3)
    d.line([(6, 11), (12, 4)], fill=h('#5cbf4a'), width=3)
    return umriss(bild)


def warnung():
    bild, d = neu()
    d.polygon([(7, 1), (8, 1), (14, 13), (1, 13)], fill=h('#d9483b'))
    d.rectangle((7, 5, 8, 9), fill=h('#ffffff'))
    d.rectangle((7, 11, 8, 12), fill=h('#ffffff'))
    return umriss(bild)


def schnur():
    bild, d = neu()
    d.rectangle((3, 2, 12, 3), fill=h('#b27f48'))
    d.rectangle((3, 12, 12, 13), fill=h('#93683a'))
    d.rectangle((4, 4, 11, 11), fill=h('#d8dbe4'))
    for y in (5, 7, 9, 11):
        d.line([(4, y), (11, y - 1)], fill=h('#9aa1ad'))
    d.line([(12, 9), (14, 12)], fill=h('#e9e9ee'))
    return umriss(bild, .5)


def rolle():
    bild, d = neu()
    d.ellipse((2, 3, 11, 12), fill=h('#8d93a0'))
    d.ellipse((4, 5, 9, 10), fill=h('#565b66'))
    d.rectangle((6, 7, 7, 8), fill=h('#e2b14c'))
    d.arc((2, 3, 11, 12), 180, 290, fill=h('#d5dae4'))
    d.line([(7, 7), (13, 7)], fill=h('#b4bac6'))
    d.rectangle((12, 5, 14, 9), fill=h('#a83a32'))
    return umriss(bild)


def griff():
    bild, d = neu()
    d.line([(3, 13), (11, 5)], fill=h('#7a4f28'), width=4)
    d.line([(3, 11), (10, 4)], fill=h('#b27f48'))
    for i in range(3):
        d.line([(4 + i * 3, 10 - i * 3), (6 + i * 3, 12 - i * 3)], fill=h('#e2b14c'))
    d.line([(12, 4), (14, 2)], fill=h('#c79a5e'), width=2)
    return umriss(bild)


def koeder():
    bild, d = neu()
    d.line([(3, 12), (5, 9), (8, 10), (10, 7), (9, 4), (12, 3)], fill=h('#d0596a'), width=3, joint='curve')
    d.line([(3, 11), (5, 8), (8, 9), (9, 7), (8, 4), (11, 2)], fill=h('#f09aa5'))
    d.point((12, 3), h('#1c1712'))
    return umriss(bild)


def haken():
    bild, d = neu()
    d.arc((3, 5, 11, 14), 0, 180, fill=h('#b4bac6'), width=2)
    d.line([(10, 3), (10, 10)], fill=h('#d5dae4'), width=2)
    d.line([(3, 7), (3, 10)], fill=h('#b4bac6'), width=2)
    d.polygon([(2, 8), (4, 5), (6, 8)], fill=h('#d5dae4'))
    d.ellipse((8, 1, 12, 4), outline=h('#e2b14c'))
    return umriss(bild)


def lockstoff():
    bild, d = neu()
    d.rectangle((6, 1, 9, 2), fill=h('#93683a'))
    d.rectangle((6, 3, 9, 5), fill=h('#cfe6ee'))
    d.ellipse((3, 5, 12, 14), fill=h('#cfe6ee'))
    d.pieslice((4, 6, 11, 13), 0, 180, fill=h('#35b58f'))
    d.line([(4, 9), (11, 9)], fill=h('#7fe3c4'))
    d.point([(7, 11), (9, 10)], h('#c9fff0'))
    return umriss(bild)


def knopf(bild):
    """Holzknopf mit Goldrand, 18x18, wie im Rezeptbuch."""
    flaeche, d = neu(18, 18)
    d.rectangle((0, 0, 17, 17), fill=h('#a87430'))
    d.rectangle((1, 1, 16, 16), fill=h('#6d4519'))
    d.line([(1, 1), (16, 1)], fill=h('#8f5e26'))
    d.line([(1, 16), (16, 16)], fill=h('#4a2e10'))
    flaeche.alpha_composite(bild, (1, 1))
    return flaeche


def tafel(bild):
    """Großer Knopf, 26x26, mit dem Goldrahmen des Ergebnisfelds aus dem Rezeptbuch."""
    flaeche, d = neu(26, 26)
    d.rectangle((0, 0, 25, 25), fill=h(GOLD), outline=h('#1a0f08'))
    d.line([(1, 1), (24, 1)], fill=h('#e2b14c'))
    d.rectangle((2, 2, 23, 23), fill=h('#7a4f1c'))
    d.rectangle((4, 4, 21, 21), fill=h('#4a3218'))
    d.line([(4, 4), (21, 4)], fill=h('#160d07'))
    d.line([(4, 4), (4, 21)], fill=h('#160d07'))
    flaeche.alpha_composite(bild, (5, 5))
    return flaeche


def mittig(bild):
    """32x32: Andere Größen würden die Fernsicht aller Blocktexturen verschlechtern."""
    flaeche, _ = neu(32, 32)
    flaeche.alpha_composite(bild, ((32 - bild.width) // 2, (32 - bild.height) // 2))
    return flaeche


def stufe(voll):
    """Fünf Punkte unter einer Verbesserung."""
    bild, d = neu()
    for i in range(5):
        x = 1 + i * 3
        d.rectangle((x, 2, x + 1, 6), fill=h('#f0c04a' if i < voll else '#21150c'))
        d.point([(x, 2), (x + 1, 2)], h('#fff0bf' if i < voll else '#160d07'))
        d.point([(x, 6), (x + 1, 6)], h('#b57d20' if i < voll else '#5d4223'))
    return bild


# Name wie im Plugin -> Bild, Rahmen (None, knopf oder tafel)
SYMBOLE = {
    'lexikon': (buch(), tafel), 'verkaufen': (muenzen(), tafel), 'upgrades': (angel(), tafel), 'event': (pokal(), tafel),
    'hilfe': (hilfe(), knopf), 'schliessen': (kreuz(), knopf), 'zurueck': (zurueck(), knopf),
    'vorherige': (pfeil(True), knopf), 'naechste': (pfeil(), knopf),
    'fortschritt': (truhe(), knopf), 'belohnung': (truhe(True), knopf),
    'alle': (muenzen(), knopf), 'bestaetigen': (haken_gruen(), knopf), 'warnung': (warnung(), None),
    'unbekannt': (unbekannt(), None), 'gefangen': (gefangen(), None),
    'schnur': (schnur(), knopf), 'rolle': (rolle(), knopf), 'griff': (griff(), knopf),
    'koeder': (koeder(), knopf), 'haken': (haken(), knopf), 'lockstoff': (lockstoff(), knopf),
    **{f'stufe_{i}': (stufe(i), None) for i in range(6)},
}


# ---------- Menüs, 176x222 ----------

def ort(slot):
    return 8 + 18 * (slot % 9), 18 + 18 * (slot // 9)


def feld(d, x, y, gross=False):
    d.rectangle((x - 1, y - 1, x + 16, y + 16), fill=h('#2a1c12'))
    d.rectangle((x, y, x + 15, y + 15), fill=h('#4a3218' if gross else '#3b291b'))
    d.line([(x - 1, y - 1), (x + 16, y - 1)], fill=h('#160d07'))
    d.line([(x - 1, y - 1), (x - 1, y + 16)], fill=h('#160d07'))
    d.line([(x, y + 16), (x + 16, y + 16)], fill=h('#7a5a36'))
    d.line([(x + 16, y), (x + 16, y + 16)], fill=h('#7a5a36'))


def holz(bild, breite, hoehe):
    """Holztafel mit Goldrand."""
    d = ImageDraw.Draw(bild)
    d.rounded_rectangle((0, 0, breite - 1, hoehe - 1), 4, fill=h('#54381f'), outline=h(RAND))
    for y in range(2, hoehe - 2):
        for x in range(2, breite - 2):
            if y % 9 == 0:
                bild.putpixel((x, y), h('#432c18'))
            elif (x * 7 + (y // 9 * 53)) % 41 < 3 or (x + y // 9 * 37) % 61 == 0:
                bild.putpixel((x, y), h('#4c321b'))
    d.rounded_rectangle((1, 1, breite - 2, hoehe - 2), 3, outline=h(GOLD))
    d.rounded_rectangle((2, 2, breite - 3, hoehe - 3), 3, outline=h(GOLD_DUNKEL))


def ecken(d, breite, hoehe):
    for x in (3, breite - 7):
        for y in (3, hoehe - 7):
            d.rectangle((x, y, x + 3, y + 3), fill=h('#e2b14c'))
            d.point((x, y), h('#fff0bf'))


def banner(d, links, rechts, oben, unten, farbe):
    for x in (links - 4, rechts + 1):
        d.rectangle((x, oben + 3, x + 3, unten - 3), fill=sh(farbe, -.3), outline=h(RAND))
    d.rectangle((links, oben, rechts, unten), fill=h(farbe), outline=h(RAND))
    d.line([(links + 1, oben + 1), (rechts - 1, oben + 1)], fill=sh(farbe, .22))
    d.line([(links + 1, unten - 1), (rechts - 1, unten - 1)], fill=sh(farbe, -.3))


def see(bild):
    """Bild im Hauptmenü: See mit Schwimmer und Fischen."""
    d = ImageDraw.Draw(bild)
    x1, y1, x2, y2 = 9, 20, 166, 60
    d.rectangle((x1 - 2, y1 - 2, x2 + 2, y2 + 2), fill=h(GOLD), outline=h('#1a0f08'))
    d.rectangle((x1, y1, x2, y2), fill=h('#e9b872'))
    for y, farbe in ((20, '#5b7fa3'), (24, '#86a0ad'), (28, '#c4b28f'), (32, '#e9b872')):
        d.rectangle((x1, y, x2, y + 3), fill=h(farbe))
    d.ellipse((124, 25, 136, 37), fill=h('#ffe9a8'))
    for mitte, hoch, weit in ((26, 13, 26), (62, 8, 22), (98, 11, 24), (152, 9, 20)):
        for i in range(hoch):
            halb = weit * (i + 1) // hoch
            d.line([(max(x1, mitte - halb), 36 - hoch + i), (min(x2, mitte + halb), 36 - hoch + i)], fill=h('#4d6b58' if hoch > 9 else '#5f7d62'))
    for y in range(36, y2 + 1):
        d.line([(x1, y), (x2, y)], fill=sh('#2f7d9c', -(y - 36) / 55))
    d.line([(x1, 36), (x2, 36)], fill=h('#a9dcef'))
    for y, versatz in ((39, 0), (43, 9), (49, 4), (56, 13)):
        for x in range(x1 + 3 + versatz, x2 - 6, 23):
            d.line([(x, y), (x + 5, y)], fill=sh('#4f9dba', -(y - 36) / 60))
    for x in range(126, 135, 2):
        d.point([(x, 38), (x + 1, 41)], h('#ffe9a8'))
    # Steg mit Angel
    d.rectangle((x1, 33, 34, 35), fill=h('#93683a'))
    d.line([(x1, 33), (34, 33)], fill=h('#c79a5e'))
    for x in (13, 29):
        d.rectangle((x, 36, x + 2, 46), fill=h('#5d3d1d'))
    d.line([(27, 32), (52, 22)], fill=h('#7a4f28'), width=2)
    d.line([(52, 22), (74, 35)], fill=h('#e9e9ee'))
    d.rectangle((73, 34, 76, 36), fill=h('#d9483b'))
    d.rectangle((73, 37, 76, 38), fill=h('#ffffff'))
    for x, y, farbe, bauch in ((82, 43, '#e08a2c', '#ffd890'), (112, 44, '#57a7d9', '#cfeaf5'), (44, 43, '#6fae5a', '#d3e8b0')):
        bild.alpha_composite(fisch(farbe, bauch), (x, y))
    for x, y in ((99, 44), (101, 41), (130, 48), (62, 46)):
        d.point([(x, y), (x + 1, y)], h('#cfeaf5'))


def hintergrund(felder=(), rahmen=None, bildmotiv=False):
    bild, d = neu(176, 222)
    holz(bild, 176, 222)
    d.rectangle((5, 16, 170, 126), fill=h('#2f2117'), outline=h('#1a0f08'))
    banner(d, 18, 157, 2, 15, '#7a2620')
    ecken(d, 176, 222)
    d.rectangle((5, 127, 66, 137), fill=h('#c9a15a'), outline=h(RAND))
    d.line([(6, 128), (65, 128)], fill=h('#e3c07d'))
    if bildmotiv:
        see(bild)
    if rahmen is not None:
        x, y = ort(rahmen)
        d.rectangle((x - 5, y - 5, x + 20, y + 20), fill=h(GOLD), outline=h('#1a0f08'))
        d.rectangle((x - 3, y - 3, x + 18, y + 18), fill=h('#7a4f1c'))
        feld(d, x, y, True)
    for slot in felder:
        feld(d, *ort(slot))
    for zeile in range(3):
        for spalte in range(9):
            feld(d, 8 + 18 * spalte, 140 + 18 * zeile)
    for spalte in range(9):
        feld(d, 8 + 18 * spalte, 198)
    return bild


# Reihenfolge wie in Graphics.Background, ab Zeichen U+E000
HINTERGRUENDE = {
    'haupt': hintergrund(bildmotiv=True),
    'liste': hintergrund(range(45)),
    'verkauf': hintergrund(range(36)),
    'upgrade': hintergrund(rahmen=13),
}


# ---------- Minispiel ----------
# Maße in Bildpunkten der Schrift; die Anzeige in der Bildmitte ist doppelt so groß.
S_BREITE, S_HOEHE = 156, 38
BAHN_X, BAHN_BREITE = 8, 140
BAHN_Y, BAHN_HOEHE = 17, 10
ZUG_Y, ZUG_HOEHE = 30, 4


def spielrahmen(farbe):
    bild, d = neu(S_BREITE, S_HOEHE)
    holz(bild, S_BREITE, S_HOEHE)
    ecken(d, S_BREITE, S_HOEHE)
    banner(d, 14, S_BREITE - 15, 1, 14, farbe)
    for y, hoehe in ((BAHN_Y, BAHN_HOEHE), (ZUG_Y, ZUG_HOEHE)):
        d.rectangle((BAHN_X - 1, y - 1, BAHN_X + BAHN_BREITE, y + hoehe), fill=h('#160d07'))
        d.line([(BAHN_X, y + hoehe), (BAHN_X + BAHN_BREITE, y + hoehe)], fill=h('#7a5a36'))
        d.line([(BAHN_X + BAHN_BREITE, y), (BAHN_X + BAHN_BREITE, y + hoehe)], fill=h('#7a5a36'))
    for y in range(BAHN_HOEHE):
        d.line([(BAHN_X, BAHN_Y + y), (BAHN_X + BAHN_BREITE - 1, BAHN_Y + y)], fill=sh('#24566d', -y / 22))
    for x in range(BAHN_X + 2, BAHN_X + BAHN_BREITE - 6, 14):
        d.line([(x, BAHN_Y + 2), (x + 3, BAHN_Y + 2)], fill=h('#3a7690'))
        d.line([(x + 7, BAHN_Y + 6), (x + 10, BAHN_Y + 6)], fill=h('#2c6279'))
    d.rectangle((BAHN_X, ZUG_Y, BAHN_X + BAHN_BREITE - 1, ZUG_Y + ZUG_HOEHE - 1), fill=h('#2a1c12'))
    for i in range(1, 4):
        x = BAHN_X + BAHN_BREITE * i // 4
        d.line([(x, ZUG_Y), (x, ZUG_Y + ZUG_HOEHE - 1)], fill=h('#4a3218'))
    return bild


def streifen(breite, farben):
    bild, d = neu(breite, len(farben))
    for y, farbe in enumerate(farben):
        d.line([(0, y), (breite - 1, y)], fill=h(farbe))
    return bild


def strich():
    """Zeiger mit Goldspitzen, 5 breit; die Mitte ist die gewertete Stelle."""
    bild, d = neu(5, 14)
    d.rectangle((1, 1, 3, 12), fill=h(RAND))
    d.line([(2, 0), (2, 13)], fill=h('#fff6dc'))
    d.rectangle((0, 0, 4, 1), fill=h('#e2b14c'))
    d.rectangle((0, 12, 4, 13), fill=h('#e2b14c'))
    d.line([(1, 2), (3, 2)], fill=h('#a87430'))
    d.line([(1, 11), (3, 11)], fill=h('#a87430'))
    d.line([(1, 0), (3, 0)], fill=h('#fff0bf'))
    return bild


def kleiner_fisch():
    bild, d = neu(11, 8)
    d.ellipse((3, 1, 9, 6), fill=h('#f09a3a'))
    d.polygon([(3, 4), (1, 1), (1, 6)], fill=h('#c96f1e'))
    d.line([(5, 5), (7, 5)], fill=h('#ffd890'))
    d.line([(5, 2), (7, 2)], fill=h('#ffc277'))
    d.point((8, 3), h('#1c1712'))
    return umriss(bild)


GRUEN = ['#a6f08a', '#6fd65a', '#5cbf4a', '#5cbf4a', '#53b043', '#4ca43d', '#45983a', '#3e8a34', '#357a2d', '#2b6525']
MITTE = ['#ffffff', '#e4ffd6', '#c9f7b4', '#c9f7b4', '#bdf0a6', '#b3e89c', '#a9df92', '#9cd286', '#8dc478', '#7ab067']
BLAU = ['#a9dcef', '#57a7d9', '#3f8cc0', '#2f6f9c']
ROT = ['#ffb0a0', '#e0564a', '#c23c32', '#962a22']

# Zeichen -> Name, Bild, Zeile im Rahmen
SPIEL = {
    0xE000: ('rahmen', spielrahmen('#7a2620'), 0),
    0xE001: ('rahmen_treffer', spielrahmen('#2f6b2a'), 0),
    0xE002: ('rahmen_daneben', spielrahmen('#a8231a'), 0),
    0xE003: ('strich', strich(), 15),
    0xE004: ('fisch', kleiner_fisch(), 28),
    0xE005: ('mitte', streifen(1, MITTE), BAHN_Y),
    0xE006: ('kante', streifen(1, ['#24591f'] * BAHN_HOEHE), BAHN_Y),
}
for bit in range(8):
    SPIEL[0xE010 + bit] = (f'gruen_{1 << bit}', streifen(1 << bit, GRUEN), BAHN_Y)
    SPIEL[0xE020 + bit] = (f'zug_{1 << bit}', streifen(1 << bit, BLAU), ZUG_Y)
    SPIEL[0xE030 + bit] = (f'gefahr_{1 << bit}', streifen(1 << bit, ROT), ZUG_Y)


def abstaende():
    werte = {}
    for bit in range(8):
        werte[chr(0xF800 + bit)] = -(1 << bit)
        werte[chr(0xF810 + bit)] = 1 << bit
    return {'type': 'space', 'advances': werte}


def zeichen(datei, bild, zeile, code):
    # Text hat seine Oberkante 7 über der Grundlinie und steht 6 unter dem oberen Bildrand.
    return {'type': 'bitmap', 'file': f'{NAME}:{datei}.png', 'ascent': 13 - zeile, 'height': bild.height, 'chars': [chr(code)]}


def bauen():
    ordner = WURZEL / 'resourcepack'
    shutil.rmtree(ordner / 'assets' / NAME, ignore_errors=True)
    dateien = {}

    def lege(pfad, inhalt):
        ziel = ordner / pfad
        ziel.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(inhalt, Image.Image):
            inhalt.save(ziel)
        else:
            ziel.write_text(json.dumps(inhalt, ensure_ascii=True, indent=2) + '\n', encoding='utf-8', newline='\n')
        dateien[pfad] = ziel

    lege('pack.mcmeta', {'pack': {'description': 'Craftplay Angeln', 'min_format': 97, 'max_format': 999}})
    lege('pack.png', tafel(fisch('#e08a2c', '#ffd890')).resize((130, 130), Image.Resampling.NEAREST))
    menue = [abstaende()]
    for i, (name, bild) in enumerate(HINTERGRUENDE.items()):
        lege(f'assets/{NAME}/textures/gui/{name}.png', bild)
        menue.append(zeichen(f'gui/{name}', bild, 0, 0xE000 + i))
    lege(f'assets/{NAME}/font/gui.json', {'providers': menue})
    spiel = [abstaende()]
    for code, (name, bild, zeile) in SPIEL.items():
        lege(f'assets/{NAME}/textures/spiel/{name}.png', bild)
        spiel.append(zeichen(f'spiel/{name}', bild, zeile, code))
    lege(f'assets/{NAME}/font/spiel.json', {'providers': spiel})
    for name, (bild, rahmen) in SYMBOLE.items():
        lege(f'assets/{NAME}/textures/item/{name}.png', mittig(rahmen(bild)) if rahmen else bild)
        modell = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NAME}:item/{name}'}}
        item = {'model': {'type': 'minecraft:model', 'model': f'{NAME}:item/{name}'}}
        if rahmen:
            modell['display'] = {'gui': {'scale': [2, 2, 1]}}
            item['oversized_in_gui'] = True  # sonst schneidet Minecraft den Rand des Knopfs ab
        lege(f'assets/{NAME}/models/item/{name}.json', modell)
        lege(f'assets/{NAME}/items/{name}.json', item)

    dist = WURZEL / 'dist'
    dist.mkdir(exist_ok=True)
    paket = dist / 'CraftplayAngeln-ResourcePack.zip'
    with zipfile.ZipFile(paket, 'w', zipfile.ZIP_DEFLATED) as z:
        for pfad in sorted(dateien):
            # Feste Zeit, damit gleiche Inhalte immer dieselbe Prüfsumme ergeben.
            eintrag = zipfile.ZipInfo(pfad, (2026, 1, 1, 0, 0, 0))
            eintrag.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(eintrag, dateien[pfad].read_bytes())
    summe = hashlib.sha1(paket.read_bytes()).hexdigest()
    (dist / 'CraftplayAngeln-ResourcePack.sha1').write_text(summe + '\n', newline='\n')
    print(f'{paket.name}: {len(dateien)} Dateien, sha1 {summe}')


if __name__ == '__main__':
    bauen()
