package de.craftplay.angeln.event;

import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.Rarity;
import de.craftplay.angeln.fish.Species;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ContestTest {
    private static final UUID ANNA = new UUID(0, 1), BEN = new UUID(0, 2), CARO = new UUID(0, 3);

    private static Catch fish(int rank, double cm, int stars) {
        Rarity rarity = new Rarity("r" + rank, rank, "R" + rank, null, 1, 0, 0, null);
        return new Catch(new Species("s" + rank, "S", rarity, 1, 300, 1, 1, "cod", Set.of(), Species.Time.IMMER), cm, 1, stars, ANNA);
    }

    /** Anna: 2 große, Ben: 3 kleine, Caro: 1 legendärer. */
    private static List<UUID> order(ContestMode mode) {
        Contest contest = new Contest(mode, 2);
        contest.add(ANNA, "Anna", fish(1, 100, 2));
        contest.add(BEN, "Ben", fish(0, 10.1, 5));
        contest.add(BEN, "Ben", fish(1, 10.2, 3));
        contest.add(CARO, "Caro", fish(4, 50, 1));
        contest.add(BEN, "Ben", fish(0, 10.3, 1));
        contest.add(ANNA, "Anna", fish(0, 90, 5));
        return contest.ranking().stream().map(Contest.Score::player).toList();
    }

    @Test
    void everyModeHasItsOwnOrder() {
        assertEquals(List.of(ANNA, CARO, BEN), order(ContestMode.GESAMTLAENGE));
        assertEquals(List.of(BEN, ANNA), order(ContestMode.KUERZESTE), "Caro hat zu wenige Fische");
        assertEquals(List.of(CARO, BEN, ANNA), order(ContestMode.SELTENSTER), "gleiche Seltenheit: Sterne zählen");
        assertEquals(List.of(BEN, ANNA, CARO), order(ContestMode.MEISTE));
    }

    @Test
    void firstToReachTheScoreWinsTies() {
        Contest count = new Contest(ContestMode.MEISTE, 3);
        count.add(ANNA, "Anna", fish(0, 10, 1));
        count.add(BEN, "Ben", fish(0, 10, 1));
        count.add(BEN, "Ben", fish(0, 10, 1));
        count.add(ANNA, "Anna", fish(0, 10, 1));
        assertEquals(BEN, count.ranking().getFirst().player());

        Contest rare = new Contest(ContestMode.SELTENSTER, 3);
        rare.add(ANNA, "Anna", fish(3, 10, 2));
        rare.add(BEN, "Ben", fish(3, 90, 2));
        rare.add(ANNA, "Anna", fish(0, 10, 5));
        assertEquals(ANNA, rare.ranking().getFirst().player(), "ein schlechterer Fang ändert den Zeitpunkt nicht");
    }

    @Test
    void missingCatchesAreCounted() {
        Contest contest = new Contest(ContestMode.KUERZESTE, 3);
        assertEquals(3, contest.missing(ANNA));
        contest.add(ANNA, "Anna", fish(0, 10, 1));
        assertEquals(2, contest.missing(ANNA));
        assertTrue(contest.ranking().isEmpty());
        assertEquals(Set.of(ANNA), contest.participants());
        assertEquals(1, new Contest(ContestMode.MEISTE, 3).missing(ANNA));
    }

    private static YamlConfiguration bundled() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new File("src/main/resources/event.yml"));
        return yaml;
    }

    @Test
    void missingValuesComeFromTheBundledFile() throws Exception {
        YamlConfiguration old = new YamlConfiguration();
        old.set("mindestspieler", 1);
        old.setDefaults(bundled());
        ContestSettings settings = ContestSettings.read(old);
        assertEquals(1, settings.minPlayers());
        assertEquals("Europe/Berlin", settings.zone().getId());
        assertEquals(15, settings.minutes());
        assertEquals(2, settings.schedule().size());
        assertEquals(Set.of(0, 1, 2, 3), settings.rewards().keySet());
        assertEquals(2000, settings.rewards().get(1).money());
        assertTrue(settings.bossBar());
    }

    @Test
    void scheduleFindsTheNextStart() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                zeitzone: Europe/Berlin
                zeitplan:
                  - {uhrzeit: 18:00, art: meiste}
                  - {uhrzeit: '9:30', art: zufall, tage: [sa, sonntag]}
                """);
        yaml.setDefaults(bundled());
        ContestSettings settings = ContestSettings.read(yaml);
        // Montag, 28.12.2026
        var evening = settings.next(ZonedDateTime.parse("2026-12-28T17:59:00+01:00[Europe/Berlin]")).orElseThrow();
        assertEquals(ZonedDateTime.parse("2026-12-28T18:00:00+01:00[Europe/Berlin]"), evening.time());
        assertEquals(ContestMode.MEISTE, evening.slot().mode());
        assertEquals(ZonedDateTime.parse("2026-12-29T18:00:00+01:00[Europe/Berlin]"), settings.next(evening.time()).orElseThrow().time());
        var weekend = settings.next(ZonedDateTime.parse("2027-01-01T23:30:00Z")).orElseThrow();
        assertEquals(ZonedDateTime.parse("2027-01-02T09:30:00+01:00[Europe/Berlin]"), weekend.time());
        assertNull(weekend.slot().mode());
    }

    @Test
    void wrongScheduleIsRejected() throws Exception {
        for (Map<String, ?> entry : List.of(Map.of("uhrzeit", "25:00"), Map.of("art", "meiste"),
                Map.of("uhrzeit", "18:00", "art", "groesster"), Map.of("uhrzeit", "18:00", "tage", List.of("funday")))) {
            YamlConfiguration yaml = bundled();
            yaml.set("zeitplan", List.of(entry));
            assertThrows(IllegalArgumentException.class, () -> ContestSettings.read(yaml), entry.toString());
        }
    }

    @Test
    void contestsCanBeSwitchedOff() throws Exception {
        YamlConfiguration yaml = bundled();
        yaml.set("arten.meiste", false);
        yaml.set("zeitplan", List.of(Map.of("uhrzeit", "18:00", "art", "meiste"), Map.of("uhrzeit", "19:00", "art", "zufall")));
        ContestSettings some = ContestSettings.read(yaml);
        assertEquals(Set.of(ContestMode.GESAMTLAENGE, ContestMode.KUERZESTE, ContestMode.SELTENSTER), some.modes());
        assertEquals(1, some.schedule().size(), "abgeschaltete Art wird nicht geplant");

        yaml.set("aktiv", false);
        ContestSettings off = ContestSettings.read(yaml);
        assertFalse(off.enabled());
        assertTrue(off.next(ZonedDateTime.now()).isEmpty());
        assertEquals(Set.of(0, 1, 2, 3), off.rewards().keySet(), "vorgemerkte Belohnungen bleiben auszahlbar");
    }

    @Test
    void settingsFromOldConfigAreKept() throws Exception {
        YamlConfiguration old = new YamlConfiguration();
        old.loadFromString("""
                event:
                  dauer-minuten: 30
                  zeitplan:
                    - {uhrzeit: '19:15', art: meiste, tage: [montag]}
                  belohnungen:
                    '1': {geld: 777, erfahrung: 5, befehle: ['say hallo']}
                """);
        YamlConfiguration target = bundled();
        ContestSettings.migrate(old.getConfigurationSection("event"), target);
        YamlConfiguration saved = new YamlConfiguration();
        saved.loadFromString(target.saveToString());
        ContestSettings settings = ContestSettings.read(saved);
        assertEquals(30, settings.minutes());
        assertEquals(3, settings.minPlayers());
        assertEquals("19:15", settings.schedule().getFirst().time().toString());
        assertEquals(Set.of(1), settings.rewards().keySet());
        assertEquals(777, settings.rewards().get(1).money());
        assertEquals(List.of("say hallo"), settings.rewards().get(1).commands());
        assertTrue(target.saveToString().contains("# false = Events komplett aus"), "Kommentare bleiben");
    }
}
