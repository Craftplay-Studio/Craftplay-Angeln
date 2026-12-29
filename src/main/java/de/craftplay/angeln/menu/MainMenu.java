package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import de.craftplay.angeln.Graphics;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class MainMenu extends Menu {
    public MainMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, Graphics.Background.MAIN, plugin.texts().get("menue.haupt.titel"));
    }

    @Override
    protected void draw() {
        button(28, Material.KNOWLEDGE_BOOK, "lexikon", () -> new LexiconMenu(plugin, player).open());
        button(30, Material.GOLD_INGOT, "verkaufen", () -> SellMenu.openFor(plugin, player));
        button(32, Material.FISHING_ROD, "upgrades", () -> UpgradeMenu.openFor(plugin, player));
        if (plugin.settings().contests().enabled()) {
            button(34, Material.CLOCK, "event", () -> {
                player.closeInventory();
                plugin.contests().showStatus(player);
            });
        }
        button(49, Material.PAPER, "hilfe", () -> {
            player.closeInventory();
            plugin.texts().lines("anleitung").forEach(player::sendMessage);
        });
        navigation(null);
    }

    private void button(int slot, Material material, String key, Runnable action) {
        set(slot, icon(key, material, plugin.texts().get("menue.haupt." + key + ".name"),
                plugin.texts().lines("menue.haupt." + key + ".text")), action);
    }
}
