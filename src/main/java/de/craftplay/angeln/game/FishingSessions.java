package de.craftplay.angeln.game;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import de.craftplay.angeln.Texts;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.CatchRoller;
import de.craftplay.angeln.fish.Rarity;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.item.Rods;
import de.craftplay.angeln.item.Upgrade;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.TitlePart;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Verbindet das Minispiel mit den Spielern: Steuerung, Anzeige und Ergebnis. */
public final class FishingSessions {
    private static final int CELLS = 60;
    private static final int BANNER_TEXT = 118;
    /** So lange nennt das Banner die Stärke des Fisches, danach die Steuerung. */
    private static final int INTRO_TICKS = 30;
    private static final Title.Times TIMES = Title.Times.times(Duration.ZERO, Duration.ofMillis(600), Duration.ofMillis(100));

    private static final class Session {
        final Player player;
        final FishHook hook;
        final EquipmentSlot hand;
        final Species species;
        final double quality;
        final ReelGame game;
        /** Fehlt bei der Grafik, dort steht der Fortschritt im Bild. */
        final BossBar bar;
        final Component intro;
        final int started;
        ReelGame.Click feedback = ReelGame.Click.IGNORED;
        int feedbackUntil;
        int rightClick = -10;
        int leftInput = -10;

        Session(Player player, FishHook hook, EquipmentSlot hand, Species species, double quality, ReelGame game, BossBar bar, Component intro, int started) {
            this.player = player;
            this.hook = hook;
            this.hand = hand;
            this.species = species;
            this.quality = quality;
            this.game = game;
            this.bar = bar;
            this.intro = intro;
            this.started = started;
        }
    }

    private final AngelnPlugin plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private int tick;

