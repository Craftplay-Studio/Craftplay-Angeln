package de.craftplay.angeln;

import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.CatchRoller;
import de.craftplay.angeln.fish.Species;
import de.craftplay.angeln.menu.LexiconMenu;
import de.craftplay.angeln.menu.MainMenu;
import de.craftplay.angeln.menu.SellMenu;
import de.craftplay.angeln.menu.UpgradeMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

final class AngelnCommand implements TabExecutor {
    private static final String ADMIN = "craftplayangeln.admin";
    private final AngelnPlugin plugin;

    AngelnCommand(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action = command.getName().equals("fischlexikon") ? "lexikon"
                : args.length == 0 ? "menue" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "hilfe" -> plugin.texts().lines("hilfe").forEach(sender::sendMessage);
            case "reload" -> reload(sender);
            case "gib" -> give(sender, args);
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
        } catch (IllegalArgumentException e) {
            plugin.texts().send(sender, "reload.fehler", "fehler", e.getMessage());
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
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals("fischlexikon")) return List.of();
        boolean admin = sender.hasPermission(ADMIN);
        Stream<String> options = Stream.empty();
        if (args.length == 1) {
            List<String> all = new ArrayList<>(List.of("lexikon", "verkaufen", "upgrades", "eintragen", "hilfe"));
            if (admin) all.addAll(List.of("reload", "gib"));
            options = all.stream();
        } else if (admin && args[0].equalsIgnoreCase("gib")) {
            if (args.length == 2) options = plugin.getServer().getOnlinePlayers().stream().map(Player::getName);
            if (args.length == 3) options = plugin.catalog().species().stream().map(Species::id);
        }
        String start = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.filter(o -> o.toLowerCase(Locale.ROOT).startsWith(start)).toList();
    }
}
