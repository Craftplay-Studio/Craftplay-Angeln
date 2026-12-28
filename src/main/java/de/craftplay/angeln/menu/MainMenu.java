package de.craftplay.angeln.menu;

import de.craftplay.angeln.AngelnPlugin;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class MainMenu extends Menu {
    public MainMenu(AngelnPlugin plugin, Player player) {
        super(plugin, player, 3, plugin.texts().get("menue.haupt.titel"));
    }

    @Override
    protected void draw() {
        button(10, Material.KNOWLEDGE_BOOK, "lexikon", () -> new LexiconMenu(plugin, player).open());
        button(12, Material.GOLD_INGOT, "verkaufen", () -> SellMenu.openFor(plugin, player));
        button(14, Material.FISHING_ROD, "upgrades", () -> UpgradeMenu.openFor(plugin, player));
        if (plugin.settings().contests().enabled()) {
            button(22, Material.CLOCK, "event", () -> {
                player.closeInventory();
                plugin.contests().showStatus(player);
            });
        }
        button(16, Material.PAPER, "hilfe", () -> {
            player.closeInventory();
            plugin.texts().lines("anleitung").forEach(player::sendMessage);
        });
    }

    private void button(int slot, Material material, String key, Runnable action) {
        set(slot, icon(material, plugin.texts().get("menue.haupt." + key + ".name"),
                plugin.texts().lines("menue.haupt." + key + ".text")), action);
    }
}
