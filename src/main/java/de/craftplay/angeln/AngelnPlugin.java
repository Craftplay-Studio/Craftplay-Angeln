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
import org.bukkit.command.CommandMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class AngelnPlugin extends JavaPlugin {
    /** Hier legt der Betreiber selbst fest, welche Einträge es gibt. */
    static final Set<String> FREE_SECTIONS = Set.of("belohnungen", "lexikon.belohnungen", "seltenheiten");

    private Catalog catalog;
    private Settings settings;
    private Texts texts;
    private Economy economy;
    private final Regions regions = new Regions();
    private FishItems items;
    private Rods rods;
    private PlayerStore players;
    private Lexicon lexicon;
    private FishingSessions sessions;
    private Contests contests;
    private String mainCommand;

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
        AngelnCommand main = registerCommand(settings.mainCommand(), false);
        AngelnCommand lexiconCommand = registerCommand(settings.lexiconCommand(), true);
        mainCommand = main.getName();
        texts = texts.withCommand(mainCommand);
        getServer().getScheduler().runTask(this, () -> checkCommands(main, lexiconCommand));
        getServer().getScheduler().runTask(this, () -> {
            for (String region : regions.missing(settings.regions())) {
                getLogger().warning("WorldGuard-Region '" + region + "' nicht gefunden (config.yml, angeln.regionen).");
            }
        });
        getServer().getScheduler().runTaskTimer(this, sessions::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, contests::tick, 20, 20);
        getServer().getScheduler().runTaskTimer(this, players::saveAll, 1200, 1200);
        getLogger().info(catalog.species().size() + " Fischarten geladen.");
    }

    /** Belegt nur freie Namen, damit kein fremder Befehl überschrieben wird. */
    private AngelnCommand registerCommand(List<String> names, boolean lexicon) {
        CommandMap map = getServer().getCommandMap();
        List<String> free = names.stream().filter(name -> map.getCommand(name) == null).toList();
        names.stream().filter(name -> !free.contains(name)).forEach(this::warnTaken);
        String prefix = getName().toLowerCase(Locale.ROOT);
        AngelnCommand command = new AngelnCommand(this,
                free.isEmpty() ? List.of(lexicon ? prefix + "-lexikon" : prefix) : free, lexicon);
        map.register(prefix, command);
        return command;
    }

    /** Später geladene Plugins können Namen noch übernehmen, deshalb wird nach dem Start geprüft, was übrig ist. */
    private void checkCommands(AngelnCommand main, AngelnCommand lexiconCommand) {
        CommandMap map = getServer().getCommandMap();
        String usable = null;
        for (AngelnCommand command : List.of(main, lexiconCommand)) {
            for (String name : command.names()) {
                if (map.getCommand(name) != command) warnTaken(name);
                else if (command == main && usable == null) usable = name;
            }
        }
        mainCommand = usable == null ? getName().toLowerCase(Locale.ROOT) + ":" + main.getName() : usable;
        texts = texts.withCommand(mainCommand);
        getLogger().info("Hauptbefehl: /" + mainCommand);
    }

    private void warnTaken(String name) {
        getLogger().warning("Der Befehl /" + name + " ist schon belegt. "
                + "Einen freien Namen in der config.yml unter 'befehle' eintragen und neu starten.");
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
        Texts newTexts = new Texts(read("nachrichten.yml", true),
                mainCommand == null ? newSettings.mainCommand().getFirst() : mainCommand);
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

    /** @param defaults fehlende Einträge aus der mitgelieferten Datei ergänzen */
    private YamlConfiguration read(String name, boolean defaults) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) saveResource(name, false);
        else if (defaults) addNewEntries(name, file);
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

    /** Schreibt Einträge, die mit einer neuen Version dazukamen, in die vorhandene Datei. Vorher wird sie gesichert. */
    private void addNewEntries(String name, File file) {
        try (InputStream resource = Objects.requireNonNull(getResource(name))) {
            Path path = file.toPath();
            FileUpdater.Result result = FileUpdater.update(Files.readString(path),
                    new String(resource.readAllBytes(), StandardCharsets.UTF_8), FREE_SECTIONS);
            if (result.added().isEmpty()) return;
            Path backups = getDataPath().resolve("sicherungen");
            Files.createDirectories(backups);
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            Files.copy(path, backups.resolve(time + "_" + name), StandardCopyOption.REPLACE_EXISTING);
            Path temp = path.resolveSibling(name + ".tmp");
            Files.writeString(temp, result.text());
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            getLogger().info(name + " um neue Einträge ergänzt: " + String.join(", ", result.added()));
        } catch (IOException | InvalidConfigurationException e) {
            // Ohne Ergänzung gelten für fehlende Einträge die mitgelieferten Werte.
            getLogger().warning(name + " wurde nicht ergänzt: " + e.getMessage());
        }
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

    public Regions regions() {
        return regions;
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
