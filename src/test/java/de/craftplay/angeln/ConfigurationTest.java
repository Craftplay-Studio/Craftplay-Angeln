package de.craftplay.angeln;

import de.craftplay.angeln.fish.Catalog;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.CatchRoller;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.player.PlayerData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
    private static final Path RESOURCES = Path.of("src/main/resources");

    static YamlConfiguration yaml(String name) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new File(RESOURCES.toFile(), name));
        return yaml;
    }

    static Catalog catalog() throws Exception {
        return new Catalog(yaml("config.yml"), yaml("fische.yml"));
    }

    @Test
    void bundledFilesAreValid() throws Exception {
        Catalog catalog = catalog();
        Settings settings = Settings.read(yaml("config.yml"), yaml("event.yml"), catalog);
        assertEquals(158, catalog.species().size());
        assertEquals("legendaer", settings.announceFrom().id());
        assertEquals(6, settings.upgrades().size());
        assertEquals(catalog.species().size(), catalog.species().stream().map(Species::name).distinct().count(), "doppelte Namen");
        assertEquals(List.of(10, 25, 50, 75, 100), List.copyOf(settings.rewards().keySet()));
    }

    /** Jedes Oberwelt-Biom hat alle Seltenheiten; je nach Tageszeit dürfen die seltensten fehlen. */
    @Test
    void everyOverworldBiomeHasFish() throws Exception {
        Catalog catalog = catalog();
        List<String> others = List.of("BASALT_DELTAS", "CRIMSON_FOREST", "NETHER_WASTES", "SOUL_SAND_VALLEY", "WARPED_FOREST",
                "END_BARRENS", "END_HIGHLANDS", "END_MIDLANDS", "SMALL_END_ISLANDS", "THE_END", "THE_VOID", "CUSTOM");
        List<String> biomes = Stream.of(org.bukkit.block.Biome.class.getDeclaredFields())
                .filter(f -> f.getType() == org.bukkit.block.Biome.class && !others.contains(f.getName()))
                .map(f -> f.getName().toLowerCase(java.util.Locale.ROOT)).toList();
        assertTrue(biomes.size() > 50);
        for (String biome : Stream.concat(biomes.stream(), Stream.of(Catalog.UNDERGROUND)).toList()) {
            assertEquals(5, catalog.species().stream().filter(s -> s.livesIn(biome)).map(Species::rarity).distinct().count(), biome);
            for (boolean day : new boolean[]{true, false}) {
                long rarities = catalog.species().stream().filter(s -> s.livesIn(biome) && s.time().matches(day))
                        .map(Species::rarity).distinct().count();
                assertTrue(rarities >= 3, biome + " Tag=" + day + ": " + rarities);
            }
        }
        Set<String> known = new HashSet<>(biomes);
        known.add(Catalog.UNDERGROUND);
        for (Species species : catalog.species()) assertTrue(known.containsAll(species.biomes()), species.id());
    }

    @Test
    void rarerFishAreAlwaysMoreExpensive() throws Exception {
        Catalog catalog = catalog();
        Map<Integer, List<Double>> prices = catalog.species().stream()
                .collect(Collectors.groupingBy(s -> s.rarity().rank(), Collectors.mapping(Species::price, Collectors.toList())));
        for (int rank = 1; rank < 5; rank++) {
            double below = prices.get(rank - 1).stream().max(Double::compare).orElseThrow();
            double above = prices.get(rank).stream().min(Double::compare).orElseThrow();
            assertTrue(above > below, "Stufe " + rank);
        }
    }

    @Test
    void unknownBiomesFindAHabitat() throws Exception {
        Catalog catalog = catalog();
        assertEquals("river", catalog.habitat("minecraft:river", false));
        assertEquals("deep_ocean", catalog.habitat("terralith:deep_ocean_trench", false));
        assertEquals("river", catalog.habitat("andere:unbekannt", false));
        assertEquals("unterirdisch", catalog.habitat("minecraft:plains", true));
        assertEquals("deep_dark", catalog.habitat("minecraft:deep_dark", true));
        assertEquals("plains", catalog.habitat("minecraft:plains", false));
    }

    @Test
    void everySpeciesCanBeCaughtAndLuckHelps() throws Exception {
        Catalog catalog = catalog();
        Random random = new Random(1);
        for (Species species : catalog.species()) {
            String biome = species.biomes().iterator().next();
            boolean day = species.time() != Species.Time.NACHT;
            assertTrue(IntStream.range(0, 40_000).anyMatch(i ->
                    catalog.pick(biome, biome.equals(Catalog.UNDERGROUND), day, 0, random).orElseThrow() == species), species.id());
        }
        assertTrue(legendaryShare(catalog, 0.55) > 3 * legendaryShare(catalog, 0));
    }

    private static double legendaryShare(Catalog catalog, double luck) {
        Random random = new Random(2);
        return IntStream.range(0, 50_000).filter(i ->
                catalog.pick("river", false, true, luck, random).orElseThrow().rarity().rank() == 4).count() / 50_000.0;
    }

    @Test
    void rolledFishStayInRangeAndPriceFollowsQuality() throws Exception {
        Random random = new Random(3);
        List<Double> stars = List.of(1.0, 1.25, 1.5, 2.0, 3.0);
        for (Species species : catalog().species()) {
            for (int i = 0; i < 200; i++) {
                Catch fish = CatchRoller.roll(species, random.nextDouble(), 0.1, new UUID(0, 1), random);
                assertTrue(fish.cm() >= species.minCm() - 0.5 && fish.cm() <= species.maxCm() + 0.5, species.id());
                assertTrue(fish.kg() > 0 && fish.kg() <= species.maxKg() * 1.1, species.id());
                assertTrue(fish.stars() >= 1 && fish.stars() <= 5);
            }
            Catch low = new Catch(species, species.minCm(), 1, 1, new UUID(0, 1));
            Catch high = new Catch(species, species.maxCm(), 1, 5, new UUID(0, 1));
            assertTrue(CatchRoller.price(high, 1, stars) > CatchRoller.price(low, 1, stars));
        }
    }

    @Test
    void brokenFishFileNamesTheProblem() throws Exception {
        YamlConfiguration fish = yaml("fische.yml");
        fish.set("fische.wels.seltenheit", "mond");
        fish.set("fische.hering.cm", List.of(5));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new Catalog(yaml("config.yml"), fish));
        assertTrue(error.getMessage().contains("fische.wels") && error.getMessage().contains("fische.hering"));
    }

    @Test
    void playerDataSurvivesSaving() throws Exception {
        Catalog catalog = catalog();
        Species species = catalog.species("goldforelle");
        PlayerData data = new PlayerData();
        assertFalse(data.addCatch(new Catch(species, 62, 3, 3, new UUID(0, 1))), "erster Fang ist kein gebrochener Rekord");
        assertTrue(data.addCatch(new Catch(species, 70, 4, 2, new UUID(0, 1))));
        data.enter(new Catch(species, 62, 3, 3, new UUID(0, 1)));
        data.claim(10);
        data.addPendingReward(0);
        data.addPendingReward(2);
        YamlConfiguration loaded = new YamlConfiguration();
        loaded.loadFromString(data.toYaml().saveToString());
        PlayerData copy = PlayerData.fromYaml(loaded);
        assertEquals(new PlayerData.Entry(2, 70, 4, 3, true), copy.entry("goldforelle"));
        assertTrue(copy.claimed(10));
        assertEquals(List.of(0, 2), copy.takePendingRewards());
        assertFalse(copy.hasPendingRewards());
        assertEquals(1, copy.entered(catalog));
        assertFalse(copy.reached(catalog, 1));
    }

    /** Jeder feste Textschlüssel aus dem Code muss in der nachrichten.yml stehen. */
    @Test
    void allTextKeysExist() throws Exception {
        YamlConfiguration texts = yaml("nachrichten.yml");
        Pattern call = Pattern.compile("(?:\\.send\\([^\"]*?|\\.get\\(|\\.lines\\(|\\bget\\()\"([a-z]+(?:[.-][a-z]+)*)\"(?!\\s*\\+)");
        int found = 0;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.endsWith("ContestSettings.java")).toList()) {
                Matcher matcher = call.matcher(Files.readString(file));
                while (matcher.find()) {
                    found++;
                    assertTrue(texts.contains(matcher.group(1)), file.getFileName() + ": " + matcher.group(1));
                }
            }
        }
        assertTrue(found > 50, "nur " + found + " Schlüssel gefunden");
        for (String key : List.of("menue.lexikon.eingetragen", "menue.lexikon.gefangen", "menue.lexikon.unbekannt",
                "menue.lexikon.fortschritt.offen", "menue.lexikon.fortschritt.bereit", "menue.lexikon.fortschritt.abgeholt",
                "upgrade.schnur.beschreibung", "upgrade.rolle.beschreibung", "upgrade.griff.beschreibung",
                "upgrade.koeder.beschreibung", "upgrade.haken.beschreibung", "upgrade.lockstoff.beschreibung",
                "minispiel.titel-treffer", "minispiel.titel-daneben", "minispiel.leiste-leicht", "minispiel.leiste-mittel", "minispiel.leiste-stark",
                "event.art.gesamtlaenge.name", "event.art.gesamtlaenge.ziel", "event.art.gesamtlaenge.wert",
                "event.art.kuerzeste.name", "event.art.kuerzeste.ziel", "event.art.kuerzeste.wert",
                "event.art.seltenster.name", "event.art.seltenster.ziel", "event.art.seltenster.wert",
                "event.art.meiste.name", "event.art.meiste.ziel", "event.art.meiste.wert",
                "event.belohnung", "event.belohnung-ohne-geld", "menue.haupt.event.name", "menue.haupt.event.text",
                "zeit.immer", "zeit.tag", "zeit.nacht")) assertTrue(texts.contains(key), key);
    }

    @Test
    void commandNameIsShownInTexts() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("alt", "Hilfe: /angeln event");
        yaml.set("neu", "Hilfe: /<befehl> event");
        Texts texts = new Texts(yaml, "fischen").withCommand("fisch");
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        assertEquals("Hilfe: /fisch event", plain.serialize(texts.get("alt")));
        assertEquals("Hilfe: /fisch event", plain.serialize(texts.get("neu")));

        YamlConfiguration config = yaml("config.yml");
        config.set("befehle.haupt", List.of("/fisch en"));
        assertThrows(IllegalArgumentException.class, () -> Settings.read(config, yaml("event.yml"), catalog()));
    }

    @Test
    void regionsAreRead() throws Exception {
        YamlConfiguration config = yaml("config.yml");
        assertTrue(Settings.read(config, yaml("event.yml"), catalog()).regions().isEmpty());
        config.set("angeln.regionen", List.of("Angelsee", "world:Hafen "));
        Settings settings = Settings.read(config, yaml("event.yml"), catalog());
        assertEquals(Set.of("angelsee", "world:hafen"), settings.regions());
        assertEquals(0, settings.regionVanillaShare());
        assertTrue(settings.contests().regionsOnly());
    }

    /** Früher gefangene Arten werden nachgetragen, Rekorde bleiben. */
    @Test
    void caughtSpeciesAreEnteredLater() throws Exception {
        Catalog catalog = catalog();
        YamlConfiguration old = new YamlConfiguration();
        old.set("arten.wels.anzahl", 3);
        old.set("arten.wels.cm", 150.0);
        old.set("arten.wels.eingetragen", false);
        PlayerData data = PlayerData.fromYaml(old);
        assertEquals(0, data.entered(catalog));
        data.enterCaught();
        assertEquals(1, data.entered(catalog));
        PlayerData.Entry entry = PlayerData.fromYaml(data.toYaml()).entry("wels");
        assertTrue(entry.entered());
        assertEquals(3, entry.count());
        assertEquals(150.0, entry.cm());
        assertTrue(Settings.read(yaml("config.yml"), yaml("event.yml"), catalog).autoEntry());
    }
}
