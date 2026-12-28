package de.craftplay.angeln.event;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Settings;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.event.Contest.Score;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.player.PlayerData;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.CommandException;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.stream.Collectors;

/** Startet, zeigt und beendet Angel-Events. {@link #tick} läuft einmal pro Sekunde. */
public final class Contests {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("EEEE, HH:mm", Locale.GERMAN);
    private static final int LEADER_PAUSE_SECONDS = 15;
    private static final int SHOWN_PLACES = 10;

    private final AngelnPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();

    private Contest contest;
    private long endNanos;
    private int totalSeconds;
    private int lastRemaining;
    private UUID announcedLeader;
    private int leaderPause;

    private ContestSettings.Start next;
    private ContestMode nextMode;
    private boolean nextAnnounced;

    public Contests(AngelnPlugin plugin) {
        this.plugin = plugin;
        reschedule();
    }

    private ContestSettings settings() {
        return plugin.settings().contests();
    }

    public boolean running() {
        return contest != null;
    }

    /** Übernimmt neue Einstellungen. Wurden Events abgeschaltet, endet ein laufendes ohne Wertung. */
    public void reload() {
        if (!settings().enabled()) abort();
        reschedule();
    }

    /** Sucht den nächsten Termin. Ein unveränderter Termin behält seine schon ausgeloste Art. */
    private void reschedule() {
        ContestSettings.Start found = settings().next(ZonedDateTime.now()).orElse(null);
        if (found != null && found.equals(next) && settings().modes().contains(nextMode)) return;
        next = found;
        nextAnnounced = false;
        nextMode = found == null ? null : found.slot().mode() != null ? found.slot().mode() : randomMode();
    }

    /** Eine der eingeschalteten Arten. Nur aufrufen, wenn Events eingeschaltet sind. */
    public ContestMode randomMode() {
        List<ContestMode> modes = List.copyOf(settings().modes());
        return modes.get(ThreadLocalRandom.current().nextInt(modes.size()));
    }

    public void tick() {
        if (contest != null) tickRunning();
        if (next == null) return;
        ZonedDateTime now = ZonedDateTime.now();
        if (!now.isBefore(next.time())) {
            ContestMode mode = nextMode;
            reschedule();
            if (contest != null) {
                plugin.getLogger().info("Geplantes Angel-Event entfällt, weil noch eines läuft.");
            } else if (plugin.getServer().getOnlinePlayers().size() < settings().minPlayers()) {
                plugin.texts().send(plugin.getServer(), "event.zu-wenig-spieler", "anzahl", settings().minPlayers());
            } else {
                start(mode, settings().minutes());
            }
        } else if (!nextAnnounced && contest == null && !now.isBefore(next.time().minusMinutes(settings().announceMinutes()))) {
            nextAnnounced = true;
            long minutes = Math.max(1, Math.round(Duration.between(now, next.time()).toSeconds() / 60.0));
            plugin.texts().send(plugin.getServer(), "event.ankuendigung", "art", name(nextMode), "minuten", minutes);
        }
    }

    /** Zählen nur Fänge aus den eingestellten Regionen? */
    private boolean restricted() {
        return settings().regionsOnly() && !plugin.settings().regions().isEmpty() && plugin.regions().available();
    }

    private String regionNames() {
        return plugin.settings().regions().stream().map(name -> name.substring(name.indexOf(':') + 1))
                .distinct().sorted().collect(Collectors.joining(", "));
    }

    private Component name(ContestMode mode) {
        return plugin.texts().get("event.art." + mode.id() + ".name");
    }

    private Component goal(ContestMode mode) {
        return plugin.texts().get("event.art." + mode.id() + ".ziel", "anzahl", settings().minCatchesShortest());
    }

