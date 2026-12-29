# Craftplay Angeln

Erweitertes Angel-Plugin für Purpur 26.3 (Java 25). Es ergänzt eigene Fischarten, ein Minispiel, Angel-Upgrades und ein Fischlexikon. Vanilla-Fische und ihre Rezepte bleiben unverändert.

## Funktionen

- **158 eigene Fische** mit eigenen Biomen und fünf Seltenheiten, siehe [FISCHLISTE.md](FISCHLISTE.md)
- **Minispiel beim Biss:** Ein Strich fährt hin und her. Ein Linksklick im grünen Bereich holt den Fisch heran, daneben wirft zurück. Bei seltenen Fischen ist der Strich schneller, der Bereich schmaler, und es sind mehrere Treffer nötig.
- **Zufällige Größe und Qualität**, zum Beispiel „Goldforelle, 62 cm, ★★★“. Genaues Treffen verbessert die Qualität.
- **Verkaufen** über Vault, **braten** in Ofen, Räucherofen oder am Lagerfeuer, **ausstellen** im Rahmen
- **Sechs Upgrades** mit je fünf Stufen, gespeichert auf der Angel: Schnur, Rolle, Griff, Köder, Haken und Lockstoff
- **Angel-Events** nach Zeitplan oder per Befehl: größte Gesamtlänge, kürzeste Gesamtlänge, seltenster Fisch oder meiste Fische, mit Leiste, Rangliste und Belohnungen
- **Fischlexikon** mit automatischem Eintrag neuer Arten (der Fisch bleibt erhalten), eigenem Rekord und einmaligen Belohnungen bei 10, 25, 50, 75 und 100 % aller Arten

## Vanilla-Fische

Ein einstellbarer Teil der Bisse (`vanilla-anteil`, Standard 35 %) läuft komplett wie in Vanilla ab, samt Schätzen und Müll. Eigene Fische basieren technisch auf Kabeljau oder Lachs, werden aber in Werkbank, Crafter, beim Handel und als Tierfutter nicht angenommen. So geht kein wertvoller Fang in einem fremden Rezept verloren.

## Installation

