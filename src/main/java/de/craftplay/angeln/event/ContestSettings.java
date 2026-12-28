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

/** Geprüfte Werte aus dem Abschnitt {@code event} der config.yml. */
public record ContestSettings(int minutes, int minPlayers, int announceMinutes, Set<Integer> reminders, boolean bossBar,
                              int minCatchesShortest, ZoneId zone, List<Slot> schedule,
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
        String zoneName = c.getString("event.zeitzone");
        try {
            zone = zoneName == null || zoneName.isBlank() ? ZoneId.systemDefault() : ZoneId.of(zoneName);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("event.zeitzone: '" + zoneName + "' ist unbekannt", e);
        }
        List<Slot> schedule = new ArrayList<>();
        for (Map<?, ?> entry : c.getMapList("event.zeitplan")) schedule.add(slot(entry));

        // Fehlt der Abschnitt in einer älteren Datei, gelten die mitgelieferten Belohnungen.
        String path = "event.belohnungen";
        Configuration defaults = c.getRoot() == null ? null : c.getRoot().getDefaults();
        ConfigurationSection section = (c.isSet(path) || defaults == null ? c : defaults).getConfigurationSection(path);
        SortedMap<Integer, Settings.Reward> rewards = new TreeMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (!key.matches("[1-9][0-9]{0,2}|teilnahme")) {
                    throw new IllegalArgumentException(path + "." + key + ": muss ein Platz ab 1 oder 'teilnahme' sein");
                }
                rewards.put(key.equals("teilnahme") ? PARTICIPATION : Integer.parseInt(key), Settings.Reward.read(section, key));
            }
        }
        return new ContestSettings(Math.clamp(c.getInt("event.dauer-minuten"), 1, 1440),
                Math.max(1, c.getInt("event.mindestspieler")), Math.max(0, c.getInt("event.ankuendigung-minuten")),
                Set.copyOf(c.getIntegerList("event.restzeit-ansagen")), c.getBoolean("event.leiste"),
                Math.max(1, c.getInt("event.kuerzeste-mindestfaenge")), zone, List.copyOf(schedule),
                Collections.unmodifiableSortedMap(rewards));
    }

    private static Slot slot(Map<?, ?> entry) {
        String where = "event.zeitplan " + entry + ": ";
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
