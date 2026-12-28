package de.craftplay.angeln;

import de.craftplay.angeln.event.ContestSettings;
import de.craftplay.angeln.event.Contests;
import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.game.FishingListener;
import de.craftplay.angeln.game.FishingSessions;
import de.craftplay.angeln.item.FishItems;
import de.craftplay.angeln.item.ItemListener;
import de.craftplay.angeln.item.Rods;
import de.craftplay.angeln.menu.Menu;
import de.craftplay.angeln.menu.MenuListener;
import de.craftplay.angeln.player.Lexicon;
import de.craftplay.angeln.player.PlayerStore;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class AngelnPlugin extends JavaPlugin {
    private Catalog catalog;
    private Settings settings;
    private Texts texts;
    private Economy economy;
    private FishItems items;
    private Rods rods;
    private PlayerStore players;
    private Lexicon lexicon;
    private FishingSessions sessions;
    private Contests contests;

    @Override
    public void onEnable() {
        try {
            loadFiles();
        } catch (IllegalArgumentException e) {
            getLogger().severe("Fehler in den Einstellungen, das Plugin bleibt aus:\n" + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        economy = new Economy();
        items = new FishItems(this);
        rods = new Rods(this);
        players = new PlayerStore(getDataPath().resolve("spieler"), getLogger());
        lexicon = new Lexicon(this);
        sessions = new FishingSessions(this);
        contests = new Contests(this);

        getServer().getPluginManager().registerEvents(new FishingListener(this), this);
        getServer().getPluginManager().registerEvents(new ItemListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        AngelnCommand executor = new AngelnCommand(this);
        for (String name : new String[]{"angeln", "fischlexikon"}) {
            PluginCommand command = Objects.requireNonNull(getCommand(name));
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        getServer().getScheduler().runTaskTimer(this, sessions::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, contests::tick, 20, 20);
        getServer().getScheduler().runTaskTimer(this, players::saveAll, 1200, 1200);
        getLogger().info(catalog.species().size() + " Fischarten geladen.");
    }

    @Override
    public void onDisable() {
        if (sessions != null) sessions.cancelAll();
        if (contests != null) contests.abort();
        closeMenus();
        if (players != null) players.close();
    }

    /**
     * Lädt alle Dateien neu. Erst wenn alles gültig ist, werden die neuen Werte übernommen.
     *
     * @throws IllegalArgumentException mit einer Beschreibung aller Fehler
     */
    void loadFiles() {
        YamlConfiguration config = read("config.yml", true);
        Catalog newCatalog = new Catalog(config, read("fische.yml", false));
        migrateEvents(config);
        Settings newSettings = Settings.read(config, read("event.yml", true), newCatalog);
        Texts newTexts = new Texts(read("nachrichten.yml", true));
        catalog = newCatalog;
        settings = newSettings;
        texts = newTexts;
        if (contests != null) contests.reload();
        closeMenus();
    }

    /** Bis 0.3.0 standen die Events in der config.yml. Beim ersten Start entsteht daraus die event.yml. */
    private void migrateEvents(YamlConfiguration config) {
        File file = new File(getDataFolder(), "event.yml");
        ConfigurationSection old = config.isSet("event") ? config.getConfigurationSection("event") : null;
        if (old == null) return;
        if (file.exists()) {
            getLogger().warning("Der Abschnitt 'event' in der config.yml wird nicht mehr benutzt und kann gelöscht werden. Es gilt die event.yml.");
            return;
        }
        YamlConfiguration events = read("event.yml", false);
        ContestSettings.migrate(old, events);
        try {
            events.save(file);
        } catch (IOException e) {
            throw new IllegalArgumentException("event.yml: " + e.getMessage(), e);
        }
        getLogger().info("Event-Einstellungen aus der config.yml in die event.yml übernommen.");
    }

    /** @param defaults fehlende Werte aus der mitgelieferten Datei ergänzen (nur im Speicher) */
    private YamlConfiguration read(String name, boolean defaults) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) saveResource(name, false);
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            if (defaults) {
                try (Reader reader = new InputStreamReader(Objects.requireNonNull(getResource(name)), StandardCharsets.UTF_8)) {
                    yaml.setDefaults(YamlConfiguration.loadConfiguration(reader));
                }
            }
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
        }
        return yaml;
    }

    private void closeMenus() {
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) player.closeInventory();
        }
    }

    public Catalog catalog() {
        return catalog;
    }

    public Settings settings() {
        return settings;
    }

    public Texts texts() {
        return texts;
    }

    public Economy economy() {
        return economy;
    }

    public FishItems items() {
        return items;
    }

    public Rods rods() {
        return rods;
    }

    public PlayerStore players() {
        return players;
    }

    public Lexicon lexicon() {
        return lexicon;
    }

    public FishingSessions sessions() {
        return sessions;
    }

    public Contests contests() {
        return contests;
    }
}