    /** @return {@code false}, wenn schon ein Event läuft */
    public boolean start(ContestMode mode, int minutes) {
        if (contest != null) return false;
        contest = new Contest(mode, settings().minCatchesShortest());
        totalSeconds = minutes * 60;
        lastRemaining = totalSeconds;
        endNanos = System.nanoTime() + Duration.ofMinutes(minutes).toNanos();
        announcedLeader = null;
        leaderPause = 0;
        for (Component line : plugin.texts().lines("event.start", "art", name(mode), "ziel", goal(mode), "minuten", minutes)) {
            plugin.getServer().sendMessage(line);
        }
        if (restricted()) plugin.texts().send(plugin.getServer(), "event.nur-regionen", "regionen", regionNames());
        playSound(Sound.EVENT_RAID_HORN);
        updateBars(contest.ranking());
        return true;
    }

    private void playSound(Sound sound) {
        for (Player player : plugin.getServer().getOnlinePlayers()) player.playSound(player, sound, 0.6f, 1f);
    }

    private int remaining() {
        return (int) Math.max(0, Math.ceilDiv(endNanos - System.nanoTime(), 1_000_000_000L));
    }

    private void tickRunning() {
        int remaining = remaining();
        if (remaining == 0) {
            finish();
            return;
        }
        for (int minutes : settings().reminders()) {
            if (remaining <= minutes * 60 && lastRemaining > minutes * 60) {
                plugin.texts().send(plugin.getServer(), "event.restzeit", "minuten", minutes);
            }
        }
        lastRemaining = remaining;
        List<Score> ranking = contest.ranking();
        if (leaderPause > 0) leaderPause--;
        if (leaderPause == 0 && !ranking.isEmpty() && !ranking.getFirst().player().equals(announcedLeader)) {
            Score leader = ranking.getFirst();
            announcedLeader = leader.player();
            leaderPause = LEADER_PAUSE_SECONDS;
            plugin.texts().send(plugin.getServer(), "event.fuehrung", "spieler", leader.name(), "wert", value(leader));
        }
        updateBars(ranking);
    }

    /** Wertet einen selbst geangelten Fisch, falls gerade ein Event läuft. */
    public void record(Player player, Catch fish, Location place) {
        if (contest == null || remaining() == 0) return;
        if (restricted() && !plugin.regions().contains(plugin.settings().regions(), place)) {
            plugin.texts().send(player, "event.ausserhalb", "regionen", regionNames());
            return;
        }
        contest.add(player.getUniqueId(), player.getName(), fish);
        updateBars(contest.ranking());
    }

    private Component value(Score score) {
        return plugin.texts().get("event.art." + contest.mode().id() + ".wert", "cm", Texts.cm(score.cm()),
                "anzahl", score.count(), "fang", plugin.items().title(score.best()));
    }

    private static int place(List<Score> ranking, UUID player) {
        for (int i = 0; i < ranking.size(); i++) {
            if (ranking.get(i).player().equals(player)) return i + 1;
        }
        return 0;
    }

    private Component standing(List<Score> ranking, UUID player) {
        int place = place(ranking, player);
        return place == 0 ? plugin.texts().get("event.stand-offen", "anzahl", contest.missing(player))
                : plugin.texts().get("event.stand", "platz", place, "wert", value(ranking.get(place - 1)));
    }

    private void updateBars(List<Score> ranking) {
        if (!settings().bossBar()) {
            hideBars();
            return;
        }
        int remaining = remaining();
        float progress = Math.clamp((float) remaining / totalSeconds, 0f, 1f);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            BossBar bar = bars.computeIfAbsent(player.getUniqueId(), id -> {
                BossBar created = BossBar.bossBar(Component.empty(), 1, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
                player.showBossBar(created);
                return created;
            });
            bar.progress(progress);
            bar.name(plugin.texts().get("event.leiste", "art", name(contest.mode()), "zeit", clock(remaining),
                    "stand", standing(ranking, player.getUniqueId())));
        }
    }

