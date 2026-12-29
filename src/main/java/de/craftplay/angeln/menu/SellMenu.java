package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import de.craftplay.angeln.fish.Catch;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Verkauf einzelner oder aller Fische aus dem Inventar. */
public final class SellMenu extends Menu {
    private boolean confirmAll;
    private Map<Integer, ItemStack> offered = Map.of();

    private SellMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, Graphics.Background.SELL, plugin.texts().get("menue.verkauf.titel"));
    }

    public static void openFor(AngelnPlugin plugin, Player player) {
        if (!player.hasPermission("craftplayangeln.verkaufen")) plugin.texts().send(player, "fehler.rechte");
        else if (!plugin.economy().available()) plugin.texts().send(player, "fehler.keine-wirtschaft");
        else new SellMenu(plugin, player).open();
    }

    @Override
    protected void draw() {
        offered = new LinkedHashMap<>();
        double total = 0;
        int view = 0;
        ItemStack[] items = player.getInventory().getStorageContents();
        for (int slot = 0; slot < items.length; slot++) {
            Optional<Catch> fish = plugin.items().read(items[slot]);
            if (fish.isEmpty()) continue;
            double price = plugin.items().price(fish.get()) * items[slot].getAmount();
            total += price;
            ItemStack shown = items[slot].clone();
            offered.put(slot, items[slot].clone());
            shown.editMeta(meta -> {
                List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
                lore.addAll(plugin.texts().lines("menue.verkauf.fisch", "preis", plugin.economy().format(price)));
                meta.lore(lore);
            });
            int source = slot;
            set(view++, shown, () -> sell(List.of(source)));
        }
        navigation(() -> new MainMenu(plugin, player).open());
        if (offered.isEmpty()) {
            set(22, icon("warnung", Material.BARRIER, plugin.texts().get("menue.verkauf.leer"), List.of()), null);
            return;
        }
        String key = confirmAll ? "menue.verkauf.alle-bestaetigen" : "menue.verkauf.alle";
        set(49, icon(confirmAll ? "bestaetigen" : "alle", confirmAll ? Material.EMERALD_BLOCK : Material.GOLD_BLOCK, plugin.texts().get(key),
                plugin.texts().lines("menue.verkauf.alle-text", "anzahl", offered.size(), "preis", plugin.economy().format(total))), () -> {
            if (confirmAll) {
                sell(List.copyOf(offered.keySet()));
            } else {
                confirmAll = true;
                redraw();
            }
        });
    }

    /** Verkauft nur, was noch genau so auf seinem Platz liegt, wie es angezeigt wurde. */
    private void sell(List<Integer> slots) {
        confirmAll = false;
        Map<Integer, ItemStack> taken = new LinkedHashMap<>();
        double total = 0;
        for (int slot : slots) {
            ItemStack current = player.getInventory().getItem(slot);
            if (current == null || !current.equals(offered.get(slot))) continue;
            Optional<Catch> fish = plugin.items().read(current);
            if (fish.isEmpty()) continue;
            total += plugin.items().price(fish.get()) * current.getAmount();
            taken.put(slot, current.clone());
        }
        if (!taken.isEmpty()) {
            taken.keySet().forEach(slot -> player.getInventory().setItem(slot, null));
            if (plugin.economy().deposit(player, total)) {
                player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1f);
                plugin.texts().send(player, "verkauf.erfolg", "anzahl", taken.size(), "preis", plugin.economy().format(total));
            } else {
                taken.forEach(player.getInventory()::setItem);
                plugin.texts().send(player, "fehler.zahlung");
            }
        }
        redraw();
    }
}
