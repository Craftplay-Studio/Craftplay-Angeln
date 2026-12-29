package de.craftplay.angeln;

import de.craftplay.angeln.event.ContestSettings;
import de.craftplay.angeln.fish.Rarity;
import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.item.Upgrade;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Geprüfte Werte aus der config.yml und der event.yml. */
public record Settings(double vanillaShare, Set<String> blockedWorlds, Rarity announceFrom, boolean actionBar,
                       int maxGameTicks, double difficultyFactor, double zoneFactor, Graphics.Mode graphics, double priceFactor, List<Double> starFactors,
                       boolean autoEntry, boolean consumeOnEntry, boolean ownCatchesOnly, SortedMap<Integer, Reward> rewards,
                       Map<Upgrade, UpgradeSettings> upgrades, ContestSettings contests,
                       List<String> mainCommand, List<String> lexiconCommand,
                       Set<String> regions, double regionVanillaShare) {

    /** Belohnung für Lexikon oder Event. */
    public record Reward(double money, int experience, List<String> commands) {
        public static Reward read(ConfigurationSection section, String key) {
            return new Reward(Math.max(0, section.getDouble(key + ".geld")), Math.max(0, section.getInt(key + ".erfahrung")),
                    List.copyOf(section.getStringList(key + ".befehle")));
        }
    }

    public record UpgradeSettings(double effect, List<Double> money, List<Integer> levels) {
        public int maxLevel() {
            return levels.size();
        }
    }

    public static Settings read(ConfigurationSection c, ConfigurationSection events, Catalog catalog) {
        List<Double> stars = List.copyOf(c.getDoubleList("verkauf.sterne-faktor"));
        if (stars.size() != 5 || stars.stream().anyMatch(f -> f < 0)) {
            throw new IllegalArgumentException("verkauf.sterne-faktor braucht genau 5 Werte ab 0");
        }
        double priceFactor = c.getDouble("verkauf.preis-faktor", 1);
        if (priceFactor < 0) throw new IllegalArgumentException("verkauf.preis-faktor darf nicht negativ sein");

        String announce = c.getString("angeln.ansage-ab", "");
        Rarity announceFrom = catalog.rarity(announce);
        if (!announce.isEmpty() && announceFrom == null) {
            throw new IllegalArgumentException("angeln.ansage-ab: Seltenheit '" + announce + "' ist unbekannt");
        }
        Map<Upgrade, UpgradeSettings> upgrades = new EnumMap<>(Upgrade.class);
        for (Upgrade upgrade : Upgrade.values()) {
            String path = "upgrades." + upgrade.id();
            List<Double> money = List.copyOf(c.getDoubleList(path + ".geld"));
            List<Integer> levels = List.copyOf(c.getIntegerList(path + ".level"));
            if (money.size() != levels.size() || money.stream().anyMatch(m -> m < 0) || levels.stream().anyMatch(l -> l < 0)) {
                throw new IllegalArgumentException(path + ": geld und level brauchen gleich viele Werte ab 0");
            }
            upgrades.put(upgrade, new UpgradeSettings(Math.max(0, c.getDouble(path + ".wirkung")), money, levels));
        }
        SortedMap<Integer, Reward> rewards = new TreeMap<>();
        ConfigurationSection rewardSection = c.getConfigurationSection("lexikon.belohnungen");
        if (rewardSection != null) {
            for (String key : rewardSection.getKeys(false)) {
                if (!key.matches("[1-9][0-9]?|100")) {
                    throw new IllegalArgumentException("lexikon.belohnungen." + key + ": muss eine Prozentzahl von 1 bis 100 sein");
                }
                rewards.put(Integer.parseInt(key), Reward.read(rewardSection, key));
            }
        }
        return new Settings(Math.clamp(c.getDouble("angeln.vanilla-anteil", 0.35), 0, 1),
                Set.copyOf(c.getStringList("angeln.gesperrte-welten")), announceFrom,
                "actionbar".equalsIgnoreCase(c.getString("minispiel.anzeige")),
                Math.max(5, c.getInt("minispiel.zeitlimit-sekunden", 30)) * 20,
                Math.max(0, c.getDouble("minispiel.schwierigkeit", 1)),
                Math.max(0, c.getDouble("minispiel.bereich-breite")), graphics(c), priceFactor, stars,
                c.getBoolean("lexikon.automatisch"), c.getBoolean("lexikon.fisch-verbrauchen", true), c.getBoolean("lexikon.nur-eigene-faenge", true),
                Collections.unmodifiableSortedMap(rewards),
                upgrades, ContestSettings.read(events),
                commandNames(c, "befehle.haupt"), commandNames(c, "befehle.lexikon"),
                c.getStringList("angeln.regionen").stream().map(name -> name.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet()),
                Math.clamp(c.getDouble("angeln.regionen-vanilla-anteil", 0), 0, 1));
    }

    private static Graphics.Mode graphics(ConfigurationSection c) {
        String mode = String.valueOf(c.getString("grafik")).toUpperCase(Locale.ROOT);
        return switch (mode) {
            case "AUTO" -> Graphics.Mode.AUTO;
            case "AN" -> Graphics.Mode.AN;
            case "AUS" -> Graphics.Mode.AUS;
            default -> throw new IllegalArgumentException("grafik: erlaubt sind auto, an und aus");
        };
    }

    private static List<String> commandNames(ConfigurationSection c, String path) {
        List<String> names = c.getStringList(path);
        if (names.isEmpty() || !names.stream().allMatch(n -> n.matches("[a-z0-9äöüß_-]+"))) {
            throw new IllegalArgumentException(path + ": braucht mindestens einen Namen aus Kleinbuchstaben, ohne Schrägstrich und Leerzeichen");
        }
        return List.copyOf(names);
    }
}
