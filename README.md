# Craftplay Angeln

Erweitertes Angel-Plugin für Purpur 26.3 (Java 25). Es ergänzt eigene Fischarten, ein Minispiel, Angel-Upgrades und ein Fischlexikon. Vanilla-Fische und ihre Rezepte bleiben unverändert.

## Funktionen

- **158 eigene Fische** mit eigenen Biomen und fünf Seltenheiten, siehe [FISCHLISTE.md](FISCHLISTE.md)
- **Minispiel beim Biss:** Schleichen bewegt die Markierung nach rechts, loslassen nach links. Sie muss im grünen Bereich bleiben. Seltene Fische wehren sich stärker.
- **Zufällige Größe und Qualität**, zum Beispiel „Goldforelle, 62 cm, ★★★“. Gutes Spielen verbessert die Qualität.
- **Verkaufen** über Vault, **braten** in Ofen, Räucherofen oder am Lagerfeuer, **ausstellen** im Rahmen oder ins **Lexikon eintragen**
- **Sechs Upgrades** mit je fünf Stufen, gespeichert auf der Angel: Schnur, Rolle, Griff, Köder, Haken und Lockstoff
- **Fischlexikon** mit entdeckten Arten, eigenem Rekord und einmaligen Belohnungen bei 10, 25, 50, 75 und 100 % aller Arten

## Vanilla-Fische

Ein einstellbarer Teil der Bisse (`vanilla-anteil`, Standard 35 %) läuft komplett wie in Vanilla ab, samt Schätzen und Müll. Eigene Fische basieren technisch auf Kabeljau oder Lachs, werden aber in Werkbank, Crafter, beim Handel und als Tierfutter nicht angenommen. So geht kein wertvoller Fang in einem fremden Rezept verloren.

## Installation

1. `CraftplayAngeln-<Version>.jar` in den Ordner `plugins` legen.
2. Für Verkauf und Geldkosten Vault und ein Wirtschafts-Plugin installieren. Ohne beides kosten Upgrades nur Erfahrungslevel, und der Verkauf ist aus.
3. Server starten. Einstellungen liegen in `plugins/CraftplayAngeln`, neu laden mit `/angeln reload`.

## Befehle

| Befehl | Wirkung | Recht |
|---|---|---|
| `/angeln` | Hauptmenü | `craftplayangeln.nutzen` |
| `/fischlexikon`, `/lexikon` | Fischlexikon | `craftplayangeln.nutzen` |
| `/angeln eintragen` | Fisch in der Hand eintragen | `craftplayangeln.nutzen` |
| `/angeln verkaufen` | Fische verkaufen | `craftplayangeln.verkaufen` |
| `/angeln upgrades` | Angel in der Haupthand verbessern | `craftplayangeln.upgrade` |
| `/angeln gib <Spieler> <Fischkennung>` | Fisch vergeben | `craftplayangeln.admin` |
| `/angeln reload` | Einstellungen neu laden | `craftplayangeln.admin` |

## Dateien

- `config.yml`: Minispiel, Seltenheiten, Verkauf, Upgrades und Lexikon-Belohnungen
- `fische.yml`: Fischarten und ihre Biome
- `nachrichten.yml`: alle Texte
- `spieler/`: Lexikon und Rekorde je Spieler

## Umstieg von 0.1.0

Die alten Dateien `fische.yml`, `gebiete.yml` und `nachrichten.yml` in `plugins/CraftplayAngeln` vor dem Start sichern und löschen. Die `fische.yml` hat ein neues Format, die `gebiete.yml` entfällt.

## Bauen

Mit JDK 25 und Maven: `mvn clean package`. Die fertige JAR liegt danach in `target`.

## Bekannte Grenze

Ein Ofen brät den nächsten eigenen Fisch erst, wenn das fertige Gericht entnommen wurde (von Hand oder mit einem Trichter).
