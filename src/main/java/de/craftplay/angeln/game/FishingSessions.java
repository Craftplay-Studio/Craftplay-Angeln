package de.craftplay.angeln.game;

import de.craftplay.angeln.AngelnPlugin;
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
    private static final Title.Times TIMES = Title.Times.times(Duration.ZERO, Duration.ofMillis(600), Duration.ofMillis(100));

    private record Session(Player player, FishHook hook, EquipmentSlot hand, Species species, double quality,
                           TensionGame game, BossBar bar) {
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
        TensionGame game = new TensionGame(difficulty, plugin.rods().gameBonus(rod),
                plugin.settings().maxGameTicks(), ThreadLocalRandom.current());
        BossBar bar = BossBar.bossBar(plugin.texts().get("minispiel.leiste-" + strength(species.rarity())),
                (float) game.progress(), BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        Session session = new Session(player, hook, hand, species, plugin.rods().effect(rod, Upgrade.HAKEN), game, bar);
        sessions.put(player.getUniqueId(), session);
        player.showBossBar(bar);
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
            TensionGame.State state = session.game.tick(player.isSneaking());
            if (state == TensionGame.State.RUNNING) {
                if (tick % 2 == 0) show(session);
                if (tick % 10 == 0) effects(session);
                continue;
            }
            end(session);
            if (state == TensionGame.State.WON) win(session);
            else lose(session);
        }
    }

    private void show(Session session) {
        TensionGame game = session.game;
        session.bar.progress((float) game.progress());
        session.bar.color(game.progress() < 0.25 ? BossBar.Color.RED : game.progress() < 0.6 ? BossBar.Color.YELLOW : BossBar.Color.GREEN);
        Component bar = render(game);
        if (plugin.settings().actionBar()) {
            session.player.sendActionBar(bar);
        } else {
            session.player.sendTitlePart(TitlePart.SUBTITLE, bar);
            session.player.sendTitlePart(TitlePart.TITLE, plugin.texts().get(game.inZone() ? "minispiel.titel-gut" : "minispiel.titel-schlecht"));
        }
    }

    private static Component render(TensionGame game) {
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
        session.player.hideBossBar(session.bar);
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
        plugin.contests().record(player, fish);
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
