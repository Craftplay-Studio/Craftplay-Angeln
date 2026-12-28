package de.craftplay.angeln.event;

import de.craftplay.angeln.Settings;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/** Geprüfte Werte aus der event.yml. {@code modes} enthält die eingeschalteten Arten und ist leer, wenn Events aus sind. */
public record ContestSettings(Set<ContestMode> modes, int minutes, int minPlayers, int announceMinutes, Set<Integer> reminders, boolean bossBar,
                              int minCatchesShortest, boolean regionsOnly, ZoneId zone, List<Slot> schedule,
                              SortedMap<Integer, Settings.Reward> rewards) {
    /** Schlüssel der Teilnahmebelohnung in {@link #rewards}. */
    public static final int PARTICIPATION = 0;
    private static final List<String> DAYS =
            List.of("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    /** Ein Eintrag im Zeitplan; {@code mode} ist {@code null} für eine zufällige Art. */
    public record Slot(LocalTime time, Set<DayOfWeek> days, ContestMode mode) {
    }

    /** Ein konkreter Termin. */
    public record Start(ZonedDateTime time, Slot slot) {
    }

    public static ContestSettings read(ConfigurationSection c) {
        ZoneId zone;
        String zoneName = c.getString("zeitzone");
        try {
            zone = zoneName == null || zoneName.isBlank() ? ZoneId.systemDefault() : ZoneId.of(zoneName);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("event.yml, zeitzone: '" + zoneName + "' ist unbekannt", e);
        }
        Set<ContestMode> modes = EnumSet.noneOf(ContestMode.class);
        if (c.getBoolean("aktiv")) {
            for (ContestMode mode : ContestMode.values()) {
                if (c.getBoolean("arten." + mode.id())) modes.add(mode);
            }
        }
        List<Slot> schedule = new ArrayList<>();
        for (Map<?, ?> entry : c.getMapList("zeitplan")) {
            Slot slot = slot(entry);
            if (slot.mode() == null ? !modes.isEmpty() : modes.contains(slot.mode())) schedule.add(slot);
        }

        // Fehlt der Abschnitt, gelten die mitgelieferten Belohnungen.
        String path = "belohnungen";
        Configuration defaults = c.getRoot() == null ? null : c.getRoot().getDefaults();
        ConfigurationSection section = (c.isSet(path) || defaults == null ? c : defaults).getConfigurationSection(path);
        SortedMap<Integer, Settings.Reward> rewards = new TreeMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (!key.matches("[1-9][0-9]{0,2}|teilnahme")) {
                    throw new IllegalArgumentException("event.yml, " + path + "." + key + ": muss ein Platz ab 1 oder 'teilnahme' sein");
                }
                rewards.put(key.equals("teilnahme") ? PARTICIPATION : Integer.parseInt(key), Settings.Reward.read(section, key));
            }
        }
        return new ContestSettings(Collections.unmodifiableSet(modes), Math.clamp(c.getInt("dauer-minuten"), 1, 1440),
                Math.max(1, c.getInt("mindestspieler")), Math.max(0, c.getInt("ankuendigung-minuten")),
                Set.copyOf(c.getIntegerList("restzeit-ansagen")), c.getBoolean("leiste"),
                Math.max(1, c.getInt("kuerzeste-mindestfaenge")), c.getBoolean("nur-in-regionen"), zone, List.copyOf(schedule),
                Collections.unmodifiableSortedMap(rewards));
    }

    private static Slot slot(Map<?, ?> entry) {
        String where = "event.yml, zeitplan " + entry + ": ";
        LocalTime time;
        try {
            // Ohne Anführungszeichen liest YAML 18:00 als Zahl der Minuten.
            time = entry.get("uhrzeit") instanceof Integer minutes ? LocalTime.ofSecondOfDay(minutes * 60L)
                    : LocalTime.parse(String.valueOf(entry.get("uhrzeit")), TIME);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException(where + "uhrzeit muss wie '18:00' aussehen", e);
        }
        Object modeName = entry.get("art");
        ContestMode mode = modeName == null ? null : ContestMode.byId(modeName.toString());
        if (modeName != null && mode == null && !modeName.toString().equalsIgnoreCase("zufall")) {
            throw new IllegalArgumentException(where + "art '" + modeName + "' ist unbekannt");
        }
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        Object dayNames = entry.get("tage");
        for (Object name : dayNames instanceof List<?> list ? list : dayNames == null ? List.of() : List.of(dayNames)) {
            String day = name.toString().toLowerCase(Locale.ROOT);
            int index = 0;
            while (index < 7 && !DAYS.get(index).equals(day) && !DAYS.get(index).substring(0, 2).equals(day)) index++;
            if (index == 7) throw new IllegalArgumentException(where + "Tag '" + name + "' ist unbekannt");
            days.add(DayOfWeek.of(index + 1));
        }
        if (days.isEmpty()) days = EnumSet.allOf(DayOfWeek.class);
        return new Slot(time, days, mode);
    }

    public boolean enabled() {
        return !modes.isEmpty();
    }

    /** Übernimmt den Abschnitt {@code event} aus einer config.yml der Version 0.3.0. */
    public static void migrate(ConfigurationSection old, ConfigurationSection target) {
        for (String key : old.getKeys(false)) {
            ConfigurationSection section = old.getConfigurationSection(key);
            if (section == null) {
                target.set(key, old.get(key));
                continue;
            }
            target.set(key, null);
            target.createSection(key);
            for (String path : section.getKeys(true)) {
                if (!section.isConfigurationSection(path)) target.set(key + "." + path, section.get(path));
            }
        }
    }

    /** Der erste Termin nach diesem Zeitpunkt. */
    public Optional<Start> next(ZonedDateTime after) {
        LocalDate today = after.withZoneSameInstant(zone).toLocalDate();
        List<Start> starts = new ArrayList<>();
        for (Slot slot : schedule) {
            for (int day = 0; day <= 7; day++) {
                LocalDate date = today.plusDays(day);
                ZonedDateTime time = ZonedDateTime.of(date, slot.time(), zone);
                if (slot.days().contains(date.getDayOfWeek()) && time.isAfter(after)) {
                    starts.add(new Start(time, slot));
                    break;
                }
            }
        }
        return starts.stream().min(Comparator.comparing(Start::time));
    }
}
