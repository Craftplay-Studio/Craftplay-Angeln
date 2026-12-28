package de.craftplay.angeln.player;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Settings;
import de.craftplay.angeln.fish.Catch;
import de.craftplay.angeln.fish.Species;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** Eintragen von Fischen und Auszahlen der Belohnungen. */
public final class Lexicon {
    private final AngelnPlugin plugin;

    public Lexicon(AngelnPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean allowed(Player player, Catch fish) {
        return !plugin.settings().ownCatchesOnly() || fish.angler().equals(player.getUniqueId());
    }

    /** Inventarplatz des günstigsten eintragbaren Fisches dieser Art oder -1. */
    public int find(Player player, Species species) {
        int best = -1;
        double bestPrice = Double.MAX_VALUE;
        ItemStack[] items = player.getInventory().getStorageContents();
        for (int slot = 0; slot < items.length; slot++) {
            Optional<Catch> fish = plugin.items().read(items[slot]);
            if (fish.isEmpty() || !fish.get().species().id().equals(species.id()) || !allowed(player, fish.get())) continue;
            double price = plugin.items().price(fish.get());
            if (price < bestPrice) {
                best = slot;
                bestPrice = price;
            }
        }
        return best;
    }

    /** Trägt den Fisch auf diesem Inventarplatz ein und meldet dem Spieler das Ergebnis. */
    public void enter(Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        Optional<Catch> found = plugin.items().read(item);
        if (found.isEmpty()) {
            plugin.texts().send(player, "lexikon.kein-fisch");
            return;
        }
        Catch fish = found.get();
        PlayerData data = plugin.players().get(player.getUniqueId());
        if (!allowed(player, fish)) {
            plugin.texts().send(player, "lexikon.fremder-fisch");
            return;
        }
        if (data.entry(fish.species().id()).entered()) {
            plugin.texts().send(player, "lexikon.schon-eingetragen", "fisch", plugin.items().name(fish.species()));
            return;
        }
        if (plugin.settings().consumeOnEntry()) {
            item.setAmount(item.getAmount() - 1);
            player.getInventory().setItem(slot, item.isEmpty() ? null : item);
        }
        int ready = readyReward(data);
        data.enter(fish);
        plugin.players().save(player.getUniqueId());
        player.playSound(player, Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
        plugin.texts().send(player, "lexikon.eingetragen", "fisch", plugin.items().name(fish.species()),
                "anzahl", data.entered(plugin.catalog()), "gesamt", plugin.catalog().species().size());
        if (ready < 0 && readyReward(data) > 0) {
            plugin.texts().send(player, "lexikon.belohnung-bereit", "prozent", readyReward(data));
        }
    }

    /** Kleinste erreichte, noch nicht abgeholte Stufe in Prozent oder -1. */
    public int readyReward(PlayerData data) {
        for (int percent : plugin.settings().rewards().keySet()) {
            if (!data.claimed(percent) && data.reached(plugin.catalog(), percent)) return percent;
        }
        return -1;
    }

    public void claimNext(Player player) {
        PlayerData data = plugin.players().get(player.getUniqueId());
        int percent = readyReward(data);
        if (percent < 0) return;
        Settings.Reward reward = plugin.settings().rewards().get(percent);
        boolean pay = reward.money() > 0 && plugin.economy().available();
        if (pay && !plugin.economy().deposit(player, reward.money())) {
            plugin.texts().send(player, "fehler.zahlung");
            return;
        }
        data.claim(percent);
        plugin.players().save(player.getUniqueId());
        player.giveExp(reward.experience());
        for (String command : reward.commands()) {
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), command.replace("%spieler%", player.getName()));
        }
        player.playSound(player, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        plugin.texts().send(player, pay ? "lexikon.belohnung" : "lexikon.belohnung-ohne-geld", "prozent", percent,
                "geld", plugin.economy().format(reward.money()), "erfahrung", reward.experience());
    }
}