1. `CraftplayAngeln-<Version>.jar` in den Ordner `plugins` legen.
2. Den Ordner `assets/craftplay_angeln` aus `dist/CraftplayAngeln-ResourcePack.zip` in das Server-Resourcepack kopieren, das Pack neu zippen, hochladen und die neue SHA-1 in der `server.properties` eintragen. Er überschreibt nichts. Siehe [Grafik](#grafik).
3. Für Verkauf und Geldkosten Vault und ein Wirtschafts-Plugin installieren. Ohne beides kosten Upgrades nur Erfahrungslevel, und der Verkauf ist aus.
4. Server starten. Einstellungen liegen in `plugins/CraftplayAngeln`, neu laden mit `/fischen reload`.

## Grafik

![Vorschau](dist/Vorschau.png)

Minispiel und Menüs erscheinen im Stil des Craftplay-Rezeptbuchs, sobald das Resourcepack die Bilder enthält. Die `config.yml` steuert das mit `grafik`: `auto` (Spieler mit geladenem Server-Resourcepack), `an` oder `aus`. Ohne Resourcepack und auf Bedrock erscheinen einfache Kistenmenüs und das Minispiel als Text.

Das Plugin erkennt nur, ob ein Server-Resourcepack geladen ist, nicht ob die Angel-Bilder darin liegen. Deshalb zuerst das Resourcepack aktualisieren und dann die JAR, oder bis dahin `grafik: aus` setzen. Sonst sehen Spieler Platzhalter.

## Befehle

| Befehl | Wirkung | Recht |
|---|---|---|
| `/fischen` | Hauptmenü | `craftplayangeln.nutzen` |
| `/fischlexikon`, `/lexikon` | Fischlexikon | `craftplayangeln.nutzen` |
| `/fischen eintragen` | Fisch in der Hand eintragen (nur nötig mit `lexikon.automatisch: false`) | `craftplayangeln.nutzen` |
| `/fischen verkaufen` | Fische verkaufen | `craftplayangeln.verkaufen` |
| `/fischen upgrades` | Angel in der Haupthand verbessern | `craftplayangeln.upgrade` |
| `/fischen event` | Rangliste oder nächster Termin | `craftplayangeln.nutzen` |
| `/fischen event start [Art] [Minuten]` | Event starten (`gesamtlaenge`, `kuerzeste`, `seltenster`, `meiste`, `zufall`) | `craftplayangeln.admin` |
| `/fischen event ende` | Event sofort werten | `craftplayangeln.admin` |
| `/fischen event abbruch` | Event ohne Wertung beenden | `craftplayangeln.admin` |
| `/fischen gib <Spieler> <Fischkennung>` | Fisch vergeben | `craftplayangeln.admin` |
| `/fischen reload` | Einstellungen neu laden | `craftplayangeln.admin` |

Die Namen `/fischen` und `/fischlexikon` lassen sich in der `config.yml` unter `befehle` ändern, falls ein anderes Plugin sie belegt (gilt nach einem Neustart). Bis 0.4.0 hieß der Hauptbefehl `/angeln`.

## Dateien

- `config.yml`: Grafik, Minispiel (auch die Breite des grünen Bereichs mit `bereich-breite`), Seltenheiten, Verkauf, Upgrades und Lexikon-Belohnungen
- `event.yml`: Angel-Events mit Zeitplan und Belohnungen
- `fische.yml`: Fischarten und ihre Biome
- `nachrichten.yml`: alle Texte
- `spieler/`: Lexikon und Rekorde je Spieler

## WorldGuard-Regionen

In der `config.yml` unter `angeln.regionen` lassen sich WorldGuard-Regionen eintragen, zum Beispiel `[angelsee]`. Dort startet jeder Biss das Minispiel. Außerhalb gilt weiter `vanilla-anteil`; mit `1.0` gibt es das Minispiel nur in den Regionen. Bei Events zählen dann nur Fänge aus diesen Regionen (`nur-in-regionen` in der `event.yml`).

## Angel-Events

Gewertet werden nur eigene Fische aus dem Minispiel, die während des Events gefangen werden. Vanilla-Fische und vergebene Fische zählen nicht. Bei Gleichstand liegt vorne, wer den Stand zuerst erreicht hat. Bei der kürzesten Gesamtlänge wird erst ab 3 Fischen gewertet (`kuerzeste-mindestfaenge`). Zeitplan, Dauer, Mindestspielerzahl und Belohnungen stehen in der `event.yml`. Ein Serverneustart bricht ein laufendes Event ohne Wertung ab.

### Events abschalten

In der `event.yml` schaltet `aktiv: false` alle Events ab. Unter `arten` lassen sich einzelne Arten abschalten. Mit `zeitplan: []` gibt es nur noch Starts per Befehl. Danach `/fischen reload`; ein laufendes Event endet beim Abschalten ohne Wertung.

### Neue Einträge

Kommen mit einer neuen Version Einstellungen oder Texte dazu, ergänzt das Plugin sie beim Start oder Neuladen in `config.yml`, `event.yml` und `nachrichten.yml`, samt Kommentar. Vorhandene Werte bleiben unverändert, die alte Datei liegt danach in `sicherungen/`. Nicht ergänzt werden Belohnungsstufen, Seltenheiten und die `fische.yml`, damit absichtlich Gelöschtes nicht zurückkommt.

## Umstieg von 0.2.0 oder neuer

Ab 0.9.0 zuerst das Resourcepack ergänzen, siehe [Grafik](#grafik). Dann die JAR ersetzen. Steht in der `config.yml` schon ein Abschnitt `event`, werden die Werte beim ersten Start in die neue `event.yml` übernommen. Der alte Abschnitt kann danach gelöscht werden.

## Umstieg von 0.1.0

Die alten Dateien `fische.yml`, `gebiete.yml` und `nachrichten.yml` in `plugins/CraftplayAngeln` vor dem Start sichern und löschen. Die `fische.yml` hat ein neues Format, die `gebiete.yml` entfällt.

## Bauen

Mit JDK 25 und Maven: `mvn clean package`. Die fertige JAR liegt danach in `target`. Das Resourcepack baut `python tools/pack_bauen.py`, die Vorschau danach `python tools/vorschau.py` (beides braucht Pillow).

## Bekannte Grenze

Ein Ofen brät den nächsten eigenen Fisch erst, wenn das fertige Gericht entnommen wurde (von Hand oder mit einem Trichter).
