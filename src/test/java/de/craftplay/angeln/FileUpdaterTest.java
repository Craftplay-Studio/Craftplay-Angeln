package de.craftplay.angeln;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FileUpdaterTest {
    private static YamlConfiguration parse(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    private static void check(String old, String bundled) throws Exception {
        FileUpdater.Result result = FileUpdater.update(old, bundled, AngelnPlugin.FREE_SECTIONS);
        YamlConfiguration before = parse(old), after = parse(result.text()), target = parse(bundled);
        assertFalse(result.added().isEmpty());
        for (String path : before.getKeys(true)) {
            if (!before.isConfigurationSection(path)) assertEquals(before.get(path), after.get(path), path);
        }
        for (String path : target.getKeys(true)) {
            if (AngelnPlugin.FREE_SECTIONS.stream().noneMatch(f -> path.startsWith(f + "."))) assertTrue(after.isSet(path), "fehlt: " + path);
        }
        // Alle alten Zeilen stehen unverändert und in derselben Reihenfolge da.
        int position = 0;
        List<String> lines = result.text().lines().toList();
        for (String line : old.lines().filter(l -> !l.isBlank()).toList()) {
            while (position < lines.size() && !lines.get(position).equals(line)) position++;
            assertTrue(position++ < lines.size(), "Zeile verändert: " + line);
        }
        assertEquals(List.of(), FileUpdater.update(result.text(), bundled, AngelnPlugin.FREE_SECTIONS).added(), "zweiter Lauf ändert nichts");
    }

    /** Dateien früherer Versionen, im Original, mit Windows-Zeilenenden und von Bukkit neu gespeichert. */
    @ParameterizedTest
    @ValueSource(strings = {"config-0.2.0", "config-0.3.0", "nachrichten-0.2.0", "nachrichten-0.5.0", "event-0.4.0"})
    void oldFilesGetEverythingNewAndKeepTheirValues(String name) throws Exception {
        String old = Files.readString(Path.of("src/test/resources/alt", name + ".yml"));
        String bundled = Files.readString(Path.of("src/main/resources", name.substring(0, name.indexOf('-')) + ".yml"));
        check(old, bundled);
        check(old.replace("\r\n", "\n").replace("\n", "\r\n"), bundled);
        check(parse(old).saveToString(), bundled);
    }

    @Test
    void ownValuesAndDeletedRewardsStay() throws Exception {
        String old = """
                # mein Kommentar
                a:
                    eins: 99   # wichtig
                    # am Ende
                belohnungen:
                  '1': {geld: 5}
                leer:
                kurz: {x: 1}
                """;
        String bundled = """
                a:
                  # erklärt eins
                  eins: 1
                  # erklärt zwei
                  zwei: [1, 2]
                  drei:
                    tief: ja
                belohnungen:
                  '1': {geld: 1}
                  '2': {geld: 2}
                leer: [3]
                kurz: {x: 1, y: 2}
                # erklärt neu
                neu: wert
                """;
        FileUpdater.Result result = FileUpdater.update(old, bundled, Set.of("belohnungen"));
        assertEquals("""
                # mein Kommentar
                a:
                    eins: 99   # wichtig
                    # erklärt zwei
                    zwei: [1, 2]
                    drei:
                      tief: ja
                    # am Ende
                belohnungen:
                  '1': {geld: 5}
                leer:
                kurz: {x: 1}

                # erklärt neu
                neu: wert
                """, result.text());
        assertEquals(List.of("a.zwei", "a.drei", "neu"), result.added().stream().filter(p -> !p.equals("a.drei.tief")).toList());
    }

    @Test
    void unchangedFileIsReturnedAsIs() throws Exception {
        String bundled = Files.readString(Path.of("src/main/resources/config.yml"));
        FileUpdater.Result result = FileUpdater.update(bundled, bundled, Set.of());
        assertSame(bundled, result.text());
    }
}
