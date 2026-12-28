# Craftplay Angeln

Erweitertes Angel-Plugin für Purpur 26.3 (Java 25). Es ergänzt eigene Fischarten, ein Minispiel, Angel-Upgrades und ein Fischlexikon. Vanilla-Fische und ihre Rezepte bleiben unverändert.

## Funktionen

- **158 eigene Fische** mit eigenen Biomen und fünf Seltenheiten, siehe [FISCHLISTE.md](FISCHLISTE.md)
- **Minispiel beim Biss:** Schleichen bewegt die Markierung nach rechts, loslassen nach links. Sie muss im grünen Bereich bleiben. Seltene Fische wehren sich stärker.
- **Zufällige Größe und Qualität**, zum Beispiel „Goldforelle, 62 cm, ★★★“. Gutes Spielen verbessert die Qualität.
- **Verkaufen** über Vault, **braten** in Ofen, Räucherofen oder am Lagerfeuer, **ausstellen** im Rahmen oder ins **Lexikon eintragen**
- **Sechs Upgrades** mit je fünf Stufen, gespeichert auf der Angel: Schnur, Rolle, Griff, Köder, Haken und Lockstoff
- **Angel-Events** nach Zeitplan oder per Befehl: größte Gesamtlänge, kürzeste Gesamtlänge, seltenster Fisch oder meiste Fische, mit Leiste, Rangliste und Belohnungen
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
| `/angeln event` | Rangliste oder nächster Termin | `craftplayangeln.nutzen` |
| `/angeln event start [Art] [Minuten]` | Event starten (`gesamtlaenge`, `kuerzeste`, `seltenster`, `meiste`, `zufall`) | `craftplayangeln.admin` |
| `/angeln event ende` | Event sofort werten | `craftplayangeln.admin` |
| `/angeln event abbruch` | Event ohne Wertung beenden | `craftplayangeln.admin` |
| `/angeln gib <Spieler> <Fischkennung>` | Fisch vergeben | `craftplayangeln.admin` |
| `/angeln reload` | Einstellungen neu laden | `craftplayangeln.admin` |

## Dateien

- `config.yml`: Minispiel, Seltenheiten, Verkauf, Upgrades, Lexikon-Belohnungen und Events
- `fische.yml`: Fischarten und ihre Biome
- `nachrichten.yml`: alle Texte
- `spieler/`: Lexikon und Rekorde je Spieler

## Angel-Events

Gewertet werden nur eigene Fische aus dem Minispiel, die während des Events gefangen werden. Vanilla-Fische und vergebene Fische zählen nicht. Bei Gleichstand liegt vorne, wer den Stand zuerst erreicht hat. Bei der kürzesten Gesamtlänge wird erst ab 3 Fischen gewertet (`kuerzeste-mindestfaenge`). Zeitplan, Dauer, Mindestspielerzahl und Belohnungen stehen in der `config.yml` unter `event`. Ein Serverneustart bricht ein laufendes Event ohne Wertung ab.

## Umstieg von 0.2.0

Die alten Dateien können bleiben, für Events gelten dann die Standardwerte. Um sie anzupassen, den Abschnitt `event` aus der mitgelieferten [config.yml](src/main/resources/config.yml) in die eigene übernehmen.

## Umstieg von 0.1.0

Die alten Dateien `fische.yml`, `gebiete.yml` und `nachrichten.yml` in `plugins/CraftplayAngeln` vor dem Start sichern und löschen. Die `fische.yml` hat ein neues Format, die `gebiete.yml` entfällt.

## Bauen

Mit JDK 25 und Maven: `mvn clean package`. Die fertige JAR liegt danach in `target`.

## Bekannte Grenze

Ein Ofen brät den nächsten eigenen Fisch erst, wenn das fertige Gericht entnommen wurde (von Hand oder mit einem Trichter).
