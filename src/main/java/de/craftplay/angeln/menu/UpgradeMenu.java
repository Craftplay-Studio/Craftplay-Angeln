package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import de.craftplay.angeln.Settings;
import de.craftplay.angeln.item.Rods;
import de.craftplay.angeln.item.Upgrade;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Verbessert die Angel in der Haupthand. */
public final class UpgradeMenu extends Menu {
    private static final int[] SLOTS = {28, 29, 30, 32, 33, 34};

    private UpgradeMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, Graphics.Background.UPGRADE, plugin.texts().get("menue.upgrade.titel"));
    }

    public static void openFor(AngelnPlugin plugin, Player player) {
        if (!player.hasPermission("craftplayangeln.upgrade")) plugin.texts().send(player, "fehler.rechte");
        else if (!Rods.isRod(player.getInventory().getItemInMainHand())) plugin.texts().send(player, "upgrade.keine-angel");
        else new UpgradeMenu(plugin, player).open();
    }

    @Override
    protected void draw() {
        ItemStack rod = player.getInventory().getItemInMainHand();
        navigation(() -> new MainMenu(plugin, player).open());
        if (!Rods.isRod(rod)) {
            set(13, icon("warnung", Material.BARRIER, plugin.texts().get("upgrade.keine-angel"), List.of()), null);
            return;
        }
        set(13, rod.clone(), null);
        for (Upgrade upgrade : Upgrade.values()) {
            Settings.UpgradeSettings settings = plugin.settings().upgrades().get(upgrade);
            int level = plugin.rods().level(rod, upgrade);
            String key = "upgrade." + upgrade.id();
            List<Component> lore = new ArrayList<>(plugin.texts().lines(key + ".beschreibung"));
            lore.addAll(plugin.texts().lines("menue.upgrade.stufe", "stufe", level, "max", settings.maxLevel()));
            boolean maxed = level >= settings.maxLevel();
            if (maxed) {
                lore.add(plugin.texts().get("menue.upgrade.maximal"));
            } else {
                if (plugin.economy().available()) {
                    lore.add(plugin.texts().get("menue.upgrade.geld", "geld", plugin.economy().format(settings.money().get(level))));
                }
                lore.add(plugin.texts().get("menue.upgrade.level", "level", settings.levels().get(level)));
                lore.add(plugin.texts().get("menue.upgrade.kaufen"));
            }
            ItemStack icon = icon(upgrade.id(), upgrade.icon(), plugin.texts().get(key + ".name"), lore);
            Runnable action = maxed ? null : () -> buy(upgrade, level);
            int slot = SLOTS[upgrade.ordinal()];
            if (graphic) set(slot + 9, icon("stufe_" + dots(level, settings.maxLevel()), upgrade.icon(), plugin.texts().get(key + ".name"), lore), action);
            else icon.setAmount(Math.clamp(level, 1, 64));
            set(slot, icon, action);
        }
    }

    /** Gefüllte Punkte von fünf; voll erst auf der höchsten Stufe. */
    private static int dots(int level, int max) {
        if (level <= 0) return 0;
        return level >= max ? 5 : Math.clamp(level * 5L / max, 1, 4);
    }

    private void buy(Upgrade upgrade, int shownLevel) {
        ItemStack rod = player.getInventory().getItemInMainHand();
        Settings.UpgradeSettings settings = plugin.settings().upgrades().get(upgrade);
        if (!Rods.isRod(rod) || plugin.rods().level(rod, upgrade) != shownLevel || shownLevel >= settings.maxLevel()) {
            redraw();
            return;
        }
        double money = plugin.economy().available() ? settings.money().get(shownLevel) : 0;
        int levels = settings.levels().get(shownLevel);
        if (player.getLevel() < levels) {
            plugin.texts().send(player, "upgrade.zu-wenig-level", "level", levels);
            return;
        }
        if (!plugin.economy().has(player, money)) {
            plugin.texts().send(player, "upgrade.zu-wenig-geld", "geld", plugin.economy().format(money));
            return;
        }
        if (!plugin.economy().withdraw(player, money)) {
            plugin.texts().send(player, "fehler.zahlung");
            return;
        }
        player.giveExpLevels(-levels);
        plugin.rods().setLevel(rod, upgrade, shownLevel + 1);
        player.getInventory().setItemInMainHand(rod);
        player.playSound(player, Sound.BLOCK_ANVIL_USE, 0.6f, 1.3f);
        plugin.texts().send(player, "upgrade.gekauft", "upgrade", plugin.texts().get("upgrade." + upgrade.id() + ".name"), "stufe", shownLevel + 1);
        redraw();
    }
}
