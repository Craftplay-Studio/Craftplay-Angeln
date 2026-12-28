package de.craftplay.angeln.fish;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Alle Seltenheiten, Gebiete und Fischarten. Unveränderlich; bei einem Reload entsteht ein neuer Katalog. */
public final class Catalog {
    private final Map<String, Rarity> rarities = new LinkedHashMap<>();
    private final Map<String, Area> areas = new LinkedHashMap<>();
    private final Map<String, Species> species = new LinkedHashMap<>();
    private final Area defaultArea;

    /** @throws IllegalArgumentException mit allen gefundenen Fehlern */
    public Catalog(ConfigurationSection config, ConfigurationSection areaFile, ConfigurationSection fishFile) {
        List<String> errors = new ArrayList<>();
        each(config, "seltenheiten", errors, (id, s) -> rarities.put(id, readRarity(id, s, rarities.size())));
        each(areaFile, "gebiete", errors, (id, s) -> areas.put(id, readArea(id, s)));
        each(fishFile, "fische", errors, (id, s) -> species.put(id, readSpecies(id, s)));
        defaultArea = areas.get(areaFile.getString("standard-gebiet", ""));
        if (defaultArea == null) errors.add("gebiete.yml: standard-gebiet ist unbekannt");
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("\n", errors));
    }

    private interface Reader {
        void read(String id, ConfigurationSection section);
    }

    private static void each(ConfigurationSection root, String path, List<String> errors, Reader reader) {
        ConfigurationSection parent = root.getConfigurationSection(path);
        if (parent == null || parent.getKeys(false).isEmpty()) {
            errors.add(path + ": Abschnitt fehlt oder ist leer");
            return;
        }
        for (String id : parent.getKeys(false)) {
            ConfigurationSection section = parent.getConfigurationSection(id);
            try {
                if (section == null) throw new IllegalArgumentException("kein gültiger Eintrag");
                reader.read(id, section);
            } catch (IllegalArgumentException e) {
                errors.add(path + "." + id + ": " + e.getMessage());
            }
        }
    }

    private static Rarity readRarity(String id, ConfigurationSection s, int rank) {
        TextColor color = TextColor.fromHexString(s.getString("farbe", "#ffffff"));
        check(color != null, "farbe muss wie '#ffb52e' aussehen");
        double weight = s.getDouble("gewicht");
        check(weight > 0, "gewicht muss größer als 0 sein");
        Rarity.Meal meal = new Rarity.Meal(Math.max(0, s.getInt("gericht.hunger", 6)),
                (float) Math.max(0, s.getDouble("gericht.saettigung", 6)),
                s.getString("gericht.effekt", ""), Math.max(0, s.getInt("gericht.sekunden")),
                Math.max(1, s.getInt("gericht.staerke", 1)));
        return new Rarity(id, rank, s.getString("name", id), color, weight,
                Math.clamp(s.getDouble("schwierigkeit"), 0, 1), Math.max(0, s.getInt("erfahrung")), meal);
    }

    private static Area readArea(String id, ConfigurationSection s) {
        return new Area(id, s.getString("name", id), s.getString("symbol", "cod"), s.getBoolean("unterirdisch"),
                biomes(s), s.getStringList("stichworte").stream().map(k -> k.toLowerCase(Locale.ROOT)).toList(),
                new Area.Reward(Math.max(0, s.getDouble("belohnung.geld")),
                        Math.max(0, s.getInt("belohnung.erfahrung")),
                        List.copyOf(s.getStringList("belohnung.befehle"))));
    }

    private Species readSpecies(String id, ConfigurationSection s) {
        Area area = areas.get(s.getString("gebiet", ""));
        check(area != null, "gebiet '" + s.getString("gebiet") + "' ist unbekannt");
        Rarity rarity = rarities.get(s.getString("seltenheit", ""));
        check(rarity != null, "seltenheit '" + s.getString("seltenheit") + "' ist unbekannt");
        List<Double> cm = s.getDoubleList("cm");
        check(cm.size() == 2 && cm.get(0) > 0 && cm.get(1) > cm.get(0), "cm muss [kleinste, größte] sein");
        check(s.getDouble("kg") > 0, "kg muss größer als 0 sein");
        check(s.getDouble("preis") >= 0, "preis darf nicht negativ sein");
        String model = s.getString("modell", "cod");
        check(model.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+"), "modell '" + model + "' ist ungültig");
        Species.Time time;
        try {
            time = Species.Time.valueOf(s.getString("zeit", "immer").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("zeit muss tag, nacht oder immer sein");
        }
        return new Species(id, s.getString("name", id), area, rarity, cm.get(0), cm.get(1), s.getDouble("kg"),
                s.getDouble("preis"), model, biomes(s), time);
    }

    private static Set<String> biomes(ConfigurationSection s) {
        Set<String> result = new HashSet<>();
        for (String biome : s.getStringList("biome")) result.add(normalize(biome));
        return Set.copyOf(result);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    /** "minecraft:" weglassen, andere Namensräume behalten. */
    private static String normalize(String biome) {
        String key = biome.toLowerCase(Locale.ROOT);
        return key.startsWith("minecraft:") ? key.substring("minecraft:".length()) : key;
    }

    public Area areaFor(String biome, boolean underground) {
        String key = normalize(biome);
        if (underground) {
            for (Area area : areas.values()) if (area.underground()) return area;
        }
        for (Area area : areas.values()) if (area.biomes().contains(key)) return area;
        for (Area area : areas.values()) if (area.keywords().stream().anyMatch(key::contains)) return area;
        return defaultArea;
    }

    /**
     * Wählt eine Art: erst die Seltenheit nach Gewicht, dann gleichmäßig eine Art daraus.
     *
     * @param luck 0 = normal; höhere Werte verschieben die Chance zu selteneren Fischen
     */
    public Optional<Species> pick(String biome, boolean underground, boolean day, double luck, RandomGenerator random) {
        Area area = areaFor(biome, underground);
        String key = normalize(biome);
        Map<Rarity, List<Species>> pool = new LinkedHashMap<>();
        double total = 0;
        for (Species s : species.values()) {
            if (s.area() == area && s.time().matches(day) && s.livesIn(key)) {
                pool.computeIfAbsent(s.rarity(), r -> new ArrayList<>()).add(s);
            }
        }
        for (Rarity rarity : pool.keySet()) total += weight(rarity, luck);
        double roll = random.nextDouble() * total;
        List<Species> chosen = null;
        for (Map.Entry<Rarity, List<Species>> entry : pool.entrySet()) {
            chosen = entry.getValue();
            roll -= weight(entry.getKey(), luck);
            if (roll < 0) break;
        }
        return chosen == null ? Optional.empty() : Optional.of(chosen.get(random.nextInt(chosen.size())));
    }

    private static double weight(Rarity rarity, double luck) {
        return rarity.weight() * Math.pow(1 + luck, rarity.rank());
    }

    public Rarity rarity(String id) {
        return rarities.get(id);
    }

    public Species species(String id) {
        return species.get(id);
    }

    public Collection<Species> species() {
        return species.values();
    }

    public List<Species> speciesIn(Area area) {
        return species.values().stream().filter(s -> s.area() == area).toList();
    }

    public Collection<Area> areas() {
        return areas.values();
    }

    public Area area(String id) {
        return areas.get(id);
    }
}
