package de.craftplay.angeln.player;

import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.fish.Catch;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Lexikon und Rekorde eines Spielers. Nur im Hauptthread benutzen. */
public final class PlayerData {
    /** Fangstatistik einer Art; {@code entered} heißt, dass sie im Lexikon eingetragen ist. */
    public record Entry(int count, double cm, double kg, int stars, boolean entered) {
        static final Entry EMPTY = new Entry(0, 0, 0, 0, false);
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Set<Integer> claimedRewards = new HashSet<>();
    private final List<Integer> pendingRewards = new ArrayList<>();
    private boolean dirty;

    public static PlayerData fromYaml(YamlConfiguration yaml) {
        PlayerData data = new PlayerData();
        ConfigurationSection section = yaml.getConfigurationSection("arten");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String path = id + ".";
                data.entries.put(id, new Entry(section.getInt(path + "anzahl"), section.getDouble(path + "cm"),
                        section.getDouble(path + "kg"), section.getInt(path + "sterne"), section.getBoolean(path + "eingetragen")));
            }
        }
        data.claimedRewards.addAll(yaml.getIntegerList("belohnungen-prozent"));
        data.pendingRewards.addAll(yaml.getIntegerList("event-belohnungen-offen"));
        return data;
    }

    public YamlConfiguration toYaml() {
        YamlConfiguration yaml = new YamlConfiguration();
        entries.forEach((id, e) -> {
            String path = "arten." + id + ".";
            yaml.set(path + "anzahl", e.count());
            yaml.set(path + "cm", e.cm());
            yaml.set(path + "kg", e.kg());
            yaml.set(path + "sterne", e.stars());
            yaml.set(path + "eingetragen", e.entered());
        });
        yaml.set("belohnungen-prozent", claimedRewards.stream().sorted().toList());
        if (!pendingRewards.isEmpty()) yaml.set("event-belohnungen-offen", List.copyOf(pendingRewards));
        return yaml;
    }

    public Entry entry(String species) {
        return entries.getOrDefault(species, Entry.EMPTY);
    }

    /** Zählt den Fang und liefert, ob er einen vorhandenen Rekord schlägt. */
    public boolean addCatch(Catch fish) {
        Entry old = entry(fish.species().id());
        entries.put(fish.species().id(), new Entry(old.count() + 1, Math.max(old.cm(), fish.cm()),
                Math.max(old.kg(), fish.kg()), Math.max(old.stars(), fish.stars()), old.entered()));
        dirty = true;
        return old.count() > 0 && fish.cm() > old.cm();
    }

    public void enter(Catch fish) {
        Entry old = entry(fish.species().id());
        entries.put(fish.species().id(), new Entry(Math.max(1, old.count()), Math.max(old.cm(), fish.cm()),
                Math.max(old.kg(), fish.kg()), Math.max(old.stars(), fish.stars()), true));
        dirty = true;
    }

    /** Trägt alle schon gefangenen Arten ein, auch solche aus der Zeit vor dem automatischen Eintrag. */
    public void enterCaught() {
        entries.replaceAll((id, e) -> {
            if (e.entered() || e.count() == 0) return e;
            dirty = true;
            return new Entry(e.count(), e.cm(), e.kg(), e.stars(), true);
        });
    }

    public int entered(Catalog catalog) {
        return (int) catalog.species().stream().filter(s -> entry(s.id()).entered()).count();
    }

    /** Sind mindestens so viel Prozent aller Arten eingetragen? */
    public boolean reached(Catalog catalog, int percent) {
        return entered(catalog) * 100 >= percent * catalog.species().size();
    }

    public boolean claimed(int percent) {
        return claimedRewards.contains(percent);
    }

    public void claim(int percent) {
        claimedRewards.add(percent);
        dirty = true;
    }

    /** Merkt eine Event-Belohnung vor, weil der Spieler am Ende nicht online war. */
    public void addPendingReward(int place) {
        pendingRewards.add(place);
        dirty = true;
    }

    public boolean hasPendingRewards() {
        return !pendingRewards.isEmpty();
    }

    public List<Integer> takePendingRewards() {
        List<Integer> result = List.copyOf(pendingRewards);
        pendingRewards.clear();
        dirty = true;
        return result;
    }

    boolean takeDirty() {
        boolean result = dirty;
        dirty = false;
        return result;
    }
}
