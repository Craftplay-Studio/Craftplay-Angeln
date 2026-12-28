package de.craftplay.angeln.player;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Eine YAML-Datei je Spieler. Ein einzelner Schreib-Thread hält die Reihenfolge von Speichern und Laden ein. */
public final class PlayerStore {
    private final Path folder;
    private final Logger logger;
    private final Map<UUID, PlayerData> online = new HashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("CraftplayAngeln-Speicher").factory());

    public PlayerStore(Path folder, Logger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    public PlayerData get(UUID player) {
        return online.computeIfAbsent(player, this::load);
    }

    private PlayerData load(UUID player) {
        try {
            return io.submit(() -> read(player)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException("Spielerdaten nicht lesbar: " + player, e.getCause());
        }
    }

    private PlayerData read(UUID player) throws IOException {
        Path file = file(player);
        if (!Files.exists(file)) return new PlayerData();
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(Files.readString(file));
        } catch (InvalidConfigurationException | java.nio.charset.CharacterCodingException e) {
            Path backup = folder.resolve(player + ".defekt-" + System.currentTimeMillis() + ".yml");
            Files.move(file, backup);
            logger.log(Level.SEVERE, "Defekte Spielerdatei gesichert als " + backup, e);
            return new PlayerData();
        }
        return PlayerData.fromYaml(yaml);
    }

    private Path file(UUID player) {
        return folder.resolve(player + ".yml");
    }

    public void save(UUID player) {
        PlayerData data = online.get(player);
        if (data == null || !data.takeDirty()) return;
        String content = data.toYaml().saveToString();
        io.execute(() -> {
            try {
                Files.createDirectories(folder);
                Path temp = folder.resolve(player + ".tmp");
                Files.writeString(temp, content);
                try {
                    Files.move(temp, file(player), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file(player), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Spielerdaten konnten nicht gespeichert werden: " + player, e);
            }
        });
    }

    public void saveAll() {
        online.keySet().forEach(this::save);
    }

    public void unload(UUID player) {
        save(player);
        online.remove(player);
    }

    public void close() {
        saveAll();
        online.clear();
        io.shutdown();
        try {
            if (!io.awaitTermination(15, TimeUnit.SECONDS)) logger.severe("Speichern der Spielerdaten dauert zu lange.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
