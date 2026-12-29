# Craftplay Angeln: Projektregeln

- Antworten und Spielertexte auf Deutsch. Texte gehören in `nachrichten.yml`, nicht in den Code.
- Lokal entwickeln; GitHub dient nur zum Committen und Pushen.
- Ziel ist Purpur 26.3 mit Java 25. Bauen mit `JAVA_HOME` auf JDK 25: `mvn clean package`. Alle Tests müssen grün sein.
- Vanilla-Fische und fremde Rezepte dürfen nie verändert werden. Eigene Fische dürfen nicht als Rezeptzutat, Handelsware oder Futter verbraucht werden (`item/ItemListener`).
- Nach Änderungen an `fische.yml` oder den Seltenheiten `python tools/fischliste.py` ausführen.
- Stabil halten: Fischkennungen, PDC-Schlüssel in `FishItems` und `Rods`, Format der Dateien in `spieler/`.
- `fish/`, `game/ReelGame`, `event/Contest` und `event/ContestSettings` bleiben ohne Serverzugriff, damit sie testbar sind.
- `run/` (Testserver) und `work/` werden nicht committet.
- Neue Einträge in `config.yml`, `event.yml` und `nachrichten.yml` ergänzt `FileUpdater` in vorhandenen Dateien. Ändert ein Text oder Wert seine Bedeutung, braucht er einen neuen Schlüssel, sonst bleibt der alte stehen. Abschnitte mit frei wählbaren Einträgen gehören in `AngelnPlugin.FREE_SECTIONS`.
- Bilder entstehen nur in `tools/pack_bauen.py` (Stil des Craftplay-Rezeptbuchs), nie von Hand in `resourcepack/`. Danach `tools/vorschau.py` ausführen und ansehen. Zeichen und Maße müssen zu `Graphics` und `game/ReelGraphic` passen. Jede Anzeige braucht weiterhin eine Fassung ohne Resourcepack.
