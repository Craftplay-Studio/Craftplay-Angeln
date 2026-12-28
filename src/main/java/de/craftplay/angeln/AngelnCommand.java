package de.craftplay.angeln;

import de.craftplay.angeln.event.ContestMode;
import de.craftplay.angeln.event.Contests;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.CatchRoller;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.menu.LexiconMenu;
import de.craftplay.angeln.menu.MainMenu;
import de.craftplay.angeln.menu.SellMenu;
import de.craftplay.angeln.menu.UpgradeMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

/** Hauptbefehl oder Lexikonbefehl. Die Namen stehen in der config.yml, deshalb nicht in der plugin.yml. */
final class AngelnCommand extends Command {
    private static final String ADMIN = "craftplayangeln.admin";
    private final AngelnPlugin plugin;
    private final boolean lexicon;
    private final List<String> names;

    AngelnCommand(AngelnPlugin plugin, List<String> names, boolean lexicon) {
        super(names.getFirst(), lexicon ? "Öffnet das Fischlexikon" : "Alle Funktionen rund ums Angeln",
                "/" + names.getFirst(), names.subList(1, names.size()));
        this.plugin = plugin;
        this.lexicon = lexicon;
        this.names = names;
        setPermission("craftplayangeln.nutzen");
    }

    List<String> names() {
        return names;
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        if (!plugin.isEnabled() || !testPermission(sender)) return true;
        String action = lexicon ? "lexikon"
                : args.length == 0 ? "menue" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "hilfe" -> plugin.texts().lines("anleitung").forEach(sender::sendMessage);
            case "reload" -> reload(sender);
            case "gib" -> give(sender, args);
            case "event" -> contest(sender, args);
            case "menue", "lexikon", "verkaufen", "upgrades", "eintragen" -> {
                if (sender instanceof Player player) playerAction(player, action);
                else plugin.texts().send(sender, "fehler.nur-spieler");
            }
            default -> plugin.texts().send(sender, "fehler.befehl");
        }
        return true;
    }

    private void playerAction(Player player, String action) {
        switch (action) {
            case "lexikon" -> new LexiconMenu(plugin, player).open();
            case "verkaufen" -> SellMenu.openFor(plugin, player);
            case "upgrades" -> UpgradeMenu.openFor(plugin, player);
            case "eintragen" -> plugin.lexicon().enter(player, player.getInventory().getHeldItemSlot());
            default -> new MainMenu(plugin, player).open();
        }
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission(ADMIN)) {
            plugin.texts().send(sender, "fehler.rechte");
            return;
        }
        try {
            plugin.loadFiles();
            plugin.texts().send(sender, "reload.erfolg", "anzahl", plugin.catalog().species().size());
            for (String region : plugin.regions().missing(plugin.settings().regions())) {
                plugin.texts().send(sender, "reload.region-fehlt", "region", region);
            }
        } catch (IllegalArgumentException e) {
            plugin.texts().send(sender, "reload.fehler", "fehler", e.getMessage());
        }
    }

    private void contest(CommandSender sender, String[] args) {
        Contests contests = plugin.contests();
        if (args.length < 2) {
            contests.showStatus(sender);
            return;
        }
        if (!sender.hasPermission(ADMIN)) {
            plugin.texts().send(sender, "fehler.rechte");
            return;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                if (!plugin.settings().contests().enabled()) {
                    plugin.texts().send(sender, "event.deaktiviert");
                    return;
                }
                boolean random = args.length < 3 || args[2].equalsIgnoreCase("zufall");
                ContestMode mode = random ? contests.randomMode() : ContestMode.byId(args[2]);
                boolean validTime = args.length < 4 || args[3].matches("[1-9][0-9]{0,2}");
                if (mode == null || !validTime) {
                    plugin.texts().send(sender, "event.hilfe");
                    return;
                }
                if (!plugin.settings().contests().modes().contains(mode)) {
                    plugin.texts().send(sender, "event.art-deaktiviert");
                    return;
                }
                int minutes = args.length < 4 ? plugin.settings().contests().minutes() : Integer.parseInt(args[3]);
                if (!contests.start(mode, minutes)) plugin.texts().send(sender, "event.laeuft-schon");
            }
            case "ende", "abbruch" -> {
                if (!contests.running()) plugin.texts().send(sender, "event.laeuft-nicht");
                else if (args[1].equalsIgnoreCase("ende")) contests.finish();
                else contests.abort();
            }
            default -> plugin.texts().send(sender, "event.hilfe");
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            plugin.texts().send(sender, "fehler.rechte");
            return;
        }
        Player target = args.length < 3 ? null : plugin.getServer().getPlayerExact(args[1]);
        Species species = args.length < 3 ? null : plugin.catalog().species(args[2].toLowerCase(Locale.ROOT));
        if (target == null || species == null) {
            plugin.texts().send(sender, "gib.hilfe");
            return;
        }
        Catch fish = CatchRoller.roll(species, 0.8, 0, target.getUniqueId(), ThreadLocalRandom.current());
        target.give(plugin.items().create(fish));
        plugin.texts().send(sender, "gib.erfolg", "spieler", target.getName(), "fang", plugin.items().title(fish));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String label, String[] args) {
        if (lexicon || args.length == 0) return List.of();
        boolean admin = sender.hasPermission(ADMIN);
        Stream<String> options = Stream.empty();
        if (args.length == 1) {
            List<String> all = new ArrayList<>(List.of("lexikon", "verkaufen", "upgrades", "eintragen", "event", "hilfe"));
            if (admin) all.addAll(List.of("reload", "gib"));
            options = all.stream();
        } else if (admin && args[0].equalsIgnoreCase("gib")) {
            if (args.length == 2) options = plugin.getServer().getOnlinePlayers().stream().map(Player::getName);
            if (args.length == 3) options = plugin.catalog().species().stream().map(Species::id);
        }
        if (admin && args[0].equalsIgnoreCase("event")) {
            if (args.length == 2) options = Stream.of("start", "ende", "abbruch");
            if (args.length == 3 && args[1].equalsIgnoreCase("start")) {
                options = Stream.concat(Stream.of("zufall"), plugin.settings().contests().modes().stream().map(ContestMode::id));
            }
        }
        String start = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.filter(o -> o.toLowerCase(Locale.ROOT).startsWith(start)).toList();
    }
}
