package de.craftplay.angeln;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ergänzt neue Einträge aus einer mitgelieferten Datei samt Kommentar in einer vorhandenen. Der vorhandene Text wird
 * dabei nur um Zeilen erweitert, nie neu geschrieben. So bleiben Werte, Kommentare und Schreibweise unverändert.
 */
final class FileUpdater {
    private static final Pattern KEY = Pattern.compile("^( *)(['\"]?)([^'\"#\\s:-][^'\"#:]*)\\2:(?=\\s|$)(.*)$");

    /** @param added ergänzte Einträge, leer wenn sich nichts geändert hat */
    record Result(String text, List<String> added) {
    }

    private record Key(int line, int indent, boolean opensBlock) {
    }

    private FileUpdater() {
    }

    /**
     * @param free Abschnitte mit frei wählbaren Einträgen. Sind sie vorhanden, wird darin nichts ergänzt,
     *             sonst käme absichtlich Gelöschtes zurück.
     */
    static Result update(String current, String bundled, Set<String> free) throws InvalidConfigurationException {
        YamlConfiguration before = parse(current);
        YamlConfiguration target = parse(bundled);
        String newline = current.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(Arrays.asList(current.split("\\R", -1)));
        List<String> source = Arrays.asList(bundled.split("\\R", -1));
        Map<String, Key> sourceKeys = keys(source);
        List<String> added = new ArrayList<>();

        for (String path : target.getKeys(true)) {
            int dot = path.lastIndexOf('.');
            String parent = dot < 0 ? "" : path.substring(0, dot);
            if (before.isSet(path) || free.stream().anyMatch(f -> path.startsWith(f + "."))) continue;
            if (!parent.isEmpty() && !before.isConfigurationSection(parent)) continue;
            Map<String, Key> keys = keys(lines);
            Key from = sourceKeys.get(path);
            // Ein Schlüssel ohne Wert steht zwar in der Datei, gilt aber als nicht gesetzt.
            if (from == null || keys.containsKey(path)) continue;
            if (parent.isEmpty()) {
                while (!lines.isEmpty() && lines.getLast().isBlank()) lines.removeLast();
                lines.add("");
                lines.addAll(block(source, from, 0));
                lines.add("");
            } else {
                Key section = keys.get(parent);
                if (section == null || !section.opensBlock()) continue;
                int indent = keys.entrySet().stream().filter(e -> e.getKey().startsWith(parent + "."))
                        .mapToInt(e -> e.getValue().indent()).min().orElse(section.indent() + 2);
                lines.addAll(endOf(lines, section) + 1, block(source, from, indent));
            }
            added.add(path);
        }
        if (added.isEmpty()) return new Result(current, List.of());

        String text = String.join(newline, lines);
        YamlConfiguration after = parse(text);
        for (String path : before.getKeys(true)) {
            if (!before.isConfigurationSection(path) && !Objects.equals(before.get(path), after.get(path))) {
                throw new InvalidConfigurationException("Eintrag " + path + " würde sich ändern");
            }
        }
        for (String path : added) {
            if (!after.contains(path)) throw new InvalidConfigurationException("Eintrag " + path + " ließ sich nicht ergänzen");
        }
        return new Result(text, List.copyOf(added));
    }

    private static YamlConfiguration parse(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    /** Alle Schlüssel in Blockschreibweise mit ihrem vollständigen Pfad. */
    private static Map<String, Key> keys(List<String> lines) {
        Map<String, Key> result = new LinkedHashMap<>();
        List<String> names = new ArrayList<>();
        List<Integer> indents = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Matcher matcher = KEY.matcher(lines.get(i));
            if (!matcher.matches()) continue;
            int indent = matcher.group(1).length();
            while (!indents.isEmpty() && indents.getLast() >= indent) {
                indents.removeLast();
                names.removeLast();
            }
            names.add(matcher.group(3).strip());
            indents.add(indent);
            String rest = matcher.group(4).strip();
            result.putIfAbsent(String.join(".", names), new Key(i, indent, rest.isEmpty() || rest.startsWith("#")));
        }
        return result;
    }

    private static int indentOf(String line) {
        return line.length() - line.stripLeading().length();
    }

    /** Letzte Zeile mit Inhalt, die zu diesem Schlüssel gehört. */
    private static int endOf(List<String> lines, Key key) {
        int end = key.line();
        for (int i = key.line() + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
            boolean listItem = indentOf(line) == key.indent() && line.stripLeading().startsWith("- ");
            if (indentOf(line) <= key.indent() && !listItem) break;
            end = i;
        }
        return end;
    }

    /** Schlüssel mit Inhalt und den Kommentarzeilen direkt darüber, auf die gewünschte Einrückung verschoben. */
    private static List<String> block(List<String> source, Key key, int indent) {
        int start = key.line();
        while (start > 0 && source.get(start - 1).stripLeading().startsWith("#")) start--;
        List<String> result = new ArrayList<>();
        for (String line : source.subList(start, endOf(source, key) + 1)) {
            result.add(line.isBlank() ? "" : " ".repeat(Math.max(0, indentOf(line) - key.indent() + indent)) + line.stripLeading());
        }
        return result;
    }
}
