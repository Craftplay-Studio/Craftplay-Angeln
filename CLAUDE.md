# Craftplay Angeln: Projektregeln

- Antworten und Spielertexte auf Deutsch. Texte gehören in `nachrichten.yml`, nicht in den Code.
- Lokal entwickeln; GitHub dient nur zum Committen und Pushen.
- Ziel ist Purpur 26.3 mit Java 25. Bauen mit `JAVA_HOME` auf JDK 25: `mvn clean package`. Alle Tests müssen grün sein.
- Vanilla-Fische und fremde Rezepte dürfen nie verändert werden. Eigene Fische dürfen nicht als Rezeptzutat, Handelsware oder Futter verbraucht werden (`item/ItemListener`).
- Nach Änderungen an `fische.yml`, `gebiete.yml` oder den Seltenheiten `python tools/fischliste.py` ausführen.
- Stabil halten: Fischkennungen, Gebietskennungen, PDC-Schlüssel in `FishItems` und `Rods`, Format der Dateien in `spieler/`.
- `fish/` und `game/TensionGame` bleiben ohne Serverzugriff, damit sie testbar sind.
- `run/` (Testserver) und `work/` werden nicht committet.
