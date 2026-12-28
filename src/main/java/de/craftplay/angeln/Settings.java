package de.craftplay.angeln;

import de.craftplay.angeln.fish.Rarity;
import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.item.Upgrade;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Geprüfte Werte aus der config.yml. */
public record Settings(double vanillaShare, Set<String> blockedWorlds, Rarity announceFrom, boolean actionBar,
                       int maxGameTicks, double difficultyFactor, double priceFactor, List<Double> starFactors,
                       boolean consumeOnEntry, boolean ownCatchesOnly, Map<Upgrade, UpgradeSettings> upgrades) {

    public record UpgradeSettings(double effect, List<Double> money, List<Integer> levels) {
        public int maxLevel() {
            return levels.size();
        }
    }

    public static Settings read(ConfigurationSection c, Catalog catalog) {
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
        return new Settings(Math.clamp(c.getDouble("angeln.vanilla-anteil", 0.35), 0, 1),
                Set.copyOf(c.getStringList("angeln.gesperrte-welten")), announceFrom,
                "actionbar".equalsIgnoreCase(c.getString("minispiel.anzeige")),
                Math.max(5, c.getInt("minispiel.zeitlimit-sekunden", 30)) * 20,
                Math.max(0, c.getDouble("minispiel.schwierigkeit", 1)), priceFactor, stars,
                c.getBoolean("lexikon.fisch-verbrauchen", true), c.getBoolean("lexikon.nur-eigene-faenge", true),
                upgrades);
    }
}