    public FishingSessions(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean active(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public void start(Player player, FishHook hook, EquipmentSlot hand, Species species) {
        ItemStack rod = player.getInventory().getItem(hand);
        double difficulty = species.rarity().difficulty() * plugin.settings().difficultyFactor();
        ReelGame game = new ReelGame(difficulty, plugin.rods().gameBonus(rod), plugin.settings().zoneFactor(),
                plugin.settings().maxGameTicks(), ThreadLocalRandom.current());
        String strength = strength(species.rarity());
        boolean graphic = !plugin.settings().actionBar() && Graphics.shownTo(player, plugin.settings().graphics());
        BossBar bar = graphic ? null : BossBar.bossBar(plugin.texts().get("minispiel.leiste-" + strength),
                (float) game.progress(), BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        Session session = new Session(player, hook, hand, species, plugin.rods().effect(rod, Upgrade.HAKEN), game, bar,
                plugin.texts().get("minispiel.banner-" + strength), tick);
        sessions.put(player.getUniqueId(), session);
        if (bar != null) player.showBossBar(bar);
        player.sendTitlePart(TitlePart.TIMES, TIMES);
        player.playSound(player, Sound.ENTITY_FISHING_BOBBER_SPLASH, 0.6f, 1f);
        show(session);
    }

    /** Verrät nur grob, wie stark der Fisch ist. */
    private static String strength(Rarity rarity) {
        if (rarity.difficulty() < 0.4) return "leicht";
        return rarity.difficulty() < 0.6 ? "mittel" : "stark";
    }

    public void tick() {
        tick++;
        for (Session session : List.copyOf(sessions.values())) {
            Player player = session.player;
            if (!player.isOnline() || player.isDead() || !session.hook.isValid()
                    || !Rods.isRod(player.getInventory().getItem(session.hand))) {
                end(session);
                plugin.texts().send(player, "minispiel.abgebrochen");
                continue;
            }
            ReelGame.State state = session.game.tick();
            if (state == ReelGame.State.RUNNING) {
                show(session);
                if (tick % 10 == 0) effects(session);
                continue;
            }
            finish(session);
        }
    }

    private void finish(Session session) {
        end(session);
        if (session.game.state() == ReelGame.State.WON) win(session);
        else lose(session);
    }

    /** Linksklick des Spielers. Die Verzögerung seiner Verbindung wird ausgeglichen. */
    public void click(Player player) {
        Session session = sessions.get(player.getUniqueId());
        // Ein Rechtsklick schwingt den Arm ebenfalls und soll nicht als Linksklick zählen.
        if (session == null || tick - session.rightClick <= 1) return;
        // Ein Klick kann mehrere Ereignisse auslösen, und eine gehaltene Taste sendet jeden Tick eines.
        boolean repeated = tick - session.leftInput <= 2;
        session.leftInput = tick;
        if (repeated) return;
        ReelGame.Click result = session.game.click(Math.round(player.getPing() / 50f));
        if (result == ReelGame.Click.IGNORED) return;
        session.feedback = result;
        session.feedbackUntil = tick + 10;
        if (result == ReelGame.Click.HIT) player.playSound(player, Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, (float) (0.8 + session.game.progress() * 0.8));
        else player.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.6f);
        if (session.game.state() == ReelGame.State.RUNNING) show(session);
        else finish(session);
    }

    public void rightClick(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session != null) session.rightClick = tick;
    }

    private void show(Session session) {
        ReelGame game = session.game;
        if (session.bar == null) {
            showGraphic(session);
            return;
        }
        session.bar.progress((float) game.progress());
        session.bar.color(game.progress() < 0.25 ? BossBar.Color.RED : game.progress() < 0.6 ? BossBar.Color.YELLOW : BossBar.Color.GREEN);
        Component bar = render(game);
        if (plugin.settings().actionBar()) {
            session.player.sendActionBar(bar);
        } else {
            session.player.sendTitlePart(TitlePart.SUBTITLE, bar);
            session.player.sendTitlePart(TitlePart.TITLE, title(session));
        }
    }

    private void showGraphic(Session session) {
        ReelGame.Click feedback = tick < session.feedbackUntil ? session.feedback : ReelGame.Click.IGNORED;
        Component banner = switch (feedback) {
            case HIT -> plugin.texts().get("minispiel.titel-treffer");
            case MISS -> plugin.texts().get("minispiel.titel-daneben");
            case IGNORED -> tick - session.started < INTRO_TICKS ? session.intro : plugin.texts().get("minispiel.banner");
        };
        session.player.sendTitlePart(TitlePart.SUBTITLE, Graphics.gamePicture(ReelGraphic.WIDTH, BANNER_TEXT, banner,
                end -> ReelGraphic.render(session.game, feedback, end)));
        session.player.sendTitlePart(TitlePart.TITLE, Component.empty());
    }

    private Component title(Session session) {
        if (tick >= session.feedbackUntil) return plugin.texts().get("minispiel.titel");
        return plugin.texts().get(session.feedback == ReelGame.Click.HIT ? "minispiel.titel-treffer" : "minispiel.titel-daneben");
    }

    private static Component render(ReelGame game) {
        int marker = Math.clamp(Math.round(game.marker() * (CELLS - 1)), 1, CELLS - 2);
        TextComponent.Builder line = Component.text();
        StringBuilder run = new StringBuilder();
        NamedTextColor color = null;
        for (int i = 0; i < CELLS; i++) {
            double position = (double) i / (CELLS - 1);
            NamedTextColor next = Math.abs(i - marker) <= 1 ? NamedTextColor.WHITE
                    : Math.abs(position - game.zoneCenter()) <= game.zoneWidth() / 2 ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY;
            if (next != color && color != null) {
                line.append(Component.text(run.toString(), color));
                run.setLength(0);
            }
            color = next;
            run.append('|');
        }
        return line.append(Component.text(run.toString(), color)).build();
    }

    private void effects(Session session) {
        var place = session.hook.getLocation();
        place.getWorld().spawnParticle(Particle.SPLASH, place, 8, 0.3, 0.1, 0.3);
        session.player.playSound(session.player, Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.25f,
                (float) (0.7 + session.game.progress()));
    }

    private void end(Session session) {
        sessions.remove(session.player.getUniqueId());
        if (session.bar != null) session.player.hideBossBar(session.bar);
        session.player.clearTitle();
    }

    private void lose(Session session) {
        session.hook.remove();
        session.player.playSound(session.player, Sound.ENTITY_ITEM_BREAK, 0.5f, 0.8f);
        plugin.texts().send(session.player, "minispiel.verloren");
    }

    private void win(Session session) {
        Player player = session.player;
        session.hook.remove();
        if (player.getGameMode() != GameMode.CREATIVE) player.damageItemStack(session.hand, 1);

        Catch fish = CatchRoller.roll(session.species, session.game.accuracy(), session.quality,
                player.getUniqueId(), ThreadLocalRandom.current());
        boolean record = plugin.players().get(player.getUniqueId()).addCatch(fish);
        ItemStack item = plugin.items().create(fish);
        player.give(item);
        Rarity rarity = fish.species().rarity();
        player.giveExp(rarity.experience(), true);
        player.incrementStatistic(Statistic.FISH_CAUGHT);
        player.playSound(player, rarity.rank() >= 3 ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);

        Component shown = plugin.items().title(fish).hoverEvent(item.asHoverEvent());
        plugin.texts().send(player, "fang.gefangen", "fang", shown, "seltenheit", plugin.items().rarity(rarity),
                "kg", Texts.kg(fish.kg()));
        if (record) plugin.texts().send(player, "fang.rekord", "cm", Texts.cm(fish.cm()));
        if (!plugin.players().get(player.getUniqueId()).entry(fish.species().id()).entered()) {
            plugin.texts().send(player, "fang.neu");
        }
        plugin.contests().record(player, fish, session.hook.getLocation());
        Rarity from = plugin.settings().announceFrom();
        if (from != null && rarity.rank() >= from.rank()) {
            plugin.texts().send(plugin.getServer(), "fang.ansage", "spieler", player.getName(), "fang", shown);
        }
    }

    public void cancel(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session != null) end(session);
    }

    public void cancelAll() {
        List.copyOf(sessions.values()).forEach(this::end);
    }
}