    private static String clock(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private void hideBars() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            BossBar bar = bars.get(player.getUniqueId());
            if (bar != null) player.hideBossBar(bar);
        }
        bars.clear();
    }

    /** Zeigt die laufende Rangliste oder den nächsten Termin. */
    public void showStatus(CommandSender target) {
        if (contest == null) {
            if (!settings().enabled()) plugin.texts().send(target, "event.deaktiviert");
            else if (next == null) plugin.texts().send(target, "event.keines");
            else plugin.texts().send(target, "event.naechstes", "art", name(nextMode), "zeit", CLOCK.format(next.time()));
            return;
        }
        List<Score> ranking = contest.ranking();
        plugin.texts().send(target, "event.rangliste", "art", name(contest.mode()), "zeit", clock(remaining()));
        target.sendMessage(goal(contest.mode()));
        if (restricted()) plugin.texts().send(target, "event.nur-regionen", "regionen", regionNames());
        sendPlaces(target, ranking, SHOWN_PLACES);
        if (target instanceof Player player) target.sendMessage(standing(ranking, player.getUniqueId()));
    }

    private void sendPlaces(Audience target, List<Score> ranking, int limit) {
        if (ranking.isEmpty()) target.sendMessage(plugin.texts().get("event.niemand"));
        for (int i = 0; i < Math.min(limit, ranking.size()); i++) {
            Score score = ranking.get(i);
            target.sendMessage(plugin.texts().get("event.platz", "platz", i + 1, "spieler", score.name(), "wert", value(score)));
        }
    }

    /** Beendet das Event mit Wertung und Belohnungen. */
    public void finish() {
        if (contest == null) return;
        List<Score> ranking = contest.ranking();
        plugin.texts().send(plugin.getServer(), "event.ende", "art", name(contest.mode()));
        sendPlaces(plugin.getServer(), ranking, 3);
        Set<UUID> participants = new HashSet<>(contest.participants());
        for (UUID id : participants) {
            int place = place(ranking, id);
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && place > 3) player.sendMessage(standing(ranking, id));
        }
        contest = null;
        hideBars();
        playSound(Sound.UI_TOAST_CHALLENGE_COMPLETE);
        for (UUID id : participants) {
            int place = place(ranking, id);
            int reward = place > 0 && settings().rewards().containsKey(place) ? place : ContestSettings.PARTICIPATION;
            if (!settings().rewards().containsKey(reward)) continue;
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                pay(player, reward);
            } else {
                plugin.players().get(id).addPendingReward(reward);
                plugin.players().unload(id);
            }
        }
    }

    /** Beendet das Event ohne Wertung. */
    public void abort() {
        if (contest == null) return;
        contest = null;
        hideBars();
        plugin.texts().send(plugin.getServer(), "event.abgebrochen");
    }

    private void pay(Player player, int place) {
        Settings.Reward reward = settings().rewards().get(place);
        if (reward == null) return;
        boolean money = reward.money() > 0 && plugin.economy().available();
        if (money && !plugin.economy().deposit(player, reward.money())) {
            money = false;
            plugin.getLogger().warning("Event-Belohnung von " + reward.money() + " für " + player.getName() + " wurde nicht ausgezahlt.");
        }
        player.giveExp(reward.experience());
        for (String command : reward.commands()) {
            // Ein fehlerhafter fremder Befehl darf die übrigen Auszahlungen nicht verhindern.
            try {
                plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(),
                        command.replace("%spieler%", player.getName()).replace("%platz%", String.valueOf(place)));
            } catch (CommandException e) {
                plugin.getLogger().log(Level.WARNING, "Event-Befehl fehlgeschlagen: " + command, e);
            }
        }
        Component title = place == ContestSettings.PARTICIPATION ? plugin.texts().get("event.fuer-teilnahme")
                : plugin.texts().get("event.fuer-platz", "platz", place);
        plugin.texts().send(player, money ? "event.belohnung" : "event.belohnung-ohne-geld", "wofuer", title,
                "geld", plugin.economy().format(reward.money()), "erfahrung", reward.experience());
    }

    /** Zahlt Belohnungen aus, die während der Abwesenheit angefallen sind. */
    public void join(Player player) {
        if (!plugin.players().get(player.getUniqueId()).hasPendingRewards()) return;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            PlayerData data = plugin.players().get(player.getUniqueId());
            List<Integer> places = data.takePendingRewards();
            plugin.players().save(player.getUniqueId());
            for (int place : places) pay(player, place);
        }, 40);
    }

    public void quit(Player player) {
        bars.remove(player.getUniqueId());
    }
}
